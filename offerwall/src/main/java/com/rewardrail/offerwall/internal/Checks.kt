package com.rewardrail.offerwall.internal

import java.security.MessageDigest
import java.util.Locale

/** The fields of android.os.Build the emulator check reads (a plain class so the check runs in JVM tests). */
internal data class BuildInfo(
    val fingerprint: String,
    val model: String,
    val manufacturer: String,
    val brand: String,
    val device: String,
    val product: String,
    val hardware: String,
    val tags: String?,
)

/**
 * The device checks, as pure functions. Each is a hint for the server, never a decision: the server only flags the
 * user's clicks (a conversion from a flagged click waits for review), nothing is refused on the device.
 */
internal object Checks {
    private val SU_PATHS = listOf(
        "/system/bin/su", "/system/xbin/su", "/sbin/su", "/su/bin/su", "/system/su", "/vendor/bin/su",
        "/data/local/su", "/data/local/bin/su", "/data/local/xbin/su", "/system/sd/xbin/su",
        "/system/app/Superuser.apk", "/system/app/SuperSU.apk", "/sbin/.magisk", "/cache/.disable_magisk",
    )

    fun isEmulator(b: BuildInfo): Boolean {
        val fp = b.fingerprint.lowercase(Locale.ROOT)
        val model = b.model.lowercase(Locale.ROOT)
        val product = b.product.lowercase(Locale.ROOT)
        val hardware = b.hardware.lowercase(Locale.ROOT)
        return fp.startsWith("generic") || fp.startsWith("unknown") || fp.contains("emulator") || fp.contains("vbox") ||
            model.contains("google_sdk") || model.contains("emulator") || model.contains("android sdk built for") || model.startsWith("sdk_gphone") ||
            b.manufacturer.contains("Genymotion", ignoreCase = true) ||
            (b.brand.startsWith("generic") && b.device.startsWith("generic")) ||
            product == "google_sdk" || product.startsWith("sdk") || product.contains("emulator") || product.contains("simulator") || product.contains("vbox86") ||
            hardware == "goldfish" || hardware == "ranchu" || hardware.contains("vbox86") || hardware.contains("nox")
    }

    fun isRooted(tags: String?, exists: (String) -> Boolean): Boolean =
        tags?.contains("test-keys") == true || SU_PATHS.any { runCatching { exists(it) }.getOrDefault(false) }

    /**
     * The app runs as a second copy: a cloner ("Dual Apps", Parallel Space) or another Android user / work profile.
     * A normal install lives in /data/user/0/<package> (or /data/data/<package>).
     */
    fun isCloned(dataDir: String, packageName: String): Boolean {
        val dir = dataDir.trimEnd('/')
        if (!dir.endsWith("/$packageName")) return true   // a virtual container's own folder
        val user = Regex("^/data/user(?:_de)?/(\\d+)/").find("$dir/")?.groupValues?.get(1)
        return user != null && user != "0"
    }

    /** "1080x2400@2.625" */
    fun screen(width: Int, height: Int, density: Float): String =
        "${width}x${height}@" + density.toBigDecimal().stripTrailingZeros().toPlainString()

    /** "en-IN", "hi", from a Locale */
    fun locale(l: Locale): String = if (l.country.isNullOrEmpty()) l.language else "${l.language}-${l.country}"

    /** The requestHash given to Play Integrity: sha256("pk|uid|ts") in hex, the same as the server's SdkSessions::requestHash. */
    fun requestHash(placementKey: String, userId: String, timestamp: Long): String =
        MessageDigest.getInstance("SHA-256").digest("$placementKey|$userId|$timestamp".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    /** A real Advertising ID (not empty, not the all-zero id of "opted out"). */
    fun usableAdId(id: String?): String? =
        id?.trim()?.takeIf { it.length in 8..100 && it.any { c -> c != '0' && c != '-' } }?.lowercase(Locale.ROOT)
}
