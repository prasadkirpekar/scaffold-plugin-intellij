package com.scaffold.plugin.actions

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.scaffold.plugin.util.Notifications

class CreateRevisionAction : DumbAwareAction("Create Revision") {
    override fun update(e: AnActionEvent) {
        val project = ActionSupport.project(e)
        if (project == null) {
            e.presentation.isEnabled = false
            return
        }
        val context = ActionSupport.selectedContext(e, project)
        val gate = ActionSupport.gateRevision(ActionSupport.service(project), context)
        e.presentation.isEnabled = gate.enabled
        e.presentation.description = gate.reason ?: "Create a new revision for selected file"
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = ActionSupport.project(e) ?: return
        val context = ActionSupport.selectedContext(e, project)
        val service = ActionSupport.service(project)
        val gate = ActionSupport.gateRevision(service, context)
        if (!gate.enabled) {
            Notifications.warn(project, gate.reason ?: "Unable to create revision")
            return
        }

        val selected = context!!

        runCatching {
            val next = service.createRevision(selected.section, selected.fileName)
            Notifications.info(project, "Revision created: $next")
        }.onFailure { ex ->
            Notifications.error(project, "Failed to create revision for '${selected.fileName}' in ${selected.section.label}: ${ex.message}")
        }
    }
}
