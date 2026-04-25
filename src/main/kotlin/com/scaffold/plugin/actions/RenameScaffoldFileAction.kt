package com.scaffold.plugin.actions

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.ui.Messages
import com.scaffold.plugin.util.Notifications

class RenameScaffoldFileAction : DumbAwareAction("Rename") {
    override fun update(e: AnActionEvent) {
        val project = ActionSupport.project(e)
        if (project == null) {
            e.presentation.isEnabled = false
            return
        }
        val context = ActionSupport.selectedContext(e, project)
        val gate = ActionSupport.gateRenameDelete(ActionSupport.service(project), context)
        e.presentation.isEnabled = gate.enabled
        e.presentation.description = gate.reason ?: "Rename selected Scaffold file"
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = ActionSupport.project(e) ?: return
        val context = ActionSupport.selectedContext(e, project)
        val service = ActionSupport.service(project)
        val gate = ActionSupport.gateRenameDelete(service, context)
        if (!gate.enabled) {
            Notifications.warn(project, gate.reason ?: "Unable to rename")
            return
        }

        val selected = context!!

        val newName = Messages.showInputDialog(project, "New name", "Rename Scaffold File", null, selected.fileName, null)
        if (newName.isNullOrBlank()) {
            return
        }
        if (!service.validateExtension(selected.section, newName)) {
            Notifications.warn(project, "Invalid extension for ${selected.section.label}.")
            return
        }

        runCatching {
            service.rename(selected.section, selected.fileName, newName.trim())
            Notifications.info(project, "Renamed to ${newName.trim()}.")
        }.onFailure { ex ->
            Notifications.error(project, "Failed to rename '${selected.fileName}' in ${selected.section.label}: ${ex.message}")
        }
    }
}
