package com.rewardrail.offerwall.internal

import java.net.URI
import java.util.Locale

/**
 * Where a link tapped inside the offerwall goes. Rewardrail's own pages stay in the WebView; an offer's store page,
 * the advertiser's tracker and app links (market:, intent:) leave for the Play Store or the browser, so attribution
 * works as it does for any install. Script and file links are dropped.
 */
internal object UrlRouter {
    enum class Route { WALL, EXTERNAL, BLOCK }

    private val BLOCKED = setOf("javascript", "file", "content", "data", "blob", "about")

    fun route(url: String, wallHost: String): Route {
        val scheme = url.substringBefore(':', "").lowercase(Locale.ROOT)
        if (scheme.isEmpty() || scheme in BLOCKED) return Route.BLOCK
        if (scheme != "http" && scheme != "https") return Route.EXTERNAL   // market:, intent:, upi:, tel:, mailto:
        val host = runCatching { URI(url).host?.lowercase(Locale.ROOT) }.getOrNull() ?: return Route.BLOCK
        return if (host == wallHost.lowercase(Locale.ROOT)) Route.WALL else Route.EXTERNAL
    }

    /** "market://details?id=x" → the Play Store web page, for phones without the Play Store app. */
    fun marketToWeb(url: String): String? =
        if (url.startsWith("market://", ignoreCase = true)) "https://play.google.com/store/apps/" + url.substringAfter("market://") else null
}
