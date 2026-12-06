package com.seemsfunny.applications
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.seemsfunny.applications.feature.activity.ActivityFeatureScreen
import com.seemsfunny.applications.feature.voltes.VoltesFeatureScreen
import com.seemsfunny.applications.feature.voltes.NativePushClient
import com.seemsfunny.applications.feature.weather.WeatherFeatureScreen
import com.seemsfunny.applications.feature.reminders.RemindersFeatureScreen
import com.seemsfunny.applications.feature.dromologia.DromologiaFeatureScreen
import com.seemsfunny.applications.feature.parking.ParkingFeatureScreen
import com.seemsfunny.applications.feature.tvguide.TvGuideFeatureScreen
import com.seemsfunny.applications.feature.games.GamesFeatureScreen
import com.seemsfunny.applications.feature.apothiki.ApothikiFeatureScreen
import com.seemsfunny.applications.feature.predictions.PredictionsFeatureScreen
import com.seemsfunny.applications.feature.admin.AdminFeatureScreen
import com.seemsfunny.applications.feature.staff.StaffFeatureScreen
import com.seemsfunny.applications.feature.adeies.AdeiesFeatureScreen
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
 AppEntry("games","Παιχνίδια","🎮")
)

class MainActivity : ComponentActivity() {
 private var incomingPairCode by mutableStateOf<String?>(null)
 private var incomingApp by mutableStateOf<String?>(null)
 private var availableRelease by mutableStateOf<ReleaseInfo?>(null)
 private var updateStatus by mutableStateOf("")
 private var downloading by mutableStateOf(false)
 private val worker = Executors.newSingleThreadExecutor()
 private val mainHandler = Handler(Looper.getMainLooper())

 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  incomingPairCode = extractPairCode(intent)
  incomingApp = intent.getStringExtra("open_app")
  NativePushClient.refreshToken(applicationContext)
  checkForUpdate()
  setContent {
   MaterialTheme(
    colorScheme = darkColorScheme(
     primary = Color(0xFF307DDD),
     onPrimary = Color.White,
     secondary = Color(0xFF6CE0AC),
     background = Color(0xFF071426),
     surface = Color(0xFF17365F),
     surfaceVariant = Color(0xFF214D8C),
     onSurface = Color.White,
     onSurfaceVariant = Color(0xFFE1EDFF),
     error = Color(0xFFFF8585),
     onError = Color(0xFF25090C)
    )
   ) {
    Box {
     Surface(Modifier.fillMaxSize(), color = Color(0xFF071426)) {
      ApplicationsHome(incomingPairCode, incomingApp) { incomingPairCode = null; incomingApp = null }
     }
     val release = availableRelease
     if (release != null) {
      AlertDialog(
       onDismissRequest = { if (!downloading) availableRelease = null },
       title = { Text("Διαθέσιμη αναβάθμιση") },
       text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Υπάρχει νεότερη έκδοση της SeemsFunny ($release.tag).")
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
  super.onNewIntent(intent); setIntent(intent); incomingPairCode = extractPairCode(intent); incomingApp = intent.getStringExtra("open_app")
 }
 private fun extractPairCode(intent: Intent?): String? {
  val uri = intent?.data ?: return null
  if (uri.scheme != "seemsfunnyactivity" || uri.host != "connect") return null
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



private val appIconPaths = mapOf(
 "admin" to listOf("M12 2 L3.5 6 V12 C3.5 17 7.5 20.5 12 22 C16.5 20.5 20.5 17 20.5 12 V6 Z","M8 12 L11 15 L16 9"),
 "voltes" to listOf("M5 13 A4 4 0 1 0 5 21 A4 4 0 1 0 5 13","M19 13 A4 4 0 1 0 19 21 A4 4 0 1 0 19 13","M5 17 L10 8 L15 17 H5 L9 11 H16 L19 17 M8 8 H12 M16 4 H19"),
 "activity" to listOf("M8 6 H16 A3 3 0 0 1 19 9 V15 A3 3 0 0 1 16 18 H8 A3 3 0 0 1 5 15 V9 A3 3 0 0 1 8 6 Z","M9 6 V2 H15 V6 M9 18 V22 H15 V18 M7 12 H10 L12 8 L14 15 L16 12 H17"),
 "dromologia" to listOf("M4 5 H13 A2 2 0 0 1 15 7 V15 A2 2 0 0 1 13 17 H4 A2 2 0 0 1 2 15 V7 A2 2 0 0 1 4 5 Z","M15 9 H19 L22 13 V17 H15","M6 16 A2 2 0 1 0 6 20 A2 2 0 1 0 6 16","M18 16 A2 2 0 1 0 18 20 A2 2 0 1 0 18 16"),
 "reminders" to listOf("M18 8 C18 4.7 15.3 2 12 2 C8.7 2 6 4.7 6 8 C6 15 3 15 3 17 H21 C21 15 18 15 18 8 M10 21 H14"),
 "parking" to listOf("M7 3 H17 A4 4 0 0 1 21 7 V17 A4 4 0 0 1 17 21 H7 A4 4 0 0 1 3 17 V7 A4 4 0 0 1 7 3 Z","M9 17 V7 H13 A3 3 0 0 1 13 13 H9"),
 "weather" to listOf("M9 4 A4 4 0 1 0 9 12 A4 4 0 1 0 9 4","M9 1 V3 M2 8 H0 M4 3 L2 1 M15 4 L17 2 M4 19 C4 14 9 10 14 13 C16 13 17 14 17 16 H20 A3 3 0 0 1 20 22 H4 A4 4 0 0 1 4 14"),
 "tvguide" to listOf("M5 6 H19 A3 3 0 0 1 22 9 V18 A3 3 0 0 1 19 21 H5 A3 3 0 0 1 2 18 V9 A3 3 0 0 1 5 6 Z","M7 2 L12 6 L17 2 M9 17 H15"),
 "predictions" to listOf("M12 3 A9 9 0 1 0 12 21 A9 9 0 1 0 12 3","M12 7 A5 5 0 1 0 12 17 A5 5 0 1 0 12 7","M12 10.5 A1.5 1.5 0 1 0 12 13.5 A1.5 1.5 0 1 0 12 10.5","M12 12 L21 3"),
 "apothiki" to listOf("M3 9 L12 3 L21 9 V21 H3 Z M7 21 V10 H17 V21 M7 14 H17 M7 17 H17"),
 "adeies" to listOf("M3 5 H21 V21 H3 Z M7 3 V7 M17 3 V7 M3 10 H21 M8 14 H10 M14 14 H16 M8 18 H10"),
 "staff" to listOf("M16 21 V19 A4 4 0 0 0 12 15 H6 A4 4 0 0 0 2 19 V21 M9 11 A4 4 0 1 0 9 3 A4 4 0 1 0 9 11 M22 21 V19 A4 4 0 0 0 19 15.1 M16 3.2 A4 4 0 0 1 16 10.8"),
 "games" to listOf("M7 7 H17 A4 4 0 0 1 21 11 L22 17 A3 3 0 0 1 17 19 L14 16 H10 L7 19 A3 3 0 0 1 2 17 L3 11 A4 4 0 0 1 7 7 Z","M7 10 V15 M4.5 12.5 H9.5 M16 11 H16.1 M19 14 H19.1")
)

@Composable
private fun AppTileIcon(id: String, iconSize: Dp) {
 val paths = remember(id) { (appIconPaths[id] ?: emptyList()).map { PathParser().parsePathString(it).toPath() } }
 Canvas(Modifier.size(iconSize)) {
  withTransform({ scale(size.width/24f, size.height/24f, androidx.compose.ui.geometry.Offset.Zero) }) {
   paths.forEach { path ->
    drawPath(path, Color(0xFFA6DCFF), style=Stroke(1.7f, cap=StrokeCap.Round, join=StrokeJoin.Round))
   }
  }
 }
}

@Composable
private fun BrandMark() {
 Canvas(
  Modifier.size(58.dp).shadow(8.dp,RoundedCornerShape(17.dp))
 ) {
  val s = size.width / 512f
  fun p(x: Float, y: Float) = androidx.compose.ui.geometry.Offset(x*s,y*s)
  val outer = RoundedCornerShape(17.dp)
  drawRoundRect(Color(0xFF071426), cornerRadius = androidx.compose.ui.geometry.CornerRadius(110*s,110*s))
  drawRoundRect(Color(0xFF164067), topLeft=p(56f,56f), size=androidx.compose.ui.geometry.Size(196*s,196*s), cornerRadius=androidx.compose.ui.geometry.CornerRadius(34*s,34*s))
  drawRoundRect(Color(0xFF123A69), topLeft=p(260f,56f), size=androidx.compose.ui.geometry.Size(196*s,196*s), cornerRadius=androidx.compose.ui.geometry.CornerRadius(34*s,34*s))
  drawRoundRect(Color(0xFF4B3928), topLeft=p(56f,260f), size=androidx.compose.ui.geometry.Size(196*s,196*s), cornerRadius=androidx.compose.ui.geometry.CornerRadius(34*s,34*s))
  drawRoundRect(Color(0xFF362A62), topLeft=p(260f,260f), size=androidx.compose.ui.geometry.Size(196*s,196*s), cornerRadius=androidx.compose.ui.geometry.CornerRadius(34*s,34*s))
  val stroke = 12*s
  val bike = Color(0xFF64E3A8)
  drawCircle(bike,23*s,p(113f,183f),style=Stroke(stroke,cap=StrokeCap.Round,join=StrokeJoin.Round))
  drawCircle(bike,23*s,p(207f,183f),style=Stroke(stroke,cap=StrokeCap.Round,join=StrokeJoin.Round))
  val bikePath=Path().apply{moveTo(113*s,183*s);lineTo(151*s,111*s);lineTo(185*s,183*s);lineTo(113*s,183*s);lineTo(185*s,183*s);lineTo(207*s,183*s);lineTo(221*s,130*s);lineTo(210*s,130*s)}
  drawPath(bikePath,bike,style=Stroke(stroke,cap=StrokeCap.Round,join=StrokeJoin.Round))
  val bus=Color(0xFF79C2FF)
  val busPath=Path().apply{moveTo(283*s,110*s);lineTo(377*s,110*s);lineTo(377*s,181*s);lineTo(283*s,181*s);close();moveTo(377*s,143*s);lineTo(415*s,143*s);lineTo(430*s,162*s);lineTo(430*s,181*s);lineTo(377*s,181*s)}
  drawPath(busPath,bus,style=Stroke(stroke,cap=StrokeCap.Round,join=StrokeJoin.Round))
  drawCircle(bus,16*s,p(315f,186f),style=Stroke(stroke,cap=StrokeCap.Round))
  drawCircle(bus,16*s,p(404f,186f),style=Stroke(stroke,cap=StrokeCap.Round))
  val bell=Color(0xFFFFD274)
  val bellPath=Path().apply{moveTo(198*s,354*s);cubicTo(198*s,316*s,180*s,294*s,154*s,294*s);cubicTo(128*s,294*s,110*s,316*s,110*s,354*s);cubicTo(110*s,385*s,96*s,389*s,96*s,399*s);lineTo(212*s,399*s);cubicTo(212*s,389*s,198*s,385*s,198*s,354*s);moveTo(142*s,419*s);lineTo(166*s,419*s)}
  drawPath(bellPath,bell,style=Stroke(stroke,cap=StrokeCap.Round,join=StrokeJoin.Round))
  val game=Color(0xFFDCACFF)
  val gamePath=Path().apply{
   moveTo(296*s,315*s);lineTo(419*s,419*s);moveTo(419*s,315*s);lineTo(296*s,419*s)
   moveTo(290*s,308*s);lineTo(309*s,329*s);moveTo(394*s,407*s);lineTo(413*s,427*s)
   moveTo(398*s,329*s);lineTo(417*s,308*s);moveTo(281*s,427*s);lineTo(300*s,407*s)
  }
  drawPath(gamePath,game,style=Stroke(stroke,cap=StrokeCap.Round,join=StrokeJoin.Round))
 }
}

@Composable
private fun ApplicationsHome(pairCode:String?,initialApp:String?,onPairCodeHandled:()->Unit) {
 val configuration = LocalConfiguration.current
 val landscape = configuration.screenHeightDp <= 500
 val compact = configuration.screenWidthDp <= 360
 val wide = configuration.screenWidthDp >= 761
 val titleSize = (configuration.screenWidthDp * 0.06f).coerceIn(24f, 32f).sp
 val tileFontSize = (configuration.screenWidthDp * 0.031f).coerceIn(11f, 15f).sp
 var selected by rememberSaveable { mutableStateOf(if(pairCode!=null) "activity" else initialApp) }
 LaunchedEffect(pairCode,initialApp) { if(pairCode!=null) selected="activity" else if(initialApp!=null) selected=initialApp }
 if(selected==null) {
  Box(
   Modifier.fillMaxSize().background(
    Brush.radialGradient(
     colors=listOf(Color(0xFF193D68),Color(0xFF071426)),
     center=androidx.compose.ui.geometry.Offset(540f,0f),
     radius=1150f
    )
   ),
   contentAlignment=Alignment.Center
  ) {
   Column(
    Modifier.fillMaxWidth().widthIn(max=680.dp).fillMaxHeight()
     .padding(horizontal=if(compact)10.dp else 14.dp,vertical=if(landscape)10.dp else 22.dp),
    horizontalAlignment=Alignment.CenterHorizontally
   ) {
    if(!landscape) BrandMark()
    Text("Οι εφαρμογές μου",color=Color(0xFFF4F9FF),fontSize=titleSize,
     fontWeight=FontWeight.Bold,letterSpacing=(-1).sp)
    Spacer(Modifier.height(if(landscape)12.dp else 23.dp))
    LazyVerticalGrid(
     columns=GridCells.Fixed(if(landscape)4 else 3),
     modifier=Modifier.fillMaxWidth().weight(1f),
     contentPadding=PaddingValues(bottom=12.dp),
     horizontalArrangement=Arrangement.spacedBy(if(compact||landscape)7.dp else 10.dp),
     verticalArrangement=Arrangement.spacedBy(if(compact||landscape)7.dp else 10.dp)
    ) {
     items(appEntries,key={it.id}) { entry ->
      Column(
       Modifier.fillMaxWidth().heightIn(min=if(landscape)100.dp else if(wide)150.dp else if(compact)101.dp else 112.dp)
        .shadow(7.dp,RoundedCornerShape(if(compact)14.dp else 17.dp))
        .clip(RoundedCornerShape(if(compact)14.dp else 17.dp))
        .background(Brush.linearGradient(listOf(Color(0xFF163C68),Color(0xFF0A2442))))
        .border(1.dp,Color(0x7A5DA8F2),RoundedCornerShape(if(compact)14.dp else 17.dp))
        .clickable { selected=entry.id }
        .padding(horizontal=4.dp,vertical=13.dp),
       horizontalAlignment=Alignment.CenterHorizontally,
       verticalArrangement=Arrangement.spacedBy(11.dp,Alignment.CenterVertically)
      ) {
       Box(
        Modifier.size(if(wide)58.dp else 48.dp).clip(RoundedCornerShape(14.dp))
         .background(Brush.linearGradient(listOf(Color(0xFF205A89),Color(0xFF10375D))))
         .border(1.dp,Color(0x6682C6FF),RoundedCornerShape(14.dp)),
        contentAlignment=Alignment.Center
       ) {
        AppTileIcon(entry.id, if(wide)32.dp else 27.dp)
       }
       Text(entry.title,color=Color(0xFFF4F9FF),fontWeight=FontWeight.SemiBold,
        fontSize=tileFontSize,
        lineHeight=16.sp,maxLines=2,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
      }
     }
    }
    Text("© 2026 seemsfunny",color=Color(0xFF91AAC4),fontSize=12.sp,
     modifier=Modifier.padding(top=if(landscape)10.dp else 18.dp))
   }
  }
 } else if(selected=="activity") {
  ActivityFeatureScreen(onBack={selected=null},pairCode=pairCode,onPairCodeHandled=onPairCodeHandled)
 } else if(selected=="voltes") {
  VoltesFeatureScreen(onBack={selected=null})
 } else if(selected=="weather") {
  WeatherFeatureScreen(onBack={selected=null})
 } else if(selected=="reminders") {
  RemindersFeatureScreen(onBack={selected=null})
 } else if(selected=="dromologia") {
  DromologiaFeatureScreen(onBack={selected=null})
 } else if(selected=="parking") {
  ParkingFeatureScreen(onBack={selected=null})
 } else if(selected=="tvguide") {
  TvGuideFeatureScreen(onBack={selected=null})
 } else if(selected=="staff") {
  StaffFeatureScreen(onBack={selected=null})
 } else if(selected=="adeies") {
  AdeiesFeatureScreen(onBack={selected=null})
 } else if(selected=="games") {
  GamesFeatureScreen(onBack={selected=null})
 } else if(selected=="apothiki") {
  ApothikiFeatureScreen(onBack={selected=null})
 } else if(selected=="predictions") {
  PredictionsFeatureScreen(onBack={selected=null})
 } else if(selected=="admin") {
  AdminFeatureScreen(onBack={selected=null})
 } else {
  val entry=appEntries.first { it.id==selected }
  Column(Modifier.fillMaxSize().padding(24.dp),verticalArrangement=Arrangement.spacedBy(20.dp)) {
   Text("‹  Όλες οι εφαρμογές",color=Color(0xFF75B7FF),modifier=Modifier.clickable { selected=null })
   Text(entry.title,color=Color.White,fontSize=25.sp,fontWeight=FontWeight.Bold)
   Text("Η native ενότητα προετοιμάζεται.",color=Color(0xFFB8C7D9),fontSize=15.sp)
  }
 }
}
