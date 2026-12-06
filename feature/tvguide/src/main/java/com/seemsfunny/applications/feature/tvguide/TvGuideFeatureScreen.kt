package com.seemsfunny.applications.feature.tvguide

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Xml
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val TV_PREFS = "seemsfunny.tvguide.native"
private const val TV_CACHE = "schedule"
private const val SCHEDULE_URL = "https://raw.githubusercontent.com/seemsfunny21/tvguide/main/data/schedule.json"
private const val MOVIES_URL = "https://raw.githubusercontent.com/seemsfunny21/tvguide/main/data/movies.json"
private val EPG_SOURCES = listOf(
    "https://ext.greektv.app/epg/epg.xml",
    "https://iptv-epg.org/files/epg-gr.xml",
    "https://www.open-epg.com/files/greece.xml"
)
private val tvPanel = Color(0xFF132F50)
private val tvBackground=Brush.linearGradient(listOf(Color(0xFF04101D),Color(0xFF081629),Color(0xFF071426)))
private val tvAccent = Color(0xFF34A0FF)
private val tvMuted = Color(0xFFAEC6E6)
private val tvZone: TimeZone get() = TimeZone.getTimeZone("Europe/Athens")

private data class TvProgram(
    val channel: String,
    val start: Long,
    val stop: Long,
    val title: String,
    val categories: List<String> = emptyList(),
    val year: String = "",
    val description: String = ""
)

private data class TvSchedule(
    val channels: Map<String, String>,
    val rows: List<TvProgram>,
    val updatedAt: Long,
    val source: String
)

private data class TvMovie(val id: Int, val rating: Double, val votes: Int, val trailer: String?)

private fun tvDateKey(timestamp: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { timeZone = tvZone }.format(Date(timestamp))

private fun tvClock(timestamp: Long): String =
    SimpleDateFormat("HH:mm", Locale.ROOT).apply { timeZone = tvZone }.format(Date(timestamp))

private fun tvDateLabel(key: String): String = try {
    val date = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).parse(key) ?: Date()
    SimpleDateFormat("EEE d MMM", Locale.forLanguageTag("el-GR")).apply { timeZone = tvZone }.format(date)
} catch (_: Exception) { key }

private fun shiftTvDate(key: String, delta: Int): String {
    val calendar = Calendar.getInstance(tvZone, Locale.ROOT)
    val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { timeZone = tvZone }.parse(key)
    calendar.time = parsed ?: Date()
    calendar.add(Calendar.DAY_OF_MONTH, delta)
    return tvDateKey(calendar.timeInMillis)
}

private fun cleanTvTitle(value: String): String =
    value.replace(Regex("^\\s*\\[(?:K|Κ)[^]]*]\\s*", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s*[-–—]\\s*(?:Ελληνική|Ξένη)\\s+Ταινία\\s*$", RegexOption.IGNORE_CASE), "")
        .trim()

private fun httpText(url: String, timeout: Int = 12000): String {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = timeout
        readTimeout = timeout
        requestMethod = "GET"
        instanceFollowRedirects = true
        setRequestProperty("Accept", "application/json, application/xml, text/xml, */*")
        setRequestProperty("User-Agent", "SeemsFunny-Android-TVGuide")
    }
    try {
        val code = connection.responseCode
        val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        check(code in 200..299) { "HTTP $code" }
        return body
    } finally { connection.disconnect() }
}

private fun parseTvScheduleJson(raw: String, source: String): TvSchedule {
    val root = JSONObject(raw)
    val channelsObject = root.getJSONObject("channels")
    val channels = channelsObject.keys().asSequence().associateWith { channelsObject.getString(it) }
    val rowsJson = root.getJSONArray("rows")
    val rows = (0 until rowsJson.length()).mapNotNull { i ->
        val item = rowsJson.optJSONObject(i) ?: return@mapNotNull null
        val channel = item.optString("ch")
        val start = item.optLong("start", 0L)
        val stop = item.optLong("stop", 0L)
        val title = item.optString("title")
        if (channel !in channels || start <= 0L || stop <= start || title.isBlank()) return@mapNotNull null
        val categoriesJson = item.optJSONArray("categories") ?: JSONArray()
        TvProgram(
            channel, start, stop, title,
            (0 until categoriesJson.length()).map { categoriesJson.optString(it) },
            item.optString("year"), item.optString("desc")
        )
    }.sortedBy { it.start }
    require(rows.isNotEmpty()) { "Κενό πρόγραμμα" }
    return TvSchedule(channels, rows, root.optLong("at", 0L), root.optString("source", source))
}

private fun validTvSchedule(schedule: TvSchedule, now: Long): Boolean {
    if (schedule.updatedAt <= 0L || schedule.updatedAt > now + 5 * 60_000L || now - schedule.updatedAt > 24 * 60 * 60_000L) return false
    val activeChannels = schedule.rows.filter { it.start <= now && now < it.stop }.map { it.channel }.distinct().size
    return activeChannels >= 4
}

private fun parseXmlTvTime(raw: String): Long {
    val value = raw.trim()
    val normalized = if (value.endsWith("Z", true)) value.dropLast(1) + " +0000" else value
    val parser = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US).apply { isLenient = false }
    return parser.parse(normalized)?.time ?: 0L
}

