package com.seemsfunny.applications.feature.admin

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private data class AdminRepo(val name:String,val pushedAt:String,val url:String)
private fun adminGitHubRepos():List<AdminRepo>{
 val connection=(URL("https://api.github.com/users/seemsfunny21/repos?per_page=100&sort=pushed").openConnection() as HttpURLConnection).apply{
  requestMethod="GET";connectTimeout=10000;readTimeout=15000
  setRequestProperty("Accept","application/vnd.github+json")
  setRequestProperty("User-Agent","SeemsFunny-Android")
 }
 try{
  val code=connection.responseCode
  val raw=(if(code in 200..299)connection.inputStream else connection.errorStream)?.bufferedReader(Charsets.UTF_8)?.use{it.readText()}.orEmpty()
  if(code !in 200..299)throw IllegalStateException("GitHub HTTP "+code)
  val array=JSONArray(raw)
  return (0 until array.length()).mapNotNull{index->
   val item=array.optJSONObject(index)?:return@mapNotNull null
   if(item.optBoolean("archived"))return@mapNotNull null
   val name=item.optString("name")
   if(name.isBlank())null else AdminRepo(name,item.optString("pushed_at"),item.optString("html_url"))
  }
 }finally{connection.disconnect()}
}

private val adminPanel=Color(0xFF163C68)
private val adminBackground=Brush.radialGradient(listOf(Color(0xFF193D68),Color(0xFF071426)))
private val adminAccent=Color(0xFF80B8FF)
private val adminMuted=Color(0xFFE1EDFF)
private val adminBases=listOf("https://zrbmsziipzabnniqcpav.supabase.co","https://oikcdjnxkmgrpyedxera.supabase.co")
private val adminLabels=listOf("Κεντρική βάση","Δρομολόγια / Αποθήκη")
private val adminJobs=listOf("project-maintenance-cron-retention","project-maintenance-daily-health","project-maintenance-daily-integrity","project-maintenance-safe-nightly")
private val adminJobLabels=mapOf(
 "project-maintenance-cron-retention" to "Καθαρισμός logs",
 "project-maintenance-daily-health" to "Ημερήσια υγεία",
 "project-maintenance-daily-integrity" to "Ημερήσια ακεραιότητα",
 "project-maintenance-safe-nightly" to "Ασφαλής νυχτερινή συντήρηση"
)
private val adminCheckLabels=mapOf(
 "ledger_balance_discrepancies" to "Διαφορές λογιστικού υπολοίπου",
 "negative_prediction_balances" to "Αρνητικά υπόλοιπα Προβλέψεων",
 "negative_cycling_balances" to "Αρνητικά υπόλοιπα Ποδηλασίας",
 "negative_round_amounts" to "Αρνητικά ποσά παρτίδων",
 "stale_open_rounds" to "Παλιές ανοιχτές παρτίδες",
 "duplicate_official_credits" to "Διπλές επιβραβεύσεις",
 "invalid_predictions_season_count" to "Σεζόν Προβλέψεων",
 "invalid_cycling_season_count" to "Σεζόν Ποδηλασίας",
 "duplicate_active_driver_days" to "Διπλοί οδηγοί",
 "invalid_route_duration" to "Μη έγκυροι χρόνοι",
 "invalid_leave_dates" to "Μη έγκυρες άδειες",
 "invalid_warehouse_revision" to "Ακεραιότητα αποθήκης"
)
private fun adminPost(base:String,body:JSONObject):JSONObject{
 val c=(URL(base+"/functions/v1/system-maintenance").openConnection() as HttpURLConnection).apply{
  requestMethod="POST";connectTimeout=12000;readTimeout=35000;doOutput=true
  setRequestProperty("Content-Type","application/json")
  setRequestProperty("Cache-Control","no-store")
 }
 try{
  c.outputStream.use{it.write(body.toString().toByteArray(Charsets.UTF_8))}
  val code=c.responseCode
  val raw=(if(code in 200..299)c.inputStream else c.errorStream)?.bufferedReader(Charsets.UTF_8)?.use{it.readText()}.orEmpty()
  val result=try{JSONObject(raw)}catch(_:Exception){JSONObject()}
  if(code !in 200..299||!result.optBoolean("ok"))throw IllegalStateException(result.optString("error","HTTP "+code))
  return result
 }finally{c.disconnect()}
}
private fun adminBytes(value:Long):String=String.format(Locale.forLanguageTag("el-GR"),"%.1f MB",value/1_000_000.0)
private fun adminDate(value:String):String=try{val d=SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss",Locale.ROOT).apply{timeZone=TimeZone.getTimeZone("UTC")}.parse(value.substringBefore("."))?:Date();SimpleDateFormat("d/M HH:mm",Locale.forLanguageTag("el-GR")).apply{timeZone=TimeZone.getTimeZone("Europe/Athens")}.format(d)}catch(_:Exception){value.ifBlank{"Δεν έχει εκτελεστεί"}}

@Composable
fun AdminFeatureScreen(onBack:()->Unit){
 val scope= rememberCoroutineScope()
 val context=LocalContext.current
 var password by remember{mutableStateOf("")}
 var token by remember{mutableStateOf("")}
 var states by remember{mutableStateOf(listOf<JSONObject?>(null,null))}
 var errors by remember{mutableStateOf(listOf("",""))}
 var loading by remember{mutableStateOf(false)}
 var message by remember{mutableStateOf("")}
 var expanded by remember{mutableStateOf(setOf<Int>())}
 var backupMessage by remember{mutableStateOf("Αναμονή ελέγχου αντιγράφου.")}
 var backupConfirmed by remember{mutableStateOf(false)}
 var backupChecked by remember{mutableStateOf(setOf<String>())}
 var backupBusy by remember{mutableStateOf(false)}
 var githubRepos by remember{mutableStateOf(emptyList<AdminRepo>())}
 var githubMessage by remember{mutableStateOf("Δεν έχουν ελεγχθεί.")}
 var githubLoading by remember{mutableStateOf(false)}

 fun run(action:String){
  if(token.isBlank()||loading)return
  loading=true;message=when(action){"check"->"Πλήρης έλεγχος σε εξέλιξη…";"repair"->"Εκτελείται η ασφαλής συντήρηση…";else->"Ανανέωση κατάστασης…"}
  scope.launch{
   val newStates=states.toMutableList();val newErrors=errors.toMutableList()
   for(i in adminBases.indices){
    try{
     val response=withContext(Dispatchers.IO){adminPost(adminBases[i],JSONObject().put("action",action).put("adminToken",token))}
     newStates[i]=response.optJSONObject("data")?:response
     newErrors[i]=""
    }catch(e:Exception){newErrors[i]=e.message?:"Αποτυχία επικοινωνίας"}
   }
   states=newStates.toList();errors=newErrors.toList()
   message=if(newErrors.all{it.isBlank()})when(action){"check"->"Ο πλήρης έλεγχος ολοκληρώθηκε.";"repair"->"Η ασφαλής συντήρηση ολοκληρώθηκε." ;else->"Η κατάσταση ενημερώθηκε."}else "Υπάρχουν βάσεις που δεν απάντησαν. Δες τις λεπτομέρειες."
   loading=false
  }
 }
 fun loadGitHubRepos(){
  if(githubLoading)return
  githubLoading=true;githubMessage="Ανάκτηση δημόσιων αποθετηρίων…"
  scope.launch{
   try{
    githubRepos=withContext(Dispatchers.IO){adminGitHubRepos()}
    githubMessage="Ανακτήθηκαν "+githubRepos.size+" δημόσια αποθετήρια. Η ημερομηνία δείχνει τελευταία ενημέρωση GitHub, όχι επιβεβαιωμένο deployment."
   }catch(e:Exception){githubMessage="Δεν επαληθεύτηκαν οι εκδόσεις: "+(e.message?:"Αποτυχία επικοινωνίας.");githubRepos=emptyList()}
   githubLoading=false
  }
 }
 fun backupStatus(confirm:Boolean=false){
  if(token.isBlank()||backupBusy)return
  backupBusy=true
  scope.launch{
   try{
    val response=withContext(Dispatchers.IO){
     adminPost(adminBases[0],JSONObject().put("action",if(confirm)"backup_confirm" else "backup_status").put("adminToken",token))
    }
    val data=response.optJSONObject("data")?:response
    val confirmedAt=data.optString("confirmed_at").takeIf{it.isNotBlank()&&it!="null"}
    backupConfirmed=confirmedAt!=null
    backupMessage=if(confirmedAt!=null)"Επιβεβαιωμένο αντίγραφο: "+adminDate(confirmedAt)
     else "Εκκρεμεί το εβδομαδιαίο αντίγραφο ("+data.optString("sunday").ifBlank{"Κυριακή"}+")."
    if(backupConfirmed)backupChecked=emptySet()
   }catch(e:Exception){backupMessage="Δεν επιβεβαιώθηκε: "+(e.message?:"Αποτυχία επικοινωνίας.")}
   backupBusy=false
  }
 }
 fun login(){
  if(loading||password.isBlank())return
  loading=true;message="Έλεγχος διαπιστευτηρίων…"
  scope.launch{
   try{
    val response=withContext(Dispatchers.IO){adminPost(adminBases[0],JSONObject().put("action","login").put("password",password))}
    val received=response.optString("adminToken")
    check(received.matches(Regex("^[a-f0-9]{64}$"))){ "Μη έγκυρο διακριτικό διαχειριστή." }
    token=received;password="";message="Σύνδεση επιτυχής."
    loading=false
    run("status")
    backupStatus()
   }catch(e:Exception){message=e.message?:"Αποτυχία σύνδεσης.";loading=false}
  }
 }
 Column(Modifier.fillMaxSize().background(adminBackground).verticalScroll(rememberScrollState()).padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
   Column{Text("Διαχείριση συστήματος",color=Color.White,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold);Text("Υγεία εφαρμογών · Συντήρηση",color=adminMuted,fontSize=11.sp)}
   NativeBackButton(onClick = onBack)
  }
  if(token.isBlank()){
   NativeCard(){
    Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
     Text("Σύνδεση διαχειριστή",color=Color.White,style=MaterialTheme.typography.titleMedium)
     Text("Σύνδεση με τον προσωπικό κωδικό διαχείρισης. Το διακριτικό παραμένει μόνο στη μνήμη της εφαρμογής.",color=adminMuted,fontSize=11.sp)
     OutlinedTextField(value=password,onValueChange={password=it.take(15)},label={Text("PIN ή κωδικός")},singleLine=true,visualTransformation=PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFFF4F9FF), unfocusedTextColor = Color(0xFFF4F9FF),
                    focusedContainerColor = Color(0xFF071A31), unfocusedContainerColor = Color(0xFF071A31),
                    focusedBorderColor = Color(0xFFA9DEFF), unfocusedBorderColor = Color(0x7A5DA8F2),
                    focusedLabelColor = Color(0xFFA9DEFF), unfocusedLabelColor = Color(0xFFA9DEFF),
                    cursorColor = Color(0xFFA9DEFF)
                ))
     Button(onClick={login()},enabled=!loading&&password.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text(if(loading)"Σύνδεση…" else "Σύνδεση")}
    }
   }
  }else{
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
    OutlinedButton(onClick={ run("status"); backupStatus() },enabled=!loading,modifier=Modifier.weight(1f)){Text("Ανανέωση")}
    Button(onClick={run("check")},enabled=!loading,modifier=Modifier.weight(1f)){Text("Πλήρης έλεγχος")}
   }
   Button(onClick={run("repair")},enabled=!loading,modifier=Modifier.fillMaxWidth()){Text(if(loading)"Εργασία σε εξέλιξη…" else "Ασφαλής συντήρηση")}
   states.forEachIndexed{index,data->
    NativeCard(){
     Column(Modifier.fillMaxWidth().padding(11.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
      Text(adminLabels[index],color=Color.White,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
      if(errors[index].isNotBlank())Text(errors[index],color=Color(0xFFFFB4AB),fontSize=11.sp)
      if(data==null&&errors[index].isBlank())Text("Δεν έχει φορτωθεί κατάσταση.",color=adminMuted)
      if(data!=null){
       val pct=data.optDouble("capacity_percent",Double.NaN)
       Text(if(pct.isFinite())String.format(Locale.US,"%.2f%% χωρητικότητα",pct) else "Χωρητικότητα μη διαθέσιμη",color=if(pct>=95)Color(0xFFFF8A80) else if(pct>=70)Color(0xFFFFD180) else adminAccent,fontWeight=FontWeight.Bold)
       Text(adminBytes(data.optLong("database_bytes"))+" / 500 MB",color=adminMuted,fontSize=11.sp)
       val jobs=data.optJSONArray("jobs")?:JSONArray()
       val active=(0 until jobs.length()).count{jobs.optJSONObject(it)?.optBoolean("active")==true}
       val failures=data.optJSONArray("failures")?:JSONArray()
       val failureCount=(0 until failures.length()).sumOf{failures.optJSONObject(it)?.optInt("count")?:0}
       val integrity=data.optJSONObject("integrity")
       Text("Cron ενεργά: "+active+" · Αποτυχίες: "+failureCount,color=Color.White,fontSize=12.sp)
       Text("Ακεραιότητα: "+(integrity?.optInt("issue_count")?.toString()?: "Άγνωστη"),color=if((integrity?.optInt("issue_count")?:0)>0)Color(0xFFFF8A80) else adminAccent,fontSize=12.sp)
       Text("Έλεγχος υγείας: "+adminDate(data.optJSONObject("health")?.optString("checked_at").orEmpty()),color=adminMuted,fontSize=10.sp)
       Text("Τελευταία ανάγνωση: "+adminDate(data.optString("checked_at")),color=adminMuted,fontSize=10.sp)
       TextButton(onClick={expanded=if(index in expanded)expanded-index else expanded+index}){Text(if(index in expanded)"Απόκρυψη λεπτομερειών" else "Εργασίες και ευρήματα")}
       if(index in expanded){
        for(name in adminJobs){
         val job=(0 until jobs.length()).mapNotNull{jobs.optJSONObject(it)}.firstOrNull{it.optString("name")==name}
         Text((adminJobLabels[name]?:name)+": "+when{job==null->"Λείπει";!job.optBoolean("active")->"Ανενεργή";job.optInt("failed_24h")>0->"Αποτυχίες "+job.optInt("failed_24h");else->"Ενεργή"},color=if(job==null||!job.optBoolean("active"))Color(0xFFFF8A80) else adminMuted,fontSize=11.sp)
        }
        val checks=integrity?.optJSONObject("checks")?:JSONObject()
        checks.keys().forEach{key->val value=checks.optInt(key);if(value>0)Text((adminCheckLabels[key]?:key)+": "+value,color=Color(0xFFFF8A80),fontSize=11.sp)}
        val history=data.optJSONArray("maintenance_history")?:JSONArray()
        Text("Ιστορικό συντήρησης: "+history.length()+" εγγραφές",color=adminMuted,fontSize=11.sp)
        for(h in 0 until history.length()){
         val entry=history.optJSONObject(h)?:continue
         val successful=entry.optBoolean("success")
         Text(
          adminDate(entry.optString("finished_at"))+" · "+(if(entry.optString("source")=="automatic")"Αυτόματη" else "Χειροκίνητη")+" · "+(if(successful)"ΟΚ" else "Αποτυχία"),
          color=if(successful)adminAccent else Color(0xFFFF8A80),fontSize=10.sp,fontWeight=FontWeight.SemiBold
         )
         val counters=entry.optJSONObject("counters")?:JSONObject()
         counters.keys().forEach{key->Text(key.replace('_',' ')+": "+counters.optInt(key),color=adminMuted,fontSize=10.sp)}
         val findings=entry.optJSONArray("findings")?:JSONArray()
         for(k in 0 until findings.length()){
          val finding=findings.optJSONObject(k)?:continue
          val problem=when(finding.optString("problem")){"missing"->"Λείπει";"inactive"->"Ανενεργή";"changed"->"Αλλαγή";"duplicate"->"Διπλή";"rolled_back"->"Ακυρώθηκαν αλλαγές";else->finding.optString("problem")}
          Text((adminJobLabels[finding.optString("name")]?:finding.optString("name"))+": "+problem,color=Color(0xFFFFB4AB),fontSize=10.sp)
         }
        }
       }
      }
     }
    }
   }
   NativeCard(){
    Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
     Text("Εφαρμογές και εκδόσεις GitHub",color=Color.White,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
     Button(onClick={loadGitHubRepos()},enabled=!githubLoading,modifier=Modifier.fillMaxWidth()){Text(if(githubLoading)"Ανάκτηση…" else "Εκδόσεις GitHub")}
     Text(githubMessage,color=adminMuted,fontSize=10.sp)
     githubRepos.forEach{repo->
      Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
       TextButton(onClick={context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(repo.url)))}){Text(repo.name)}
       Text(adminDate(repo.pushedAt),color=adminMuted,fontSize=10.sp)
      }
     }
    }
   }
   NativeCard(){
    Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
     Text("Πλήρες Backup / Restore",color=Color.White,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
     Text(backupMessage,color=if(backupConfirmed)adminAccent else Color(0xFFFFD180),fontSize=11.sp)
     Text("Επιβεβαίωση εβδομαδιαίου αντιγράφου",color=Color.White,fontWeight=FontWeight.SemiBold)
     Text("Επίλεξε τα παρακάτω μόνο αφού αποθηκεύσεις και ελέγξεις τα αντίγραφα στον υπολογιστή σου.",color=adminMuted,fontSize=11.sp)
     val parts=listOf("sql" to "Και οι δύο βάσεις SQL","storage" to "Αρχεία Storage και Edge Functions","github" to "Κώδικας GitHub και ασφαλής φύλαξη ρυθμίσεων")
     parts.forEach{(key,label)->
      Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
       Checkbox(checked=key in backupChecked,onCheckedChange={checked->backupChecked=if(checked)backupChecked+key else backupChecked-key},enabled=!backupBusy&&!backupConfirmed)
       Text(label,color=Color.White,fontSize=12.sp)
      }
     }
     Button(onClick={backupStatus(true)},enabled=!backupBusy&&!backupConfirmed&&backupChecked.size==parts.size,modifier=Modifier.fillMaxWidth()){
      Text(if(backupBusy)"Έλεγχος…" else "Επιβεβαίωση αντιγράφου")
     }
     Text("Χειροκίνητη επιβεβαίωση — δεν ελέγχονται αυτόματα τα αρχεία του υπολογιστή.",color=adminMuted,fontSize=10.sp)
     Text("Για πλήρες αντίγραφο απαιτούνται SQL και των δύο βάσεων, Storage, Edge Functions, ρυθμίσεις/μυστικά σε ασφαλή φύλαξη και αντίγραφα GitHub. Φύλαξη εκτός Supabase και όχι σε δημόσιο repository.",color=adminMuted,fontSize=10.sp)
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
      TextButton(onClick={context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://supabase.com/docs/guides/platform/backups")))}){Text("Οδηγίες Backup")}
      TextButton(onClick={context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://supabase.com/docs/guides/platform/migrating-within-supabase")))}){Text("Οδηγίες Restore")}
     }
     TextButton(onClick={context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/seemsfunny21?tab=repositories")))}){Text("Κώδικας GitHub")}
    }
   }
   TextButton(onClick={token="";states=listOf(null,null);errors=listOf("","");backupConfirmed=false;backupChecked=emptySet();backupMessage="Αναμονή ελέγχου αντιγράφου.";message="Αποσυνδέθηκες."},modifier=Modifier.fillMaxWidth()){Text("Αποσύνδεση")}
  }
  Text(message,color=if(message.contains("ολοκληρώθηκε")||message.contains("επιτυχής"))adminAccent else adminMuted,fontSize=11.sp)
  Text("© 2026 seemsfunny",color=adminMuted,fontSize=10.sp,modifier=Modifier.fillMaxWidth())
 }
}
