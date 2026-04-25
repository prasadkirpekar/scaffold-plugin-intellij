package com.scaffold.plugin.actions

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.scaffold.plugin.util.Notifications

class CreateRevisionAction : DumbAwareAction("Create Revision") {
    override fun actionPerformed(e: AnActionEvent) {
        val project = ActionSupport.project(e) ?: return
        val context = ActionSupport.selectedContext(e, project)
        if (context == null) {
            Notifications.warn(project, "Select a scaffold section file to revise.")
            return
        }

        val service = ActionSupport.service(project)
        if (!service.canAccess(context.section)) {
            Notifications.warn(project, "Section ${context.section.label} is locked.")
            return
        }
        if (!service.validateExtension(context.section, context.fileName)) {
            Notifications.warn(project, "Cannot revise unsupported file type for ${context.section.label}.")
            return
        }

        runCatching {
            val next = service.createRevision(context.section, context.fileName)
            Notifications.info(project, "Created revision: $next")
        }.onFailure { ex ->
            Notifications.error(project, "Failed to create revision: ${ex.message}")
        }
    }
}
