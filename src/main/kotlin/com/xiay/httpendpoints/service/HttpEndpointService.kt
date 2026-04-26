package com.xiay.httpendpoints.service

import com.intellij.util.messages.Topic
import com.xiay.httpendpoints.model.HttpEndpoint

/**
 * Service for managing HTTP endpoints detection and caching.
 */
interface HttpEndpointService {

    /**
     * Get all detected HTTP endpoints in the project.
     */
    fun getEndpoints(): List<HttpEndpoint>

    /**
     * Refresh the endpoint cache.
     */
    fun refresh()

    /**
     * Get endpoints by framework.
     */
    fun getEndpointsByFramework(framework: HttpEndpoint.Framework): List<HttpEndpoint>

    /**
     * Search endpoints by path pattern.
     */
    fun searchEndpoints(query: String): List<HttpEndpoint>

    /**
     * Listener for endpoint changes.
     */
    interface EndpointsChangedListener {
        fun endpointsChanged()
    }

    companion object {
        val ENDPOINTS_CHANGED_TOPIC: Topic<EndpointsChangedListener> = Topic.create(
            "HTTP Endpoints Changed",
            EndpointsChangedListener::class.java
        )
    }
}
