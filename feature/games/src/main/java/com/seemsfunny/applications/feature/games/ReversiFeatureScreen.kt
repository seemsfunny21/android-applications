package com.seemsfunny.applications.feature.games

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

private const val RV_EMPTY=0
private const val RV_BLACK=1
private const val RV_WHITE=2
private const val RV_PREF="seemsfunny.reversi.native"
private val rvPanel=Color(0xFF0C233B)
private val reversiBackground=Brush.radialGradient(listOf(Color(0xFF174678),Color(0xFF071426)))
private val rvGreen=Color(0xFF176B4B)
private val rvWeights=intArrayOf(
 120,-20,20,5,5,20,-20,120,-20,-40,-5,-5,-5,-5,-40,-20,
 20,-5,15,3,3,15,-5,20,5,-5,3,3,3,3,-5,5,
 5,-5,3,3,3,3,-5,5,20,-5,15,3,3,15,-5,20,
 -20,-40,-5,-5,-5,-5,-40,-20,120,-20,20,5,5,20,-20,120
)
private val rvDirs=listOf(-9,-8,-7,-1,1,7,8,9)
private data class RvMove(val board:List<Int>,val turn:Int,val pass:Int?,val over:Boolean)
private data class RvGame(val board:List<Int>,val turn:Int,val pass:Int?,val over:Boolean,val paused:Boolean,val mode:String,val difficulty:String,val seconds:Int,val history:List<RvMove>)
private fun rvInitial():List<Int>{val b=MutableList(64){0};b[27]=RV_WHITE;b[28]=RV_BLACK;b[35]=RV_BLACK;b[36]=RV_WHITE;return b}
private fun rvInside(i:Int)=i in 0..63
private fun rvLineValid(from:Int,to:Int,dir:Int):Boolean{
 if(!rvInside(to))return false
 val r=from/8;val c=from%8;val nr=to/8;val nc=to%8
 return when(dir){-9,-1,7->nc<c;-7,1,9->nc>c;else->true}&&kotlin.math.abs(nr-r)<=1
}
private fun rvFlips(board:List<Int>,player:Int,index:Int):List<Int>{
 if(index !in 0..63||board[index]!=0)return emptyList()
 val opp=3-player;val all=mutableListOf<Int>()
 for(dir in rvDirs){
  var i=index;val line=mutableListOf<Int>()
  while(true){val next=i+dir;if(!rvLineValid(i,next,dir))break
   if(board[next]==opp){line.add(next);i=next}
   else{if(line.isNotEmpty()&&board[next]==player)all.addAll(line);break}
  }
 }
 return all
}
private fun rvLegal(board:List<Int>,player:Int)= (0..63).filter{rvFlips(board,player,it).isNotEmpty()}
private fun rvApply(board:List<Int>,player:Int,index:Int):List<Int>?{
 val flips=rvFlips(board,player,index);if(flips.isEmpty())return null
 val next=board.toMutableList();next[index]=player;flips.forEach{next[it]=player};return next
}
private fun rvCount(board:List<Int>):Pair<Int,Int>{return board.count{it==1} to board.count{it==2}}
private fun rvNext(board:List<Int>,played:Int):Triple<Int?,Int?,Boolean>{
 val other=3-played
 if(rvLegal(board,other).isNotEmpty())return Triple(other,null,false)
 if(rvLegal(board,played).isNotEmpty())return Triple(played,other,false)
 return Triple(null,null,true)
}
private fun rvEvaluate(board:List<Int>,player:Int):Int{
 val other=3-player;val (black,white)=rvCount(board);val empty=board.count{it==0}
 if(empty==0||rvLegal(board,player).isEmpty()&&rvLegal(board,other).isEmpty()){
  val diff=if(player==1)black-white else white-black
  return if(diff>0)100000+diff else if(diff<0)-100000+diff else 0
 }
 var value=0
 for(i in 0..63){if(board[i]==player)value+=rvWeights[i];if(board[i]==other)value-=rvWeights[i]}
 val mobility=rvLegal(board,player).size-rvLegal(board,other).size
 val disks=if(player==1)black-white else white-black
 return value+mobility*8+(if(empty<15)disks*6 else disks)
}
private fun rvMinimax(board:List<Int>,turn:Int,player:Int,depth:Int,alpha0:Int,beta0:Int):Int{
 val actions=rvLegal(board,turn)
 if(depth<=0)return rvEvaluate(board,player)
 if(actions.isEmpty()){
  if(rvLegal(board,3-turn).isEmpty())return rvEvaluate(board,player)
  return rvMinimax(board,3-turn,player,depth-1,alpha0,beta0)
 }
 val maximizing=turn==player;var alpha=alpha0;var beta=beta0
 var best=if(maximizing)Int.MIN_VALUE else Int.MAX_VALUE
 val ordered=actions.sortedByDescending{rvWeights[it]}
 for(index in ordered){
  val child=rvApply(board,turn,index)?:continue
  val value=rvMinimax(child,3-turn,player,depth-1,alpha,beta)
  best=if(maximizing)maxOf(best,value)else minOf(best,value)
  if(maximizing)alpha=maxOf(alpha,best)else beta=minOf(beta,best)
  if(beta<=alpha)break
 }
 return best
}
private fun rvChoose(board:List<Int>,player:Int,difficulty:String):Int?{
 val options=rvLegal(board,player);if(options.isEmpty())return null
 if(difficulty=="easy")return options.random()
 val depth=if(difficulty=="hard")4 else 2
 val evaluated=options.map{index->
  val child=rvApply(board,player,index)!!
  val score=rvMinimax(child,3-player,player,depth-1,Int.MIN_VALUE/2,Int.MAX_VALUE/2)+(if(difficulty=="medium")rvFlips(board,player,index).size/2 else 0)
  index to score
 }
 val best=evaluated.maxOf{it.second}
 return evaluated.filter{it.second>=best-(if(difficulty=="medium")6 else 0)}.random().first
}
private fun rvSave(context:Context,g:RvGame){
 val history=JSONArray().apply{g.history.forEach{put(JSONObject().put("b",JSONArray(it.board)).put("t",it.turn).put("p",it.pass?:0).put("o",it.over))}}
 val j=JSONObject().put("b",JSONArray(g.board)).put("t",g.turn).put("p",g.pass?:0).put("o",g.over).put("m",g.mode).put("d",g.difficulty).put("s",g.seconds).put("h",history)
 context.getSharedPreferences(RV_PREF,0).edit().putString("game",j.toString()).apply()
}
private fun rvLoad(context:Context):RvGame? {
 return try{
  val j=JSONObject(context.getSharedPreferences(RV_PREF,0).getString("game",null)?:return null)
  fun arr(a:JSONArray)=(0 until a.length()).map{a.getInt(it)}
  val b=arr(j.getJSONArray("b"));val turn=j.optInt("t");val mode=j.optString("m");val difficulty=j.optString("d")
  if(b.size!=64||b.any{it !in 0..2}||turn !in 1..2||mode !in listOf("cpu","local")||difficulty !in listOf("easy","medium","hard"))return null
  val hj=j.optJSONArray("h")?:JSONArray()
  val history=(0 until hj.length()).mapNotNull{i->hj.optJSONObject(i)?.let{x->val board=arr(x.getJSONArray("b"));if(board.size==64&&board.all{v->v in 0..2})RvMove(board,x.optInt("t",1),x.optInt("p").takeIf{it in 1..2},x.optBoolean("o"))else null}}.takeLast(120)
  RvGame(b,turn,j.optInt("p").takeIf{it in 1..2},j.optBoolean("o"),true,mode,difficulty,j.optInt("s").coerceAtLeast(0),history)
 }catch(_:Exception){null}
}
private fun rvNew(mode:String,difficulty:String)=RvGame(rvInitial(),1,null,false,true,mode,difficulty,0,emptyList())
private fun rvClock(seconds:Int)=String.format(java.util.Locale.ROOT,"%02d:%02d",seconds/60,seconds%60)
private fun rvPlay(g:RvGame,index:Int):RvGame{
 val board=rvApply(g.board,g.turn,index)?:return g
 val next=rvNext(board,g.turn)
 val history=(g.history+RvMove(g.board,g.turn,g.pass,g.over)).takeLast(120)
 return g.copy(board=board,turn=next.first?:g.turn,pass=next.second,over=next.third,paused=next.third,history=history)
}

