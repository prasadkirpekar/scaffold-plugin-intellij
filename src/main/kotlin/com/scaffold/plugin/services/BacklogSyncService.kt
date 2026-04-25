package com.scaffold.plugin.services

import com.scaffold.plugin.domain.Section
import java.nio.file.Files
import java.util.LinkedHashMap

class BacklogSyncService(private val paths: ScaffoldPaths) {
    enum class MarkSource {
        BACKLOG,
        TASK_FILES,
        BOTH,
    }

    data class Task(val key: String, val text: String)

    fun syncBacklogFromTasks() {
        val sectionDir = paths.sectionDir(Section.READY_TO_BUILD) ?: return
        if (!Files.exists(sectionDir)) {
            return
        }

        val backlog = paths.backlogFile() ?: return
        val existingChecks = if (Files.exists(backlog)) readChecks(Files.readString(backlog)) else emptyMap()

        val tasks = Files.walk(sectionDir).use { stream ->
            stream.filter { Files.isRegularFile(it) }
                .filter { it.fileName.toString().endsWith(".md") }
                .filter { it.fileName.toString() != "backlog.md" && it.fileName.toString() != "index.md" }
                .sorted(compareBy { it.fileName.toString() })
                .flatMap { path ->
                    Files.readAllLines(path).stream()
                        .filter { it.trim().startsWith("- [ ]") || it.trim().startsWith("- [x]") }
                        .map { line ->
                            val text = line.substringAfter(']').trim()
                            val key = text.lowercase()
                            Task(key, text)
                        }
                }
                .toList()
        }

        val rendered = renderBacklog(tasks.map { it.text }, existingChecks)
        Files.writeString(backlog, rendered)
    }

    fun markDoneInBacklog(taskText: String): Boolean {
        val backlog = paths.backlogFile() ?: return false
        if (!Files.exists(backlog)) return false

        val lines = Files.readAllLines(backlog).toMutableList()
        var changed = false
        for (i in lines.indices) {
            val line = lines[i]
            if (line.trim().startsWith("- [ ]") && line.substringAfter(']').trim() == taskText) {
                lines[i] = line.replaceFirst("- [ ]", "- [x]")
                changed = true
                break
            }
        }
        if (changed) {
            Files.writeString(backlog, lines.joinToString("\n"))
        }
        return changed
    }

    fun markDoneInTaskFiles(taskText: String): Boolean {
        val sectionDir = paths.sectionDir(Section.READY_TO_BUILD) ?: return false
        if (!Files.exists(sectionDir)) return false

        var changedAny = false
        Files.walk(sectionDir).use { stream ->
            stream.filter { Files.isRegularFile(it) }
                .filter { it.fileName.toString().endsWith(".md") }
                .filter { it.fileName.toString() != "index.md" && it.fileName.toString() != "backlog.md" }
                .forEach { path ->
                    val lines = Files.readAllLines(path).toMutableList()
                    var changed = false
                    for (i in lines.indices) {
                        val line = lines[i]
                        if (line.trim().startsWith("- [ ]") && line.substringAfter(']').trim() == taskText) {
                            lines[i] = line.replaceFirst("- [ ]", "- [x]")
                            changed = true
                        }
                    }
                    if (changed) {
                        changedAny = true
                        Files.writeString(path, lines.joinToString("\n"))
                    }
                }
        }
        return changedAny
    }

    fun markDone(taskText: String, source: MarkSource): Boolean {
        val changedBacklog = if (source == MarkSource.BACKLOG || source == MarkSource.BOTH) {
            markDoneInBacklog(taskText)
        } else {
            false
        }
        val changedTaskFiles = if (source == MarkSource.TASK_FILES || source == MarkSource.BOTH) {
            markDoneInTaskFiles(taskText)
        } else {
            false
        }
        if (source != MarkSource.BACKLOG) {
            syncBacklogFromTasks()
        }
        return changedBacklog || changedTaskFiles
    }

    private fun readChecks(content: String): Map<String, Boolean> {
        val result = LinkedHashMap<String, Boolean>()
        content.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.startsWith("- [ ]") || trimmed.startsWith("- [x]")) {
                val done = trimmed.startsWith("- [x]")
                val text = trimmed.substringAfter(']').trim()
                val key = text.lowercase()
                result[key] = done
            }
        }
        return result
    }

    companion object {
        fun renderBacklog(tasks: List<String>, existingBacklog: String): String {
            val checks = LinkedHashMap<String, Boolean>()
            existingBacklog.lines().forEach { line ->
                val trimmed = line.trim()
                if (trimmed.startsWith("- [ ]") || trimmed.startsWith("- [x]")) {
                    val done = trimmed.startsWith("- [x]")
                    val text = trimmed.substringAfter(']').trim()
                    checks[text.lowercase()] = done
                }
            }
            return renderBacklog(tasks, checks)
        }

        fun renderBacklog(tasks: List<String>, existingChecks: Map<String, Boolean>): String {
            val lines = mutableListOf<String>()
            lines += "# Task Backlog"
            lines += ""

            tasks.forEach { task ->
                val checked = existingChecks[task.lowercase()] ?: false
                lines += "- [${if (checked) "x" else " "}] $task"
            }

            if (tasks.isEmpty()) {
                lines += "_No tasks found._"
            }

            lines += ""
            return lines.joinToString("\n")
        }
    }
}
