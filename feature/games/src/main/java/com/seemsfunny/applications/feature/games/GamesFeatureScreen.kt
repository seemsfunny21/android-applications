package com.seemsfunny.applications.feature.games

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private val p = Color(0xFF102844)
private val a = Color(0xFF75B7FF)
private val m = Color(0xFFB8C7D9)
private const val PREF = "seemsfunny.sudoku.native"
private data class Move(val i:Int,val v:Int,val n:Int)
private data class Game(val puzzle:List<Int>,val solution:List<Int>,val values:List<Int>,val notes:List<Int>,val seconds:Int,val level:String,val history:List<Move>,val paused:Boolean,val done:Boolean)
private val levels = linkedMapOf("easy" to ("Εύκολο" to 42),"medium" to ("Μέτριο" to 36),"hard" to ("Δύσκολο" to 32),"expert" to ("Ειδικός" to 28))

private fun solutionBoard():List<Int>{
    val bands=(0..2).shuffled().flatMap{b->(0..2).shuffled().map{b*3+it}}
    val stacks=(0..2).shuffled().flatMap{b->(0..2).shuffled().map{b*3+it}}
    val digits=(1..9).shuffled()
    return bands.flatMap{r->stacks.map{c->digits[(r*3+r/3+c)%9]}}
}
private fun countSolutions(input:List<Int>,limit:Int=2):Int{
    val b=input.toIntArray();val rs=IntArray(9);val cs=IntArray(9);val bs=IntArray(9)
    for(i in 0..80){val v=b[i];if(v==0)continue;val r=i/9;val c=i%9;val q=r/3*3+c/3;val bit=1 shl v
        if((rs[r] or cs[c] or bs[q]) and bit!=0)return 0
        rs[r]=rs[r] or bit;cs[c]=cs[c] or bit;bs[q]=bs[q] or bit
    }
    var found=0
    fun visit(){
        if(found>=limit)return
        var best=-1;var maskBest=0;var min=10
        for(i in 0..80)if(b[i]==0){val r=i/9;val c=i%9;val q=r/3*3+c/3;val mask=0x3FE and (rs[r] or cs[c] or bs[q]).inv();val n=Integer.bitCount(mask)
            if(n==0)return
            if(n<min){best=i;maskBest=mask;min=n;if(n==1)break}
        }
        if(best<0){found++;return}
        val r=best/9;val c=best%9;val q=r/3*3+c/3;var mask=maskBest
        while(mask!=0&&found<limit){val bit=mask and -mask;mask=mask and (mask-1);val v=Integer.numberOfTrailingZeros(bit)
            b[best]=v;rs[r]=rs[r] or bit;cs[c]=cs[c] or bit;bs[q]=bs[q] or bit;visit()
            b[best]=0;rs[r]=rs[r] xor bit;cs[c]=cs[c] xor bit;bs[q]=bs[q] xor bit
        }
    }
    visit();return found
}
private fun createGame(level:String):Game{
    val target=levels[level]?.second?:36
    var best:List<Int>?=null
    repeat(2){
        val board=solutionBoard().toMutableList()
        for(i in (0..80).shuffled()){
            if(board.count{it!=0}<=target)break
            val old=board[i];board[i]=0
            if(countSolutions(board)!=1)board[i]=old
        }
        if(best==null||board.count{it!=0}<best!!.count{it!=0})best=board.toList()
    }
    val puzzle=best!!
    val solution=solutionBoardFromPuzzle(puzzle)
    return Game(puzzle,solution,puzzle,List(81){0},0,level,emptyList(),true,false)
}
private fun solutionBoardFromPuzzle(puzzle:List<Int>):List<Int>{
    val b=puzzle.toIntArray()
    fun solve():Boolean{
        var best=-1;var bestMask=0;var min=10
        for(i in 0..80)if(b[i]==0){val r=i/9;val c=i%9;var mask=0x3FE
            for(k in 0..8){val x=b[r*9+k];val y=b[k*9+c];val z=b[(r/3*3+k/3)*9+c/3*3+k%3];if(x>0)mask=mask and (1 shl x).inv();if(y>0)mask=mask and (1 shl y).inv();if(z>0)mask=mask and (1 shl z).inv()}
            val n=Integer.bitCount(mask);if(n==0)return false;if(n<min){best=i;bestMask=mask;min=n}
        }
        if(best<0)return true
        var mask=bestMask
        while(mask!=0){val bit=mask and -mask;mask=mask and (mask-1);b[best]=Integer.numberOfTrailingZeros(bit);if(solve())return true;b[best]=0}
        return false
    }
    solve();return b.toList()
}
private fun save(context:Context,g:Game){
    val h=JSONArray().apply{g.history.forEach{put(JSONObject().put("i",it.i).put("v",it.v).put("n",it.n))}}
    val j=JSONObject().put("p",JSONArray(g.puzzle)).put("s",JSONArray(g.solution)).put("v",JSONArray(g.values)).put("n",JSONArray(g.notes)).put("t",g.seconds).put("l",g.level).put("h",h).put("d",g.done)
    context.getSharedPreferences(PREF,0).edit().putString("game",j.toString()).apply()
}
private fun load(context:Context):Game? {
    return try {
        val j=JSONObject(context.getSharedPreferences(PREF,0).getString("game",null)?:return null)
        fun arr(k:String)=(0 until j.getJSONArray(k).length()).map{j.getJSONArray(k).getInt(it)}
        val pu=arr("p");val so=arr("s");val va=arr("v");val no=arr("n");val lv=j.getString("l")
        if(listOf(pu,so,va,no).any{it.size!=81}||lv !in levels||pu.indices.any{pu[it]!=0&&pu[it]!=so[it]||pu[it]!=0&&va[it]!=pu[it]})return null
        val hj=j.optJSONArray("h")?:JSONArray();val hist=(0 until hj.length()).mapNotNull{hj.optJSONObject(it)?.let{Move(it.optInt("i"),it.optInt("v"),it.optInt("n"))}}.filter{it.i in 0..80&&it.v in 0..9&&it.n in 0..1022}.takeLast(120)
        Game(pu,so,va,no,j.optInt("t"),lv,hist,true,j.optBoolean("d"))
    } catch(_:Exception) { null }
}
private fun clock(s:Int)=String.format(Locale.ROOT,"%02d:%02d",s/60,s%60)


