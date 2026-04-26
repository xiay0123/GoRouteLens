package com.xiay.httpendpoints.ui

data class EndpointRequestDraft(
    var baseUrl: String = "http://localhost:8080",
    var method: String = "GET",
    var path: String = "",
    var pathParams: String = "",
    var queryParams: String = "",
    var formParams: String = "",
    var authType: String = "None",
    var bearerToken: String = "",
    var basicUsername: String = "",
    var basicPassword: String = "",
    var headers: String = "",
    var body: String = ""
)
