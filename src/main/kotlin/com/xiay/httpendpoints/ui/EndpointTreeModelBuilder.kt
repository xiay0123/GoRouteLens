package com.xiay.httpendpoints.ui

import com.xiay.httpendpoints.model.HttpEndpoint
import javax.swing.tree.DefaultMutableTreeNode

object EndpointTreeModelBuilder {
    fun buildTree(endpoints: List<HttpEndpoint>, flatMode: Boolean = false): DefaultMutableTreeNode {
        val rootNode = DefaultMutableTreeNode("HTTP Endpoints")
        if (endpoints.isEmpty()) {
            rootNode.add(DefaultMutableTreeNode("No HTTP endpoints found. Click refresh to scan."))
            return rootNode
        }

        if (flatMode) {
            endpoints.sortedWith(compareBy<HttpEndpoint> { it.method }.thenBy { it.path }).forEach {
                rootNode.add(DefaultMutableTreeNode(it))
            }
            return rootNode
        }

        val grouped = endpoints.groupBy { it.framework }
        for ((framework, frameworkEndpoints) in grouped.entries.sortedBy { it.key.ordinal }) {
            val frameworkNode = DefaultMutableTreeNode("${framework.displayName} (${frameworkEndpoints.size})")
            val byFile = frameworkEndpoints.groupBy { it.routeFile }
            for ((file, fileEndpoints) in byFile.toSortedMap()) {
                val fileName = file.substringAfterLast('/')
                val fileNode = DefaultMutableTreeNode("$fileName (${fileEndpoints.size})")
                fileEndpoints.sortedBy { it.path }.forEach { endpoint ->
                    fileNode.add(DefaultMutableTreeNode(endpoint))
                }
                frameworkNode.add(fileNode)
            }
            rootNode.add(frameworkNode)
        }
        return rootNode
    }
}
