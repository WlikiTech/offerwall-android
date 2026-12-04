package com.rewardrail.offerwall.internal

import android.content.Context

/**
 * The Advertising ID, only when (1) the user allowed it (OfferwallConfig.advertisingIdConsent), (2) the app itself
 * includes com.google.android.gms:play-services-ads-identifier, and (3) the user has not turned ads personalisation
 * off. It is sent to Rewardrail's server, which keeps only a hash of it. Blocking: call off the main thread.
 */
internal object AdvertisingId {
    fun read(context: Context): String? = try {
        Class.forName("com.google.android.gms.ads.identifier.AdvertisingIdClient")
        val info = com.google.android.gms.ads.identifier.AdvertisingIdClient.getAdvertisingIdInfo(context.applicationContext)
        if (info.isLimitAdTrackingEnabled) null else Checks.usableAdId(info.id)
    } catch (t: Throwable) {
        null   // the library is not in the app, or Play services did not answer
    }
}
