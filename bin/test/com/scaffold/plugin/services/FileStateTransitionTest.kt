package com.scaffold.plugin.services

import com.scaffold.plugin.domain.FileState
import com.scaffold.plugin.domain.FileStateTransitions
import com.scaffold.plugin.domain.FileStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class FileStateTransitionTest {
    @Test
    fun `finalize transition sets status and timestamp`() {
        val result = FileStateTransitions.finalize(FileState())
        assertEquals(FileStatus.finalized, result.status)
        assertNotNull(result.finalizedAt)
    }

    @Test
    fun `reopen transition sets editing and clears timestamp`() {
        val result = FileStateTransitions.reopenEditing()
        assertEquals(FileStatus.editing, result.status)
        assertNull(result.finalizedAt)
    }
}
