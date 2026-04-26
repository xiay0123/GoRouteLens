package com.xiay.httpendpoints.service

import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.ProjectActivity

class HttpEndpointsStartupActivity : ProjectActivity {
    override suspend fun execute(project: Project) {
        GoFileChangeListener.register(project)
        project.getService(HttpEndpointService::class.java)?.refresh()
    }
}
