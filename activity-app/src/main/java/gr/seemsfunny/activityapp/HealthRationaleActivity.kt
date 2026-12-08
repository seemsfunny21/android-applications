package gr.seemsfunny.activityapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

class HealthRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF071426)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            "Απόρρητο δεδομένων δραστηριότητας",
                            color = Color.White,
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            "Η εφαρμογή διαβάζει μόνο τις μετρήσεις Health Connect για τις οποίες δίνεις ρητή άδεια.",
                            color = Color(0xFFB8C7D9)
                        )
                        Text(
                            "Όταν συνδέσεις το προφίλ σου στην Ποδηλασία, αποστέλλονται με ασφαλή σύνδεση μόνο τα ημερήσια συγκεντρωτικά βήματα, ώστε να υπολογίζονται οι ανταμοιβές.",
                            color = Color(0xFFB8C7D9)
                        )
                        Text(
                            "Όταν συνδέσεις το Zelda, αποστέλλονται μόνο τα ημερήσια συγκεντρωτικά βήματα για την πρόοδο του παίκτη.",
                            color = Color(0xFFB8C7D9)
                        )
                        Text(
                            "Δεν αποστέλλονται καρδιακοί παλμοί, ύπνος, οξυγόνο ή δεδομένα διαδρομής GPS στους λογαριασμούς Ποδηλασίας ή Zelda.",
                            color = Color(0xFFB8C7D9)
                        )
                        Text(
                            "Μπορείς οποτεδήποτε να ανακαλέσεις τις άδειες από τις ρυθμίσεις του Health Connect ή να αποσυνδέσεις τους λογαριασμούς σου.",
                            color = Color(0xFFB8C7D9)
                        )
                    }
                }
            }
        }
    }
}
