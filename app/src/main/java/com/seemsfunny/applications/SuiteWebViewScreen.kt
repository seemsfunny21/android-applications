package com.seemsfunny.applications

import android.content.Intent
import android.net.Uri
import android.util.Log
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalContext
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

private const val SUITE_URL = "https://seemsfunny21.github.io/applications/"
private const val MAX_RENDERER_RECOVERIES = 2

@Composable
internal fun SuiteWebViewScreen(
    showNativeActivity: Boolean,
    pairCode: String?,
    pairTarget: String,
    initialModule: String?,
    onOpenSync: () -> Unit,
    onBackFromActivity: () -> Unit,
    onPairCodeHandled: () -> Unit,
    onModuleHandled: () -> Unit
) {
    val context = LocalContext.current
    var canGoBack by remember { mutableStateOf(false) }
    var rendererRecoveryCount by remember { mutableIntStateOf(0) }

    // A WebView renderer is a separate Chromium process. Android requires the host
    // application to handle onRenderProcessGone; otherwise one renderer crash can
    // terminate the entire app. Recreate the WebView a limited number of times.
    val webView = remember(context, rendererRecoveryCount) {
        WebView(context).apply {
            setBackgroundColor(android.graphics.Color.rgb(7, 20, 38))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.loadsImagesAutomatically = true
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.setGeolocationEnabled(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    if (!request.isForMainFrame) return false
                    val uri = request.url
                    if (uri.scheme == "seemsfunnyactivity" && uri.host == "open-sync") {
                        onOpenSync()
                        return true
                    }
                    if (uri.scheme == "https" && uri.host == "seemsfunny21.github.io") return false
                    if (uri.scheme == "https" || uri.scheme == "http") {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                        return true
                    }
                    return true
                }

                override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                    super.doUpdateVisitedHistory(view, url, isReload)
                    canGoBack = view.canGoBack()
                }

                override fun onPageFinished(view: WebView, url: String) {
                    super.onPageFinished(view, url)
                    canGoBack = view.canGoBack()

                    view.evaluateJavascript(
                        """
                        (function(){
                          const grid=document.querySelector('.app-grid');
                          if(!grid || document.getElementById('suite-native-sync')) return;
                          const tile=document.createElement('button');
                          tile.type='button';
                          tile.id='suite-native-sync';
                          tile.className='app-choice';
                          tile.setAttribute('aria-label','Άνοιγμα Συγχρονισμού Android');
                          tile.innerHTML='<span class="app-symbol"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M20 7v5h-5"/><path d="M4 17v-5h5"/><path d="M5.6 9a7 7 0 0 1 11.6-2L20 12M4 12l2.8 5a7 7 0 0 0 11.6-2"/></svg></span><strong>Συγχρονισμός</strong>';
                          tile.addEventListener('click',function(){
                            if(window.SuiteNative && window.SuiteNative.postMessage) window.SuiteNative.postMessage('open-sync'); else window.location.href='seemsfunnyactivity://open-sync';
                          });
                          grid.appendChild(tile);
                        })();
                        """.trimIndent(),
                        null
                    )
                }

                override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                    Log.e(
                        "SuiteWebView",
                        "Chromium renderer exited: didCrash=${detail.didCrash()}, priorityAtExit=${detail.rendererPriorityAtExit()}"
                    )
                    canGoBack = false
                    (view.parent as? ViewGroup)?.removeView(view)
                    view.stopLoading()
                    view.destroy()

                    if (rendererRecoveryCount < MAX_RENDERER_RECOVERIES) {
                        rendererRecoveryCount += 1
                        Log.w("SuiteWebView", "Recreating Applications WebView (recovery $rendererRecoveryCount/$MAX_RENDERER_RECOVERIES)")
                    } else {
                        Log.e("SuiteWebView", "Renderer recovery limit reached; leaving the app alive instead of crashing")
                    }
                    // Returning true tells Android that this WebView's renderer loss
                    // has been handled and must not crash the host application.
                    return true
                }
            }
            webChromeClient = WebChromeClient()

            if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
                WebViewCompat.addWebMessageListener(
                    this,
                    "SuiteNative",
                    setOf("https://seemsfunny21.github.io")
                ) { _, message, sourceOrigin, isMainFrame, _ ->
                    if (
                        isMainFrame &&
                        sourceOrigin.scheme == "https" &&
                        sourceOrigin.host == "seemsfunny21.github.io" &&
                        message.data == "open-sync"
                    ) {
                        onOpenSync()
                    }
                }
            }
            loadUrl(SUITE_URL)
        }
    }

    LaunchedEffect(initialModule, webView) {
        val key = initialModule?.let(::webModuleKey)
        if (key != null) {
            webView.loadUrl(SUITE_URL + "?app=" + Uri.encode(key))
            onModuleHandled()
        }
    }

    BackHandler(enabled = showNativeActivity || canGoBack) {
        if (showNativeActivity) onBackFromActivity() else webView.goBack()
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { webView },
            modifier = Modifier.fillMaxSize(),
            update = { }
        )
        if (showNativeActivity) {
            androidx.compose.runtime.key("native-activity-sync") {
                com.seemsfunny.applications.feature.activity.ActivityFeatureScreen(
                    onBack = onBackFromActivity,
                    pairCode = pairCode,
                    pairTarget = pairTarget,
                    onPairCodeHandled = onPairCodeHandled
                )
            }
        }
    }
}

private fun webModuleKey(module: String): String? = when (module.lowercase()) {
    "voltes" -> "voltes"
    "dromologia", "douleia" -> "douleia"
    "reminders", "reminder" -> "reminder"
    "parking" -> "Parking"
    "weather", "kairos" -> "kairos"
    "tvguide" -> "tvguide"
    "predictions" -> "predictions"
    "zelda" -> "zelda"
    "games" -> "games"
    "admin" -> "admin"
    "apothiki" -> "apothiki"
    "adeies" -> "adeies"
    "staff" -> "staff"
    else -> null
}
