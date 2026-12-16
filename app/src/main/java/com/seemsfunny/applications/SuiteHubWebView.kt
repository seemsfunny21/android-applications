package com.seemsfunny.applications

import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

private const val SUITE_HUB_URL = "https://seemsfunny21.github.io/applications/"
private const val SUITE_HUB_HOST = "seemsfunny21.github.io"

/**
 * Suite is deliberately a thin launcher for the existing web applications.
 * Health Connect and step synchronization remain exclusively in the separate
 * Activity APK; this WebView does not expose a native sync bridge or permissions.
 */
@Composable
internal fun SuiteHubWebView() {
    val context = LocalContext.current
    var activeWebView by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }

    BackHandler(enabled = canGoBack) {
        activeWebView?.let { view ->
            if (view.canGoBack()) view.goBack()
            canGoBack = view.canGoBack()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activeWebView?.apply {
                stopLoading()
                webChromeClient = null
                webViewClient = WebViewClient()
                destroy()
            }
            activeWebView = null
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { viewContext ->
            WebView(viewContext).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.loadsImagesAutomatically = true
                settings.javaScriptCanOpenWindowsAutomatically = false
                settings.setSupportMultipleWindows(false)
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                setBackgroundColor(android.graphics.Color.rgb(7, 20, 38))
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView,
                        request: WebResourceRequest
                    ): Boolean {
                        val uri = request.url
                        if (uri.scheme == "https" && uri.host == SUITE_HUB_HOST) return false
                        if (uri.scheme == "http" || uri.scheme == "https" ||
                            uri.scheme == "mailto" || uri.scheme == "tel"
                        ) {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                            }
                            return true
                        }
                        return true
                    }

                    override fun onPageFinished(view: WebView, url: String) {
                        super.onPageFinished(view, url)
                        canGoBack = view.canGoBack()
                    }
                }
                loadUrl(SUITE_HUB_URL)
                activeWebView = this
            }
        },
        update = { view ->
            activeWebView = view
            canGoBack = view.canGoBack()
        }
    )
}