private fun parseXmlTv(raw: String, source: String): TvSchedule {
    val parser = Xml.newPullParser()
    parser.setInput(StringReader(raw))
    val channels = linkedMapOf<String, String>()
    val rows = mutableListOf<TvProgram>()
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
        if (event == XmlPullParser.START_TAG && parser.name == "channel") {
            val id = parser.getAttributeValue(null, "id").orEmpty()
            var display = id
            var nested = parser.next()
            while (nested != XmlPullParser.END_TAG || parser.name != "channel") {
                if (nested == XmlPullParser.START_TAG && parser.name == "display-name") display = parser.nextText().trim().ifBlank { id }
                nested = parser.next()
                if (nested == XmlPullParser.END_DOCUMENT) break
            }
            if (id.isNotBlank()) channels[id] = display
        } else if (event == XmlPullParser.START_TAG && parser.name == "programme") {
            val channel = parser.getAttributeValue(null, "channel").orEmpty()
            val start = parseXmlTvTime(parser.getAttributeValue(null, "start").orEmpty())
            val stop = parseXmlTvTime(parser.getAttributeValue(null, "stop").orEmpty())
            var title = ""
            var description = ""
            var year = ""
            val categories = mutableListOf<String>()
            var nested = parser.next()
            while (nested != XmlPullParser.END_TAG || parser.name != "programme") {
                if (nested == XmlPullParser.START_TAG) {
                    when (parser.name) {
                        "title" -> title = parser.nextText().trim()
                        "desc" -> description = parser.nextText().trim()
                        "category" -> categories.add(parser.nextText().trim())
                        "date" -> year = Regex("^(19\\d{2}|20\\d{2})").find(parser.nextText().trim())?.value.orEmpty()
                    }
                }
                nested = parser.next()
                if (nested == XmlPullParser.END_DOCUMENT) break
            }
            if (channel.isNotBlank() && title.isNotBlank() && start > 0L && stop > start) {
                rows.add(TvProgram(channel, start, stop, title, categories, year, description))
            }
        }
        event = parser.next()
    }
    require(channels.isNotEmpty() && rows.isNotEmpty()) { "Δεν βρέθηκαν εκπομπές XMLTV" }
    return TvSchedule(channels, rows.sortedBy { it.start }, System.currentTimeMillis(), source)
}

private fun scheduleToJson(schedule: TvSchedule): String = JSONObject().apply {
    put("source", schedule.source)
    put("at", schedule.updatedAt)
    put("channels", JSONObject(schedule.channels))
    put("rows", JSONArray().apply {
        schedule.rows.forEach { row ->
            put(JSONObject().apply {
                put("ch", row.channel); put("start", row.start); put("stop", row.stop)
                put("title", row.title); put("year", row.year); put("desc", row.description)
                put("categories", JSONArray(row.categories))
            })
        }
    })
}.toString()

private fun readTvCache(context: Context): TvSchedule? {
    return try {
        val raw = context.getSharedPreferences(TV_PREFS, Context.MODE_PRIVATE).getString(TV_CACHE, null) ?: return null
        parseTvScheduleJson(raw, "Αποθηκευμένο πρόγραμμα")
    } catch (_: Exception) { null }
}

private fun writeTvCache(context: Context, schedule: TvSchedule) {
    context.getSharedPreferences(TV_PREFS, Context.MODE_PRIVATE).edit().putString(TV_CACHE, scheduleToJson(schedule)).apply()
}

