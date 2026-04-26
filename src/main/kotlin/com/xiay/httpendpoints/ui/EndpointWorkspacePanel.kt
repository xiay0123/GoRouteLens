package com.xiay.httpendpoints.ui

import com.intellij.ui.JBSplitter
import com.intellij.util.ui.JBUI
import com.xiay.httpendpoints.model.HttpEndpoint
import java.awt.BorderLayout
import javax.swing.JTabbedPane
import javax.swing.JPanel

class EndpointWorkspacePanel(
    private val summaryHeaderPanel: EndpointSummaryHeaderPanel,
    private val requestPanel: EndpointRequestPanel,
    private val responsePanel: EndpointResponsePanel,
    private val metadataPanel: EndpointMetadataPanel
) : JPanel(BorderLayout()) {
    private val tabs = JTabbedPane()

    init {
        border = JBUI.Borders.empty(8, 4, 8, 8)
        tabs.addTab("Workspace", workspaceTab())
        tabs.addTab("Settings", requestPanel.sharedSettingsComponent())
        tabs.addTab("Details", metadataPanel)
        add(summaryHeaderPanel, BorderLayout.NORTH)
        add(tabs, BorderLayout.CENTER)
        showEmptyState()
    }

    fun showEmptyState() {
        summaryHeaderPanel.showEmptyState()
        metadataPanel.showEmptyState()
        requestPanel.showEmptyState()
        responsePanel.reset()
    }

    fun update(endpoint: HttpEndpoint) {
        summaryHeaderPanel.update(endpoint)
        requestPanel.populate(endpoint)
        metadataPanel.update(endpoint)
        responsePanel.reset()
    }

    private fun workspaceTab(): JPanel {
        return JPanel(BorderLayout()).apply {
            isOpaque = false
            add(JBSplitter(true, 0.54f).apply {
                firstComponent = requestPanel.requestEditorComponent()
                secondComponent = responsePanel
            }, BorderLayout.CENTER)
        }
    }
}
