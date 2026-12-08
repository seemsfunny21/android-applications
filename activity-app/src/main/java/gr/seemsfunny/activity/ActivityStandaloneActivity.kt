package gr.seemsfunny.activity

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.seemsfunny.applications.feature.activity.ActivityFeatureScreen

class ActivityStandaloneActivity : ComponentActivity() {
    private var pairCode: String? = null
    private var pairTarget: String = "voltes"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        readPairIntent(intent)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF286BB2),
                    secondary = Color(0xFF65C7B5),
                    background = Color(0xFF071426),
                    surface = Color(0xFF102844),
                    onPrimary = Color.White,
                    onSecondary = Color(0xFF071426),
                    onBackground = Color(0xFFF4F9FF),
                    onSurface = Color(0xFFF4F9FF)
                )
            ) {
                Box(Modifier.fillMaxSize().background(Color(0xFF071426))) {
                    ActivityFeatureScreen(
                        onBack = { finish() },
                        pairCode = pairCode,
                        pairTarget = pairTarget,
                        onPairCodeHandled = { pairCode = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readPairIntent(intent)
    }

    private fun readPairIntent(intent: Intent?) {
        val uri: Uri = intent?.data ?: return
        if (uri.scheme != "seemsfunnyactivity" || uri.host !in setOf("connect", "zelda-connect")) return
        pairTarget = if (uri.host == "zelda-connect") "zelda" else "voltes"
        pairCode = uri.getQueryParameter("code")?.takeIf { it.matches(Regex("^[0-9a-f]{64}$")) }
    }
}
