package com.ank.shadow.browser

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class SearchProvider(
    val id: String,
    val label: String,
    val shortLabel: String,
    private val endpoint: String
) {
    GOOGLE("google", "Google", "GOOGLE", "https://www.google.com/search?q="),
    BING("bing", "Bing", "BING", "https://www.bing.com/search?q="),
    DUCKDUCKGO("duckduckgo", "DuckDuckGo", "DUCK", "https://duckduckgo.com/?q="),
    BRAVE("brave", "Brave Search", "BRAVE", "https://search.brave.com/search?q="),
    STARTPAGE("startpage", "Startpage", "START", "https://www.startpage.com/sp/search?query=");

    fun searchUrl(query: String): String =
        endpoint + URLEncoder.encode(query, StandardCharsets.UTF_8.name())

    companion object {
        fun fromId(id: String?): SearchProvider =
            entries.firstOrNull { it.id == id } ?: GOOGLE
    }
}

object BrowserAddressResolver {
    fun resolve(input: String, provider: SearchProvider): String? {
        val value = input.trim()
        if (value.isEmpty()) return null

        val explicitScheme = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*)://").find(value)
        if (explicitScheme != null) {
            val scheme = explicitScheme.groupValues[1].lowercase()
            return if (scheme == "http" || scheme == "https") value else provider.searchUrl(value)
        }

        val looksLikeHost = !value.any(Char::isWhitespace) &&
            (value.contains('.') || value.startsWith("localhost", ignoreCase = true))

        return if (looksLikeHost) "https://$value" else provider.searchUrl(value)
    }
}
