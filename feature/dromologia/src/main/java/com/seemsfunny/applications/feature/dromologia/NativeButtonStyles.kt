package com.seemsfunny.applications.feature.dromologia

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text

private val NativePrimaryTop = Color(0xFF159BFF)
private val NativePrimaryBottom = Color(0xFF075BC9)
private val NativeSecondaryTop = Color(0xFF275B8E)
private val NativeSecondaryBottom = Color(0xFF17416D)
private val NativePrimaryBorder = Color(0xFF82DBFF)
private val NativeSecondaryBorder = Color(0xFF71A6D1)
private val NativeButtonForeground = Color(0xFFFFFFFF)
private val NativeButtonAccent = Color(0xFF8DC3FF)
private val NativeButtonRadius = 13.dp
private val NativeButtonMinHeight = 46.dp
private val NativeButtonPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)

@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = NativeButtonPadding,
    colors: ButtonColors? = null,
    content: @Composable RowScope.() -> Unit
) {
    val shape = RoundedCornerShape(NativeButtonRadius)
    val contentColor = colors?.contentColor(enabled)?.value ?: NativeButtonForeground
    val buttonModifier = modifier.heightIn(min = NativeButtonMinHeight)
        .shadow(4.dp, shape)
        .background(
            if (colors == null) Brush.linearGradient(listOf(NativePrimaryTop, NativePrimaryBottom))
            else Brush.linearGradient(listOf(colors.containerColor(enabled).value, colors.containerColor(enabled).value)),
            shape
        )
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = buttonModifier,
        shape = shape,
        color = Color.Transparent,
        contentColor = if (enabled) contentColor else contentColor.copy(alpha = 0.62f),
        border = BorderStroke(1.dp, NativePrimaryBorder.copy(alpha = if (enabled) 1f else 0.45f))
    ) {
        CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)) {
            Row(Modifier.padding(contentPadding), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically, content = content)
        }
    }
}

@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = NativeButtonPadding,
    content: @Composable RowScope.() -> Unit
) {
    val shape = RoundedCornerShape(NativeButtonRadius)
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = NativeButtonMinHeight).background(Brush.linearGradient(listOf(NativeSecondaryTop, NativeSecondaryBottom)), shape),
        shape = shape,
        color = Color.Transparent,
        contentColor = if (enabled) NativeButtonForeground else NativeButtonForeground.copy(alpha = 0.62f),
        border = BorderStroke(1.dp, NativeSecondaryBorder.copy(alpha = if (enabled) 1f else 0.45f))
    ) {
        CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold)) {
            Row(Modifier.padding(contentPadding), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically, content = content)
        }
    }
}

@Composable
fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
    content: @Composable RowScope.() -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 32.dp)
            .background(Brush.linearGradient(listOf(NativeSecondaryTop, NativeSecondaryBottom)), RoundedCornerShape(NativeButtonRadius)),
        shape = RoundedCornerShape(NativeButtonRadius),
        color = Color.Transparent,
        contentColor = if (enabled) NativeButtonAccent else NativeButtonAccent.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, NativeSecondaryBorder.copy(alpha = if (enabled) 1f else 0.45f))
    ) {
        CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold)) {
            Row(Modifier.padding(contentPadding), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically, content = content)
        }
    }
}

 
@Composable
fun NativeBackButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Surface(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 36.dp),
        shape = shape,
        color = Color(0xFF153652),
        contentColor = Color(0xFFE9F5FF),
        border = BorderStroke(1.dp, Color(0xFF4576A1))
    ) {
        CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold)) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) { Text("‹ Εφαρμογές") }
        }
    }
}
