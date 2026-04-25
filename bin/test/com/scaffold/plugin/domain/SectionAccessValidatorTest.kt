package com.scaffold.plugin.domain

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SectionAccessValidatorTest {
    @Test
    fun `knowledge base and prd are always accessible`() {
        val progress = SectionProgress(emptyMap())
        assertTrue(progress.isAccessible(Section.KNOWLEDGE_BASE))
        assertTrue(progress.isAccessible(Section.PRD))
    }

    @Test
    fun `design requires finalized prd`() {
        val locked = SectionProgress(mapOf(Section.PRD to 0))
        val unlocked = SectionProgress(mapOf(Section.PRD to 1))

        assertFalse(locked.isAccessible(Section.DESIGN))
        assertTrue(unlocked.isAccessible(Section.DESIGN))
    }

    @Test
    fun `engineering and ready sections require predecessor finalized files`() {
        val none = SectionProgress(mapOf(Section.DESIGN to 0, Section.ENGINEERING_PLAN to 0))
        val mid = SectionProgress(mapOf(Section.DESIGN to 2, Section.ENGINEERING_PLAN to 0))
        val full = SectionProgress(mapOf(Section.DESIGN to 2, Section.ENGINEERING_PLAN to 1))

        assertFalse(none.isAccessible(Section.ENGINEERING_PLAN))
        assertFalse(none.isAccessible(Section.READY_TO_BUILD))
        assertTrue(mid.isAccessible(Section.ENGINEERING_PLAN))
        assertFalse(mid.isAccessible(Section.READY_TO_BUILD))
        assertTrue(full.isAccessible(Section.READY_TO_BUILD))
    }
}
