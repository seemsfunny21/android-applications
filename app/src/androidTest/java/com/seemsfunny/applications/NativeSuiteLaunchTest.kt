package com.seemsfunny.applications

import android.os.SystemClock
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
    private data class HubState(val url: String?, val progress: Int, val attached: Boolean)

    private fun findWebView(view: View): WebView? {
        if (view is WebView) return view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                findWebView(view.getChildAt(index))?.let { return it }
            }
        }
        return null
    }

    private fun readHubState(scenario: ActivityScenario<MainActivity>): HubState? {
        val state = AtomicReference<HubState?>()
        scenario.onActivity { activity ->
            // AndroidView is mounted after Compose's first frame on cold devices.
            findWebView(activity.window.decorView)?.let {
                state.set(HubState(it.url, it.progress, it.isAttachedToWindow))
            }
        }
        return state.get()
    }

    @Test
    fun suiteOpensTheOfficialApplicationsHubWithoutEmbeddingActivitySync() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val deadline = SystemClock.elapsedRealtime() + 90_000
            var state: HubState? = null
            while (SystemClock.elapsedRealtime() < deadline) {
                state = readHubState(scenario)
                if (
                    state != null &&
                    state.url?.startsWith("https://seemsfunny21.github.io/applications/") == true &&
                    state.progress == 100 &&
                    state.attached
                ) break
                SystemClock.sleep(300)
            }

            assertNotNull(
                "The official Applications hub WebView should mount and finish loading; last state=$state",
                state
            )
            assertTrue(
                "Suite must load the official Applications hub URL",
                state!!.url?.startsWith("https://seemsfunny21.github.io/applications/") == true
            )

            val jsEnabled = AtomicReference<Boolean>(false)
            val pageReady = CountDownLatch(1)
            scenario.onActivity { activity ->
                val webView = findWebView(activity.window.decorView)
                assertNotNull("Hub WebView should remain attached after loading", webView)
                assertTrue("The official hub requires JavaScript", webView!!.settings.javaScriptEnabled)
                webView.evaluateJavascript(
                    "(function(){return document.readyState === 'complete' && !!document.querySelector('body');})()"
                ) { result ->
                    jsEnabled.set(result == "true")
                    pageReady.countDown()
                }
            }
            assertTrue("The Applications hub DOM should become ready", pageReady.await(15, TimeUnit.SECONDS))
            assertTrue("The Applications hub page should render a body", jsEnabled.get())
        }
    }
}
