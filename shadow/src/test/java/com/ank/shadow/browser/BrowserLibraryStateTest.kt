package com.ank.shadow.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserLibraryStateTest {
    @Test fun bookmarkCanBeAddedReplacedAndRemoved() {
        val first = BrowserLibraryState().addBookmark("https://example.com", "Example")
        val replaced = first.addBookmark("https://example.com", "Example updated")
        assertEquals(1, replaced.bookmarks.size)
        assertEquals("Example updated", replaced.bookmarks.single().title)
        assertTrue(replaced.isBookmarked("https://example.com"))
        assertFalse(replaced.isBookmarked("https://other.example"))
        assertTrue(replaced.removeBookmark("https://example.com").bookmarks.isEmpty())
    }
    @Test fun onlyHttpAndHttpsPagesCanBeSaved() {
        val state = BrowserLibraryState().addBookmark("file:///private.txt", "Private").recordVisit("about:blank", "Blank", 1L)
        assertTrue(state.bookmarks.isEmpty()); assertTrue(state.history.isEmpty())
    }
    @Test fun historyMovesRepeatedPagesToTheTopAndUpdatesVisitTime() {
        val state = BrowserLibraryState().recordVisit("https://one.example", "One", 10L)
            .recordVisit("https://two.example", "Two", 20L).recordVisit("https://one.example", "One updated", 30L)
        assertEquals(2, state.history.size)
        assertEquals("https://one.example", state.history.first().url)
        assertEquals("One updated", state.history.first().title)
        assertEquals(30L, state.history.first().visitedAt)
    }
    @Test fun historyAndBookmarksHaveBoundedSizes() {
        val state = (1..250).fold(BrowserLibraryState()) { current, index ->
            current.addBookmark("https://bookmark$index.example", "Bookmark $index")
                .recordVisit("https://history$index.example", "History $index", index.toLong())
        }
        assertEquals(BrowserLibraryState.MAX_BOOKMARKS, state.bookmarks.size)
        assertEquals(BrowserLibraryState.MAX_HISTORY, state.history.size)
        assertEquals("https://bookmark250.example", state.bookmarks.first().url)
        assertEquals("https://history250.example", state.history.first().url)
    }
    @Test fun codecRoundTripsUnicodeAndSeparators() {
        val expected = BrowserLibraryState().addBookmark("https://example.com/path?q=a|b", "Página | favorita 🌐")
            .recordVisit("https://ejemplo.test/ñ", "Búsqueda: café ☕", 123456L)
        assertEquals(expected, BrowserLibraryCodec.decode(BrowserLibraryCodec.encode(expected)))
    }
    @Test fun codecRejectsUnknownVersionsAndIgnoresCorruptRecords() {
        assertEquals(BrowserLibraryState(), BrowserLibraryCodec.decode("OLD_VERSION\nB|broken|broken"))
        val expected = BrowserLibraryState().recordVisit("https://valid.example", "Valid", 7L)
        assertEquals(expected, BrowserLibraryCodec.decode(BrowserLibraryCodec.encode(expected) + "\nH|%%%|broken|NaN"))
    }
    @Test fun downloadHistoryIsBoundedAndDeduplicatedByDownloadId() {
        val first = BrowserDownloadEntry(1L, "https://example.com/file", "file.pdf", 10L)
        val replacement = first.copy(fileName = "updated.pdf", startedAt = 20L)
        val state = BrowserLibraryState().recordDownload(first).recordDownload(replacement)
        assertEquals(1, state.downloads.size)
        assertEquals("updated.pdf", state.downloads.single().fileName)
        val many = (1..120).fold(state) { current, id ->
            current.recordDownload(BrowserDownloadEntry(id.toLong() + 1L, "https://example.com/$id", "$id.bin", id.toLong()))
        }
        assertEquals(BrowserLibraryState.MAX_DOWNLOADS, many.downloads.size)
    }
    @Test fun codecRoundTripsDownloadRecordsAndClearDoesNotTouchOtherLists() {
        val state = BrowserLibraryState().addBookmark("https://example.com", "Example")
            .recordVisit("https://example.com", "Example", 1L)
            .recordDownload(BrowserDownloadEntry(42L, "https://example.com/file.pdf", "file.pdf", 99L))
        val restored = BrowserLibraryCodec.decode(BrowserLibraryCodec.encode(state))
        assertEquals(state, restored)
        assertTrue(restored.clearDownloads().downloads.isEmpty())
        assertEquals(state.bookmarks, restored.clearDownloads().bookmarks)
        assertEquals(state.history, restored.clearDownloads().history)
    }
    @Test fun downloadFilenameSanitizerRemovesPathAndUnsafeCharacters() {
        assertEquals("report_.pdf", BrowserDownloadFilename.sanitize("../private\\report?.pdf"))
        assertEquals("ank-download", BrowserDownloadFilename.sanitize("..."))
        assertEquals("file (1).zip", BrowserDownloadFilename.uniqueName("file.zip") { it == "file.zip" })
    }
    @Test fun historyCanBeClearedWithoutRemovingBookmarks() {
        val state = BrowserLibraryState().addBookmark("https://example.com", "Example")
            .recordVisit("https://example.com", "Example", 1L)
        val cleared = state.clearHistory()
        assertTrue(cleared.history.isEmpty()); assertEquals(state.bookmarks, cleared.bookmarks)
    }
}
