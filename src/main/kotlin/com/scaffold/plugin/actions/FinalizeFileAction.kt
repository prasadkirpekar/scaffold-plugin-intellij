package com.scaffold.plugin.actions

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.ui.Messages
import com.scaffold.plugin.domain.Section
import com.scaffold.plugin.util.Notifications

class FinalizeFileAction : DumbAwareAction("Finalize File") {
    override fun update(e: AnActionEvent) {
        val project = ActionSupport.project(e)
        if (project == null) {
            e.presentation.isEnabled = false
            return
        }
        val context = ActionSupport.selectedContext(e, project)
        val gate = ActionSupport.gateFinalize(ActionSupport.service(project), context)
        e.presentation.isEnabled = gate.enabled
        e.presentation.description = gate.reason ?: "Finalize selected Scaffold file"
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = ActionSupport.project(e) ?: return
        val context = ActionSupport.selectedContext(e, project)
        val service = ActionSupport.service(project)
        val gate = ActionSupport.gateFinalize(service, context)
        if (!gate.enabled) {
            Notifications.warn(project, gate.reason ?: "Unable to finalize file")
            return
        }

        val selected = context!!
        val confirm = Messages.showYesNoDialog(
            project,
            "Finalize file '${selected.fileName}'? This marks the current version as read-only in workflow.",
            "Finalize File",
            "Finalize",
            "Cancel",
            null,
        )
        if (confirm != Messages.YES) {
            return
        }

        runCatching {
            val before = service.sectionProgress()
            service.finalizeFile(selected.section, selected.fileName)
            val after = service.sectionProgress()
            Notifications.info(project, "File finalized: ${selected.fileName}")

            val next = Section.entries.getOrNull(selected.section.ordinal + 1)
            if (next != null && !before.isAccessible(next) && after.isAccessible(next)) {
                Notifications.info(project, "${next.label} is now unlocked.")
            }
        }.onFailure { ex ->
            Notifications.error(project, "Failed to finalize file '${selected.fileName}' in ${selected.section.label}: ${ex.message}")
        }
    }
}
