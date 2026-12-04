package com.rewardrail.offerwall

/**
 * Who is opening the offerwall, signed by the app's own server (the app secret must never be inside the app):
 *
 *     signature = HMAC-SHA256( placementKey + "|" + userId + "|" + timestamp , appSecret )   → lowercase hex
 *
 * It is the same signature as a web wall link. A signature is good for 15 minutes, so fetch a fresh one from your
 * server each time before [Rewardrail.showOfferwall].
 *
 * @param userId your id for the user (the same id comes back in the reward callback as {user_id})
 * @param timestamp Unix seconds when your server signed it
 * @param signature 64 hex characters
 */
public data class UserLink(
    public val userId: String,
    public val timestamp: Long,
    public val signature: String,
) {
    init {
        require(userId.isNotBlank() && userId.length <= 120) { "Rewardrail: userId must be 1–120 characters." }
        require(signature.matches(Regex("^[0-9a-fA-F]{64}$"))) { "Rewardrail: signature must be 64 hex characters (HMAC-SHA256)." }
    }

    override fun toString(): String = "UserLink(userId=$userId, timestamp=$timestamp)"   // never log the signature
}
