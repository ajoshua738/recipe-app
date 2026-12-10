package com.ajoshua.recipeexplorer.data

const val MAX_QUERY_LENGTH = 60

/** Trimmed, single-spaced and capped; null when nothing is left (a blank query means "show the feed"). */
fun normalizeQuery(raw: String): String? =
    raw.trim().replace(Regex("\\s+"), " ").take(MAX_QUERY_LENGTH).trim().ifEmpty { null }

/** Escapes LIKE wildcards so "50%" searches for the text, not a pattern. */
fun escapeLike(query: String): String =
    query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
