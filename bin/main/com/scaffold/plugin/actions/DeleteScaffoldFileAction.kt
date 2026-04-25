package com.scaffold.plugin.actions

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.ui.Messages
import com.scaffold.plugin.domain.FileStatus
import com.scaffold.plugin.util.Notifications

class DeleteScaffoldFileAction : DumbAwareAction("Delete") {
    override fun actionPerformed(e: AnActionEvent) {
        val project = ActionSupport.project(e) ?: return
        val context = ActionSupport.selectedContext(e, project)
        if (context == null) {
            Notifications.warn(project, "Select a scaffold file to delete.")
            return
        }

        val service = ActionSupport.service(project)
        if (!service.canAccess(context.section)) {
            Notifications.warn(project, "Section ${context.section.label} is locked.")
            return
        }
        if (service.status(context.section, context.fileName) == FileStatus.finalized) {
            Notifications.warn(project, "Finalized files are locked from delete in Scaffold actions.")
            return
        }

        val confirm = Messages.showYesNoDialog(
            project,
            "Delete ${context.fileName}?",
            "Delete Scaffold File",
            null,
        )
        if (confirm != Messages.YES) {
            return
        }

        runCatching {
            service.delete(context.section, context.fileName)
            Notifications.info(project, "Deleted ${context.fileName}.")
        }.onFailure { ex ->
            Notifications.error(project, "Failed to delete file: ${ex.message}")
        }
    }
}
