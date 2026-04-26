package com.xiay.httpendpoints.detector

import com.goide.psi.GoBinaryExpr
import com.goide.psi.GoCallExpr
import com.goide.psi.GoConstDefinition
import com.goide.psi.GoExpression
import com.goide.psi.GoFunctionLit
import com.goide.psi.GoRecursiveVisitor
import com.goide.psi.GoReferenceExpression
import com.goide.psi.GoStringLiteral
import com.intellij.openapi.diagnostic.Logger
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import com.xiay.httpendpoints.model.HttpEndpoint
import com.xiay.httpendpoints.navigation.GoCommentDescriptionResolver
import com.xiay.httpendpoints.navigation.GoHandlerResolver
import com.xiay.httpendpoints.navigation.GoRequestBodyResolver

class GinDetector : EndpointDetector {

    override val framework = HttpEndpoint.Framework.GIN

    private val httpMethods = setOf(
        "GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS", "HEAD",
        "Any", "Static", "StaticFS", "StaticFile"
    )

    override fun detect(file: PsiFile): List<HttpEndpoint> {
        val endpoints = mutableListOf<HttpEndpoint>()
        val prefixCache = mutableMapOf<PsiElement, String?>()

        file.accept(object : GoRecursiveVisitor() {
            override fun visitCallExpr(o: GoCallExpr) {
                val expression = o.expression as? GoReferenceExpression ?: return super.visitCallExpr(o)
                val methodName = expression.identifier?.text ?: return super.visitCallExpr(o)
                if (methodName.uppercase() !in httpMethods) {
                    return super.visitCallExpr(o)
                }

                val qualifier = expression.qualifier as? GoExpression
                val prefix = resolveQualifierPrefix(qualifier, prefixCache) ?: return super.visitCallExpr(o)
                val args = o.argumentList.expressionList
                val routePath = args.firstOrNull()?.let(::extractPath) ?: return super.visitCallExpr(o)
                val fullPath = joinPaths(prefix, routePath)
                val handlerExpression = args.getOrNull(1)
                val handlerTarget = handlerExpression?.let(GoHandlerResolver::resolve)
                val handlerName = handlerTarget?.name ?: handlerExpression?.let(::extractHandlerName) ?: "handler"
                val bindingInfo = GoRequestBodyResolver.resolveBindingInfo(handlerTarget?.element)
                val description = GoCommentDescriptionResolver.resolve(handlerTarget?.element)

                endpoints.add(HttpEndpoint(
                    method = normalizeMethod(methodName),
                    path = fullPath,
                    handlerName = handlerName,
                    routeFile = file.virtualFile?.path ?: "",
                    routeOffset = o.textOffset,
                    handlerFile = handlerTarget?.filePath,
                    handlerOffset = handlerTarget?.offset,
                    pathParams = bindingInfo.pathParams,
                    queryParams = bindingInfo.queryParams,
                    formParams = bindingInfo.formParams,
                    sampleRequestBody = bindingInfo.sampleJsonBody,
                    framework = framework,
                    description = description,
                    psiElement = o
                ))

                super.visitCallExpr(o)
            }
        })

        return endpoints
    }

    private fun resolveQualifierPrefix(
        expression: GoExpression?,
        cache: MutableMap<PsiElement, String?>
    ): String? {
        return when (expression) {
            null -> null
            is GoCallExpr -> if (isGinRootCall(expression)) "" else resolveGroupCallPrefix(expression, cache)
            is GoReferenceExpression -> {
                val resolved = expression.resolve()
                when {
                    resolved != null -> cache.getOrPut(resolved) {
                        resolveDefinitionPrefix(resolved, cache)
                            ?: extractInitializerCall(resolved)?.let { initializer ->
                                when {
                                    isGinRootCall(initializer) -> ""
                                    isGroupCall(initializer) -> resolveGroupCallPrefix(initializer, cache)
                                    else -> null
                                }
                            }
                            ?: if (isKnownRootName(expression.text)) "" else null
                    }
                    isKnownRootName(expression.text) -> ""
                    else -> null
                }
            }
            else -> null
        }
    }

    private fun resolveDefinitionPrefix(
        element: PsiElement,
        cache: MutableMap<PsiElement, String?>
    ): String? {
        val initializer = extractInitializerCall(element) ?: return null
        return when {
            isGinRootCall(initializer) -> ""
            isGroupCall(initializer) -> resolveGroupCallPrefix(initializer, cache)
            else -> null
        }
    }

