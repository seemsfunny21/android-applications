package com.seemsfunny.applications.feature.voltes

import android.content.Context
import org.json.JSONObject
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun VoltesGameAdminExtras(context: Context, onNotice: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var reward by remember { mutableStateOf("1") }
    var pace by remember { mutableStateOf("1") }
    var plan by remember { mutableStateOf<JSONObject?>(null) }
    var season by remember { mutableStateOf<JSONObject?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirmEconomy by remember { mutableStateOf(false) }
    var confirmSeason by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        busy = true
        try { season = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "season_state", admin = true) } }
        catch (e: Exception) { error = e.message ?: "Δεν φορτώθηκαν οι σεζόν." }
        finally { busy = false }
    }

    GameCard {
        Text("Οδηγός οικονομίας", color = gameWhite)
        Text("Προεπισκόπηση αλλαγών στις ανταμοιβές και στις τιμές.", color = gameMuted, fontSize = 12.sp)
        Text("Πολλαπλασιαστής ανταμοιβών", color = gameMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf("0.5", "0.75", "1", "1.25", "1.5", "2", "3").forEach { v ->
                FilterChip(selected = reward == v, onClick = { reward = v; plan = null }, label = { Text("×" + v) })
            }
        }
        Text("Ρυθμός απόκτησης αντικειμένων", color = gameMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf("1", "1.25", "1.5", "2", "3").forEach { v ->
                FilterChip(selected = pace == v, onClick = { pace = v; plan = null }, label = { Text("×" + v) })
            }
        }
        Button(enabled = !busy, onClick = {
            scope.launch {
                busy = true
                try {
                    plan = withContext(Dispatchers.IO) {
                        VoltesRepository.gameAction(context, "economy_plan",
                            JSONObject().put("reward", reward.toDouble()).put("pace", pace.toDouble()), admin = true)
                    }
                    onNotice("Η προεπισκόπηση οικονομίας είναι έτοιμη.")
                } catch (e: Exception) { onNotice(e.message ?: "Δεν δημιουργήθηκε προεπισκόπηση.") }
                finally { busy = false }
            }
        }) { Text("Προεπισκόπηση αλλαγών") }
        plan?.let { p ->
            Text("Σύνολο τιμών: " + p.optString("old_total") + " → " + p.optString("new_total"), color = gameWhite)
            Text("Αντικείμενα και δώρα: " + p.optInt("item_count"), color = gameMuted)
            Text("Τα υπάρχοντα υπόλοιπα και αποκτήματα διατηρούνται.", color = gameMuted, fontSize = 11.sp)
            Button(enabled = !busy && p.optString("fingerprint").matches(Regex("^[a-f0-9]{32}$")), onClick = { confirmEconomy = true }) { Text("Εφαρμογή πλάνου") }
        }
    }

    GameCard {
        Text("Διαχείριση σεζόν", color = gameWhite)
        val current = season?.optJSONObject("current")
        if (current == null) {
            Text(error.ifBlank { "Φόρτωση στοιχείων σεζόν…" }, color = gameMuted)
            TextButton(enabled = !busy, onClick = {
                scope.launch {
                    busy = true
                    try { season = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "season_state", admin = true) }; error = "" }
                    catch (e: Exception) { error = e.message ?: "Αποτυχία φόρτωσης." }
                    finally { busy = false }
                }
            }) { Text("Ανανέωση") }
        } else {
            Text("Ενεργή σεζόν " + current.optInt("season_no"), color = gameAccent)
            Text("Έναρξη: " + current.optString("started_on"), color = gameMuted)
            val pending = season?.optString("pending_old").orEmpty().takeUnless { it == "null" }.orEmpty()
            if (pending.isNotBlank()) Text("Εκκρεμεί παλαιότερη σεζόν: " + pending, color = gameMuted)
            Button(enabled = !busy && pending.isBlank(), onClick = { confirmSeason = true }) { Text("Έναρξη επόμενης σεζόν") }
        }
        Text("Το συνολικό ιστορικό, τα XP, τα νομίσματα και τα αποκτήματα διατηρούνται.", color = gameMuted, fontSize = 11.sp)
    }

    if (confirmEconomy) AlertDialog(
        onDismissRequest = { confirmEconomy = false },
        title = { Text("Εφαρμογή οικονομικού πλάνου") },
        text = { Text("Θα αλλάξουν οι μελλοντικές ανταμοιβές και οι τιμές. Τα υπάρχοντα νομίσματα και αποκτήματα δεν επηρεάζονται.") },
        confirmButton = { TextButton(enabled = !busy, onClick = {
            val p = plan ?: return@TextButton
            confirmEconomy = false
            scope.launch {
                busy = true
                try {
                    withContext(Dispatchers.IO) {
                        VoltesRepository.gameAction(context, "economy_apply",
                            JSONObject().put("reward", p.optDouble("reward", reward.toDouble()))
                                .put("pace", p.optDouble("pace", pace.toDouble()))
                                .put("expected", p.optString("fingerprint")), admin = true)
                    }
                    plan = null
                    onNotice("Το πλάνο οικονομίας εφαρμόστηκε.")
                } catch (e: Exception) { onNotice(e.message ?: "Η εφαρμογή απέτυχε.") }
                finally { busy = false }
            }
        }) { Text("Εφαρμογή") } },
        dismissButton = { TextButton(onClick = { confirmEconomy = false }) { Text("Ακύρωση") } }
    )

    if (confirmSeason) AlertDialog(
        onDismissRequest = { confirmSeason = false },
        title = { Text("Έναρξη νέας σεζόν") },
        text = { Text("Να κλείσει η τρέχουσα σεζόν; Τα XP, τα νομίσματα, τα αποκτήματα και το συνολικό ιστορικό διατηρούνται.") },
        confirmButton = { TextButton(enabled = !busy, onClick = {
            val expected = season?.optJSONObject("current")?.optInt("season_no") ?: return@TextButton
            confirmSeason = false
            scope.launch {
                busy = true
                try {
                    withContext(Dispatchers.IO) {
                        VoltesRepository.gameAction(context, "season_start", JSONObject().put("expected", expected), admin = true)
                    }
                    season = withContext(Dispatchers.IO) { VoltesRepository.gameAction(context, "season_state", admin = true) }
                    onNotice("Η νέα σεζόν ξεκίνησε.")
                } catch (e: Exception) { onNotice(e.message ?: "Η νέα σεζόν δεν ξεκίνησε.") }
                finally { busy = false }
            }
        }) { Text("Έναρξη") } },
        dismissButton = { TextButton(onClick = { confirmSeason = false }) { Text("Ακύρωση") } }
    )
}
