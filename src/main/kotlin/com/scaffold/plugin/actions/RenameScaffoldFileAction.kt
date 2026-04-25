package com.scaffold.plugin.actions

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.ui.Messages
import com.scaffold.plugin.domain.FileStatus
import com.scaffold.plugin.util.Notifications

class RenameScaffoldFileAction : DumbAwareAction("Rename") {
    override fun actionPerformed(e: AnActionEvent) {
        val project = ActionSupport.project(e) ?: return
        val context = ActionSupport.selectedContext(e, project)
        if (context == null) {
            Notifications.warn(project, "Select a scaffold file to rename.")
            return
        }

        val service = ActionSupport.service(project)
        if (!service.canAccess(context.section)) {
            Notifications.warn(project, "Section ${context.section.label} is locked.")
            return
        }
        if (service.status(context.section, context.fileName) == FileStatus.finalized) {
            Notifications.warn(project, "Finalized files are locked from rename in Scaffold actions.")
            return
        }

        val newName = Messages.showInputDialog(project, "New name", "Rename Scaffold File", null, context.fileName, null)
        if (newName.isNullOrBlank()) {
            return
        }
        if (!service.validateExtension(context.section, newName)) {
            Notifications.warn(project, "Invalid extension for ${context.section.label}.")
            return
        }

        runCatching {
            service.rename(context.section, context.fileName, newName.trim())
            Notifications.info(project, "Renamed to ${newName.trim()}.")
        }.onFailure { ex ->
            Notifications.error(project, "Failed to rename file: ${ex.message}")
        }
    }
}
