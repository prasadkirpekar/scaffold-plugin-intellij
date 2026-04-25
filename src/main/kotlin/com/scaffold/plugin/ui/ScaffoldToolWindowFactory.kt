package com.scaffold.plugin.ui

import com.intellij.icons.AllIcons
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.fileEditor.ex.FileEditorManagerEx
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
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
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.nio.file.Files
import java.nio.file.Path
import javax.swing.AbstractAction
import javax.swing.Box
import javax.swing.BoxLayout
import javax.swing.JComponent
import javax.swing.JMenuItem
import javax.swing.JPanel
import javax.swing.JPopupMenu
import javax.swing.JToggleButton
import javax.swing.JTree
import javax.swing.KeyStroke
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeCellRenderer
import javax.swing.tree.DefaultTreeModel

class ScaffoldToolWindowFactory : ToolWindowFactory, DumbAware {
    private data class NodeData(val displayName: String, val relativePath: String, val isDirectory: Boolean)

    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        val service = ScaffoldProjectService.getInstance(project)
        val sectionsContainer = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            border = JBUI.Borders.empty(8)
        }

        Section.entries.forEach { section ->
            val tree = Tree(buildModel(service, section))
            tree.isRootVisible = false
            tree.showsRootHandles = true
            tree.cellRenderer = StatusRenderer(service, section)
            val toggle = JToggleButton()
            toggle.text = sectionHeaderTitle(service, section)
            installTreeHandlers(project, service, section, tree, toggle)
            expandTopLevelRows(tree)

            val treePanel = JPanel(BorderLayout()).apply {
                border = JBUI.Borders.empty(4, 8)
                add(JBScrollPane(tree), BorderLayout.CENTER)
            }

            sectionsContainer.add(createCollapsibleSection(toggle, treePanel))
            sectionsContainer.add(Box.createVerticalStrut(6))
        }

        val content = toolWindow.contentManager.factory.createContent(JBScrollPane(sectionsContainer), "", false)
        toolWindow.contentManager.addContent(content)
    }

    private fun createCollapsibleSection(toggle: JToggleButton, content: JComponent): JComponent {
        val container = JPanel(BorderLayout())

        toggle.isSelected = true
        toggle.apply {
            horizontalAlignment = JToggleButton.LEFT
            border = JBUI.Borders.empty(4, 6)
            isFocusPainted = false
        }

        toggle.addActionListener {
            content.isVisible = toggle.isSelected
            val label = toggle.text.removePrefix("▼ ").removePrefix("▶ ")
            toggle.text = if (toggle.isSelected) "▼ $label" else "▶ $label"
            container.revalidate()
            container.repaint()
        }

        container.border = JBUI.Borders.customLine(JBUI.CurrentTheme.CustomFrameDecorations.separatorForeground())
        container.add(toggle, BorderLayout.NORTH)
        container.add(content, BorderLayout.CENTER)
        return container
    }

    private fun installTreeHandlers(
        project: Project,
        service: ScaffoldProjectService,
        section: Section,
        tree: Tree,
        sectionToggle: JToggleButton,
    ) {
        tree.addMouseListener(object : MouseAdapter() {
            override fun mousePressed(e: MouseEvent) = maybeShowContextMenu(e)

            override fun mouseReleased(e: MouseEvent) = maybeShowContextMenu(e)

            override fun mouseClicked(e: MouseEvent) {
                if (e.clickCount == 1 && e.button == MouseEvent.BUTTON1) {
                    val node = nodeAt(tree, e.x, e.y) ?: return
                    val data = node.userObject as? NodeData ?: return
                    if (!data.isDirectory) {
                        openNodeFile(project, service, section, data)
                    }
                }
            }

            private fun maybeShowContextMenu(e: MouseEvent) {
                if (!e.isPopupTrigger) return
                showContextMenu(project, service, section, tree, sectionToggle, e.x, e.y)
            }
        })

        tree.inputMap.put(KeyStroke.getKeyStroke("ENTER"), "scaffold.openFile")
        tree.actionMap.put("scaffold.openFile", object : AbstractAction() {
            override fun actionPerformed(e: java.awt.event.ActionEvent?) {
                val node = tree.lastSelectedPathComponent as? DefaultMutableTreeNode ?: return
                val data = node.userObject as? NodeData ?: return
                if (!data.isDirectory) {
                    openNodeFile(project, service, section, data)
                }
            }
        })
    }

    private fun showContextMenu(
        project: Project,
        service: ScaffoldProjectService,
        section: Section,
        tree: Tree,
        sectionToggle: JToggleButton,
        x: Int,
        y: Int,
    ) {
        val clickedNode = nodeAt(tree, x, y)
        if (clickedNode != null) {
            tree.selectionPath = javax.swing.tree.TreePath(clickedNode.path)
        }
        val data = clickedNode?.userObject as? NodeData
        val accessible = service.canAccess(section)
        val menu = JPopupMenu()

        if (data != null && !data.isDirectory) {
            menu.add(menuItem("Open") {
                openNodeFile(project, service, section, data)
            })
            menu.addSeparator()
        }

        if (accessible) {
            menu.add(menuItem("New File...") {
                createFileFromContext(project, service, section, tree, sectionToggle, data)
            })
            menu.add(menuItem("New Folder...") {
                createFolderFromContext(project, service, section, tree, sectionToggle, data)
            })

            if (data != null && !data.isDirectory) {
                menu.addSeparator()
                menu.add(menuItem("Create Revision") {
                    createRevisionFromContext(project, service, section, tree, sectionToggle, data)
                })
                if (service.status(section, data.relativePath) == FileStatus.editing) {
                    menu.add(menuItem("Finalize") {
                        finalizeFromContext(project, service, section, tree, sectionToggle, data)
                    })
                }

                if (service.status(section, data.relativePath) != FileStatus.finalized) {
                    menu.add(menuItem("Rename...") {
                        renameFromContext(project, service, section, tree, sectionToggle, data)
                    })
                    menu.add(menuItem("Delete") {
                        deleteFromContext(project, service, section, tree, sectionToggle, data)
                    })
                }
            }
        }

        if (!accessible) {
            menu.add(menuItem("Section is locked") {})
            menu.getComponent(0).isEnabled = false
        }

        menu.addSeparator()
        menu.add(menuItem("Refresh") {
            refreshSectionTree(service, section, tree, sectionToggle)
        })

        menu.show(tree, x, y)
    }

    private fun createFileFromContext(
        project: Project,
        service: ScaffoldProjectService,
        section: Section,
        tree: Tree,
        sectionToggle: JToggleButton,
        nodeData: NodeData?,
    ) {
        val prefix = creationBasePath(nodeData)
        val placeholder = if (prefix.isBlank()) "name.ext" else "$prefix/name.ext"
        val input = Messages.showInputDialog(project, "Enter relative file path", "New Scaffold File", null, placeholder, null)
            ?: return
        val relative = input.trim()
        if (relative.isBlank()) return

        if (!service.validateExtension(section, relative)) {
            Notifications.warn(project, "Invalid extension for ${section.label}.")
            return
        }

        runCatching {
            val created = service.createFile(section, relative)
            refreshSectionTree(service, section, tree, sectionToggle)
            openNodeFile(project, service, section, NodeData(created.substringAfterLast('/'), created, isDirectory = false))
            Notifications.info(project, "Created $created")
        }.onFailure { ex ->
            Notifications.error(project, "Failed to create file: ${ex.message}")
        }
    }

    private fun createFolderFromContext(
        project: Project,
        service: ScaffoldProjectService,
        section: Section,
        tree: Tree,
        sectionToggle: JToggleButton,
        nodeData: NodeData?,
    ) {
        val prefix = creationBasePath(nodeData)
        val placeholder = if (prefix.isBlank()) "folder-name" else "$prefix/folder-name"
        val input = Messages.showInputDialog(project, "Enter relative folder path", "New Scaffold Folder", null, placeholder, null)
            ?: return
        val relative = input.trim()
        if (relative.isBlank()) return

        runCatching {
            val created = service.createDirectory(section, relative)
            refreshSectionTree(service, section, tree, sectionToggle)
            Notifications.info(project, "Created folder $created")
        }.onFailure { ex ->
            Notifications.error(project, "Failed to create folder: ${ex.message}")
        }
    }

    private fun createRevisionFromContext(
        project: Project,
        service: ScaffoldProjectService,
        section: Section,
        tree: Tree,
        sectionToggle: JToggleButton,
        nodeData: NodeData,
    ) {
        if (!service.validateExtension(section, nodeData.relativePath)) {
            Notifications.warn(project, "Cannot revise unsupported file type for ${section.label}.")
            return
        }

        runCatching {
            val created = service.createRevision(section, nodeData.relativePath)
            refreshSectionTree(service, section, tree, sectionToggle)
            Notifications.info(project, "Created revision: $created")
        }.onFailure { ex ->
            Notifications.error(project, "Failed to create revision: ${ex.message}")
        }
    }

    private fun finalizeFromContext(
        project: Project,
        service: ScaffoldProjectService,
        section: Section,
        tree: Tree,
        sectionToggle: JToggleButton,
        nodeData: NodeData,
    ) {
        if (!service.validateExtension(section, nodeData.relativePath)) {
            Notifications.warn(project, "File type is not allowed in ${section.label}.")
            return
        }
        if (service.status(section, nodeData.relativePath) == FileStatus.finalized) {
            Notifications.warn(project, "File is already finalized.")
            return
        }

        runCatching {
            service.finalizeFile(section, nodeData.relativePath)
            refreshSectionTree(service, section, tree, sectionToggle)
            Notifications.info(project, "${nodeData.displayName} finalized")
        }.onFailure { ex ->
            Notifications.error(project, "Failed to finalize file: ${ex.message}")
        }
    }

    private fun renameFromContext(
        project: Project,
        service: ScaffoldProjectService,
        section: Section,
        tree: Tree,
        sectionToggle: JToggleButton,
        nodeData: NodeData,
    ) {
        val input = Messages.showInputDialog(project, "Enter new relative path", "Rename Scaffold File", null, nodeData.relativePath, null)
            ?: return
        val newName = input.trim()
        if (newName.isBlank()) return
        if (!service.validateExtension(section, newName)) {
            Notifications.warn(project, "Invalid extension for ${section.label}.")
            return
        }

        runCatching {
            service.rename(section, nodeData.relativePath, newName)
            refreshSectionTree(service, section, tree, sectionToggle)
            Notifications.info(project, "Renamed to $newName")
        }.onFailure { ex ->
            Notifications.error(project, "Failed to rename file: ${ex.message}")
        }
    }

    private fun deleteFromContext(
        project: Project,
        service: ScaffoldProjectService,
        section: Section,
        tree: Tree,
        sectionToggle: JToggleButton,
        nodeData: NodeData,
    ) {
        val confirm = Messages.showYesNoDialog(project, "Delete ${nodeData.relativePath}?", "Delete Scaffold File", null)
        if (confirm != Messages.YES) return

        runCatching {
            service.delete(section, nodeData.relativePath)
            refreshSectionTree(service, section, tree, sectionToggle)
            Notifications.info(project, "Deleted ${nodeData.relativePath}")
        }.onFailure { ex ->
            Notifications.error(project, "Failed to delete file: ${ex.message}")
        }
    }

    private fun openNodeFile(
        project: Project,
        service: ScaffoldProjectService,
        section: Section,
        data: NodeData,
    ) {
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

    private fun refreshSectionTree(
        service: ScaffoldProjectService,
        section: Section,
        tree: Tree,
        sectionToggle: JToggleButton,
    ) {
        tree.model = buildModel(service, section)
        expandTopLevelRows(tree)
        val collapsed = sectionToggle.text.startsWith("▶")
        sectionToggle.text = sectionHeaderTitle(service, section)
        if (collapsed) {
            sectionToggle.text = sectionToggle.text.replaceFirst("▼", "▶")
        }
    }

    private fun sectionHeaderTitle(service: ScaffoldProjectService, section: Section): String {
        val progress = service.sectionProgress()
        val accessible = progress.isAccessible(section)
        val finalized = progress.finalizedBySection[section] ?: 0
        val total = if (accessible) service.listFiles(section).size else 0
        val suffix = if (accessible) "$finalized/$total finalized" else "locked"
        return "▼ ${section.label} ($suffix)"
    }

    private fun expandTopLevelRows(tree: Tree) {
        var row = 0
        while (row < tree.rowCount) {
            tree.expandRow(row)
            row++
        }
    }

    private fun menuItem(label: String, action: () -> Unit): JMenuItem = JMenuItem(label).apply {
        addActionListener { action() }
    }

    private fun nodeAt(tree: Tree, x: Int, y: Int): DefaultMutableTreeNode? {
        val path = tree.getPathForLocation(x, y) ?: return null
        return path.lastPathComponent as? DefaultMutableTreeNode
    }

    private fun creationBasePath(nodeData: NodeData?): String {
        if (nodeData == null) return ""
        if (nodeData.isDirectory) return nodeData.relativePath
        return nodeData.relativePath.substringBeforeLast('/', "")
    }

    private fun buildModel(service: ScaffoldProjectService, section: Section): DefaultTreeModel {
        val progress = service.sectionProgress()
        val accessible = progress.isAccessible(section)
        val root = DefaultMutableTreeNode("root")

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
        } else {
            root.add(DefaultMutableTreeNode("Section locked: finalize prerequisite section first."))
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
