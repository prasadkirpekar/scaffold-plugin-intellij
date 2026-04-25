package com.scaffold.plugin.services

import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import com.intellij.testFramework.LightVirtualFile
import com.scaffold.plugin.domain.OutputMode
import com.scaffold.plugin.domain.Section
import java.nio.file.Files
import java.awt.datatransfer.StringSelection

class PromptService(
    private val project: Project,
    private val paths: ScaffoldPaths,
    private val settings: ScaffoldSettingsState,
) {
    private val requiredTokens = setOf(
        "{{knowledgeBaseIndexPath}}",
        "{{prdIndexPath}}",
        "{{designIndexPath}}",
        "{{engineeringPlanIndexPath}}",
        "{{readyToBuildPath}}",
    )

    fun generateTaskPlanPrompt(): String = render(settings.snapshot().taskPlanTemplate)

    fun generateCodePrompt(): String = render(settings.snapshot().codeTemplate)

    fun missingPromptInputs(): List<String> {
        val checks = listOf(
            "knowledge base index" to paths.sectionIndex(Section.KNOWLEDGE_BASE),
            "prd index" to paths.sectionIndex(Section.PRD),
            "design index" to paths.sectionIndex(Section.DESIGN),
            "engineering plan index" to paths.sectionIndex(Section.ENGINEERING_PLAN),
            "ready-to-code folder" to paths.sectionDir(Section.READY_TO_BUILD),
        )

        return checks.filter { (_, path) -> path == null || !Files.exists(path) }
            .map { it.first }
    }

    fun knownTokens(): Set<String> = requiredTokens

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
        val missing = missingPromptInputs()
        if (missing.isNotEmpty()) {
            throw IllegalStateException("Missing required scaffold artifacts: ${missing.joinToString(", ")}")
        }

        val replacements = mapOf(
            "{{knowledgeBaseIndexPath}}" to paths.toProjectRelative(paths.sectionIndex(Section.KNOWLEDGE_BASE)),
            "{{prdIndexPath}}" to paths.toProjectRelative(paths.sectionIndex(Section.PRD)),
            "{{designIndexPath}}" to paths.toProjectRelative(paths.sectionIndex(Section.DESIGN)),
            "{{engineeringPlanIndexPath}}" to paths.toProjectRelative(paths.sectionIndex(Section.ENGINEERING_PLAN)),
            "{{readyToBuildPath}}" to paths.toProjectRelative(paths.sectionDir(Section.READY_TO_BUILD)),
        )

        var output = template
        replacements.forEach { (key, value) ->
            output = output.replace(key, value)
        }
        return output
    }
}
