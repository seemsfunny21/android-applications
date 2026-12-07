package com.seemsfunny21.zeldatraveler

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Night = Color(0xFF07120F)
private val Panel = Color(0xFF10221B)
private val Gold = Color(0xFFD8B66A)
private val SoftGold = Color(0xFFF0DDAA)
private val Muted = Color(0xFF9BA99F)

@Composable
fun ZeldaTravelerScreen(steps: Long, message: String, isBusy: Boolean, onSync: () -> Unit) {
    var selectedTab by remember { mutableStateOf(GameTab.MAP) }
    val icons = listOf(Icons.Default.Explore, Icons.Default.Inventory2, Icons.Default.MenuBook, Icons.Default.Forum)
    MaterialTheme(colorScheme = darkColorScheme(
        background = Night, surface = Panel, primary = Gold, onPrimary = Night,
        onBackground = SoftGold, onSurface = SoftGold
    )) {
        Scaffold(containerColor = Night, bottomBar = {
            NavigationBar(containerColor = Panel, contentColor = Gold) {
                GameTab.entries.forEachIndexed { index, tab ->
                    NavigationBarItem(selected = selectedTab == tab, onClick = { selectedTab = tab },
                        icon = { Icon(icons[index], contentDescription = tab.title) },
                        label = { Text(tab.title, fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Gold,
                            selectedTextColor = SoftGold, indicatorColor = Color(0xFF27392D),
                            unselectedIconColor = Muted, unselectedTextColor = Muted))
                }
            }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).background(Night)
                .padding(horizontal = 18.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("A LINK TO THE PAST", color = Gold, fontSize = 11.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                Text("STEP ADVENTURE", color = SoftGold, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                Text("Η περιπέτειά σου ξεκινά στον πραγματικό κόσμο.", color = Muted, fontSize = 13.sp)
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Η σημερινή σου πορεία", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(steps.toString(), color = SoftGold, fontSize = 38.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(8.dp))
                            Text("βήματα σήμερα", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 7.dp))
                        }
                        LinearProgressIndicator(progress = { (steps.toFloat() / 2500f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(7.dp), color = Gold,
                            trackColor = Color(0xFF29382F))
                        Text((steps * 100 / 2500).coerceAtMost(100).toString() + "% του πρώτου στόχου • 2.500 βήματα",
                            color = Muted, fontSize = 11.sp)
                        Button(onClick = onSync, enabled = !isBusy, modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night),
                            shape = RoundedCornerShape(14.dp)) {
                            Text(if (isBusy) "ΣΥΓΧΡΟΝΙΣΜΟΣ..." else "ΣΥΓΧΡΟΝΙΣΜΟΣ ΒΗΜΑΤΩΝ", fontWeight = FontWeight.Bold)
                        }
                        Text(message, color = Muted, fontSize = 11.sp)
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(selectedTab.title.uppercase(), color = Gold, fontSize = 12.sp,
                            fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        when (selectedTab) {
                            GameTab.MAP -> {
                                Text("Ο κόσμος του Hyrule", color = SoftGold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                Text("Η native πλοήγηση έχει στηθεί. Η ακριβής απεικόνιση του χάρτη και η κίνηση του Link θα συνδεθούν με τα επαληθευμένα δεδομένα του παιχνιδιού στο επόμενο στάδιο.",
                                    color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
                            }
                            GameTab.ITEMS -> {
                                Text("Το σακίδιό σου", color = SoftGold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                Text("Η ενότητα αντικειμένων είναι έτοιμη ως native tab. Θα φορτώσει το εγκεκριμένο atlas αντικειμένων από τα game assets.",
                                    color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
                            }
                            GameTab.QUESTS -> {
                                Text("Η αποστολή σου", color = SoftGold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                Text("Κεφάλαιο 1 · Η αρχή της περιπέτειας", color = SoftGold, fontSize = 14.sp)
                                Text("Οι απαιτήσεις των επόμενων σταδίων θα επανυπολογίζονται μία φορά την ημέρα και όχι σε κάθε συγχρονισμό.",
                                    color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
                            }
                            GameTab.DIALOGUES -> {
                                Text("Χρονικό του ταξιδιού", color = SoftGold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                Text("Εδώ θα εμφανίζονται οι αφηγηματικές σκηνές και οι διάλογοι της περιπέτειας.",
                                    color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
                            }
                        }
                    }
                }
                Text("NATIVE ANDROID • KOTLIN / JETPACK COMPOSE", color = Color(0xFF617268), fontSize = 9.sp)
            }
        }
    }
}
