package com.scaffold.plugin.services

import com.scaffold.plugin.domain.FileState
import com.scaffold.plugin.domain.FileStatus
import com.scaffold.plugin.domain.FileStateTransitions
import com.scaffold.plugin.domain.Section
import com.scaffold.plugin.domain.SectionStateFile
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.time.Instant

class StateStoreService(private val paths: ScaffoldPaths) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    fun ensureStateFile(section: Section) {
        val path = paths.sectionStateJson(section) ?: return
        if (!Files.exists(path)) {
            Files.createDirectories(path.parent)
            val initial = SectionStateFile(section.key)
            Files.writeString(path, json.encodeToString(SectionStateFile.serializer(), initial))
        }
    }

    fun load(section: Section): SectionStateFile {
        ensureStateFile(section)
        val path = paths.sectionStateJson(section) ?: return SectionStateFile(section.key)
        val text = Files.readString(path)
        return runCatching { json.decodeFromString(SectionStateFile.serializer(), text) }
            .getOrElse {
                backupMalformedState(path)
                val recovered = SectionStateFile(section.key)
                atomicWrite(path, json.encodeToString(SectionStateFile.serializer(), recovered))
                recovered
            }
    }

    fun save(section: Section, stateFile: SectionStateFile) {
        val path = paths.sectionStateJson(section) ?: return
        Files.createDirectories(path.parent)
        atomicWrite(path, json.encodeToString(SectionStateFile.serializer(), stateFile))
    }

    fun statusOf(section: Section, relativeName: String): FileState = load(section).files[relativeName] ?: FileState()

    fun markFinalized(section: Section, relativeName: String) {
        val state = load(section)
        val current = state.files[relativeName] ?: FileState()
        state.files[relativeName] = FileStateTransitions.finalize(current, Instant.now())
        save(section, state)
    }

    fun markEditing(section: Section, relativeName: String) {
        val state = load(section)
        state.files[relativeName] = FileStateTransitions.reopenEditing()
        save(section, state)
    }

    fun remove(section: Section, relativeName: String) {
        val state = load(section)
        state.files.remove(relativeName)
        save(section, state)
    }

    fun removeByPrefix(section: Section, relativePrefix: String) {
        val normalizedPrefix = relativePrefix.trim('/').replace('\\', '/')
        val state = load(section)
        val keys = state.files.keys.toList()
        keys.forEach { key ->
            if (key == normalizedPrefix || key.startsWith("$normalizedPrefix/")) {
                state.files.remove(key)
            }
        }
        save(section, state)
    }

    fun rename(section: Section, oldName: String, newName: String) {
        val state = load(section)
        val existing = state.files.remove(oldName)
        if (existing != null) {
            state.files[newName] = existing
        }
        save(section, state)
    }

    fun renameByPrefix(section: Section, oldPrefix: String, newPrefix: String) {
        val oldNormalized = oldPrefix.trim('/').replace('\\', '/')
        val newNormalized = newPrefix.trim('/').replace('\\', '/')
        val state = load(section)
        val replacement = mutableMapOf<String, FileState>()
        val keys = state.files.keys.toList()
        keys.forEach { key ->
            if (key == oldNormalized || key.startsWith("$oldNormalized/")) {
                val suffix = key.removePrefix(oldNormalized).trimStart('/')
                val newKey = if (suffix.isBlank()) newNormalized else "$newNormalized/$suffix"
                replacement[newKey] = state.files[key] ?: FileState()
                state.files.remove(key)
            }
        }
        replacement.forEach { (k, v) -> state.files[k] = v }
        save(section, state)
    }

    fun finalizedCount(section: Section): Int = load(section).files.values.count { it.status == FileStatus.finalized }

    private fun backupMalformedState(path: Path) {
        if (!Files.exists(path)) return
        val backup = path.resolveSibling("${path.fileName}.bak")
        Files.copy(path, backup, StandardCopyOption.REPLACE_EXISTING)
    }

    private fun atomicWrite(path: Path, content: String) {
        Files.createDirectories(path.parent)
        val temp = path.resolveSibling("${path.fileName}.tmp")
        Files.writeString(temp, content)
        runCatching {
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }.getOrElse {
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
