package com.scaffold.plugin.actions

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.scaffold.plugin.util.Notifications

class GenerateCodePromptAction : DumbAwareAction("Generate Code Prompt") {
    override fun actionPerformed(e: AnActionEvent) {
        val project = ActionSupport.project(e) ?: return
        runCatching {
            val service = ActionSupport.service(project)
            val content = service.generateCodePrompt()
            service.outputCodePrompt(content)
            Notifications.info(project, "Code prompt generated.")
        }.onFailure { ex ->
            Notifications.error(project, "Failed to generate code prompt: ${ex.message}")
        }
    }
}
