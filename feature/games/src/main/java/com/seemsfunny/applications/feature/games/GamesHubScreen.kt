package com.seemsfunny.applications.feature.games

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign

@Composable
fun GamesFeatureScreen(onBack: () -> Unit) {
    var selected by remember { mutableStateOf("") }
    when (selected) {
        "sudoku" -> SudokuFeatureScreen(onBack = { selected = "" })
        "reversi" -> ReversiFeatureScreen(onBack = { selected = "" })
        else -> Column(
            Modifier.fillMaxSize()
                .background(Brush.radialGradient(listOf(Color(0xFF183D6D), Color(0xFF071426))))
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                Modifier.fillMaxWidth().widthIn(max = 652.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NativeBackButton(onClick = onBack)
                GamesHeroArt()
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text("Επιλογή παιχνιδιού", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                    Text(
                        "Διάλεξε παιχνίδι. Η πρόοδός σου αποθηκεύεται ξεχωριστά στη συσκευή.",
                        color = Color(0xFFBED8F2), fontSize = 12.sp, textAlign = TextAlign.Center
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    NativeCard(
                        modifier = Modifier.weight(1f).heightIn(min = 160.dp).clickable { selected = "sudoku" }
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            GameMark("🔢")
                            Text("SudokuFunny", color = Color(0xFFF6FBFF), fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center)
                            Text("Sudoku 9×9", color = Color(0xFFCEE5FF), fontSize = 12.sp, textAlign = TextAlign.Center)
                            Text("4 επίπεδα · Σημειώσεις", color = Color(0xFFA7C8E6), fontSize = 9.sp, textAlign = TextAlign.Center)
                        }
                    }
                    NativeCard(
                        modifier = Modifier.weight(1f).heightIn(min = 160.dp).clickable { selected = "reversi" }
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            GameMark("⚫")
                            Text("ReversiFunny", color = Color(0xFFF6FBFF), fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center)
                            Text("Reversi 8×8", color = Color(0xFFCEE5FF), fontSize = 12.sp, textAlign = TextAlign.Center)
                            Text("Υπολογιστής ή 2 παίκτες", color = Color(0xFFA7C8E6), fontSize = 9.sp, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GameMark(symbol: String) {
    Box(
        Modifier.size(width = 65.dp, height = 46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF1C507A), Color(0xFF0C335B))))
            .border(1.dp, Color(0x7884C9FF), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, fontSize = 30.sp, color = Color(0xFFBDE8FF))
    }
}

@Composable
private fun GamesHeroArt() {
    BoxWithConstraints(
        Modifier.fillMaxWidth().aspectRatio(3f)
            .clip(RoundedCornerShape(23.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF071B37), Color(0xFF164578), Color(0xFF07172F))))
            .border(1.dp, Color(0x4D7BC9FF), RoundedCornerShape(23.dp))
    ) {
        val w = maxWidth
        val h = maxHeight
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val sx = size.width / 900f
            val sy = size.height / 300f
            val grid = Color(0x1489CFFF)
            for (x in 390..900 step 42) drawLine(grid, androidx.compose.ui.geometry.Offset(x*sx,0f), androidx.compose.ui.geometry.Offset(x*sx,size.height),1f)
            for (y in 48..258 step 42) drawLine(grid, androidx.compose.ui.geometry.Offset(390*sx,y*sy), androidx.compose.ui.geometry.Offset(size.width,y*sy),1f)
            drawCircle(Color(0x2644B8F7), radius=185*sy, center=androidx.compose.ui.geometry.Offset(719*sx,142*sy))
            drawCircle(Color(0x425DBDFF), radius=129*sy, center=androidx.compose.ui.geometry.Offset(722*sx,138*sy), style=Stroke(2*sy))
            drawCircle(Color(0x457DD5FF), radius=100*sy, center=androidx.compose.ui.geometry.Offset(722*sx,138*sy), style=Stroke(2*sy))
            val cardShape = RoundedCornerShape(12.dp)
            drawRoundRect(Color(0xFF081F3A), topLeft=androidx.compose.ui.geometry.Offset(570*sx,64*sy), size=androidx.compose.ui.geometry.Size(126*sx,155*sy), cornerRadius=androidx.compose.ui.geometry.CornerRadius(16*sy,16*sy))
            drawRoundRect(Color(0xFF31679D), topLeft=androidx.compose.ui.geometry.Offset(586*sx,81*sy), size=androidx.compose.ui.geometry.Size(94*sx,121*sy), cornerRadius=androidx.compose.ui.geometry.CornerRadius(9*sy,9*sy))
            drawRoundRect(Color(0xFFE5F4FF), topLeft=androidx.compose.ui.geometry.Offset(666*sx,47*sy), size=androidx.compose.ui.geometry.Size(108*sx,144*sy), cornerRadius=androidx.compose.ui.geometry.CornerRadius(16*sy,16*sy))
            drawRoundRect(Color(0xFF174A77), topLeft=androidx.compose.ui.geometry.Offset(676*sx,57*sy), size=androidx.compose.ui.geometry.Size(88*sx,124*sy), cornerRadius=androidx.compose.ui.geometry.CornerRadius(10*sy,10*sy))
            drawRoundRect(Color(0xFFE6F6FF), topLeft=androidx.compose.ui.geometry.Offset(774*sx,137*sy), size=androidx.compose.ui.geometry.Size(92*sx,92*sy), cornerRadius=androidx.compose.ui.geometry.CornerRadius(19*sy,19*sy))
            val pip = Color(0xFF246DB2)
            listOf(Offset(795f,158f),Offset(845f,158f),Offset(820f,183f),Offset(795f,208f),Offset(845f,208f)).forEach { drawCircle(pip,8*sy,androidx.compose.ui.geometry.Offset(it.x*sx,it.y*sy)) }
            drawCircle(Color(0x994DCFFF),6*sy,androidx.compose.ui.geometry.Offset(573*sx,77*sy))
            drawCircle(Color(0x99C4EDFF),5*sy,androidx.compose.ui.geometry.Offset(803*sx,52*sy))
        }
        Column(
            Modifier.align(Alignment.CenterStart).padding(start = 18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Παιχνίδια", color = Color(0xFFF8FCFF), fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
            Text("Η συλλογή μου", color = Color(0xFFBFE6FF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Box(Modifier.padding(top = 3.dp).width(92.dp).height(2.dp).background(Color(0xFF61C1FF)))
        }
        Text("♞", modifier = Modifier.align(Alignment.CenterEnd).padding(end = w*0.19f, top = 2.dp), color = Color(0xFFE9FAFF), fontSize = 38.sp)
    }
}
