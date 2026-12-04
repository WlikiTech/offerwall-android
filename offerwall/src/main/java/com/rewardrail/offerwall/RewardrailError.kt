package com.rewardrail.offerwall

/** Why the offerwall did not open. */
public class RewardrailError internal constructor(
    public val code: Code,
    public val message: String,
) {
    public enum class Code {
        /** [Rewardrail.init] was not called. */
        NOT_INITIALIZED,

        /** [Rewardrail.setUser] was not called. */
        NO_USER,

        /** The user link is not signed with this app's secret, or it is older than 15 minutes. */
        BAD_SIGNATURE,

        /** The app is not live on Rewardrail yet (or was paused). */
        NOT_LIVE,

        /** No internet, or Rewardrail could not be reached. */
        NETWORK,

        /** Too many opens in a short time. */
        RATE_LIMITED,

        /** Rewardrail answered with an error. */
        SERVER,

        /** The device has no working WebView. */
        WEBVIEW_UNAVAILABLE,
    }

    override fun toString(): String = "RewardrailError($code: $message)"
}
