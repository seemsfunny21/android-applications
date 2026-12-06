package gr.seemsfunny.activitybridge

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp


/**
 * Browser shell's compact app-grid control, shared by every native feature.
 */
@Composable
fun ApplicationsBackButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .width(124.dp)
            .height(52.dp)
            .clickable(onClick = onClick, role = Role.Button),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 36.dp)
                .clip(shape)
                .background(Color(0xFF153652))
                .border(1.dp, Color(0xFF4576A1), shape)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Canvas(Modifier.size(17.dp)) {
                val gap = 1.7.dp.toPx()
                val cell = (size.width - gap * 2f) / 3f
                for (row in 0..2) for (column in 0..2) {
                    drawRoundRect(
                        color = Color(0xFFE9F5FF),
                        topLeft = Offset(column * (cell + gap), row * (cell + gap)),
                        size = Size(cell, cell),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.dp.toPx())
                    )
                }
            }
            Text("Εφαρμογές", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE9F5FF))
        }
    }
}
