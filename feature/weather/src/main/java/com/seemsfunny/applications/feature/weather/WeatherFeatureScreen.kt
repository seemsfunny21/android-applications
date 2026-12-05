package com.seemsfunny.applications.feature.weather

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
private val weatherPanel = Color(0xFF102844)
private val weatherAccent = Color(0xFF75B7FF)
private val weatherMuted = Color(0xFFB8C7D9)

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

@Composable
fun WeatherFeatureScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<WeatherSnapshot?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    fun refresh() {
        scope.launch {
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
    }

    LaunchedEffect(Unit) { refresh() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("‹  Όλες οι εφαρμογές", color = weatherAccent, modifier = Modifier.padding(bottom = 4.dp))
            Button(onClick = onBack) { Text("Επιστροφή") }
            Text("Καιρός · Ιωάννινα", color = Color.White, style = MaterialTheme.typography.headlineMedium)
            Text("Πρόγνωση Open-Meteo · Europe/Athens", color = weatherMuted, fontSize = 12.sp)
        }
        if (loading && snapshot == null) item { CircularProgressIndicator() }
        if (error.isNotBlank()) item {
            Card(colors = CardDefaults.cardColors(containerColor = weatherPanel)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(error, color = Color(0xFFFFC078))
                    Button(onClick = { refresh() }) { Text("Νέα προσπάθεια") }
                }
            }
        }
        snapshot?.let { data ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = weatherPanel)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${data.temperature}°", color = Color.White, fontSize = 48.sp)
                        Text(data.condition, color = weatherAccent, style = MaterialTheme.typography.titleLarge)
                        Text("Αισθητή ${data.feelsLike}° · Υγρασία ${data.humidity}%", color = weatherMuted)
                        Text("Άνεμος ${data.wind} km/h · Κατεύθυνση ${data.direction}°", color = weatherMuted)
                        Text("Υετός τώρα ${"%.1f".format(data.rain)} mm", color = weatherMuted)
                    }
                }
            }
            item {
                Text("Επόμενες ώρες", color = Color.White, style = MaterialTheme.typography.titleLarge)
                Card(colors = CardDefaults.cardColors(containerColor = weatherPanel)) {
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
                Card(colors = CardDefaults.cardColors(containerColor = weatherPanel)) {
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
                Button(onClick = { refresh() }, enabled = !loading) { Text(if (loading) "Ανανέωση…" else "Ανανέωση") }
            }
        }
    }
}
