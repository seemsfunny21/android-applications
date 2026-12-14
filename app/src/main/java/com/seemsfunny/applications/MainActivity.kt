package com.seemsfunny.applications
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.seemsfunny.applications.feature.activity.ActivityFeatureScreen
import com.seemsfunny.applications.feature.activity.ActivityBackgroundSync
import com.seemsfunny.applications.feature.reminders.RemindersFeatureScreen
import com.seemsfunny.applications.feature.parking.ParkingFeatureScreen
import com.seemsfunny.applications.feature.tvguide.TVGuideFeatureScreen
import com.seemsfunny.applications.feature.weather.WeatherFeatureScreen
import com.seemsfunny.applications.feature.dromologia.DromologiaFeatureScreen
import com.seemsfunny.applications.feature.apothiki.ApothikiFeatureScreen
import com.seemsfunny.applications.feature.predictions.PredictionsFeatureScreen
import com.seemsfunny.applications.feature.admin.AdminFeatureScreen
import com.seemsfunny.applications.feature.staff.StaffFeatureScreen
import com.seemsfunny.applications.feature.adeies.AdeiesFeatureScreen
import com.seemsfunny.applications.feature.games.GamesFeatureScreen
import com.seemsfunny.applications.feature.zelda.ZeldaFeatureScreen
import gr.seemsfunny.activitybridge.NativeAuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import com.seemsfunny.applications.feature.voltes.VoltesFeatureScreen
import com.seemsfunny.applications.feature.activity.ActivityCloud
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors

private data class AppEntry(val id: String, val title: String, val icon: String)
private data class ReleaseInfo(val tag: String, val apkUrl: String, val sha256: String)
private val appEntries = listOf(
 AppEntry("admin","Admin","⚙️"), AppEntry("voltes","Ποδηλασία","🚴"),
 AppEntry("activity","Δραστηριότητα","🏃"), AppEntry("dromologia","Δρομολόγια","🚌"),
 AppEntry("reminders","Υπενθυμίσεις","⏰"), AppEntry("parking","Πάρκινγκ","🅿️"),
 AppEntry("weather","Καιρός","🌤️"), AppEntry("tvguide","Πρόγραμμα τηλεόρασης","📺"),
 AppEntry("predictions","Προβλέψεις","🎯"), AppEntry("apothiki","Αποθήκη","📦"),
 AppEntry("adeies","Άδειες","📅"), AppEntry("staff","Προσωπικό","👥"),
 AppEntry("games","Παιχνίδια","🎮"), AppEntry("zelda","Zelda Traveler","🗡️")
)

