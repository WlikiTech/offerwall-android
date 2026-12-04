package com.rewardrail.sample

import android.app.Application
import android.graphics.Color
import com.rewardrail.offerwall.OfferwallConfig
import com.rewardrail.offerwall.Rewardrail

class SampleApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Rewardrail.init(
            OfferwallConfig.Builder(this, BuildConfig.RR_PLACEMENT_KEY.ifBlank { "pk_missing" })
                .endpoint(BuildConfig.RR_ENDPOINT)
                .loaderBackgroundColor(Color.parseColor("#F5F3FF"))
                .build(),
        )
    }
}
