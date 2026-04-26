package com.xiay.httpendpoints.service

import com.goide.GoFileType
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.components.Service
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiManager
import com.intellij.psi.search.FileTypeIndex
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.util.concurrency.AppExecutorUtil
import com.xiay.httpendpoints.detector.EchoDetector
import com.xiay.httpendpoints.detector.GinDetector
import com.xiay.httpendpoints.detector.StdHttpDetector
import com.xiay.httpendpoints.detector.SwaggerDetector
import com.xiay.httpendpoints.model.HttpEndpoint
import java.util.concurrent.ConcurrentHashMap

@Service(Service.Level.PROJECT)
class HttpEndpointServiceImpl(private val project: Project) : HttpEndpointService {

    private val detectors = listOf(
        StdHttpDetector(),
        GinDetector(),
        EchoDetector(),
        SwaggerDetector()
    )

    private val fileCache = ConcurrentHashMap<String, List<HttpEndpoint>>()

    @Volatile
    private var isScanning = false

    @Volatile
    private var scanCompleted = false

    @Volatile
    private var needsRefresh = true

    override fun getEndpoints(): List<HttpEndpoint> {
        if ((!scanCompleted || needsRefresh || fileCache.isEmpty()) && !isScanning) {
            refresh()
        }
        return fileCache.values.flatten()
    }

    override fun refresh() {
        if (isScanning) return
        isScanning = true
        needsRefresh = false
        scanCompleted = false

        ReadAction.nonBlocking<Map<String, List<HttpEndpoint>>> {
            val newCache = linkedMapOf<String, List<HttpEndpoint>>()
            val goFiles = FileTypeIndex.getFiles(
                GoFileType.INSTANCE,
                GlobalSearchScope.projectScope(project)
            )
            val psiManager = PsiManager.getInstance(project)

            for (virtualFile in goFiles) {
                val psiFile = psiManager.findFile(virtualFile) ?: continue
                val endpoints = detectInFile(psiFile)
                if (endpoints.isNotEmpty()) {
                    newCache[virtualFile.path] = endpoints
                }
            }

            newCache
        }
            .finishOnUiThread(ModalityState.defaultModalityState()) { newCache ->
                fileCache.clear()
                fileCache.putAll(newCache)
                isScanning = false
                scanCompleted = true
                val publisher = project.messageBus.syncPublisher(HttpEndpointService.ENDPOINTS_CHANGED_TOPIC)
                publisher.endpointsChanged()
            }
            .submit(AppExecutorUtil.getAppExecutorService())
    }

    fun getEndpointsForFile(filePath: String): List<HttpEndpoint> {
        fileCache[filePath]?.let { return it }

        val virtualFile = com.intellij.openapi.vfs.VirtualFileManager.getInstance()
            .findFileByUrl("file://$filePath") ?: return emptyList()

        val psiFile = PsiManager.getInstance(project).findFile(virtualFile) ?: return emptyList()
        val endpoints = detectInFile(psiFile)

        if (endpoints.isNotEmpty()) {
            fileCache[filePath] = endpoints
        }

        return endpoints
    }

    fun detectInFile(psiFile: PsiFile): List<HttpEndpoint> {
        val endpoints = mutableListOf<HttpEndpoint>()
        for (detector in detectors) {
            try {
                endpoints.addAll(detector.detect(psiFile))
            } catch (e: Exception) {
                LOG.warn("Failed to detect endpoints with ${detector.javaClass.simpleName} in ${psiFile.virtualFile?.path}", e)
            }
        }
        return endpoints
    }

    fun invalidateFile(filePath: String) {
        fileCache.remove(filePath)
        needsRefresh = true
        scanCompleted = false
    }

    override fun getEndpointsByFramework(framework: HttpEndpoint.Framework): List<HttpEndpoint> {
        return getEndpoints().filter { it.framework == framework }
    }

    override fun searchEndpoints(query: String): List<HttpEndpoint> {
        val lowerQuery = query.lowercase()
        return getEndpoints().filter {
            it.path.lowercase().contains(lowerQuery) ||
                it.handlerName.lowercase().contains(lowerQuery) ||
                it.method.lowercase().contains(lowerQuery)
        }
    }

    companion object {
        private val LOG = Logger.getInstance(HttpEndpointServiceImpl::class.java)
    }
}
