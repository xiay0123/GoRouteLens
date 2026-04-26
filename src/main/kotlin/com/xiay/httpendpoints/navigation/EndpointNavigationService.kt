package com.xiay.httpendpoints.navigation

import com.xiay.httpendpoints.model.HttpEndpoint
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem

object EndpointNavigationService {
    fun navigate(project: Project, endpoint: HttpEndpoint) {
        val descriptor = buildDescriptor(project, endpoint) ?: return
        FileEditorManager.getInstance(project).openTextEditor(descriptor, true)
    }

    private fun buildDescriptor(project: Project, endpoint: HttpEndpoint): OpenFileDescriptor? {
        return descriptorFor(project, endpoint.handlerFile, endpoint.handlerOffset)
            ?: descriptorFor(project, endpoint.routeFile, endpoint.routeOffset)
    }

    private fun descriptorFor(project: Project, filePath: String?, offset: Int?): OpenFileDescriptor? {
        if (filePath.isNullOrBlank() || offset == null || offset < 0) {
            return null
        }

        val virtualFile = LocalFileSystem.getInstance().findFileByPath(filePath) ?: return null
        return OpenFileDescriptor(project, virtualFile, offset)
    }
}