@Composable
fun ReversiFeatureScreen(onBack:()->Unit){
 val context=LocalContext.current
 var game by remember{mutableStateOf(rvLoad(context)?:rvNew("cpu","medium"))}
 var settings by remember{mutableStateOf(false)}
 var newMode by remember{mutableStateOf(game.mode)}
 var newDifficulty by remember{mutableStateOf(game.difficulty)}
 var busyAI by remember{mutableStateOf(false)}
 LaunchedEffect(game){rvSave(context,game)}
 LaunchedEffect(game.paused,game.over){
  while(!game.paused&&!game.over){delay(1000);game=game.copy(seconds=game.seconds+1)}
 }
 LaunchedEffect(game.turn,game.paused,game.over,game.mode,game.difficulty){
  if(!game.paused&&!game.over&&game.mode=="cpu"&&game.turn==RV_WHITE){
   busyAI=true
   val board=game.board;val difficulty=game.difficulty
   val moves=rvLegal(board,RV_WHITE)
   if(moves.isEmpty()){
    val next=rvNext(board,RV_BLACK)
    game=game.copy(turn=next.first?:game.turn,pass=next.second,over=next.third,paused=next.third)
   }else{
    delay(350)
    val move=withContext(Dispatchers.Default){rvChoose(board,RV_WHITE,difficulty)}
    if(move!=null&&!game.paused&&!game.over&&game.turn==RV_WHITE)game=rvPlay(game,move)
   }
   busyAI=false
  }
 }
 val score=rvCount(game.board)
 val legal=if(!game.paused&&!game.over&&(game.mode=="local"||game.turn==RV_BLACK))rvLegal(game.board,game.turn).toSet()else emptySet()
 Column(Modifier.fillMaxSize().background(reversiBackground).padding(10.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
   Text("ReversiFunny",color=Color.White,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
   TextButton(onClick=onBack){Text("‹ Παιχνίδια")}
  }
  Card(shape=RoundedCornerShape(13.dp),colors=CardDefaults.cardColors(containerColor=rvPanel),border=BorderStroke(1.dp,Color(0xFF274A6D)),elevation=CardDefaults.cardElevation(defaultElevation=10.dp)){
   Row(Modifier.fillMaxWidth().padding(9.dp),horizontalArrangement=Arrangement.SpaceAround){
    Column(horizontalAlignment=Alignment.CenterHorizontally){Text("Μαύρα",color=Color(0xFFB8C7D9),fontSize=10.sp);Text(score.first.toString(),color=Color.White,fontWeight=FontWeight.Bold)}
    Column(horizontalAlignment=Alignment.CenterHorizontally){Text("Χρόνος",color=Color(0xFFB8C7D9),fontSize=10.sp);Text(rvClock(game.seconds),color=Color.White,fontWeight=FontWeight.Bold)}
    Column(horizontalAlignment=Alignment.CenterHorizontally){Text("Λευκά",color=Color(0xFFB8C7D9),fontSize=10.sp);Text(score.second.toString(),color=Color.White,fontWeight=FontWeight.Bold)}
   }
  }
  Text(if(game.over){if(score.first>score.second)"Νίκησαν τα μαύρα!" else if(score.second>score.first)"Νίκησαν τα λευκά!" else "Ισοπαλία!"}else if(game.paused)"Σε παύση" else if(game.mode=="cpu"&&game.turn==RV_WHITE)"Σειρά υπολογιστή (λευκά)" else "Σειρά: "+if(game.turn==RV_BLACK)"Μαύρα" else "Λευκά",color=Color(0xFFB8C7D9),fontSize=12.sp)
  LazyVerticalGrid(columns=GridCells.Fixed(8),modifier=Modifier.fillMaxWidth().aspectRatio(1f),userScrollEnabled=false){
   itemsIndexed(game.board){index,value->
    val row=index/8;val col=index%8
    Box(Modifier.aspectRatio(1f).background(if((row+col)%2==0)rvGreen else Color(0xFF12583F)).border(0.5.dp,Color(0xFF8DD6B1)).clickable(enabled=index in legal&&!busyAI){game=rvPlay(game,index)},contentAlignment=Alignment.Center){
     if(value!=0)Box(Modifier.fillMaxSize(.78f).background(if(value==RV_BLACK)Color(0xFF080D12)else Color(0xFFF4F7FA),CircleShape).border(1.dp,Color(0xFF8DB5A0),CircleShape))
     else if(index in legal)Box(Modifier.size(8.dp).background(Color(0xFFFFD166),CircleShape))
    }
   }
  }
  Text(if(game.pass!=null)(if(game.pass==RV_BLACK)"Τα μαύρα" else "Τα λευκά")+" δεν έχουν κίνηση." else if(game.paused)"Η παρτίδα αποθηκεύτηκε." else if(busyAI)"Ο υπολογιστής σκέφτεται…" else "Παίξε σε ένα φωτεινό τετράγωνο.",color=Color(0xFFB8C7D9),fontSize=11.sp)
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
   Button(onClick={game=game.copy(paused=!game.paused)},enabled=!game.over,modifier=Modifier.weight(1f)){Text(if(game.paused)"▶ Συνέχεια" else "Ⅱ Παύση",fontSize=11.sp)}
   OutlinedButton(onClick={
    if(game.history.isNotEmpty()){
     val count=if(game.mode=="cpu"&&game.turn==RV_BLACK)2 else 1
     val targetIndex=(game.history.size-count).coerceAtLeast(0)
     val target=game.history[targetIndex]
     game=game.copy(board=target.board,turn=target.turn,pass=target.pass,over=false,paused=false,history=game.history.take(targetIndex))
    }
   },enabled=game.history.isNotEmpty()&&!game.paused&&!game.over,modifier=Modifier.weight(1f)){Text("Αναίρεση",fontSize=11.sp)}
   OutlinedButton(onClick={newMode=game.mode;newDifficulty=game.difficulty;settings=true},modifier=Modifier.weight(1f)){Text("Ρυθμίσεις",fontSize=11.sp)}
  }
  Button(onClick={game=rvNew(game.mode,game.difficulty)},modifier=Modifier.fillMaxWidth()){Text("Νέα παρτίδα")}
 }
 if (settings) {
  AlertDialog(
   onDismissRequest = { settings = false },
   title = { Text("Ρυθμίσεις Reversi") },
   text = {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
     Text("Τρόπος παιχνιδιού")
     listOf("cpu" to "Εναντίον υπολογιστή", "local" to "Δύο παίκτες").forEach { (key, label) ->
      OutlinedButton(
       onClick = { newMode = key },
       modifier = Modifier.fillMaxWidth()
      ) {
       Text((if (newMode == key) "✓ " else "") + label)
      }
     }
     Text("Δυσκολία")
     listOf("easy" to "Εύκολη", "medium" to "Μέτρια", "hard" to "Δύσκολη").forEach { (key, label) ->
      OutlinedButton(
       onClick = { newDifficulty = key },
       enabled = newMode == "cpu",
       modifier = Modifier.fillMaxWidth()
      ) {
       Text((if (newDifficulty == key) "✓ " else "") + label)
      }
     }
    }
   },
   confirmButton = {
    Button(onClick = {
     game = rvNew(newMode, newDifficulty)
     settings = false
    }) { Text("Νέο παιχνίδι") }
   },
   dismissButton = {
    TextButton(onClick = { settings = false }) { Text("Ακύρωση") }
   }
  )
 }
}
