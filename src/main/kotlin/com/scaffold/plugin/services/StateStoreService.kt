package com.scaffold.plugin.services

import com.scaffold.plugin.domain.FileState
import com.scaffold.plugin.domain.FileStatus
import com.scaffold.plugin.domain.FileStateTransitions
import com.scaffold.plugin.domain.Section
import com.scaffold.plugin.domain.SectionStateFile
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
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
            .getOrElse { SectionStateFile(section.key) }
    }

    fun save(section: Section, stateFile: SectionStateFile) {
        val path = paths.sectionStateJson(section) ?: return
        Files.createDirectories(path.parent)
        Files.writeString(path, json.encodeToString(SectionStateFile.serializer(), stateFile))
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

    fun rename(section: Section, oldName: String, newName: String) {
        val state = load(section)
        val existing = state.files.remove(oldName)
        if (existing != null) {
            state.files[newName] = existing
        }
        save(section, state)
    }

    fun finalizedCount(section: Section): Int = load(section).files.values.count { it.status == FileStatus.finalized }
}
