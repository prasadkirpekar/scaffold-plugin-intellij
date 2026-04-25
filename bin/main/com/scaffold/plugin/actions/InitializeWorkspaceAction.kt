package com.scaffold.plugin.actions

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.scaffold.plugin.util.Notifications

class InitializeWorkspaceAction : DumbAwareAction("Scaffold Initialize Workspace") {
    override fun actionPerformed(e: AnActionEvent) {
        val project = ActionSupport.project(e) ?: return
        runCatching {
            ActionSupport.service(project).initializeWorkspace()
            Notifications.info(project, "Scaffold workspace initialized.")
        }.onFailure { ex ->
            Notifications.error(project, "Failed to initialize scaffold workspace: ${ex.message}")
        }
    }
}
