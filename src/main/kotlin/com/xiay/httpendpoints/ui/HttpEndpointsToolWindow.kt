package com.xiay.httpendpoints.ui

import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.SimpleToolWindowPanel
import com.intellij.ui.JBSplitter
import com.xiay.httpendpoints.http.HttpRequestExecutionService
import com.xiay.httpendpoints.http.model.HttpRequestData
import com.xiay.httpendpoints.model.HttpEndpoint
import com.xiay.httpendpoints.model.HttpEndpoint.Framework
import com.xiay.httpendpoints.navigation.EndpointNavigationService
import com.xiay.httpendpoints.service.HttpEndpointService
import javax.swing.SwingUtilities

class HttpEndpointsToolWindow(private val project: Project) : SimpleToolWindowPanel(true, true) {
    private val requestDraft = EndpointRequestDraft()
    private val responsePanel = EndpointResponsePanel()
    private var currentEndpoints: List<HttpEndpoint> = emptyList()
    private var selectedEndpoint: HttpEndpoint? = null

    private val requestPanel = EndpointRequestPanel(project, requestDraft) { request ->
        sendRequest(request)
    }

    private val summaryHeaderPanel = EndpointSummaryHeaderPanel(
        onNavigate = { selectedEndpoint?.let { EndpointNavigationService.navigate(project, it) } },
        onSend = { selectedEndpoint?.let { sendRequestFromCurrentDraft() } }
    )

    private val metadataPanel = EndpointMetadataPanel()

    private val workspacePanel = EndpointWorkspacePanel(
        summaryHeaderPanel = summaryHeaderPanel,
        requestPanel = requestPanel,
        responsePanel = responsePanel,
        metadataPanel = metadataPanel
    )

    private val explorerPanel = EndpointExplorerPanel(
        onSelectionChanged = { endpoint ->
            selectedEndpoint = endpoint
            if (endpoint == null) {
                workspacePanel.showEmptyState()
            } else {
                workspacePanel.update(endpoint)
            }
        },
        onNavigate = { endpoint ->
            EndpointNavigationService.navigate(project, endpoint)
        },
        onFilterChanged = { query, framework, method ->
            refreshExplorer(query, framework, method)
        }
    )

    init {
        val actionGroup = DefaultActionGroup().apply {
            add(RefreshAction())
            add(ExpandAllAction())
            add(CollapseAllAction())
        }
        toolbar = ActionManager.getInstance().createActionToolbar(
            "HTTP Endpoints Toolbar",
            actionGroup,
            true
        ).component

        setContent(JBSplitter(false, 0.34f).apply {
            firstComponent = explorerPanel
            secondComponent = workspacePanel
        })

        refreshEndpoints()

        project.messageBus.connect().subscribe(
            HttpEndpointService.ENDPOINTS_CHANGED_TOPIC,
            object : HttpEndpointService.EndpointsChangedListener {
                override fun endpointsChanged() {
                    SwingUtilities.invokeLater { refreshEndpoints() }
                }
            }
        )
    }

    fun refreshEndpoints() {
        val service = project.getService(HttpEndpointService::class.java) ?: return
        currentEndpoints = service.getEndpoints()
        explorerPanel.resetFilters()
        refreshExplorer("", null, null)
        if (selectedEndpoint == null) {
            workspacePanel.showEmptyState()
        }
    }

    private fun refreshExplorer(query: String, framework: Framework?, method: String?) {
        var endpoints = currentEndpoints
        if (query.isNotBlank()) {
            endpoints = project.getService(HttpEndpointService::class.java)?.searchEndpoints(query) ?: endpoints
        }
        endpoints = endpoints.filter { endpoint ->
            (framework == null || endpoint.framework == framework) &&
                when (method) {
                    null -> true
                    "Others" -> endpoint.method.uppercase() !in setOf("GET", "POST", "PUT", "PATCH", "DELETE")
                    else -> endpoint.method.equals(method, ignoreCase = true)
                }
        }
        val flatMode = query.isNotBlank() || framework == null
        explorerPanel.setEndpoints(endpoints, flatMode = flatMode)
    }

    private fun sendRequestFromCurrentDraft() {
        requestPanel.submitCurrentRequest()
    }

    private fun sendRequest(request: HttpRequestData) {
        responsePanel.showSending()
        requestPanel.setSending(false)
        project.getService(HttpRequestExecutionService::class.java).execute(
            request,
            onSuccess = { response ->
                responsePanel.showSuccess(response, formatResponseBody(response.body))
                requestPanel.setSending(true)
            },
            onError = { error ->
                responsePanel.showError(error.message ?: error.toString())
                requestPanel.setSending(true)
            }
        )
    }

    private fun formatResponseBody(body: String): String {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return body
        return runCatching {
            when {
                trimmed.startsWith("{") -> prettyPrintJsonObject(trimmed)
                trimmed.startsWith("[") -> prettyPrintJsonArray(trimmed)
                else -> body
            }
        }.getOrElse { body }
    }

    private fun prettyPrintJsonObject(json: String): String {
        val normalized = com.intellij.util.io.URLUtil.unescapePercentSequences(json)
        return com.google.gson.GsonBuilder().setPrettyPrinting().create()
            .toJson(com.google.gson.JsonParser.parseString(normalized).asJsonObject)
    }

    private fun prettyPrintJsonArray(json: String): String {
        val normalized = com.intellij.util.io.URLUtil.unescapePercentSequences(json)
        return com.google.gson.GsonBuilder().setPrettyPrinting().create()
            .toJson(com.google.gson.JsonParser.parseString(normalized).asJsonArray)
    }

    inner class RefreshAction : com.intellij.openapi.actionSystem.AnAction(
        "Refresh",
        "Refresh HTTP endpoints",
        AllIcons.Actions.Refresh
    ) {
        override fun actionPerformed(e: com.intellij.openapi.actionSystem.AnActionEvent) {
            responsePanel.reset()
            project.getService(HttpEndpointService::class.java)?.refresh()
        }
    }

    inner class ExpandAllAction : com.intellij.openapi.actionSystem.AnAction(
        "Expand All",
        "Expand all tree nodes",
        AllIcons.Actions.Expandall
    ) {
        override fun actionPerformed(e: com.intellij.openapi.actionSystem.AnActionEvent) {
            explorerPanel.expandAll()
        }
    }

    inner class CollapseAllAction : com.intellij.openapi.actionSystem.AnAction(
        "Collapse All",
        "Collapse all tree nodes",
        AllIcons.Actions.Collapseall
    ) {
        override fun actionPerformed(e: com.intellij.openapi.actionSystem.AnActionEvent) {
            explorerPanel.collapseAll()
        }
    }
}
