package com.xiay.httpendpoints.navigation

import com.goide.psi.GoExpression
import com.goide.psi.GoFunctionDeclaration
import com.goide.psi.GoFunctionLit
import com.goide.psi.GoMethodDeclaration
import com.goide.psi.GoReferenceExpression
import com.goide.psi.GoVarDefinition
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil

data class HandlerTarget(
    val filePath: String,
    val offset: Int,
    val name: String?,
    val element: PsiElement
)

object GoHandlerResolver {
    fun resolve(expression: GoExpression): HandlerTarget? {
        return when (expression) {
            is GoFunctionLit -> targetFor(expression, "anonymous")
            is GoReferenceExpression -> resolveReference(expression)
            else -> null
        }
    }

    fun resolveFromComment(comment: PsiComment): HandlerTarget? {
        var sibling = comment.parent?.nextSibling
        while (sibling != null) {
            when (sibling) {
                is GoFunctionDeclaration -> return targetFor(sibling, sibling.name)
                is GoMethodDeclaration -> return targetFor(sibling, sibling.name)
            }
            sibling = sibling.nextSibling
        }
        return null
    }

    private fun resolveReference(expression: GoReferenceExpression): HandlerTarget? {
        val resolved = expression.resolve() ?: return null
        return when (resolved) {
            is GoFunctionDeclaration -> targetFor(resolved, resolved.name)
            is GoMethodDeclaration -> targetFor(resolved, resolved.name)
            is GoVarDefinition -> {
                val functionLiteral = PsiTreeUtil.findChildOfType(resolved, GoFunctionLit::class.java)
                if (functionLiteral != null) targetFor(functionLiteral, expression.identifier?.text) else null
            }
            else -> {
                val functionLiteral = PsiTreeUtil.findChildOfType(resolved, GoFunctionLit::class.java)
                if (functionLiteral != null) targetFor(functionLiteral, expression.identifier?.text) else null
            }
        }
    }

    private fun targetFor(element: PsiElement, name: String?): HandlerTarget? {
        val filePath = element.containingFile?.virtualFile?.path ?: return null
        return HandlerTarget(
            filePath = filePath,
            offset = element.textOffset,
            name = name,
            element = element
        )
    }
}
