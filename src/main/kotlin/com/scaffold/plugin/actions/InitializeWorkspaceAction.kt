package com.scaffold.plugin.actions

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.ui.Messages
import com.scaffold.plugin.util.Notifications

class InitializeWorkspaceAction : DumbAwareAction("Scaffold Initialize Workspace") {
    override fun update(e: AnActionEvent) {
        val project = ActionSupport.project(e)
        if (project == null) {
            e.presentation.isEnabled = false
            return
        }
        val gate = ActionSupport.gateInitialize(ActionSupport.service(project))
        e.presentation.isEnabled = gate.enabled
        e.presentation.description = gate.reason ?: "Initialize Scaffold workspace"
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = ActionSupport.project(e) ?: return
        val confirm = Messages.showYesNoDialog(
            project,
            "Create local planning folders and metadata in .scaffold?",
            "Initialize Scaffold",
            "Initialize",
            "Cancel",
            null,
        )
        if (confirm != Messages.YES) return

        runCatching {
            ActionSupport.service(project).initializeWorkspace()
            Notifications.info(project, "Scaffold workspace initialized.")
        }.onFailure { ex ->
            Notifications.error(project, "Failed to initialize Scaffold: ${ex.message}")
        }
    }
}