class MainActivity : ComponentActivity() {
 private var incomingPairCode by mutableStateOf<String?>(null)
 private var incomingPairTarget by mutableStateOf("voltes")
 private var incomingModule by mutableStateOf<String?>(null)
 private var incomingStepTarget by mutableStateOf<String?>(null)
 private var availableRelease by mutableStateOf<ReleaseInfo?>(null)
 private var updateStatus by mutableStateOf("")
 private var downloading by mutableStateOf(false)
 private val worker = Executors.newSingleThreadExecutor()
 private val mainHandler = Handler(Looper.getMainLooper())

 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  runCatching { ActivityBackgroundSync.cancel(applicationContext) }
  incomingPairCode = extractPairCode(intent)
  incomingPairTarget = extractPairTarget(intent)
  incomingModule = extractModule(intent)
  incomingStepTarget = extractStepTarget(intent)
  checkForUpdate()
  WindowCompat.setDecorFitsSystemWindows(window, false)
  WindowInsetsControllerCompat(window, window.decorView).apply {
   isAppearanceLightStatusBars = false
   isAppearanceLightNavigationBars = false
  }
  setContent {
   MaterialTheme(colorScheme = darkColorScheme(
    primary = Color(0xFF286BB2),
    onPrimary = Color.White,
    secondary = Color(0xFF65C7B5),
    onSecondary = Color(0xFF071426),
    background = Color(0xFF071426),
    onBackground = Color(0xFFF4F9FF),
    surface = Color(0xFF102844),
    onSurface = Color(0xFFF4F9FF),
    surfaceVariant = Color(0xFF163C68),
    onSurfaceVariant = Color(0xFFBED8F2),
    outline = Color(0xFF4576A1)
   )) {
    Box(Modifier.fillMaxSize().background(Color(0xFF071426)).safeDrawingPadding()) {
     Surface(Modifier.fillMaxSize(), color = Color(0xFF071426)) {
      ApplicationsHome(incomingPairCode, incomingPairTarget, incomingModule, incomingStepTarget, { incomingPairCode = null }, { incomingModule = null }, { incomingStepTarget = null })
     }
     val release = availableRelease
     if (release != null) {
      AlertDialog(
       onDismissRequest = { if (!downloading) availableRelease = null },
       title = { Text("Διαθέσιμη αναβάθμιση") },
       text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Υπάρχει νεότερη έκδοση της SeemsFunny (${release.tag}).")
        if (updateStatus.isNotBlank()) Text(updateStatus)
       } },
       confirmButton = { Button(enabled = !downloading, onClick = { downloadAndInstall(release) }) {
        Text(if (downloading) "Λήψη..." else "Λήψη και εγκατάσταση")
       } },
       dismissButton = { TextButton(enabled = !downloading, onClick = { availableRelease = null }) { Text("Αργότερα") } }
      )
     }
    }
   }
  }
 }

 override fun onNewIntent(intent: Intent) {
  super.onNewIntent(intent); setIntent(intent); incomingPairCode = extractPairCode(intent); incomingPairTarget = extractPairTarget(intent); incomingModule = extractModule(intent); incomingStepTarget = extractStepTarget(intent)
 }
 private fun extractModule(intent: Intent?): String? {
  val uri = intent?.data
  if (uri?.scheme == "seemsfunnyactivity" && uri.host == "steps") return "activity"
  val raw = intent?.getStringExtra("open_module")?.lowercase() ?: return null
  val module = when (raw) { "douleia" -> "dromologia"; "reminder" -> "reminders"; else -> raw }
  return module.takeIf { id -> appEntries.any { it.id == id } }
 }
 private fun extractStepTarget(intent: Intent?): String? {
  val uri = intent?.data ?: return null
  if (uri.scheme != "seemsfunnyactivity" || uri.host != "steps") return null
  return uri.getQueryParameter("module")?.lowercase()?.takeIf { it == "voltes" || it == "zelda" }
 }
 private fun extractPairTarget(intent: Intent?): String {
  val uri = intent?.data ?: return "voltes"
  return if (uri.scheme == "seemsfunnyactivity" && uri.host == "zelda-connect") "zelda" else "voltes"
 }
 private fun extractPairCode(intent: Intent?): String? {
  val uri = intent?.data ?: return null
  if (uri.scheme != "seemsfunnyactivity" || uri.host !in setOf("connect", "zelda-connect")) return null
  return uri.getQueryParameter("code")?.takeIf { it.matches(Regex("^[0-9a-f]{64}$")) }
 }

 private fun checkForUpdate() {
  worker.execute {
   try {
    val c = (URL("https://api.github.com/repos/seemsfunny21/android-applications/releases/latest").openConnection() as HttpURLConnection).apply {
     connectTimeout=15000; readTimeout=15000
     setRequestProperty("Accept","application/vnd.github+json")
     setRequestProperty("User-Agent","SeemsFunny-Android-Updater")
    }
    val j = JSONObject(c.inputStream.bufferedReader().use { it.readText() }); c.disconnect()
    val tag = j.optString("tag_name")
    val assets = j.getJSONArray("assets")
    var apkUrl: String? = null
    var checksumUrl: String? = null
    for (i in 0 until assets.length()) {
     val a=assets.getJSONObject(i)
     if (a.optString("name")=="app-release.apk") apkUrl=a.optString("browser_download_url")
     if (a.optString("name")=="app-release.apk.sha256") checksumUrl=a.optString("browser_download_url")
    }
    if (apkUrl!=null && checksumUrl!=null &&
     isNewerVersion(tag.removePrefix("v").substringBefore("-"),(packageManager.getPackageInfo(packageName, 0).versionName ?: "0.0.0").substringBefore("-"))) {
      val checksumConnection=(URL(checksumUrl!!).openConnection() as HttpURLConnection).apply {
       connectTimeout=15000
       readTimeout=15000
       setRequestProperty("User-Agent","SeemsFunny-Android-Updater")
      }
      val checksumText=checksumConnection.inputStream.bufferedReader().use { it.readText() }
      checksumConnection.disconnect()
      val digest=checksumText.trim().substringBefore(" ").lowercase()
      if (!digest.matches(Regex("^[a-f0-9]{64}$"))) throw IllegalStateException("Invalid release checksum")
      val info=ReleaseInfo(tag,apkUrl!!,digest)
      mainHandler.post { availableRelease=info }
    }
   } catch (_: Exception) { /* Offline or no published update: no interruption. */ }
  }
 }
 private fun isNewerVersion(candidate:String,current:String):Boolean {
  fun p(v:String)=v.split(".").map { it.toIntOrNull()?:0 }
  val a=p(candidate); val b=p(current)
  for(i in 0 until maxOf(a.size,b.size)) {
   val x=a.getOrElse(i){0}; val y=b.getOrElse(i){0}
   if(x!=y) return x>y
  }
  return false
 }

 private fun downloadAndInstall(release:ReleaseInfo) {
  downloading=true; updateStatus="Λήψη της αναβάθμισης..."
  worker.execute {
   try {
    val apk=File(File(cacheDir,"updates").apply { mkdirs() },"applications-update.apk")
    val c=(URL(release.apkUrl).openConnection() as HttpURLConnection).apply {
     connectTimeout=20000; readTimeout=60000; instanceFollowRedirects=true
    }
    c.inputStream.use { input -> apk.outputStream().use { output -> input.copyTo(output) } }; c.disconnect()
    val hash=MessageDigest.getInstance("SHA-256").digest(apk.readBytes()).joinToString("") { "%02x".format(it) }
    if(!hash.equals(release.sha256,true)) { apk.delete(); throw IllegalStateException("Η επαλήθευση ασφαλείας απέτυχε. Η εγκατάσταση ακυρώθηκε.") }
    mainHandler.post {
     try {
      if(!packageManager.canRequestPackageInstalls()) {
       startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:$packageName")))
       updateStatus="Επίτρεψε την εγκατάσταση άγνωστων εφαρμογών για τη SeemsFunny και πάτησε ξανά «Λήψη και εγκατάσταση»."
       downloading=false
      } else {
       val uri=FileProvider.getUriForFile(this,"$packageName.fileprovider",apk)
       val install=Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri,"application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
       }
       startActivity(install); downloading=false; availableRelease=null
      }
     } catch(e:Exception) { updateStatus=e.message?:"Δεν ήταν δυνατή η εκκίνηση της εγκατάστασης."; downloading=false }
    }
   } catch(e:Exception) {
    mainHandler.post { updateStatus=e.message?:"Αποτυχία λήψης της αναβάθμισης."; downloading=false }
   }
  }
 }
 override fun onDestroy() { worker.shutdown(); super.onDestroy() }
}


