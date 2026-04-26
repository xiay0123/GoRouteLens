package com.xiay.httpendpoints.http.model

data class HttpRequestData(
    val method: String,
    val url: String,
    val headers: Map<String, String>,
    val body: String?
)
