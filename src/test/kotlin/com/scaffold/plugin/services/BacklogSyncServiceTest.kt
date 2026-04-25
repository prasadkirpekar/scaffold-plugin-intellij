package com.scaffold.plugin.services

import kotlin.test.Test
import kotlin.test.assertTrue

class BacklogSyncServiceTest {
    @Test
    fun `merge keeps checked tasks when regenerated`() {
        val existing = """
# Task Backlog

- [x] [done.md] done item
- [ ] [pending.md] pending item
""".trimIndent()

        val tasks = listOf(
            BacklogSyncService.TaskEntry("done.md", "done item"),
            BacklogSyncService.TaskEntry("pending.md", "pending item"),
            BacklogSyncService.TaskEntry("new.md", "new item"),
        )
        val merged = BacklogSyncService.renderBacklog(tasks, existing)

        assertTrue(merged.contains("- [x] [done.md] done item"))
        assertTrue(merged.contains("- [ ] [pending.md] pending item"))
        assertTrue(merged.contains("- [ ] [new.md] new item"))
    }

    @Test
    fun `empty tasks render no tasks marker`() {
        val rendered = BacklogSyncService.renderBacklog(emptyList(), emptyMap())
        assertTrue(rendered.contains("_No tasks yet._"))
    }
}
