package com.seemsfunny.applications.feature.reminders

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Native card surface reproducing the source web application's panel treatment. */
@Composable
fun NativeCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .shadow(14.dp, shape)
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF112B50), Color(0xFF0E203A))))
            .border(1.dp, Color(0xFF3B6190), shape),
        content = content
    )
}
