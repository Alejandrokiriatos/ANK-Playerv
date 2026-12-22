package com.ank.shadow.browser

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/** Host-based request filter. This blocks known ad/tracker hosts, not cosmetic page elements. */
object HostBlocklistRules {
    val builtIn: Set<String> = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "adnxs.com",
        "amazon-adsystem.com",
        "criteo.com",
        "taboola.com",
        "outbrain.com",
        "rubiconproject.com",
        "pubmatic.com",
        "openx.net",
        "scorecardresearch.com",
        "hotjar.com",
        "google-analytics.com",
        "adsrvr.org",
        "adcolony.com",
        "applovin.com",
        "appsflyer.com",
        "adjust.com",
        "unityads.unity3d.com",
        "ads.tiktok.com"
    )

    fun parseHosts(content: String): Set<String> {
        val domains = LinkedHashSet<String>()
        content.lineSequence().forEach { rawLine ->
            val line = rawLine.substringBefore('#').trim()
            if (line.isEmpty()) return@forEach
            val fields = line.split(Regex("\\s+"))
            if (fields.size < 2 || (fields[0] != "0.0.0.0" && fields[0] != "127.0.0.1")) {
                return@forEach
            }
            fields.drop(1).forEach { field ->
                normalizeDomain(field)?.let(domains::add)
            }
        }
        return domains
    }

    fun normalizeDomain(value: String?): String? {
        val host = value?.trim()?.trimEnd('.')?.lowercase(Locale.ROOT) ?: return null
        if (host.length !in 1..253 || host == "localhost" || host.endsWith(".localhost")) return null
        val labels = host.split('.')
        if (labels.size < 2) return null
        if (labels.any { label ->
                label.isEmpty() || label.length > 63 ||
                    label.first() == '-' || label.last() == '-' ||
                    label.any { it !in 'a'..'z' && it !in '0'..'9' && it != '-' }
            }
        ) return null
        return host
    }

    fun matches(host: String?, blockedDomains: Set<String>): Boolean {
        var candidate = normalizeDomain(host) ?: return false
        while (true) {
            if (candidate in blockedDomains) return true
            val dot = candidate.indexOf('.')
            if (dot < 0) return false
            candidate = candidate.substring(dot + 1)
        }
    }
}

/** Keeps a small offline ruleset and offers an explicit, bounded online refresh. */
class HostBlocklistRepository(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var activeRules: Set<String> = loadRules()

    val ruleCount: Int
        get() = activeRules.size

    fun shouldBlock(host: String?): Boolean = HostBlocklistRules.matches(host, activeRules)

    fun updateAsync(onComplete: (Result<Int>) -> Unit) {
        Thread({
            var connection: HttpURLConnection? = null
            val result = runCatching {
                connection = URL(SOURCE_URL).openConnection() as HttpURLConnection
                connection!!.connectTimeout = CONNECT_TIMEOUT_MS
                connection!!.readTimeout = READ_TIMEOUT_MS
                connection!!.requestMethod = "GET"
                connection!!.instanceFollowRedirects = true
                connection!!.setRequestProperty("User-Agent", "ANK-Shadow/0.1")
                connection!!.setRequestProperty("Accept", "text/plain")
                val responseCode = connection!!.responseCode
                if (responseCode !in 200..299) throw IOException("HTTP $responseCode")

                val content = connection!!.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                    val text = StringBuilder()
                    val buffer = CharArray(8192)
                    var total = 0
                    while (true) {
                        val count = reader.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > MAX_RESPONSE_CHARS) throw IOException("Lista demasiado grande")
                        text.append(buffer, 0, count)
                    }
                    text.toString()
                }
                val downloadedRules = HostBlocklistRules.parseHosts(content)
                if (downloadedRules.size !in MIN_REMOTE_RULES..MAX_REMOTE_RULES) {
                    throw IOException("Lista remota incompleta o inválida")
                }

                preferences.edit()
                    .putStringSet(STORED_RULES_KEY, HashSet(downloadedRules))
                    .apply()
                activeRules = HostBlocklistRules.builtIn + downloadedRules
                activeRules.size
            }
            connection?.disconnect()
            Handler(Looper.getMainLooper()).post { onComplete(result) }
        }, "ANK-Blocklist-Update").start()
    }

    private fun loadRules(): Set<String> {
        val saved = preferences.getStringSet(STORED_RULES_KEY, null).orEmpty()
            .mapNotNull(HostBlocklistRules::normalizeDomain)
            .toSet()
        return HostBlocklistRules.builtIn + saved
    }

    private companion object {
        const val PREFERENCES_NAME = "ank_shadow_blocklist"
        const val STORED_RULES_KEY = "stevenblack_hosts"
        const val CONNECT_TIMEOUT_MS = 12_000
        const val READ_TIMEOUT_MS = 12_000
        const val MAX_RESPONSE_CHARS = 1_500_000
        const val MIN_REMOTE_RULES = 100
        const val MAX_REMOTE_RULES = 80_000
        const val SOURCE_URL =
            "https://raw.githubusercontent.com/StevenBlack/hosts/master/data/StevenBlack/hosts"
    }
}
