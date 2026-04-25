package com.scaffold.plugin.services

import com.scaffold.plugin.domain.FileStatus
import com.scaffold.plugin.domain.Section
import java.nio.file.Files

class IndexService(
    private val paths: ScaffoldPaths,
    private val stateStoreService: StateStoreService,
) {
    private val hiddenGenerated = setOf("index.md", "backlog.md")

    fun syncAllIndexes() {
        Section.entries.forEach { syncIndex(it) }
    }

    fun syncIndex(section: Section) {
        val sectionDir = paths.sectionDir(section) ?: return
        if (!Files.exists(sectionDir)) {
            return
        }

        val files = Files.list(sectionDir).use { stream ->
            stream.filter { Files.isRegularFile(it) }
                .filter { !hiddenGenerated.contains(it.fileName.toString()) }
                .sorted(compareBy { it.fileName.toString() })
                .toList()
        }

        val lines = mutableListOf<String>()
        lines += "# ${section.label} Index"
        lines += ""
        files.forEach { file ->
            val name = file.fileName.toString()
            val status = stateStoreService.statusOf(section, name)
            val marker = if (status.status == FileStatus.finalized) "finalized" else "editing"
            lines += "- [$name]($name) - $marker"
        }
        lines += ""

        val indexPath = paths.sectionIndex(section) ?: return
        Files.createDirectories(indexPath.parent)
        Files.writeString(indexPath, lines.joinToString("\n"))
    }
}
