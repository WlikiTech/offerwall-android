package com.rewardrail.offerwall.internal

import android.os.Build
import com.rewardrail.offerwall.RewardrailError
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** POST /sdk/v1/session over HttpURLConnection (no extra libraries in the app). Blocking: call off the main thread. */
internal class SessionClient(private val endpoint: String, private val sdkVersion: String) {

    fun open(request: SessionRequest): SessionResult {
        val conn = try {
            URL("$endpoint/sdk/v1/session").openConnection() as HttpURLConnection
        } catch (e: IOException) {
            return SessionResult.Failed(RewardrailError(RewardrailError.Code.NETWORK, "Could not reach Rewardrail."))
        }
        return try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.doOutput = true
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("User-Agent", "Rewardrail-Android/$sdkVersion (Android ${Build.VERSION.RELEASE})")
            conn.outputStream.use { it.write(request.toJson().toString().toByteArray(Charsets.UTF_8)) }
            val status = conn.responseCode
            val body = (if (status < 400) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }
            SessionResult.parse(status, body)
        } catch (e: IOException) {
            SessionResult.Failed(RewardrailError(RewardrailError.Code.NETWORK, "No internet, or Rewardrail could not be reached."))
        } finally {
            conn.disconnect()
        }
    }
}
