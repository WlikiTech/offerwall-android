package com.rewardrail.offerwall

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import com.rewardrail.offerwall.internal.BridgeEvent
import com.rewardrail.offerwall.internal.SessionResult
import com.rewardrail.offerwall.internal.UrlRouter
import com.rewardrail.offerwall.internal.WallLook
import java.net.URI

/**
 * The offerwall screen: a loader while the session opens, then Rewardrail's wall in a WebView. Rewardrail's own pages
 * stay inside; offers open the Play Store or the browser. The wall tells the app what happened through a JavaScript
 * bridge (ready, offer_started, close), which becomes [OfferwallListener] calls.
 */
public class OfferwallActivity : Activity() {
    private var web: WebView? = null
    private lateinit var loader: View
    private var wallHost: String = ""
    private var shown = false
    private var failed = false
    private val main = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val cfg = Rewardrail.config ?: return fail(RewardrailError(RewardrailError.Code.NOT_INITIALIZED, "Call Rewardrail.init() first."))
        if (cfg.fullscreen) hideSystemBars()

        val root = FrameLayout(this)
        val webView = try {
            WebView(this)
        } catch (e: Exception) {   // no WebView installed, or it is being updated
            return fail(RewardrailError(RewardrailError.Code.WEBVIEW_UNAVAILABLE, "This phone has no working WebView: update Android System WebView."))
        }
        web = webView
        configure(webView)
        loader = buildLoader(cfg, WallLook.load(this, Rewardrail.currentPlacement()))
        root.addView(webView, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        root.addView(loader, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        setContentView(root)

        Rewardrail.openSession(this) { result ->
            if (isFinishing || isDestroyed) return@openSession
            when (result) {
                is SessionResult.Opened -> {
                    wallHost = runCatching { URI(result.wallUrl).host }.getOrNull().orEmpty()
                    webView.loadUrl(result.wallUrl)
                }
                is SessionResult.Failed -> fail(result.error)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configure(webView: WebView) {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            setSupportMultipleWindows(false)
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            mediaPlaybackRequiresUserGesture = true
        }
        webView.addJavascriptInterface(Bridge(), "RewardrailAndroid")
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = handle(request.url.toString())

            @Deprecated("Android 6 and older")
            override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean = handle(url)

            override fun onPageFinished(view: WebView, url: String) {
                loader.visibility = View.GONE
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame && !shown) {
                    fail(RewardrailError(RewardrailError.Code.NETWORK, "The offerwall did not load: ${error.description}."))
                }
            }

            @android.annotation.TargetApi(Build.VERSION_CODES.O)
            override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                web = null
                finish()
                return true   // the WebView crashed: close the wall, not the app
            }
        }
    }

    /** true = handled here (not loaded in the WebView). */
    private fun handle(url: String): Boolean = when (UrlRouter.route(url, wallHost)) {
        UrlRouter.Route.WALL -> false
        UrlRouter.Route.BLOCK -> true
        UrlRouter.Route.EXTERNAL -> {
            openOutside(url)
            true
        }
    }

    private fun openOutside(url: String) {
        try {
            if (url.startsWith("intent:", ignoreCase = true)) {
                val intent = Intent.parseUri(url, Intent.URI_INTENT_SCHEME).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    component = null   // an intent: link may not pick a component inside another app
                    selector = null
                }
                try {
                    startActivity(intent)
                } catch (e: ActivityNotFoundException) {
                    intent.getStringExtra("browser_fallback_url")?.let { view(it) }
                        ?: intent.`package`?.let { view("https://play.google.com/store/apps/details?id=$it") }
                }
                return
            }
            try {
                view(url)
            } catch (e: ActivityNotFoundException) {
                UrlRouter.marketToWeb(url)?.let { view(it) }
            }
        } catch (e: Exception) {
            // a malformed link: nothing opens, the wall stays
        }
    }

    private fun view(url: String) = startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))

    private fun onBridge(event: BridgeEvent) {
        val listener = Rewardrail.listener
        when (event.event) {
            "ready" -> if (!shown) {
                shown = true
                loader.visibility = View.GONE
                listener?.onOfferwallShowed()
            }
            "offer_started" -> event.data.optString("offer_id").takeIf { it.isNotEmpty() }?.let { listener?.onOfferStarted(it) }
            "close" -> finish()
        }
    }

    /** Called by the wall page's script (any thread): only Rewardrail's own page is ever loaded in this WebView. */
    internal inner class Bridge {
        @JavascriptInterface
        fun postMessage(message: String?) {
            val event = BridgeEvent.parse(message) ?: return
            main.post { if (!isFinishing) onBridge(event) }
        }
    }

    @Deprecated("Back on Android 12 and older; Android 13+ also routes it here without predictive back")
    override fun onBackPressed() {
        val w = web ?: return finish()
        if (!shown) return finish()
        // the wall first closes its own popup or offer sheet; only then does Back leave the page or the wall
        w.evaluateJavascript("(window.rewardrailBack && window.rewardrailBack()) ? 1 : 0") { handled ->
            if (handled == "1" || isFinishing) return@evaluateJavascript
            if (w.canGoBack()) w.goBack() else finish()
        }
    }

    private fun fail(error: RewardrailError) {
        if (failed) return
        failed = true
        Rewardrail.listener?.onFailed(error)
        finish()
    }

    override fun onDestroy() {
        if (shown) Rewardrail.listener?.onOfferwallClosed()
        if (isFinishing) Rewardrail.listener = null
        web?.apply {
            stopLoading()
            removeJavascriptInterface("RewardrailAndroid")
            destroy()
        }
        web = null
        super.onDestroy()
    }

    /** The app's loader colour, else the wall's own (from the last session on this phone), else white. */
    private fun buildLoader(cfg: OfferwallConfig, look: WallLook?): View {
        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val background = cfg.loaderBackgroundColor ?: look?.background(night) ?: Color.WHITE
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(background)
            isClickable = true
        }
        web?.setBackgroundColor(background)   // no white flash between the loader and the wall
        cfg.loaderLogo?.let { res ->
            val size = (72 * resources.displayMetrics.density).toInt()
            box.addView(ImageView(this).apply { setImageResource(res) }, LinearLayout.LayoutParams(size, size).apply { bottomMargin = size / 3 })
        }
        box.addView(ProgressBar(this).apply {
            isIndeterminate = true
            look?.let { indeterminateTintList = ColorStateList.valueOf(it.brand) }   // the spinner in the wall's brand colour
        }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        return box
    }

    @Suppress("DEPRECATION")
    private fun hideSystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        }
    }
}
