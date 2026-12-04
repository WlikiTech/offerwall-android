package com.rewardrail.sample

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.rewardrail.offerwall.OfferwallListener
import com.rewardrail.offerwall.Rewardrail
import com.rewardrail.offerwall.RewardrailError
import com.rewardrail.offerwall.UserLink
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** One screen: a user id, "Open offerwall", and every listener event written below it. */
class MainActivity : Activity() {
    private lateinit var log: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val userId = EditText(this).apply { setText("sample-user-1"); hint = "User id"; inputType = InputType.TYPE_CLASS_TEXT }
        val adConsent = CheckBox(this).apply { text = "User allowed personalised ads" }
        val open = Button(this).apply { text = "Open offerwall" }
        log = TextView(this).apply { text = "SDK ${Rewardrail.VERSION} · ${BuildConfig.RR_ENDPOINT}\n" }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            addView(userId, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(adConsent)
            addView(open, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(log, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = pad })
        })

        open.setOnClickListener {
            Rewardrail.setAdvertisingIdConsent(adConsent.isChecked)
            Rewardrail.setUser(signOnYourServer(userId.text.toString().trim()))
            Rewardrail.showOfferwall(this, object : OfferwallListener {
                override fun onOfferwallShowed() = write("showed")
                override fun onOfferStarted(offerId: String) = write("offer started: $offerId")
                override fun onOfferwallClosed() = write("closed: refresh the user's coins from your server")
                override fun onFailed(error: RewardrailError) = write("failed: ${error.code} · ${error.message}")
            })
        }
    }

    /**
     * DEMO ONLY. A real app asks its own server for this: the app secret must never be inside an app.
     * signature = HMAC-SHA256(placementKey|userId|timestamp, secret)
     */
    private fun signOnYourServer(userId: String): UserLink {
        val ts = System.currentTimeMillis() / 1000
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(BuildConfig.RR_SECRET.toByteArray(), "HmacSHA256")) }
        val sig = mac.doFinal("${BuildConfig.RR_PLACEMENT_KEY}|$userId|$ts".toByteArray()).joinToString("") { "%02x".format(it) }
        return UserLink(userId, ts, sig)
    }

    private fun write(line: String) {
        log.append(SimpleDateFormat("HH:mm:ss", Locale.US).format(Date()) + "  " + line + "\n")
    }
}
