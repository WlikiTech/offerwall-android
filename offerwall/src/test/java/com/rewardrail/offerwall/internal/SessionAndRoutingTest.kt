package com.rewardrail.offerwall.internal

import com.rewardrail.offerwall.RewardrailError.Code
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionAndRoutingTest {
    private fun request(adId: String? = null, token: String? = null) = SessionRequest(
        placementKey = "pk_test", userId = "user-7", timestamp = 1764500000, signature = "AB".repeat(32), sdkVersion = "0.1.0",
        appPackage = "com.game.coins", appVersion = "2.3.1", device = JSONObject().put("model", "Pixel 7").put("vpn", false),
        advertisingId = adId, integrityToken = token,
    )

    @Test fun the_request_has_the_fields_the_server_validates() {
        val json = request().toJson()
        assertEquals("pk_test", json.getString("pk"))
        assertEquals(1764500000L, json.getLong("ts"))
        assertEquals("ab".repeat(32), json.getString("sig"))
        assertEquals("android", json.getJSONObject("sdk").getString("platform"))
        assertEquals("com.game.coins", json.getJSONObject("app").getString("package"))
        assertEquals("Pixel 7", json.getJSONObject("device").getString("model"))
        assertFalse("no ad id unless allowed", json.has("did"))
        assertFalse(json.has("integrity"))

        val full = request(adId = "38400000-8cf0-11bd-b23e-10b96e40000d", token = "eyJ…").toJson()
        assertEquals("38400000-8cf0-11bd-b23e-10b96e40000d", full.getString("did"))
        assertEquals("eyJ…", full.getJSONObject("integrity").getString("token"))
    }

    @Test fun a_placement_language_and_subs_go_with_the_request_only_when_set() {
        val plain = request().toJson()
        assertFalse(plain.has("placement") || plain.has("lang") || plain.has("subs"))

        val o = com.rewardrail.offerwall.OfferwallOptions.Builder().placement(" Games ").language("hi").sub(3, "banner_2").sub(1, "spring").sub(2, "").build()
        val json = request().copy(placement = o.placement, language = o.language, subs = o.subs).toJson()
        assertEquals("games", json.getString("placement"))
        assertEquals("hi", json.getString("lang"))
        val subs = json.getJSONObject("subs")
        assertEquals(setOf("sub1", "sub3"), subs.keys().asSequence().toSet())
        assertEquals("spring", subs.getString("sub1"))
        assertEquals("banner_2", subs.getString("sub3"))
    }

    @Test fun options_refuse_what_the_server_would() {
        val b = com.rewardrail.offerwall.OfferwallOptions.Builder()
        for (bad in listOf<() -> Unit>({ b.placement("games corner") }, { b.placement("x".repeat(41)) }, { b.language("hindi") },
            { b.sub(6, "x") }, { b.sub(1, "a".repeat(101)) })) {
            assertTrue(runCatching(bad).exceptionOrNull() is IllegalArgumentException)
        }
        assertEquals("pt_BR", b.language("pt_BR").build().language)
        assertNull(b.placement("").build().placement)
    }

    @Test fun the_answer_becomes_a_wall_url_or_a_clear_error() {
        val ok = SessionResult.parse(200, """{"ok":true,"wall_url":"https://rr.test/wall/pk_test?uid=user-7&src=sdk","expires_in":900}""")
        assertEquals(SessionResult.Opened("https://rr.test/wall/pk_test?uid=user-7&src=sdk"), ok)

        val bad = SessionResult.parse(401, """{"ok":false,"error":"bad_signature","message":"The user link is not signed by this app, or it is older than 15 minutes."}""")
        assertTrue(bad is SessionResult.Failed && bad.error.code == Code.BAD_SIGNATURE && bad.error.message.contains("15 minutes"))
        assertEquals(Code.NOT_LIVE, (SessionResult.parse(403, """{"ok":false,"error":"not_live","message":"x"}""") as SessionResult.Failed).error.code)
        assertEquals(Code.RATE_LIMITED, (SessionResult.parse(429, "Too Many Attempts.") as SessionResult.Failed).error.code)
        assertEquals(Code.SERVER, (SessionResult.parse(500, "<html>") as SessionResult.Failed).error.code)
        assertEquals(Code.SERVER, (SessionResult.parse(200, """{"ok":true,"wall_url":"javascript:alert(1)"}""") as SessionResult.Failed).error.code)
    }

    @Test fun only_the_walls_own_messages_reach_the_app() {
        val e = BridgeEvent.parse("""{"source":"rewardrail-offerwall","event":"offer_started","data":{"offer_id":"of_123"}}""")
        assertEquals("offer_started", e?.event)
        assertEquals("of_123", e?.data?.getString("offer_id"))
        assertNull(BridgeEvent.parse("""{"source":"someone-else","event":"close"}"""))
        assertNull(BridgeEvent.parse("""{"source":"rewardrail-offerwall","event":"Close!"}"""))
        assertNull(BridgeEvent.parse("not json"))
        assertNull(BridgeEvent.parse(null))
    }

    @Test fun rewardrail_pages_stay_and_offers_leave() {
        val host = "rr.test"
        assertEquals(UrlRouter.Route.WALL, UrlRouter.route("https://rr.test/wall/pk_test/start?offer=1", host))
        assertEquals(UrlRouter.Route.EXTERNAL, UrlRouter.route("https://play.google.com/store/apps/details?id=com.x", host))
        assertEquals(UrlRouter.Route.EXTERNAL, UrlRouter.route("https://app.adjust.com/abc?click_id=1", host))
        assertEquals(UrlRouter.Route.EXTERNAL, UrlRouter.route("market://details?id=com.x", host))
        assertEquals(UrlRouter.Route.EXTERNAL, UrlRouter.route("intent://details?id=com.x#Intent;scheme=market;package=com.android.vending;end", host))
        assertEquals(UrlRouter.Route.BLOCK, UrlRouter.route("javascript:alert(1)", host))
        assertEquals(UrlRouter.Route.BLOCK, UrlRouter.route("file:///data/data/com.x/shared_prefs/a.xml", host))
        assertEquals(UrlRouter.Route.EXTERNAL, UrlRouter.route("https://rr.test.evil.com/x", host))
        assertEquals("https://play.google.com/store/apps/details?id=com.x", UrlRouter.marketToWeb("market://details?id=com.x"))
    }
}
