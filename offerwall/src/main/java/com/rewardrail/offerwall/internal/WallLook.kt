package com.rewardrail.offerwall.internal

import android.content.Context
import org.json.JSONObject

/**
 * The wall's colours as the server sent them with the last session (look: mode, brand, bg, bg_dark), kept on the
 * phone per placement, so the next loading screen already looks like the wall. The app's own loader colour wins.
 */
internal data class WallLook(val mode: String, val brand: Int, val bg: Int, val bgDark: Int) {
    /** The page background the wall paints: dark mode, or "auto" on a phone in dark mode, takes the dark one. */
    fun background(nightMode: Boolean): Int = if (mode == "dark" || (mode == "auto" && nightMode)) bgDark else bg

    fun toJson(): JSONObject = JSONObject().put("mode", mode).put("brand", hex(brand)).put("bg", hex(bg)).put("bg_dark", hex(bgDark))

    companion object {
        private const val PREFS = "com.rewardrail.offerwall"

        /** {"mode":"light","brand":"#5b3cc4","bg":"#f4f5fa","bg_dark":"#0f1218",…}, or null when any part is missing. */
        fun parse(json: JSONObject?): WallLook? {
            json ?: return null
            val mode = json.optString("mode").takeIf { it in setOf("light", "dark", "auto") } ?: return null
            return WallLook(mode, color(json.optString("brand")) ?: return null, color(json.optString("bg")) ?: return null, color(json.optString("bg_dark")) ?: return null)
        }

        /** "#rrggbb" as an opaque ARGB colour. */
        fun color(hex: String?): Int? {
            if (hex == null || !Regex("^#[0-9a-fA-F]{6}$").matches(hex)) return null
            return (0xFF000000L or hex.substring(1).toLong(16)).toInt()
        }

        private fun hex(argb: Int): String = String.format("#%06x", argb and 0xFFFFFF)

        private fun key(placement: String?): String = "look:" + (placement ?: "")

        fun load(context: Context, placement: String?): WallLook? = runCatching {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            parse(JSONObject(prefs.getString(key(placement), null) ?: prefs.getString(key(null), null) ?: return null))
        }.getOrNull()

        fun save(context: Context, placement: String?, look: WallLook) {
            runCatching { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(key(placement), look.toJson().toString()).apply() }
        }
    }
}
