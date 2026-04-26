package com.xiay.httpendpoints.navigation

import com.goide.psi.GoFunctionDeclaration
import com.goide.psi.GoMethodDeclaration
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil

object GoCommentDescriptionResolver {
    fun resolve(target: PsiElement?): String? {
        val declaration = when (target) {
            is GoFunctionDeclaration -> target
            is GoMethodDeclaration -> target
            else -> target?.let { PsiTreeUtil.getParentOfType(it, GoFunctionDeclaration::class.java, GoMethodDeclaration::class.java) }
        } ?: return null

        val commentLines = buildList {
            var sibling = declaration.prevSibling
            while (sibling != null) {
                when (sibling) {
                    is PsiComment -> add(sibling.text)
                    else -> if (sibling.text.isNotBlank()) break
                }
                sibling = sibling.prevSibling
            }
        }.asReversed()
            .flatMap { normalizeCommentLines(it) }
            .filterNot { shouldSkip(it) }

        return commentLines
            .joinToString(" ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .takeIf { it.isNotEmpty() }
    }

    private fun normalizeCommentLines(text: String): List<String> {
        return text.lineSequence()
            .map { line ->
                line.trim()
                    .removePrefix("//")
                    .removePrefix("/*")
                    .removeSuffix("*/")
                    .removePrefix("*")
                    .trim()
            }
            .toList()
    }

    private fun shouldSkip(text: String): Boolean {
        return text.isBlank() || text.startsWith("@") || text.startsWith("Package ")
    }
}
