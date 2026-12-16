package com.seemsfunny.applications

import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class NativeSuiteLaunchTest {
    private fun findWebView(view: View): WebView? {
        if (view is WebView) return view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                findWebView(view.getChildAt(index))?.let { return it }
            }
        }
        return null
    }

    private data class WebViewState(val url: String?, val progress: Int, val attached: Boolean)

    private fun readWebViewState(scenario: ActivityScenario<MainActivity>): WebViewState? {
        val state = AtomicReference<WebViewState?>()
        scenario.onActivity { activity ->
            // Compose creates AndroidView after the first composition frame. On a
            // cold emulator the Activity can be resumed before WebView is mounted.
            findWebView(activity.window.decorView)?.let { webView ->
                state.set(WebViewState(webView.url, webView.progress, webView.isAttachedToWindow))
            }
        }
        return state.get()
    }

    private fun waitForHubLoad(scenario: ActivityScenario<MainActivity>, timeoutMs: Long = 90_000) {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        var state: WebViewState? = null
        while (SystemClock.elapsedRealtime() < deadline) {
            state = readWebViewState(scenario)
            if (
                state != null &&
                state.url?.startsWith("https://seemsfunny21.github.io/applications/") == true &&
                state.progress == 100 &&
                state.attached
            ) {
                Log.i("NativeSuiteLaunchTest", "Hub load completed: $state")
                return
            }
            SystemClock.sleep(300)
        }
        val lastState = state?.let { "url=${it.url}, progress=${it.progress}, attached=${it.attached}" } ?: "WebView not mounted"
        throw AssertionError("Applications hub did not finish loading within ${timeoutMs}ms; last WebView state: $lastState")
    }

    private fun evaluateOnActivity(
        scenario: ActivityScenario<MainActivity>,
        script: String
    ): String {
        repeat(3) { attempt ->
            val result = AtomicReference<String?>()
            val completed = CountDownLatch(1)

            scenario.onActivity { activity ->
                val webView = findWebView(activity.window.decorView)
                if (webView != null && webView.isAttachedToWindow) {
                    webView.evaluateJavascript(script) { value ->
                        result.set(value)
                        completed.countDown()
                    }
                }
            }

            if (completed.await(12, TimeUnit.SECONDS)) {
                return result.get().orEmpty()
            }

            Log.w(
                "NativeSuiteLaunchTest",
                "JavaScript callback timed out on attempt ${attempt + 1}; " +
                    "current WebView state after renderer recovery: ${readWebViewState(scenario) ?: "WebView not mounted"}"
            )
            SystemClock.sleep(1_500)
        }

        throw AssertionError("Applications hub JavaScript did not respond after renderer recovery retries")
    }

    @Test
    fun suiteLoadsHubAndTheRealSyncTileOpensNativeScreen() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // Wait for Compose to mount the AndroidView and for the remote hub to load.
            // A cold Android emulator can take longer to create WebView than ActivityScenario.launch().
            waitForHubLoad(scenario)
            scenario.onActivity { activity ->
                val webView = findWebView(activity.window.decorView)
                assertNotNull("Applications hub WebView should be present after hub load", webView)
                assertTrue(
                    "JavaScript must be enabled for the existing web hub",
                    webView!!.settings.javaScriptEnabled
                )
                assertTrue(
                    "The existing Applications hub URL must be loaded",
                    webView.url?.startsWith("https://seemsfunny21.github.io/applications/") == true
                )
            }

            // Wait for the APK-only native tile to be injected into the real application grid.
            val tileDeadline = SystemClock.elapsedRealtime() + 60_000
            var tileReady = false
            while (SystemClock.elapsedRealtime() < tileDeadline && !tileReady) {
                tileReady = evaluateOnActivity(
                    scenario,
                    "(function(){return document.getElementById('suite-native-sync') ? 'ready' : 'waiting';})()"
                ) == "\"ready\""
                if (!tileReady) SystemClock.sleep(500)
            }
            assertTrue(
                "The APK-only Συγχρονισμός tile was not injected into the Applications hub",
                tileReady
            )

            // Exercise the same DOM click and native bridge used by the user.
            val clickResult = evaluateOnActivity(
                scenario,
                "(function(){var tile=document.getElementById('suite-native-sync');if(!tile)return 'missing';tile.click();return 'clicked';})()"
            )
            assertTrue(
                "The native sync tile could not be clicked",
                clickResult == "\"clicked\""
            )

            val syncDeadline = SystemClock.elapsedRealtime() + 10_000
            var syncVisible = false
            while (SystemClock.elapsedRealtime() < syncDeadline && !syncVisible) {
                scenario.onActivity { activity ->
                    syncVisible = activity.isNativeSyncVisibleForTest
                    assertNotNull(
                        "The Applications hub must remain mounted behind native sync",
                        findWebView(activity.window.decorView)
                    )
                }
                if (!syncVisible) SystemClock.sleep(100)
            }
            assertTrue(
                "Clicking the real Συγχρονισμός tile did not open the native sync screen",
                syncVisible
            )
        }
    }
}
