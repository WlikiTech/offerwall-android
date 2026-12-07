package com.rewardrail.offerwall

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import com.rewardrail.offerwall.internal.AdvertisingId
import com.rewardrail.offerwall.internal.Checks
import com.rewardrail.offerwall.internal.DeviceSignals
import com.rewardrail.offerwall.internal.Integrity
import com.rewardrail.offerwall.internal.SessionClient
import com.rewardrail.offerwall.internal.SessionRequest
import com.rewardrail.offerwall.internal.SessionResult
import com.rewardrail.offerwall.internal.WallLook
import java.util.concurrent.Executors

/**
 * Rewardrail Offerwall for Android.
 *
 * ```
 * // Application.onCreate
 * Rewardrail.init(OfferwallConfig.Builder(this, "pk_live_…").build())
 *
 * // when the user taps "Earn coins": a user link signed by YOUR server, then open
 * Rewardrail.setUser(UserLink(userId, timestamp, signature))
 * Rewardrail.showOfferwall(activity, object : OfferwallListener {
 *     override fun onOfferwallClosed() { refreshCoinsFromServer() }
 * })
 *
 * // or a placement's own wall, in Hindi, with your own value for the reward callback
 * Rewardrail.showOfferwall(activity, OfferwallOptions.Builder().placement("games").language("hi").sub(1, "home_banner").build(), listener)
 * ```
 * Rewards reach your server through the app's reward callback (set in the Rewardrail panel), never through the app.
 */
public object Rewardrail {
    @JvmField
    public val VERSION: String = BuildConfig.SDK_VERSION

    @Suppress("StaticFieldLeak")   // holds the application context only (OfferwallConfig.Builder)
    @Volatile internal var config: OfferwallConfig? = null
        private set

    @Volatile private var user: UserLink? = null

    @Volatile internal var listener: OfferwallListener? = null

    @Volatile private var options: OfferwallOptions = OfferwallOptions.NONE

    private var integrity: Integrity? = null
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "rewardrail-offerwall").apply { isDaemon = true } }
    private val main = Handler(Looper.getMainLooper())

    /** Call once, in Application.onCreate. Safe to call again with a new config. */
    @JvmStatic
    @JvmOverloads
    public fun init(config: OfferwallConfig, listener: InitListener? = null) {
        this.config = config
        integrity = Integrity(config.context, BuildConfig.INTEGRITY_CLOUD_PROJECT).also { it.warmUp() }
        main.post { listener?.onInitSuccess() }
    }

    @JvmStatic
    public fun isInitialized(): Boolean = config != null

    /** The user, signed by your server. Set it again (with a fresh signature) before each [showOfferwall]. */
    @JvmStatic
    public fun setUser(link: UserLink) {
        user = link
    }

    /** The user changed their ads choice on your consent screen. */
    @JvmStatic
    public fun setAdvertisingIdConsent(granted: Boolean) {
        config = config?.withAdvertisingIdConsent(granted)
    }

    /** Opens the app's default wall over [activity]. Problems come back in [OfferwallListener.onFailed], never as exceptions. */
    @JvmStatic
    @JvmOverloads
    public fun showOfferwall(activity: Activity, listener: OfferwallListener? = null) {
        showOfferwall(activity, OfferwallOptions.NONE, listener)
    }

    /** Opens the offerwall over [activity] with [options]: a placement's own wall, a language, your sub1–sub5. */
    @JvmStatic
    @JvmOverloads
    public fun showOfferwall(activity: Activity, options: OfferwallOptions, listener: OfferwallListener? = null) {
        val error = when {
            config == null -> RewardrailError(RewardrailError.Code.NOT_INITIALIZED, "Call Rewardrail.init() first, in Application.onCreate.")
            user == null -> RewardrailError(RewardrailError.Code.NO_USER, "Call Rewardrail.setUser() with a user link signed by your server first.")
            else -> null
        }
        if (error != null) {
            main.post { listener?.onFailed(error) }
            return
        }
        this.listener = listener
        this.options = options
        activity.startActivity(Intent(activity, OfferwallActivity::class.java))
    }

    /** The placement the offerwall is opening now (null: the default wall). */
    internal fun currentPlacement(): String? = options.placement

    /** The wall URL for this user and device, from Rewardrail's server (background thread, answer on the main thread). */
    internal fun openSession(context: Context, done: (SessionResult) -> Unit) {
        val cfg = config
        val u = user
        val opts = options
        if (cfg == null || u == null) {
            done(SessionResult.Failed(RewardrailError(RewardrailError.Code.NOT_INITIALIZED, "The offerwall was opened before Rewardrail.init() and setUser().")))
            return
        }
        val app = context.applicationContext
        worker.execute {
            val result = try {
                val request = SessionRequest(
                    placementKey = cfg.placementKey,
                    userId = u.userId,
                    timestamp = u.timestamp,
                    signature = u.signature,
                    sdkVersion = VERSION,
                    appPackage = app.packageName,
                    appVersion = DeviceSignals.appVersion(app),
                    device = DeviceSignals.collect(app),
                    advertisingId = if (cfg.advertisingIdConsent) AdvertisingId.read(app) else null,
                    integrityToken = integrity?.token(Checks.requestHash(cfg.placementKey, u.userId, u.timestamp), 4_000),
                    placement = opts.placement,
                    language = opts.language,
                    subs = opts.subs,
                )
                SessionClient(cfg.endpoint, VERSION).open(request)
            } catch (t: Throwable) {
                SessionResult.Failed(RewardrailError(RewardrailError.Code.SERVER, "The offerwall could not start: ${t.javaClass.simpleName}."))
            }
            if (result is SessionResult.Opened && result.look != null) WallLook.save(app, opts.placement, result.look)   // the next loader
            main.post { done(result) }
        }
    }
}
