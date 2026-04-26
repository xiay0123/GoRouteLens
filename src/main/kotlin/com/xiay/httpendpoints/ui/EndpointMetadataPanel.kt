package com.xiay.httpendpoints.ui

import com.intellij.ui.components.JBLabel
import com.intellij.util.ui.JBUI
import com.xiay.httpendpoints.model.HttpEndpoint
import java.awt.BorderLayout
import java.awt.GridLayout
import javax.swing.JPanel

class EndpointMetadataPanel : JPanel(BorderLayout()) {
    private val content = JPanel(GridLayout(0, 1, 0, JBUI.scale(6)))

    init {
        border = JBUI.Borders.empty(12)
        add(content, BorderLayout.NORTH)
        showEmptyState()
    }

    fun showEmptyState() {
        content.removeAll()
        content.add(JBLabel("No endpoint selected."))
        revalidate()
        repaint()
    }

    fun update(endpoint: HttpEndpoint) {
        content.removeAll()
        listOfNotNull(
            EndpointPresentationUtil.normalizedDescription(endpoint.description)?.let { "Description: $it" },
            "Framework: ${endpoint.framework.displayName}",
            "Handler: ${endpoint.handlerName}",
            "Route file: ${endpoint.routeFile}",
            "Handler file: ${endpoint.handlerFile ?: endpoint.routeFile}",
            "Path params: ${endpoint.pathParams.joinToString(", ").ifBlank { "-" }}",
            "Query params: ${endpoint.queryParams.joinToString(", ").ifBlank { "-" }}",
            "Form params: ${endpoint.formParams.joinToString(", ").ifBlank { "-" }}"
        ).forEach { content.add(JBLabel(it)) }
        revalidate()
        repaint()
    }
}
