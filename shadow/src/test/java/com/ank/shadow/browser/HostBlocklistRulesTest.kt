package com.ank.shadow.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HostBlocklistRulesTest {
    @Test
    fun parsesHostsFormatAndIgnoresCommentsAndInvalidEntries() {
        val source = """
            # tracker rules
            0.0.0.0 ads.example.com
            127.0.0.1 pixel.example.net analytics.example.net
            ::1 ipv6.example.org
            0.0.0.0 localhost
            0.0.0.0 invalid_domain.example
        """.trimIndent()

        assertEquals(
            setOf("ads.example.com", "pixel.example.net", "analytics.example.net"),
            HostBlocklistRules.parseHosts(source)
        )
    }

    @Test
    fun matchesExactDomainsAndTheirSubdomains() {
        val rules = setOf("ads.example.com")

        assertTrue(HostBlocklistRules.matches("ads.example.com", rules))
        assertTrue(HostBlocklistRules.matches("cdn.ads.example.com", rules))
        assertFalse(HostBlocklistRules.matches("notads.example.com", rules))
        assertFalse(HostBlocklistRules.matches("example.com", rules))
    }

    @Test
    fun matchingIsCaseInsensitiveAndIgnoresTrailingDot() {
        assertTrue(HostBlocklistRules.matches("CDN.ADS.EXAMPLE.COM.", setOf("ads.example.com")))
    }

    @Test
    fun invalidHostsAreNotBlocked() {
        val rules = setOf("example.com")

        assertFalse(HostBlocklistRules.matches("localhost", rules))
        assertFalse(HostBlocklistRules.matches("https://example.com/path", rules))
        assertFalse(HostBlocklistRules.matches(null, rules))
    }

    @Test
    fun builtInRulesIncludeCommonAdAndTrackingHosts() {
        assertTrue(HostBlocklistRules.matches("secure.doubleclick.net", HostBlocklistRules.builtIn))
        assertFalse(HostBlocklistRules.matches("doubleclick.example.net", HostBlocklistRules.builtIn))
    }
}
