package com.hindianimestuff.app

import android.net.Uri
import org.json.JSONObject

/**
 * Shared provider architecture for direct media sources.
 *
 * This deliberately resolves only direct media URLs from explicitly configured,
 * user-owned/licensed hosts. Website/embed pages need a provider-specific resolver
 * contract and are never treated as playable media URLs.
 */
data class SourceProvider(
    val id: String,
    val name: String,
    val type: String,
    val hosts: List<String>,
    val platforms: Set<String>,
    val enabled: Boolean,
    val priority: Int
)

object SourceProviderRegistry {
    @Volatile private var cached: List<SourceProvider>? = null

    fun load(json: String): List<SourceProvider> {
        val root = JSONObject(json)
        val arr = root.optJSONArray("providers") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val hosts = o.optJSONArray("hosts") ?: return@mapNotNull null
            val platforms = o.optJSONArray("platforms") ?: return@mapNotNull null
            SourceProvider(
                id = o.optString("id"),
                name = o.optString("name"),
                type = o.optString("type"),
                hosts = (0 until hosts.length()).map { hosts.optString(it).lowercase() },
                platforms = (0 until platforms.length()).map { platforms.optString(it).lowercase() }.toSet(),
                enabled = o.optBoolean("enabled", false),
                priority = o.optInt("priority", 100)
            )
        }.filter { it.id.isNotBlank() && it.type == "direct" && it.hosts.isNotEmpty() }
            .sortedBy { it.priority }
            .also { cached = it }
    }

    fun providers(): List<SourceProvider> = cached.orEmpty()

    fun acceptsDirectUrl(url: String, platform: String = "android"): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        if (uri.scheme?.lowercase() !in setOf("https", "http")) return false
        val host = uri.host?.lowercase() ?: return false
        return providers().any { provider ->
            provider.enabled && platform.lowercase() in provider.platforms &&
                provider.hosts.any { suffix -> host == suffix || host.endsWith(".$suffix") }
        }
    }
}
