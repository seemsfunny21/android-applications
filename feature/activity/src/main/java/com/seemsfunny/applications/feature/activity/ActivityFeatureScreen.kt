package com.seemsfunny.applications.feature.activity

import android.util.Xml

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.Duration
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.io.StringReader
import java.security.MessageDigest
import java.util.Locale
import org.xmlpull.v1.XmlPullParser
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.json.JSONArray
import org.json.JSONObject

private val activityPanel = Color(0xFF12223B)
private val activityAccent = Color(0xFF9BCAFF)
private const val backgroundReadPermission =
    "android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND"

@Composable
fun ActivityFeatureScreen(
    onBack: () -> Unit,
    pairCode: String? = null,
    pairTarget: String = "voltes",
    onPairCodeHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stepsPermission = remember { HealthPermission.getReadPermission(StepsRecord::class) }
    var providerStatus by remember { mutableStateOf("Έλεγχος Health Connect…") }
    var permissionGranted by remember { mutableStateOf(false) }
    var allPermissionsGranted by remember { mutableStateOf(false) }
    var connected by remember { mutableStateOf(false) }
    var zeldaConnected by remember { mutableStateOf(false) }
    var autoSyncStarted by remember { mutableStateOf(false) }
    var backgroundEnabled by remember { mutableStateOf(false) }
    var historyRecords by remember { mutableLongStateOf(0L) }
    var steps by remember { mutableLongStateOf(0L) }
    var localRecords by remember { mutableStateOf(JSONArray()) }
    var selectedSource by remember { mutableStateOf("") }
    var historyDays by remember { mutableIntStateOf(7) }
    var historyFrom by remember { mutableStateOf(LocalDate.now().minusDays(6).toString()) }
    var historyTo by remember { mutableStateOf(LocalDate.now().toString()) }
    var selectedHeartRateSource by remember { mutableStateOf("") }
    var rideStartLocal by remember { mutableStateOf("") }
    var rideEndLocal by remember { mutableStateOf("") }
    var rideCompareResult by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    var backupPassword by remember { mutableStateOf("") }
    var backupConfirm by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableStateOf("today") }
    var message by remember {
        mutableStateOf("Σύνδεσε το Health Connect και επίλεξε λογαριασμό Ποδηλασίας ή Zelda.")
    }

    suspend fun refreshLocalRecords() {
        localRecords = withContext(Dispatchers.IO) {
            PrivateStore.snapshot(context).optJSONArray("records") ?: JSONArray()
        }
        historyRecords = localRecords.length().toLong()
        val sources = (0 until localRecords.length()).mapNotNull { localRecords.optJSONObject(it)?.optString("source") }
            .filter { it.isNotBlank() }.distinct().sorted()
        if (sources.isEmpty()) selectedSource = ""
        else if (selectedSource !in sources) selectedSource = sources.first()
        val hrSources = (0 until localRecords.length()).mapNotNull { localRecords.optJSONObject(it) }
            .filter { it.optString("type") == "heart_rate" }.map { it.optString("source") }.filter { it.isNotBlank() }.distinct().sorted()
        if (hrSources.isEmpty()) selectedHeartRateSource = ""
        else if (selectedHeartRateSource !in hrSources) selectedHeartRateSource = selectedSource.takeIf { it in hrSources } ?: hrSources.first()
    }

    fun latestValue(type: String): String {
        val rows = (0 until localRecords.length()).mapNotNull { localRecords.optJSONObject(it) }
            .filter { it.optString("type") == type && (selectedSource.isBlank() || it.optString("source") == selectedSource) }
            .sortedByDescending { it.optString("end") }
        val value = rows.firstOrNull()?.optDouble("value")
        return if (value == null || !value.isFinite()) "—" else
            String.format(java.util.Locale("el", "GR"), "%.1f", value)
    }

    fun sumToday(type: String): String {
        val today = LocalDate.now().toString()
        val total = (0 until localRecords.length()).mapNotNull { localRecords.optJSONObject(it) }
            .filter { it.optString("type") == type && it.optString("start").startsWith(today) && (selectedSource.isBlank() || it.optString("source") == selectedSource) }
            .sumOf { it.optDouble("value", 0.0) }
        return String.format(java.util.Locale("el", "GR"), "%.1f", total)
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) scope.launch {
            loading = true
            message = "Εισαγωγή και έλεγχος αρχείου JSON…"
            try {
                val imported = withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Δεν ήταν δυνατή η ανάγνωση του αρχείου.")
                    require(bytes.size <= 41 * 1024 * 1024) { "Το αρχείο υπερβαίνει τα 41 MB." }
                    val raw = String(bytes, Charsets.UTF_8)
                    val content = if (raw.contains("activity-vault-v1")) ActivityVaultCrypto.open(raw, backupPassword) else raw
                    val parsed = parseActivityImport(content)
                    val merged = PrivateStore.merge(context, parsed.first, PrivateStore.generation(context))
                    Pair(merged.getJSONArray("records").length(), parsed.second)
                }
                refreshLocalRecords()
                backupPassword = ""; backupConfirm = ""
                message = "Η εισαγωγή ολοκληρώθηκε. Σύνολο εγγραφών: " + imported.first + (if (imported.second > 0) " · Παραλείφθηκαν " + imported.second + " μη υποστηριζόμενες ή μη έγκυρες εγγραφές." else ".")
            } catch (error: Exception) {
                message = error.message ?: "Η εισαγωγή απέτυχε."
            } finally { loading = false }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) scope.launch {
            loading = true
            try {
                withContext(Dispatchers.IO) {
                    val content = portableActivitySnapshot(context).toString()
                    context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray(Charsets.UTF_8)) }
                        ?: throw IllegalStateException("Δεν ήταν δυνατή η εγγραφή του αρχείου.")
                }
                message = "Το αντίγραφο JSON αποθηκεύτηκε."
            } catch (error: Exception) { message = error.message ?: "Η εξαγωγή απέτυχε." }
            finally { loading = false }
        }
    }

    val encryptedBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) scope.launch {
            loading = true
            try {
                require(backupPassword.length >= 12 && backupPassword == backupConfirm) { "Το συνθηματικό πρέπει να έχει τουλάχιστον 12 χαρακτήρες και να ταιριάζει." }
                val sealed = withContext(Dispatchers.IO) {
                    ActivityVaultCrypto.seal(portableActivitySnapshot(context).toString(), backupPassword)
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(sealed.toByteArray(Charsets.UTF_8)) }
                        ?: throw IllegalStateException("Δεν ήταν δυνατή η εγγραφή του αρχείου.")
                }
                backupPassword = ""; backupConfirm = ""
                message = "Το κρυπτογραφημένο αντίγραφο αποθηκεύτηκε."
            } catch (error: Exception) { message = error.message ?: "Η κρυπτογράφηση απέτυχε." }
            finally { loading = false }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) scope.launch {
            loading = true
            try {
                withContext(Dispatchers.IO) {
                    val rows = PrivateStore.snapshot(context).optJSONArray("records") ?: JSONArray()
                    fun cell(value: String) = "\"" + value.replace("\"", "\"\"") + "\""
                    val csv = buildString {
                        appendLine("source,type,start,end,value,id")
                        for (i in 0 until rows.length()) {
                            val row = rows.optJSONObject(i) ?: continue
                            append(listOf("source", "type", "start", "end", "value", "id").joinToString(",") { key -> cell(row.optString(key)) })
                            append('\n')
                        }
                    }
                    context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
                        ?: throw IllegalStateException("Δεν ήταν δυνατή η εγγραφή του αρχείου.")
                }
                message = "Το αρχείο CSV αποθηκεύτηκε."
            } catch (error: Exception) { message = error.message ?: "Η εξαγωγή απέτυχε." }
            finally { loading = false }
        }
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        permissionGranted = stepsPermission in granted
        allPermissionsGranted = HealthReader.permissions.all { it in granted }
        message = "Επιτράπηκαν ${granted.intersect(HealthReader.permissions).size} από " +
            "${HealthReader.permissions.size} κατηγορίες μετρήσεων."
    }

    val backgroundLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        backgroundEnabled = backgroundReadPermission in granted
        if (backgroundEnabled) {
            runCatching { ActivityBackgroundSync.schedule(context) }
                .onSuccess { message = "Ενεργοποιήθηκε ο ημερήσιος συγχρονισμός περίπου στις 22:00." }
                .onFailure { message = it.message ?: "Δεν ήταν δυνατός ο προγραμματισμός." }
        } else {
            message = "Δεν δόθηκε άδεια αυτόματης ανάγνωσης στο παρασκήνιο."
        }
    }

    LaunchedEffect(Unit) {
        val status = HealthConnectClient.getSdkStatus(context)
        providerStatus = when (status) {
            HealthConnectClient.SDK_AVAILABLE -> "Το Health Connect είναι διαθέσιμο."
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
                "Χρειάζεται εγκατάσταση ή ενημέρωση του Health Connect."
            else -> "Το Health Connect δεν είναι διαθέσιμο σε αυτή τη συσκευή."
        }
        if (status == HealthConnectClient.SDK_AVAILABLE) {
            runCatching {
                val client = HealthConnectClient.getOrCreate(context)
                val granted = client.permissionController.getGrantedPermissions()
                permissionGranted = stepsPermission in granted
                allPermissionsGranted = HealthReader.permissions.all { it in granted }
                backgroundEnabled = backgroundReadPermission in granted &&
                    withContext(Dispatchers.IO) { PrivateStore.enabled(context) }
                connected = withContext(Dispatchers.IO) { ActivityCloud.hasToken(context) }
                zeldaConnected = withContext(Dispatchers.IO) { ActivityCloud.hasZeldaToken(context) }
            }.onFailure {
                message = it.message ?: "Δεν ήταν δυνατός ο έλεγχος σύνδεσης."
            }
        }
        runCatching { refreshLocalRecords() }
    }

    LaunchedEffect(pairCode, pairTarget) {
        val code = pairCode ?: return@LaunchedEffect
        loading = true
        message = if (pairTarget == "zelda") "Ολοκλήρωση ασφαλούς σύνδεσης με το Zelda…" else "Ολοκλήρωση ασφαλούς σύνδεσης με την Ποδηλασία…"
        try {
            if (pairTarget == "zelda") {
                withContext(Dispatchers.IO) { ActivityCloud.exchangeZeldaPairCode(context, code) }
                zeldaConnected = true
                autoSyncStarted = false
                message = "Το Activity συνδέθηκε με τον λογαριασμό Zelda. Τα βήματα θα καταχωρούνται σε αυτόν τον παίκτη."
            } else {
                val name = withContext(Dispatchers.IO) { ActivityCloud.exchangePairCode(context, code) }
                connected = true
                autoSyncStarted = false
                message = if (name.isBlank()) "Το προφίλ της Ποδηλασίας συνδέθηκε επιτυχώς." else "Συνδέθηκε το προφίλ: $name."
            }
        } catch (error: Exception) {
            message = error.message ?: if (pairTarget == "zelda") "Η σύνδεση Zelda απέτυχε. Δημιούργησε νέο σύνδεσμο από τις Ρυθμίσεις Zelda." else "Η σύνδεση απέτυχε. Δημιούργησε νέο σύνδεσμο από την Ποδηλασία."
        } finally {
            loading = false
            onPairCodeHandled()
        }
    }

    // Refresh the last seven days whenever the Activity screen opens with
    // the Health Connect permission and at least one linked Voltes or Zelda account.
    LaunchedEffect(connected, zeldaConnected, permissionGranted) {
        if ((connected || zeldaConnected) && permissionGranted && !autoSyncStarted) {
            autoSyncStarted = true
            loading = true
            message = "Αυτόματος συγχρονισμός κατά το άνοιγμα της Δραστηριότητας…"
            try {
                val summary = withContext(Dispatchers.IO) {
                    val client = HealthConnectClient.getOrCreate(context)
                    val generation = PrivateStore.generation(context)
                    val local = PrivateStore.merge(
                        context,
                        HealthReader.collect(client, 7),
                        generation
                    )
                    var saved = 0
                    var coins = 0
                    if (connected) {
                        val cloud = ActivityCloud.syncDailySteps(context, client, 7)
                        saved += cloud.optInt("saved")
                        val rewards = cloud.optJSONArray("rewards")
                        if (rewards != null) coins += (0 until rewards.length()).sumOf { index ->
                            rewards.optJSONObject(index)?.optInt("additional_reward") ?: 0
                        }
                    }
                    if (zeldaConnected) saved += ActivityCloud.syncZeldaDailySteps(context, client, 7).optInt("saved")
                    Triple(local.getJSONArray("records").length(), saved, coins)
                }
                refreshLocalRecords()
                historyRecords = summary.first.toLong()
                message = "Αυτόματος συγχρονισμός ολοκληρώθηκε: " +
                    "${summary.second} ημερήσια σύνολα, ${summary.third} νέα νομίσματα."
            } catch (error: Exception) {
                message = error.message ?: "Ο αυτόματος συγχρονισμός απέτυχε."
            } finally {
                loading = false
            }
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
                    val result = client.aggregate(
                        AggregateRequest(
                            metrics = setOf(StepsRecord.COUNT_TOTAL),
                            timeRangeFilter = TimeRangeFilter.between(start, Instant.now())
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

    fun syncHistory(days: Long) {
        scope.launch {
            loading = true
            message = "Ανάγνωση και ασφαλής αποθήκευση ιστορικού…"
            try {
                val result = withContext(Dispatchers.IO) {
                    val client = HealthConnectClient.getOrCreate(context)
                    val generation = PrivateStore.generation(context)
                    val incoming = HealthReader.collect(client, days)
                    val local = PrivateStore.merge(context, incoming, generation)
                    var savedToCloud = 0
                    if (connected) savedToCloud += ActivityCloud.syncDailySteps(context, client, minOf(days, 60)).optInt("saved")
                    if (zeldaConnected) savedToCloud += ActivityCloud.syncZeldaDailySteps(context, client, minOf(days, 60)).optInt("saved")
                    Triple(local.getJSONArray("records").length(), incoming.length(), savedToCloud)
                }
                refreshLocalRecords()
                historyRecords = result.first.toLong()
                message = "Τοπικό κρυπτογραφημένο ιστορικό: ${result.first} μετρήσεις. " +
                    "Νέες μετρήσεις περιόδου: ${result.second}. " +
                    if (connected || zeldaConnected) "Ημερήσια σύνολα βημάτων που στάλθηκαν στους συνδεδεμένους λογαριασμούς: ${result.third}."
                    else "Δεν στάλθηκαν δεδομένα σε λογαριασμό."
            } catch (error: Exception) {
                message = error.message
                    ?: "Αποτυχία συγχρονισμού. Έλεγξε τις άδειες Health Connect."
            } finally {
                loading = false
            }
        }
    }

    fun enableNightlySync() {
        scope.launch {
            try {
                val client = HealthConnectClient.getOrCreate(context)
                val feature = client.features.getFeatureStatus(
                    HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND
                )
                if (feature != HealthConnectFeatures.FEATURE_STATUS_AVAILABLE) {
                    message = "Η συσκευή δεν υποστηρίζει αυτόματη ανάγνωση Health Connect στο παρασκήνιο."
                    return@launch
                }
                val granted = client.permissionController.getGrantedPermissions()
                if (HealthReader.permissions.intersect(granted).isEmpty()) {
                    message = "Δώσε πρώτα άδεια σε τουλάχιστον μία κατηγορία μετρήσεων."
                    permissionsLauncher.launch(HealthReader.permissions)
                    return@launch
                }
                if (backgroundReadPermission in granted) {
                    ActivityBackgroundSync.schedule(context)
                    backgroundEnabled = true
                    message = "Ενεργοποιήθηκε ο ημερήσιος συγχρονισμός περίπου στις 22:00."
                } else {
                    backgroundLauncher.launch(setOf(backgroundReadPermission))
                }
            } catch (error: Exception) {
                message = error.message ?: "Δεν ήταν δυνατή η ενεργοποίηση."
            }
        }
    }

    fun stopNightlySync() {
        runCatching { ActivityBackgroundSync.cancel(context) }
            .onSuccess {
                backgroundEnabled = false
                message = "Ο αυτόματος συγχρονισμός απενεργοποιήθηκε."
            }
            .onFailure {
                message = it.message ?: "Δεν ήταν δυνατή η διακοπή του συγχρονισμού."
            }
    }

    fun disconnect() {
        scope.launch {
            loading = true
            try {
                withContext(Dispatchers.IO) { ActivityCloud.logout(context) }
                connected = false
                autoSyncStarted = false
                message = "Αποσυνδέθηκε το προφίλ της Ποδηλασίας από αυτή τη συσκευή."
            } catch (error: Exception) {
                connected = false
                autoSyncStarted = false
                withContext(Dispatchers.IO) { ActivityCloud.clearToken(context) }
                message = error.message ?: "Το τοπικό token διαγράφηκε."
            } finally {
                loading = false
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize().background(
            Brush.radialGradient(listOf(Color(0xFF193D68), Color(0xFF0B1628)), radius = 1050f)
        ),
        contentAlignment = androidx.compose.ui.Alignment.TopCenter
    ) {
    Column(
        modifier = Modifier.widthIn(max = 760.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 14.dp, top = 18.dp, end = 14.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .background(
                    Brush.linearGradient(listOf(Color(0xFF183E68), Color(0xFF0C1E35), Color(0xFF083442))),
                    RoundedCornerShape(22.dp)
                )
                .border(1.dp, Color(0xFF29435F), RoundedCornerShape(22.dp))
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            gr.seemsfunny.activitybridge.ApplicationsBackButton(onClick = onBack)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    "Δραστηριότητα",
                    color = Color.White,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    "Προσωπικές μετρήσεις · έκδοση 0.5",
                    color = Color(0xFFB4C4DB),
                    fontSize = 12.sp
                )
            }
        }
        if (selectedTab == "settings") {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(19.dp),
            border = BorderStroke(1.dp, Color(0xFF293D5B)),
            colors = CardDefaults.cardColors(containerColor = activityPanel)
        ) {
            Column(
                Modifier.padding(15.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Σύνδεση δεδομένων",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(providerStatus, color = Color(0xFFB8C7D9))
                Text(
                    if (connected) "Προφίλ Ποδηλασίας: συνδεδεμένο" else "Προφίλ Ποδηλασίας: δεν έχει συνδεθεί",
                    color = if (connected) activityAccent else Color(0xFF9FB4CC)
                )
                Text(
                    if (zeldaConnected) "Προφίλ Zelda: συνδεδεμένο" else "Προφίλ Zelda: δεν έχει συνδεθεί",
                    color = if (zeldaConnected) Color(0xFF75D6A5) else Color(0xFF9FB4CC)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        enabled = providerStatus == "Το Health Connect είναι διαθέσιμο." && !loading,
                        onClick = { permissionsLauncher.launch(HealthReader.permissions) }
                    ) { Text("Άδειες μετρήσεων") }
                    Button(
                        enabled = permissionGranted && !loading,
                        onClick = { readTodaySteps() }
                    ) { Text("Σημερινά βήματα") }
                }
                Text(
                    "Για σύνδεση: άνοιξε την Ποδηλασία ή το Zelda Traveler στο browser, συνδέσου στον λογαριασμό σου και δημιούργησε σύνδεσμο Activity από τις ρυθμίσεις. Ο σύνδεσμος θα ανοίξει αυτόματα αυτή την εφαρμογή.",
                    color = Color(0xFFB8C7D9),
                    style = MaterialTheme.typography.bodySmall
                )
                if (connected || zeldaConnected) {
                    Button(enabled = permissionGranted && !loading, onClick = { syncHistory(7) }) {
                        Text(if (connected) "Συγχρονισμός 7 ημερών + ανταμοιβές" else "Συγχρονισμός 7 ημερών")
                    }
                    if (connected) Button(enabled = !loading, onClick = { disconnect() }) {
                        Text("Αποσύνδεση Ποδηλασίας")
                    }
                    if (zeldaConnected) Button(enabled = !loading, onClick = {
                        scope.launch {
                            loading = true
                            try {
                                withContext(Dispatchers.IO) { ActivityCloud.logoutZelda(context) }
                                zeldaConnected = false
                                autoSyncStarted = false
                                message = "Αποσυνδέθηκε ο λογαριασμός Zelda από αυτή τη συσκευή."
                            } catch (error: Exception) {
                                withContext(Dispatchers.IO) { ActivityCloud.clearZeldaToken(context) }
                                zeldaConnected = false
                                message = error.message ?: "Το token Zelda διαγράφηκε από τη συσκευή."
                            } finally { loading = false }
                        }
                    }) { Text("Αποσύνδεση Zelda") }
                } else {
                    Button(
                        enabled = allPermissionsGranted && !loading,
                        onClick = { syncHistory(7) }
                    ) { Text("Αποθήκευση τοπικού ιστορικού 7 ημερών") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(enabled = allPermissionsGranted && !loading, onClick = { syncHistory(1) }) { Text("1 ημέρα") }
                    Button(enabled = allPermissionsGranted && !loading, onClick = { syncHistory(30) }) { Text("30 ημέρες") }
                    Button(enabled = allPermissionsGranted && !loading, onClick = { syncHistory(365) }) { Text("365 ημέρες") }
                }
                Text(
                    if (backgroundEnabled) "Αυτόματος συγχρονισμός: ενεργός"
                    else "Αυτόματος συγχρονισμός: ανενεργός",
                    color = if (backgroundEnabled) activityAccent else Color(0xFFB8C7D9)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        enabled = allPermissionsGranted && !loading,
                        onClick = { enableNightlySync() }
                    ) { Text("Ενεργοποίηση 22:00") }
                    Button(
                        enabled = backgroundEnabled && !loading,
                        onClick = { stopNightlySync() }
                    ) { Text("Διακοπή") }
                }
            }
        }
        }
        if (selectedTab == "today") {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = activityPanel)
        ) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "ΣΗΜΕΡΙΝΑ ΒΗΜΑΤΑ",
                    color = Color(0xFF9FB4CC),
                    style = MaterialTheme.typography.labelMedium
                )
                Text(
                    steps.toString(),
                    color = Color.White,
                    style = MaterialTheme.typography.displaySmall
                )
                Text(
                    "Τοπικό ιστορικό: $historyRecords μετρήσεις",
                    color = Color(0xFFB8C7D9)
                )
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = activityPanel)
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("ΣΥΝΟΨΗ ΣΗΜΕΡΑΣ", color = Color(0xFF9FB4CC), style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    ActivityMetric("Καρδιακοί παλμοί", latestValue("heart_rate"), Modifier.weight(1f))
                    ActivityMetric("Παλμοί ηρεμίας", latestValue("resting_heart_rate"), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    ActivityMetric("Οξυγόνο SpO₂", latestValue("spo2"), Modifier.weight(1f))
                    ActivityMetric("Ύπνος · λεπτά", sumToday("sleep"), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    ActivityMetric("Ενεργές θερμίδες", sumToday("active_calories"), Modifier.weight(1f))
                    ActivityMetric("Ποδηλασία · km", sumToday("cycling_distance"), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    ActivityMetric("Βάρος · kg", latestValue("weight"), Modifier.weight(1f))
                    ActivityMetric("Αναπνοές/min", latestValue("respiratory_rate"), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    ActivityMetric("Πίεση · συστολική", latestValue("blood_pressure_systolic"), Modifier.weight(1f))
                    ActivityMetric("Πίεση · διαστολική", latestValue("blood_pressure_diastolic"), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    ActivityMetric("Θερμοκρασία · °C", latestValue("body_temperature"), Modifier.weight(1f))
                    ActivityMetric("VO₂ max", latestValue("vo2_max"), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    ActivityMetric("Συνολικές kcal", sumToday("total_calories"), Modifier.weight(1f))
                    ActivityMetric("Υψομετρικά · m", sumToday("elevation_gained"), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    ActivityMetric("HRV · ms", latestValue("heart_rate_variability"), Modifier.weight(1f))
                    ActivityMetric("Ποδηλατικό cadence · rpm", latestValue("cycling_cadence"), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    ActivityMetric("Ποδηλατική ισχύς · W", latestValue("cycling_power"), Modifier.weight(1f))
                    ActivityMetric("Ύψος · m", latestValue("height"), Modifier.weight(1f))
                }
                Button(onClick = { selectedTab = "settings" }, modifier = Modifier.fillMaxWidth()) { Text("Σύνδεση και συγχρονισμός") }
            }
        }
        }
        if (selectedTab == "history") {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = activityPanel)
        ) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("ΠΡΟΣΩΠΙΚΕΣ ΜΕΤΡΗΣΕΙΣ", color = Color(0xFF9FB4CC), style = MaterialTheme.typography.labelMedium)
                val sources = (0 until localRecords.length()).mapNotNull { localRecords.optJSONObject(it)?.optString("source") }
                    .filter { it.isNotBlank() }.distinct().sorted()
                if (sources.isNotEmpty()) {
                    Text("Πηγή μετρήσεων · μία πηγή κάθε φορά", color = Color(0xFFB8C7D9), style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        sources.forEach { source ->
                            FilterChip(selected = selectedSource == source, onClick = { selectedSource = source }, label = { Text(source) })
                        }
                    }
                }
                Text("Περίοδος ιστορικού", color = Color(0xFFB8C7D9), style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf(1, 7, 30, 365).forEach { days ->
                        FilterChip(selected = historyDays == days, onClick = {
                            historyDays = days
                            historyFrom = LocalDate.now().minusDays((days - 1).toLong()).toString()
                            historyTo = LocalDate.now().toString()
                        }, label = { Text(if (days == 1) "Σήμερα" else "$days ημέρες") })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    OutlinedTextField(value = historyFrom, onValueChange = { historyFrom = it }, label = { Text("Από ημερομηνία") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = historyTo, onValueChange = { historyTo = it }, label = { Text("Έως ημερομηνία") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                val validHistoryRange = runCatching {
                    val from = LocalDate.parse(historyFrom); val to = LocalDate.parse(historyTo)
                    !to.isBefore(from) && !to.isAfter(LocalDate.now())
                }.getOrDefault(false)
                if (!validHistoryRange) Text("Έλεγξε το διάστημα ημερομηνιών (YYYY-MM-DD).", color = Color(0xFFFFB4B4), style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActivityMetric("Βήματα σήμερα", if (steps > 0) steps.toString() else sumToday("steps"), Modifier.weight(1f))
                    ActivityMetric("Καρδιακοί παλμοί", latestValue("heart_rate"), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActivityMetric("Παλμοί ηρεμίας", latestValue("resting_heart_rate"), Modifier.weight(1f))
                    ActivityMetric("Οξυγόνο SpO₂", latestValue("spo2"), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActivityMetric("Ύπνος (λεπτά)", sumToday("sleep"), Modifier.weight(1f))
                    ActivityMetric("Ενεργές θερμίδες", sumToday("active_calories"), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActivityMetric("Ποδηλασία (km)", sumToday("cycling_distance"), Modifier.weight(1f))
                    ActivityMetric("Συνολικές εγγραφές", localRecords.length().toString(), Modifier.weight(1f))
                }
                Text("Οι τιμές εμφανίζονται μόνο όταν η πηγή τις παρέχει μέσω Health Connect ή εισαγωγής αρχείου.", color = Color(0xFF9FB4CC), style = MaterialTheme.typography.bodySmall)
            }
        }
        }
        if (selectedTab == "settings") {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = activityPanel)
        ) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ΕΙΣΑΓΩΓΗ ΚΑΙ ΑΝΤΙΓΡΑΦΑ", color = Color(0xFF9FB4CC), style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !loading, onClick = { importJsonLauncher.launch(arrayOf("application/json", "text/json", "application/xml", "text/xml")) }) { Text("Εισαγωγή JSON / Apple XML / .activity") }
                    Button(enabled = !loading, onClick = { exportJsonLauncher.launch("activity-backup.json") }) { Text("Εξαγωγή JSON") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !loading, onClick = { exportCsvLauncher.launch("activity-history.csv") }) { Text("Εξαγωγή CSV") }
                    Button(enabled = !loading && localRecords.length() > 0, onClick = { confirmClear = true }) { Text("Διαγραφή ιστορικού") }
                }
                OutlinedTextField(value = backupPassword, onValueChange = { backupPassword = it }, label = { Text("Συνθηματικό backup (12+ χαρακτήρες)") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                OutlinedTextField(value = backupConfirm, onValueChange = { backupConfirm = it }, label = { Text("Επιβεβαίωση συνθηματικού") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                Button(enabled = !loading && backupPassword.length >= 12 && backupPassword == backupConfirm, onClick = { encryptedBackupLauncher.launch("activity-backup.activity") }) { Text("Κρυπτογραφημένο backup") }
                Text("Η εισαγωγή συγχωνεύει τις εγγραφές χωρίς να αντικαθιστά το υπάρχον ιστορικό. Το .activity κρυπτογραφείται με AES-GCM και PBKDF2· το συνθηματικό δεν αποθηκεύεται.", color = Color(0xFF9FB4CC), style = MaterialTheme.typography.bodySmall)
            }
        }
        if (confirmClear) {
            AlertDialog(
                onDismissRequest = { confirmClear = false },
                title = { Text("Διαγραφή τοπικού ιστορικού;") },
                text = { Text("Θα διαγραφούν όλες οι κρυπτογραφημένες μετρήσεις αυτής της συσκευής και θα σταματήσει ο νυχτερινός συγχρονισμός.") },
                confirmButton = {
                    TextButton(onClick = {
                        scope.launch {
                            loading = true
                            try {
                                withContext(Dispatchers.IO) {
                                    ActivityBackgroundSync.cancel(context)
                                    PrivateStore.clear(context)
                                }
                                localRecords = JSONArray()
                                historyRecords = 0L
                                steps = 0L
                                backgroundEnabled = false
                                message = "Το τοπικό ιστορικό διαγράφηκε."
                            } catch (error: Exception) { message = error.message ?: "Η διαγραφή απέτυχε." }
                            finally { loading = false; confirmClear = false }
                        }
                    }) { Text("Διαγραφή") }
                },
                dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Άκυρο") } }
            )
        }
        }
        if (selectedTab == "history") {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = activityPanel)
        ) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("ΠΡΟΣΦΑΤΕΣ ΜΕΤΡΗΣΕΙΣ", color = Color(0xFF9FB4CC), style = MaterialTheme.typography.labelMedium)
                val fromDate = runCatching { LocalDate.parse(historyFrom) }.getOrNull()
                val toDate = runCatching { LocalDate.parse(historyTo) }.getOrNull()
                val recent = (0 until localRecords.length()).mapNotNull { localRecords.optJSONObject(it) }
                    .filter { selectedSource.isBlank() || it.optString("source") == selectedSource }
                    .filter { row ->
                        val stamp = if (row.optString("type") == "sleep") row.optString("end") else row.optString("start")
                        runCatching {
                            val date = Instant.parse(stamp).atZone(ZoneId.systemDefault()).toLocalDate()
                            fromDate != null && toDate != null && !date.isBefore(fromDate) && !date.isAfter(toDate)
                        }.getOrDefault(false)
                    }
                    .sortedByDescending { it.optString("end") }.take(40)
                if (recent.isEmpty()) Text("Δεν υπάρχει ακόμη τοπικό ιστορικό. Δώσε άδειες και αποθήκευσε 7 ή 30 ημέρες.", color = Color(0xFFB8C7D9))
                recent.forEach { row ->
                    val label = when (row.optString("type")) {
                        "steps" -> "Βήματα"
                        "heart_rate" -> "Καρδιακοί παλμοί"
                        "resting_heart_rate" -> "Παλμοί ηρεμίας"
                        "spo2" -> "Οξυγόνο"
                        "sleep" -> "Ύπνος"
                        "active_calories" -> "Ενεργές θερμίδες"
                        "cycling_distance" -> "Ποδηλατική απόσταση"
                        "total_calories" -> "Συνολικές θερμίδες"
                        "blood_pressure_systolic" -> "Πίεση συστολική"
                        "blood_pressure_diastolic" -> "Πίεση διαστολική"
                        "body_temperature" -> "Θερμοκρασία σώματος"
                        "weight" -> "Βάρος"
                        "respiratory_rate" -> "Αναπνευστικός ρυθμός"
                        "vo2_max" -> "VO₂ max"
                        "basal_metabolic_rate" -> "Βασικός μεταβολισμός"
                        "body_fat" -> "Σωματικό λίπος"
                        "floors_climbed" -> "Όροφοι"
                        "elevation_gained" -> "Υψομετρική"
                        "heart_rate_variability" -> "Μεταβλητότητα παλμών HRV"
                        "height" -> "Ύψος"
                        "cycling_cadence" -> "Ποδηλατικός ρυθμός · rpm"
                        "cycling_power" -> "Ισχύς ποδηλασίας · W"
                        "activity_speed" -> "Ταχύτητα · m/s"
                        "steps_cadence" -> "Ρυθμός βημάτων"
                        "sleep_stage_awake" -> "Ύπνος · ξύπνιος"
                        "sleep_stage_awake_in_bed" -> "Ύπνος · ξύπνιος στο κρεβάτι"
                        "sleep_stage_out_of_bed" -> "Ύπνος · εκτός κρεβατιού"
                        "sleep_stage_sleeping" -> "Ύπνος · μη καθορισμένο στάδιο"
                        "sleep_stage_light" -> "Ύπνος · ελαφρύς"
                        "sleep_stage_deep" -> "Ύπνος · βαθύς"
                        "sleep_stage_rem" -> "Ύπνος · REM"
                        "sleep_stage_unknown" -> "Ύπνος · άγνωστο στάδιο"
                        else -> row.optString("type")
                    }
                    Text(label + " · " + row.optDouble("value") + " · " + row.optString("source"), color = Color(0xFFB8C7D9), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        }
        if (selectedTab == "stats") {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = activityPanel)
        ) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ΣΥΓΚΡΙΣΗ ΠΑΛΜΩΝ ΠΟΔΗΛΑΣΙΑΣ", color = Color(0xFF9FB4CC), style = MaterialTheme.typography.labelMedium)
                val heartRateSources = (0 until localRecords.length()).mapNotNull { localRecords.optJSONObject(it) }
                    .filter { it.optString("type") == "heart_rate" }.map { it.optString("source") }.filter { it.isNotBlank() }.distinct().sorted()
                if (heartRateSources.isEmpty()) {
                    Text("Δεν υπάρχουν καταγεγραμμένοι παλμοί στο τοπικό ιστορικό.", color = Color(0xFFB8C7D9))
                } else {
                    val cyclingSessions = (0 until localRecords.length()).mapNotNull { localRecords.optJSONObject(it) }
                        .filter { it.optString("type") == "cycling_distance" && it.optString("id").startsWith("ride:") }
                        .sortedByDescending { it.optString("start") }
                    if (cyclingSessions.isNotEmpty()) {
                        Text("Αυτόματες ποδηλατικές συνεδρίες", color = Color(0xFFB8C7D9), style = MaterialTheme.typography.bodySmall)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            cyclingSessions.forEach { session ->
                                val label = runCatching {
                                    val instant = Instant.parse(session.optString("start"))
                                    DateTimeFormatter.ofPattern("dd/MM HH:mm").withZone(ZoneId.systemDefault()).format(instant) +
                                        " · " + String.format(java.util.Locale.US, "%.1f km", session.optDouble("value"))
                                }.getOrDefault("Ποδηλασία")
                                FilterChip(selected = rideStartLocal.isNotBlank() && runCatching {
                                    Instant.parse(session.optString("start")) == LocalDateTime.parse(rideStartLocal).atZone(ZoneId.systemDefault()).toInstant()
                                }.getOrDefault(false), onClick = {
                                    val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")
                                    rideStartLocal = Instant.parse(session.optString("start")).atZone(ZoneId.systemDefault()).format(formatter)
                                    rideEndLocal = Instant.parse(session.optString("end")).atZone(ZoneId.systemDefault()).format(formatter)
                                    rideCompareResult = ""
                                }, label = { Text(label) })
                            }
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        heartRateSources.forEach { source ->
                            FilterChip(selected = selectedHeartRateSource == source, onClick = { selectedHeartRateSource = source }, label = { Text(source) })
                        }
                    }
                    OutlinedTextField(value = rideStartLocal, onValueChange = { rideStartLocal = it; rideCompareResult = "" }, label = { Text("Έναρξη YYYY-MM-DDTHH:MM") }, singleLine = true)
                    OutlinedTextField(value = rideEndLocal, onValueChange = { rideEndLocal = it; rideCompareResult = "" }, label = { Text("Λήξη YYYY-MM-DDTHH:MM") }, singleLine = true)
                    Button(enabled = !loading && selectedHeartRateSource.isNotBlank() &&
                        runCatching { LocalDateTime.parse(rideStartLocal); LocalDateTime.parse(rideEndLocal) }.isSuccess,
                        onClick = {
                            try {
                                val start = LocalDateTime.parse(rideStartLocal).atZone(ZoneId.systemDefault()).toInstant()
                                val end = LocalDateTime.parse(rideEndLocal).atZone(ZoneId.systemDefault()).toInstant()
                                require(end.isAfter(start)) { "Η λήξη πρέπει να είναι μετά την έναρξη." }
                                val samples = (0 until localRecords.length()).mapNotNull { localRecords.optJSONObject(it) }
                                    .filter { it.optString("type") == "heart_rate" && it.optString("source") == selectedHeartRateSource }
                                    .mapNotNull { row ->
                                        runCatching {
                                            val instant = Instant.parse(row.optString("start"))
                                            if (!instant.isBefore(start) && !instant.isAfter(end)) row.optDouble("value").takeIf { it.isFinite() && it > 0.0 } else null
                                        }.getOrNull()
                                    }
                                if (samples.isEmpty()) {
                                    rideCompareResult = "Δεν βρέθηκαν παλμοί από την επιλεγμένη πηγή στο διάστημα."
                                } else {
                                    val mean = samples.average()
                                    rideCompareResult = "Μέσος όρος: ${mean.toInt()} bpm · Ελάχιστος: ${samples.minOrNull()?.toInt()} · Μέγιστος: ${samples.maxOrNull()?.toInt()} · ${samples.size} δείγματα"
                                }
                            } catch (e: Exception) { rideCompareResult = e.message ?: "Έλεγξε τις ώρες της διαδρομής." }
                        }) { Text("Σύγκριση παλμών") }
                    if (rideCompareResult.isNotBlank()) Text(rideCompareResult, color = activityAccent)
                    Text("Επίλεξε τις πραγματικές ώρες εκκίνησης και λήξης της διαδρομής. Η σύγκριση χρησιμοποιεί μόνο μετρήσεις παλμών από την επιλεγμένη πηγή και δεν διαβάζει GPS.", color = Color(0xFF9FB4CC), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        }
        if (loading) CircularProgressIndicator(color = activityAccent)
        Text(message, color = Color(0xFFB8C7D9), style = MaterialTheme.typography.bodyMedium)
        if (selectedTab == "settings") {
        Text(
            "Οι μετρήσεις αποθηκεύονται κρυπτογραφημένες στη συσκευή. Προς τον διακομιστή αποστέλλονται μόνο τα ημερήσια σύνολα βημάτων για την επιβράβευση. Δεν αποστέλλονται καρδιακοί παλμοί, ύπνος, οξυγόνο ή διαδρομές GPS.",
            color = Color(0xFF9FB4CC),
            style = MaterialTheme.typography.bodySmall
        )
        }
    }
        Row(
            Modifier.align(androidx.compose.ui.Alignment.BottomCenter)
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .background(Color(0xED101C2D))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("today" to ("⌂" to "Σήμερα"), "history" to ("◷" to "Ιστορικό"), "stats" to ("▥" to "Στατιστικά"), "settings" to ("⚙" to "Ρυθμίσεις")).forEach { (key, item) ->
                Column(
                    Modifier.weight(1f).height(52.dp)
                        .background(if (selectedTab == key) Color(0xFF22436A) else Color.Transparent, RoundedCornerShape(10.dp))
                        .clickable { selectedTab = key }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(item.first, color = if (selectedTab == key) Color(0xFFA9D6FF) else Color(0xFFA6B8CF), fontSize = 20.sp, lineHeight = 22.sp)
                    Text(item.second, color = if (selectedTab == key) Color(0xFFA9D6FF) else Color(0xFFA6B8CF), fontSize = 10.sp, maxLines = 1)
                }
            }
        }
    }
}
@androidx.compose.runtime.Composable
private fun ActivityMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = Color(0xFF1A304D))) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(value, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
            Text(label, color = Color(0xFFB8C7D9), style = MaterialTheme.typography.bodySmall)
        }
    }
}


private fun parseActivityImport(raw: String): Pair<JSONArray, Int> {
    val allowed = mapOf(
        "steps" to (0.0..1000000.0),
        "heart_rate" to (1.0..300.0),
        "resting_heart_rate" to (1.0..300.0),
        "spo2" to (0.0..100.0),
        "sleep" to (0.0..1440.0),
        "active_calories" to (0.0..30000.0),
        "cycling_distance" to (0.0..2000.0),
        "total_calories" to (0.0..50000.0),
        "blood_pressure_systolic" to (20.0..300.0),
        "blood_pressure_diastolic" to (10.0..300.0),
        "body_temperature" to (0.0..100.0),
        "weight" to (0.0..1000.0),
        "respiratory_rate" to (0.0..1000.0),
        "vo2_max" to (0.0..100.0),
        "basal_metabolic_rate" to (0.0..10000.0),
        "body_fat" to (0.0..100.0),
        "floors_climbed" to (0.0..1000000.0),
        "elevation_gained" to (-1000000.0..1000000.0),
        "heart_rate_variability" to (0.0..200.0),
        "height" to (0.0..3.0),
        "cycling_cadence" to (0.0..10000.0),
        "cycling_power" to (0.0..5000.0),
        "activity_speed" to (0.0..200.0),
        "steps_cadence" to (0.0..1000.0),
        "sleep_stage_awake" to (0.0..1440.0),
        "sleep_stage_awake_in_bed" to (0.0..1440.0),
        "sleep_stage_out_of_bed" to (0.0..1440.0),
        "sleep_stage_sleeping" to (0.0..1440.0),
        "sleep_stage_light" to (0.0..1440.0),
        "sleep_stage_deep" to (0.0..1440.0),
        "sleep_stage_rem" to (0.0..1440.0),
        "sleep_stage_unknown" to (0.0..1440.0)
    )
    val totals = setOf("steps", "sleep", "active_calories", "cycling_distance", "total_calories", "floors_climbed", "elevation_gained",
        "sleep_stage_awake", "sleep_stage_awake_in_bed", "sleep_stage_out_of_bed", "sleep_stage_sleeping",
        "sleep_stage_light", "sleep_stage_deep", "sleep_stage_rem", "sleep_stage_unknown")
    val rows = JSONArray()
    var skipped = 0

    fun append(source: String, type: String, start: String, end: String, value: Double, id: String?) {
        require(source.isNotBlank() && source.length <= 120)
        require(type in allowed && value.isFinite() && value in allowed.getValue(type))
        val startInstant = Instant.parse(start)
        val endInstant = Instant.parse(end)
        require(!endInstant.isBefore(startInstant))
        if (type in totals) require(endInstant != startInstant)
        if (type == "steps") require(value % 1.0 == 0.0)
        if (type == "sleep") require(value <= Duration.between(startInstant, endInstant).toMillis() / 60000.0 + 0.001)
        val stableId = id?.takeIf { it.isNotBlank() && it.length <= 200 } ?: run {
            val sourceKey = source + "|" + type + "|" + start + "|" + end
            "interval:" + MessageDigest.getInstance("SHA-256").digest(sourceKey.toByteArray(Charsets.UTF_8))
                .joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
        }
        rows.put(JSONObject().put("source", source.trim()).put("type", type).put("start", startInstant.toString()).put("end", endInstant.toString()).put("value", value).put("id", stableId))
        require(rows.length() <= 250000) { "Το αρχείο περιέχει υπερβολικά πολλές εγγραφές." }
    }

    if (!raw.trimStart().startsWith("<")) {
        val root = JSONObject(raw)
        require(root.optInt("version") == 1) { "Μη υποστηριζόμενη έκδοση αρχείου." }
        val incoming = root.optJSONArray("records") ?: throw IllegalArgumentException("Δεν βρέθηκε ιστορικό μετρήσεων.")
        for (index in 0 until incoming.length()) {
            val row = incoming.optJSONObject(index)
            try {
                require(row != null)
                val value = row.opt("value")
                require(value is Number)
                append(row.optString("source"), row.optString("type"), row.optString("start"), row.optString("end"), value.toDouble(), row.optString("id").takeIf { it.isNotBlank() })
            } catch (_: Exception) { skipped++ }
        }
        require(rows.length() > 0 || incoming.length() == 0) { "Δεν βρέθηκαν έγκυρες μετρήσεις στο αρχείο." }
        return Pair(rows, skipped)
    }

    val parser = Xml.newPullParser()
    parser.setInput(StringReader(raw))
    val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss Z", Locale.US)
    val map = mapOf(
        "HKQuantityTypeIdentifierStepCount" to ("steps" to "count"),
        "HKQuantityTypeIdentifierHeartRate" to ("heart_rate" to "count/min"),
        "HKQuantityTypeIdentifierRestingHeartRate" to ("resting_heart_rate" to "count/min"),
        "HKQuantityTypeIdentifierOxygenSaturation" to ("spo2" to "%"),
        "HKQuantityTypeIdentifierActiveEnergyBurned" to ("active_calories" to "kcal"),
        "HKQuantityTypeIdentifierDistanceCycling" to ("cycling_distance" to "km")
    )
    var rootFound = false
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
        if (event == XmlPullParser.START_TAG && parser.name == "HealthData") rootFound = true
        if (event == XmlPullParser.START_TAG && parser.name == "Record") {
            try {
                val typeName = parser.getAttributeValue(null, "type").orEmpty()
                val rawStart = parser.getAttributeValue(null, "startDate").orEmpty()
                val rawEnd = parser.getAttributeValue(null, "endDate").orEmpty()
                val source = "Apple Health/" + parser.getAttributeValue(null, "sourceName").orEmpty().ifBlank { "Unknown" }
                val start = OffsetDateTime.parse(rawStart, dateFormatter).toInstant().toString()
                val end = OffsetDateTime.parse(rawEnd, dateFormatter).toInstant().toString()
                if (typeName == "HKCategoryTypeIdentifierSleepAnalysis") {
                    val category = parser.getAttributeValue(null, "value").orEmpty()
                    if (category in setOf("HKCategoryValueSleepAnalysisAsleep", "HKCategoryValueSleepAnalysisAsleepUnspecified", "HKCategoryValueSleepAnalysisAsleepCore", "HKCategoryValueSleepAnalysisAsleepDeep", "HKCategoryValueSleepAnalysisAsleepREM")) {
                        val minutes = Duration.between(Instant.parse(start), Instant.parse(end)).toMillis() / 60000.0
                        append(source, "sleep", start, end, minutes, null)
                    } else skipped++
                } else {
                    val mapping = map[typeName]
                    if (mapping == null) skipped++ else {
                        val rawValue = parser.getAttributeValue(null, "value").orEmpty()
                        val unit = parser.getAttributeValue(null, "unit").orEmpty()
                        require(unit == mapping.second || (mapping.first == "cycling_distance" && unit == "m") || (mapping.first == "active_calories" && unit == "kJ"))
                        var value = rawValue.toDouble()
                        if (mapping.first == "spo2") value *= 100.0
                        if (mapping.first == "cycling_distance" && unit == "m") value /= 1000.0
                        if (mapping.first == "active_calories" && unit == "kJ") value /= 4.184
                        append(source, mapping.first, start, end, value, null)
                    }
                }
            } catch (_: Exception) { skipped++ }
        }
        event = parser.next()
    }
    require(rootFound) { "Το XML δεν είναι έγκυρο Apple Health export." }
    require(rows.length() > 0 || skipped == 0) { "Δεν βρέθηκαν υποστηριζόμενες μετρήσεις στο Apple Health export." }
    return Pair(rows, skipped)
}


private fun portableActivitySnapshot(context: android.content.Context): JSONObject {
    val stored = PrivateStore.snapshot(context)
    val sourceRows = stored.optJSONArray("records") ?: JSONArray()
    val portableRows = JSONArray()
    for (index in 0 until sourceRows.length()) {
        val row = sourceRows.optJSONObject(index) ?: continue
        val copy = JSONObject(row.toString())
        if (copy.optString("id").startsWith("interval:")) copy.remove("id")
        portableRows.put(copy)
    }
    return JSONObject().put("version", 1).put("records", portableRows)
}
