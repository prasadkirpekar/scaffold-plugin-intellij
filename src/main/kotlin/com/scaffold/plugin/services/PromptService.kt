package com.scaffold.plugin.services

import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import com.intellij.testFramework.LightVirtualFile
import com.scaffold.plugin.domain.OutputMode
import com.scaffold.plugin.domain.Section
import java.awt.datatransfer.StringSelection
import java.nio.file.Files

class PromptService(
    private val project: Project,
    private val paths: ScaffoldPaths,
    private val settings: ScaffoldSettingsState,
) {
    fun generateTaskPlanPrompt(): String = render(settings.snapshot().taskPlanTemplate)

    fun generateCodePrompt(): String = render(settings.snapshot().codeTemplate)

    fun emit(content: String, mode: OutputMode) {
        if (mode == OutputMode.CLIPBOARD || mode == OutputMode.BOTH) {
            CopyPasteManager.getInstance().setContents(StringSelection(content))
        }

        if (mode == OutputMode.EDITOR || mode == OutputMode.BOTH) {
            val virtual = LightVirtualFile("scaffold-prompt.md", content)
            FileEditorManager.getInstance(project).openFile(virtual, true)
        }
    }

    private fun render(template: String): String {
        val replacements = mapOf(
            "{{knowledge_base_index}}" to readFile(paths.sectionIndex(Section.KNOWLEDGE_BASE)),
            "{{prd_index}}" to readFile(paths.sectionIndex(Section.PRD)),
            "{{design_index}}" to readFile(paths.sectionIndex(Section.DESIGN)),
            "{{engineering_plan_index}}" to readFile(paths.sectionIndex(Section.ENGINEERING_PLAN)),
            "{{backlog}}" to readFile(paths.backlogFile()),
            "{{task_files}}" to readTaskFiles(),
        )

        var output = template
        replacements.forEach { (key, value) ->
            output = output.replace(key, value)
        }
        return output
    }

    private fun readTaskFiles(): String {
        val dir = paths.sectionDir(Section.READY_TO_BUILD) ?: return ""
        if (!Files.exists(dir)) {
            return ""
        }

        return Files.list(dir).use { stream ->
            stream.filter { Files.isRegularFile(it) }
                .filter { it.fileName.toString().endsWith(".md") }
                .filter { it.fileName.toString() != "index.md" && it.fileName.toString() != "backlog.md" }
                .sorted(compareBy { it.fileName.toString() })
                .map { path ->
                    "## ${path.fileName}\n" + Files.readString(path)
                }
                .toList()
                .joinToString("\n\n")
        }
    }

    private fun readFile(path: java.nio.file.Path?): String {
        if (path == null || !Files.exists(path)) {
            return ""
        }
        return Files.readString(path)
    }
}
