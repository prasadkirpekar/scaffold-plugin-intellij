package com.scaffold.plugin.domain

enum class Section(
    val key: String,
    val folderName: String,
    val label: String,
    val allowedExtensions: Set<String>,
) {
    KNOWLEDGE_BASE(
        key = "knowledgeBase",
        folderName = "knowledge-base",
        label = "Knowledge Base",
        allowedExtensions = setOf(
            "md", "txt", "html", "css", "js", "jsx", "ts", "tsx", "json", "yaml", "yml", "xml", "csv",
            "puml", "py", "java", "go", "rs", "sh", "sql", "toml", "ini", "env",
        ),
    ),
    PRD(
        key = "prd",
        folderName = "prd",
        label = "Product Requirement Document",
        allowedExtensions = setOf("md"),
    ),
    DESIGN(
        key = "design",
        folderName = "design",
        label = "UI Design",
        allowedExtensions = setOf("html"),
    ),
    ENGINEERING_PLAN(
        key = "engineeringPlan",
        folderName = "engineering-plan",
        label = "Engineering Plan",
        allowedExtensions = setOf("md", "puml"),
    ),
    READY_TO_BUILD(
        key = "readyToBuild",
        folderName = "ready-to-code",
        label = "Task Plan",
        allowedExtensions = setOf("md"),
    );

    fun prerequisite(): Section? = when (this) {
        KNOWLEDGE_BASE, PRD -> null
        DESIGN -> PRD
        ENGINEERING_PLAN -> DESIGN
        READY_TO_BUILD -> ENGINEERING_PLAN
    }

    companion object {
        private val byKey = entries.associateBy { it.key }

        fun fromKey(key: String): Section? = byKey[key]
    }
}
