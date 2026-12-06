package com.seemsfunny.applications
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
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
import com.seemsfunny.applications.feature.activity.ActivityFeatureScreen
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
import gr.seemsfunny.activitybridge.NativeAuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.platform.LocalContext
import com.seemsfunny.applications.feature.voltes.VoltesFeatureScreen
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
 private var incomingModule by mutableStateOf<String?>(null)
 private var availableRelease by mutableStateOf<ReleaseInfo?>(null)
 private var updateStatus by mutableStateOf("")
 private var downloading by mutableStateOf(false)
 private val worker = Executors.newSingleThreadExecutor()
 private val mainHandler = Handler(Looper.getMainLooper())

 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  incomingPairCode = extractPairCode(intent)
  incomingModule = extractModule(intent)
  checkForUpdate()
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
    Box {
     Surface(Modifier.fillMaxSize(), color = Color(0xFF071426)) {
      ApplicationsHome(incomingPairCode, incomingModule, { incomingPairCode = null }, { incomingModule = null })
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
  super.onNewIntent(intent); setIntent(intent); incomingPairCode = extractPairCode(intent); incomingModule = extractModule(intent)
 }
 private fun extractModule(intent: Intent?): String? {
  val raw = intent?.getStringExtra("open_module")?.lowercase() ?: return null
  val module = when (raw) { "douleia" -> "dromologia"; "reminder" -> "reminders"; else -> raw }
  return module.takeIf { id -> appEntries.any { it.id == id } }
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

@Composable
private fun ApplicationsHome(pairCode:String?,module:String?,onPairCodeHandled:()->Unit,onModuleHandled:()->Unit) {
 val context = LocalContext.current
 val scope = rememberCoroutineScope()
 var selected by rememberSaveable { mutableStateOf(module ?: if(pairCode!=null) "activity" else null) }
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
  Column(
   Modifier.fillMaxSize()
    .background(Brush.verticalGradient(listOf(Color(0xFF193D68), Color(0xFF0D2542), bg)))
    .padding(horizontal=14.dp, vertical=22.dp),
   horizontalAlignment=Alignment.CenterHorizontally
  ) {
   Column(horizontalAlignment=Alignment.CenterHorizontally, modifier=Modifier.padding(bottom=22.dp)) {
    Box(
     Modifier.size(58.dp).shadow(12.dp, RoundedCornerShape(17.dp))
      .clip(RoundedCornerShape(17.dp))
      .background(Color(0xFF071426)).padding(6.dp)
    ) {
     Column(Modifier.fillMaxSize(), verticalArrangement=Arrangement.spacedBy(3.dp)) {
      Row(Modifier.weight(1f), horizontalArrangement=Arrangement.spacedBy(3.dp)) {
       Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(Color(0xFF164067)), contentAlignment=Alignment.Center) { Text("🚴",fontSize=15.sp) }
       Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(Color(0xFF123A69)), contentAlignment=Alignment.Center) { Text("🚌",fontSize=15.sp) }
      }
      Row(Modifier.weight(1f), horizontalArrangement=Arrangement.spacedBy(3.dp)) {
       Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(Color(0xFF4B3928)), contentAlignment=Alignment.Center) { Text("⏰",fontSize=15.sp) }
       Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(Color(0xFF362A62)), contentAlignment=Alignment.Center) { Text("✕",color=Color(0xFFDCACFF),fontSize=17.sp,fontWeight=FontWeight.Bold) }
      }
     }
    }
    Spacer(Modifier.height(13.dp))
    Text("Οι εφαρμογές μου",color=Color(0xFFF4F9FF),fontSize=28.sp,fontWeight=FontWeight.Bold)
   }
   LazyVerticalGrid(
    columns=GridCells.Fixed(3),
    modifier=Modifier.fillMaxWidth().weight(1f),
    contentPadding=PaddingValues(bottom=10.dp),
    horizontalArrangement=Arrangement.spacedBy(10.dp),
    verticalArrangement=Arrangement.spacedBy(10.dp)
   ) {
    items(appEntries,key={it.id}) { entry ->
     Column(
      Modifier.fillMaxWidth().heightIn(min=112.dp)
       .shadow(7.dp,cardShape)
       .clip(cardShape)
       .background(Brush.linearGradient(listOf(Color(0xFF163C68),Color(0xFF0A2442))))
       .border(1.dp,Color(0x7A5DA8F2),cardShape)
       .clickable { selected=entry.id }
       .padding(horizontal=3.dp,vertical=13.dp),
      horizontalAlignment=Alignment.CenterHorizontally,
      verticalArrangement=Arrangement.spacedBy(11.dp,Alignment.CenterVertically)
     ) {
      Box(
       Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
        .background(Brush.linearGradient(listOf(Color(0xFF205A89),Color(0xFF10375D))))
        .border(1.dp,Color(0x6682C6FF),RoundedCornerShape(14.dp)),
       contentAlignment=Alignment.Center
      ) { Text(entry.icon,fontSize=26.sp) }
      Text(entry.title,color=Color(0xFFF4F9FF),fontWeight=FontWeight.SemiBold,fontSize=13.sp,lineHeight=16.sp,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
     }
    }
   }
   Text("© 2026  seemsfunny",color=Color(0xFF91AAC4),fontSize=12.sp,modifier=Modifier.padding(top=10.dp))
  }
 } else if(selected=="activity") {
  ActivityFeatureScreen(onBack={selected=null},pairCode=pairCode,onPairCodeHandled=onPairCodeHandled)
 } else if(selected=="voltes") {
  VoltesFeatureScreen(onBack={selected=null})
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