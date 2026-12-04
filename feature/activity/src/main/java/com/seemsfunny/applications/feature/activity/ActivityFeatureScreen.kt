package com.seemsfunny.applications.feature.activity

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.activity.compose.rememberLauncherForActivityResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private val activityBackground = Color(0xFF071426)
private val activityPanel = Color(0xFF102844)
private val activityAccent = Color(0xFF65C7B5)

@Composable
fun ActivityFeatureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stepsPermission = remember { HealthPermission.getReadPermission(StepsRecord::class) }
    var providerStatus by remember { mutableStateOf("Έλεγχος Health Connect…") }
    var permissionGranted by remember { mutableStateOf(false) }
    var steps by remember { mutableLongStateOf(0L) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Επίτρεψε την πρόσβαση στα βήματα για να διαβάσουμε τη σημερινή μέτρηση.") }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        permissionGranted = stepsPermission in granted
        message = if (permissionGranted) "Η άδεια πρόσβασης στα βήματα δόθηκε." else "Δεν δόθηκε άδεια πρόσβασης στα βήματα."
    }

    LaunchedEffect(Unit) {
        val status = HealthConnectClient.getSdkStatus(context)
        providerStatus = when (status) {
            HealthConnectClient.SDK_AVAILABLE -> "Το Health Connect είναι διαθέσιμο."
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> "Χρειάζεται εγκατάσταση ή ενημέρωση του Health Connect."
            else -> "Το Health Connect δεν είναι διαθέσιμο σε αυτή τη συσκευή."
        }
        if (status == HealthConnectClient.SDK_AVAILABLE) {
            runCatching {
                val client = HealthConnectClient.getOrCreate(context)
                permissionGranted = stepsPermission in client.permissionController.getGrantedPermissions()
            }.onFailure { message = it.message ?: "Δεν ήταν δυνατός ο έλεγχος δικαιωμάτων." }
        }
    }

    fun readTodaySteps() {
        scope.launch {
            loading = true
            message = "Ανάγνωση σημερινών βημάτων…"
            try {
                val total = withContext(Dispatchers.IO) {
                    val client = HealthConnectClient.getOrCreate(context)
                    val zone = ZoneId.systemDefault()
                    val start = LocalDate.now(zone).atStartOfDay(zone).toInstant()
                    val end = Instant.now()
                    val result = client.aggregate(
                        AggregateRequest(
                            metrics = setOf(StepsRecord.COUNT_TOTAL),
                            timeRangeFilter = TimeRangeFilter.between(start, end)
                        )
                    )
                    result[StepsRecord.COUNT_TOTAL] ?: 0L
                }
                steps = total.coerceAtLeast(0L)
                message = "Η σημερινή μέτρηση διαβάστηκε από το Health Connect."
            } catch (error: Exception) {
                message = error.message ?: "Αποτυχία ανάγνωσης βημάτων."
            } finally {
                loading = false
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("‹  Όλες οι εφαρμογές", color = Color(0xFF75B7FF), modifier = Modifier.padding(bottom = 4.dp))
        Button(onClick = onBack) { Text("Επιστροφή") }
        Text("Δραστηριότητα", style = MaterialTheme.typography.headlineMedium, color = Color.White)
        Text("HEALTH CONNECT · ΒΗΜΑΤΑ", style = MaterialTheme.typography.labelMedium, color = activityAccent)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = activityPanel)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Σύνδεση δεδομένων", color = Color.White, style = MaterialTheme.typography.titleMedium)
                Text(providerStatus, color = Color(0xFFB8C7D9))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        enabled = providerStatus == "Το Health Connect είναι διαθέσιμο.",
                        onClick = { permissionLauncher.launch(setOf(stepsPermission)) }
                    ) { Text(if (permissionGranted) "Έλεγχος άδειας" else "Παροχή άδειας") }
                    Button(
                        enabled = permissionGranted && !loading,
                        onClick = { readTodaySteps() }
                    ) { Text("Ανάγνωση") }
                }
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = activityPanel)
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("ΣΗΜΕΡΙΝΑ ΒΗΜΑΤΑ", color = Color(0xFF9FB4CC), style = MaterialTheme.typography.labelMedium)
                Text(steps.toString(), color = Color.White, style = MaterialTheme.typography.displaySmall)
                Text("Βήματα που έχουν καταγραφεί στο Health Connect", color = Color(0xFFB8C7D9))
            }
        }
        if (loading) CircularProgressIndicator(color = activityAccent)
        Text(message, color = Color(0xFFB8C7D9), style = MaterialTheme.typography.bodyMedium)
        Text("Σε αυτό το στάδιο γίνεται μόνο ανάγνωση. Δεν αποστέλλονται δεδομένα σε διακομιστή ούτε πιστώνονται ανταμοιβές.", color = Color(0xFF9FB4CC), style = MaterialTheme.typography.bodySmall)
    }
}
