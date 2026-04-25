package com.scaffold.plugin.services

import kotlin.test.Test
import kotlin.test.assertTrue

class BacklogSyncServiceTest {
    @Test
    fun `merge keeps checked tasks when regenerated`() {
        val existing = """
# Task Backlog

- [x] done item
- [ ] pending item
""".trimIndent()

        val tasks = listOf("done item", "pending item", "new item")
        val merged = BacklogSyncService.renderBacklog(tasks, existing)

        assertTrue(merged.contains("- [x] done item"))
        assertTrue(merged.contains("- [ ] pending item"))
        assertTrue(merged.contains("- [ ] new item"))
    }
}
