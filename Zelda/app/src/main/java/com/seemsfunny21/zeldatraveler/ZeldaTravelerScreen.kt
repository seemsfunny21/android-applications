package com.seemsfunny21.zeldatraveler

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Night = Color(0xFF100D09)
private val Wood = Color(0xFF21160D)
private val WoodLight = Color(0xFF3B2613)
private val Gold = Color(0xFFD8AE55)
private val BrightGold = Color(0xFFF5D98E)
private val Parchment = Color(0xFFEAD9B3)
private val ParchmentDark = Color(0xFFD8C091)
private val Ink = Color(0xFF302313)
private val MutedInk = Color(0xFF705632)

@Composable
fun ZeldaTravelerScreen(steps: Long, message: String, isBusy: Boolean, onSync: () -> Unit) {
    var selectedTab by remember { mutableStateOf(GameTab.CHRONICLE) }
    MaterialTheme(colorScheme = darkColorScheme(
        background = Night, surface = Wood, primary = Gold, onPrimary = Night,
        onBackground = BrightGold, onSurface = BrightGold
    )) {
        Scaffold(containerColor = Night, bottomBar = { PremiumBottomBar(selectedTab) { selectedTab = it } }) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).background(Night)
                    .verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PremiumHeader()
                when (selectedTab) {
                    GameTab.CHRONICLE -> { HyruleMapCard(true); JourneyStats(steps); ChroniclePage() }
                    GameTab.MAP -> { HyruleMapCard(false); JourneyStats(steps) }
                    GameTab.ITEMS -> ItemsPage()
                    GameTab.SETTINGS -> SettingsPage()
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun PremiumHeader() {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Wood)
            .border(1.dp, Gold.copy(alpha = .8f), RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("▲", color = BrightGold, fontSize = 23.sp, lineHeight = 22.sp)
            Text("ZELDA", color = Color(0xFFE7B94F), fontSize = 29.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp, lineHeight = 30.sp)
            Text("TRAVELER", color = BrightGold, fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 5.sp)
            Text("STEP BY STEP  •  A LEGENDARY JOURNEY", color = Gold, fontSize = 8.sp, letterSpacing = 1.6.sp)
        }
    }
}

@Composable
private fun OrnatePanel(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(WoodLight)
        .border(2.dp, Gold, RoundedCornerShape(20.dp)).padding(5.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Parchment).padding(10.dp), content = content)
    }
}

