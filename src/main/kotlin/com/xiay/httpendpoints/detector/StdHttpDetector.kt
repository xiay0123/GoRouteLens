package com.xiay.httpendpoints.detector

import com.goide.psi.*
import com.intellij.psi.PsiFile
import com.xiay.httpendpoints.model.HttpEndpoint
import com.xiay.httpendpoints.navigation.GoCommentDescriptionResolver
import com.xiay.httpendpoints.navigation.GoHandlerResolver
import com.xiay.httpendpoints.navigation.GoRequestBodyResolver

/**
 * Detector for standard library net/http endpoints.
 *
 * Patterns detected:
 * - http.HandleFunc("/path", handler)
 * - http.Handle("/path", handler)
 * - mux.HandleFunc("/path", handler)
 * - mux.Handle("/path", handler)
 */
class StdHttpDetector : EndpointDetector {

    override val framework = HttpEndpoint.Framework.STD_HTTP

    private val httpFunctions = setOf("HandleFunc", "Handle")

    override fun detect(file: PsiFile): List<HttpEndpoint> {
        val endpoints = mutableListOf<HttpEndpoint>()

        file.accept(object : GoRecursiveVisitor() {
            override fun visitCallExpr(o: GoCallExpr) {
                val expression = o.expression

                if (expression is GoReferenceExpression) {
                    val refName = expression.identifier?.text ?: ""

                    if (refName in httpFunctions) {
                        val qualifier = expression.qualifier?.text ?: ""

                        // Check if it's http.HandleFunc or a mux pattern
                        if (qualifier == "http" || isMuxVariable(expression.qualifier as? GoExpression)) {
                            val args = o.argumentList.expressionList
                            if (args.size >= 2) {
                                val pathArg = args[0]
                                val handlerArg = args[1]

                                val path = extractPath(pathArg)
                                val handlerTarget = GoHandlerResolver.resolve(handlerArg)
                                val handlerName = handlerTarget?.name ?: extractHandlerName(handlerArg)
                                val bindingInfo = GoRequestBodyResolver.resolveBindingInfo(handlerTarget?.element)
                                val description = GoCommentDescriptionResolver.resolve(handlerTarget?.element)

                                if (path != null) {
                                    endpoints.add(HttpEndpoint(
                                        method = "GET",
                                        path = path,
                                        handlerName = handlerName ?: "anonymous",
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

    private fun isMuxVariable(expr: GoExpression?): Boolean {
        if (expr == null) return false
        val name = expr.text.lowercase()
        return name.contains("mux") || name.contains("router") || name == "r"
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
                    } catch (_: Exception) {
                        null
                    }
                } else null
            }
            else -> null
        }
    }

    private fun extractHandlerName(expr: GoExpression): String? {
        return when (expr) {
            is GoReferenceExpression -> expr.identifier?.text
            is GoFunctionLit -> "anonymous"
            else -> null
        }
    }

    private fun String.trimQuotes(): String {
        return removeSurrounding("\"").removeSurrounding("`")
    }
}
