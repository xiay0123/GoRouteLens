package com.xiay.httpendpoints.http

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.Service
import com.intellij.openapi.project.Project
import com.xiay.httpendpoints.http.model.HttpRequestData
import com.xiay.httpendpoints.http.model.HttpResponseData
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

@Service(Service.Level.PROJECT)
class HttpRequestExecutionService(private val project: Project) {
    private val client = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build()

    fun execute(requestData: HttpRequestData, onSuccess: (HttpResponseData) -> Unit, onError: (Throwable) -> Unit) {
        ApplicationManager.getApplication().executeOnPooledThread {
            try {
                val startedAt = System.nanoTime()
                val builder = HttpRequest.newBuilder()
                    .uri(URI.create(requestData.url))
                    .timeout(Duration.ofSeconds(30))

                requestData.headers.forEach { (key, value) ->
                    builder.header(key, value)
                }

                val body = requestData.body.orEmpty()
                val method = requestData.method.uppercase()
                when {
                    method == "GET" || method == "DELETE" && body.isBlank() -> builder.method(method, HttpRequest.BodyPublishers.noBody())
                    body.isBlank() -> builder.method(method, HttpRequest.BodyPublishers.noBody())
                    else -> builder.method(method, HttpRequest.BodyPublishers.ofString(body))
                }

                val response = client.send(builder.build(), HttpResponse.BodyHandlers.ofString())
                val durationMillis = (System.nanoTime() - startedAt) / 1_000_000
                val responseData = HttpResponseData(
                    statusCode = response.statusCode(),
                    durationMillis = durationMillis,
                    headers = response.headers().map(),
                    body = response.body()
                )

                ApplicationManager.getApplication().invokeLater {
                    onSuccess(responseData)
                }
            } catch (t: Throwable) {
                ApplicationManager.getApplication().invokeLater {
                    onError(t)
                }
            }
        }
    }
}
