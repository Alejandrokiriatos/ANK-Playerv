package com.ank.shadow.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BrowserAddressResolverTest {
    @Test fun domainWithoutSchemeUsesHttps() {
        assertEquals("https://example.com/path", BrowserAddressResolver.resolve("example.com/path", SearchProvider.GOOGLE))
    }
    @Test fun explicitHttpsAddressIsPreserved() {
        val url = "https://example.com/search?q=ank"
        assertEquals(url, BrowserAddressResolver.resolve(url, SearchProvider.BING))
    }
    @Test fun plainTextUsesSelectedSearchEngine() {
        assertEquals("https://duckduckgo.com/?q=ank+shadow", BrowserAddressResolver.resolve("ank shadow", SearchProvider.DUCKDUCKGO))
    }
    @Test fun specialCharactersAreEncoded() {
        assertEquals("https://www.google.com/search?q=rock+%26+roll", BrowserAddressResolver.resolve("rock & roll", SearchProvider.GOOGLE))
    }
    @Test fun unsupportedSchemesAreTreatedAsSearchText() {
        assertEquals(
            "https://www.google.com/search?q=javascript%3A%2F%2Falert%281%29",
            BrowserAddressResolver.resolve("javascript://alert(1)", SearchProvider.GOOGLE)
        )
    }
    @Test fun blankInputDoesNothing() {
        assertNull(BrowserAddressResolver.resolve("   ", SearchProvider.GOOGLE))
    }
}
