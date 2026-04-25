package com.scaffold.plugin.actions

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.project.Project
import com.scaffold.plugin.domain.FileStatus
import com.scaffold.plugin.domain.Section
import com.scaffold.plugin.services.ScaffoldProjectService
import java.nio.file.Paths

data class ScaffoldFileContext(
    val section: Section,
    val fileName: String,
)

data class ActionGate(
    val enabled: Boolean,
    val reason: String? = null,
)

object ActionSupport {
    fun project(e: AnActionEvent): Project? = e.project

    fun service(project: Project): ScaffoldProjectService = ScaffoldProjectService.getInstance(project)

    fun selectedContext(e: AnActionEvent, project: Project): ScaffoldFileContext? {
        val vf = e.getData(CommonDataKeys.VIRTUAL_FILE) ?: return null
        val base = project.basePath ?: return null
        val full = Paths.get(vf.path).normalize()
        val root = Paths.get(base).normalize()
        if (!full.startsWith(root)) return null

        val rel = root.relativize(full).toString().replace('\\', '/')
        val marker = "sections/"
        val idx = rel.indexOf(marker)
        if (idx < 0) return null
        val sectionRel = rel.substring(idx + marker.length)
        val folder = sectionRel.substringBefore('/')
        val file = sectionRel.substringAfter('/', missingDelimiterValue = "")
        if (file.isBlank()) return null

        val section = Section.entries.firstOrNull { it.folderName == folder } ?: return null
        if (file.endsWith("/index.md") || file.endsWith("/backlog.md") || file == "index.md" || file == "backlog.md") return null

        return ScaffoldFileContext(section, file)
    }

    fun gateInitialize(service: ScaffoldProjectService): ActionGate {
        return if (service.isInitialized()) {
            ActionGate(enabled = false, reason = "Workspace already initialized")
        } else {
            ActionGate(enabled = true)
        }
    }

    fun gateContextAction(service: ScaffoldProjectService, context: ScaffoldFileContext?): ActionGate {
        if (context == null) return ActionGate(false, "Select a Scaffold file")
        if (!service.canAccess(context.section)) {
            return ActionGate(false, service.lockReason(context.section))
        }
        return ActionGate(true)
    }

    fun gateFinalize(service: ScaffoldProjectService, context: ScaffoldFileContext?): ActionGate {
        val base = gateContextAction(service, context)
        if (!base.enabled) return base
        val value = context!!
        if (!service.validateExtension(value.section, value.fileName)) {
            return ActionGate(false, "Unsupported file extension")
        }
        if (service.status(value.section, value.fileName) != FileStatus.editing) {
            return ActionGate(false, "Only editing files can be finalized")
        }
        return ActionGate(true)
    }

    fun gateRevision(service: ScaffoldProjectService, context: ScaffoldFileContext?): ActionGate {
        val base = gateContextAction(service, context)
        if (!base.enabled) return base
        val value = context!!
        if (!service.validateExtension(value.section, value.fileName)) {
            return ActionGate(false, "Unsupported file extension")
        }
        return ActionGate(true)
    }

    fun gateRenameDelete(service: ScaffoldProjectService, context: ScaffoldFileContext?): ActionGate {
        val base = gateContextAction(service, context)
        if (!base.enabled) return base
        val value = context!!
        if (service.status(value.section, value.fileName) == FileStatus.finalized) {
            return ActionGate(false, "Finalized files are locked in Scaffold workflow")
        }
        return ActionGate(true)
    }

    fun gateGeneratePrompt(service: ScaffoldProjectService): ActionGate {
        if (service.canGeneratePrompts()) return ActionGate(true)
        return ActionGate(false, "Missing required paths: ${service.promptMissingInputs().joinToString(", ")}")
    }
}
