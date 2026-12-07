package com.seemsfunny.applications.feature.weather

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val WEATHER_URL = "https://api.open-meteo.com/v1/forecast?latitude=39.667&longitude=20.850&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,weather_code,wind_speed_10m,wind_direction_10m&hourly=temperature_2m,precipitation_probability,weather_code&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset&timezone=Europe%2FAthens&forecast_days=5"
private val weatherPanel = Color(0xFF0E2945)
private val weatherBackground=Brush.radialGradient(listOf(Color(0xFF133B69),Color(0xFF061321)))
private val weatherAccent = Color(0xFF8DCAFA)
private val weatherMuted = Color(0xFFC1DBEE)

private data class HourForecast(val time: String, val temperature: Int, val rain: Int)
private data class DayForecast(val date: String, val condition: String, val high: Int, val low: Int, val sunrise: String, val sunset: String)
private data class WeatherSnapshot(
    val temperature: Int, val feelsLike: Int, val humidity: Int, val wind: Int,
    val direction: Int, val rain: Double, val condition: String,
    val hours: List<HourForecast>, val days: List<DayForecast>, val updated: String
)

private fun weatherCondition(code: Int): String = when (code) {
    0 -> "Αίθριος"
    1 -> "Κυρίως αίθριος"
    2 -> "Λίγες νεφώσεις"
    3 -> "Συννεφιά"
    45, 48 -> "Ομίχλη"
    51, 53, 55 -> "Ψιχάλα"
    56, 57 -> "Παγωμένη ψιχάλα"
    61, 63, 65 -> "Βροχή"
    66, 67 -> "Παγωμένη βροχή"
    71, 73, 75, 77 -> "Χιόνι"
    80, 81, 82 -> "Μπόρες"
    85, 86 -> "Χιονοπτώσεις"
    95, 96, 99 -> "Καταιγίδα"
    else -> "Άγνωστες συνθήκες"
}

private fun fetchWeather(): WeatherSnapshot {
    val connection = (URL(WEATHER_URL).openConnection() as HttpURLConnection).apply {
        connectTimeout = 12000
        readTimeout = 15000
        requestMethod = "GET"
        setRequestProperty("Accept", "application/json")
        setRequestProperty("User-Agent", "SeemsFunny-Android")
    }
    try {
        val code = connection.responseCode
        val raw = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        check(code in 200..299) { "Η πρόγνωση δεν είναι διαθέσιμη ($code)." }
        val root = JSONObject(raw)
        val current = root.getJSONObject("current")
        val hourly = root.getJSONObject("hourly")
        val daily = root.getJSONObject("daily")
        val times = hourly.getJSONArray("time")
        val now = current.optString("time")
        val start = (0 until times.length()).firstOrNull { times.optString(it) >= now } ?: 0
        val hours = (start until minOf(start + 12, times.length())).map { i ->
            HourForecast(
                times.getString(i).substringAfter("T"),
                hourly.getJSONArray("temperature_2m").optDouble(i).toInt(),
                hourly.getJSONArray("precipitation_probability").optInt(i)
            )
        }
        val dates = daily.getJSONArray("time")
        val days = (0 until dates.length()).map { i ->
            val date = LocalDate.parse(dates.getString(i))
            DayForecast(
                date.format(DateTimeFormatter.ofPattern("EEE d/M", Locale.forLanguageTag("el-GR"))),
                weatherCondition(daily.getJSONArray("weather_code").optInt(i)),
                daily.getJSONArray("temperature_2m_max").optDouble(i).toInt(),
                daily.getJSONArray("temperature_2m_min").optDouble(i).toInt(),
                daily.getJSONArray("sunrise").optString(i).substringAfter("T"),
                daily.getJSONArray("sunset").optString(i).substringAfter("T")
            )
        }
        return WeatherSnapshot(
            current.optDouble("temperature_2m").toInt(),
            current.optDouble("apparent_temperature").toInt(),
            current.optInt("relative_humidity_2m"),
            current.optDouble("wind_speed_10m").toInt(),
            current.optInt("wind_direction_10m"),
            current.optDouble("precipitation"),
            weatherCondition(current.optInt("weather_code")),
            hours, days, now.replace("T", " ")
        )
    } finally {
        connection.disconnect()
    }
}


