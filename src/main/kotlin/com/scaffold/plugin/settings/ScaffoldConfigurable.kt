package com.scaffold.plugin.settings

import com.intellij.openapi.options.Configurable
import com.intellij.openapi.options.ConfigurationException
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import com.intellij.ui.components.JBTextArea
import com.intellij.ui.components.JBTextField
import com.scaffold.plugin.domain.OutputMode
import com.scaffold.plugin.services.ScaffoldPaths
import com.scaffold.plugin.services.ScaffoldSettingsState
import java.nio.file.Files
import java.awt.BorderLayout
import java.awt.GridLayout
import javax.swing.JComboBox
import javax.swing.JComponent
import javax.swing.JLabel
import javax.swing.JPanel
import javax.swing.JScrollPane

class ScaffoldConfigurable(private val project: Project) : Configurable {
    private val settings = ScaffoldSettingsState.getInstance(project)
    private val tokenRegex = Regex("\\{\\{[^}]+}}")

    private val dataFolderField = JBTextField()
    private val taskTemplateArea = JBTextArea(8, 80)
    private val taskModeCombo = JComboBox(OutputMode.entries.map { it.name }.toTypedArray())
    private val codeTemplateArea = JBTextArea(8, 80)
    private val codeModeCombo = JComboBox(OutputMode.entries.map { it.name }.toTypedArray())

    override fun getDisplayName(): String = "Scaffold"

    override fun createComponent(): JComponent {
        val root = JPanel(BorderLayout(0, 8))
        val top = JPanel(GridLayout(0, 2, 8, 8))

        top.add(JLabel("Data folder"))
        top.add(dataFolderField)

        top.add(JLabel("Task plan output mode"))
        top.add(taskModeCombo)

        top.add(JLabel("Code output mode"))
        top.add(codeModeCombo)

        root.add(top, BorderLayout.NORTH)

        val center = JPanel(GridLayout(2, 1, 8, 8))
        val taskPanel = JPanel(BorderLayout())
        taskPanel.add(JLabel("Task plan template"), BorderLayout.NORTH)
        taskPanel.add(JScrollPane(taskTemplateArea), BorderLayout.CENTER)

        val codePanel = JPanel(BorderLayout())
        codePanel.add(JLabel("Code template"), BorderLayout.NORTH)
        codePanel.add(JScrollPane(codeTemplateArea), BorderLayout.CENTER)

        center.add(taskPanel)
        center.add(codePanel)

        root.add(center, BorderLayout.CENTER)
        return root
    }

    override fun isModified(): Boolean {
        val snapshot = settings.snapshot()
        return snapshot.dataFolder != dataFolderField.text.trim() ||
            snapshot.taskPlanTemplate != taskTemplateArea.text ||
            snapshot.taskPlanOutputMode != taskModeCombo.selectedItem as String ||
            snapshot.codeTemplate != codeTemplateArea.text ||
            snapshot.codeOutputMode != codeModeCombo.selectedItem as String
    }

    override fun apply() {
        val dataFolder = dataFolderField.text.trim()
        if (dataFolder.isBlank()) {
            throw ConfigurationException("Data folder cannot be empty.")
        }

        settings.update {
            it.dataFolder = dataFolder
            it.taskPlanTemplate = taskTemplateArea.text
            it.taskPlanOutputMode = taskModeCombo.selectedItem as String
            it.codeTemplate = codeTemplateArea.text
            it.codeOutputMode = codeModeCombo.selectedItem as String
        }

        val paths = ScaffoldPaths(project, settings)
        val scaffoldRoot = paths.scaffoldRoot()
        if (scaffoldRoot == null || !Files.exists(scaffoldRoot)) {
            Messages.showWarningDialog(
                project,
                "New data folder will be created on initialization.",
                "Scaffold Settings",
            )
        }

        val unknownTokens = findUnknownTokens(taskTemplateArea.text) + findUnknownTokens(codeTemplateArea.text)
        if (unknownTokens.isNotEmpty()) {
            Messages.showWarningDialog(
                project,
                "Unknown template tokens will be left unchanged.",
                "Scaffold Settings",
            )
        }
    }

    override fun reset() {
        val snapshot = settings.snapshot()
        dataFolderField.text = snapshot.dataFolder
        taskTemplateArea.text = snapshot.taskPlanTemplate
        taskModeCombo.selectedItem = snapshot.taskPlanOutputMode
        codeTemplateArea.text = snapshot.codeTemplate
        codeModeCombo.selectedItem = snapshot.codeOutputMode
    }

    private fun findUnknownTokens(template: String): Set<String> {
        val known = setOf(
            "{{knowledgeBaseIndexPath}}",
            "{{prdIndexPath}}",
            "{{designIndexPath}}",
            "{{engineeringPlanIndexPath}}",
            "{{readyToBuildPath}}",
        )
        return tokenRegex.findAll(template).map { it.value }.filter { !known.contains(it) }.toSet()
    }
}
