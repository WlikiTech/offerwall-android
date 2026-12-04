package com.rewardrail.offerwall.internal

import android.content.Context
import com.google.android.gms.tasks.Tasks
import com.google.android.play.core.integrity.IntegrityManagerFactory
import com.google.android.play.core.integrity.StandardIntegrityManager.PrepareIntegrityTokenRequest
import com.google.android.play.core.integrity.StandardIntegrityManager.StandardIntegrityTokenProvider
import com.google.android.play.core.integrity.StandardIntegrityManager.StandardIntegrityTokenRequest
import java.util.concurrent.TimeUnit

/**
 * Play Integrity (standard request) under Rewardrail's own Google Cloud project. The token is bound to the user link
 * by requestHash = sha256(pk|uid|ts) and decoded only on Rewardrail's server. Without a project number, or when Play
 * services cannot answer in time, there is no token and the server records "not checked": the wall still opens.
 */
internal class Integrity(context: Context, private val cloudProject: Long) {
    private val manager by lazy { IntegrityManagerFactory.createStandard(context.applicationContext) }

    @Volatile private var provider: StandardIntegrityTokenProvider? = null

    val enabled: Boolean get() = cloudProject > 0

    /** Prepare once at init (Google: warm up ahead of the request, it can take a few seconds). */
    fun warmUp() {
        if (!enabled) return
        runCatching {
            manager.prepareIntegrityToken(PrepareIntegrityTokenRequest.builder().setCloudProjectNumber(cloudProject).build())
                .addOnSuccessListener { provider = it }
        }
    }

    /** Blocking: call off the main thread. */
    fun token(requestHash: String, timeoutMs: Long): String? {
        if (!enabled) return null
        repeat(2) {   // a provider can expire: prepare again once
            try {
                val p = provider ?: Tasks.await(
                    manager.prepareIntegrityToken(PrepareIntegrityTokenRequest.builder().setCloudProjectNumber(cloudProject).build()),
                    timeoutMs, TimeUnit.MILLISECONDS,
                ).also { provider = it }
                return Tasks.await(p.request(StandardIntegrityTokenRequest.builder().setRequestHash(requestHash).build()), timeoutMs, TimeUnit.MILLISECONDS).token()
            } catch (e: Exception) {
                provider = null
            }
        }
        return null
    }
}
