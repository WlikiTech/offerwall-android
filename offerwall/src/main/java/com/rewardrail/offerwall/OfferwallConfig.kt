package com.rewardrail.offerwall

import android.content.Context
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes

/**
 * How the offerwall opens in this app. Build it once, in Application.onCreate:
 *
 * ```
 * val config = OfferwallConfig.Builder(this, "pk_live_…")
 *     .fullscreen(true)
 *     .loaderBackgroundColor(Color.parseColor("#101828"))
 *     .build()
 * Rewardrail.init(config)
 * ```
 */
public class OfferwallConfig private constructor(
    internal val context: Context,
    /** The app's placement key from the Rewardrail panel (Apps & pages › the app › Keys). */
    public val placementKey: String,
    /** Rewardrail's server. Leave unset; set only for a test server. */
    public val endpoint: String,
    public val fullscreen: Boolean,
    @ColorInt public val loaderBackgroundColor: Int?,
    @DrawableRes public val loaderLogo: Int?,
    /** The user allowed personalised ads: the Advertising ID may be sent (only if the app includes the ads-identifier library). */
    public val advertisingIdConsent: Boolean,
) {
    public class Builder(context: Context, private val placementKey: String) {
        private val context = context.applicationContext
        private var endpoint: String = BuildConfig.DEFAULT_ENDPOINT
        private var fullscreen = false
        private var loaderBackgroundColor: Int? = null
        private var loaderLogo: Int? = null
        private var advertisingIdConsent = false

        /** A test server instead of Rewardrail's own, e.g. "http://10.0.2.2:8200" for a local one. */
        public fun endpoint(url: String): Builder = apply { endpoint = url.trimEnd('/') }

        /** Hide the status and navigation bars while the offerwall is open. */
        public fun fullscreen(enabled: Boolean): Builder = apply { fullscreen = enabled }

        /** The colour behind the loading spinner (the app's brand colour). */
        public fun loaderBackgroundColor(@ColorInt color: Int): Builder = apply { loaderBackgroundColor = color }

        /** The app's logo above the loading spinner. */
        public fun loaderLogo(@DrawableRes drawable: Int): Builder = apply { loaderLogo = drawable }

        /**
         * Call with true only after the user agreed to personalised ads (your consent screen). Without it the
         * Advertising ID is never read. It can be changed later with [Rewardrail.setAdvertisingIdConsent].
         */
        public fun advertisingIdConsent(granted: Boolean): Builder = apply { advertisingIdConsent = granted }

        public fun build(): OfferwallConfig {
            require(placementKey.isNotBlank()) { "Rewardrail: the placement key is empty. Copy it from the Rewardrail panel." }
            require(endpoint.startsWith("https://") || isLocal(endpoint)) { "Rewardrail: the endpoint must use https." }
            return OfferwallConfig(context, placementKey.trim(), endpoint, fullscreen, loaderBackgroundColor, loaderLogo, advertisingIdConsent)
        }

        private fun isLocal(url: String): Boolean =
            Regex("^http://(10\\.0\\.2\\.2|10\\.0\\.3\\.2|127\\.0\\.0\\.1|localhost|192\\.168\\.\\d+\\.\\d+|10\\.\\d+\\.\\d+\\.\\d+)(:\\d+)?$").matches(url)
    }

    internal fun withAdvertisingIdConsent(granted: Boolean): OfferwallConfig =
        OfferwallConfig(context, placementKey, endpoint, fullscreen, loaderBackgroundColor, loaderLogo, granted)
}