@Composable
private fun AppGlyph(id: String, iconSize: androidx.compose.ui.unit.Dp = 27.dp, inkColor: Color = Color(0xFFA6DCFF)) {
    Canvas(Modifier.size(iconSize)) {
        val scale = size.width / 24f
        val ink = inkColor
        val stroke = Stroke(width = 1.7f * scale, cap = StrokeCap.Round)
        fun pt(x: Float, y: Float) = Offset(x * scale, y * scale)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(ink, pt(x1, y1), pt(x2, y2), stroke.width, cap = StrokeCap.Round)
        fun circle(x: Float, y: Float, r: Float) =
            drawCircle(ink, r * scale, pt(x, y), style = stroke)
        fun rect(x: Float, y: Float, w: Float, h: Float, r: Float = 2f) =
            drawRoundRect(ink, pt(x, y), Size(w * scale, h * scale), androidx.compose.ui.geometry.CornerRadius(r * scale), style = stroke)
        fun path(vararg points: FloatArray, close: Boolean = false) {
            val p = Path()
            points.forEachIndexed { index, v ->
                if (index == 0) p.moveTo(v[0] * scale, v[1] * scale)
                else p.lineTo(v[0] * scale, v[1] * scale)
            }
            if (close) p.close()
            drawPath(p, ink, style = stroke)
        }
        when (id) {
            "voltes" -> {
                circle(5f,18f,3.4f); circle(19f,18f,3.4f)
                line(5f,18f,10f,8f); line(10f,8f,15f,18f); line(15f,18f,5f,18f)
                line(10f,8f,14f,8f); line(15f,18f,18f,11f); line(18f,11f,21f,18f)
            }
            "activity" -> {
                rect(5f,6f,14f,12f,3f); line(9f,6f,9f,3f); line(15f,6f,15f,3f)
                line(9f,18f,9f,21f); line(15f,18f,15f,21f)
                path(floatArrayOf(7f,12f),floatArrayOf(10f,12f),floatArrayOf(12f,8f),floatArrayOf(14f,16f),floatArrayOf(16f,11f),floatArrayOf(18f,11f))
            }
            "dromologia" -> {
                rect(2f,5f,13f,12f,2f); path(floatArrayOf(15f,9f),floatArrayOf(19f,9f),floatArrayOf(22f,13f),floatArrayOf(22f,17f),floatArrayOf(15f,17f))
                circle(6f,18f,2f); circle(18f,18f,2f)
            }
            "reminders" -> {
                path(floatArrayOf(5f,17f),floatArrayOf(6f,15f),floatArrayOf(7f,12f),floatArrayOf(7f,8f),floatArrayOf(9f,5f),floatArrayOf(12f,4f),floatArrayOf(15f,5f),floatArrayOf(17f,8f),floatArrayOf(17f,12f),floatArrayOf(18f,15f),floatArrayOf(19f,17f),close=true)
                line(4f,17f,20f,17f); path(floatArrayOf(10f,20f),floatArrayOf(12f,21f),floatArrayOf(14f,20f))
            }
            "parking" -> {
                rect(3f,3f,18f,18f,4f); path(floatArrayOf(9f,17f),floatArrayOf(9f,7f),floatArrayOf(13f,7f),floatArrayOf(16f,9f),floatArrayOf(16f,11f),floatArrayOf(13f,13f),floatArrayOf(9f,13f))
            }
            "weather" -> {
                circle(9f,8f,3.5f); line(9f,1f,9f,3f); line(2f,8f,4f,8f); line(14f,3f,16f,1f); line(4f,3f,2f,1f)
                path(floatArrayOf(4f,19f),floatArrayOf(4f,16f),floatArrayOf(6f,14f),floatArrayOf(9f,14f),floatArrayOf(11f,11f),floatArrayOf(15f,11f),floatArrayOf(18f,14f),floatArrayOf(19f,14f),floatArrayOf(22f,16f),floatArrayOf(22f,19f),close=true)
            }
            "tvguide" -> {
                rect(2f,6f,20f,14f,3f); line(7f,2f,12f,6f); line(17f,2f,12f,6f); line(9f,16f,15f,16f)
            }
            "predictions" -> {
                circle(12f,12f,9f); circle(12f,12f,5f); circle(12f,12f,1.3f); line(12f,12f,20f,4f)
            }
            "apothiki" -> {
                path(floatArrayOf(3f,10f),floatArrayOf(12f,3f),floatArrayOf(21f,10f),floatArrayOf(21f,21f),floatArrayOf(3f,21f),close=true)
                rect(7f,11f,10f,10f,1f); line(7f,15f,17f,15f); line(7f,18f,17f,18f)
            }
            "adeies" -> {
                rect(3f,5f,18f,16f,2f); line(7f,3f,7f,7f); line(17f,3f,17f,7f); line(3f,10f,21f,10f)
                line(8f,14f,10f,14f); line(14f,14f,16f,14f); line(8f,18f,10f,18f)
            }
            "staff" -> {
                circle(9f,7f,4f); path(floatArrayOf(2f,21f),floatArrayOf(2f,19f),floatArrayOf(5f,15f),floatArrayOf(13f,15f),floatArrayOf(16f,19f),floatArrayOf(16f,21f))
                path(floatArrayOf(16f,4f),floatArrayOf(20f,7f),floatArrayOf(20f,10f),floatArrayOf(17f,12f))
                path(floatArrayOf(17f,16f),floatArrayOf(21f,18f),floatArrayOf(22f,21f))
            }
            "zelda" -> {
                path(floatArrayOf(12f,2f),floatArrayOf(22f,12f),floatArrayOf(12f,22f),floatArrayOf(2f,12f),close=true)
                path(floatArrayOf(12f,5f),floatArrayOf(17f,12f),floatArrayOf(12f,19f),floatArrayOf(7f,12f),close=true)
            }
            "games" -> {
                path(floatArrayOf(7f,7f),floatArrayOf(17f,7f),floatArrayOf(20f,9f),floatArrayOf(22f,17f),floatArrayOf(20f,20f),floatArrayOf(17f,19f),floatArrayOf(14f,16f),floatArrayOf(10f,16f),floatArrayOf(7f,19f),floatArrayOf(4f,20f),floatArrayOf(2f,17f),floatArrayOf(4f,9f),close=true)
                line(6f,10f,6f,15f); line(3.5f,12.5f,8.5f,12.5f); circle(16f,11f,0.7f); circle(19f,14f,0.7f)
            }
            else -> {
                path(floatArrayOf(12f,2f),floatArrayOf(21f,6f),floatArrayOf(21f,12f),floatArrayOf(19f,17f),floatArrayOf(12f,22f),floatArrayOf(5f,17f),floatArrayOf(3f,12f),floatArrayOf(3f,6f),close=true)
                path(floatArrayOf(8f,12f),floatArrayOf(11f,15f),floatArrayOf(16f,9f))
            }
        }
    }
}