@Composable
private fun HyruleMapCard(compact: Boolean) {
    OrnatePanel {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("✦", color = MutedInk, fontSize = 13.sp); Spacer(Modifier.width(8.dp))
            Text("ΧΑΡΤΗΣ ΤΟΥ HYRULE", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
            Spacer(Modifier.width(8.dp)); Text("✦", color = MutedInk, fontSize = 13.sp)
        }
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).border(1.dp, Gold, RoundedCornerShape(10.dp))) {
            Image(painterResource(R.drawable.hyrule_map), "Χάρτης του Hyrule",
                Modifier.fillMaxWidth().aspectRatio(1.34f), contentScale = ContentScale.Crop)
            Box(Modifier.align(Alignment.TopStart).padding(8.dp).clip(RoundedCornerShape(7.dp))
                .background(Wood.copy(alpha = .88f)).padding(horizontal = 9.dp, vertical = 5.dp)) {
                Text(if (compact) "ΑΦΕΤΗΡΙΑ: KAKARIKO" else "Ο ΚΟΣΜΟΣ ΤΟΥ HYRULE", color = BrightGold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun JourneyStats(steps: Long) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Wood)
        .border(1.5.dp, Gold, RoundedCornerShape(16.dp)).padding(vertical = 12.dp, horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically) {
        StatCell("ΒΗΜΑΤΑ", "%,d".format(steps.coerceAtMost(300000L)), Modifier.weight(1f))
        Box(Modifier.width(1.dp).height(38.dp).background(Gold.copy(alpha = .75f)))
        StatCell("ΣΤΟΧΟΣ", "30 ΗΜΕΡΕΣ", Modifier.weight(1f))
        Box(Modifier.width(1.dp).height(38.dp).background(Gold.copy(alpha = .75f)))
        StatCell("ΗΜΕΡΑ", "01 / 30", Modifier.weight(1f))
    }
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = Gold, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Text(value, color = BrightGold, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun ChroniclePage() {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Parchment)
        .border(2.dp, Gold, RoundedCornerShape(18.dp)).padding(13.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("✦  ΗΜΕΡΑ 01 — ΤΟ ΚΑΛΕΣΜΑ ΤΗΣ ZELDA  ✦", color = BrightGold, fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(WoodLight)
                .border(1.dp, Gold, RoundedCornerShape(9.dp)).padding(vertical = 10.dp, horizontal = 7.dp))
        Text("ΤΟ ΧΡΟΝΙΚΟ ΤΟΥ ΗΡΩΑ", color = MutedInk, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        Text("Μια μυστηριώδης φωνή αντήχησε στο σπίτι του Link… Η πριγκίπισσα Zelda, σε κίνδυνο, ζητά τη βοήθειά του. Έτσι ξεκινά μια επική περιπέτεια για τη σωτηρία του βασιλείου του Hyrule.",
            color = Ink, fontSize = 14.sp, lineHeight = 21.sp)
        Box(Modifier.fillMaxWidth().height(1.dp).background(Gold.copy(alpha = .8f)))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(ParchmentDark)
            .border(1.dp, Gold, RoundedCornerShape(13.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("✧  Η ΠΡΩΤΗ ΑΠΟΣΤΟΛΗ", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            Text("Άκου το τηλεπαθητικό κάλεσμα, βρες τον θείο, πάρε το σπαθί και προχώρησε στο κάστρο.",
                color = Ink, fontSize = 13.sp, lineHeight = 19.sp)
        }
        Text("LINK'S HOUSE  →  HYRULE CASTLE", color = MutedInk, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    }
}

@Composable
private fun ItemsPage() {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("ΤΟ ΣΑΚΙΔΙΟ ΤΟΥ ΗΡΩΑ", color = BrightGold, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.4.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        OrnatePanel {
            Image(painterResource(R.drawable.items_atlas), "Συλλογή αντικειμένων",
                Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
        }
    }
}

@Composable
private fun SettingsPage() {
    OrnatePanel {
        Text("ΡΥΘΜΙΣΕΙΣ ΤΑΞΙΔΙΟΥ", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
        Spacer(Modifier.height(8.dp))
        Text("Η εμφάνιση της περιπέτειας είναι σε στάδιο σχεδιασμού. Οι λειτουργίες και τα δεδομένα του παιχνιδιού θα προστεθούν αφού εγκριθεί το γραφικό περιβάλλον.",
            color = Ink, fontSize = 13.sp, lineHeight = 20.sp)
    }
}

@Composable
private fun PremiumBottomBar(selected: GameTab, onSelect: (GameTab) -> Unit) {
    val tabs = listOf(GameTab.CHRONICLE to Icons.Default.MenuBook, GameTab.ITEMS to Icons.Default.Inventory2,
        GameTab.MAP to Icons.Default.Explore, GameTab.SETTINGS to Icons.Default.Settings)
    Row(Modifier.fillMaxWidth().background(Night).padding(horizontal = 8.dp, vertical = 7.dp)
        .border(1.dp, Gold.copy(alpha = .8f), RoundedCornerShape(17.dp)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        tabs.forEach { (tab, icon) ->
            val active = tab == selected
            Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (active) WoodLight else Wood)
                .border(if (active) 1.5.dp else .5.dp, if (active) BrightGold else Gold.copy(alpha = .35f), RoundedCornerShape(12.dp))
                .clickable { onSelect(tab) }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Icon(icon, tab.title, tint = if (active) BrightGold else Gold.copy(alpha = .75f), modifier = Modifier.size(19.dp))
                Text(tab.title.uppercase(), color = if (active) BrightGold else Gold.copy(alpha = .8f),
                    fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = .4.sp)
            }
        }
    }
}
