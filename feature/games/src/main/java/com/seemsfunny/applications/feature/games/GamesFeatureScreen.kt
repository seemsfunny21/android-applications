package com.seemsfunny.applications.feature.games

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun GamesFeatureScreen(context: Context, onBack: () -> Unit) {
    var selected by remember { mutableStateOf<String?>(null) }
    when (selected) {
        "sudoku" -> NativeSudokuScreen(context, onBack = { selected = null })
        "reversi" -> NativeReversiScreen(context, onBack = { selected = null })
        else -> Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("‹ Εφαρμογές", color = Color(0xFF75B7FF), modifier = Modifier.clickable(onClick = onBack))
            Text("Παιχνίδια", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Card(Modifier.clickable { selected = "sudoku" }, colors = CardDefaults.cardColors(containerColor = Color(0xFF102844))) {
                Text("Sudoku", color = Color.White, modifier = Modifier.padding(18.dp), fontSize = 17.sp)
            }
            Card(Modifier.clickable { selected = "reversi" }, colors = CardDefaults.cardColors(containerColor = Color(0xFF102844))) {
                Text("Reversi", color = Color.White, modifier = Modifier.padding(18.dp), fontSize = 17.sp)
            }
        }
    }
}
