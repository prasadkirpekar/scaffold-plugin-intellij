package com.scaffold.plugin.actions

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.scaffold.plugin.util.Notifications

class RefreshScaffoldViewAction : DumbAwareAction("Refresh") {
    override fun actionPerformed(e: AnActionEvent) {
        val project = ActionSupport.project(e) ?: return
        runCatching {
            ActionSupport.service(project).refresh()
            Notifications.info(project, "Scaffold data refreshed.")
        }.onFailure { ex ->
            Notifications.error(project, "Failed to refresh Scaffold view: ${ex.message}")
        }
    }
}
