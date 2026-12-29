package ua.corvus.dock.core

object SettingsSearch {
    fun matches(query: String, title: String, keywords: List<String>): Boolean {
        val normalized = query.trim().lowercase()
        if (normalized.isEmpty()) return true
        val tokens = normalized.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val haystack = buildString {
            append(title)
            for (keyword in keywords) {
                append(' ')
                append(keyword)
            }
        }.lowercase()
        return tokens.all { token -> haystack.contains(token) }
    }
}
