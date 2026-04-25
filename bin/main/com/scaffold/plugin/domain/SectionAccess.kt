package com.scaffold.plugin.domain

data class SectionProgress(
    val finalizedBySection: Map<Section, Int>,
) {
    fun isAccessible(section: Section): Boolean {
        val prerequisite = section.prerequisite() ?: return true
        return (finalizedBySection[prerequisite] ?: 0) > 0
    }
}