@Composable
fun GamesFeatureScreen(onBack:()->Unit){
    var selected by remember { mutableStateOf("") }
    when(selected){
        "sudoku" -> SudokuFeatureScreen(onBack={ selected="" })
        "reversi" -> ReversiFeatureScreen(onBack={ selected="" })
        else -> Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text("Παιχνίδια", color=Color.White, style=MaterialTheme.typography.headlineMedium)
            Card(colors=CardDefaults.cardColors(containerColor=p)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement=Arrangement.spacedBy(7.dp)) {
                    Text("🔢 SudokuFunny", color=Color.White, style=MaterialTheme.typography.titleLarge)
                    Text("Τέσσερα επίπεδα δυσκολίας και αποθήκευση παρτίδας.", color=m, fontSize=11.sp)
                    Button(onClick={ selected="sudoku" }, modifier=Modifier.fillMaxWidth()) { Text("Παίξε Sudoku") }
                }
            }
            Card(colors=CardDefaults.cardColors(containerColor=p)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement=Arrangement.spacedBy(7.dp)) {
                    Text("⚫ ReversiFunny", color=Color.White, style=MaterialTheme.typography.titleLarge)
                    Text("Εναντίον υπολογιστή ή δύο παίκτες στην ίδια συσκευή.", color=m, fontSize=11.sp)
                    Button(onClick={ selected="reversi" }, modifier=Modifier.fillMaxWidth()) { Text("Παίξε Reversi") }
                }
            }
            OutlinedButton(onClick=onBack, modifier=Modifier.fillMaxWidth()) { Text("‹ Επιστροφή στις εφαρμογές") }
            Text("© 2026 seemsfunny", color=m, fontSize=10.sp)
        }
    }
}

