package com.projectsearch

data class ProjectEntry(
    val name: String,
    val path: String,
    val groupName: String? = null,
    val gitBranch: String? = null,
    val isFavorite: Boolean = false,
) {
    fun matches(query: String): Boolean {
        if (query.isBlank()) return true
        val q = query.lowercase()
        return name.lowercase().contains(q) ||
            path.lowercase().contains(q) ||
            (groupName?.lowercase()?.contains(q) == true) ||
            (gitBranch?.lowercase()?.contains(q) == true)
    }

    fun displaySecondary(): String {
        val parts = mutableListOf(path)
        if (!gitBranch.isNullOrBlank()) parts.add("[$gitBranch]")
        if (!groupName.isNullOrBlank()) parts.add("($groupName)")
        return parts.joinToString("  ")
    }
}