package com.seemsfunny21.zeldatraveler

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.health.connect.client.PermissionController
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var stepsManager: HealthConnectStepsManager
    private var steps by androidx.compose.runtime.mutableLongStateOf(0L)
    private var syncMessage by androidx.compose.runtime.mutableStateOf("Σύνδεσε το Health Connect για να εισαχθούν τα βήματά σου.")
    private var busy by androidx.compose.runtime.mutableStateOf(false)
    private val permissionLauncher = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        if (granted.contains(HealthPermission.getReadPermission(StepsRecord::class))) syncSteps()
        else syncMessage = "Δεν δόθηκε άδεια ανάγνωσης βημάτων."
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        stepsManager = HealthConnectStepsManager(this)
        setContent { ZeldaTravelerScreen(steps, syncMessage, busy, ::beginSync) }
    }
    private fun beginSync() {
        lifecycleScope.launch {
            if (stepsManager.availability() != androidx.health.connect.client.HealthConnectClient.SDK_AVAILABLE) {
                syncMessage = "Το Health Connect δεν είναι διαθέσιμο. Εγκατέστησε ή ενεργοποίησέ το και δοκίμασε ξανά."
                return@launch
            }
            busy = true
            try {
                if (stepsManager.hasReadPermission()) syncSteps()
                else permissionLauncher.launch(stepsManager.requestablePermissions())
            } catch (error: Exception) {
                syncMessage = error.message ?: "Δεν ήταν δυνατή η σύνδεση με το Health Connect."
            } finally { busy = false }
        }
    }
    private fun syncSteps() {
        lifecycleScope.launch {
            busy = true
            syncMessage = "Γίνεται συγχρονισμός..."
            try {
                steps = stepsManager.readTodaySteps()
                syncMessage = "Τα σημερινά βήματα ενημερώθηκαν από το Health Connect."
            } catch (error: Exception) {
                syncMessage = error.message ?: "Ο συγχρονισμός απέτυχε."
            } finally { busy = false }
        }
    }
}
