package com.scaffold.plugin.domain

object RevisionNaming {
    private val suffixRegex = Regex("_v\\d+$")

    fun nextName(existingFileNames: Collection<String>, selectedFileName: String): String {
        val dotIndex = selectedFileName.lastIndexOf('.')
        val rawBase = if (dotIndex > 0) selectedFileName.substring(0, dotIndex) else selectedFileName
        val extension = if (dotIndex > 0) selectedFileName.substring(dotIndex + 1) else ""
        val normalizedBase = rawBase.replace(suffixRegex, "")

        val used = existingFileNames
            .filter { it == "$normalizedBase.$extension" || it.startsWith("${normalizedBase}_v") }
            .mapNotNull {
                val basePart = it.substringBeforeLast('.', it)
                if (basePart == normalizedBase) {
                    1
                } else {
                    val suffix = basePart.removePrefix("${normalizedBase}_v")
                    suffix.toIntOrNull()
                }
            }
            .toSet()

        var next = 2
        while (used.contains(next)) {
            next += 1
        }

        return if (extension.isBlank()) {
            "${normalizedBase}_v$next"
        } else {
            "${normalizedBase}_v$next.$extension"
        }
    }
}
