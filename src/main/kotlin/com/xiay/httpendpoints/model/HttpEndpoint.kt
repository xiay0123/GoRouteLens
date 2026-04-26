package com.xiay.httpendpoints.model

import com.intellij.psi.PsiElement

data class HttpEndpoint(
    val method: String,
    val path: String,
    val handlerName: String,
    val routeFile: String,
    val routeOffset: Int,
    val handlerFile: String? = null,
    val handlerOffset: Int? = null,
    val pathParams: List<String> = emptyList(),
    val queryParams: List<String> = emptyList(),
    val formParams: List<String> = emptyList(),
    val sampleRequestBody: String? = null,
    val framework: Framework,
    val description: String? = null,
    val psiElement: PsiElement
) {
    val id: String
        get() = "${framework.name}:${method}:${path}"

    val displayText: String
        get() = "${method.padEnd(6)} ${path}"

    val navigationFile: String
        get() = handlerFile ?: routeFile

    val navigationOffset: Int
        get() = handlerOffset ?: routeOffset

    enum class Framework {
        STD_HTTP,
        GIN,
        ECHO,
        SWAGGER;

        val displayName: String
            get() = when (this) {
                STD_HTTP -> "Standard HTTP"
                GIN -> "Gin"
                ECHO -> "Echo"
                SWAGGER -> "Swagger"
            }
    }
}
