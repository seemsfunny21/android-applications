package com.seemsfunny.applications.feature.voltes

import android.Manifest
import android.os.Build
import android.content.Intent
import android.net.Uri
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val bg = Color(0xFF0B1220)
private val panel = Color(0xFF17365F)
private val panelAlt = Color(0xFF214D8C)
private val accent = Color(0xFF307DDD)
private val muted = Color(0xFFE1EDFF)
private val white = Color(0xFFFFFFFF)

@Composable
fun VoltesFeatureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(VoltesState(emptyList(), 0, emptyList())) }
    var member by remember { mutableStateOf<VoltesMember?>(null) }
    var tab by remember { mutableStateOf("rides") }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Φόρτωση δεδομένων…") }
    var name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var register by remember { mutableStateOf(false) }
    var recovering by remember { mutableStateOf(false) }
    var recoveryCode by remember { mutableStateOf("") }
    var recoveryPassword by remember { mutableStateOf("") }
    var recoveryConfirm by remember { mutableStateOf("") }
    var bootstrapName by remember { mutableStateOf<String?>(null) }
    var bootstrapPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmNew by remember { mutableStateOf("") }
    var currentPassword by remember { mutableStateOf("") }
    var profileNewPassword by remember { mutableStateOf("") }
    var profileConfirmPassword by remember { mutableStateOf("") }
    var adminPin by remember { mutableStateOf("") }
    var activityConnected by remember { mutableStateOf(false) }
    var keepaliveBusy by remember { mutableStateOf(false) }
    var keepaliveLastPressed by remember { mutableStateOf("") }
    var keepaliveMessage by remember { mutableStateOf("Δεν έχει φορτωθεί ακόμη.") }
    var pushEnabled by remember { mutableStateOf(NativePushClient.isEnabled(context)) }
    var pushBusy by remember { mutableStateOf(false) }
    var pushStatus by remember { mutableStateOf("Δεν έχει ελεγχθεί η σύνδεση.") }
    var adminPushAlerts by remember { mutableStateOf(false) }

    LaunchedEffect(member?.name) {
        activityConnected = if (member == null) false else runCatching {
            withContext(Dispatchers.IO) { VoltesRepository.activityLinkAction(context, "activityLinkStatus").optBoolean("connected") }
        }.getOrDefault(false)
    }
    LaunchedEffect(tab, state.isAdmin) {
        if (tab == "settings") {
            pushEnabled = NativePushClient.isEnabled(context)
            pushStatus = try {
                val result = withContext(Dispatchers.IO) { NativePushClient.status(context) }
                adminPushAlerts = result.optBoolean("adminKeepaliveAlerts")
                if (result.optBoolean("enabled")) "Η συσκευή είναι καταχωρισμένη για Push." else "Οι ειδοποιήσεις είναι απενεργοποιημένες."
            } catch (e: Exception) { "Η σύνδεση FCM θα ενεργοποιηθεί μετά τη ρύθμιση Firebase και Supabase." }
            if (state.isAdmin) {
                keepaliveMessage = try {
                    val result = withContext(Dispatchers.IO) { VoltesRepository.keepaliveAction(context, "state") }
                    keepaliveLastPressed = result.optString("lastPressedAt")
                    if (keepaliveLastPressed.isBlank()) "Δεν έχει πατηθεί ακόμη." else "Τελευταίο πάτημα: " + keepaliveLastPressed
                } catch (e: Exception) { e.message ?: "Δεν ήταν δυνατή η φόρτωση Keep Alive." }
            }
        }
    }
    suspend fun refresh() {
        state = withContext(Dispatchers.IO) { VoltesRepository.loadState(context) }
    }

    LaunchedEffect(Unit) {
        loading = true
        try {
            member = withContext(Dispatchers.IO) { VoltesRepository.restoreSession(context) }
            refresh()
            message = "Τα δεδομένα της ομάδας ενημερώθηκαν."
        } catch (e: Exception) {
            message = e.message ?: "Δεν ήταν δυνατή η φόρτωση."
        } finally {
            loading = false
        }
    }

    fun runRefresh() {
        scope.launch {
            loading = true
            try {
                refresh()
                message = "Η λίστα ανανεώθηκε."
            } catch (e: Exception) {
                message = e.message ?: "Αποτυχία ανανέωσης."
            } finally {
                loading = false
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        message = if (granted) "Επιτράπηκαν οι ειδοποιήσεις στη συσκευή. Η σύνδεση FCM θα ενεργοποιηθεί μόλις ολοκληρωθεί η ρύθμιση Firebase."
            else "Δεν δόθηκε άδεια ειδοποιήσεων. Μπορείς να την ενεργοποιήσεις αργότερα από τις ρυθμίσεις Android."
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && member != null) {
            scope.launch {
                loading = true
                try {
                    val dataUrl = withContext(Dispatchers.IO) {
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IllegalStateException("Μη έγκυρη φωτογραφία.")
                        var sample = 1
                        while (minOf(bounds.outWidth, bounds.outHeight) / sample > 768) sample *= 2
                        val options = BitmapFactory.Options().apply { inSampleSize = sample }
                        val source = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                            ?: throw IllegalStateException("Δεν ήταν δυνατή η ανάγνωση της φωτογραφίας.")
                        val edge = minOf(source.width, source.height)
                        val square = Bitmap.createBitmap(source, (source.width - edge) / 2, (source.height - edge) / 2, edge, edge)
                        val resized = Bitmap.createScaledBitmap(square, 192, 192, true)
                        val bytes = ByteArrayOutputStream().use { output ->
                            resized.compress(Bitmap.CompressFormat.JPEG, 82, output)
                            output.toByteArray()
                        }
                        "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
                    }
                    withContext(Dispatchers.IO) { VoltesRepository.setAvatar(context, dataUrl) }
                    member = withContext(Dispatchers.IO) { VoltesRepository.restoreSession(context) }
                    message = "Η φωτογραφία προφίλ ενημερώθηκε."
                } catch (e: Exception) {
                    message = e.message ?: "Δεν ήταν δυνατή η αλλαγή φωτογραφίας."
                } finally { loading = false }
            }
        }
    }

    MaterialTheme {
        Surface(Modifier.fillMaxSize(), color = bg) {
            Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = onBack) { Text("‹ Εφαρμογές", color = accent) }
                    TextButton(enabled = !loading, onClick = { runRefresh() }) { Text("↻ Ανανέωση", color = accent) }
                }
                Text("Ποδηλασία στα Ιωάννινα", color = white, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("Η παρέα μας, οι διαδρομές μας", color = muted, fontSize = 12.sp)
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    listOf("rides" to "Βόλτες", "history" to "Ιστορικό", "members" to "Μέλη", "bikes" to "Ποδήλατο", "service" to "Service", "maintenance" to "Έλεγχοι", "game" to "🏆 Άθληση", "profile" to "Προφίλ", "settings" to "Ρυθμίσεις", "admin" to "Admin").forEach { (key, label) ->
                        Button(
                            onClick = { tab = key },
                            contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (tab == key) accent else panel,
                                contentColor = if (tab == key) Color(0xFFFFFFFF) else white
                            )
                        ) { Text(label, fontSize = 12.sp) }
                    }
                }
                if (loading) {
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = accent)
                }
                if (message.isNotBlank()) {
                    Text(message, color = muted, fontSize = 11.sp, modifier = Modifier.padding(vertical = 5.dp))
                }

                when (tab) {
                    "game" -> VoltesGameSection(member = member, isAdmin = state.isAdmin, onNeedLogin = { tab = "profile" })
                    "admin" -> {
                        VoltesAdminSection(state = state, onRefresh = { runRefresh() })
                    }
                    "settings" -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                            item {
                                Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                    Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("🔔 Ειδοποιήσεις", color = white, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                        Text("Push μέσω Firebase Cloud Messaging για νέες βόλτες και ειδοποιήσεις διαχείρισης.", color = muted, fontSize = 12.sp)
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                            Text("Λήψη ειδοποιήσεων", color = white, fontSize = 13.sp)
                                            Switch(checked = pushEnabled, onCheckedChange = { enabled ->
                                                pushEnabled = enabled
                                                scope.launch {
                                                    withContext(Dispatchers.IO) { NativePushClient.setEnabled(context, enabled) }
                                                    pushStatus = if (enabled) "Ενεργοποιήθηκε τοπικά. Περιμένει σύνδεση Firebase/backend." else "Οι ειδοποιήσεις απενεργοποιήθηκαν."
                                                }
                                            })
                                        }
                                        Text(pushStatus, color = muted, fontSize = 11.sp)
                                        Button(enabled = pushEnabled && !pushBusy, onClick = {
                                            scope.launch {
                                                pushBusy = true
                                                pushStatus = try {
                                                    val result = withContext(Dispatchers.IO) { NativePushClient.test(context) }
                                                    if (result.optBoolean("sent")) "✓ Η δοκιμαστική ειδοποίηση στάλθηκε." else "Δεν επιβεβαιώθηκε η αποστολή."
                                                } catch (e: Exception) { e.message ?: "Αποτυχία δοκιμαστικής ειδοποίησης." }
                                                pushBusy = false
                                            }
                                        }) { Text(if (pushBusy) "Αποστολή…" else "Δοκιμή ειδοποίησης") }
                                        if (state.isAdmin) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                                Text("Ειδοποίηση Admin Keep Alive", color = white, fontSize = 12.sp)
                                                Switch(checked = adminPushAlerts, enabled = pushEnabled, onCheckedChange = { enabled ->
                                                    scope.launch {
                                                        try {
                                                            val token = withContext(Dispatchers.IO) { VoltesRepository.adminSessionToken(context) }
                                                                ?: throw IllegalStateException("Η συνεδρία Admin έληξε.")
                                                            withContext(Dispatchers.IO) { NativePushClient.setAdminAlerts(context, token, enabled) }
                                                            adminPushAlerts = enabled
                                                            pushStatus = if (enabled) "Οι ειδοποιήσεις Keep Alive ενεργοποιήθηκαν." else "Οι ειδοποιήσεις Keep Alive απενεργοποιήθηκαν."
                                                        } catch (e: Exception) { pushStatus = e.message ?: "Δεν άλλαξε η ρύθμιση Admin." }
                                                    }
                                                })
                                            }
                                        }
                                        if (Build.VERSION.SDK_INT >= 33) {
                                            val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                            Text(if (allowed) "✓ Η άδεια ειδοποιήσεων Android είναι ενεργή." else "Η άδεια ειδοποιήσεων Android δεν έχει δοθεί.", color = muted, fontSize = 11.sp)
                                            if (!allowed) OutlinedButton(onClick = { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                                                Text("Ενεργοποίηση ειδοποιήσεων στη συσκευή")
                                            }
                                        }
                                    }
                                }
                            }
                            item {
                                Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                    Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("⌚ Activity / Health Connect", color = white, fontWeight = FontWeight.Bold)
                                        Text(if (member == null) "Συνδέσου στο προφίλ της Ποδηλασίας για να συνδέσεις το Activity." else if (activityConnected) "Το Activity είναι συνδεδεμένο." else "Το Activity δεν είναι συνδεδεμένο ακόμη.", color = muted, fontSize = 12.sp)
                                        Button(onClick = { tab = "profile" }) { Text("Ρυθμίσεις σύνδεσης Activity") }
                                    }
                                }
                            }
                            if (state.isAdmin) item {
                                Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                    Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("🛡️ Έλεγχος βάσης Supabase", color = white, fontWeight = FontWeight.Bold)
                                        Text(keepaliveMessage, color = muted, fontSize = 12.sp)
                                        Button(enabled = !keepaliveBusy, onClick = {
                                            scope.launch {
                                                keepaliveBusy = true
                                                try {
                                                    val result = withContext(Dispatchers.IO) { VoltesRepository.keepaliveAction(context, "press") }
                                                    keepaliveLastPressed = result.optString("lastPressedAt")
                                                    keepaliveMessage = "✓ Επιτυχής έλεγχος: " + keepaliveLastPressed
                                                    message = "Το Keep Alive ολοκληρώθηκε."
                                                } catch (e: Exception) {
                                                    keepaliveMessage = e.message ?: "Ο έλεγχος απέτυχε."
                                                } finally { keepaliveBusy = false }
                                            }
                                        }) { Text(if (keepaliveBusy) "Έλεγχος…" else "↻ Keep Alive τώρα") }
                                    }
                                }
                            } else item {
                                Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                    Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Διαχείριση Admin", color = white, fontWeight = FontWeight.Bold)
                                        Text("Για τις ρυθμίσεις διαχείρισης απαιτείται σύνδεση Admin.", color = muted, fontSize = 12.sp)
                                        Button(onClick = { tab = "admin" }) { Text("Είσοδος Admin") }
                                    }
                                }
                            }
                        }
                    }
                    "profile" -> {
                        if (member != null) {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 24.dp)
                            ) {
                                item {
                                    Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text("Το προφίλ μου", color = white, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                                VoltesAvatar(member!!.avatarDataUrl, member!!.name, 58)
                                                Text(member!!.name, color = accent, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                            OutlinedButton(enabled = !loading, onClick = {
                                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                            }) { Text("Αλλαγή φωτογραφίας προφίλ") }
                                            Text("Σύνδεση με τον υπάρχοντα λογαριασμό της ομάδας.", color = muted, fontSize = 12.sp)
                                            Button(
                                                enabled = !loading,
                                                onClick = {
                                                    scope.launch {
                                                        loading = true
                                                        try {
                                                            withContext(Dispatchers.IO) { VoltesRepository.logout(context) }
                                                            member = null
                                                            message = "Αποσυνδέθηκες."
                                                        } catch (e: Exception) {
                                                            message = e.message ?: "Η αποσύνδεση απέτυχε."
                                                        } finally { loading = false }
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF55302D), contentColor = white)
                                            ) { Text("Αποσύνδεση") }
                                        }
                                    }
                                }
                                item {
                                    Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                            Text("⌚ Σύνδεση Activity", color = white, fontWeight = FontWeight.Bold)
                                            Text(if (activityConnected) "Το Activity είναι συνδεδεμένο με το προφίλ ${member!!.name}." else "Σύνδεσε το Activity για να συγχρονίζονται τα βήματα από Health Connect και να υπολογίζονται οι ανταμοιβές.", color = muted, fontSize = 12.sp)
                                            Button(enabled = !loading, onClick = {
                                                scope.launch {
                                                    loading = true
                                                    try {
                                                        val code = withContext(Dispatchers.IO) {
                                                            VoltesRepository.activityLinkAction(context, "createActivityPairCode").optString("pairCode")
                                                        }
                                                        require(code.matches(Regex("^[0-9a-f]{64}$"))) { "Δεν δημιουργήθηκε έγκυρος σύνδεσμος." }
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("seemsfunnyactivity://connect?code=$code")))
                                                        message = "Άνοιξε το Activity για να ολοκληρωθεί η ασφαλής σύνδεση."
                                                    } catch (e: Exception) {
                                                        message = e.message ?: "Η σύνδεση Activity απέτυχε."
                                                    } finally { loading = false }
                                                }
                                            }) { Text(if (activityConnected) "Επανασύνδεση Activity" else "Σύνδεση Activity") }
                                            if (activityConnected) {
                                                TextButton(enabled = !loading, onClick = {
                                                    scope.launch {
                                                        loading = true
                                                        try {
                                                            withContext(Dispatchers.IO) { VoltesRepository.activityLinkAction(context, "revokeActivityLink") }
                                                            activityConnected = false
                                                            message = "Το Activity αποσυνδέθηκε."
                                                        } catch (e: Exception) {
                                                            message = e.message ?: "Η αποσύνδεση απέτυχε."
                                                        } finally { loading = false }
                                                    }
                                                }) { Text("Αποσύνδεση Activity", color = Color(0xFFFF7777)) }
                                            }
                                            Text("Ο σύνδεσμος είναι μίας χρήσης και λήγει σε 5 λεπτά.", color = muted, fontSize = 10.sp)
                                        }
                                    }
                                }
                                item {
                                    Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                            Text("Τα στοιχεία μου", color = white, fontWeight = FontWeight.Bold)
                                            Text("Συμμετοχές: ${state.publicMembers.find { it.name == member!!.name }?.activityCount ?: 0}", color = muted)
                                            Text("Χιλιόμετρα ομάδας: ${state.publicMembers.find { it.name == member!!.name }?.activityKm?.let { "%.1f".format(it) } ?: "0"} km", color = muted)
                                        }
                                    }
                                }
                                item {
                                    Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                            Text("Αλλαγή προσωπικού κωδικού", color = white, fontWeight = FontWeight.Bold)
                                            VoltesField("Τρέχων κωδικός", currentPassword, { currentPassword = it }, true)
                                            VoltesField("Νέος κωδικός", profileNewPassword, { profileNewPassword = it }, true)
                                            VoltesField("Επιβεβαίωση νέου κωδικού", profileConfirmPassword, { profileConfirmPassword = it }, true)
                                            Button(enabled = !loading && currentPassword.isNotBlank() && validCredential(profileNewPassword) && profileNewPassword == profileConfirmPassword, onClick = {
                                                scope.launch {
                                                    loading = true
                                                    try {
                                                        withContext(Dispatchers.IO) { VoltesRepository.changePassword(context, currentPassword, profileNewPassword) }
                                                        currentPassword = ""; profileNewPassword = ""; profileConfirmPassword = ""
                                                        message = "Ο προσωπικός κωδικός άλλαξε με επιτυχία."
                                                    } catch (e: Exception) {
                                                        message = e.message ?: "Η αλλαγή κωδικού απέτυχε."
                                                    } finally { loading = false }
                                                }
                                            }, colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF07140A))) { Text("Αλλαγή κωδικού") }
                                            Text("Η αλλαγή ανακαλεί τις προηγούμενες συνεδρίες και δημιουργεί νέα ασφαλή σύνδεση.", color = muted, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        } else if (bootstrapName != null) {
                            LazyColumn {
                                item {
                                    Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                            Text("Ορισμός προσωπικού κωδικού", color = white, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                            Text("Αρχικός λογαριασμός: $bootstrapName", color = muted)
                                            VoltesField("Αρχικός κωδικός", bootstrapPassword, { bootstrapPassword = it }, true)
                                            VoltesField("Νέος κωδικός", newPassword, { newPassword = it }, true)
                                            VoltesField("Επιβεβαίωση", confirmNew, { confirmNew = it }, true)
                                            Button(enabled = !loading, onClick = {
                                                scope.launch {
                                                    if (!validCredential(newPassword) || newPassword != confirmNew) {
                                                        message = "Ο νέος κωδικός πρέπει να είναι PIN 4–8 ψηφίων ή κωδικός 5–15 χαρακτήρων."
                                                        return@launch
                                                    }
                                                    loading = true
                                                    try {
                                                        val result = withContext(Dispatchers.IO) {
                                                            VoltesRepository.login(context, bootstrapName!!, bootstrapPassword, newPassword)
                                                        }
                                                        member = withContext(Dispatchers.IO) { VoltesRepository.restoreSession(context) }
                                                        bootstrapName = null
                                                        bootstrapPassword = ""
                                                        newPassword = ""
                                                        confirmNew = ""
                                                        refresh()
                                                        message = "Ο προσωπικός κωδικός αποθηκεύτηκε."
                                                    } catch (e: Exception) {
                                                        message = e.message ?: "Η αλλαγή απέτυχε."
                                                    } finally { loading = false }
                                                }
                                            }) { Text("Αποθήκευση") }
                                        }
                                    }
                                }
                            }
                        } else if (recovering) {
                            LazyColumn {
                                item {
                                    Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                            Text("Επαναφορά προσωπικού κωδικού", color = white, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                            VoltesField("Όνομα ή ψευδώνυμο", name, { name = it })
                                            VoltesField("Προσωρινός κωδικός Admin", recoveryCode, { recoveryCode = it }, true)
                                            VoltesField("Νέος προσωπικός κωδικός", recoveryPassword, { recoveryPassword = it }, true)
                                            VoltesField("Επιβεβαίωση νέου κωδικού", recoveryConfirm, { recoveryConfirm = it }, true)
                                            Button(enabled = !loading && name.trim().length in 2..70 && recoveryCode.isNotBlank() && validCredential(recoveryPassword) && recoveryPassword == recoveryConfirm, onClick = {
                                                scope.launch {
                                                    loading = true
                                                    try {
                                                        withContext(Dispatchers.IO) { VoltesRepository.resetPassword(context, name.trim(), recoveryCode, recoveryPassword) }
                                                        member = withContext(Dispatchers.IO) { VoltesRepository.restoreSession(context) }
                                                        recovering = false
                                                        recoveryCode = ""; recoveryPassword = ""; recoveryConfirm = ""
                                                        refresh()
                                                        message = "Ο κωδικός επαναφέρθηκε και συνδέθηκες."
                                                    } catch (e: Exception) {
                                                        message = e.message ?: "Η επαναφορά απέτυχε."
                                                    } finally { loading = false }
                                                }
                                            }, colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF07140A))) { Text("Επαναφορά κωδικού") }
                                            TextButton(onClick = { recovering = false; recoveryCode = ""; recoveryPassword = ""; recoveryConfirm = "" }) {
                                                Text("Επιστροφή στη σύνδεση", color = accent)
                                            }
                                            Text("Ο προσωρινός κωδικός εκδίδεται από τον Admin και ισχύει για μία ώρα.", color = muted, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                item {
                                    Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                            Text(if (register) "Νέα εγγραφή μέλους" else "Σύνδεση μέλους", color = white, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                            Text("Χρησιμοποίησε το υπάρχον προφίλ της ομάδας. Δεν απαιτείται email.", color = muted, fontSize = 12.sp)
                                            VoltesField("Όνομα ή ψευδώνυμο", name, { name = it })
                                            VoltesField("PIN ή προσωπικός κωδικός", password, { password = it }, true)
                                            if (register) VoltesField("Επιβεβαίωση κωδικού", confirm, { confirm = it }, true)
                                            Button(enabled = !loading, onClick = {
                                                scope.launch {
                                                    val clean = name.trim()
                                                    val nameOkay = clean.length in 2..70
                                                    val passwordOkay = if (register) validCredential(password) && password == confirm else password.length in 4..64
                                                    if (!nameOkay || !passwordOkay) {
                                                        message = "Έλεγξε το όνομα και τον κωδικό."
                                                        return@launch
                                                    }
                                                    loading = true
                                                    try {
                                                        val result = withContext(Dispatchers.IO) {
                                                            if (register) VoltesRepository.register(context, clean, password)
                                                            else VoltesRepository.login(context, clean, password)
                                                        }
                                                        if (result.optBoolean("mustChangePassword")) {
                                                            bootstrapName = clean
                                                            bootstrapPassword = password
                                                        } else {
                                                            member = withContext(Dispatchers.IO) { VoltesRepository.restoreSession(context) }
                                                            refresh()
                                                            message = if (register) "Το προφίλ δημιουργήθηκε." else "Η σύνδεση ολοκληρώθηκε."
                                                        }
                                                        password = ""
                                                        confirm = ""
                                                    } catch (e: Exception) {
                                                        message = e.message ?: "Η σύνδεση απέτυχε."
                                                    } finally { loading = false }
                                                }
                                            }) { Text(if (register) "Δημιουργία προφίλ" else "Σύνδεση") }
                                            TextButton(onClick = { register = !register; password = ""; confirm = "" }) {
                                                Text(if (register) "Έχω ήδη λογαριασμό · Σύνδεση" else "Νέο μέλος · Εγγραφή", color = accent)
                                            }
                                            if (!register) TextButton(onClick = { recovering = true; recoveryCode = ""; recoveryPassword = ""; recoveryConfirm = "" }) {
                                                Text("Έχω προσωρινό κωδικό επαναφοράς", color = accent)
                                            }
                                            Text("Τα ήδη καταχωρισμένα μέλη χρειάζονται αρχικό κωδικό από τον Admin.", color = muted, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "members" -> {
                        val ordered = state.publicMembers.sortedWith(
                            compareByDescending<VoltesPublicMember> { it.activityCount }.thenBy { it.name.lowercase() }
                        )
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                            item {
                                Text("Μέλη ομάδας", color = white, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                Text("Κατάταξη βάσει συμμετοχών σε ολοκληρωμένες βόλτες.", color = muted, fontSize = 12.sp)
                            }
                            if (ordered.isEmpty()) item {
                                EmptyCard("Δεν υπάρχουν ακόμη δημόσια στοιχεία μελών.")
                            }
                            items(ordered, key = { it.name }) { rider ->
                                Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                    Row(Modifier.fillMaxWidth().padding(13.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                            VoltesAvatar(rider.avatarDataUrl, rider.name, 42)
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(rider.name, color = white, fontWeight = FontWeight.SemiBold)
                                                Text("${rider.activityCount} / ${rider.activityTotal} συμμετοχές", color = muted, fontSize = 12.sp)
                                                Text("${"%.1f".format(rider.activityKm)} km", color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "bikes" -> VoltesBikeSection(member = member, serviceMode = false, onNeedLogin = { tab = "profile" })
                    "service" -> VoltesBikeSection(member = member, serviceMode = true, onNeedLogin = { tab = "profile" })
                    "maintenance" -> VoltesBikeSection(member = member, serviceMode = false, maintenanceMode = true, onNeedLogin = { tab = "profile" })
                    else -> {
                        val completed = state.rides.filter { it.done }
                        val rides = state.rides.filter { it.done == (tab == "history") }
                            .sortedWith(if (tab == "history") compareByDescending<VoltesRide> { it.date + it.time } else compareBy { it.date + it.time })
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Metric("Βόλτες", completed.size.toString())
                                    Metric("Χιλιόμετρα", completed.sumOf { it.distanceKm }.toInt().toString())
                                    Metric("Μέλη", state.memberCount.toString())
                                }
                            }
                            item {
                                Text(if (tab == "history") "Ιστορικό βόλτας" else "Προγραμματισμένες βόλτες", color = white, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            }
                            if (rides.isEmpty()) item {
                                EmptyCard(if (tab == "history") "Δεν υπάρχουν ολοκληρωμένες βόλτες." else "Δεν υπάρχουν προγραμματισμένες βόλτες.")
                            }
                            items(rides, key = { it.id }) { ride ->
                                RideCard(
                                    ride = ride,
                                    member = member,
                                    loading = loading,
                                    onSignup = {
                                        scope.launch {
                                            val current = member
                                            if (current == null) {
                                                tab = "profile"
                                                message = "Συνδέσου στο προφίλ σου για να δηλώσεις συμμετοχή."
                                            } else {
                                                loading = true
                                                try {
                                                    withContext(Dispatchers.IO) { VoltesRepository.signup(context, ride.id, current.name) }
                                                    refresh()
                                                    message = "Η συμμετοχή σου δηλώθηκε."
                                                } catch (e: Exception) {
                                                    message = e.message ?: "Η δήλωση απέτυχε."
                                                } finally { loading = false }
                                            }
                                        }
                                    },
                                    onCancel = {
                                        scope.launch {
                                            loading = true
                                            try {
                                                withContext(Dispatchers.IO) { VoltesRepository.cancelSignup(context, ride.id) }
                                                refresh()
                                                message = "Η συμμετοχή ακυρώθηκε."
                                            } catch (e: Exception) {
                                                message = e.message ?: "Η ακύρωση απέτυχε."
                                            } finally { loading = false }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RideCard(
    ride: VoltesRide,
    member: VoltesMember?,
    loading: Boolean,
    onSignup: () -> Unit,
    onCancel: () -> Unit
) {
    val departure = ride.time.ifBlank {
        when (ride.timePeriod) { "morning" -> "Πρωί"; "noon" -> "Μεσημέρι"; "afternoon" -> "Απόγευμα"; else -> "Ώρα υπό συνεννόηση" }
    }
    Card(colors = CardDefaults.cardColors(containerColor = panel)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(ride.title, color = white, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text("📅 ${ride.date} · $departure", color = accent, fontSize = 13.sp)
            if (ride.place.isNotBlank()) Text("📍 Σημείο συνάντησης: ${ride.place}", color = muted, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Text("🚴 ${if (ride.done) ride.distanceKm else ride.estimateKm} km", color = white)
                Text("👥 ${ride.participants}", color = muted)
            }
            if (ride.routePoints.isNotEmpty()) {
                Text("Διαδρομή", color = white, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Text(ride.routePoints.joinToString(" → "), color = muted, fontSize = 12.sp)
            }
            if (!ride.done && ride.publicForecastMinutes != null) {
                val minutes = ride.publicForecastMinutes
                val duration = if (minutes >= 60) "${minutes / 60} ώ. ${minutes % 60} λ." else "$minutes λεπτά"
                Text("Εκτιμώμενη διάρκεια: $duration", color = bikeMutedSafe, fontSize = 12.sp)
            }
            if (ride.done) {
                Text(
                    "Υψομετρική: ${ride.elevationGain?.let { "$it m" } ?: "—"} · Χρόνος κίνησης: ${ride.movingMinutes?.let { "$it λεπτά" } ?: "—"}",
                    color = muted,
                    fontSize = 12.sp
                )
                if (ride.attendees.isNotEmpty()) Text("Συμμετείχαν: ${ride.attendees.joinToString(", ")}", color = muted, fontSize = 12.sp)
            } else if (ride.temperature != null || ride.wind != null || ride.rain != null) {
                Text(
                    "Καιρός: ${ride.temperature?.let { "%.0f°C".format(it) } ?: "—"} · Άνεμος ${ride.wind?.let { "%.0f km/h".format(it) } ?: "—"} · Βροχή ${ride.rain?.let { "%.0f%%".format(it) } ?: "—"}",
                    color = muted,
                    fontSize = 12.sp
                )
            }
            if (!ride.done) {
                Button(
                    enabled = !loading && (member != null || ride.mySignup),
                    onClick = if (ride.mySignup) onCancel else onSignup,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (ride.mySignup) Color(0xFF55302D) else accent,
                        contentColor = if (ride.mySignup) white else Color(0xFF07140A)
                    )
                ) {
                    Text(
                        when {
                            ride.mySignup -> "Ακύρωση συμμετοχής"
                            member == null -> "Σύνδεση για συμμετοχή"
                            else -> "Δήλωση συμμετοχής"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyCard(label: String) {
    Card(colors = CardDefaults.cardColors(containerColor = panel)) {
        Text(label, color = muted, modifier = Modifier.fillMaxWidth().padding(18.dp))
    }
}

@Composable
private fun VoltesField(label: String, value: String, change: (String) -> Unit, secret: Boolean = false) {
    OutlinedTextField(
        value = value, onValueChange = change, modifier = Modifier.fillMaxWidth(),
        label = { Text(label) }, singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = white, unfocusedTextColor = white,
            focusedLabelColor = accent, unfocusedLabelColor = muted,
            focusedBorderColor = accent, unfocusedBorderColor = muted
        )
    )
}

@Composable
private fun RowScope.Metric(label: String, value: String) {
    Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = panelAlt)) {
        Column(Modifier.fillMaxWidth().padding(9.dp)) {
            Text(value, color = accent, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text(label, color = muted, fontSize = 10.sp)
        }
    }
}

private fun validCredential(value: String) =
    value.matches(Regex("^[0-9]{4,8}$")) || value.length in 5..15

@Composable
private fun VoltesAvatar(dataUrl: String?, name: String, size: Int) {
    val bitmap = remember(dataUrl) {
        try {
            val encoded = dataUrl?.substringAfter("base64,") ?: ""
            if (encoded.isBlank()) null else {
                val bytes = Base64.decode(encoded, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }
        } catch (_: Exception) { null }
    }
    if (bitmap != null) {
        Image(bitmap = bitmap, contentDescription = "Φωτογραφία $name", modifier = Modifier.size(size.dp), contentScale = ContentScale.Crop)
    } else {
        Surface(modifier = Modifier.size(size.dp), shape = MaterialTheme.shapes.large, color = panelAlt) {
            Box(contentAlignment = androidx.compose.ui.Alignment.Center) {
                Text(name.trim().firstOrNull()?.uppercase() ?: "?", color = accent, fontWeight = FontWeight.Bold, fontSize = (size / 2).sp)
            }
        }
    }
}

private val bikeMutedSafe = Color(0xFFB3BBB6)