    private fun extractInitializerCall(element: PsiElement): GoCallExpr? {
        val directCall = PsiTreeUtil.findChildrenOfType(element, GoCallExpr::class.java)
            .firstOrNull { isGinRootCall(it) || isGroupCall(it) }
        if (directCall != null) {
            return directCall
        }

        var cursor: PsiElement? = element
        repeat(4) {
            cursor = cursor?.parent
            val candidate = cursor ?: return@repeat
            val call = PsiTreeUtil.findChildrenOfType(candidate, GoCallExpr::class.java)
                .firstOrNull { isGinRootCall(it) || isGroupCall(it) }
            if (call != null) {
                return call
            }
        }
        return null
    }

    private fun resolveGroupCallPrefix(
        callExpr: GoCallExpr,
        cache: MutableMap<PsiElement, String?>
    ): String? {
        if (!isGroupCall(callExpr)) return null
        val expression = callExpr.expression as? GoReferenceExpression ?: return null
        val parentPrefix = resolveQualifierPrefix(expression.qualifier as? GoExpression, cache) ?: return null
        val groupPath = callExpr.argumentList.expressionList.firstOrNull()?.let(::extractPath) ?: ""
        return joinPaths(parentPrefix, groupPath)
    }

    private fun isGroupCall(callExpr: GoCallExpr): Boolean {
        val expression = callExpr.expression as? GoReferenceExpression ?: return false
        return expression.identifier?.text == "Group"
    }

    private fun isGinRootCall(callExpr: GoCallExpr): Boolean {
        val expression = callExpr.expression as? GoReferenceExpression ?: return false
        val name = expression.identifier?.text ?: return false
        val qualifier = expression.qualifier?.text ?: return false
        return qualifier == "gin" && name in setOf("New", "Default")
    }

    private fun isKnownRootName(name: String): Boolean {
        val normalized = name.lowercase()
        return normalized == "r" || normalized == "g" || normalized.contains("router") || normalized.contains("engine")
    }

    private fun joinPaths(prefix: String, path: String): String {
        if (prefix.isBlank()) {
            return normalizePath(path)
        }
        if (path.isBlank()) {
            return normalizePath(prefix)
        }
        return normalizePath("${prefix.trimEnd('/')}/${path.trimStart('/')}")
    }

    private fun normalizePath(path: String): String {
        val normalized = path.trim().ifBlank { "/" }
        val withLeadingSlash = if (normalized.startsWith('/')) normalized else "/$normalized"
        return withLeadingSlash.replace(Regex("/{2,}"), "/")
    }

    private fun extractPath(expr: GoExpression): String? {
        return when (expr) {
            is GoStringLiteral -> expr.text.trimQuotes()
            is GoReferenceExpression -> extractReferencePath(expr)
            is GoBinaryExpr -> extractBinaryPath(expr)
            else -> null
        }
    }

    private fun extractReferencePath(expr: GoReferenceExpression): String? {
        val resolved = expr.resolve()
        return when (resolved) {
            is GoConstDefinition -> {
                try {
                    val valueExpr = PsiTreeUtil.findChildOfAnyType(
                        resolved,
                        GoStringLiteral::class.java,
                        GoBinaryExpr::class.java,
                        GoReferenceExpression::class.java
                    )
                    when (valueExpr) {
                        is GoExpression -> extractPath(valueExpr)
                        else -> resolved.getChildren().joinToString("") { it.text }.trimQuotes().takeIf { it.startsWith("/") || it.isEmpty() }
                    }
                } catch (e: Exception) {
                    LOG.warn("Failed to resolve const path from ${expr.text}", e)
                    expr.text.takeIf { it.startsWith("/") || it.isEmpty() }
                }
            }
            else -> expr.text.takeIf { it.startsWith("/") || it.isEmpty() }
        }
    }

    private fun extractBinaryPath(expr: GoBinaryExpr): String? {
        val left = expr.left as? GoExpression ?: return null
        val right = expr.right as? GoExpression ?: return null
        val leftPath = extractPath(left) ?: return null
        val rightPath = extractPath(right) ?: return null
        return leftPath + rightPath
    }

    private fun extractHandlerName(expr: GoExpression): String? {
        return when (expr) {
            is GoReferenceExpression -> expr.identifier?.text
            is GoFunctionLit -> "anonymous"
            is GoCallExpr -> expr.expression?.text
            else -> null
        }
    }

    private fun normalizeMethod(name: String): String {
        return when (name.uppercase()) {
            "GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS", "HEAD" -> name.uppercase()
            "ANY" -> "ANY"
            "STATIC", "STATICFS", "STATICFILE" -> "GET"
            else -> name.uppercase()
        }
    }

    private fun String.trimQuotes(): String {
        return removeSurrounding("\"").removeSurrounding("`")
    }

    companion object {
        private val LOG = Logger.getInstance(GinDetector::class.java)
    }
}
