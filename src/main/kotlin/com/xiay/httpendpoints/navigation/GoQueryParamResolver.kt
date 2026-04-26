package com.xiay.httpendpoints.navigation

import com.goide.psi.GoCallExpr
import com.goide.psi.GoRecursiveVisitor
import com.goide.psi.GoReferenceExpression
import com.goide.psi.GoStringLiteral
import com.intellij.psi.PsiElement

object GoQueryParamResolver {
    private val methodNames = setOf(
        "Query",
        "GetQuery",
        "DefaultQuery",
        "QueryParam",
        "FormValue",
        "URLQuery"
    )

    fun resolve(element: PsiElement?): List<String> {
        if (element == null) {
            return emptyList()
        }

        val names = linkedSetOf<String>()
        element.accept(object : GoRecursiveVisitor() {
            override fun visitCallExpr(o: GoCallExpr) {
                val expression = o.expression as? GoReferenceExpression
                val methodName = expression?.identifier?.text ?: ""
                if (methodName in methodNames) {
                    val firstArg = o.argumentList.expressionList.firstOrNull()
                    val name = (firstArg as? GoStringLiteral)?.text
                        ?.removeSurrounding("\"")
                        ?.removeSurrounding("`")
                    if (!name.isNullOrBlank()) {
                        names += name
                    }
                }
                super.visitCallExpr(o)
            }
        })
        return names.toList()
    }
}
