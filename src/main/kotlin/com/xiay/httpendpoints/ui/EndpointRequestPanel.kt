package com.xiay.httpendpoints.ui

import com.intellij.ide.util.PropertiesComponent
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.ui.JBColor
import com.intellij.ui.ToolbarDecorator
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.ui.components.JBTextField
import com.intellij.ui.table.JBTable
import com.intellij.util.ui.JBUI
import com.xiay.httpendpoints.http.model.HttpRequestData
import com.xiay.httpendpoints.model.HttpEndpoint
import java.awt.BorderLayout
import java.awt.Component
import java.awt.Dimension
import java.awt.FlowLayout
import java.awt.GridLayout
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Base64
import javax.swing.BorderFactory
import javax.swing.Box
import javax.swing.BoxLayout
import javax.swing.JButton
import javax.swing.JPanel
import javax.swing.JTabbedPane
import javax.swing.ListSelectionModel
import javax.swing.table.AbstractTableModel

class EndpointRequestPanel(
    private val project: Project,
    private val draft: EndpointRequestDraft,
    private val onSend: (HttpRequestData) -> Unit
) : JPanel(BorderLayout()) {
    private val baseUrlField = JBTextField()
    private val methodField = ComboBox(arrayOf("GET", "POST", "PUT", "PATCH", "DELETE"))
    private val pathField = JBTextField()
    private val pathParamsEditor = NameValueTablePanel()
    private val queryEditor = NameValueTablePanel()
    private val formEditor = NameValueTablePanel()
    private val authTypeField = ComboBox(arrayOf("None", "Bearer", "Basic"))
    private val bearerTokenField = JBTextField()
    private val basicUsernameField = JBTextField()
    private val basicPasswordField = JBTextField()
    private val headersEditor = NameValueTablePanel("Add a header", JBUI.scale(140), JBUI.scale(260))
    private val bodyArea = JBTextArea(10, 20)
    private val sendButton = JButton("Send")
    private val authFieldsPanel = JPanel(GridLayout(0, 1, 0, JBUI.scale(6)))
    private val requestEditorPanel: JPanel
    private val sharedSettingsPanel: JPanel

    init {
        border = JBUI.Borders.empty()
        bodyArea.lineWrap = true
        baseUrlField.text = PropertiesComponent.getInstance(project).getValue(BASE_URL_KEY, draft.baseUrl)
        methodField.preferredSize = Dimension(JBUI.scale(110), methodField.preferredSize.height)
        authTypeField.preferredSize = Dimension(JBUI.scale(130), authTypeField.preferredSize.height)

        authFieldsPanel.isOpaque = false
        sendButton.addActionListener { sendRequest() }
        authTypeField.addActionListener { updateAuthVisibility() }

        requestEditorPanel = buildRequestEditorPanel()
        sharedSettingsPanel = buildSharedSettingsPanel()

        add(requestEditorPanel, BorderLayout.CENTER)
        updateAuthVisibility()
        showEmptyState()
    }

    fun requestEditorComponent(): JPanel = requestEditorPanel

    fun sharedSettingsComponent(): JPanel = sharedSettingsPanel

    fun showEmptyState() {
        baseUrlField.text = PropertiesComponent.getInstance(project).getValue(BASE_URL_KEY, draft.baseUrl)
        methodField.selectedItem = "GET"
        pathField.text = ""
        pathParamsEditor.setText("")
        queryEditor.setText("")
        formEditor.setText("")
        headersEditor.setText("")
        bodyArea.text = ""
        authTypeField.selectedItem = "None"
        bearerTokenField.text = ""
        basicUsernameField.text = ""
        basicPasswordField.text = ""
        updateAuthVisibility()
    }

    fun populate(endpoint: HttpEndpoint) {
        methodField.selectedItem = endpoint.method.uppercase().takeIf { SUPPORTED_METHODS.contains(it) } ?: "GET"
        pathField.text = endpoint.path
        pathParamsEditor.setTemplate(endpoint.pathParams.ifEmpty { extractPathParamsFromPath(endpoint.path) })
        queryEditor.setTemplate(endpoint.queryParams)
        formEditor.setTemplate(endpoint.formParams)
        bodyArea.text = when {
            endpoint.sampleRequestBody != null && endpoint.method.uppercase() in BODY_METHODS -> endpoint.sampleRequestBody
            endpoint.method.uppercase() == "GET" -> ""
            else -> bodyArea.text
        }
    }

    fun setSending(enabled: Boolean) {
        sendButton.isEnabled = enabled
    }

    fun submitCurrentRequest() {
        sendRequest()
    }

    private fun buildRequestEditorPanel(): JPanel {
        val content = JPanel().apply {
            isOpaque = false
            border = JBUI.Borders.empty(12)
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            add(section("Request", listOf(
                compactRow(
                    labeledPanel("Method", methodField, fixedWidth = JBUI.scale(140)),
                    labeledPanel("Path", pathField)
                )
            )))
            add(Box.createVerticalStrut(JBUI.scale(8)))
            add(section("Parameters", listOf(parameterTabs())))
            add(Box.createVerticalStrut(JBUI.scale(8)))
            add(section("Body", listOf(
                JPanel(BorderLayout()).apply {
                    isOpaque = false
                    alignmentX = Component.LEFT_ALIGNMENT
                    add(JBScrollPane(bodyArea).apply {
                        border = BorderFactory.createLineBorder(JBColor.border())
                    }, BorderLayout.CENTER)
                }
            )))
            add(Box.createVerticalStrut(JBUI.scale(8)))
            add(JPanel(FlowLayout(FlowLayout.LEFT, 0, 0)).apply {
                isOpaque = false
                alignmentX = Component.LEFT_ALIGNMENT
                border = JBUI.Borders.emptyTop(2)
                add(sendButton)
            })
        }
        return JPanel(BorderLayout()).apply {
            isOpaque = false
            add(JBScrollPane(content), BorderLayout.CENTER)
        }
    }

    private fun buildSharedSettingsPanel(): JPanel {
        val content = JPanel().apply {
            isOpaque = false
            border = JBUI.Borders.empty(12)
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            add(section("Connection", listOf(
                labeledPanel("Base URL", baseUrlField),
                labeledPanel("Authorization", authTypeField, fixedWidth = JBUI.scale(160)),
                authFieldsPanel
            )))
            add(Box.createVerticalStrut(JBUI.scale(10)))
            add(section("Headers", listOf(
                JPanel(BorderLayout()).apply {
                    isOpaque = false
                    alignmentX = Component.LEFT_ALIGNMENT
                    add(headersEditor, BorderLayout.CENTER)
                }
            )))
        }
        return JPanel(BorderLayout()).apply {
            isOpaque = false
            add(JBScrollPane(content), BorderLayout.CENTER)
        }
    }

    private fun section(title: String, components: List<JPanel>): JPanel {
        val body = JPanel().apply {
            isOpaque = false
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            components.forEachIndexed { index, panel ->
                add(panel)
                if (index < components.lastIndex) add(Box.createVerticalStrut(JBUI.scale(6)))
            }
        }
        return JPanel(BorderLayout(0, JBUI.scale(6))).apply {
            isOpaque = false
            alignmentX = Component.LEFT_ALIGNMENT
            border = BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(JBColor.border()),
                JBUI.Borders.empty(10)
            )
            add(JBLabel(title).apply { foreground = EndpointPresentationUtil.secondaryText() }, BorderLayout.NORTH)
            add(body, BorderLayout.CENTER)
        }
    }

    private fun labeledPanel(label: String, component: Component, fixedWidth: Int? = null): JPanel {
        return JPanel(BorderLayout(0, JBUI.scale(4))).apply {
            isOpaque = false
            alignmentX = Component.LEFT_ALIGNMENT
            add(JBLabel(label), BorderLayout.NORTH)
            if (fixedWidth != null) {
                component.preferredSize = Dimension(fixedWidth, component.preferredSize.height)
                component.maximumSize = Dimension(fixedWidth, Int.MAX_VALUE)
            }
            add(component, BorderLayout.CENTER)
        }
    }

    private fun compactRow(vararg components: JPanel): JPanel {
        return JPanel().apply {
            isOpaque = false
            alignmentX = Component.LEFT_ALIGNMENT
            layout = BoxLayout(this, BoxLayout.X_AXIS)
            components.forEachIndexed { index, panel ->
                add(panel)
                if (index < components.lastIndex) add(Box.createHorizontalStrut(JBUI.scale(8)))
            }
        }
    }

    private fun parameterTabs(): JPanel {
        val tabs = JTabbedPane().apply {
            addTab("Path", pathParamsEditor)
            addTab("Query", queryEditor)
            addTab("Form", formEditor)
        }
        return JPanel(BorderLayout()).apply {
            isOpaque = false
            alignmentX = Component.LEFT_ALIGNMENT
            add(tabs, BorderLayout.CENTER)
        }
    }

    private fun updateAuthVisibility() {
        authFieldsPanel.removeAll()
        when (authTypeField.selectedItem?.toString()) {
            "Bearer" -> authFieldsPanel.add(labeledPanel("Bearer Token", bearerTokenField))
            "Basic" -> {
                authFieldsPanel.add(labeledPanel("Username", basicUsernameField))
                authFieldsPanel.add(labeledPanel("Password", basicPasswordField))
            }
        }
        authFieldsPanel.revalidate()
        authFieldsPanel.repaint()
    }

    private fun sendRequest() {
        pathParamsEditor.stopEditing()
        queryEditor.stopEditing()
        formEditor.stopEditing()

        val baseUrl = baseUrlField.text.trim().trimEnd('/')
        val path = pathField.text.trim()
        if (baseUrl.isBlank() || path.isBlank()) {
            return
        }

        draft.baseUrl = baseUrl
        draft.method = methodField.selectedItem?.toString() ?: "GET"
        draft.path = path
        draft.pathParams = pathParamsEditor.toText()
        draft.queryParams = queryEditor.toText()
        draft.formParams = formEditor.toText()
        draft.authType = authTypeField.selectedItem?.toString() ?: "None"
        draft.bearerToken = bearerTokenField.text
        draft.basicUsername = basicUsernameField.text
        draft.basicPassword = basicPasswordField.text
        draft.headers = headersEditor.toText()
        draft.body = bodyArea.text
        PropertiesComponent.getInstance(project).setValue(BASE_URL_KEY, baseUrl)

        val pathParams = pathParamsEditor.entries()
        val queryParams = queryEditor.entries()
        val formParams = formEditor.entries()
        val sharedHeaders = headersEditor.entries()
        val resolvedPath = applyPathParams(draft.path, pathParams)
        val formBody = buildFormBody(formParams)
        onSend(
            HttpRequestData(
                method = draft.method,
                url = buildUrl(baseUrl, resolvedPath, buildQueryString(queryParams)),
                headers = buildHeaders(sharedHeaders, formBody != null),
                body = formBody ?: draft.body.takeIf { it.isNotBlank() }
            )
        )
    }

    private fun buildUrl(baseUrl: String, path: String, query: String): String {
        val normalizedPath = if (path.startsWith('/')) path else "/$path"
        return if (query.isBlank()) "$baseUrl$normalizedPath" else "$baseUrl$normalizedPath?$query"
    }

    private fun extractPathParamsFromPath(path: String): List<String> {
        return PATH_PARAM_REGEX.findAll(path)
            .map { match -> match.groupValues[1].ifBlank { match.groupValues[2] } }
            .filter { it.isNotBlank() }
            .distinct()
            .toList()
    }

    private fun applyPathParams(path: String, params: List<NameValueEntry>): String {
        val replacements = params.associateNotNull(
            keySelector = { it.name.trim() },
            valueSelector = { URLEncoder.encode(it.value.trim(), StandardCharsets.UTF_8) }
        )
        return PATH_PARAM_REGEX.replace(path) { match ->
            val key = match.groupValues[1].ifBlank { match.groupValues[2] }
            replacements[key] ?: match.value
        }
    }

    private fun buildQueryString(queryParams: List<NameValueEntry>): String = buildNameValueString(queryParams, '&')

    private fun buildFormBody(formParams: List<NameValueEntry>): String? = buildNameValueString(formParams, '&').ifBlank { null }

    private fun buildNameValueString(entries: List<NameValueEntry>, separator: Char): String {
        return entries.mapNotNull { entry ->
            val key = entry.name.trim()
            if (key.isEmpty()) {
                null
            } else {
                val value = entry.value.trim()
                "${URLEncoder.encode(key, StandardCharsets.UTF_8)}=${URLEncoder.encode(value, StandardCharsets.UTF_8)}"
            }
        }.joinToString(separator.toString())
    }

    private fun buildHeaders(entries: List<NameValueEntry>, useFormBody: Boolean): Map<String, String> {
        val headers = linkedMapOf<String, String>()
        entries.forEach { entry ->
            val key = entry.name.trim()
            if (key.isNotEmpty()) {
                headers[key] = entry.value.trim()
            }
        }
        if (useFormBody && headers.keys.none { it.equals("Content-Type", ignoreCase = true) }) {
            headers["Content-Type"] = "application/x-www-form-urlencoded"
        }
        when (authTypeField.selectedItem?.toString()) {
            "Bearer" -> {
                val token = bearerTokenField.text.trim()
                if (token.isNotEmpty()) headers["Authorization"] = "Bearer $token"
            }
            "Basic" -> {
                val username = basicUsernameField.text
                val password = basicPasswordField.text
                if (username.isNotEmpty() || password.isNotEmpty()) {
                    val encoded = Base64.getEncoder().encodeToString("$username:$password".toByteArray(StandardCharsets.UTF_8))
                    headers["Authorization"] = "Basic $encoded"
                }
            }
        }
        return headers
    }

    private fun parseNameValueText(text: String): List<NameValueEntry> {
        if (text.isBlank()) return emptyList()
        val segments = if (text.contains('\n')) {
            text.lineSequence().toList()
        } else {
            text.removePrefix("?").split('&')
        }
        return segments.mapNotNull { segment ->
            val trimmed = segment.trim()
            if (trimmed.isEmpty()) {
                null
            } else {
                val separator = when {
                    trimmed.contains('=') -> '='
                    trimmed.contains(':') -> ':'
                    else -> return@mapNotNull null
                }
                val index = trimmed.indexOf(separator)
                NameValueEntry(trimmed.substring(0, index).trim(), trimmed.substring(index + 1).trim())
            }
        }
    }

    private fun <K, V> List<NameValueEntry>.associateNotNull(
        keySelector: (NameValueEntry) -> K,
        valueSelector: (NameValueEntry) -> V
    ): Map<K, V> {
        return buildMap {
            for (entry in this@associateNotNull) {
                val key = keySelector(entry)
                if (key.toString().isNotEmpty()) {
                    put(key, valueSelector(entry))
                }
            }
        }
    }

    private data class NameValueEntry(var name: String = "", var value: String = "")

    private inner class NameValueTablePanel(
        emptyText: String = "Add a parameter",
        nameWidth: Int = JBUI.scale(120),
        valueWidth: Int = JBUI.scale(220)
    ) : JPanel(BorderLayout()) {
        private val model = NameValueTableModel()
        private val table = JBTable(model)

        init {
            isOpaque = false
            table.rowHeight = JBUI.scale(24)
            table.fillsViewportHeight = true
            table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION)
            table.emptyText.text = emptyText
            table.columnModel.getColumn(0).preferredWidth = nameWidth
            table.columnModel.getColumn(1).preferredWidth = valueWidth

            val decoratorPanel = ToolbarDecorator.createDecorator(table)
                .disableUpDownActions()
                .setAddAction {
                    model.addRow()
                    val row = model.rowCount - 1
                    table.changeSelection(row, 0, false, false)
                    table.editCellAt(row, 0)
                }
                .setRemoveAction {
                    model.removeRows(table.selectedRows)
                }
                .createPanel()
            decoratorPanel.border = JBUI.Borders.empty()
            add(decoratorPanel, BorderLayout.CENTER)
        }

        fun setText(text: String) {
            model.setEntries(parseNameValueText(text))
        }

        fun setTemplate(names: List<String>) {
            model.setEntries(names.distinct().map { NameValueEntry(it, "") })
        }

        fun entries(): List<NameValueEntry> {
            stopEditing()
            return model.entries()
        }

        fun toText(): String {
            return entries()
                .mapNotNull { entry ->
                    val key = entry.name.trim()
                    if (key.isEmpty()) null else "$key=${entry.value.trim()}"
                }
                .joinToString("\n")
        }

        fun stopEditing() {
            if (table.isEditing) {
                table.cellEditor?.stopCellEditing()
            }
        }
    }

    private class NameValueTableModel : AbstractTableModel() {
        private val rows = mutableListOf(NameValueEntry())

        override fun getRowCount(): Int = rows.size

        override fun getColumnCount(): Int = 2

        override fun getColumnName(column: Int): String = if (column == 0) "Name" else "Value"

        override fun getValueAt(rowIndex: Int, columnIndex: Int): String {
            val entry = rows[rowIndex]
            return if (columnIndex == 0) entry.name else entry.value
        }

        override fun isCellEditable(rowIndex: Int, columnIndex: Int): Boolean = true

        override fun setValueAt(aValue: Any?, rowIndex: Int, columnIndex: Int) {
            val entry = rows[rowIndex]
            if (columnIndex == 0) {
                entry.name = aValue?.toString().orEmpty()
            } else {
                entry.value = aValue?.toString().orEmpty()
            }
            fireTableCellUpdated(rowIndex, columnIndex)
        }

        fun setEntries(entries: List<NameValueEntry>) {
            rows.clear()
            if (entries.isEmpty()) {
                rows += NameValueEntry()
            } else {
                rows += entries.map { it.copy() }
            }
            fireTableDataChanged()
        }

        fun entries(): List<NameValueEntry> = rows.map { it.copy() }

        fun addRow() {
            rows += NameValueEntry()
            fireTableRowsInserted(rows.lastIndex, rows.lastIndex)
        }

        fun removeRows(selectedRows: IntArray) {
            if (selectedRows.isEmpty()) return
            selectedRows.sortedDescending().forEach { rows.removeAt(it) }
            if (rows.isEmpty()) {
                rows += NameValueEntry()
            }
            fireTableDataChanged()
        }
    }

    companion object {
        private val SUPPORTED_METHODS = setOf("GET", "POST", "PUT", "PATCH", "DELETE")
        private val BODY_METHODS = setOf("POST", "PUT", "PATCH", "DELETE")
        private val PATH_PARAM_REGEX = Regex("""[:*]([A-Za-z_][A-Za-z0-9_-]*)|\{([^}/]+)}""")
        private const val BASE_URL_KEY = "go.http.endpoints.baseUrl"
    }
}
