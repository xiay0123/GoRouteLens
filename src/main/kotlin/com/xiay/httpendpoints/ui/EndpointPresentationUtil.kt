package com.xiay.httpendpoints.ui

import com.intellij.icons.AllIcons
import com.intellij.ui.JBColor
import com.xiay.httpendpoints.model.HttpEndpoint
import javax.swing.Icon

object EndpointPresentationUtil {
    fun methodIcon(method: String): Icon = when (method.uppercase()) {
        "GET" -> AllIcons.Actions.Download
        "POST" -> AllIcons.Actions.Upload
        "PUT", "PATCH" -> AllIcons.Actions.Edit
        "DELETE" -> AllIcons.Actions.Cancel
        "ANY" -> AllIcons.Webreferences.Server
        else -> AllIcons.Webreferences.Server
    }

    fun methodColor(method: String): JBColor = when (method.uppercase()) {
        "GET" -> JBColor(0x2E7D32, 0x6FBF73)
        "POST" -> JBColor(0x1565C0, 0x6CA6FF)
        "PUT", "PATCH" -> JBColor(0xEF6C00, 0xFFB86C)
        "DELETE" -> JBColor(0xC62828, 0xFF6B6B)
        else -> JBColor.foreground() as JBColor
    }

    fun statusColor(statusCode: Int): JBColor = when (statusCode) {
        in 200..299 -> JBColor(0x2E7D32, 0x6FBF73)
        in 300..399 -> JBColor(0x1565C0, 0x6CA6FF)
        in 400..499 -> JBColor(0xEF6C00, 0xFFB86C)
        in 500..599 -> JBColor(0xC62828, 0xFF6B6B)
        else -> JBColor.foreground() as JBColor
    }

    fun secondaryText(): JBColor = JBColor(0x6B6B6B, 0x909090)

    fun normalizedDescription(text: String?): String? {
        val normalized = text
            ?.lineSequence()
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.joinToString(" ")
            ?.replace(Regex("""\s+"""), " ")
            ?.trim()
        return normalized?.takeIf { it.isNotEmpty() }
    }

    fun previewDescription(text: String?, maxLength: Int = 88): String? {
        val normalized = normalizedDescription(text) ?: return null
        return if (normalized.length <= maxLength) normalized else normalized.take(maxLength - 1).trimEnd() + "…"
    }

    fun summaryText(endpoint: HttpEndpoint): String {
        val parts = mutableListOf<String>()
        parts += endpoint.handlerName
        if (endpoint.pathParams.isNotEmpty()) parts += countLabel(endpoint.pathParams.size, "path param")
        if (endpoint.queryParams.isNotEmpty()) parts += countLabel(endpoint.queryParams.size, "query param")
        if (endpoint.formParams.isNotEmpty()) parts += countLabel(endpoint.formParams.size, "form param")
        if (endpoint.sampleRequestBody != null) parts += "JSON body"
        return parts.joinToString("  •  ")
    }

    private fun countLabel(count: Int, singular: String): String {
        return if (count == 1) "1 $singular" else "$count ${singular}s"
    }
}
