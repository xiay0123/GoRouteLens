package com.xiay.httpendpoints.service

import com.goide.GoFileType
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.openapi.vfs.newvfs.BulkFileListener
import com.intellij.openapi.vfs.newvfs.events.VFileEvent

class GoFileChangeListener(private val project: Project) : BulkFileListener {

    override fun after(events: MutableList<out VFileEvent>) {
        val service = project.getService(HttpEndpointServiceImpl::class.java) ?: return
        var hasGoChanges = false

        for (event in events) {
            val file = event.file ?: continue
            if (file.fileType == GoFileType.INSTANCE) {
                service.invalidateFile(file.path)
                hasGoChanges = true
            }
        }

        if (hasGoChanges) {
            service.refresh()
        }
    }

    companion object {
        fun register(project: Project) {
            val connection = project.messageBus.connect()
            connection.subscribe(VirtualFileManager.VFS_CHANGES, GoFileChangeListener(project))
        }
    }
}
