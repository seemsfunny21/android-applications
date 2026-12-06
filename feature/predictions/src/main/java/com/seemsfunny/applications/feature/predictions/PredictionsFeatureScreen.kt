package com.seemsfunny.applications.feature.predictions

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seemsfunny.applications.feature.staff.WorkDirectoryClient
import com.seemsfunny.applications.feature.staff.WorkDirectoryLoginScreen
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val predPanel=Color(0xFF142439)
private val predictionsBackground=Color(0xFF0A1220)
private val predAccent=Color(0xFF70B8FF)
private val predMuted=Color(0xFFA0B3CB)
private data class PredOption(val key:String,val label:String,val odds:Double)
private data class PredEvent(val id:String,val name:String,val kind:String,val date:String,val openDate:String,val alreadyBet:Boolean,val settled:Boolean,val voted:Boolean,val canBet:Boolean,val options:List<PredOption>)
private fun predToday()=SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).apply{timeZone=TimeZone.getTimeZone("Europe/Athens")}.format(Date())
private fun money(n:Int)=String.format(Locale.forLanguageTag("el-GR"),"%,d",n)
private fun predEvents(game:JSONObject):List<PredEvent>{
 val array=game.optJSONArray("events")?:JSONArray()
 return (0 until array.length()).mapNotNull{idx->
  val e=array.optJSONObject(idx)?:return@mapNotNull null
  val id=e.optString("id");if(id.isBlank())return@mapNotNull null
  val opts=e.optJSONArray("options")
  val options=if(opts!=null&&opts.length()>0)(0 until opts.length()).mapNotNull{i->opts.optJSONObject(i)?.let{o->PredOption(o.optString("key"),o.optString("label"),o.optDouble("odds",0.0))}} else listOf(
   PredOption("yes","Θα έρθει",e.optDouble("odds_yes",0.0)),
   PredOption("no","Δεν θα έρθει",e.optDouble("odds_no",0.0))
  )
  val rawName=e.optString("name",e.optString("kind","Γεγονός"))
  val title=when(e.optString("kind")){"customers"->"Πόσοι πελάτες θα έρθουν στο διάλειμμα (12:00–13:00);";"statements"->"Πότε θα βγει η τελευταία κατάσταση;";"supervisor_shout"->"Θα φωνάξει κάποιος προϊστάμενος μέχρι τη λήξη του ωραρίου?";"attendance"->"👤 "+rawName;else->rawName}
  PredEvent(id,title,e.optString("kind"),e.optString("date"),e.optString("open_date"),e.optBoolean("already_bet"),e.optBoolean("settled"),e.optBoolean("voted"),e.optBoolean("can_bet",true),options)
 }
}
private fun predDateLabel(v:String):String=try{val d=SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).apply{timeZone=TimeZone.getTimeZone("UTC")}.parse(v)?:Date();SimpleDateFormat("d MMM yyyy",Locale.forLanguageTag("el-GR")).format(d)}catch(_:Exception){v}

