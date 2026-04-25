package com.scaffold.plugin.actions

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.ui.Messages
import com.scaffold.plugin.services.BacklogSyncService
import com.scaffold.plugin.util.Notifications

class MarkTaskDoneAction : DumbAwareAction("Mark Task Done") {
    override fun actionPerformed(e: AnActionEvent) {
        val project = ActionSupport.project(e) ?: return
        val taskId = Messages.showInputDialog(project, "Task ID (for example: auth/login-task.md)", "Mark Task Done", null)
        if (taskId.isNullOrBlank()) {
            return
        }

        val options = arrayOf("Backlog only", "Task files only", "Both")
        val selected = Messages.showChooseDialog(
            project,
            "Choose source to update",
            "Mark Task Done",
            null,
            options,
            options[2],
        )
        if (selected < 0) return

        val source = when (selected) {
            0 -> BacklogSyncService.MarkSource.BACKLOG
            1 -> BacklogSyncService.MarkSource.TASK_FILES
            else -> BacklogSyncService.MarkSource.BOTH
        }

        val changed = runCatching { ActionSupport.service(project).markTaskDone(taskId.trim(), source) }
            .onFailure { ex -> Notifications.error(project, "Failed to mark task done: ${ex.message}") }
            .getOrDefault(false)

        if (changed) {
            Notifications.info(project, "Task marked done: ${taskId.trim()}")
        } else {
            Notifications.warn(project, "Task not found in backlog.")
        }
    }
}