private suspend fun fetchTvSchedule(context: Context): Pair<TvSchedule?, String> = withContext(Dispatchers.IO) {
    val errors = mutableListOf<String>()
    try {
        val snapshot = parseTvScheduleJson(httpText(SCHEDULE_URL, 9000), "Greek TV EPG")
        if (validTvSchedule(snapshot, System.currentTimeMillis())) {
            writeTvCache(context, snapshot)
            return@withContext snapshot to "Ενημερωμένο EPG"
        }
        errors.add("Το αποθηκευμένο EPG δεν είναι πρόσφατο")
    } catch (e: Exception) { errors.add(e.message ?: "JSON EPG") }

    for (source in EPG_SOURCES) {
        try {
            val parsed = parseXmlTv(httpText(source, 15000), source)
            val now = System.currentTimeMillis()
            val active = parsed.rows.filter { it.start <= now && now < it.stop }.map { it.channel }.distinct().size
            if (active >= 4) {
                writeTvCache(context, parsed)
                return@withContext parsed to "Ζωντανή ενημέρωση XMLTV"
            }
            errors.add("Χωρίς επαρκές τρέχον πρόγραμμα")
        } catch (e: Exception) { errors.add(e.message ?: "Αποτυχία XMLTV") }
    }
    null to errors.firstOrNull().orEmpty()
}

private suspend fun fetchTvMovies(): Map<String, TvMovie> = withContext(Dispatchers.IO) {
    try {
        val root = JSONObject(httpText(MOVIES_URL, 8000))
        val at = root.optLong("at", 0L)
        val now = System.currentTimeMillis()
        if (at <= 0L || at > now + 5 * 60_000L || now - at > 7 * 24 * 60 * 60_000L) return@withContext emptyMap()
        val movies = root.optJSONObject("movies") ?: return@withContext emptyMap()
        movies.keys().asSequence().mapNotNull { key ->
            val item = movies.optJSONObject(key) ?: return@mapNotNull null
            val id = item.optInt("id")
            val rating = item.optDouble("vote_average", Double.NaN)
            val votes = item.optInt("vote_count")
            if (id <= 0 || !rating.isFinite() || rating !in 0.0..10.0 || votes < 0) null
            else key to TvMovie(id, rating, votes, item.optString("trailer").takeIf { it.matches(Regex("^[A-Za-z0-9_-]{11}$")) })
        }.toMap()
    } catch (_: Exception) { emptyMap() }
}

private fun isExplicitTvMovie(program: TvProgram): Boolean =
    program.categories.any { Regex("ταινία|ταινίες|κινηματογρ|\\bmovies?\\b|\\bfilms?\\b", RegexOption.IGNORE_CASE).containsMatchIn(it) } ||
        Regex("\\b(?:Ελληνική|Ξένη)\\s+Ταινία", RegexOption.IGNORE_CASE).containsMatchIn(program.title) ||
        Regex("ταινία\\s*$", RegexOption.IGNORE_CASE).containsMatchIn(program.title)

private fun isTvMovieCandidate(program: TvProgram): Boolean =
    isExplicitTvMovie(program) ||
        ((program.stop - program.start) >= 75 * 60_000L &&
            Regex("\\([A-Za-z][^()]+\\)\\s*$").containsMatchIn(cleanTvTitle(program.title)))

private fun isTvMovie(program: TvProgram): Boolean =
    program.categories.any { it.contains("ταιν", true) || it.contains("movie", true) || it.contains("film", true) } ||
        Regex("(?:Ελληνική|Ξένη)\\s+Ταινία", RegexOption.IGNORE_CASE).containsMatchIn(program.title) ||
        Regex("\\([A-Za-z][^()]+\\)\\s*$").containsMatchIn(cleanTvTitle(program.title)) && program.stop - program.start >= 75 * 60_000L

private fun openTvLink(context: Context, url: String) {
    try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) { }
}


