package com.xiay.httpendpoints.navigation

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import com.intellij.psi.PsiElement

data class GoRequestBindingInfo(
    val pathParams: List<String>,
    val queryParams: List<String>,
    val formParams: List<String>,
    val sampleJsonBody: String?
)

object GoRequestBodyResolver {
    private val bindVariablePatterns = listOf(
        Regex("""\.(?:ShouldBindJSON|BindJSON|ShouldBind|Bind|BindBodyWith)\s*\(\s*&?(\w+)"""),
        Regex("""\.Decode\s*\(\s*&?(\w+)""")
    )

    private val varTypePatterns = listOf(
        { name: String -> Regex("""var\s+$name\s+([\w.*\[\]]+)""") },
        { name: String -> Regex("""$name\s*:=\s*&?([\w.]+)\s*\{""") },
        { name: String -> Regex("""$name\s*:=\s*new\(([^)]+)\)""") }
    )

    fun resolveBindingInfo(element: PsiElement?): GoRequestBindingInfo {
        val text = element?.text ?: return GoRequestBindingInfo(emptyList(), emptyList(), emptyList(), null)
        val variableName = bindVariablePatterns.firstNotNullOfOrNull { pattern ->
            pattern.find(text)?.groupValues?.getOrNull(1)
        } ?: return GoRequestBindingInfo(emptyList(), emptyList(), emptyList(), null)

        val typeName = varTypePatterns.firstNotNullOfOrNull { factory ->
            factory(variableName).find(text)?.groupValues?.getOrNull(1)
        }?.normalizeTypeName() ?: return GoRequestBindingInfo(emptyList(), emptyList(), emptyList(), null)

        val fileText = element.containingFile?.text ?: return GoRequestBindingInfo(emptyList(), emptyList(), emptyList(), null)
        val structBody = findStructBody(fileText, typeName.substringAfterLast('.'))
        val pathParams = mutableListOf<String>()
        val queryParams = mutableListOf<String>()
        val formParams = mutableListOf<String>()

        structBody?.let { body ->
            FIELD_REGEX.findAll(body).forEach { match ->
                val fieldName = match.groupValues[1]
                val rawTag = match.groupValues.getOrElse(3) { "" }
                extractTaggedName(rawTag, "uri")?.let(pathParams::add)
                extractTaggedName(rawTag, "query")?.let(queryParams::add)
                extractTaggedName(rawTag, "form")?.let(formParams::add)
            }
        }

        val sample = buildSampleElement(typeName, fileText, mutableSetOf())
        val sampleJson = sample?.let { GsonBuilder().setPrettyPrinting().create().toJson(it) }
        return GoRequestBindingInfo(
            pathParams = pathParams.distinct(),
            queryParams = queryParams.distinct(),
            formParams = formParams.distinct(),
            sampleJsonBody = sampleJson
        )
    }

    private fun buildSampleElement(typeName: String, fileText: String, visited: MutableSet<String>): JsonElement? {
        val normalized = typeName.normalizeTypeName()
        when {
            normalized.isBlank() -> return null
            normalized in STRING_TYPES -> return JsonPrimitive("")
            normalized in BOOLEAN_TYPES -> return JsonPrimitive(false)
            normalized in NUMBER_TYPES -> return JsonPrimitive(0)
            normalized.startsWith("[]") || normalized.startsWith("[...") -> return JsonArray()
            normalized.startsWith("map[") -> return JsonObject()
            normalized == "interface{}" || normalized == "any" -> return JsonObject()
        }

        val simpleName = normalized.substringAfterLast('.')
        if (!visited.add(simpleName)) {
            return JsonObject()
        }

        val structBody = findStructBody(fileText, simpleName) ?: return fallbackElement(simpleName)
        val result = JsonObject()
        FIELD_REGEX.findAll(structBody).forEach { match ->
            val fieldName = match.groupValues[1]
            val fieldType = match.groupValues[2].normalizeTypeName()
            val rawTag = match.groupValues.getOrElse(3) { "" }
            val jsonName = extractJsonName(fieldName, rawTag) ?: return@forEach
            buildSampleElement(fieldType, fileText, visited)?.let { result.add(jsonName, it) }
        }
        visited.remove(simpleName)
        return result
    }

    private fun findStructBody(fileText: String, typeName: String): String? {
        val pattern = Regex("""type\s+$typeName\s+struct\s*\{([\s\S]*?)\n\}""")
        return pattern.find(fileText)?.groupValues?.getOrNull(1)
    }

    private fun extractJsonName(fieldName: String, rawTag: String): String? {
        val tagged = extractTaggedName(rawTag, "json")
        return when {
            tagged == "-" -> null
            !tagged.isNullOrBlank() -> tagged
            fieldName.firstOrNull()?.isLowerCase() == true -> null
            else -> fieldName
        }
    }

    private fun extractTaggedName(rawTag: String, tagName: String): String? {
        val tagMatch = Regex("""$tagName:\"([^\"]+)\"""").find(rawTag)
        return tagMatch?.groupValues?.getOrNull(1)?.substringBefore(',')
            ?.takeUnless { it == "-" || it.isBlank() }
    }

    private fun fallbackElement(typeName: String): JsonElement {
        return when (typeName) {
            "Time", "time.Time", "UUID", "uuid.UUID" -> JsonPrimitive("")
            else -> JsonObject()
        }
    }

    private fun String.normalizeTypeName(): String {
        return trim()
            .removePrefix("*")
            .removePrefix("[]*")
            .removePrefix("[]")
            .removePrefix("...")
    }

    private val FIELD_REGEX = Regex("""(?m)^\s*([A-Za-z_][A-Za-z0-9_]*)\s+([^\s`]+)(?:\s+`([^`]+)`)?""")
    private val STRING_TYPES = setOf("string", "Time", "time.Time", "UUID", "uuid.UUID")
    private val BOOLEAN_TYPES = setOf("bool")
    private val NUMBER_TYPES = setOf(
        "int", "int8", "int16", "int32", "int64",
        "uint", "uint8", "uint16", "uint32", "uint64",
        "float32", "float64"
    )
}
