package com.seemsfunny.applications.feature.zelda

import android.content.Intent
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

private const val ZELDA_URL = "https://seemsfunny21.github.io/zeldatraveler/"

@Composable
fun ZeldaFeatureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val webView = remember {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.loadsImagesAutomatically = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val uri = request.url
                    if (uri.scheme == "intent") {
                        return try {
                            val nativeIntent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
                            val target = nativeIntent.data
                            if (nativeIntent.getPackage() != null && nativeIntent.getPackage() != "gr.seemsfunny.activitybridge") return true
                            if (target?.scheme != "seemsfunnyactivity" || target.host !in setOf("connect", "zelda-connect", "steps")) return true
                            nativeIntent.setPackage("gr.seemsfunny.activitybridge")
                            context.startActivity(nativeIntent)
                            true
                        } catch (_: Exception) {
                            true
                        }
                    }
                    if (uri.scheme == "seemsfunnyactivity") {
                        return try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                            true
                        } catch (_: Exception) {
                            true
                        }
                    }
                    if (uri.scheme == "mailto" || uri.scheme == "tel") {
                        return try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                            true
                        } catch (_: Exception) {
                            true
                        }
                    }
                    return false
                }
            }
            loadUrl(ZELDA_URL)
        }
    }
    BackHandler { onBack() }
    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            webView.onPause()
            webView.destroy()
        }
    }
    Column(
        Modifier.fillMaxSize().background(Color(0xFF071426))
    ) {
        Row(
            Modifier.fillMaxWidth().height(48.dp).background(Color(0xFF102844)).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Πίσω", tint = Color(0xFFF4D58A))
                }
                Text("Zelda Traveler", color = Color(0xFFF4D58A), style = MaterialTheme.typography.titleMedium)
            }
            TextButton(onClick = { webView.reload() }) {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = Color(0xFFF4D58A))
                Text("Ανανέωση", color = Color(0xFFF4D58A))
            }
        }
        AndroidView(
            factory = { webView },
            modifier = Modifier.fillMaxSize()
        )
    }
}
