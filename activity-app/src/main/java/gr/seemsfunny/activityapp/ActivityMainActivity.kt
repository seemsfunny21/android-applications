package gr.seemsfunny.activityapp

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.seemsfunny.applications.feature.activity.ActivityFeatureScreen

class ActivityMainActivity : ComponentActivity() {
    private var incomingPairCode by mutableStateOf<String?>(null)
    private var incomingPairTarget by mutableStateOf("voltes")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        consumeIntent(intent)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF286BB2),
                    onPrimary = Color.White,
                    secondary = Color(0xFF65C7B5),
                    onSecondary = Color(0xFF071426),
                    background = Color(0xFF071426),
                    onBackground = Color(0xFFF4F9FF),
                    surface = Color(0xFF102844),
                    onSurface = Color(0xFFF4F9FF),
                    surfaceVariant = Color(0xFF163C68),
                    onSurfaceVariant = Color(0xFFBED8F2),
                    outline = Color(0xFF4576A1)
                )
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0xFF071426))
                        .safeDrawingPadding()
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = Color(0xFF071426)
                    ) {
                        ActivityFeatureScreen(
                            onBack = { finish() },
                            pairCode = incomingPairCode,
                            pairTarget = incomingPairTarget,
                            onPairCodeHandled = { incomingPairCode = null }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeIntent(intent)
    }

    private fun consumeIntent(intent: Intent?) {
        val uri: Uri = intent?.data ?: run {
            incomingPairCode = null
            return
        }
        if (uri.scheme != "seemsfunnyactivity" ||
            uri.host !in setOf("connect", "zelda-connect")
        ) {
            incomingPairCode = null
            return
        }

        incomingPairTarget = if (uri.host == "zelda-connect") "zelda" else "voltes"
        incomingPairCode = uri.getQueryParameter("code")
            ?.takeIf { it.matches(Regex("^[0-9a-f]{64}$")) }
    }
}
