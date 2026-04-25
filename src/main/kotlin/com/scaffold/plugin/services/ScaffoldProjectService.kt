package com.scaffold.plugin.services

import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.scaffold.plugin.domain.FileStatus
import com.scaffold.plugin.domain.RevisionNaming
import com.scaffold.plugin.domain.Section
import com.scaffold.plugin.domain.SectionProgress
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

class ScaffoldProjectService(private val project: Project) {
    private val settings = ScaffoldSettingsState.getInstance(project)
    private val paths = ScaffoldPaths(project, settings)
    private val states = StateStoreService(paths)
    private val init = WorkspaceInitService(paths, states)
    private val index = IndexService(paths, states)
    private val backlog = BacklogSyncService(paths)
    private val prompt = PromptService(project, paths, settings)

    fun initializeWorkspace() {
        init.initializeWorkspace()
        index.syncAllIndexes()
        backlog.syncBacklogFromTasks()
    }

    fun sectionProgress(): SectionProgress {
        val map = Section.entries.associateWith { states.finalizedCount(it) }
        return SectionProgress(map)
    }

    fun canAccess(section: Section): Boolean = sectionProgress().isAccessible(section)

    fun listFiles(section: Section): List<String> {
        val dir = paths.sectionDir(section) ?: return emptyList()
        if (!Files.exists(dir)) return emptyList()

        return Files.walk(dir).use { stream ->
            stream.filter { Files.isRegularFile(it) }
                .map { dir.relativize(it).toString().replace('\\', '/') }
                .filter { it != "index.md" && it != "backlog.md" }
                .sorted()
                .toList()
        }
    }

    fun sectionDirectory(section: Section): Path? = paths.sectionDir(section)

    fun status(section: Section, fileName: String): FileStatus = states.statusOf(section, fileName).status

    fun isEditable(section: Section, fileName: String): Boolean {
        if (!canAccess(section)) return false
        return status(section, fileName) == FileStatus.editing
    }

    fun createFile(section: Section, relativeName: String): String {
        val normalized = relativeName.trim().replace('\\', '/')
        if (normalized.isBlank()) throw IOException("File name is required")
        if (!validateExtension(section, normalized)) throw IOException("Invalid extension for ${section.label}")

        val dir = paths.sectionDir(section) ?: throw IOException("Section directory is unavailable")
        val target = dir.resolve(normalized)
        Files.createDirectories(target.parent)
        if (Files.exists(target)) throw IOException("File already exists: $normalized")
        Files.createFile(target)
        states.markEditing(section, normalized)
        syncSectionArtifacts(section)
        return normalized
    }

    fun createDirectory(section: Section, relativePath: String): String {
        val normalized = relativePath.trim().replace('\\', '/').trim('/').trim()
        if (normalized.isBlank()) throw IOException("Directory name is required")

        val dir = paths.sectionDir(section) ?: throw IOException("Section directory is unavailable")
        val target = dir.resolve(normalized)
        Files.createDirectories(target)
        syncSectionArtifacts(section)
        return normalized
    }

    fun finalizeFile(section: Section, fileName: String) {
        states.markFinalized(section, fileName)
        syncSectionArtifacts(section)
    }

    fun createRevision(section: Section, fileName: String): String {
        val dir = paths.sectionDir(section) ?: return ""
        val source = dir.resolve(fileName)
        val parent = source.parent ?: dir
        val selectedLeaf = source.fileName.toString()
        val existing = Files.list(parent).use { stream ->
            stream.filter { Files.isRegularFile(it) }
                .map { it.fileName.toString() }
                .toList()
        }
        val nextLeaf = RevisionNaming.nextName(existing, selectedLeaf)
        val target = parent.resolve(nextLeaf)
        Files.copy(source, target, StandardCopyOption.COPY_ATTRIBUTES)
        val relative = dir.relativize(target).toString().replace('\\', '/')
        states.markEditing(section, relative)
        syncSectionArtifacts(section)
        return relative
    }

    fun rename(section: Section, oldName: String, newName: String) {
        val dir = paths.sectionDir(section) ?: return
        val source = dir.resolve(oldName)
        val target = dir.resolve(newName)
        Files.createDirectories(target.parent)
        Files.move(source, target)
        states.rename(section, oldName, newName)
        syncSectionArtifacts(section)
    }

    fun delete(section: Section, name: String) {
        val dir = paths.sectionDir(section) ?: return
        val target = dir.resolve(name)
        Files.deleteIfExists(target)
        states.remove(section, name)
        syncSectionArtifacts(section)
    }

    fun refresh() {
        index.syncAllIndexes()
        backlog.syncBacklogFromTasks()
    }

    fun markTaskDone(taskText: String, source: BacklogSyncService.MarkSource): Boolean = backlog.markDone(taskText, source)

    fun syncBacklog(): Unit = backlog.syncBacklogFromTasks()

    fun generateTaskPlanPrompt(): String = prompt.generateTaskPlanPrompt()

    fun generateCodePrompt(): String = prompt.generateCodePrompt()

    fun outputTaskPrompt(content: String) = prompt.emit(content, settings.outputModeTaskPlan())

    fun outputCodePrompt(content: String) = prompt.emit(content, settings.outputModeCode())

    fun validateExtension(section: Section, fileName: String): Boolean {
        val ext = fileName.substringAfterLast('.', "")
        if (ext.isBlank()) return false
        return section.allowedExtensions.contains(ext)
    }

    private fun syncSectionArtifacts(section: Section) {
        index.syncIndex(section)
        if (section == Section.READY_TO_BUILD) {
            backlog.syncBacklogFromTasks()
        }
    }

    companion object {
        fun getInstance(project: Project): ScaffoldProjectService = project.service()
    }
}
