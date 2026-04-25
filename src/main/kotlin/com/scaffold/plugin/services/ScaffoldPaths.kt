package com.scaffold.plugin.services

import com.intellij.openapi.project.Project
import com.scaffold.plugin.domain.Section
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

class ScaffoldPaths(private val project: Project, private val settings: ScaffoldSettingsState) {
    fun projectRoot(): Path? = project.basePath?.let { Paths.get(it) }

    fun scaffoldRoot(): Path? = projectRoot()?.resolve(settings.snapshot().dataFolder)

    fun sectionsRoot(): Path? = scaffoldRoot()?.resolve("sections")

    fun statesRoot(): Path? = scaffoldRoot()?.resolve(".states")

    fun sectionDir(section: Section): Path? = sectionsRoot()?.resolve(section.folderName)

    fun sectionStateJson(section: Section): Path? = statesRoot()?.resolve("${section.key}.json")

    fun sectionIndex(section: Section): Path? = sectionDir(section)?.resolve("index.md")

    fun backlogFile(): Path? = sectionDir(Section.READY_TO_BUILD)?.resolve("backlog.md")

    fun isInitialized(): Boolean {
        val root = scaffoldRoot() ?: return false
        return Files.exists(root.resolve("sections")) && Files.exists(root.resolve(".states"))
    }

    fun toProjectRelative(path: Path?): String {
        val target = path ?: return ""
        val root = projectRoot() ?: return target.toString().replace('\\', '/')
        return if (target.startsWith(root)) {
            root.relativize(target).toString().replace('\\', '/')
        } else {
            target.toString().replace('\\', '/')
        }
    }
}
