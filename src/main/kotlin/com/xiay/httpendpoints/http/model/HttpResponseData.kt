package com.xiay.httpendpoints.http.model

data class HttpResponseData(
    val statusCode: Int,
    val durationMillis: Long,
    val headers: Map<String, List<String>>,
    val body: String
)
