package com.scaffold.plugin.services

import com.scaffold.plugin.domain.Section
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.LinkedHashMap

class BacklogSyncService(private val paths: ScaffoldPaths) {
    enum class MarkSource {
        BACKLOG,
        TASK_FILES,
        BOTH,
    }

    data class TaskEntry(val taskId: String, val title: String)

    fun syncBacklogFromTasks() {
        val sectionDir = paths.sectionDir(Section.READY_TO_BUILD) ?: return
        if (!Files.exists(sectionDir)) {
            return
        }

        val backlog = paths.backlogFile() ?: return
        val existingChecks = if (Files.exists(backlog)) readChecks(Files.readString(backlog)) else emptyMap()
        val entries = collectTaskEntries(sectionDir)
        val rendered = renderBacklog(entries, existingChecks)
        atomicWrite(backlog, rendered)
    }

    fun markDoneInBacklog(taskId: String): Boolean {
        val backlog = paths.backlogFile() ?: return false
        if (!Files.exists(backlog)) return false

        val lines = Files.readAllLines(backlog).toMutableList()
        var changed = false
        for (i in lines.indices) {
            val line = lines[i]
            if (line.trim().startsWith("- [ ]") && parseTaskId(line) == taskId) {
                lines[i] = line.replaceFirst("- [ ]", "- [x]")
                changed = true
                break
            }
        }
        if (changed) {
            atomicWrite(backlog, lines.joinToString("\n"))
        }
        return changed
    }

    fun markDoneInTaskFiles(taskId: String): Boolean {
        val sectionDir = paths.sectionDir(Section.READY_TO_BUILD) ?: return false
        if (!Files.exists(sectionDir)) return false

        val targetFile = sectionDir.resolve(taskId)
        if (!Files.exists(targetFile) || !taskId.endsWith(".md")) return false

        val lines = Files.readAllLines(targetFile).toMutableList()
        for (i in lines.indices) {
            val trimmed = lines[i].trim()
            if (trimmed.startsWith("- [ ]")) {
                lines[i] = lines[i].replaceFirst("- [ ]", "- [x]")
                atomicWrite(targetFile, lines.joinToString("\n"))
                return true
            }
        }
        return false
    }

    fun markDone(taskId: String, source: MarkSource): Boolean {
        val changedBacklog = if (source == MarkSource.BACKLOG || source == MarkSource.BOTH) {
            markDoneInBacklog(taskId)
        } else {
            false
        }
        val changedTaskFiles = if (source == MarkSource.TASK_FILES || source == MarkSource.BOTH) {
            markDoneInTaskFiles(taskId)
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
                val taskId = parseTaskId(trimmed)
                if (taskId.isNotBlank()) {
                    result[taskId] = done
                }
            }
        }
        return result
    }

    private fun collectTaskEntries(sectionDir: Path): List<TaskEntry> {
        val dedupe = LinkedHashMap<String, TaskEntry>()
        Files.walk(sectionDir).use { stream ->
            stream.filter { Files.isRegularFile(it) }
                .map { sectionDir.relativize(it).toString().replace('\\', '/') }
                .filter { it.endsWith(".md") }
                .filter { it != "index.md" && it != "backlog.md" }
                .sorted()
                .forEach { relative ->
                    dedupe[relative] = TaskEntry(relative, taskTitle(sectionDir.resolve(relative)))
                }
        }
        return dedupe.values.toList()
    }

    private fun taskTitle(path: Path): String {
        val lines = Files.readAllLines(path)
        val heading = lines.firstOrNull { it.trim().startsWith("#") }
            ?.trim()
            ?.trimStart('#')
            ?.trim()
        if (!heading.isNullOrBlank()) return heading

        return lines.firstOrNull { it.trim().isNotBlank() }
            ?.trim()
            ?.take(120)
            ?: "Task"
    }

    private fun parseTaskId(line: String): String {
        val open = line.indexOf('[')
        val close = line.indexOf(']')
        if (open < 0 || close < 0 || close <= open) return ""
        val remainder = line.substring(close + 1).trimStart()
        if (!remainder.startsWith("[")) return ""
        return remainder.substringAfter('[').substringBefore(']').trim()
    }

    companion object {
        fun renderBacklog(tasks: List<TaskEntry>, existingBacklog: String): String {
            val checks = LinkedHashMap<String, Boolean>()
            existingBacklog.lines().forEach { line ->
                val trimmed = line.trim()
                if (trimmed.startsWith("- [ ]") || trimmed.startsWith("- [x]")) {
                    val done = trimmed.startsWith("- [x]")
                    val taskId = trimmed.substringAfter('[').substringAfter(']').trim()
                        .substringAfter('[').substringBefore(']')
                    if (taskId.isNotBlank()) {
                        checks[taskId] = done
                    }
                }
            }
            return renderBacklog(tasks, checks)
        }

        fun renderBacklog(tasks: List<TaskEntry>, existingChecks: Map<String, Boolean>): String {
            val lines = mutableListOf<String>()
            lines += "# Task Backlog"
            lines += ""

            tasks.forEach { task ->
                val checked = existingChecks[task.taskId] ?: false
                lines += "- [${if (checked) "x" else " "}] [${task.taskId}] ${task.title}"
            }

            if (tasks.isEmpty()) {
                lines += "_No tasks yet._"
            }

            lines += ""
            return lines.joinToString("\n")
        }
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
