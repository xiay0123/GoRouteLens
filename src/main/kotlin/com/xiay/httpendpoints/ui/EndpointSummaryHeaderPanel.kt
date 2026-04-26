package com.xiay.httpendpoints.ui

import com.intellij.ui.JBColor
import com.intellij.ui.components.JBLabel
import com.intellij.util.ui.JBUI
import com.xiay.httpendpoints.model.HttpEndpoint
import java.awt.BorderLayout
import java.awt.FlowLayout
import javax.swing.BorderFactory
import javax.swing.JPanel

class EndpointSummaryHeaderPanel(
    onNavigate: () -> Unit,
    onSend: () -> Unit
) : JPanel(BorderLayout(JBUI.scale(8), JBUI.scale(6))) {
    private val methodLabel = JBLabel("METHOD")
    private val pathLabel = JBLabel("Select an endpoint")
    private val descriptionLabel = JBLabel("Choose an endpoint from the explorer to inspect request and response details.")
    private val metaLabel = JBLabel("")

    init {
        border = JBUI.Borders.compound(
            BorderFactory.createMatteBorder(0, 0, 1, 0, JBColor.border()),
            JBUI.Borders.empty(8, 12)
        )

        val textPanel = JPanel(BorderLayout(0, JBUI.scale(4))).apply {
            isOpaque = false
            add(JPanel(FlowLayout(FlowLayout.LEFT, JBUI.scale(8), 0)).apply {
                isOpaque = false
                add(methodLabel)
                add(pathLabel)
            }, BorderLayout.NORTH)
            add(descriptionLabel, BorderLayout.CENTER)
            add(metaLabel, BorderLayout.SOUTH)
        }

        val actionsPanel = JPanel(FlowLayout(FlowLayout.RIGHT, JBUI.scale(8), 0)).apply {
            isOpaque = false
            add(javax.swing.JButton("Navigate").apply { addActionListener { onNavigate() } })
            add(javax.swing.JButton("Send").apply { addActionListener { onSend() } })
        }

        add(textPanel, BorderLayout.CENTER)
        add(actionsPanel, BorderLayout.EAST)

        methodLabel.foreground = EndpointPresentationUtil.methodColor("GET")
        metaLabel.foreground = EndpointPresentationUtil.secondaryText()
        descriptionLabel.foreground = EndpointPresentationUtil.secondaryText()
    }

    fun showEmptyState() {
        methodLabel.text = "HTTP"
        methodLabel.foreground = EndpointPresentationUtil.secondaryText()
        pathLabel.text = "Select an endpoint"
        descriptionLabel.text = "Choose an endpoint from the explorer to inspect request and response details."
        metaLabel.text = ""
    }

    fun update(endpoint: HttpEndpoint) {
        methodLabel.text = endpoint.method.uppercase()
        methodLabel.foreground = EndpointPresentationUtil.methodColor(endpoint.method)
        pathLabel.text = endpoint.path
        descriptionLabel.text = EndpointPresentationUtil.normalizedDescription(endpoint.description)
            ?: EndpointPresentationUtil.summaryText(endpoint)
            .takeIf { it.isNotBlank() }
            ?: "Review request details and send a test call."
        metaLabel.text = listOfNotNull(
            endpoint.framework.displayName,
            endpoint.handlerName.takeIf { it.isNotBlank() },
            endpoint.routeFile.substringAfterLast('/').takeIf { it.isNotBlank() }
        ).joinToString("  •  ")
    }
}
