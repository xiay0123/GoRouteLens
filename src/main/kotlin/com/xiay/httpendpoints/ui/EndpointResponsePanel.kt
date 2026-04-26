package com.xiay.httpendpoints.ui

import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.ui.JBColor
import com.intellij.ui.ToolbarDecorator
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.ui.table.JBTable
import com.intellij.util.ui.JBUI
import com.xiay.httpendpoints.http.model.HttpResponseData
import java.awt.BorderLayout
import java.awt.CardLayout
import java.awt.FlowLayout
import java.awt.GridLayout
import java.awt.datatransfer.StringSelection
import javax.swing.JButton
import javax.swing.JPanel
import javax.swing.JTabbedPane
import javax.swing.ListSelectionModel
import javax.swing.table.AbstractTableModel

class EndpointResponsePanel : JPanel(BorderLayout()) {
    private val statusLabel = JBLabel("Status: -")
    private val durationLabel = JBLabel("Duration: -")
    private val detailsLabel = JBLabel("Size: -")
    private val stateLabel = JBLabel("Send a request to inspect the response.")
    private val bodyArea = JBTextArea()
    private val rawBodyArea = JBTextArea()
    private val headersTableModel = HeadersTableModel()
    private val headersTable = JBTable(headersTableModel)
    private val bodyTabs = JTabbedPane()
    private val cardLayout = CardLayout()
    private val contentPanel = JPanel(cardLayout)

    init {
        border = JBUI.Borders.empty(12)
        bodyArea.isEditable = false
        rawBodyArea.isEditable = false
        bodyArea.lineWrap = true
        rawBodyArea.lineWrap = true

        val top = JPanel(GridLayout(1, 3, JBUI.scale(8), 0)).apply {
            isOpaque = false
            add(statusLabel)
            add(durationLabel)
            add(detailsLabel)
        }

        bodyTabs.addTab("Pretty", JBScrollPane(bodyArea))
        bodyTabs.addTab("Raw", JBScrollPane(rawBodyArea))

        val bodyPanel = JPanel(BorderLayout(0, JBUI.scale(8))).apply {
            isOpaque = false
            add(JPanel(FlowLayout(FlowLayout.RIGHT, JBUI.scale(8), 0)).apply {
                isOpaque = false
                add(JButton("Copy").apply {
                    addActionListener {
                        val selectedText = when (bodyTabs.selectedIndex) {
                            1 -> rawBodyArea.text
                            else -> bodyArea.text
                        }
                        CopyPasteManager.getInstance().setContents(StringSelection(selectedText))
                    }
                })
            }, BorderLayout.NORTH)
            add(bodyTabs, BorderLayout.CENTER)
        }

        headersTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION)
        headersTable.fillsViewportHeight = true
        headersTable.emptyText.text = "Response headers will appear here"
        headersTable.columnModel.getColumn(0).preferredWidth = JBUI.scale(180)
        headersTable.columnModel.getColumn(1).preferredWidth = JBUI.scale(420)

        val headersPanel = JPanel(BorderLayout(0, JBUI.scale(8))).apply {
            isOpaque = false
            add(JPanel(FlowLayout(FlowLayout.RIGHT, JBUI.scale(8), 0)).apply {
                isOpaque = false
                add(JButton("Copy").apply {
                    addActionListener {
                        val row = headersTable.selectedRow
                        if (row >= 0) {
                            CopyPasteManager.getInstance().setContents(
                                StringSelection(headersTableModel.headerLineAt(headersTable.convertRowIndexToModel(row)))
                            )
                        }
                    }
                })
            }, BorderLayout.NORTH)
            add(ToolbarDecorator.createDecorator(headersTable)
                .disableAddAction()
                .disableRemoveAction()
                .disableUpDownActions()
                .createPanel().apply {
                    border = JBUI.Borders.empty()
                }, BorderLayout.CENTER)
        }

        val responseTabs = JTabbedPane().apply {
            addTab("Body", bodyPanel)
            addTab("Headers", headersPanel)
        }

        contentPanel.add(JPanel(BorderLayout()).apply {
            isOpaque = false
            add(stateLabel, BorderLayout.NORTH)
        }, STATE_EMPTY)
        contentPanel.add(responseTabs, STATE_RESPONSE)

        add(top, BorderLayout.NORTH)
        add(contentPanel, BorderLayout.CENTER)
        reset()
    }

    fun reset() {
        showState(
            message = "Send a request to inspect the response.",
            statusText = "Status: -",
            statusColor = JBColor.foreground() as java.awt.Color,
            durationText = "Duration: -",
            detailsText = "Size: -"
        )
        bodyArea.text = ""
        rawBodyArea.text = ""
        headersTableModel.setHeaders(emptyMap())
    }

    fun showSending() {
        showState(
            message = "Request in progress...",
            statusText = "Status: sending...",
            statusColor = JBColor.foreground() as java.awt.Color,
            durationText = "Duration: -",
            detailsText = "Size: -"
        )
        bodyArea.text = ""
        rawBodyArea.text = ""
        headersTableModel.setHeaders(emptyMap())
    }

    fun showSuccess(response: HttpResponseData, formattedBody: String) {
        statusLabel.text = "Status: ${response.statusCode}"
        statusLabel.foreground = EndpointPresentationUtil.statusColor(response.statusCode)
        durationLabel.text = "Duration: ${response.durationMillis} ms"
        detailsLabel.text = "Size: ${response.body.toByteArray().size} B"
        bodyArea.text = formattedBody
        rawBodyArea.text = response.body
        bodyTabs.selectedIndex = if (formattedBody == response.body) 1 else 0
        headersTableModel.setHeaders(response.headers)
        cardLayout.show(contentPanel, STATE_RESPONSE)
    }

    fun showError(message: String) {
        showState(
            message = message,
            statusText = "Status: request failed",
            statusColor = EndpointPresentationUtil.statusColor(500),
            durationText = "Duration: -",
            detailsText = "Size: -"
        )
        bodyArea.text = ""
        rawBodyArea.text = ""
        headersTableModel.setHeaders(emptyMap())
    }

    private fun showState(
        message: String,
        statusText: String,
        statusColor: java.awt.Color,
        durationText: String,
        detailsText: String
    ) {
        statusLabel.text = statusText
        statusLabel.foreground = statusColor
        durationLabel.text = durationText
        detailsLabel.text = detailsText
        stateLabel.text = message
        cardLayout.show(contentPanel, STATE_EMPTY)
    }

    private class HeadersTableModel : AbstractTableModel() {
        private val rows = mutableListOf<Pair<String, String>>()

        override fun getRowCount(): Int = rows.size

        override fun getColumnCount(): Int = 2

        override fun getColumnName(column: Int): String = if (column == 0) "Header" else "Value"

        override fun getValueAt(rowIndex: Int, columnIndex: Int): String {
            val row = rows[rowIndex]
            return if (columnIndex == 0) row.first else row.second
        }

        fun setHeaders(headers: Map<String, List<String>>) {
            rows.clear()
            headers.entries
                .sortedBy { it.key }
                .forEach { (key, values) -> rows += key to values.joinToString(", ") }
            fireTableDataChanged()
        }

        fun headerLineAt(rowIndex: Int): String {
            val row = rows[rowIndex]
            return "${row.first}: ${row.second}"
        }
    }

    companion object {
        private const val STATE_EMPTY = "empty"
        private const val STATE_RESPONSE = "response"
    }
}
