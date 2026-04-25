package com.scaffold.plugin.services

import com.scaffold.plugin.domain.FileStatus
import com.scaffold.plugin.domain.Section
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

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

        val files = collectSupportedFiles(sectionDir, section)

        val lines = mutableListOf<String>()
        lines += "# ${section.label} Index"
        lines += ""
        files.forEach { file ->
            val relative = sectionDir.relativize(file).toString().replace('\\', '/')
            val status = stateStoreService.statusOf(section, relative)
            val marker = if (status.status == FileStatus.finalized) "finalized" else "editing"
            lines += "- [$relative]($relative) - $marker"
        }
        if (files.isEmpty()) {
            lines += "_No files yet._"
        }
        lines += ""

        val indexPath = paths.sectionIndex(section) ?: return
        atomicWrite(indexPath, lines.joinToString("\n"))
    }

    private fun collectSupportedFiles(sectionDir: Path, section: Section): List<Path> {
        return Files.walk(sectionDir).use { stream ->
            stream.filter { Files.isRegularFile(it) }
                .map { it.normalize() }
                .filter { path ->
                    val relative = sectionDir.relativize(path).toString().replace('\\', '/')
                    val leaf = path.fileName.toString()
                    !hiddenGenerated.contains(leaf) &&
                        section.allowedExtensions.contains(leaf.substringAfterLast('.', "")) &&
                        !relative.startsWith(".")
                }
                .sorted(compareBy<Path> { depthOf(sectionDir, it) }.thenBy { sectionDir.relativize(it).toString().replace('\\', '/') })
                .toList()
        }
    }

    private fun depthOf(root: Path, path: Path): Int = root.relativize(path).nameCount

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
