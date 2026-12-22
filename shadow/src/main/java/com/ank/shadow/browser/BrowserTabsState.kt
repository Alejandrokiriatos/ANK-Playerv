package com.ank.shadow.browser

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver

/** Lightweight tab metadata. ANK Shadow currently uses one WebView, so switching tabs reloads the saved URL. */
data class BrowserTab(
    val id: String,
    val url: String = ""
)

data class BrowserTabsState(
    val tabs: List<BrowserTab> = listOf(BrowserTab("tab-1")),
    val activeTabId: String = "tab-1"
) {
    val activeTab: BrowserTab
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()

    fun open(): BrowserTabsState {
        if (tabs.size >= MAX_TABS) return this
        var nextNumber = 1
        while (tabs.any { it.id == "tab-$nextNumber" }) nextNumber++
        val newTab = BrowserTab("tab-$nextNumber")
        return copy(tabs = tabs + newTab, activeTabId = newTab.id)
    }

    fun select(id: String): BrowserTabsState =
        if (tabs.any { it.id == id }) copy(activeTabId = id) else this

    fun updateActiveUrl(url: String): BrowserTabsState =
        copy(tabs = tabs.map { if (it.id == activeTabId) it.copy(url = url) else it })

    fun close(id: String): BrowserTabsState {
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0) return this
        if (tabs.size == 1) {
            return copy(tabs = listOf(BrowserTab(id)), activeTabId = id)
        }

        val remaining = tabs.filterNot { it.id == id }
        val nextActive = if (id == activeTabId) {
            remaining[(index - 1).coerceAtLeast(0).coerceAtMost(remaining.lastIndex)].id
        } else {
            activeTabId
        }
        return copy(tabs = remaining, activeTabId = nextActive)
    }

    companion object {
        const val MAX_TABS = 8

        val Saver: Saver<BrowserTabsState, List<String>> = listSaver(
            save = { state ->
                listOf(state.activeTabId) + state.tabs.flatMap { listOf(it.id, it.url) }
            },
            restore = { saved ->
                val restoredTabs = saved.drop(1)
                    .chunked(2)
                    .filter { it.size == 2 }
                    .map { BrowserTab(it[0], it[1]) }
                    .ifEmpty { listOf(BrowserTab("tab-1")) }
                val activeId = restoredTabs.firstOrNull { it.id == saved.firstOrNull() }?.id
                    ?: restoredTabs.first().id
                BrowserTabsState(restoredTabs, activeId)
            }
        )
    }
}
