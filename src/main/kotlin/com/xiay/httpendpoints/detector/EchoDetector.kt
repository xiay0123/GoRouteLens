package com.xiay.httpendpoints.detector

import com.goide.psi.*
import com.intellij.psi.PsiFile
import com.xiay.httpendpoints.model.HttpEndpoint
import com.xiay.httpendpoints.navigation.GoCommentDescriptionResolver
import com.xiay.httpendpoints.navigation.GoHandlerResolver
import com.xiay.httpendpoints.navigation.GoRequestBodyResolver

/**
 * Detector for Echo framework endpoints.
 *
 * Patterns detected:
 * - e.GET("/path", handler)
 * - echo.New().POST("/path", handler)
 */
class EchoDetector : EndpointDetector {

    override val framework = HttpEndpoint.Framework.ECHO

    private val httpMethods = setOf(
        "GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS", "HEAD", "CONNECT", "TRACE",
        "Any", "Static", "File"
    )

    override fun detect(file: PsiFile): List<HttpEndpoint> {
        val endpoints = mutableListOf<HttpEndpoint>()

        file.accept(object : GoRecursiveVisitor() {
            override fun visitCallExpr(o: GoCallExpr) {
                val expression = o.expression

                if (expression is GoReferenceExpression) {
                    val methodName = expression.identifier?.text?.uppercase() ?: ""

                    if (methodName in httpMethods) {
                        val qualifier = expression.qualifier as? GoExpression

                        if (isEchoRouter(qualifier)) {
                            val args = o.argumentList.expressionList

                            if (args.isNotEmpty()) {
                                val path = extractPath(args[0])

                                if (path != null) {
                                    val handlerExpression = args.getOrNull(1)
                                    val handlerTarget = handlerExpression?.let(GoHandlerResolver::resolve)
                                    val handlerName = handlerTarget?.name ?: handlerExpression?.let(::extractHandlerName) ?: "handler"
                                    val method = normalizeMethod(expression.identifier?.text ?: "")
                                    val bindingInfo = GoRequestBodyResolver.resolveBindingInfo(handlerTarget?.element)
                                    val description = GoCommentDescriptionResolver.resolve(handlerTarget?.element)

                                    endpoints.add(HttpEndpoint(
                                        method = method,
                                        path = path,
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
                                }
                            }
                        }
                    }
                }

                super.visitCallExpr(o)
            }
        })

        return endpoints
    }

    private fun isEchoRouter(expr: GoExpression?): Boolean {
        if (expr == null) return false

        return when (expr) {
            is GoReferenceExpression -> {
                val name = expr.text.lowercase()
                name.contains("echo") || name == "e" ||
                name.contains("router") || isEchoType(expr)
            }
            is GoCallExpr -> {
                val callExpr = expr.expression
                if (callExpr is GoReferenceExpression) {
                    callExpr.identifier?.text == "New" &&
                    callExpr.qualifier?.text == "echo"
                } else false
            }
            else -> false
        }
    }

    private fun isEchoType(ref: GoReferenceExpression): Boolean {
        val resolved = ref.resolve()
        if (resolved is GoVarDefinition) {
            // Try to get type - use reflection or text-based approach for compatibility
            val typeText = try {
                // New API might have different method
                resolved.getChildren().firstOrNull()?.text ?: ""
            } catch (e: Exception) {
                ""
            }
            return typeText.contains("Echo") || typeText.contains("Group")
        }
        return false
    }

    private fun extractPath(expr: GoExpression): String? {
        return when (expr) {
            is GoStringLiteral -> expr.text.trimQuotes()
            is GoReferenceExpression -> {
                val resolved = expr.resolve()
                if (resolved is GoConstDefinition) {
                    // Try to get value - handle API differences
                    try {
                        resolved.getChildren().joinToString("") { it.text }.trimQuotes()
                    } catch (e: Exception) {
                        expr.text
                    }
                } else expr.text
            }
            else -> null
        }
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
            "GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS", "HEAD", "CONNECT", "TRACE" -> name.uppercase()
            "ANY" -> "ANY"
            "STATIC", "FILE" -> "GET"
            else -> name.uppercase()
        }
    }

    private fun String.trimQuotes(): String {
        return removeSurrounding("\"").removeSurrounding("`")
    }
}
