package com.scaffold.plugin.actions

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.ui.Messages
import com.scaffold.plugin.util.Notifications

class DeleteScaffoldFileAction : DumbAwareAction("Delete") {
    override fun update(e: AnActionEvent) {
        val project = ActionSupport.project(e)
        if (project == null) {
            e.presentation.isEnabled = false
            return
        }
        val context = ActionSupport.selectedContext(e, project)
        val gate = ActionSupport.gateRenameDelete(ActionSupport.service(project), context)
        e.presentation.isEnabled = gate.enabled
        e.presentation.description = gate.reason ?: "Delete selected Scaffold file"
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = ActionSupport.project(e) ?: return
        val context = ActionSupport.selectedContext(e, project)
        val service = ActionSupport.service(project)
        val gate = ActionSupport.gateRenameDelete(service, context)
        if (!gate.enabled) {
            Notifications.warn(project, gate.reason ?: "Unable to delete")
            return
        }

        val selected = context!!

        val confirm = Messages.showYesNoDialog(
            project,
            "Delete ${selected.fileName}?",
            "Delete Scaffold File",
            null,
        )
        if (confirm != Messages.YES) {
            return
        }

        runCatching {
            service.delete(selected.section, selected.fileName)
            Notifications.info(project, "Deleted ${selected.fileName}.")
        }.onFailure { ex ->
            Notifications.error(project, "Failed to delete '${selected.fileName}' in ${selected.section.label}: ${ex.message}")
        }
    }
}
