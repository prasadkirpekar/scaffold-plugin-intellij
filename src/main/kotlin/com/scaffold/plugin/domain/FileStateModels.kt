package com.scaffold.plugin.domain

import kotlinx.serialization.Serializable

@Serializable
enum class FileStatus {
    editing,
    finalized,
}

@Serializable
data class FileState(
    val status: FileStatus = FileStatus.editing,
    val finalizedAt: String? = null,
)

@Serializable
data class SectionStateFile(
    val sectionKey: String,
    val files: MutableMap<String, FileState> = mutableMapOf(),
)
