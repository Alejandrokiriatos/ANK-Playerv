package com.ank.shadow.browser

import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserTabsStateTest {
    @Test
    fun opensTabsAndSelectsTheNewTab() {
        val updated = BrowserTabsState().open()

        assertEquals(2, updated.tabs.size)
        assertEquals("tab-2", updated.activeTabId)
        assertEquals("", updated.activeTab.url)
    }

    @Test
    fun doesNotOpenMoreThanEightTabs() {
        val state = (1..BrowserTabsState.MAX_TABS).fold(BrowserTabsState()) { current, _ ->
            current.open()
        }

        assertEquals(BrowserTabsState.MAX_TABS, state.tabs.size)
        assertSame(state, state.open())
    }

    @Test
    fun updatesOnlyTheActiveTabUrl() {
        val first = BrowserTabsState().updateActiveUrl("https://one.example")
        val second = first.open().updateActiveUrl("https://two.example")

        assertEquals("https://one.example", second.tabs.first().url)
        assertEquals("https://two.example", second.activeTab.url)
    }

    @Test
    fun closingActiveTabSelectsThePreviousAvailableTab() {
        val state = BrowserTabsState()
            .updateActiveUrl("https://one.example")
            .open()
            .updateActiveUrl("https://two.example")
            .open()
            .updateActiveUrl("https://three.example")

        val updated = state.close(state.activeTabId)

        assertEquals(2, updated.tabs.size)
        assertEquals("tab-2", updated.activeTabId)
        assertEquals("https://two.example", updated.activeTab.url)
    }

    @Test
    fun closingInactiveTabKeepsTheActiveTab() {
        val state = BrowserTabsState().open().updateActiveUrl("https://two.example")
        val updated = state.close("tab-1")

        assertEquals("tab-2", updated.activeTabId)
        assertEquals("https://two.example", updated.activeTab.url)
    }

    @Test
    fun invalidTabIdsDoNotChangeTheState() {
        val state = BrowserTabsState().open().updateActiveUrl("https://two.example")

        assertEquals(state, state.select("missing"))
        assertEquals(state, state.close("missing"))
    }

    @Test
    fun closingLastTabResetsItToHome() {
        val state = BrowserTabsState().updateActiveUrl("https://one.example")
        val updated = state.close("tab-1")

        assertEquals(1, updated.tabs.size)
        assertEquals("tab-1", updated.activeTabId)
        assertEquals("", updated.activeTab.url)
    }

    @Test
    fun saveableStateRestoresEveryTabAndTheActiveSelection() {
        val state = BrowserTabsState()
            .updateActiveUrl("https://one.example")
            .open()
            .updateActiveUrl("https://two.example")
        val saverScope = object : SaverScope {
            override fun canBeSaved(value: Any): Boolean = true
        }

        val saved = with(BrowserTabsState.Saver) {
            with(saverScope) { save(state) }
        }!!
        val restored = BrowserTabsState.Saver.restore(saved)!!

        assertEquals(state, restored)
        assertTrue(restored.tabs.any { it.url == "https://one.example" })
    }
}
