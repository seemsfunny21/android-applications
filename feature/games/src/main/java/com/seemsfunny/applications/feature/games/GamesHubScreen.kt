package com.seemsfunny.applications.feature.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun GamesFeatureScreen(onBack:()->Unit){
 var selected by remember{mutableStateOf("")}
 when(selected){
  "sudoku"->SudokuFeatureScreen(onBack={selected=""})
  "reversi"->ReversiFeatureScreen(onBack={selected=""})
  else->Column(
   Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF183D6D),Color(0xFF071426)))).padding(horizontal=12.dp,vertical=12.dp),
   verticalArrangement=Arrangement.spacedBy(12.dp)
  ){
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
    Text("‹ Εφαρμογές",color=Color(0xFF9DDCFF),fontWeight=FontWeight.SemiBold,modifier=Modifier.clickable(onClick=onBack))
    Text("© 2026 seemsfunny",color=Color(0xFFA9CAE9).copy(alpha=.75f),fontSize=10.sp)
   }
   Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)){
    Text("🎮",fontSize=38.sp)
    Text("Επιλογή παιχνιδιού",color=Color.White,fontWeight=FontWeight.Bold,fontSize=24.sp)
    Text("Διάλεξε παιχνίδι. Η πρόοδός σου αποθηκεύεται στη συσκευή.",color=Color(0xFFBED8F2),fontSize=11.sp,textAlign=TextAlign.Center)
   }
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp)){
    Card(
     modifier=Modifier.weight(1f).heightIn(min=174.dp).clickable{selected="sudoku"},
     colors=CardDefaults.cardColors(containerColor=Color(0xFF163C68)),
     border=BorderStroke(1.dp,Color(0xFF5DA8F2))
    ){
     Column(Modifier.fillMaxWidth().padding(10.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(7.dp)){
      Text("🔢",fontSize=36.sp)
      Text("SudokuFunny",color=Color.White,fontWeight=FontWeight.Bold,fontSize=14.sp,textAlign=TextAlign.Center)
      Text("Sudoku 9×9",color=Color(0xFFCEE5FF),fontSize=11.sp)
      Text("4 επίπεδα · Σημειώσεις",color=Color(0xFFA7C8E6),fontSize=10.sp,textAlign=TextAlign.Center)
      Button(onClick={selected="sudoku"},modifier=Modifier.fillMaxWidth()){Text("Παίξε")}
     }
    }
    Card(
     modifier=Modifier.weight(1f).heightIn(min=174.dp).clickable{selected="reversi"},
     colors=CardDefaults.cardColors(containerColor=Color(0xFF163C68)),
     border=BorderStroke(1.dp,Color(0xFF5DA8F2))
    ){
     Column(Modifier.fillMaxWidth().padding(10.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(7.dp)){
      Text("⚫⚪",fontSize=34.sp)
      Text("ReversiFunny",color=Color.White,fontWeight=FontWeight.Bold,fontSize=14.sp,textAlign=TextAlign.Center)
      Text("Reversi 8×8",color=Color(0xFFCEE5FF),fontSize=11.sp)
      Text("Υπολογιστής ή 2 παίκτες",color=Color(0xFFA7C8E6),fontSize=10.sp,textAlign=TextAlign.Center)
      Button(onClick={selected="reversi"},modifier=Modifier.fillMaxWidth()){Text("Παίξε")}
     }
    }
   }
  }
 }
}
