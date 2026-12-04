package com.rewardrail.offerwall.internal

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Debug
import android.provider.Settings
import android.telephony.TelephonyManager
import android.view.accessibility.AccessibilityManager
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.TimeZone

/**
 * What the SDK tells the server about the device. Only facts any app can read without asking the user:
 * no IMEI, serial, MAC, phone number, Android ID, accounts, location or list of installed apps.
 * Every check is wrapped: a phone that refuses one still opens the offerwall.
 */
internal object DeviceSignals {

    fun collect(context: Context): JSONObject {
        val out = JSONObject()
        fun put(key: String, value: () -> Any?) {
            runCatching { value() }.getOrNull()?.let { out.put(key, it) }
        }
        put("model") { Build.MODEL }
        put("manufacturer") { Build.MANUFACTURER }
        put("os_api") { Build.VERSION.SDK_INT }
        put("os_version") { Build.VERSION.RELEASE }
        put("locale") { Checks.locale(Locale.getDefault()) }
        put("timezone") { TimeZone.getDefault().id }
        put("screen") { context.resources.displayMetrics.let { Checks.screen(it.widthPixels, it.heightPixels, it.density) } }
        put("emulator") { Checks.isEmulator(buildInfo()) }
        put("rooted") { Checks.isRooted(Build.TAGS) { File(it).exists() } }
        put("debuggable") { (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0 || Debug.isDebuggerConnected() }
        put("adb") { Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1 }
        put("dev_options") { Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1 }
        put("vpn") { vpnOn(context) }
        put("sim_country") { telephony(context)?.simCountryIso?.takeIf { it.length == 2 } }
        put("network_country") { telephony(context)?.networkCountryIso?.takeIf { it.length == 2 } }
        put("install_source") { installer(context) ?: "none" }
        put("cloned") { Checks.isCloned(context.applicationInfo.dataDir, context.packageName) }
        put("automation") { automationOn(context) }
        return out
    }

    fun appVersion(context: Context): String? = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull()

    private fun buildInfo() = BuildInfo(Build.FINGERPRINT, Build.MODEL, Build.MANUFACTURER, Build.BRAND, Build.DEVICE, Build.PRODUCT, Build.HARDWARE, Build.TAGS)

    private fun telephony(context: Context) = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager

    private fun vpnOn(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    }

    /** The store that installed this app ("com.android.vending" for Google Play), or null when none did (sideloaded). */
    @Suppress("DEPRECATION")
    private fun installer(context: Context): String? {
        val pm: PackageManager = context.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pm.getInstallSourceInfo(context.packageName).installingPackageName
        } else {
            pm.getInstallerPackageName(context.packageName)
        }
    }

    /** An accessibility service that can both read the screen and tap on it is on: the profile of auto-clickers. */
    private fun automationOn(context: Context): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager ?: return false
        if (!am.isEnabled) return false
        val gestures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) AccessibilityServiceInfo.CAPABILITY_CAN_PERFORM_GESTURES else return false
        return am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any {
            (it.capabilities and gestures) != 0 && (it.capabilities and AccessibilityServiceInfo.CAPABILITY_CAN_RETRIEVE_WINDOW_CONTENT) != 0
        }
    }
}
