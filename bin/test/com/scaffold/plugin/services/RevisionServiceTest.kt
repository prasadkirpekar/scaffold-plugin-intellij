package com.scaffold.plugin.services

import com.scaffold.plugin.domain.RevisionNaming
import kotlin.test.Test
import kotlin.test.assertEquals

class RevisionServiceTest {
    @Test
    fun `creates v2 when base exists`() {
        val next = RevisionNaming.nextName(listOf("task.md"), "task.md")
        assertEquals("task_v2.md", next)
    }

    @Test
    fun `strips existing suffix and increments from max`() {
        val next = RevisionNaming.nextName(listOf("base.md", "base_v2.md", "base_v3.md"), "base_v2.md")
        assertEquals("base_v4.md", next)
    }

    @Test
    fun `handles files without extension`() {
        val next = RevisionNaming.nextName(listOf("task", "task_v2"), "task")
        assertEquals("task_v3", next)
    }
}
