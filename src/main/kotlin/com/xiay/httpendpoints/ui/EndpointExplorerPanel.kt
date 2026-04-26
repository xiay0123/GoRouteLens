package com.xiay.httpendpoints.ui

import com.intellij.openapi.ui.ComboBox
import com.intellij.ui.SearchTextField
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.treeStructure.Tree
import com.intellij.util.ui.JBUI
import com.xiay.httpendpoints.model.HttpEndpoint
import com.xiay.httpendpoints.model.HttpEndpoint.Framework
import java.awt.BorderLayout
import java.awt.FlowLayout
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.JPanel
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeModel
import javax.swing.tree.TreePath

class EndpointExplorerPanel(
    private val onSelectionChanged: (HttpEndpoint?) -> Unit,
    private val onNavigate: (HttpEndpoint) -> Unit,
    private val onFilterChanged: (String, Framework?, String?) -> Unit
) : JPanel(BorderLayout()) {
    private var suppressFilterEvents = false
    private val rootNode = DefaultMutableTreeNode("HTTP Endpoints")
    private val treeModel = DefaultTreeModel(rootNode)
    private val tree = Tree(treeModel)
    private val searchField = SearchTextField(true)
    private val frameworkOptions = arrayOf("All APIs", "Standard HTTP", "Gin", "Echo", "Swagger")
    private val frameworkFilter = ComboBox(frameworkOptions)
    private val methodFilter = ComboBox(arrayOf("All Methods", "GET", "POST", "PUT", "PATCH", "DELETE", "Others"))

    init {
        border = JBUI.Borders.empty(8, 8, 8, 4)
        tree.isRootVisible = false
        tree.showsRootHandles = true
        tree.cellRenderer = EndpointTreeCellRenderer()
        tree.addTreeSelectionListener {
            val endpoint = (tree.lastSelectedPathComponent as? DefaultMutableTreeNode)?.userObject as? HttpEndpoint
            onSelectionChanged(endpoint)
        }
        tree.addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent) {
                if (e.clickCount == 2) {
                    val path: TreePath? = tree.getPathForLocation(e.x, e.y)
                    val endpoint = (path?.lastPathComponent as? DefaultMutableTreeNode)?.userObject as? HttpEndpoint ?: return
                    onNavigate(endpoint)
                }
            }
        })

        val filters = JPanel(FlowLayout(FlowLayout.LEFT, JBUI.scale(8), 0)).apply {
            isOpaque = false
            add(searchField)
            add(frameworkFilter)
            add(methodFilter)
        }

        val listener = object : DocumentListener {
            override fun insertUpdate(e: DocumentEvent?) = notifyChanged()
            override fun removeUpdate(e: DocumentEvent?) = notifyChanged()
            override fun changedUpdate(e: DocumentEvent?) = notifyChanged()
            private fun notifyChanged() {
                if (!suppressFilterEvents) {
                    onFilterChanged(searchField.text.trim(), selectedFrameworkFilter(), selectedMethodFilter())
                }
            }
        }
        searchField.textEditor.document.addDocumentListener(listener)
        frameworkFilter.addActionListener {
            if (!suppressFilterEvents) {
                onFilterChanged(searchField.text.trim(), selectedFrameworkFilter(), selectedMethodFilter())
            }
        }
        methodFilter.addActionListener {
            if (!suppressFilterEvents) {
                onFilterChanged(searchField.text.trim(), selectedFrameworkFilter(), selectedMethodFilter())
            }
        }

        add(filters, BorderLayout.NORTH)
        add(JBScrollPane(tree), BorderLayout.CENTER)
    }

    fun setEndpoints(endpoints: List<HttpEndpoint>, flatMode: Boolean) {
        val model = EndpointTreeModelBuilder.buildTree(endpoints, flatMode)
        rootNode.removeAllChildren()
        while (model.childCount > 0) {
            rootNode.add(model.getChildAt(0) as DefaultMutableTreeNode)
        }
        tree.clearSelection()
        treeModel.reload()
        expandAll()
    }

    fun resetFilters() {
        suppressFilterEvents = true
        try {
            searchField.text = ""
            frameworkFilter.selectedIndex = 0
            methodFilter.selectedIndex = 0
        } finally {
            suppressFilterEvents = false
        }
    }

    fun expandAll() {
        var row = 0
        while (row < tree.rowCount) {
            tree.expandRow(row)
            row++
        }
    }

    private fun selectedFrameworkFilter(): Framework? {
        return when (frameworkFilter.selectedIndex) {
            1 -> Framework.STD_HTTP
            2 -> Framework.GIN
            3 -> Framework.ECHO
            4 -> Framework.SWAGGER
            else -> null
        }
    }

    private fun selectedMethodFilter(): String? {
        return methodFilter.selectedItem?.toString()?.takeUnless { it == "All Methods" }
    }

    fun collapseAll() {
        for (row in tree.rowCount - 1 downTo 0) {
            tree.collapseRow(row)
        }
    }
}
