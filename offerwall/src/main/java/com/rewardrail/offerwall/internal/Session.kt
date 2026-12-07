package com.rewardrail.offerwall.internal

import com.rewardrail.offerwall.RewardrailError
import com.rewardrail.offerwall.RewardrailError.Code
import org.json.JSONObject

/** The body of POST /sdk/v1/session (the server's Sdk\SessionController). */
internal data class SessionRequest(
    val placementKey: String,
    val userId: String,
    val timestamp: Long,
    val signature: String,
    val sdkVersion: String,
    val appPackage: String,
    val appVersion: String?,
    val device: JSONObject,
    val advertisingId: String?,
    val integrityToken: String?,
    val placement: String? = null,
    val language: String? = null,
    val subs: Map<String, String> = emptyMap(),
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("pk", placementKey)
        put("uid", userId)
        put("ts", timestamp)
        put("sig", signature.lowercase())
        advertisingId?.let { put("did", it) }
        put("sdk", JSONObject().put("platform", "android").put("version", sdkVersion))
        put("app", JSONObject().put("package", appPackage).apply { appVersion?.let { put("version", it) } })
        put("device", device)
        integrityToken?.let { put("integrity", JSONObject().put("token", it)) }
        placement?.let { put("placement", it) }
        language?.let { put("lang", it) }
        if (subs.isNotEmpty()) put("subs", JSONObject(subs))
    }
}

internal sealed class SessionResult {
    data class Opened(val wallUrl: String, val look: WallLook? = null) : SessionResult()
    data class Failed(val error: RewardrailError) : SessionResult()

    companion object {
        /** The server's answer: {"ok":true,"wall_url":…,"look":{…}} or {"ok":false,"error":"bad_signature","message":…}. */
        fun parse(status: Int, body: String?): SessionResult {
            val json = runCatching { JSONObject(body ?: "") }.getOrNull()
            val url = json?.optString("wall_url").orEmpty()
            if (status in 200..299 && json?.optBoolean("ok") == true && (url.startsWith("https://") || url.startsWith("http://"))) {
                return Opened(url, WallLook.parse(json.optJSONObject("look")))
            }
            val message = json?.optString("message")?.takeIf { it.isNotBlank() } ?: "Rewardrail answered HTTP $status."
            val code = when {
                status == 429 -> Code.RATE_LIMITED
                json?.optString("error") == "bad_signature" || status == 401 -> Code.BAD_SIGNATURE
                json?.optString("error") == "not_live" || status == 403 -> Code.NOT_LIVE
                else -> Code.SERVER
            }
            return Failed(RewardrailError(code, message))
        }
    }
}

/** A message the wall page sent through the JavaScript bridge: {"source":"rewardrail-offerwall","event":…,"data":{…}}. */
internal data class BridgeEvent(val event: String, val data: JSONObject) {
    companion object {
        fun parse(message: String?): BridgeEvent? {
            val json = runCatching { JSONObject(message ?: return null) }.getOrNull() ?: return null
            if (json.optString("source") != "rewardrail-offerwall") return null
            val event = json.optString("event").takeIf { it.matches(Regex("^[a-z_]{1,40}$")) } ?: return null
            return BridgeEvent(event, json.optJSONObject("data") ?: JSONObject())
        }
    }
}
