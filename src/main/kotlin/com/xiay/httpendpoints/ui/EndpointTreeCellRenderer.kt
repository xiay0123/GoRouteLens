package com.xiay.httpendpoints.ui

import com.intellij.icons.AllIcons
import com.intellij.ui.ColoredTreeCellRenderer
import com.intellij.ui.SimpleTextAttributes
import com.intellij.util.ui.JBUI
import com.xiay.httpendpoints.model.HttpEndpoint
import java.awt.Component
import javax.swing.JTree
import javax.swing.tree.DefaultMutableTreeNode

class EndpointTreeCellRenderer : ColoredTreeCellRenderer() {
    init {
        ipad = JBUI.insets(4, 2)
        iconTextGap = JBUI.scale(6)
    }

    override fun customizeCellRenderer(
        tree: JTree,
        value: Any?,
        selected: Boolean,
        expanded: Boolean,
        leaf: Boolean,
        row: Int,
        hasFocus: Boolean
    ) {
        when (val userObject = (value as? DefaultMutableTreeNode)?.userObject) {
            is HttpEndpoint -> renderEndpoint(userObject)
            is String -> renderStringNode(userObject, leaf)
        }
    }

    private fun renderEndpoint(endpoint: HttpEndpoint) {
        icon = EndpointPresentationUtil.methodIcon(endpoint.method)
        append(endpoint.method.uppercase(), SimpleTextAttributes(SimpleTextAttributes.STYLE_BOLD, EndpointPresentationUtil.methodColor(endpoint.method)))
        append("  ${endpoint.path}", SimpleTextAttributes.REGULAR_ATTRIBUTES)
        EndpointPresentationUtil.previewDescription(endpoint.description)?.let { description ->
            append("  $description", SimpleTextAttributes.GRAYED_SMALL_ATTRIBUTES)
        }
        val summary = EndpointPresentationUtil.summaryText(endpoint)
        if (summary.isNotBlank()) {
            append("  $summary", SimpleTextAttributes.GRAYED_ATTRIBUTES)
        }
        val tooltipDescription = EndpointPresentationUtil.normalizedDescription(endpoint.description)
        toolTipText = listOfNotNull(
            "${endpoint.method} ${endpoint.path}",
            endpoint.framework.displayName,
            tooltipDescription
        ).joinToString("\n")
    }

    private fun renderStringNode(text: String, leaf: Boolean) {
        icon = if (leaf) AllIcons.Nodes.Field else AllIcons.Nodes.Folder
        append(text, if (leaf) SimpleTextAttributes.GRAYED_ATTRIBUTES else SimpleTextAttributes.REGULAR_BOLD_ATTRIBUTES)
    }
}
