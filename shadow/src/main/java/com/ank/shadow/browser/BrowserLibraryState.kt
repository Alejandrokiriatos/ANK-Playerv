package com.ank.shadow.browser

import android.content.Context
import java.nio.charset.StandardCharsets
import java.util.Base64

data class BrowserBookmark(val url: String, val title: String)
data class BrowserHistoryEntry(val url: String, val title: String, val visitedAt: Long)

/** Local browser library for the Normal profile. Shadow sessions intentionally never write to it. */
data class BrowserLibraryState(
    val bookmarks: List<BrowserBookmark> = emptyList(),
    val history: List<BrowserHistoryEntry> = emptyList()
) {
    fun addBookmark(url: String, title: String): BrowserLibraryState {
        if (!url.isHttpUrl()) return this
        val item = BrowserBookmark(url, title.cleanTitle(url))
        return copy(bookmarks = (listOf(item) + bookmarks.filterNot { it.url == url }).take(MAX_BOOKMARKS))
    }
    fun removeBookmark(url: String): BrowserLibraryState = copy(bookmarks = bookmarks.filterNot { it.url == url })
    fun isBookmarked(url: String): Boolean = url.isNotBlank() && bookmarks.any { it.url == url }
    fun recordVisit(url: String, title: String, visitedAt: Long): BrowserLibraryState {
        if (!url.isHttpUrl()) return this
        val item = BrowserHistoryEntry(url, title.cleanTitle(url), visitedAt)
        return copy(history = (listOf(item) + history.filterNot { it.url == url }).take(MAX_HISTORY))
    }
    fun clearHistory(): BrowserLibraryState = copy(history = emptyList())
    companion object {
        const val MAX_BOOKMARKS = 200
        const val MAX_HISTORY = 200
    }
}

private fun String.isHttpUrl(): Boolean =
    startsWith("https://", ignoreCase = true) || startsWith("http://", ignoreCase = true)
private fun String.cleanTitle(url: String): String =
    trim().takeIf { it.isNotEmpty() } ?: url.substringAfter("://").substringBefore('/').ifBlank { url }

/** Versioned storage format with URL-safe Base64 records. */
object BrowserLibraryCodec {
    private const val HEADER = "ANK_BROWSER_LIBRARY_V1"
    fun encode(state: BrowserLibraryState): String = buildString {
        append(HEADER)
        state.bookmarks.forEach { append('\n').append("B|").append(pack(it.url)).append('|').append(pack(it.title)) }
        state.history.forEach { append('\n').append("H|").append(pack(it.url)).append('|').append(pack(it.title)).append('|').append(it.visitedAt) }
    }
    fun decode(serialized: String): BrowserLibraryState {
        val lines = serialized.lineSequence().toList()
        if (lines.firstOrNull() != HEADER) return BrowserLibraryState()
        val bookmarks = mutableListOf<BrowserBookmark>()
        val history = mutableListOf<BrowserHistoryEntry>()
        lines.drop(1).forEach { line ->
            val fields = line.split('|')
            when {
                fields.size == 3 && fields[0] == "B" -> {
                    val url = unpack(fields[1]); val title = unpack(fields[2])
                    if (url.isHttpUrl() && title.isNotBlank()) bookmarks += BrowserBookmark(url, title)
                }
                fields.size == 4 && fields[0] == "H" -> {
                    val url = unpack(fields[1]); val title = unpack(fields[2]); val time = fields[3].toLongOrNull()
                    if (url.isHttpUrl() && title.isNotBlank() && time != null) history += BrowserHistoryEntry(url, title, time)
                }
            }
        }
        return BrowserLibraryState(
            bookmarks = bookmarks.distinctBy { it.url }.take(BrowserLibraryState.MAX_BOOKMARKS),
            history = history.distinctBy { it.url }.take(BrowserLibraryState.MAX_HISTORY)
        )
    }
    private fun pack(value: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(StandardCharsets.UTF_8))
    private fun unpack(value: String): String = runCatching {
        String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8)
    }.getOrDefault("")
}

class BrowserLibraryStore(context: Context) {
    private val preferences = context.getSharedPreferences("ank_shadow_browser_library", Context.MODE_PRIVATE)
    fun load(): BrowserLibraryState = BrowserLibraryCodec.decode(preferences.getString(KEY, "").orEmpty())
    fun save(state: BrowserLibraryState) {
        preferences.edit().putString(KEY, BrowserLibraryCodec.encode(state)).apply()
    }
    private companion object { const val KEY = "library_v1" }
}