@Composable
fun SudokuFeatureScreen(onBack:()->Unit){
    val context=LocalContext.current
    val scope= rememberCoroutineScope()
    var game by remember{mutableStateOf(load(context))}
    var selected by remember{mutableIntStateOf(40)}
    var noteMode by remember{mutableStateOf(false)}
    var difficulty by remember{mutableStateOf("medium")}
    var settings by remember{mutableStateOf(false)}
    var confirm by remember{mutableStateOf(false)}
    var busy by remember{mutableStateOf(false)}
    LaunchedEffect(Unit){if(game==null){busy=true;game=withContext(Dispatchers.Default){createGame("medium")};busy=false}else selected=game!!.values.indices.firstOrNull{game!!.values[it]==0&&game!!.puzzle[it]==0}?:40}
    LaunchedEffect(game){game?.let{save(context,it)}}
    LaunchedEffect(game?.paused,game?.done){while(game!=null&&game?.paused==false&&game?.done==false){delay(1000);game=game?.copy(seconds=(game?.seconds?:0)+1)}}
    val g=game
    if(g==null){Column(Modifier.fillMaxSize().padding(20.dp)){Button(onClick=onBack){Text("Επιστροφή")};Text(if(busy)"Δημιουργία Sudoku…" else "Φόρτωση…",color=Color.White)};return}
    val sr=selected/9;val sc=selected%9;val sv=g.values[selected]
    Column(Modifier.fillMaxSize().padding(10.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text("SudokuFunny",color=Color.White,fontWeight=FontWeight.Bold,fontSize=20.sp);TextButton(onClick=onBack){Text("‹ Εφαρμογές")}}
        Card(colors=CardDefaults.cardColors(containerColor=p)){Row(Modifier.fillMaxWidth().padding(9.dp),horizontalArrangement=Arrangement.SpaceAround){
            Column(horizontalAlignment=Alignment.CenterHorizontally){Text("Χρόνος",color=m,fontSize=10.sp);Text(clock(g.seconds),color=Color.White,fontWeight=FontWeight.Bold)}
            Column(horizontalAlignment=Alignment.CenterHorizontally){Text("Συμπληρωμένα",color=m,fontSize=10.sp);Text(g.values.count{it!=0}.toString()+"/81",color=Color.White,fontWeight=FontWeight.Bold)}
            Column(horizontalAlignment=Alignment.CenterHorizontally){Text("Επίπεδο",color=m,fontSize=10.sp);Text(levels[g.level]?.first?:"Μέτριο",color=Color.White,fontWeight=FontWeight.Bold)}
        }}
        LazyVerticalGrid(columns=GridCells.Fixed(9),modifier=Modifier.fillMaxWidth().aspectRatio(1f),userScrollEnabled=false){
            itemsIndexed(g.values){i,v->
                val r=i/9;val c=i%9;val fixed=g.puzzle[i]!=0;val peer=r==sr||c==sc||r/3==sr/3&&c/3==sc/3;val same=sv!=0&&sv==v
                val bg=when{selected==i->Color(0xFF17659B);same->Color(0xFF275E72);peer->Color(0xFF183B5B);else->Color(0xFF0B2038)}
                Box(Modifier.aspectRatio(1f).background(bg).border(BorderStroke(if(r%3==0||c%3==0||r==8||c==8)1.dp else .35.dp,Color(0xFF6794B8))).clickable(enabled=!g.paused&&!g.done){selected=i},contentAlignment=Alignment.Center){
                    if(v!=0)Text(v.toString(),color=if(fixed)Color.White else Color(0xFF8DEAFF),fontSize=16.sp,fontWeight=if(fixed)FontWeight.Bold else FontWeight.Medium)
                    else if(g.notes[i]!=0)Text((1..9).filter{g.notes[i] and (1 shl it)!=0}.joinToString(""),color=m,fontSize=7.sp)
                }
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){(1..9).forEach{d->
            val complete=g.values.indices.count{g.values[it]==d&&g.solution[it]==d}==9
            OutlinedButton(onClick={
                if(g.puzzle[selected]!=0)return@OutlinedButton
                val hist=(g.history+Move(selected,g.values[selected],g.notes[selected])).takeLast(120)
                val values=g.values.toMutableList();val notes=g.notes.toMutableList()
                if(noteMode){values[selected]=0;notes[selected]=notes[selected] xor (1 shl d)}else{values[selected]=d;notes[selected]=0}
                val won=values.indices.all{values[it]==g.solution[it]}
                game=g.copy(values=values,notes=notes,history=hist,paused=won,done=won)
                if(won)context.getSharedPreferences(PREF,0).edit().putInt("wins",context.getSharedPreferences(PREF,0).getInt("wins",0)+1).apply()
            },enabled=!g.paused&&!g.done&&!complete,modifier=Modifier.weight(1f).aspectRatio(.82f),contentPadding=PaddingValues(0.dp)){Text(d.toString(),fontSize=13.sp)}
        }}
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
            OutlinedButton(onClick={noteMode=!noteMode},enabled=!g.paused&&!g.done,modifier=Modifier.weight(1f)){Text(if(noteMode)"✓ Σημ." else "Σημειώσεις",fontSize=10.sp)}
            OutlinedButton(onClick={if(!g.paused&&!g.done&&g.puzzle[selected]==0){val v=g.values.toMutableList();val n=g.notes.toMutableList();v[selected]=0;n[selected]=0;game=g.copy(values=v,notes=n,history=(g.history+Move(selected,g.values[selected],g.notes[selected])).takeLast(120))}},enabled=!g.paused&&!g.done,modifier=Modifier.weight(1f)){Text("Σβήσιμο",fontSize=10.sp)}
            OutlinedButton(onClick={val h=g.history.lastOrNull();if(h!=null&&!g.paused&&!g.done){val v=g.values.toMutableList();val n=g.notes.toMutableList();v[h.i]=h.v;n[h.i]=h.n;game=g.copy(values=v,notes=n,history=g.history.dropLast(1));selected=h.i}},enabled=!g.paused&&!g.done&&g.history.isNotEmpty(),modifier=Modifier.weight(1f)){Text("Αναίρεση",fontSize=10.sp)}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
            Button(onClick={game=g.copy(paused=!g.paused)},enabled=!g.done,modifier=Modifier.weight(1f)){Text(if(g.paused)"▶ Συνέχεια" else "Ⅱ Παύση",fontSize=11.sp)}
            OutlinedButton(onClick={settings=true},modifier=Modifier.weight(1f)){Text("Ρυθμίσεις",fontSize=11.sp)}
            Button(onClick={confirm=true},modifier=Modifier.weight(1f)){Text("Νέο παιχνίδι",fontSize=11.sp)}
        }
        if(g.paused&&!g.done)Text("Σε παύση · ο χρόνος δεν μετρά",color=m,fontSize=11.sp)
        if(g.done)Text("🎉 Ολοκληρώθηκε σε "+clock(g.seconds),color=a,fontWeight=FontWeight.Bold)
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Νέο παιχνίδι")},text={Text("Η τρέχουσα παρτίδα θα αντικατασταθεί.")},confirmButton={Button(onClick={
        confirm=false;busy=true;scope.launch{game=withContext(Dispatchers.Default){createGame(difficulty)};selected=game!!.values.indices.firstOrNull{game!!.values[it]==0}?:40;noteMode=false;busy=false}
    }){Text("Συνέχεια")}},dismissButton={TextButton(onClick={confirm=false}){Text("Ακύρωση")}})
    if(settings)AlertDialog(onDismissRequest={settings=false},title={Text("Ρυθμίσεις Sudoku")},text={Column(verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text("Δυσκολία επόμενης παρτίδας")
        levels.forEach{(key,value)->OutlinedButton(onClick={difficulty=key},modifier=Modifier.fillMaxWidth()){Text((if(difficulty==key)"✓ " else "")+value.first)}}
        Text("Νίκες: "+context.getSharedPreferences(PREF,0).getInt("wins",0),color=m,fontSize=12.sp)
    }},confirmButton={Button(onClick={settings=false}){Text("Έγινε")}})
}
