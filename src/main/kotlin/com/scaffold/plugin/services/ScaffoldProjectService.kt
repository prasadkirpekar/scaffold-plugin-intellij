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
import java.util.Comparator
import kotlin.io.path.name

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

    fun isInitialized(): Boolean = paths.isInitialized()

    fun sectionProgress(): SectionProgress {
        val map = Section.entries.associateWith { states.finalizedCount(it) }
        return SectionProgress(map)
    }

    fun canAccess(section: Section): Boolean = sectionProgress().isAccessible(section)

    fun lockReason(section: Section): String? {
        val prerequisite = section.prerequisite() ?: return null
        return if (canAccess(section)) null else "Section locked: finalize at least one file in ${prerequisite.label}."
    }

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
        if (!canAccess(section)) throw IOException(lockReason(section) ?: "Section locked")
        validateRelativePath(normalized)
        if (!validateExtension(section, normalized)) throw IOException("Invalid extension for ${section.label}")

        val dir = paths.sectionDir(section) ?: throw IOException("Section directory is unavailable")
        val target = dir.resolve(normalized)
        if (Files.exists(target)) throw IOException("File already exists: $normalized")
        Files.createDirectories(target.parent)
        Files.createFile(target)
        Files.writeString(target, starterContent(section, normalized))
        states.markEditing(section, normalized)
        syncSectionArtifacts(section)
        return normalized
    }

    fun createDirectory(section: Section, relativePath: String): String {
        val normalized = relativePath.trim().replace('\\', '/').trim('/').trim()
        if (normalized.isBlank()) throw IOException("Directory name is required")
        if (!canAccess(section)) throw IOException(lockReason(section) ?: "Section locked")
        validateRelativePath(normalized)

        val dir = paths.sectionDir(section) ?: throw IOException("Section directory is unavailable")
        val target = dir.resolve(normalized)
        if (Files.exists(target)) throw IOException("Directory already exists: $normalized")
        Files.createDirectories(target)
        syncSectionArtifacts(section)
        return normalized
    }

    fun finalizeFile(section: Section, fileName: String) {
        if (!canAccess(section)) throw IOException(lockReason(section) ?: "Section locked")
        states.markFinalized(section, fileName)
        syncSectionArtifacts(section)
    }

    fun createRevision(section: Section, fileName: String): String {
        if (!canAccess(section)) throw IOException(lockReason(section) ?: "Section locked")
        val dir = paths.sectionDir(section) ?: return ""
        val source = dir.resolve(fileName)
        if (!Files.exists(source)) throw IOException("File does not exist: $fileName")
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
        if (!canAccess(section)) throw IOException(lockReason(section) ?: "Section locked")
        val normalizedNew = newName.trim().replace('\\', '/')
        validateRelativePath(normalizedNew)
        val dir = paths.sectionDir(section) ?: return
        val source = dir.resolve(oldName)
        val target = dir.resolve(normalizedNew)
        if (!Files.exists(source)) throw IOException("File or folder not found: $oldName")
        if (Files.exists(target)) throw IOException("Destination already exists: $normalizedNew")
        if (Files.isRegularFile(source) && !validateExtension(section, normalizedNew)) {
            throw IOException("Invalid extension for ${section.label}")
        }
        Files.createDirectories(target.parent)
        Files.move(source, target)
        if (Files.isDirectory(target)) {
            states.renameByPrefix(section, oldName, normalizedNew)
        } else {
            states.rename(section, oldName, normalizedNew)
        }
        syncSectionArtifacts(section)
    }

    fun delete(section: Section, name: String) {
        if (!canAccess(section)) throw IOException(lockReason(section) ?: "Section locked")
        val dir = paths.sectionDir(section) ?: return
        val target = dir.resolve(name)
        if (!Files.exists(target)) return
        if (Files.isDirectory(target)) {
            Files.walk(target).use { stream ->
                stream.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) }
            }
            states.removeByPrefix(section, name)
        } else {
            Files.deleteIfExists(target)
            states.remove(section, name)
        }
        syncSectionArtifacts(section)
    }

    fun refresh() {
        index.syncAllIndexes()
        backlog.syncBacklogFromTasks()
    }

    fun markTaskDone(taskId: String, source: BacklogSyncService.MarkSource): Boolean = backlog.markDone(taskId, source)

    fun syncBacklog(): Unit = backlog.syncBacklogFromTasks()

    fun generateTaskPlanPrompt(): String = prompt.generateTaskPlanPrompt()

    fun generateCodePrompt(): String = prompt.generateCodePrompt()

    fun canGeneratePrompts(): Boolean = prompt.missingPromptInputs().isEmpty()

    fun promptMissingInputs(): List<String> = prompt.missingPromptInputs()

    fun outputTaskPrompt(content: String) = prompt.emit(content, settings.outputModeTaskPlan())

    fun outputCodePrompt(content: String) = prompt.emit(content, settings.outputModeCode())

    fun taskPromptDestination(): String = settings.outputModeTaskPlan().name.lowercase()

    fun codePromptDestination(): String = settings.outputModeCode().name.lowercase()

    fun validateExtension(section: Section, fileName: String): Boolean {
        val ext = fileName.substringAfterLast('.', "")
        if (ext.isBlank()) return false
        return section.allowedExtensions.contains(ext)
    }

    private fun validateRelativePath(path: String) {
        if (path.contains("..")) throw IOException("Path cannot contain '..'")
        if (path.startsWith("/")) throw IOException("Path must be relative")
        val illegal = listOf(':', '*', '?', '"', '<', '>', '|')
        if (path.any { illegal.contains(it) }) {
            throw IOException("Path contains illegal characters")
        }
    }

    private fun starterContent(section: Section, relativePath: String): String {
        val leaf = Path.of(relativePath).name
        return when (section) {
            Section.PRD -> "# $leaf\n\n"
            Section.DESIGN -> "<!-- $leaf -->\n"
            Section.ENGINEERING_PLAN -> "# $leaf\n\n"
            Section.READY_TO_BUILD -> "# $leaf\n\n- [ ] Implement\n"
            else -> "# $leaf\n\n"
        }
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
