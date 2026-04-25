package com.scaffold.plugin.domain

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SectionExtensionValidationTest {
    @Test
    fun `prd only allows markdown`() {
        assertTrue(Section.PRD.allowedExtensions.contains("md"))
        assertFalse(Section.PRD.allowedExtensions.contains("txt"))
        assertFalse(Section.PRD.allowedExtensions.contains("html"))
    }

    @Test
    fun `design only allows html`() {
        assertTrue(Section.DESIGN.allowedExtensions.contains("html"))
        assertFalse(Section.DESIGN.allowedExtensions.contains("md"))
    }
}

