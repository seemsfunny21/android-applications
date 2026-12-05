package com.seemsfunny.applications.feature.games

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun GamesFeatureScreen(onBack:()->Unit){
 var selected by remember{mutableStateOf("")}
 when(selected){
  "sudoku"->SudokuFeatureScreen(onBack={selected=""})
  "reversi"->ReversiFeatureScreen(onBack={selected=""})
  else->Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
   Text("Παιχνίδια",color=Color.White,style=MaterialTheme.typography.headlineMedium)
   Text("Native παιχνίδια · τοπική αποθήκευση",color=Color(0xFFB8C7D9),fontSize=12.sp)
   Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF102844))){
    Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
     Text("🔢 SudokuFunny",color=Color.White,style=MaterialTheme.typography.titleLarge)
     Text("Λογική, τέσσερα επίπεδα δυσκολίας και αποθήκευση παρτίδας.",color=Color(0xFFB8C7D9),fontSize=11.sp)
     Button(onClick={selected="sudoku"},modifier=Modifier.fillMaxWidth()){Text("Παίξε Sudoku")}
    }
   }
   Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF102844))){
    Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
     Text("⚫ ReversiFunny",color=Color.White,style=MaterialTheme.typography.titleLarge)
     Text("Reversi εναντίον υπολογιστή ή δύο παικτών στην ίδια συσκευή.",color=Color(0xFFB8C7D9),fontSize=11.sp)
     Button(onClick={selected="reversi"},modifier=Modifier.fillMaxWidth()){Text("Παίξε Reversi")}
    }
   }
   OutlinedButton(onClick=onBack,modifier=Modifier.fillMaxWidth()){Text("‹ Επιστροφή στις εφαρμογές")}
   Text("© 2026 seemsfunny",color=Color(0xFFB8C7D9),fontSize=10.sp)
  }
 }
}
