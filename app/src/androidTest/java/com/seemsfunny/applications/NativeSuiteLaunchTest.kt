package com.seemsfunny.applications

import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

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

    @Test
    fun suiteLoadsWebHubAndCanEnterNativeSync() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val webView = findWebView(activity.window.decorView)
                assertNotNull("Applications hub WebView should be present", webView)
                assertTrue("JavaScript must be enabled for the existing web hub", webView!!.settings.javaScriptEnabled)
                assertTrue("The existing Applications hub URL must be loaded", webView.url?.startsWith("https://seemsfunny21.github.io/applications/") == true)
                activity.openNativeSyncForTest()
                assertTrue("The native sync screen must become active", activity.isNativeSyncVisibleForTest)
            }
            scenario.onActivity { activity ->
                assertNotNull(
                    "The Applications hub must remain mounted behind native sync",
                    findWebView(activity.window.decorView)
                )
            }
        }
    }
}
