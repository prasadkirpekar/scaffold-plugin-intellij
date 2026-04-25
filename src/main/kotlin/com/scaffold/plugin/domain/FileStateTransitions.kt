package com.scaffold.plugin.domain

import java.time.Instant

object FileStateTransitions {
    fun finalize(current: FileState, now: Instant = Instant.now()): FileState {
        if (current.status == FileStatus.finalized) {
            return current
        }
        return FileState(status = FileStatus.finalized, finalizedAt = now.toString())
    }

    fun reopenEditing(): FileState = FileState(status = FileStatus.editing, finalizedAt = null)
}
