package com.scaffold.plugin.actions

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.project.Project
import com.scaffold.plugin.domain.Section
import com.scaffold.plugin.services.ScaffoldProjectService
import java.nio.file.Paths

data class ScaffoldFileContext(
    val section: Section,
    val fileName: String,
)

object ActionSupport {
    fun project(e: AnActionEvent): Project? = e.project

    fun service(project: Project): ScaffoldProjectService = ScaffoldProjectService.getInstance(project)

    fun selectedContext(e: AnActionEvent, project: Project): ScaffoldFileContext? {
        val vf = e.getData(CommonDataKeys.VIRTUAL_FILE) ?: return null
        val base = project.basePath ?: return null
        val full = Paths.get(vf.path).normalize()
        val root = Paths.get(base).normalize()
        if (!full.startsWith(root)) return null

        val rel = root.relativize(full).toString().replace('\\', '/')
        val marker = "sections/"
        val idx = rel.indexOf(marker)
        if (idx < 0) return null
        val sectionRel = rel.substring(idx + marker.length)
        val folder = sectionRel.substringBefore('/')
        val file = sectionRel.substringAfter('/', missingDelimiterValue = "")
        if (file.isBlank()) return null

        val section = Section.entries.firstOrNull { it.folderName == folder } ?: return null
        if (file.endsWith("/index.md") || file.endsWith("/backlog.md") || file == "index.md" || file == "backlog.md") return null

        return ScaffoldFileContext(section, file)
    }
}