@Composable
fun PredictionsFeatureScreen(onBack:()->Unit){
 val context=LocalContext.current
 val scope= rememberCoroutineScope()
 var state by remember{mutableStateOf<JSONObject?>(null)}
 var loading by remember{mutableStateOf(false)}
 var busy by remember{mutableStateOf(false)}
 var message by remember{mutableStateOf("")}
 var refresh by remember{mutableIntStateOf(0)}
 var page by remember{mutableStateOf("Γεγονότα")}
 var picks by remember{mutableStateOf(mapOf<String,String>())}
 var stakeText by remember{mutableStateOf("10")}
 var casinoStake by remember{mutableStateOf("10")}
 var casinoMode by remember{mutableStateOf("blackjack")}
 var casinoChoice by remember{mutableStateOf("roulette_red")}
 var bankAmount by remember{mutableStateOf("100")}
 var bankPending by remember{mutableStateOf<JSONObject?>(null)}
 var bankPendingMessage by remember{mutableStateOf("")}
 var rankingPeriod by remember{mutableStateOf("wealth")}
 LaunchedEffect(refresh){
  if(!WorkDirectoryClient.hasSession(context)){state=null;return@LaunchedEffect}
  loading=true
  try{state=WorkDirectoryClient.predictionsState(context);message=""}
  catch(e:Exception){state=null;message=e.message?:"Δεν φορτώθηκε η κατάσταση."}
  loading=false
 }
 val root=state
 if(root==null){
  WorkDirectoryLoginScreen(onBack=onBack){refresh++}
  return
 }
 val player=root.optJSONObject("player")?:JSONObject()
 if(player.optString("status")=="pending"){
  Column(Modifier.fillMaxSize().background(predictionsBackground).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
   Text("Προβλέψεις",color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold)
   Text("Η αίτηση συμμετοχής περιμένει έγκριση από τον Admin.",color=predMuted)
   Button(onClick={scope.launch{WorkDirectoryClient.logout(context);state=null}}){Text("Αποσύνδεση")}
   TextButton(onClick={refresh++}){Text("Έλεγχος ξανά")}
  }
  return
 }
 val game=root.optJSONObject("game")?:JSONObject()
 val today=predToday()
 val allEvents=predEvents(game)
 val current=allEvents.filter{it.openDate==today&&!it.settled}
 val prior=allEvents.filter{it.openDate!=today&&it.date==today&&!it.settled}
 val chips=player.optInt("chips",0)
 val reserve=game.optInt("reserve",0)
 val available=(chips-reserve).coerceAtLeast(0)
 val phase=game.optString("phase","closed")
 val isOpen=root.optBoolean("economy_enabled")&&game.optBoolean("sync_ok")&&phase=="open"
 val target=game.optString("target_date")
 val selected=current.filter{picks.containsKey(it.id)}
 val stake=stakeText.toIntOrNull()?:0
 val canSubmit=selected.isNotEmpty()&&stake in 10..1000&&stake<=available&&isOpen&&!busy
 fun transact(action:String,fields:JSONObject,success:String){
  if(busy)return
  busy=true;message="Καταχώριση…"
  scope.launch{
   try{WorkDirectoryClient.predictionsAction(context,action,fields);state=WorkDirectoryClient.predictionsState(context);picks=emptyMap();message=success}
   catch(e:Exception){message=e.message?:"Η ενέργεια απέτυχε."}
   busy=false
  }
 }
 Column(Modifier.fillMaxSize().background(predictionsBackground).padding(horizontal=12.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
   Column{Text("Προβλέψεις",color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold,fontWeight=FontWeight.Bold);Text("Ιδιωτικό παιχνίδι · εικονικές μάρκες",color=predMuted,fontSize=11.sp)}
   NativeBackButton(onClick = onBack)
  }
  NativeCard(){
   Column(Modifier.fillMaxWidth().padding(11.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
     Column{Text("Υπόλοιπο",color=predMuted,fontSize=11.sp);Text(money(chips)+" 🪙",color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold)}
     Column(horizontalAlignment=Alignment.End){Text("Διαθέσιμες",color=predMuted,fontSize=11.sp);Text(money(available)+" 🪙",color=predAccent,fontWeight=FontWeight.Bold)}
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Κρατημένες: "+money(reserve),color=predMuted,fontSize=11.sp);Text(when(phase){"open"->"● Ανοιχτά";"vote"->"Επιβεβαίωση";"locked"->"🔒 Κλειδωμένα";else->"Κλειστά"},color=predAccent,fontSize=11.sp)}
    if(target.isNotBlank())Text("Ημερομηνία προβλέψεων: "+predDateLabel(target),color=predMuted,fontSize=11.sp)
   }
  }
  when(page){
   "Γεγονότα"->{
    if(root.optJSONObject("announcement")?.optString("body").orEmpty().isNotBlank())NativeCard(){Text(root.getJSONObject("announcement").optString("body"),color=Color.White,modifier=Modifier.padding(10.dp))}
    val draws=root.optJSONObject("casino")?.optJSONArray("draws")?:JSONArray()
    LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)){
     item{
      NativeCard(){
       Column(Modifier.fillMaxWidth().padding(10.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
        Text("🎁 Ημερήσια κλήρωση · 500 μάρκες",color=Color.White,fontWeight=FontWeight.Bold)
        Text("Αυτόματα στις 12:00 · χωρίς ποντάρισμα",color=predMuted,fontSize=11.sp)
        if(draws.length()>0){
         val latest=draws.optJSONObject(0)?:JSONObject()
         Text(predDateLabel(latest.optString("day"))+" · "+latest.optString("winner_name"),color=predAccent)
         if(draws.length()>1){
          var historyOpen by remember{mutableStateOf(false)}
          TextButton(onClick={historyOpen=!historyOpen}){Text(if(historyOpen)"Απόκρυψη ιστορικού" else "Ιστορικό νικητών")}
          if(historyOpen)(1 until draws.length()).forEach{idx->
           val draw=draws.optJSONObject(idx)?:JSONObject()
           Text(predDateLabel(draw.optString("day"))+" · "+draw.optString("winner_name")+" · 500 🪙",color=predMuted,fontSize=10.sp)
          }
         }
        }else Text("Δεν υπάρχουν ακόμη αποτελέσματα.",color=predMuted,fontSize=10.sp)
       }
      }
     }
     item{Text("Προβλέψεις επόμενης εργάσιμης",color=Color.White,style=MaterialTheme.typography.titleMedium);if(!root.optBoolean("economy_enabled"))Text("Η οικονομία δεν έχει ενεργοποιηθεί.",color=predMuted)}
     if(current.isEmpty())item{Text(if(phase=="closed")"Δεν υπάρχουν ανοιχτές ερωτήσεις σήμερα." else "Οι νέες ερωτήσεις θα εμφανιστούν όταν ανοίξουν.",color=predMuted)}
     items(current,key={it.id}){event->
      NativeCard(){
       Column(Modifier.fillMaxWidth().padding(10.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
        Text(event.name,color=Color.White,fontWeight=FontWeight.SemiBold)
        Text(predDateLabel(event.date),color=predMuted,fontSize=10.sp)
        if(event.alreadyBet)Text("✓ Έχεις ήδη ποντάρει",color=predAccent,fontSize=11.sp)
        else Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
         event.options.forEach{option->
          val chosen=picks[event.id]==option.key
          if(chosen)Button(onClick={picks=picks-optionKey(event.id)},modifier=Modifier.weight(1f),enabled=isOpen){Text(option.label+" · "+String.format(Locale.US,"%.2f",option.odds),fontSize=10.sp)}
          else OutlinedButton(onClick={picks=picks+(event.id to option.key)},modifier=Modifier.weight(1f),enabled=isOpen&&event.canBet&&(picks.containsKey(event.id)||picks.size<6)){Text(option.label+" · "+String.format(Locale.US,"%.2f",option.odds),fontSize=10.sp)}
         }
        }
       }
      }
     }
     if(selected.isNotEmpty()){
      item{NativeCard(){Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
       Text(selected.size.toString()+" επιλογές στο δελτίο",color=Color.White,fontWeight=FontWeight.Bold)
       OutlinedTextField(value=stakeText,onValueChange={stakeText=it.filter(Char::isDigit).take(4)},label={Text("Ποντάρισμα σε μάρκες")},singleLine=true,modifier=Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFFEDF5FF), unfocusedTextColor = Color(0xFFEDF5FF),
                    focusedContainerColor = Color(0xFF0E1929), unfocusedContainerColor = Color(0xFF0E1929),
                    focusedBorderColor = Color(0xFF70B8FF), unfocusedBorderColor = Color(0xFF466887),
                    focusedLabelColor = Color(0xFF70B8FF), unfocusedLabelColor = Color(0xFF70B8FF),
                    cursorColor = Color(0xFF70B8FF)
                ))
       Text("Ελάχιστο 10 · μέγιστο 1.000 · διαθέσιμα "+money(available),color=predMuted,fontSize=11.sp)
       Button(onClick={
        val ids=JSONArray(selected.map{it.id});val sides=JSONArray(selected.map{picks[it.id]})
        val ticket=JSONObject().put("ids",ids).put("sides",sides).put("stake",stake)
        transact("place",ticket,"Το δελτίο καταχωρίστηκε οριστικά.")
       },enabled=canSubmit,modifier=Modifier.fillMaxWidth()){Text(if(busy)"Καταχώριση…" else "Οριστικό ποντάρισμα")}
      }}}
     }
     item{Text("Τι έγινε σήμερα;",color=Color.White,style=MaterialTheme.typography.titleMedium)}
     items(prior,key={it.id}){event->
      NativeCard(){Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
       Text(event.name,color=Color.White,fontWeight=FontWeight.SemiBold)
       if(event.voted)Text("✓ Η ψήφος σου καταχωρίστηκε",color=predAccent,fontSize=11.sp)
       else event.options.forEach{option->OutlinedButton(onClick={transact("vote",JSONObject().put("event_id",event.id).put("side",option.key),"Η ψήφος καταχωρίστηκε.")},modifier=Modifier.fillMaxWidth(),enabled=!busy){Text(option.label)}}
      }}
     }
    }
   }
   "Δελτία"->{
    val tickets=game.optJSONArray("tickets")?:JSONArray()
    LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(7.dp)){
     item{Text("Ιστορικό δελτίων",color=Color.White,style=MaterialTheme.typography.titleMedium)}
     if(tickets.length()==0)item{Text("Δεν υπάρχουν δελτία.",color=predMuted)}
     items((0 until tickets.length()).mapNotNull{tickets.optJSONObject(it)},key={it.optString("id")}){ticket->
      NativeCard(){Column(Modifier.padding(10.dp)){
       Text("Ποντάρισμα: "+money(ticket.optInt("stake"))+" 🪙",color=Color.White,fontWeight=FontWeight.Bold)
       Text(if(ticket.optBoolean("settled"))"Εκκαθαρίστηκε · επιστροφή "+money(ticket.optInt("paid")) else "Σε εκκρεμότητα",color=predMuted,fontSize=11.sp)
       Text(ticket.optString("created_at"),color=predMuted,fontSize=10.sp)
      }}
     }
    }
   }
   "Τράπεζα"->{
    val bank=root.optJSONObject("bank")?:JSONObject()
    val requests=bank.optJSONArray("requests")?:JSONArray()
    val loans=bank.optJSONArray("loans")?:JSONArray()
    val mine=(0 until requests.length()).mapNotNull{requests.optJSONObject(it)}.firstOrNull{it.optString("borrower")==player.optString("id")}
    val otherRequests=(0 until requests.length()).mapNotNull{requests.optJSONObject(it)}.filter{it.optString("borrower")!=player.optString("id")}
    val availableNow=bank.optInt("available",available)
    val borrowed=bank.optInt("borrowed")
    val lent=bank.optInt("lent")
    val borrowMax=(300-borrowed).coerceAtLeast(0)
    LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)){
     item{
      NativeCard(){
       Column(Modifier.fillMaxWidth().padding(11.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text("Τράπεζα εικονικών μαρκών",color=Color.White,fontWeight=FontWeight.Bold)
        Text("Διαθέσιμες: "+money(availableNow)+" 🪙",color=predAccent)
        Text("Δανείστηκες αυτή την εβδομάδα: "+money(borrowed)+" / 300",color=predMuted,fontSize=11.sp)
        Text("Δάνεισες αυτή την εβδομάδα: "+money(lent)+" / 300",color=predMuted,fontSize=11.sp)
        Text("Επόμενη πίστωση: "+predDateLabel(bank.optString("due_date"))+" · "+money(bank.optInt("weekly_credit",1000))+" 🪙",color=predMuted,fontSize=11.sp)
       }
      }
     }
     item{
      Text("Ζήτησε δάνειο",color=Color.White,style=MaterialTheme.typography.titleMedium)
      if(mine!=null){
       NativeCard(){
        Column(Modifier.fillMaxWidth().padding(10.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
         Text(money(mine.optInt("principal"))+" 🪙 · Αναμονή αποδοχής",color=Color.White,fontWeight=FontWeight.Bold)
         Button(onClick={bankPending=JSONObject().put("operation","cancel").put("id",mine.optString("id"));bankPendingMessage="Να ακυρωθεί το αίτημα δανείου;"},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Ακύρωση αιτήματος")}
        }
       }
      }else if(bank.optBoolean("borrow_available")&&borrowMax>=50){
       NativeCard(){
        Column(Modifier.fillMaxWidth().padding(10.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
         OutlinedTextField(value=bankAmount,onValueChange={bankAmount=it.filter(Char::isDigit).take(3)},label={Text("Ποσό 50–"+borrowMax+" μάρκες")},singleLine=true,modifier=Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFFEDF5FF), unfocusedTextColor = Color(0xFFEDF5FF),
                    focusedContainerColor = Color(0xFF0E1929), unfocusedContainerColor = Color(0xFF0E1929),
                    focusedBorderColor = Color(0xFF70B8FF), unfocusedBorderColor = Color(0xFF466887),
                    focusedLabelColor = Color(0xFF70B8FF), unfocusedLabelColor = Color(0xFF70B8FF),
                    cursorColor = Color(0xFF70B8FF)
                ))
         Button(onClick={
          val amount=bankAmount.toIntOrNull()?:0
          if(amount<50||amount>borrowMax)message="Μη έγκυρο ποσό."
          else transact("bank",JSONObject().put("operation","request").put("amount",amount),"Το αίτημα δημοσιεύθηκε.")
         },enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Δημιουργία αιτήματος")}
        }
       }
      }else Text("Δάνειο διαθέσιμο όταν πληρούνται οι προϋποθέσεις και υπάρχει εβδομαδιαίο όριο.",color=predMuted,fontSize=11.sp)
     }
     item{Text("Αιτήματα παικτών",color=Color.White,style=MaterialTheme.typography.titleMedium)}
     if(otherRequests.isEmpty())item{Text("Δεν υπάρχουν ανοιχτά αιτήματα.",color=predMuted)}
     items(otherRequests,key={it.optString("id")}){request->
      NativeCard(){
       Column(Modifier.fillMaxWidth().padding(10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text(request.optString("name"),color=Color.White,fontWeight=FontWeight.SemiBold)
        Text(money(request.optInt("principal"))+" 🪙",color=predAccent)
        Button(onClick={bankPending=JSONObject().put("operation","accept").put("id",request.optString("id"));bankPendingMessage="Να δανείσεις "+money(request.optInt("principal"))+" μάρκες στον/στην "+request.optString("name")+";"},enabled=!busy&&bank.optInt("lend_available",availableNow)>=request.optInt("principal")&&lent+request.optInt("principal")<=300,modifier=Modifier.fillMaxWidth()){Text("Δάνεισε μάρκες")}
       }
      }
     }
     item{Text("Τα δάνειά μου",color=Color.White,style=MaterialTheme.typography.titleMedium)}
     if(loans.length()==0)item{Text("Δεν υπάρχουν δάνεια.",color=predMuted)}
     items((0 until loans.length()).mapNotNull{loans.optJSONObject(it)},key={it.optString("id")}){loan->
      val isBorrower=loan.optString("borrower")==player.optString("id")
      val outstanding=loan.optInt("outstanding")
      val interest=(outstanding+9)/10
      NativeCard(){
       Column(Modifier.fillMaxWidth().padding(10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text(if(isBorrower)"Οφείλεις στον/στην "+loan.optString("lender_name") else "Δάνεισες στον/στην "+loan.optString("borrower_name"),color=Color.White,fontWeight=FontWeight.SemiBold)
        if(loan.optString("status")=="paid")Text("Εξοφλήθηκε · τόκος "+money(loan.optInt("interest_paid"))+" 🪙",color=predAccent)
        else{
         Text("Υπόλοιπο: "+money(outstanding)+" 🪙",color=predAccent)
         Text("Λήξη: "+predDateLabel(loan.optString("due_date"))+" · "+money(outstanding+interest)+" μάρκες αν δεν εξοφληθεί",color=predMuted,fontSize=11.sp)
         if(isBorrower&&availableNow>0){
          val repay=minOf(outstanding,availableNow)
          Button(onClick={bankPending=JSONObject().put("operation","repay").put("id",loan.optString("id")).put("amount",repay);bankPendingMessage="Να εξοφληθούν "+money(repay)+" μάρκες χωρίς τόκο;"},enabled=!busy&&repay>=1,modifier=Modifier.fillMaxWidth()){Text("Εξόφληση χωρίς τόκο · "+money(repay))}
         }
        }
       }
      }
     }
     item{Text("Εξόφληση πριν από τη λήξη: χωρίς τόκο. Στη λήξη επιβάλλεται τόκος 10% με στρογγυλοποίηση προς τα πάνω ανά δάνειο. Μόνο ο τόκος μετρά στην κατάταξη.",color=predMuted,fontSize=10.sp)}
    }
   }
   "Καζίνο"->{
    val casino=root.optJSONObject("casino")?:JSONObject()
    val round=casino.optJSONObject("round")
    val open=round?.optString("status")=="open"
    val mode=if(open)"blackjack" else casinoMode
    val blackjackCount=casino.optInt("blackjack_count")
    val slotCount=casino.optInt("slot_count")
    val extraCount=casino.optInt("extra_count")
    val wagered=casino.optInt("wagered")
    val casinoAvailable=casino.optInt("available",available)
    val remaining=minOf(casinoAvailable,(500-wagered).coerceAtLeast(0))
    val extraNames=listOf("roulette","dice","coin","scratch","hilo","wheel")
    val modeNames=mapOf("blackjack" to "Blackjack","slots" to "Φρουτάκια","roulette" to "Ρουλέτα","dice" to "Ζάρια","coin" to "Κορώνα/Γράμματα","scratch" to "Ξυστό","hilo" to "Hi-Lo","wheel" to "Τροχός")
    val redNumbers=setOf(1,3,5,7,9,12,14,16,18,19,21,23,25,27,30,32,34,36)
    val extraOps=mapOf("roulette" to listOf("roulette_red" to "Κόκκινο","roulette_black" to "Μαύρο"),"dice" to listOf("dice_low" to "Κάτω από 7","dice_high" to "Πάνω από 7"),"coin" to listOf("coin_heads" to "Κορώνα","coin_tails" to "Γράμματα"),"hilo" to listOf("hilo_low" to "Μικρότερο","hilo_high" to "Μεγαλύτερο"))
    val reels=round?.optJSONArray("reels")?:JSONArray()
    LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)){
     item{
      NativeCard(){
       Column(Modifier.fillMaxWidth().padding(11.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text("Καζίνο · μόνο εικονικές μάρκες",color=Color.White,fontWeight=FontWeight.Bold)
        Text("Διαθέσιμες: "+money(casinoAvailable)+" 🪙",color=predAccent)
        Text("Ημερήσια όρια: ποντάρισμα "+money(remaining)+"/500 · Blackjack "+(10-blackjackCount).coerceAtLeast(0)+"/10 · Φρουτάκια "+(20-slotCount).coerceAtLeast(0)+"/20 · Λοιπά "+(20-extraCount).coerceAtLeast(0)+"/20",color=predMuted,fontSize=10.sp)
       }
      }
     }
     item{
      Column(verticalArrangement=Arrangement.spacedBy(5.dp)){
       listOf(listOf("blackjack","slots","roulette","dice"),listOf("coin","scratch","hilo","wheel")).forEach{rowModes->
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
         rowModes.forEach{key->
          val selected=mode==key
          if(selected)Button(onClick={casinoMode=key},enabled=!open||key=="blackjack",modifier=Modifier.weight(1f)){Text(modeNames.getValue(key),fontSize=9.sp)}
          else OutlinedButton(onClick={casinoMode=key;casinoChoice=extraOps[key]?.firstOrNull()?.first?:casinoChoice},enabled=!open,modifier=Modifier.weight(1f)){Text(modeNames.getValue(key),fontSize=9.sp)}
         }
        }
       }
      }
     }
     if(round!=null&&round.optString("status")=="settled"&&round.optString("kind")==mode){
      item{
       NativeCard(){
        Column(Modifier.fillMaxWidth().padding(10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
         Text("Αποτέλεσμα · "+(modeNames[mode]?:mode),color=Color.White,fontWeight=FontWeight.Bold)
         when(mode){
          "blackjack"->Text("Ποντάρισμα: "+money(round.optInt("stake"))+" · Επιστροφή: "+money(round.optInt("paid"))+" 🪙",color=predAccent)
          "slots"->Text((0 until reels.length()).joinToString("   "){reels.optString(it)},color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold)
          "roulette"->{val n=reels.optInt(0,-1);Text(if(n==0)"0 · Πράσινο" else if(n in 1..36)n.toString()+" · "+if(n in redNumbers)"Κόκκινο" else "Μαύρο" else "—",color=predAccent)}
          "dice"->Text("Ζάρια: "+reels.optInt(0)+" + "+reels.optInt(1)+" = "+(reels.optInt(0)+reels.optInt(1)),color=predAccent)
          "coin"->Text(if(reels.optInt(0)==1)"Κορώνα" else "Γράμματα",color=predAccent)
          "scratch"->Text((0 until reels.length()).joinToString("   "){listOf("","★","◆","●","♣").getOrElse(reels.optInt(it)){"—"}},color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold)
          "hilo"->Text(casinoCardText(reels.optInt(0)),color=predAccent,style=MaterialTheme.typography.titleLarge)
          "wheel"->Text("Επιστροφή "+reels.optInt(1)+"×",color=predAccent)
         }
         Text("Ποντάρισμα: "+money(round.optInt("stake"))+" · Επιστροφή: "+money(round.optInt("paid"))+" 🪙",color=predMuted,fontSize=11.sp)
        }
       }
      }
     }
     if(mode=="blackjack"){
      if(open&&round?.optString("kind")=="blackjack"){
       val dealer=round.optJSONArray("dealer")?:JSONArray()
       val hands=round.optJSONArray("hands")?:JSONArray()
       val active=round.optInt("active_hand")
       val hand=hands.optJSONObject(active)?:JSONObject()
       val cards=hand.optJSONArray("cards")?:JSONArray()
       val bet=hand.optInt("bet")
       val actionAllowed=cards.length()==2&&round.optString("day")==casino.optString("day")
       item{
        NativeCard(){
         Column(Modifier.fillMaxWidth().padding(10.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
          Text("Τράπεζα",color=predMuted)
          Text((0 until dealer.length()).joinToString("  "){casinoCardText(dealer.optInt(it))},color=Color.White,style=MaterialTheme.typography.titleLarge)
          Text("BLACKJACK · 21",color=predAccent,fontWeight=FontWeight.Bold)
          (0 until hands.length()).forEach{idx->
           val h=hands.optJSONObject(idx)?:JSONObject()
           val handCards=h.optJSONArray("cards")?:JSONArray()
           Text("Το χέρι σου "+(idx+1)+(if(idx==active)" · Σειρά σου" else ""),color=predMuted)
           Text((0 until handCards.length()).joinToString("  "){casinoCardText(handCards.optInt(it))},color=Color.White,style=MaterialTheme.typography.titleLarge)
           Text("Ποντάρισμα: "+money(h.optInt("bet"))+" 🪙",color=predMuted,fontSize=11.sp)
          }
         }
        }
       }
       item{
        Column(verticalArrangement=Arrangement.spacedBy(5.dp)){
         Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
          Button(onClick={transact("casino",JSONObject().put("operation","hit").put("round_id",round.optString("id")).put("version",round.optInt("version")),"Το φύλλο τραβήχτηκε.")},enabled=!busy,modifier=Modifier.weight(1f)){Text("Φύλλο")}
          Button(onClick={transact("casino",JSONObject().put("operation","stand").put("round_id",round.optString("id")).put("version",round.optInt("version")),"Έμεινες.")},enabled=!busy,modifier=Modifier.weight(1f)){Text("Μένω")}
         }
         Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
          OutlinedButton(onClick={transact("casino",JSONObject().put("operation","double").put("round_id",round.optString("id")).put("version",round.optInt("version")),"Το ποντάρισμα διπλασιάστηκε.")},enabled=!busy&&actionAllowed&&bet<=remaining&&bet<=casinoAvailable,modifier=Modifier.weight(1f)){Text("Double")}
          OutlinedButton(onClick={transact("casino",JSONObject().put("operation","split").put("round_id",round.optString("id")).put("version",round.optInt("version")),"Το χέρι χωρίστηκε.")},enabled=!busy&&actionAllowed&&hands.length()==1&&cards.length()==2&&cards.optInt(0)%13==cards.optInt(1)%13&&bet<=remaining&&bet<=casinoAvailable,modifier=Modifier.weight(1f)){Text("Split")}
         }
        }
       }
      }else if(!open){
       item{
        NativeCard(){
         Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
          Text("Νέα παρτίδα Blackjack",color=Color.White,fontWeight=FontWeight.Bold)
          OutlinedTextField(value=casinoStake,onValueChange={casinoStake=it.filter(Char::isDigit).take(3)},label={Text("Ποντάρισμα 10–100")},singleLine=true,modifier=Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFFEDF5FF), unfocusedTextColor = Color(0xFFEDF5FF),
                    focusedContainerColor = Color(0xFF0E1929), unfocusedContainerColor = Color(0xFF0E1929),
                    focusedBorderColor = Color(0xFF70B8FF), unfocusedBorderColor = Color(0xFF466887),
                    focusedLabelColor = Color(0xFF70B8FF), unfocusedLabelColor = Color(0xFF70B8FF),
                    cursorColor = Color(0xFF70B8FF)
                ))
          Button(onClick={val n=casinoStake.toIntOrNull()?:0;if(n !in 10..100||n>casinoAvailable||n>remaining)message="Μη διαθέσιμο ποντάρισμα." else transact("casino",JSONObject().put("operation","start").put("stake",n),"Η παρτίδα ξεκίνησε.")},enabled=!busy&&casino.optBoolean("enabled")&&blackjackCount<10&&remaining>=10,modifier=Modifier.fillMaxWidth()){Text("Μοίρασε")}
         }
        }
       }
      }
     }else if(mode=="slots"){
      item{
       NativeCard(){
        Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
         Text("Φρουτάκια",color=Color.White,fontWeight=FontWeight.Bold)
         Text("Τρία ίδια σύμβολα: 8× · τρία 7: 16× · δύο ίδια: 2×",color=predMuted,fontSize=11.sp)
         OutlinedTextField(value=casinoStake,onValueChange={casinoStake=it.filter(Char::isDigit).take(3)},label={Text("Ποντάρισμα 10–100")},singleLine=true,modifier=Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFFEDF5FF), unfocusedTextColor = Color(0xFFEDF5FF),
                    focusedContainerColor = Color(0xFF0E1929), unfocusedContainerColor = Color(0xFF0E1929),
                    focusedBorderColor = Color(0xFF70B8FF), unfocusedBorderColor = Color(0xFF466887),
                    focusedLabelColor = Color(0xFF70B8FF), unfocusedLabelColor = Color(0xFF70B8FF),
                    cursorColor = Color(0xFF70B8FF)
                ))
         Button(onClick={val n=casinoStake.toIntOrNull()?:0;if(n !in 10..100||n>casinoAvailable||n>remaining)message="Μη διαθέσιμο ποντάρισμα." else transact("casino",JSONObject().put("operation","slots").put("stake",n),"Η περιστροφή ολοκληρώθηκε.")},enabled=!busy&&casino.optBoolean("enabled")&&slotCount<20&&remaining>=10,modifier=Modifier.fillMaxWidth()){Text("SPIN")}
        }
       }
      }
     }else{
      val choices=extraOps[mode].orEmpty()
      val canChoose=choices.isNotEmpty()
      item{
       NativeCard(){
        Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
         Text(modeNames[mode]?:mode,color=Color.White,fontWeight=FontWeight.Bold)
         when(mode){
          "roulette"->Text("Ευρωπαϊκή ρουλέτα 0–36 · κόκκινο/μαύρο επιστρέφει 2×",color=predMuted,fontSize=11.sp)
          "dice"->Text("Δύο ζάρια · 2–6 ή 8–12 κερδίζει 2×, το 7 επιστρέφει 1×",color=predMuted,fontSize=11.sp)
          "coin"->Text("Κορώνα ή γράμματα · σωστή επιλογή επιστρέφει 2×",color=predMuted,fontSize=11.sp)
          "scratch"->Text("Τρία σύμβολα · τρία ίδια 6×, δύο ίδια 1×",color=predMuted,fontSize=11.sp)
          "hilo"->Text("Σύγκριση με σταθερό φύλλο 7 · Άσος χαμηλά, ρήγας ψηλά",color=predMuted,fontSize=11.sp)
          "wheel"->Text("Οκτώ ισοπίθανοι τομείς · επιστροφή 0× έως 3×",color=predMuted,fontSize=11.sp)
         }
         if(canChoose)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
          choices.forEach{(op,label)->
           if(casinoChoice==op)Button(onClick={casinoChoice=op},modifier=Modifier.weight(1f)){Text(label,fontSize=11.sp)}
           else OutlinedButton(onClick={casinoChoice=op},modifier=Modifier.weight(1f)){Text(label,fontSize=11.sp)}
          }
         }
         OutlinedTextField(value=casinoStake,onValueChange={casinoStake=it.filter(Char::isDigit).take(3)},label={Text("Ποντάρισμα 10–100")},singleLine=true,modifier=Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFFEDF5FF), unfocusedTextColor = Color(0xFFEDF5FF),
                    focusedContainerColor = Color(0xFF0E1929), unfocusedContainerColor = Color(0xFF0E1929),
                    focusedBorderColor = Color(0xFF70B8FF), unfocusedBorderColor = Color(0xFF466887),
                    focusedLabelColor = Color(0xFF70B8FF), unfocusedLabelColor = Color(0xFF70B8FF),
                    cursorColor = Color(0xFF70B8FF)
                ))
         val operation=if(canChoose)casinoChoice else mode
         Button(onClick={val n=casinoStake.toIntOrNull()?:0;if(n !in 10..100||n>casinoAvailable||n>remaining)message="Μη διαθέσιμο ποντάρισμα." else transact("casino",JSONObject().put("operation",operation).put("stake",n),"Το αποτέλεσμα καταχωρίστηκε.")},enabled=!busy&&casino.optBoolean("enabled")&&extraCount<20&&remaining>=10,modifier=Modifier.fillMaxWidth()){Text(when(mode){"roulette"->"Περιστροφή";"dice"->"Ρίξε τα ζάρια";"coin"->"Ρίξε το νόμισμα";"scratch"->"Νέο ξυστό";"hilo"->"Τράβηξε φύλλο";else->"Περιστροφή"})}
        }
       }
      }
     }
     item{Text("Η τράπεζα μένει στο 17. Νίκη 2×, ισοπαλία 1×, φυσικό 21 2,5×. Δεν υπάρχουν πραγματικά χρήματα ή εξαργύρωση.",color=predMuted,fontSize=10.sp)}
    }
   }
   else->{
    val players=root.optJSONArray("players")?:JSONArray()
    val stats=game.optJSONArray("stats")?:JSONArray()
    val statById=(0 until stats.length()).mapNotNull{stats.optJSONObject(it)}.associateBy{it.optString("id")}
    val score:(JSONObject)->Int={p->
     val stat=statById[p.optString("id")]?:JSONObject()
     when(rankingPeriod){"net"->stat.optInt("net");"season_net"->stat.optInt("season_net");"weekly_net"->stat.optInt("weekly_net");"monthly_net"->stat.optInt("monthly_net");else->p.optInt("chips")}
    }
    val ranking=(0 until players.length()).mapNotNull{players.optJSONObject(it)}.sortedWith(compareByDescending<JSONObject>{score(it)}.thenBy{it.optString("nickname")})
    LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)){
     item{Text("Κατάταξη",color=Color.White,style=MaterialTheme.typography.titleMedium)}
     item{
      Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
       listOf("wealth" to "Περιουσία","net" to "Κέρδη","season_net" to "Σεζόν","weekly_net" to "Εβδομάδα","monthly_net" to "Μήνας").forEach{(key,label)->
        if(rankingPeriod==key)Button(onClick={rankingPeriod=key},modifier=Modifier.weight(1f)){Text(label,fontSize=9.sp)}
        else OutlinedButton(onClick={rankingPeriod=key},modifier=Modifier.weight(1f)){Text(label,fontSize=9.sp)}
       }
      }
     }
     items(ranking,key={it.optString("id")}){p->
      val value=score(p)
      NativeCard(){Row(Modifier.fillMaxWidth().padding(10.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
       Column{Text(p.optString("nickname"),color=Color.White,fontWeight=FontWeight.SemiBold);Text(if(rankingPeriod=="wealth")"Υπόλοιπο" else "Καθαρό αποτέλεσμα",color=predMuted,fontSize=10.sp)}
       Text((if(value>0&&rankingPeriod!="wealth")"+" else "")+money(value)+" 🪙",color=if(value>=0)predAccent else Color(0xFFFF8585),fontWeight=FontWeight.Bold)
      }}
     }
    }
   }
   }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
   Text(message,color=if(message.startsWith("✓")||message.startsWith("Το δελτίο"))predAccent else predMuted,fontSize=10.sp)
   Row{TextButton(onClick={refresh++},enabled=!loading&&!busy){Text("Ανανέωση")};TextButton(onClick={scope.launch{WorkDirectoryClient.logout(context);state=null}}){Text("Έξοδος")}}
  }
  Row(
   Modifier.fillMaxWidth().background(Color(0xED101C2D),RoundedCornerShape(10.dp))
    .border(1.dp,Color(0xFF33516E),RoundedCornerShape(10.dp))
    .navigationBarsPadding().padding(horizontal=5.dp,vertical=7.dp),
   horizontalArrangement=Arrangement.spacedBy(2.dp)
  ){
   listOf(Triple("Γεγονότα","⚽","Γεγονότα"),Triple("Δελτία","🎟","Δελτία"),Triple("Κατάταξη","🏆","Κατάταξη"),Triple("Τράπεζα","🏦","Τράπεζα"),Triple("Καζίνο","🎰","Καζίνο")).forEach{(key,icon,label)->
    val active=page==key
    Column(
     Modifier.weight(1f).background(if(active)Color(0xFF22436A) else Color.Transparent,RoundedCornerShape(10.dp))
      .clickable{page=key}.padding(vertical=6.dp),
     horizontalAlignment=Alignment.CenterHorizontally,
     verticalArrangement=Arrangement.spacedBy(3.dp)
    ){
     Text(icon,fontSize=20.sp,color=if(active)Color(0xFFA9D6FF) else Color(0xFFA6B8CF))
     Text(label,fontSize=10.sp,color=if(active)Color(0xFFA9D6FF) else Color(0xFFA6B8CF),maxLines=1)
    }
   }
  }
 }
 bankPending?.let{payload->
  AlertDialog(
   onDismissRequest={bankPending=null},
   title={Text("Επιβεβαίωση τράπεζας")},
   text={Text(bankPendingMessage)},
   confirmButton={Button(onClick={val action=JSONObject(payload.toString());bankPending=null;transact("bank",action,"Η τραπεζική ενέργεια καταχωρίστηκε.")},enabled=!busy){Text("Επιβεβαίωση")}},
   dismissButton={TextButton(onClick={bankPending=null}){Text("Άκυρο")}}
  ,
            modifier = Modifier.border(1.dp, Color(0xFF28435E), RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            containerColor = Color(0xFF142439),
            titleContentColor = Color(0xFFEDF5FF),
            textContentColor = Color(0xFFA0B3CB),
            tonalElevation = 0.dp)
 }
}
private fun casinoCardText(value:Int):String {
 if(value !in 1..52)return "🂠"
 val ranks=listOf("A","2","3","4","5","6","7","8","9","10","J","Q","K")
 val suits=listOf("♠","♥","♦","♣")
 return ranks[(value-1)%13]+suits[(value-1)/13]
}
private fun optionKey(id:String)=id
