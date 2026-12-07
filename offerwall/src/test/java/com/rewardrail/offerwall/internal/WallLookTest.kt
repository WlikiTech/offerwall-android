package com.rewardrail.offerwall.internal

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WallLookTest {
    private val body = """{"ok":true,"wall_url":"https://offer.trackopia.in/wall/pk_x?uid=u","expires_in":900,
        "look":{"mode":"auto","brand":"#5B3CC4","bg":"#f4f5fa","bg_dark":"#0f1218","logo_url":null}}"""

    @Test fun the_session_answer_brings_the_walls_colours() {
        val opened = SessionResult.parse(200, body) as SessionResult.Opened
        val look = opened.look!!
        assertEquals("auto", look.mode)
        assertEquals(0xFF5B3CC4.toInt(), look.brand)
        assertEquals(0xFFF4F5FA.toInt(), look.background(nightMode = false))
        assertEquals(0xFF0F1218.toInt(), look.background(nightMode = true))   // auto follows the phone
        assertEquals(look, WallLook.parse(look.toJson()))                        // kept on the phone as it came
    }

    @Test fun a_dark_or_light_wall_ignores_the_phones_mode() {
        val dark = WallLook.parse(JSONObject("""{"mode":"dark","brand":"#22c55e","bg":"#f4f5fa","bg_dark":"#101828"}"""))!!
        assertEquals(0xFF101828.toInt(), dark.background(nightMode = false))
        val light = WallLook.parse(JSONObject("""{"mode":"light","brand":"#22c55e","bg":"#ffffff","bg_dark":"#101828"}"""))!!
        assertEquals(0xFFFFFFFF.toInt(), light.background(nightMode = true))
    }

    @Test fun an_old_server_or_a_bad_look_is_no_look() {
        val opened = SessionResult.parse(200, """{"ok":true,"wall_url":"https://offer.trackopia.in/wall/pk_x"}""") as SessionResult.Opened
        assertNull(opened.look)
        assertNull(WallLook.parse(JSONObject("""{"mode":"neon","brand":"#22c55e","bg":"#fff","bg_dark":"#101828"}""")))
        assertNull(WallLook.parse(JSONObject("""{"mode":"light","brand":"red","bg":"#ffffff","bg_dark":"#101828"}""")))
        assertTrue(WallLook.color("#ABCDEF") == 0xFFABCDEF.toInt())
    }
}
