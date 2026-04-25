package com.scaffold.plugin.actions

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.scaffold.plugin.domain.FileStatus
import com.scaffold.plugin.util.Notifications

class FinalizeFileAction : DumbAwareAction("Finalize File") {
    override fun actionPerformed(e: AnActionEvent) {
        val project = ActionSupport.project(e) ?: return
        val context = ActionSupport.selectedContext(e, project)
        if (context == null) {
            Notifications.warn(project, "Select a scaffold section file to finalize.")
            return
        }

        val service = ActionSupport.service(project)
        if (!service.canAccess(context.section)) {
            Notifications.warn(project, "Section ${context.section.label} is locked.")
            return
        }
        if (!service.validateExtension(context.section, context.fileName)) {
            Notifications.warn(project, "File type is not allowed in ${context.section.label}.")
            return
        }
        if (service.status(context.section, context.fileName) == FileStatus.finalized) {
            Notifications.warn(project, "File is already finalized.")
            return
        }

        runCatching {
            service.finalizeFile(context.section, context.fileName)
            Notifications.info(project, "${context.fileName} finalized.")
        }.onFailure { ex ->
            Notifications.error(project, "Failed to finalize file: ${ex.message}")
        }
    }
}
