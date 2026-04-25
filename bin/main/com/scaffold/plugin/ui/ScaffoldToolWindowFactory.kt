package com.scaffold.plugin.ui

import com.intellij.icons.AllIcons
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.fileEditor.ex.FileEditorManagerEx
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.treeStructure.Tree
import com.intellij.util.ui.JBUI
import com.scaffold.plugin.domain.FileStatus
import com.scaffold.plugin.domain.Section
import com.scaffold.plugin.services.ScaffoldProjectService
import com.scaffold.plugin.util.Notifications
import java.awt.BorderLayout
import java.nio.file.Files
import java.nio.file.Path
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.AbstractAction
import javax.swing.Box
import javax.swing.BoxLayout
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.JToggleButton
import javax.swing.JTree
import javax.swing.KeyStroke
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeCellRenderer
import javax.swing.tree.DefaultTreeModel

class ScaffoldToolWindowFactory : ToolWindowFactory {
    private data class NodeData(val displayName: String, val relativePath: String, val isDirectory: Boolean)

    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        val service = ScaffoldProjectService.getInstance(project)
        val sectionsContainer = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            border = JBUI.Borders.empty(8)
        }

        Section.entries.forEach { section ->
            val tree = Tree(buildModel(service, section))
            tree.isRootVisible = true
            tree.showsRootHandles = true
            tree.cellRenderer = StatusRenderer(service, section)
            installOpenFileHandlers(project, service, section, tree)

            val treePanel = JPanel(BorderLayout()).apply {
                border = JBUI.Borders.empty(4, 8)
                add(JBScrollPane(tree), BorderLayout.CENTER)
            }

            sectionsContainer.add(createCollapsibleSection(section.label, treePanel))
            sectionsContainer.add(Box.createVerticalStrut(6))
        }

        val content = toolWindow.contentManager.factory.createContent(JBScrollPane(sectionsContainer), "", false)
        toolWindow.contentManager.addContent(content)
    }

    private fun createCollapsibleSection(title: String, content: JComponent): JComponent {
        val container = JPanel(BorderLayout())
        val toggle = JToggleButton("▼ $title", true).apply {
            horizontalAlignment = JToggleButton.LEFT
            border = JBUI.Borders.empty(4, 6)
            isFocusPainted = false
        }

        toggle.addActionListener {
            content.isVisible = toggle.isSelected
            toggle.text = if (toggle.isSelected) "▼ $title" else "▶ $title"
            container.revalidate()
            container.repaint()
        }

        container.border = JBUI.Borders.customLine(JBUI.CurrentTheme.CustomFrameDecorations.separatorForeground())
        container.add(toggle, BorderLayout.NORTH)
        container.add(content, BorderLayout.CENTER)
        return container
    }

    private fun installOpenFileHandlers(
        project: Project,
        service: ScaffoldProjectService,
        section: Section,
        tree: Tree,
    ) {
        tree.addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent) {
                if (e.clickCount == 1 && e.button == MouseEvent.BUTTON1) {
                    openSelectedFile(project, service, section, tree)
                }
            }
        })

        tree.inputMap.put(KeyStroke.getKeyStroke("ENTER"), "scaffold.openFile")
        tree.actionMap.put("scaffold.openFile", object : AbstractAction() {
            override fun actionPerformed(e: java.awt.event.ActionEvent?) {
                openSelectedFile(project, service, section, tree)
            }
        })
    }

    private fun openSelectedFile(
        project: Project,
        service: ScaffoldProjectService,
        section: Section,
        tree: Tree,
    ) {
        val node = tree.lastSelectedPathComponent as? DefaultMutableTreeNode ?: return
        val data = node.userObject as? NodeData ?: return
        if (data.isDirectory) return

        val sectionDir = service.sectionDirectory(section) ?: return
        val target = sectionDir.resolve(data.relativePath)
        if (!Files.exists(target)) return

        val virtualFile = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(target)
        if (virtualFile == null) {
            Notifications.warn(project, "Could not open file: ${data.relativePath}")
            return
        }

        FileEditorManagerEx.getInstanceEx(project).openFile(virtualFile, true)
        val editable = service.isEditable(section, data.relativePath)
        FileDocumentManager.getInstance().getDocument(virtualFile)?.setReadOnly(!editable)
        if (!editable) {
            Notifications.info(project, "Opened read-only: ${data.displayName}")
        }
    }

    private fun buildModel(service: ScaffoldProjectService, section: Section): DefaultTreeModel {
        val progress = service.sectionProgress()
        val accessible = progress.isAccessible(section)
        val finalized = progress.finalizedBySection[section] ?: 0
        val files = if (accessible) service.listFiles(section) else emptyList()

        val rootTitle = if (accessible) {
            "${section.label} ($finalized/${files.size} finalized)"
        } else {
            "${section.label} (locked)"
        }
        val root = DefaultMutableTreeNode(rootTitle)

        if (accessible) {
            val sectionDir = service.sectionDirectory(section)
            if (sectionDir != null && Files.exists(sectionDir)) {
                val children = Files.list(sectionDir).use { stream ->
                    stream.sorted(compareBy { it.fileName.toString() }).toList()
                }
                children.forEach { child ->
                    val rel = sectionDir.relativize(child).toString().replace('\\', '/')
                    if (rel == "index.md" || rel == "backlog.md") {
                        return@forEach
                    }
                    root.add(buildPathNode(sectionDir, child, rel))
                }
            }
        }
        return DefaultTreeModel(root)
    }

    private fun buildPathNode(sectionDir: Path, path: Path, relativePath: String): DefaultMutableTreeNode {
        val isDir = Files.isDirectory(path)
        val data = NodeData(path.fileName.toString(), relativePath, isDir)
        val node = DefaultMutableTreeNode(data)
        if (isDir) {
            Files.list(path).use { stream ->
                stream.sorted(compareBy { it.fileName.toString() }).forEach { child ->
                    val childRel = sectionDir.relativize(child).toString().replace('\\', '/')
                    if (childRel == "index.md" || childRel == "backlog.md") {
                        return@forEach
                    }
                    node.add(buildPathNode(sectionDir, child, childRel))
                }
            }
        }
        return node
    }

    private class StatusRenderer(
        private val service: ScaffoldProjectService,
        private val section: Section,
    ) : DefaultTreeCellRenderer() {
        override fun getTreeCellRendererComponent(
            tree: JTree?,
            value: Any?,
            sel: Boolean,
            expanded: Boolean,
            leaf: Boolean,
            row: Int,
            hasFocus: Boolean,
        ) = super.getTreeCellRendererComponent(tree, value, sel, expanded, leaf, row, hasFocus).also {
            val node = value as? DefaultMutableTreeNode ?: return@also
            val data = node.userObject as? NodeData
            if (data == null) {
                text = node.userObject?.toString() ?: ""
                return@also
            }

            text = data.displayName
            if (data.isDirectory) {
                icon = AllIcons.Nodes.Folder
                return@also
            }

            when (service.status(section, data.relativePath)) {
                FileStatus.finalized -> icon = AllIcons.Nodes.Locked
                FileStatus.editing -> icon = AllIcons.Actions.Edit
            }
        }
    }
}
