package com.scaffold.plugin.actions

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.scaffold.plugin.util.Notifications

class GenerateCodePromptAction : DumbAwareAction("Generate Code Prompt") {
    override fun update(e: AnActionEvent) {
        val project = ActionSupport.project(e)
        if (project == null) {
            e.presentation.isEnabled = false
            return
        }
        val gate = ActionSupport.gateGeneratePrompt(ActionSupport.service(project))
        e.presentation.isEnabled = gate.enabled
        e.presentation.description = gate.reason ?: "Generate code implementation prompt"
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = ActionSupport.project(e) ?: return
        val service = ActionSupport.service(project)
        val gate = ActionSupport.gateGeneratePrompt(service)
        if (!gate.enabled) {
            Notifications.warn(project, gate.reason ?: "Missing required files for prompt generation")
            return
        }

        runCatching {
            val content = service.generateCodePrompt()
            service.outputCodePrompt(content)
            Notifications.info(project, "Code prompt generated (${service.codePromptDestination()}).")
        }.onFailure { ex ->
            Notifications.error(project, "Failed to generate code prompt: ${ex.message}")
        }
    }
}
