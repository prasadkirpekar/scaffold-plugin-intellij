package com.scaffold.plugin.services

import com.scaffold.plugin.domain.Section
import java.nio.file.Files

class WorkspaceInitService(
    private val paths: ScaffoldPaths,
    private val stateStoreService: StateStoreService,
) {
    fun initializeWorkspace() {
        val scaffoldRoot = paths.scaffoldRoot() ?: return
        Files.createDirectories(scaffoldRoot)
        Files.createDirectories(paths.sectionsRoot())
        Files.createDirectories(paths.statesRoot())

        Section.entries.forEach { section ->
            val sectionDir = paths.sectionDir(section) ?: return@forEach
            Files.createDirectories(sectionDir)

            val overview = paths.sectionOverview(section) ?: return@forEach
            if (!Files.exists(overview)) {
                Files.writeString(overview, "# ${section.label} Overview\n\n")
            }

            val index = paths.sectionIndex(section) ?: return@forEach
            if (!Files.exists(index)) {
                Files.writeString(index, "# ${section.label} Index\n\n")
            }

            if (section == Section.READY_TO_BUILD) {
                val backlog = paths.backlogFile() ?: return@forEach
                if (!Files.exists(backlog)) {
                    Files.writeString(backlog, "# Task Backlog\n\n")
                }
            }

            stateStoreService.ensureStateFile(section)
        }
    }
}