@Composable
private fun ApplicationsHome(pairCode:String?,pairTarget:String,module:String?,stepTarget:String?,onPairCodeHandled:()->Unit,onModuleHandled:()->Unit,onStepTargetHandled:()->Unit) {
 val context = LocalContext.current
 val configuration = LocalConfiguration.current
 val compactLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE && configuration.screenHeightDp <= 500
 val wideLayout = configuration.screenWidthDp >= 761
 val scope = rememberCoroutineScope()
 var selected by rememberSaveable { mutableStateOf(module ?: if(pairCode!=null) "activity" else null) }
 LaunchedEffect(module) { if (module != null) { selected = module; onModuleHandled() } }

 LaunchedEffect(selected) {
  val target = when (selected) { "voltes" -> "voltes"; "zelda" -> "zelda"; else -> null } ?: return@LaunchedEffect
  runCatching {
   val status = HealthConnectClient.getSdkStatus(context)
   if (status != HealthConnectClient.SDK_AVAILABLE) return@runCatching
   val client = HealthConnectClient.getOrCreate(context)
   val permission = HealthPermission.getReadPermission(StepsRecord::class)
   if (permission !in client.permissionController.getGrantedPermissions()) return@runCatching
   val linked = withContext(Dispatchers.IO) {
    if (target == "zelda") ActivityCloud.hasZeldaToken(context) else ActivityCloud.hasToken(context)
   }
   if (!linked) return@runCatching
   withContext(Dispatchers.IO) {
    val daily = ActivityCloud.readHealthConnectDailyRows(client, 7)
    if (target == "zelda") ActivityCloud.syncZeldaDailySteps(context, daily)
    else ActivityCloud.syncDailySteps(context, daily)
   }
  }
 }

 var editOrder by rememberSaveable { mutableStateOf(false) }
 var firstOrderPick by rememberSaveable { mutableStateOf<String?>(null) }
 var draggedEntryId by remember { mutableStateOf<String?>(null) }
 var dragPosition by remember { mutableStateOf(Offset.Zero) }
 val itemBounds = remember { mutableStateMapOf<String, androidx.compose.ui.geometry.Rect>() }
 var orderedEntries by remember {
  val saved = context.getSharedPreferences("native-launcher", android.content.Context.MODE_PRIVATE)
   .getString("app_order", null)?.split(",").orEmpty()
  val byId = appEntries.associateBy { it.id }
  mutableStateOf((saved.mapNotNull { byId[it] } + appEntries.filter { entry -> saved.none { it == entry.id } }))
 }
 fun moveEntry(fromId: String, toId: String) {
  val from = orderedEntries.indexOfFirst { it.id == fromId }
  val to = orderedEntries.indexOfFirst { it.id == toId }
  if (from < 0 || to < 0 || from == to) return
  val next = orderedEntries.toMutableList()
  val item = next.removeAt(from)
  next.add(to, item)
  orderedEntries = next
  context.getSharedPreferences("native-launcher", android.content.Context.MODE_PRIVATE)
   .edit().putString("app_order", next.joinToString(",") { it.id }).apply()
 }
 fun handleEntryTap(entry: AppEntry) {
  if (!editOrder) { selected = entry.id; return }
  val first = firstOrderPick
  if (first == null) { firstOrderPick = entry.id; return }
  if (first == entry.id) { firstOrderPick = null; return }
  moveEntry(first, entry.id)
  firstOrderPick = null
 }
 LaunchedEffect(pairCode,module) {
  if(module!=null) selected=module else if(pairCode!=null) selected="activity"
  if(module!=null) onModuleHandled()
 }
 fun logout() {
  scope.launch(Dispatchers.IO) {
   NativeAuthRepository.logout(context)
   withContext(Dispatchers.Main) { selected=null }
  }
 }
 if(selected==null) {
  val bg = Color(0xFF071426)
  val cardShape = RoundedCornerShape(17.dp)
  Box(
   Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF193D68), Color(0xFF0D2542), bg))),
   contentAlignment = Alignment.Center
  ) {
  Column(
   Modifier.widthIn(max = 680.dp).fillMaxSize()
    .padding(horizontal=if (configuration.screenWidthDp <= 360) 10.dp else 14.dp, vertical=if (compactLandscape) 10.dp else 22.dp),
   horizontalAlignment=Alignment.CenterHorizontally
  ) {
   Column(horizontalAlignment=Alignment.CenterHorizontally, modifier=Modifier.padding(bottom=if (compactLandscape) 12.dp else 22.dp)) {
    Box(
     Modifier.size(58.dp).shadow(12.dp, RoundedCornerShape(17.dp))
      .clip(RoundedCornerShape(17.dp))
      .background(Color(0xFF071426)).padding(6.dp)
    ) {
     Column(Modifier.fillMaxSize(), verticalArrangement=Arrangement.spacedBy(3.dp)) {
      Row(Modifier.weight(1f), horizontalArrangement=Arrangement.spacedBy(3.dp)) {
       Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(Color(0xFF164067)), contentAlignment=Alignment.Center) { AppGlyph("voltes", 15.dp, Color(0xFF64E3A8)) }
       Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(Color(0xFF123A69)), contentAlignment=Alignment.Center) { AppGlyph("dromologia", 15.dp, Color(0xFF79C2FF)) }
      }
      Row(Modifier.weight(1f), horizontalArrangement=Arrangement.spacedBy(3.dp)) {
       Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(Color(0xFF4B3928)), contentAlignment=Alignment.Center) { AppGlyph("reminders", 15.dp, Color(0xFFFFD274)) }
       Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(Color(0xFF362A62)), contentAlignment=Alignment.Center) { Text("✕",color=Color(0xFFDCACFF),fontSize=17.sp,fontWeight=FontWeight.Bold) }
      }
     }
    }
    Spacer(Modifier.height(if (compactLandscape) 8.dp else 13.dp))
    Text("Οι εφαρμογές μου",color=Color(0xFFF4F9FF),fontSize=if (wideLayout) 32.sp else 28.sp,fontWeight=FontWeight.Bold)
   }
   Row(
    Modifier.fillMaxWidth().padding(bottom=10.dp),
    horizontalArrangement=Arrangement.Center,
    verticalAlignment=Alignment.CenterVertically
   ) {
    TextButton(onClick = { editOrder = !editOrder; firstOrderPick = null }) {
     Text(if (editOrder) "✓ Τέλος αλλαγής" else "↕ Αλλαγή σειράς", color = Color(0xFFD9ECFF), fontSize = 12.sp)
    }
    if (editOrder) {
     TextButton(onClick = {
      orderedEntries = appEntries
      context.getSharedPreferences("native-launcher", android.content.Context.MODE_PRIVATE)
       .edit().remove("app_order").apply()
      firstOrderPick = null
     }) { Text("Επαναφορά", color = Color(0xFFD9ECFF), fontSize = 12.sp) }
    }
   }
   if (editOrder) {
    Text(
     if (firstOrderPick == null) "Σύρε μια εφαρμογή στη νέα θέση ή επίλεξε δύο διαδοχικά."
     else "Επίλεξε τη θέση της εφαρμογής «" + (orderedEntries.firstOrNull { it.id == firstOrderPick }?.title.orEmpty()) + "».",
     color = Color(0xFFC7E4FF), fontSize = 11.sp,
     modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
     textAlign = androidx.compose.ui.text.style.TextAlign.Center
    )
   }
   LazyVerticalGrid(
    columns=GridCells.Fixed(if (compactLandscape) 4 else 3),
    modifier=Modifier.fillMaxWidth().weight(1f),
    contentPadding=PaddingValues(bottom=10.dp),
    horizontalArrangement=Arrangement.spacedBy(if (configuration.screenWidthDp <= 360) 7.dp else 10.dp),
    verticalArrangement=Arrangement.spacedBy(if (compactLandscape) 7.dp else 10.dp)
   ) {
    items(orderedEntries,key={it.id}) { entry ->
     Column(
      Modifier.fillMaxWidth().heightIn(min=if (compactLandscape) 100.dp else if (wideLayout) 150.dp else 112.dp)
       .onGloballyPositioned { itemBounds[entry.id] = it.boundsInRoot() }
       .then(
        if (editOrder) Modifier.pointerInput(entry.id, editOrder) {
         detectDragGesturesAfterLongPress(
          onDragStart = { local -> draggedEntryId = entry.id; dragPosition = (itemBounds[entry.id]?.topLeft ?: Offset.Zero) + local },
          onDrag = { change, amount -> change.consume(); dragPosition += amount },
          onDragEnd = {
           val from = draggedEntryId
           val target = itemBounds.entries.firstOrNull { (id, bounds) -> id != from && bounds.contains(dragPosition) }?.key
           if (from != null && target != null) moveEntry(from, target)
           draggedEntryId = null
          },
          onDragCancel = { draggedEntryId = null }
         )
        } else Modifier
       )
       .shadow(7.dp,cardShape)
       .clip(cardShape)
       .background(Brush.linearGradient(listOf(Color(0xFF163C68),Color(0xFF0A2442))))
       .border(if (firstOrderPick == entry.id) 2.dp else 1.dp, if (firstOrderPick == entry.id) Color(0xFF76DDB6) else Color(0x7A5DA8F2),cardShape)
       .clickable { handleEntryTap(entry) }
       .padding(horizontal=3.dp,vertical=13.dp),
      horizontalAlignment=Alignment.CenterHorizontally,
      verticalArrangement=Arrangement.spacedBy(if (compactLandscape) 7.dp else 11.dp,Alignment.CenterVertically)
     ) {
      Box(
       Modifier.size(if (wideLayout && !compactLandscape) 58.dp else 48.dp).clip(RoundedCornerShape(14.dp))
        .background(Brush.linearGradient(listOf(Color(0xFF205A89),Color(0xFF10375D))))
        .border(1.dp,Color(0x6682C6FF),RoundedCornerShape(14.dp)),
       contentAlignment=Alignment.Center
      ) { AppGlyph(entry.id, if (wideLayout && !compactLandscape) 32.dp else 27.dp) }
      Text(entry.title,color=Color(0xFFF4F9FF),fontWeight=FontWeight.SemiBold,fontSize=if (wideLayout) 15.sp else if (configuration.screenWidthDp <= 360) 11.sp else 13.sp,lineHeight=16.sp,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
     }
    }
   }
   Text("© 2026  seemsfunny",color=Color(0xFF91AAC4),fontSize=12.sp,modifier=Modifier.padding(top=if (compactLandscape) 5.dp else 10.dp))
  }
  }
 } else if(selected=="activity") {
  ActivityFeatureScreen(onBack={selected=null},pairCode=pairCode,pairTarget=pairTarget,requestedSyncTarget=stepTarget,onPairCodeHandled={ onPairCodeHandled(); onStepTargetHandled() })
 } else if(selected=="voltes") {
  VoltesFeatureScreen(onBack={selected=null},onOpenActivity={selected="activity"})
 } else if(selected=="reminders") {
  RemindersFeatureScreen(onBack={selected=null})
 } else if(selected=="parking") {
  ParkingFeatureScreen(onBack={selected=null})
 } else if(selected=="tvguide") {
  TVGuideFeatureScreen(onBack={selected=null})
 } else if(selected=="weather") {
  WeatherFeatureScreen(onBack={selected=null})
 } else if(selected=="dromologia") {
  DromologiaFeatureScreen(onBack={selected=null},onLogout={logout()})
 } else if(selected=="apothiki") {
  ApothikiFeatureScreen(onBack={selected=null},onLogout={logout()})
 } else if(selected=="predictions") {
  PredictionsFeatureScreen(context=context,onBack={selected=null},onLogout={logout()})
 } else if(selected=="admin") {
  AdminFeatureScreen(context=context,onBack={selected=null})
 } else if(selected=="staff") {
  StaffFeatureScreen(context=context,onBack={selected=null},onLogout={logout()})
 } else if(selected=="adeies") {
  AdeiesFeatureScreen(context=context,onBack={selected=null},onLogout={logout()})
 } else if(selected=="zelda") {
  ZeldaFeatureScreen(onBack={selected=null})
 } else if(selected=="games") {
  GamesFeatureScreen(context=context,onBack={selected=null})
 } else {
  val entry=appEntries.first { it.id==selected }
  Column(Modifier.fillMaxSize().padding(24.dp),verticalArrangement=Arrangement.spacedBy(20.dp)) {
   Text("‹  Όλες οι εφαρμογές",color=Color(0xFF75B7FF),modifier=Modifier.clickable { selected=null })
   Text(entry.title,color=Color.White,fontSize=25.sp,fontWeight=FontWeight.Bold)
   Text("Η native ενότητα προετοιμάζεται.",color=Color(0xFFB8C7D9),fontSize=15.sp)
  }
 }
}