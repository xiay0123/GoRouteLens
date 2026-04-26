package com.xiay.httpendpoints.detector

import com.goide.psi.*
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiFile
import com.xiay.httpendpoints.model.HttpEndpoint
import com.xiay.httpendpoints.navigation.GoHandlerResolver

/**
 * Detector for Swagger annotations in Go comments.
 *
 * Patterns detected:
 * // @Router /path [get]
 * // @Summary Description
 * // @Description Longer description
 */
class SwaggerDetector : EndpointDetector {

    override val framework = HttpEndpoint.Framework.SWAGGER

    override fun detect(file: PsiFile): List<HttpEndpoint> {
        val endpoints = mutableListOf<HttpEndpoint>()

        file.accept(object : GoRecursiveVisitor() {
            override fun visitComment(comment: PsiComment) {
                val text = comment.text

                val routerMatch = Regex("""@Router\s+(\S+)\s+\[(\w+)]""").find(text)
                if (routerMatch != null) {
                    val path = routerMatch.groupValues[1]
                    val method = routerMatch.groupValues[2].uppercase()
                    val description = resolveDescription(text)

                    val handlerTarget = GoHandlerResolver.resolveFromComment(comment)
                    endpoints.add(HttpEndpoint(
                        method = method,
                        path = path,
                        handlerName = handlerTarget?.name ?: extractHandlerName(comment),
                        routeFile = file.virtualFile?.path ?: "",
                        routeOffset = comment.textOffset,
                        handlerFile = handlerTarget?.filePath,
                        handlerOffset = handlerTarget?.offset,
                        pathParams = emptyList(),
                        queryParams = emptyList(),
                        formParams = emptyList(),
                        sampleRequestBody = null,
                        framework = framework,
                        description = description,
                        psiElement = comment
                    ))
                }

                super.visitComment(comment)
            }
        })

        return endpoints
    }

    private fun resolveDescription(text: String): String? {
        val summary = Regex("""@Summary\s+(.+)""").find(text)?.groupValues?.get(1)?.trim()
        val details = Regex("""@Description\s+(.+)""").findAll(text)
            .map { it.groupValues[1].trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
            .trim()
            .ifEmpty { null }
        return listOfNotNull(summary, details)
            .distinct()
            .joinToString(" — ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .ifEmpty { null }
    }

    private fun extractHandlerName(comment: PsiComment): String {
        var sibling = comment.parent?.nextSibling
        while (sibling != null) {
            if (sibling is GoFunctionDeclaration) {
                return sibling.name ?: "unknown"
            }
            if (sibling is GoMethodDeclaration) {
                return sibling.name ?: "unknown"
            }
            sibling = sibling.nextSibling
        }
        return "unknown"
    }
}