@Composable
private fun TvGuideHero() {
    BoxWithConstraints(
        Modifier.fillMaxWidth().aspectRatio(3f)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF08182D), Color(0xFF174A7F))))
            .border(1.dp, Color(0x4D62BAFF), RoundedCornerShape(18.dp))
    ) {
        val w = maxWidth
        Canvas(Modifier.fillMaxSize()) {
            val sx = size.width / 900f
            val sy = size.height / 300f
            val grid = Color(0x1780BFFF)
            for (x in 0..900 step 30) drawLine(grid, androidx.compose.ui.geometry.Offset(x*sx,0f), androidx.compose.ui.geometry.Offset(x*sx,size.height),1f)
            for (y in 0..300 step 30) drawLine(grid, androidx.compose.ui.geometry.Offset(0f,y*sy), androidx.compose.ui.geometry.Offset(size.width,y*sy),1f)
            drawOval(Color(0x5558B6FF), topLeft=androidx.compose.ui.geometry.Offset(429*sx,-5*sy), size=androidx.compose.ui.geometry.Size(520*sx,310*sy))
            val rays = androidx.compose.ui.graphics.Path().apply {
                moveTo(390*sx,250*sy); lineTo(900*sx,95*sy)
                moveTo(430*sx,290*sy); lineTo(900*sx,154*sy)
                moveTo(450*sx,15*sy); lineTo(900*sx,190*sy)
            }
            drawPath(rays, Color(0x2E439AFF), style=Stroke(2*sy))
            drawRoundRect(Color(0x4062BAFF), topLeft=androidx.compose.ui.geometry.Offset(580*sx,51*sy), size=androidx.compose.ui.geometry.Size(248*sx,168*sy), cornerRadius=androidx.compose.ui.geometry.CornerRadius(20*sy,20*sy), style=Stroke(12*sy))
            drawRoundRect(Color(0xFF0A1B32), topLeft=androidx.compose.ui.geometry.Offset(580*sx,51*sy), size=androidx.compose.ui.geometry.Size(248*sx,168*sy), cornerRadius=androidx.compose.ui.geometry.CornerRadius(20*sy,20*sy))
            drawRoundRect(Color(0xFF79C7FF), topLeft=androidx.compose.ui.geometry.Offset(580*sx,51*sy), size=androidx.compose.ui.geometry.Size(248*sx,168*sy), cornerRadius=androidx.compose.ui.geometry.CornerRadius(20*sy,20*sy), style=Stroke(3*sy))
            drawRoundRect(Color(0xFF12335C), topLeft=androidx.compose.ui.geometry.Offset(592*sx,63*sy), size=androidx.compose.ui.geometry.Size(224*sx,144*sy), cornerRadius=androidx.compose.ui.geometry.CornerRadius(12*sy,12*sy))
            drawRoundRect(Color(0xFF3A7FBF), topLeft=androidx.compose.ui.geometry.Offset(592*sx,63*sy), size=androidx.compose.ui.geometry.Size(224*sx,144*sy), cornerRadius=androidx.compose.ui.geometry.CornerRadius(12*sy,12*sy), style=Stroke(1*sy))
            val play = androidx.compose.ui.graphics.Path().apply { moveTo(673*sx,113*sy); lineTo(673*sx,161*sy); lineTo(718*sx,137*sy); close() }
            drawCircle(Color(0x9968BFFF), radius=42*sy, center=androidx.compose.ui.geometry.Offset(695*sx,137*sy), style=Stroke(2*sy))
            drawPath(play, Color(0xFF75C9FF))
            drawPath(play, Color(0xFFBDE5FF), style=Stroke(2*sy))
            drawLine(Color(0xFF75BAFF), androidx.compose.ui.geometry.Offset(695*sx,219*sy), androidx.compose.ui.geometry.Offset(695*sx,239*sy), 5*sy)
            drawLine(Color(0xFF75BAFF), androidx.compose.ui.geometry.Offset(662*sx,240*sy), androidx.compose.ui.geometry.Offset(728*sx,240*sy), 5*sy)
            drawRoundRect(Color(0xFF4E9FEA), topLeft=androidx.compose.ui.geometry.Offset(735*sx,85*sy), size=androidx.compose.ui.geometry.Size(65*sx,5*sy), cornerRadius=androidx.compose.ui.geometry.CornerRadius(2.5f*sy,2.5f*sy))
            drawRoundRect(Color(0x734E9FEA), topLeft=androidx.compose.ui.geometry.Offset(735*sx,99*sy), size=androidx.compose.ui.geometry.Size(43*sx,5*sy), cornerRadius=androidx.compose.ui.geometry.CornerRadius(2.5f*sy,2.5f*sy))
            drawCircle(Color(0xFF86CBFF),3*sy,androidx.compose.ui.geometry.Offset(540*sx,66*sy))
            drawCircle(Color(0xFF86CBFF),4*sy,androidx.compose.ui.geometry.Offset(851*sx,58*sy))
            drawCircle(Color(0xFF86CBFF),3*sy,androidx.compose.ui.geometry.Offset(850*sx,239*sy))
            drawCircle(Color(0xFF86CBFF),2*sy,androidx.compose.ui.geometry.Offset(529*sx,224*sy))
        }
        Column(
            Modifier.align(Alignment.CenterStart).padding(start = 16.dp, end = w*0.52f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Πρόγραμμα τηλεόρασης", color = Color(0xFFF6FBFF), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Τηλεοπτικό πρόγραμμα · Ταινίες", color = Color(0xFFB8D9F5), fontSize = 11.sp)
        }
    }
}

