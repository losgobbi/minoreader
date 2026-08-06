package org.dev.minoreader.util

/**
 * Normalizes a feed category to a single clean line. Guards against a category field that got a
 * pasted newline (and often a URL) appended, which otherwise pollutes the category filter list.
 */
fun sanitizeCategory(raw: String): String =
    raw.lineSequence().firstOrNull().orEmpty().trim().ifBlank { "General" }