private fun weatherSymbol(condition: String): String = when {
    condition.contains("βρο", ignoreCase = true) || condition.contains("καταιγ", ignoreCase = true) -> "🌧️"
    condition.contains("χιόν", ignoreCase = true) -> "🌨️"
    condition.contains("σύννε", ignoreCase = true) || condition.contains("νεφ", ignoreCase = true) -> "☁️"
    condition.contains("καθα", ignoreCase = true) || condition.contains("ήλιο", ignoreCase = true) -> "☀️"
    else -> "⛅"
}

@Composable
private fun WeatherMetric(label: String, value: String, detail: String, modifier: Modifier = Modifier) {
    NativeCard(modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, color = weatherMuted, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
            Text(value, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(detail, color = weatherMuted, fontSize = 9.sp)
        }
    }
}

@Composable
private fun WeatherBanner() {
    BoxWithConstraints(
        Modifier.fillMaxWidth().aspectRatio(3f)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF071C38), Color(0xFF163E77), Color(0xFF06172E))))
            .border(1.dp, Color(0x477BC9FF), RoundedCornerShape(18.dp))
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val sx = size.width / 900f
            val sy = size.height / 300f
            drawPath(androidx.compose.ui.graphics.Path().apply {
                moveTo(0f,242*sy); quadraticTo(205*sx,198*sy,380*sx,234*sy); quadraticTo(650*sx,270*sy,900*sx,213*sy); lineTo(size.width,size.height); lineTo(0f,size.height); close()
            }, Color(0xA60A284A))
            listOf(
                Triple(105f,42f,2f),Triple(281f,33f,2.2f),Triple(522f,48f,1.5f),
                Triple(854f,60f,2f),Triple(810f,234f,2f)
            ).forEach { (x,y,r) -> drawCircle(Color(0xFF8EDBFF).copy(alpha=.5f),r*sy,androidx.compose.ui.geometry.Offset(x*sx,y*sy)) }
            drawOval(Color(0x5549B8FF),topLeft=androidx.compose.ui.geometry.Offset(526*sx,-28*sy),size=androidx.compose.ui.geometry.Size(400*sx,320*sy))
            drawCircle(Color(0x2E90DFFF),67*sy,androidx.compose.ui.geometry.Offset(742*sx,103*sy))
            drawCircle(Color(0xFFFFDD96),48*sy,androidx.compose.ui.geometry.Offset(742*sx,103*sy))
            drawCircle(Color(0x80FFF3C0),38*sy,androidx.compose.ui.geometry.Offset(728*sx,90*sy))
            val cloud=androidx.compose.ui.graphics.Path().apply {
                moveTo(585*sx,169*sy); cubicTo(567*sx,142*sy,516*sx,148*sy,504*sx,179*sy)
                cubicTo(475*sx,175*sy,454*sx,191*sy,454*sx,212*sy); cubicTo(454*sx,234*sy,474*sx,245*sy,500*sx,245*sy)
                lineTo(661*sx,245*sy); cubicTo(696*sx,245*sy,713*sx,229*sy,713*sx,206*sy)
                cubicTo(713*sx,183*sy,696*sx,169*sy,670*sx,170*sy); cubicTo(658*sx,139*sy,609*sx,129*sy,585*sx,169*sy); close()
            }
            drawPath(cloud,Color(0xDEC9EAFF))
            val mountain=androidx.compose.ui.graphics.Path().apply {
                moveTo(390*sx,225*sy); lineTo(476*sx,151*sy); lineTo(525*sx,194*sy); lineTo(590*sx,124*sy)
                lineTo(665*sx,206*sy); lineTo(720*sx,171*sy); lineTo(825*sx,237*sy); lineTo(390*sx,237*sy); close()
            }
            drawPath(mountain,Color(0xFF3F85BF))
            drawPath(androidx.compose.ui.graphics.Path().apply{moveTo(557*sx,158*sy);lineTo(590*sx,124*sy);lineTo(629*sx,178*sy);lineTo(590*sx,156*sy);lineTo(569*sx,172*sy);close()},Color(0xFFA1D4EF))
            drawPath(androidx.compose.ui.graphics.Path().apply{moveTo(375*sx,234*sy);quadraticTo(619*sx,222*sy,900*sx,237*sy);lineTo(900*sx,300*sy);lineTo(375*sx,300*sy);close()},Color(0x55398FC3))
            drawLine(Color(0x4A7ED9F5),androidx.compose.ui.geometry.Offset(542*sx,260*sy),androidx.compose.ui.geometry.Offset(720*sx,260*sy),3*sy)
            drawLine(Color(0x4A7ED9F5),androidx.compose.ui.geometry.Offset(608*sx,282*sy),androidx.compose.ui.geometry.Offset(852*sx,282*sy),3*sy)
        }
        Column(Modifier.align(Alignment.CenterStart).padding(start = 20.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("Καιρός", color = Color(0xFFF4FBFF), fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
            Text("Ιωάννινα · Πρόγνωση", color = Color(0xFFB8DEFF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Box(Modifier.padding(top = 4.dp).width(92.dp).height(2.dp).background(Color(0xFF61C1FF)))
        }
    }
}

@Composable
fun WeatherFeatureScreen(onBack: () -> Unit) {
    var snapshot by remember { mutableStateOf<WeatherSnapshot?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var refreshKey by remember { mutableStateOf(0) }

    LaunchedEffect(refreshKey) {
        loading = true
        error = ""
        try {
            snapshot = withContext(Dispatchers.IO) { fetchWeather() }
        } catch (e: Exception) {
            error = e.message ?: "Δεν ήταν δυνατή η λήψη της πρόγνωσης."
        } finally {
            loading = false
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(weatherBackground).padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            NativeBackButton(onClick = onBack)
            WeatherBanner()
        }
        if (loading && snapshot == null) item { CircularProgressIndicator() }
        if (error.isNotBlank()) item {
            NativeCard() {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(error, color = Color(0xFFFFC078))
                    Button(onClick = { refreshKey++ }) { Text("Νέα προσπάθεια") }
                }
            }
        }
        snapshot?.let { data ->
            item {
                NativeCard() {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("ΗΠΕΙΡΟΣ · ΕΛΛΑΔΑ", color = weatherMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text("Ιωάννινα", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                                Text("Πρόγνωση καιρού", color = weatherMuted, fontSize = 12.sp)
                            }
                            Text(weatherSymbol(data.condition), fontSize = 48.sp)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${data.temperature}°", color = Color.White, fontSize = 52.sp, fontWeight = FontWeight.ExtraBold)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(data.condition, color = weatherAccent, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text("Αίσθηση ${data.feelsLike}°", color = weatherMuted, fontSize = 12.sp)
                                val today = data.days.firstOrNull()
                                if (today != null) Text("Μέγιστη ${today.high}° · Ελάχιστη ${today.low}°", color = weatherMuted, fontSize = 11.sp)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("●", color = Color(0xFF3AE091), fontSize = 9.sp)
                            Text("Ενημερώθηκε ${data.updated}", color = weatherMuted, fontSize = 10.sp)
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WeatherMetric("Πιθανότητα βροχής", "${data.hours.firstOrNull()?.rain ?: 0}%", "Επόμενη ώρα", Modifier.weight(1f))
                    WeatherMetric("Άνεμος", "${data.wind}", "km/h", Modifier.weight(1f))
                    WeatherMetric("Υγρασία", "${data.humidity}%", "Τώρα", Modifier.weight(1f))
                }
            }
            item {
                Text("Επόμενες ώρες", color = Color.White, style = MaterialTheme.typography.titleLarge)
                NativeCard() {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        data.hours.forEach { hour ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(hour.time, color = weatherMuted)
                                Text("${hour.temperature}°", color = Color.White)
                                Text("Βροχή ${hour.rain}%", color = weatherAccent)
                            }
                        }
                    }
                }
            }
            item { Text("Πενθήμερη πρόγνωση", color = Color.White, style = MaterialTheme.typography.titleLarge) }
            items(data.days) { day ->
                NativeCard() {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(day.date, color = Color.White)
                            Text(day.condition, color = weatherMuted, fontSize = 12.sp)
                            Text("Ανατολή ${day.sunrise} · Δύση ${day.sunset}", color = weatherMuted, fontSize = 11.sp)
                        }
                        Text("${day.high}° / ${day.low}°", color = weatherAccent, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            item {
                Text("Ενημέρωση: ${data.updated}", color = weatherMuted, fontSize = 11.sp)
                Button(onClick = { refreshKey++ }, enabled = !loading) { Text(if (loading) "Ανανέωση…" else "Ανανέωση") }
            }
        }
    }
}