@Composable
fun TvGuideFeatureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var schedule by remember { mutableStateOf<TvSchedule?>(null) }
    var movies by remember { mutableStateOf<Map<String, TvMovie>>(emptyMap()) }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Φόρτωση τηλεοπτικού προγράμματος…") }
    var refreshKey by remember { mutableStateOf(0) }
    var selectedDate by remember { mutableStateOf(tvDateKey(System.currentTimeMillis())) }
    var expandedChannels by remember { mutableStateOf(setOf<String>()) }
    var clockNow by remember { mutableStateOf(System.currentTimeMillis()) }
    var lastAutomaticRefresh by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            val previousDay = tvDateKey(clockNow)
            clockNow = System.currentTimeMillis()
            val currentDay = tvDateKey(clockNow)
            if (selectedDate == previousDay && currentDay != previousDay) {
                selectedDate = currentDay
                expandedChannels = emptySet()
            }
            if (clockNow - lastAutomaticRefresh >= 15 * 60_000L) {
                lastAutomaticRefresh = clockNow
                refreshKey++
            }
        }
    }

    LaunchedEffect(Unit) {
        val cached = readTvCache(context)
        if (cached != null) {
            schedule = cached
            status = "Εμφανίζεται αποθηκευμένο πρόγραμμα · ενημέρωση…"
        }
    }
    LaunchedEffect(refreshKey) {
        loading = true
        val (fresh, message) = fetchTvSchedule(context)
        if (fresh != null) {
            schedule = fresh
            status = message + " · " + SimpleDateFormat("d/M HH:mm", Locale.forLanguageTag("el-GR")).apply { timeZone = tvZone }.format(Date(fresh.updatedAt))
        } else if (schedule == null) {
            schedule = readTvCache(context)
            status = if (schedule != null) "Χωρίς σύνδεση · εμφανίζεται αποθηκευμένο πρόγραμμα" else "Δεν ήταν δυνατή η λήψη τηλεοπτικού προγράμματος: $message"
        } else {
            status = "Προσωρινά χωρίς νέα ενημέρωση · εμφανίζεται αποθηκευμένο πρόγραμμα"
        }
        movies = fetchTvMovies()
        loading = false
    }

    val now = System.currentTimeMillis()
    val today = selectedDate == tvDateKey(now)
    val dayRows = schedule?.rows.orEmpty().filter { tvDateKey(it.start) == selectedDate || tvDateKey(it.stop - 1) == selectedDate }
    val channelIds = dayRows.map { it.channel }.distinct().sortedBy { schedule?.channels?.get(it).orEmpty() }
    val filmRows = dayRows.filter(::isTvMovieCandidate).sortedByDescending { movies[it.title + "|" + it.year]?.rating ?: 0.0 }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(tvBackground).padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            NativeBackButton(onClick = onBack)
            TvGuideHero()
        }
        item {
            NativeCard() {
                Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        OutlinedButton(onClick = { selectedDate = shiftTvDate(selectedDate, -1); expandedChannels = emptySet() }) { Text("‹") }
                        TextButton(onClick = {
                            val calendar = Calendar.getInstance(tvZone)
                            DatePickerDialog(context, { _, year, month, day ->
                                val chosen = Calendar.getInstance(tvZone).apply { set(year, month, day, 12, 0, 0) }
                                selectedDate = tvDateKey(chosen.timeInMillis)
                                expandedChannels = emptySet()
                            }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
                        }) { Text(tvDateLabel(selectedDate), color = Color.White) }
                        OutlinedButton(onClick = { selectedDate = shiftTvDate(selectedDate, 1); expandedChannels = emptySet() }) { Text("›") }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { selectedDate = tvDateKey(System.currentTimeMillis()); expandedChannels = emptySet() }, modifier = Modifier.weight(1f)) { Text("Σήμερα") }
                        Button(onClick = { refreshKey++ }, enabled = !loading, modifier = Modifier.weight(1f)) { Text(if (loading) "Ενημέρωση…" else "Ανανέωση") }
                    }
                    Text(status, color = tvMuted, fontSize = 11.sp)
                }
            }
        }
        if (schedule == null && loading) item { NativeCard() { Text("Λήψη προγράμματος…", color = tvMuted, modifier = Modifier.padding(16.dp)) } }
        if (schedule == null && !loading) item { NativeCard() { Text(status, color = tvMuted, modifier = Modifier.padding(16.dp)) } }
        if (dayRows.isEmpty() && schedule != null) item { NativeCard() { Text("Δεν υπάρχουν στοιχεία για αυτή την ημερομηνία.", color = tvMuted, modifier = Modifier.padding(16.dp)) } }
        items(channelIds, key = { it }) { id ->
            val programs = dayRows.filter { it.channel == id }.sortedBy { it.start }
            val live = if (today) programs.firstOrNull { it.start <= now && now < it.stop } else null
            val next = if (today) programs.firstOrNull { it.start > now } else null
            val expanded = id in expandedChannels
            NativeCard() {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(schedule?.channels?.get(id) ?: id, color = Color.White, style = MaterialTheme.typography.titleMedium)
                        if (live != null) {
                            val minutes = ((live.stop - now).coerceAtLeast(0L) / 60_000L).toInt()
                            Text("● ${if (minutes >= 60) "${minutes / 60}ω ${minutes % 60}λ" else "${minutes}λ"} ακόμη", color = tvAccent, fontSize = 10.sp)
                        }
                    }
                    if (today) {
                        Text(live?.let { cleanTvTitle(it.title) } ?: "Δεν υπάρχει εκπομπή τώρα", color = Color.White, style = MaterialTheme.typography.titleLarge)
                        if (live != null) {
                            Text("${tvClock(live.start)} – ${tvClock(live.stop)}", color = tvMuted, fontSize = 12.sp)
                            LinearProgressIndicator(progress = ((now - live.start).toFloat() / (live.stop - live.start).toFloat()).coerceIn(0f, 1f), modifier = Modifier.fillMaxWidth())
                        }
                        Text("ΕΠΟΜΕΝΟ · ${next?.let { tvClock(it.start) } ?: "—"}", color = tvAccent, fontSize = 10.sp)
                        Text(next?.let { cleanTvTitle(it.title) } ?: "—", color = tvMuted)
                    } else {
                        Text("${programs.size} εκπομπές", color = tvMuted, fontSize = 12.sp)
                    }
                    TextButton(onClick = {
                        expandedChannels = if (expanded) expandedChannels - id else expandedChannels + id
                    }) { Text(if (expanded) "Απόκρυψη προγράμματος" else "Πλήρες πρόγραμμα") }
                    if (expanded) {
                        programs.forEach { program ->
                            Column(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${tvClock(program.start)} – ${tvClock(program.stop)} · ${cleanTvTitle(program.title)}", color = if (program.start <= now && now < program.stop && today) tvAccent else Color.White, fontSize = 12.sp)
                                if (program.description.isNotBlank()) Text(program.description.take(220), color = tvMuted, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }
        if (filmRows.isNotEmpty()) {
            item { Text("Αξίζει να δεις", color = Color.White, style = MaterialTheme.typography.titleLarge) }
            items(filmRows, key = { "movie-${it.channel}-${it.start}" }) { program ->
                val meta = movies[program.title + "|" + program.year]
                NativeCard() {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (!isExplicitTvMovie(program)) Text("Πιθανή ταινία", color = tvMuted, fontSize = 10.sp)
                        Text(cleanTvTitle(program.title), color = Color.White, style = MaterialTheme.typography.titleMedium)
                        Text("${schedule?.channels?.get(program.channel) ?: program.channel} · ${tvClock(program.start)}–${tvClock(program.stop)}", color = tvMuted, fontSize = 11.sp)
                        if (meta != null) {
                            Text("★ ${"%.1f".format(Locale.US, meta.rating)}/10 · ${meta.votes} ψήφοι TMDB", color = tvAccent)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { openTvLink(context, "https://www.themoviedb.org/movie/${meta.id}") }) { Text("TMDB") }
                                if (meta.trailer != null) Button(onClick = { openTvLink(context, "https://www.youtube.com/watch?v=${meta.trailer}") }) { Text("Trailer") }
                            }
                        } else {
                            TextButton(onClick = { openTvLink(context, "https://www.themoviedb.org/search?query=${Uri.encode(cleanTvTitle(program.title))}") }) { Text("Αναζήτηση στο TMDB") }
                        }
                    }
                }
            }
        }
        item { Text("© 2026 seemsfunny", color = tvMuted, fontSize = 10.sp, modifier = Modifier.fillMaxWidth()) }
    }
}
