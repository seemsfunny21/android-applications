package com.seemsfunny.applications.feature.apothiki

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seemsfunny.applications.feature.staff.WorkDirectoryClient
import com.seemsfunny.applications.feature.staff.WorkDirectoryLoginScreen
import com.seemsfunny.applications.feature.staff.WorkSnapshot
import com.seemsfunny.applications.feature.staff.WorkStaff
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Calendar
import java.util.Locale
import java.text.Normalizer
import java.util.TimeZone
import java.time.LocalDate
import java.time.YearMonth

private val panel=Color(0xFF123A64)
private val apothikiBackground=Brush.linearGradient(listOf(Color(0xFF040E1B),Color(0xFF08182D),Color(0xFF061327)))
private val accent=Color(0xFF80B8FF)
private val muted=Color(0xFFE1EDFF)
internal data class Task(val key:String,val title:String,val icon:String,val area:Boolean)
internal val tasks=listOf(
 Task("freezer","Κατάψυξη","🧊",true),Task("other","Άλλοι χώροι","📦",true),
 Task("dry","Ξηρό","🏬",true),Task("chill","Συντήρηση","❄️",true),
 Task("orders","Παραγγελίες","📋",false),Task("receiving","Παραλαβή","🚚",false),
 Task("putaway","Τακτοποίηση","📦",false),Task("ioniki","Ιονική","📦",false),Task("creta","Creta Farm","📦",false)
)
private val routes=listOf("Α","Β","Γ","Δ")
private val putawayDefaults=listOf("Ιονική","Ιονική παρακαταθήκη","Creta Farm","Βιοσαλ","Βικρε","Θύρα","Μέγα γύρος","Magma Carta")
internal const val PUTAWAY_PREFIX="@put:"
private fun putawayNames(snapshot:JSONObject?):List<String>{
 val names=linkedSetOf<String>().apply{addAll(putawayDefaults)}
 val days=snapshot?.optJSONObject("days")?:return names.toList()
 val dayKeys=days.keys()
 while(dayKeys.hasNext()){
  val record=days.optJSONObject(dayKeys.next())?:continue
  listOf("entries","skipped").forEach{section->
   val category=record.optJSONObject(section)?.optJSONObject("putaway")?:return@forEach
   val keys=category.keys()
   while(keys.hasNext()){
    val key=keys.next()
    if(key.startsWith(PUTAWAY_PREFIX))names.add(key.removePrefix(PUTAWAY_PREFIX))
   }
  }
 }
 return names.toList()
}
private const val LOCAL="seemsfunny.apothiki.native"
private fun today()=SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).apply{timeZone=TimeZone.getTimeZone("Europe/Athens")}.format(Date())
private fun athensClock(timestamp:Long)=SimpleDateFormat("HH:mm",Locale.ROOT).apply{timeZone=TimeZone.getTimeZone("Europe/Athens")}.format(Date(timestamp))
private fun dateLabel(v:String)=try{val d=SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).apply{timeZone=TimeZone.getTimeZone("UTC")}.parse(v)?:Date();SimpleDateFormat("EEE d MMM yyyy",Locale.forLanguageTag("el-GR")).apply{timeZone=TimeZone.getTimeZone("Europe/Athens")}.format(d)}catch(_:Exception){v}
private fun shiftDate(v:String,n:Int):String{val c=Calendar.getInstance(TimeZone.getTimeZone("Europe/Athens"));c.time=SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).apply{timeZone=TimeZone.getTimeZone("UTC")}.parse(v)?:Date();c.add(Calendar.DAY_OF_MONTH,n);return SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).apply{timeZone=TimeZone.getTimeZone("Europe/Athens")}.format(c.time)}
private fun blankSnapshot()=JSONObject().put("version",1).put("days",JSONObject()).put("people",JSONObject()).put("plans",JSONObject().put("winter",JSONObject()).put("summer",JSONObject())).put("weeklyHistory",JSONArray()).put("season","winter")
private fun selected(snapshot:JSONObject?,day:String,task:Task,route:String):Set<String>{val key=if(task.area||task.key=="putaway")route else "@job";val ids=snapshot?.optJSONObject("days")?.optJSONObject(day)?.optJSONObject("entries")?.optJSONObject(task.key)?.optJSONArray(key)?:return emptySet();return (0 until ids.length()).map{ids.optString(it)}.filter{it.isNotBlank()}.toSet()}
private fun staffAvailable(data:WorkSnapshot?,day:String)=data?.staff.orEmpty().filter{it.active&&it.role in listOf("driver","warehouse","other")}.filter{p->data?.leaves.orEmpty().none{it.staffId==p.id&&it.startDate<=day&&it.endDate>=day}}
private fun normalizedStaffName(value:String)=Normalizer.normalize(value,Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"),"").lowercase(Locale.ROOT).replace('ς','σ')
private fun fixedStaff(data:WorkSnapshot?,firstName:String,day:String):WorkStaff?=
 staffAvailable(data,day).filter{normalizedStaffName(it.name).substringBefore(' ')==normalizedStaffName(firstName)}.singleOrNull()
private fun plannedRoutes(snapshot:JSONObject?,day:String):List<String>{
 if(snapshot==null)return emptyList()
 val record=snapshot.optJSONObject("days")?.optJSONObject(day)
 val explicit=record?.optJSONArray("routes")
 if(explicit!=null)return (0 until explicit.length()).map{explicit.optString(it)}.filter{it.isNotBlank()}.distinct()
 val weekday=runCatching{LocalDate.parse(day).dayOfWeek.value}.getOrDefault(7)
 if(weekday !in 1..5)return emptyList()
 val history=snapshot.optJSONArray("weeklyHistory")
 val revision=history?.let{array->(0 until array.length()).mapNotNull{array.optJSONObject(it)}.filter{it.optString("from")<=day}.maxByOrNull{it.optString("from")}}
 val weekly=revision?.optJSONObject("week")?.optJSONArray(weekday.toString())
 if(weekly!=null)return (0 until weekly.length()).mapNotNull{weekly.optJSONObject(it)}.filter{it.optBoolean("enabled")}.map{it.optString("name")}.filter{it.isNotBlank()}.distinct()
 val season=record?.optString("season")?.takeIf{it in listOf("winter","summer")}?:snapshot.optString("season","winter")
 val extras=snapshot.optJSONObject("plans")?.optJSONObject(season)?.optJSONArray(weekday.toString())?:JSONArray()
 return (routes+(0 until extras.length()).map{extras.optString(it)}).filter{it.isNotBlank()}.distinct()
}

@Composable
fun ApothikiFeatureScreen(onBack:()->Unit){
 val context=LocalContext.current
 val scope= rememberCoroutineScope()
 var staff by remember{mutableStateOf<WorkSnapshot?>(null)}
 var snapshot by remember{mutableStateOf<JSONObject?>(null)}
 var revision by remember{mutableStateOf(0L)}
 var day by remember{mutableStateOf(today())}
 var route by remember{mutableStateOf("Α")}
 var putawayKey by remember{mutableStateOf(PUTAWAY_PREFIX+"Ιονική")}
 var newPutawayTask by remember{mutableStateOf("")}
 var taskKey by remember{mutableStateOf("freezer")}
 var selectedIds by remember{mutableStateOf(setOf<String>())}
 var loading by remember{mutableStateOf(false)}
 var saving by remember{mutableStateOf(false)}
 var message by remember{mutableStateOf("")}
 var confirmSkip by remember{mutableStateOf(false)}
 var refresh by remember{mutableIntStateOf(0)}
 var clockTick by remember{mutableLongStateOf(System.currentTimeMillis())}
 var section by remember{mutableStateOf("picking")}
 var historyMonth by remember{mutableStateOf(today().take(7))}
 var statsPeriod by remember{mutableStateOf("month")}
 var statsGroup by remember{mutableStateOf("pick")}
 val csvLauncher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){uri->
  if(uri!=null)scope.launch{
   try{
    val csv=warehouseCsvExport(warehouseFilteredDays(snapshot,statsPeriod,day),snapshot,staff?.staff.orEmpty())
    withContext(Dispatchers.IO){
     val stream=context.contentResolver.openOutputStream(uri)?:error("Δεν ήταν δυνατή η δημιουργία του αρχείου.")
     stream.bufferedWriter(Charsets.UTF_8).use{it.write(csv)}
    }
    message="✓ Το CSV εξήχθη επιτυχώς."
   }catch(e:Exception){message=e.message?:"Αποτυχία εξαγωγής CSV."}
  }
 }
 LaunchedEffect(day){while(true){clockTick=System.currentTimeMillis();delay(30_000)}}
 LaunchedEffect(refresh){
  if(!WorkDirectoryClient.hasSession(context)){staff=null;snapshot=null;return@LaunchedEffect}
  loading=true
  try{
   staff=WorkDirectoryClient.load(context)
   val remote=WorkDirectoryClient.warehouseRead(context)
   revision=remote.optLong("revision",0L)
   val cloud=remote.optJSONObject("snapshot")
   val local=context.getSharedPreferences(LOCAL,Context.MODE_PRIVATE).getString("snapshot",null)
   snapshot=cloud?:if(local!=null)try{JSONObject(local)}catch(_:Exception){blankSnapshot()}else blankSnapshot()
   message=if(revision>0)"Κοινό ιστορικό · έκδοση "+revision else if(staff?.isAdmin==true)"Έτοιμο για αρχική δημιουργία κοινού ιστορικού." else "Δεν υπάρχει κοινό ιστορικό. Χρειάζεται αρχική δημιουργία από Admin."
   selectedIds=selected(snapshot,day,tasks.first{it.key==taskKey},if(taskKey=="putaway")putawayKey else route)
  }catch(e:Exception){staff=null;message=e.message?:"Δεν φορτώθηκαν τα δεδομένα."}
  loading=false
 }
 val data=staff
 if(data==null){WorkDirectoryLoginScreen(onBack=onBack){refresh++};return}
 val task=tasks.first{it.key==taskKey}
 val selectionKey=if(task.key=="putaway")putawayKey else route
 val existing=selected(snapshot,day,task,selectionKey)
 val entryKey=if(task.area)route else if(task.key=="putaway")putawayKey else "@job"
 val routeOptions=plannedRoutes(snapshot,day)
 val isSkipped=snapshot?.optJSONObject("days")?.optJSONObject(day)?.optJSONObject("skipped")?.optJSONObject(task.key)?.optBoolean(entryKey)==true
 val weekday=runCatching{LocalDate.parse(day).dayOfWeek.value}.getOrDefault(7)
 val maxSelection=if(task.key=="creta"&&weekday in listOf(1,4))1 else 2
 val minSelection=if(task.key=="creta")maxSelection else 1
 val routeStartAllowed=!task.area||day<today()||(day==today()&&athensClock(clockTick)>="09:00")
 val taskAvailable=(if(task.area)routeOptions.isNotEmpty()&&routeStartAllowed else weekday in 1..5&&(task.key!="ioniki"||weekday==3)&&(task.key!="creta"||weekday<=4))
 val requiredFixed=if(day==today())when(task.key){"receiving"->fixedStaff(data,"Θωμάς",day);"creta"->fixedStaff(data,"Νίκος",day);else->null}else null
 val putawayDefault=if(task.key=="putaway"&&putawayKey.startsWith(PUTAWAY_PREFIX))fixedStaff(data,"Θωμάς",day)else null
 val canSave=selectedIds.size>=minSelection||existing.isNotEmpty()||(task.key=="putaway"&&putawayDefault!=null)
 val canEdit=taskAvailable&&(data.isAdmin || (revision>0L && existing.isEmpty() && !isSkipped))
 val availablePeople=staffAvailable(data,day)
 val availableIds=availablePeople.map{it.id}.toSet()
 val people=data.staff.filter{it.id in selectedIds||it.id in availableIds}
 val allHistoryDays=mutableListOf<Pair<String,JSONObject>>()
 snapshot?.optJSONObject("days")?.let{dayObject->
  val keys=dayObject.keys()
  while(keys.hasNext()){
   val key=keys.next()
   val value=dayObject.optJSONObject(key)?:continue
   if(value.optJSONObject("entries")?.length()?.let{it>0}==true||value.optJSONObject("skipped")?.length()?.let{it>0}==true)allHistoryDays.add(key to value)
  }
 }
 val historyDays=allHistoryDays.filter{it.first.startsWith(historyMonth)}.sortedByDescending{it.first}
 val todayDate=runCatching{LocalDate.parse(day)}.getOrDefault(LocalDate.parse(today()))
 val statsDays=allHistoryDays.filter{(date,_)->
  val d=runCatching{LocalDate.parse(date)}.getOrNull()?:return@filter false
  when(statsPeriod){
   "day"->d==todayDate
   "week"->d>=todayDate.with(java.time.DayOfWeek.MONDAY)&&d<=todayDate.with(java.time.DayOfWeek.MONDAY).plusDays(6)
   "month"->d.year==todayDate.year&&d.monthValue==todayDate.monthValue
   "year"->d.year==todayDate.year
   else->true
  }
 }
 val statsTasks=tasks.filter{if(statsGroup=="pick")it.area else !it.area}
 val statsRows=warehouseStats(statsDays,data.staff,statsTasks)
 fun selectTask(key:String){
  taskKey=key
  val nextTask=tasks.first{it.key==key}
  val saved=selected(snapshot,day,nextTask,if(key=="putaway")putawayKey else route)
  val fixed=if(day==today())when(key){"receiving"->fixedStaff(data,"Θωμάς",day);"creta"->fixedStaff(data,"Νίκος",day);else->null}else null
  selectedIds=if(saved.isEmpty()&&fixed!=null)setOf(fixed.id)else saved
 }
 fun selectPutaway(value:String){putawayKey=value;selectedIds=selected(snapshot,day,task,value);newPutawayTask=""}
 fun selectRoute(value:String){
  route=value
  val saved=selected(snapshot,day,task,value)
  val fixed=if(day==today())when(taskKey){"receiving"->fixedStaff(data,"Θωμάς",day);"creta"->fixedStaff(data,"Νίκος",day);else->null}else null
  selectedIds=if(saved.isEmpty()&&fixed!=null)setOf(fixed.id)else saved
 }
 fun selectDay(value:String){
  day=value
  val options=plannedRoutes(snapshot,value)
  if(route !in options&&options.isNotEmpty())route=options.first()
  val nextTask=tasks.first{it.key==taskKey}
  val saved=selected(snapshot,value,nextTask,if(taskKey=="putaway")putawayKey else route)
  val fixed=if(value==today())when(taskKey){"receiving"->fixedStaff(data,"Θωμάς",value);"creta"->fixedStaff(data,"Νίκος",value);else->null}else null
  selectedIds=if(saved.isEmpty()&&fixed!=null)setOf(fixed.id)else saved
 }
 fun skipTask(force:Boolean=false){
  if(saving||loading||!canEdit)return
  if(existing.isNotEmpty()&&!force){confirmSkip=true;return}
  val updated=JSONObject((snapshot?:blankSnapshot()).toString())
  val days=updated.optJSONObject("days")?:JSONObject().also{updated.put("days",it)}
  val record=days.optJSONObject(day)?:JSONObject().put("season",updated.optString("season","winter")).put("routes",JSONArray(routeOptions)).put("entries",JSONObject()).also{days.put(day,it)}
  val entries=record.optJSONObject("entries")?:JSONObject().also{record.put("entries",it)}
  entries.optJSONObject(task.key)?.let{category->category.remove(entryKey);if(category.length()==0)entries.remove(task.key)}
  val skipped=record.optJSONObject("skipped")?:JSONObject().also{record.put("skipped",it)}
  val skippedCategory=skipped.optJSONObject(task.key)?:JSONObject().also{skipped.put(task.key,it)}
  skippedCategory.put(entryKey,true)
  val names=updated.optJSONObject("people")?:JSONObject().also{updated.put("people",it)}
  data.staff.forEach{names.put(it.id,it.name)}
  if(!updated.has("plans"))updated.put("plans",JSONObject().put("winter",JSONObject()).put("summer",JSONObject()))
  if(!updated.has("weeklyHistory"))updated.put("weeklyHistory",JSONArray())
  updated.put("version",1)
  saving=true;message="Αποθήκευση…"
  scope.launch{
   try{
    if(revision==0L&&!data.isAdmin)error("Μόνο ο Admin μπορεί να δημιουργήσει το αρχικό κοινό ιστορικό.")
    val result=WorkDirectoryClient.warehouseWrite(context,revision,updated)
    revision=result.optLong("revision",revision+1);snapshot=updated;selectedIds=emptySet()
    context.getSharedPreferences(LOCAL,Context.MODE_PRIVATE).edit().putString("snapshot",updated.toString()).apply()
    message="✓ Καταχωρίστηκε: Δεν χρειάστηκε.";confirmSkip=false
   }catch(e:Exception){message=e.message?:"Αποτυχία συγχρονισμού."}
   saving=false
  }
 }
 fun persist(){
  if(saving||loading)return
  val idsToSave=selectedIds.toMutableSet()
  if(task.key=="putaway"&&idsToSave.isEmpty()&&existing.isEmpty()){
   val fallback=putawayDefault
   if(fallback==null){message="Ο Θωμάς δεν είναι διαθέσιμος. Επίλεξε αντικαταστάτη.";return}
   idsToSave.add(fallback.id)
  }
  if(requiredFixed!=null&&requiredFixed.id !in idsToSave){message="Το σταθερό πόστο πρέπει να περιλαμβάνει "+requiredFixed.name+".";return}
  if(idsToSave.size<minSelection){message="Απαιτούνται "+minSelection+" άτομα για αυτή την εργασία.";return}
  if(idsToSave.size>maxSelection){message="Επιτρέπονται έως "+maxSelection+" άτομα.";return}
  val updated=JSONObject((snapshot?:blankSnapshot()).toString())
  val days=updated.optJSONObject("days")?:JSONObject().also{updated.put("days",it)}
  val record=days.optJSONObject(day)?:JSONObject().put("season",updated.optString("season","winter")).put("routes",JSONArray(routeOptions)).put("entries",JSONObject()).also{days.put(day,it)}
  val entries=record.optJSONObject("entries")?:JSONObject().also{record.put("entries",it)}
  val category=entries.optJSONObject(task.key)?:JSONObject().also{entries.put(task.key,it)}
  if(idsToSave.isEmpty()){
   category.remove(entryKey)
   if(category.length()==0)entries.remove(task.key)
  }else category.put(entryKey,JSONArray(idsToSave.toList()))
  record.optJSONObject("skipped")?.let{skipped->skipped.optJSONObject(task.key)?.let{group->group.remove(entryKey);if(group.length()==0)skipped.remove(task.key)}}
  val names=updated.optJSONObject("people")?:JSONObject().also{updated.put("people",it)}
  data.staff.forEach{names.put(it.id,it.name)}
  if(!updated.has("plans"))updated.put("plans",JSONObject().put("winter",JSONObject()).put("summer",JSONObject()))
  if(!updated.has("weeklyHistory"))updated.put("weeklyHistory",JSONArray())
  updated.put("version",1)
  saving=true;message="Αποθήκευση…"
  scope.launch{
   try{
    if(revision==0L&&!data.isAdmin)error("Μόνο ο Admin μπορεί να δημιουργήσει το αρχικό κοινό ιστορικό.")
    val result=WorkDirectoryClient.warehouseWrite(context,revision,updated)
    revision=result.optLong("revision",revision+1);snapshot=updated;selectedIds=idsToSave.toSet()
    context.getSharedPreferences(LOCAL,Context.MODE_PRIVATE).edit().putString("snapshot",updated.toString()).apply()
    message="✓ Αποθηκεύτηκε · έκδοση "+revision
   }catch(e:Exception){message=e.message?:"Αποτυχία αποθήκευσης. Η αλλαγή δεν συγχρονίστηκε."}
   saving=false
  }
 }
 LazyColumn(Modifier.fillMaxSize().background(apothikiBackground).padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
  item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Column{Text("Αποθήκη",color=Color.White,style=MaterialTheme.typography.headlineMedium);Text("Μάζεμα · κοινό ιστορικό",color=muted,fontSize=11.sp)};NativeBackButton(onClick = onBack)}}
  item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
   if(section=="picking")Button(onClick={section="picking"},modifier=Modifier.weight(1f)){Text("Μάζεμα")}else OutlinedButton(onClick={section="picking"},modifier=Modifier.weight(1f)){Text("Μάζεμα")}
   if(section=="history")Button(onClick={section="history"},modifier=Modifier.weight(1f)){Text("Ιστορικό")}else OutlinedButton(onClick={section="history"},modifier=Modifier.weight(1f)){Text("Ιστορικό")}
   if(data.isAdmin){if(section=="stats")Button(onClick={section="stats"},modifier=Modifier.weight(1f)){Text("Στατιστικά")}else OutlinedButton(onClick={section="stats"},modifier=Modifier.weight(1f)){Text("Στατιστικά")}}
  }}
  if(section=="picking"){
  item{NativeCard(){Row(Modifier.fillMaxWidth().padding(8.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){OutlinedButton(onClick={selectDay(shiftDate(day,-1))}){Text("‹")};Text(dateLabel(day),color=Color.White);OutlinedButton(onClick={selectDay(shiftDate(day,1))}){Text("›")}};TextButton(onClick={selectDay(today())}){Text("Σήμερα")}}}
  if(task.area){
   item{Text("Δρομολόγιο",color=Color.White,style=MaterialTheme.typography.titleMedium)}
   item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){routeOptions.forEach{r->if(route==r)Button(onClick={selectRoute(r)},modifier=Modifier.weight(1f)){Text(r)}else OutlinedButton(onClick={selectRoute(r)},modifier=Modifier.weight(1f)){Text(r)}}}}
  }
  if(task.key=="putaway"){
   val putawayCategories=putawayNames(snapshot)
   item{Text("Εργασία τακτοποίησης",color=Color.White,style=MaterialTheme.typography.titleMedium)}
   items(putawayCategories.chunked(2)){group->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){group.forEach{name->val key=PUTAWAY_PREFIX+name;if(putawayKey==key)Button(onClick={selectPutaway(key)},modifier=Modifier.weight(1f)){Text(name,fontSize=10.sp)}else OutlinedButton(onClick={selectPutaway(key)},modifier=Modifier.weight(1f)){Text(name,fontSize=10.sp)}};if(group.size==1)Spacer(Modifier.weight(1f))}}
   item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically){OutlinedTextField(value=newPutawayTask,onValueChange={newPutawayTask=it.take(80)},label={Text("Νέα εργασία")},singleLine=true,modifier=Modifier.weight(1f),
                shape = RoundedCornerShape(11.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFFF4F9FF), unfocusedTextColor = Color(0xFFF4F9FF),
                    focusedContainerColor = Color(0xFF0B2442), unfocusedContainerColor = Color(0xFF0B2442),
                    focusedBorderColor = Color(0xFFA6D3FF), unfocusedBorderColor = Color(0xFF6196C4),
                    focusedLabelColor = Color(0xFFA6D3FF), unfocusedLabelColor = Color(0xFFA6D3FF),
                    cursorColor = Color(0xFFA6D3FF)
                ));Button(onClick={val name=newPutawayTask.trim();if(name.isNotBlank())selectPutaway(PUTAWAY_PREFIX+name)},enabled=newPutawayTask.isNotBlank()){Text("+")}}}
  }
  item{Text("Εργασία / χώρος",color=Color.White,style=MaterialTheme.typography.titleMedium)}
  items(tasks.chunked(3)){group->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){group.forEach{t->if(taskKey==t.key)Button(onClick={selectTask(t.key)},modifier=Modifier.weight(1f)){Text(t.icon+" "+t.title,fontSize=10.sp)}else OutlinedButton(onClick={selectTask(t.key)},modifier=Modifier.weight(1f)){Text(t.icon+" "+t.title,fontSize=10.sp)}};repeat(3-group.size){Spacer(Modifier.weight(1f))}}}
  item{NativeCard(){Column(Modifier.fillMaxWidth().padding(10.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
   Text(if(task.area)"Ποιοι μάζεψαν: "+task.title+" · "+route else if(task.key=="putaway")"Ποιοι τακτοποίησαν: "+putawayKey.removePrefix(PUTAWAY_PREFIX) else "Ποιοι εργάστηκαν: "+task.title,color=Color.White,style=MaterialTheme.typography.titleMedium)
   if(!taskAvailable)Text(if(task.area&&day>today())"Η επιλεγμένη ημέρα δεν έχει έρθει ακόμη." else if(task.area&&day==today()&&athensClock(clockTick)<"09:00")"Η επιλογή δρομολογίων ανοίγει στις 09:00." else if(task.area)"Δεν υπάρχουν προγραμματισμένα δρομολόγια για αυτή την ημερομηνία." else if(weekday !in 1..5)"Οι εργασίες προσωπικού δεν προγραμματίζονται τα Σαββατοκύριακα." else if(task.key=="ioniki")"Η Ιονική προγραμματίζεται μόνο Τετάρτη." else "Η Creta Farm προγραμματίζεται μόνο Δευτέρα έως Πέμπτη.",color=muted,fontSize=11.sp)
   Text(selectedIds.size.toString()+" επιλεγμένοι · "+availablePeople.size+" διαθέσιμοι · μέγιστο "+maxSelection,color=muted,fontSize=11.sp)
   if(people.isEmpty())Text("Δεν υπάρχουν διαθέσιμοι εργαζόμενοι.",color=muted)
   people.forEach{person->Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Checkbox(checked=person.id in selectedIds,enabled=canEdit&&(person.id in selectedIds||person.id in availableIds),onCheckedChange={v->if(!v&&requiredFixed?.id==person.id)message="Σταθερό πόστο: "+person.name+"." else if(v&&selectedIds.size>=maxSelection)message="Επιτρέπονται έως "+maxSelection+" άτομα." else selectedIds=if(v)selectedIds+person.id else selectedIds-person.id});Text(person.name,color=Color.White)}}
   Button(onClick={persist()},enabled=!saving&&!loading&&canEdit&&canSave,modifier=Modifier.fillMaxWidth()){Text(if(saving)"Αποθήκευση…" else if(selectedIds.isEmpty())"Καθαρισμός καταχώρισης" else "Αποθήκευση καταχώρισης")}
   if(existing.isNotEmpty())Text("Υπάρχουσα καταχώριση: "+existing.size+" άτομα",color=accent,fontSize=11.sp)
   if(isSkipped)Text("✓ Δεν χρειάστηκε",color=accent,fontSize=11.sp)
   if((existing.isNotEmpty()||isSkipped)&&!data.isAdmin)Text("Μόνο ο Admin μπορεί να διορθώσει υπάρχουσα καταχώριση.",color=muted,fontSize=11.sp)
   OutlinedButton(onClick={skipTask()},enabled=!saving&&!loading&&canEdit,modifier=Modifier.fillMaxWidth()){Text("Δεν χρειάστηκε")}
  }}}
  }
  if(section=="history"){
   item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
    OutlinedButton(onClick={historyMonth=runCatching{YearMonth.parse(historyMonth).minusMonths(1).toString()}.getOrDefault(today().take(7))}){Text("‹")}
    Text(historyMonth,color=Color.White,style=MaterialTheme.typography.titleMedium)
    OutlinedButton(onClick={historyMonth=runCatching{YearMonth.parse(historyMonth).plusMonths(1).toString()}.getOrDefault(today().take(7))}){Text("›")}
   }}
   if(historyDays.isEmpty())item{Text("Δεν υπάρχουν καταχωρίσεις για αυτόν τον μήνα.",color=muted)}
   items(historyDays,key={it.first}){entry->
    val date=entry.first
    val lines=warehouseHistoryLines(entry.second,snapshot,data.staff)
    NativeCard(){
     Column(Modifier.fillMaxWidth().padding(11.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
      Text(dateLabel(date),color=Color.White,style=MaterialTheme.typography.titleMedium)
      if(lines.isEmpty())Text("Δεν υπάρχουν αναλυτικές καταχωρίσεις.",color=muted,fontSize=11.sp)
      lines.forEach{line->Text(line,color=muted,fontSize=11.sp)}
      TextButton(onClick={selectDay(date);section="picking"}){Text("Άνοιγμα ημέρας")}
     }
    }
   }
  }
  if(section=="stats"){
   if(!data.isAdmin)item{Text("Τα στατιστικά είναι διαθέσιμα μόνο στον Admin.",color=muted)}
   else{
    item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
     listOf("day" to "Ημέρα","week" to "Εβδομ.","month" to "Μήνας","year" to "Έτος","all" to "Όλα").forEach{option->
      if(statsPeriod==option.first)Button(onClick={statsPeriod=option.first},modifier=Modifier.weight(1f)){Text(option.second,fontSize=9.sp)}
      else OutlinedButton(onClick={statsPeriod=option.first},modifier=Modifier.weight(1f)){Text(option.second,fontSize=9.sp)}
     }
    }}
    item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
     if(statsGroup=="pick")Button(onClick={statsGroup="pick"},modifier=Modifier.weight(1f)){Text("Μάζεμα")}else OutlinedButton(onClick={statsGroup="pick"},modifier=Modifier.weight(1f)){Text("Μάζεμα")}
     if(statsGroup=="jobs")Button(onClick={statsGroup="jobs"},modifier=Modifier.weight(1f)){Text("Λοιπές εργασίες")}else OutlinedButton(onClick={statsGroup="jobs"},modifier=Modifier.weight(1f)){Text("Λοιπές εργασίες")}
    }}
    item{Text(statsDays.size.toString()+" ημέρες με καταγραφές",color=muted,fontSize=11.sp)}
    item{Button(onClick={csvLauncher.launch("apothiki-"+statsPeriod+"-"+day+".csv")},modifier=Modifier.fillMaxWidth()){Text("Εξαγωγή CSV περιόδου")}}
    if(statsRows.none{it.counts.values.sum()>0})item{Text("Δεν υπάρχουν στοιχεία για την επιλεγμένη περίοδο.",color=muted)}
    items(statsRows.filter{it.counts.values.sum()>0},key={it.person.id}){row->
     val total=row.counts.values.sum()
     NativeCard(){
      Column(Modifier.fillMaxWidth().padding(10.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
       Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(row.person.name,color=Color.White,fontWeight=FontWeight.SemiBold);Text("Σύνολο "+total,color=accent,fontWeight=FontWeight.Bold)}
       Text(statsTasks.joinToString("  ·  "){task->task.title+": "+(row.counts[task.key]?:0)},color=muted,fontSize=10.sp)
      }
     }
    }
    item{Text("Κάθε συμμετοχή μετρά μία φορά ανά καταχώριση.",color=muted,fontSize=10.sp)}
   }
  }
  item{Text(message,color=if(message.startsWith("✓"))accent else muted,fontSize=11.sp);Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){TextButton(onClick={scope.launch{WorkDirectoryClient.logout(context);staff=null}}){Text("Αποσύνδεση")};TextButton(onClick={refresh++},enabled=!loading&&!saving){Text("Ανανέωση")}}}
  item{Text("© 2026 seemsfunny",color=muted,fontSize=10.sp)}
 }
 if(confirmSkip){
  AlertDialog(
   onDismissRequest={confirmSkip=false},
   title={Text("Ακύρωση υπάρχουσας καταχώρισης")},
   text={Text("Να ακυρωθεί η υπάρχουσα ανάθεση και να σημειωθεί ότι δεν χρειάστηκε;")},
   confirmButton={Button(onClick={skipTask(true)}){Text("Επιβεβαίωση")}},
   dismissButton={TextButton(onClick={confirmSkip=false}){Text("Άκυρο")}}
  ,
            modifier = Modifier.border(1.dp, Color(0xFF5796D4), RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            containerColor = Color(0xFF123A64),
            titleContentColor = Color(0xFFF4F9FF),
            textContentColor = Color(0xFFC2DEF9),
            tonalElevation = 0.dp)
 }
}
