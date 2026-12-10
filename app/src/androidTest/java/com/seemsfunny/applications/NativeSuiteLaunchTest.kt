package com.seemsfunny.applications

import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

@RunWith(AndroidJUnit4::class)
class NativeSuiteLaunchTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun findWebView(view: View): WebView? {
        if (view is WebView) return view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                findWebView(view.getChildAt(index))?.let { return it }
            }
        }
        return null
    }

    @Test
    fun suiteOpensApplicationsHubAndNativeSyncScreen() {
        var webView: WebView? = null
        composeRule.waitUntil(15_000) {
            composeRule.runOnUiThread {
                webView = findWebView(composeRule.activity.window.decorView)
            }
            webView != null
        }
        val loadedWebView = webView
        assertNotNull("The Applications hub must be hosted in a WebView", loadedWebView)
        assertTrue(loadedWebView!!.settings.javaScriptEnabled)
        assertTrue(loadedWebView.url?.startsWith("https://seemsfunny21.github.io/applications/") == true)

        composeRule.runOnUiThread {
            composeRule.activity.openNativeSyncForTest()
        }
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Δραστηριότητα").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(
            "The native sync screen must be available from the Suite shell",
            composeRule.onAllNodesWithText("Άμεσος συγχρονισμός").fetchSemanticsNodes().isNotEmpty()
        )
    }
}
