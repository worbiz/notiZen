package de.notizen.core.model

data class Note(
    val id: String,
    val title: String,
    val markdown: String,
    val pinned: Boolean,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val revision: Long,
)

data class NoteSummary(
    val id: String,
    val title: String,
    val pinned: Boolean,
    val updatedAtEpochMillis: Long,
)

data class SearchResult(
    val note: NoteSummary,
    val snippet: String,
)
