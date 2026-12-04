package com.seemsfunny.applications

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seemsfunny.applications.feature.activity.ActivityFeatureScreen

private data class AppEntry(val id: String, val title: String, val icon: String)

private val appEntries = listOf(
    AppEntry("admin", "Admin", "⚙️"),
    AppEntry("voltes", "Ποδηλασία", "🚴"),
    AppEntry("activity", "Δραστηριότητα", "🏃"),
    AppEntry("dromologia", "Δρομολόγια", "🚌"),
    AppEntry("reminders", "Υπενθυμίσεις", "⏰"),
    AppEntry("parking", "Πάρκινγκ", "🅿️"),
    AppEntry("weather", "Καιρός", "🌤️"),
    AppEntry("tvguide", "Πρόγραμμα TV", "📺"),
    AppEntry("predictions", "Προβλέψεις", "🎯"),
    AppEntry("apothiki", "Αποθήκη", "📦"),
    AppEntry("adeies", "Άδειες", "📅"),
    AppEntry("staff", "Προσωπικό", "👥"),
    AppEntry("games", "Παιχνίδια", "🎮")
)

class MainActivity : ComponentActivity() {
    private var incomingPairCode by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        incomingPairCode = extractPairCode(intent)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF071426)
                ) {
                    ApplicationsHome(
                        pairCode = incomingPairCode,
                        onPairCodeHandled = { incomingPairCode = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingPairCode = extractPairCode(intent)
    }

    private fun extractPairCode(intent: Intent?): String? {
        val uri: Uri = intent?.data ?: return null
        if (uri.scheme != "seemsfunnyactivity" || uri.host != "connect") return null
        return uri.getQueryParameter("code")
            ?.takeIf { it.matches(Regex("^[0-9a-f]{64}$")) }
    }
}

@Composable
private fun ApplicationsHome(
    pairCode: String?,
    onPairCodeHandled: () -> Unit
) {
    var selected by rememberSaveable {
        mutableStateOf(if (pairCode != null) "activity" else null)
    }

    LaunchedEffect(pairCode) {
        if (pairCode != null) selected = "activity"
    }

    if (selected == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column {
                Text(
                    text = "SeemsFunny",
                    color = Color.White,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Εφαρμογές",
                    color = Color(0xFF9FB4CC),
                    fontSize = 15.sp
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(appEntries, key = { it.id }) { entry ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selected = entry.id },
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFF102844)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 22.dp, horizontal = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Text(text = entry.icon, fontSize = 29.sp)
                            Text(
                                text = entry.title,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }
        }
    } else if (selected == "activity") {
        ActivityFeatureScreen(
            onBack = { selected = null },
            pairCode = pairCode,
            onPairCodeHandled = onPairCodeHandled
        )
    } else {
        val entry = appEntries.first { it.id == selected }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text(
                text = "‹  Όλες οι εφαρμογές",
                color = Color(0xFF75B7FF),
                modifier = Modifier.clickable { selected = null }
            )
            Text(
                text = entry.title,
                color = Color.White,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Η native ενότητα προετοιμάζεται.",
                color = Color(0xFFB8C7D9),
                fontSize = 15.sp
            )
        }
    }
}
