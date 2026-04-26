package com.xiay.httpendpoints.marker

import com.goide.psi.GoCallExpr
import com.intellij.codeInsight.daemon.LineMarkerInfo
import com.intellij.codeInsight.daemon.LineMarkerProvider
import com.intellij.openapi.editor.markup.GutterIconRenderer
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import com.xiay.httpendpoints.model.HttpEndpoint
import com.xiay.httpendpoints.navigation.EndpointNavigationService
import com.xiay.httpendpoints.service.HttpEndpointServiceImpl
import com.xiay.httpendpoints.ui.EndpointPresentationUtil

/**
 * Provides gutter icons for HTTP endpoint definitions.
 */
class HttpEndpointLineMarkerProvider : LineMarkerProvider {

    override fun getLineMarkerInfo(element: PsiElement): LineMarkerInfo<*>? {
        // Only process call expressions
        val callExpr = findCallExpr(element) ?: return null

        // Check if this call is an HTTP endpoint registration
        val endpoint = detectEndpointFromCall(callExpr, element.project) ?: return null

        return createLineMarkerInfo(element, endpoint)
    }

    private fun findCallExpr(element: PsiElement): GoCallExpr? {
        var current: PsiElement? = element
        repeat(3) { // Look up to 3 levels up
            current = current?.parent
            if (current is GoCallExpr) return current
        }
        return null
    }

    private fun detectEndpointFromCall(callExpr: GoCallExpr, project: Project): HttpEndpoint? {
        val filePath = callExpr.containingFile?.virtualFile?.path ?: return null

        val service = project.getService(HttpEndpointServiceImpl::class.java) ?: return null
        val endpoints = service.getEndpointsForFile(filePath)

        return endpoints.find { endpoint ->
            endpoint.routeOffset == callExpr.textOffset
        }
    }

    private fun createLineMarkerInfo(element: PsiElement, endpoint: HttpEndpoint): LineMarkerInfo<PsiElement> {
        val icon = EndpointPresentationUtil.methodIcon(endpoint.method)
        val tooltip = listOfNotNull(
            "${endpoint.method} ${endpoint.path}",
            endpoint.framework.displayName,
            EndpointPresentationUtil.normalizedDescription(endpoint.description)
        ).joinToString("\n")

        return LineMarkerInfo(
            element,
            element.textRange,
            icon,
            { tooltip },
            { _, _ -> navigateToEndpoint(endpoint, element.project) },
            GutterIconRenderer.Alignment.LEFT,
            { endpoint.displayText }
        )
    }

    private fun navigateToEndpoint(endpoint: HttpEndpoint, project: Project) {
        EndpointNavigationService.navigate(project, endpoint)
    }

}
