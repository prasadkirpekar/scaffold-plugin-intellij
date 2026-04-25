package com.scaffold.plugin.actions

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.scaffold.plugin.util.Notifications

class GenerateTaskPlanPromptAction : DumbAwareAction("Generate Task Plan Prompt") {
    override fun actionPerformed(e: AnActionEvent) {
        val project = ActionSupport.project(e) ?: return
        runCatching {
            val service = ActionSupport.service(project)
            val content = service.generateTaskPlanPrompt()
            service.outputTaskPrompt(content)
            Notifications.info(project, "Task plan prompt generated.")
        }.onFailure { ex ->
            Notifications.error(project, "Failed to generate task plan prompt: ${ex.message}")
        }
    }
}
