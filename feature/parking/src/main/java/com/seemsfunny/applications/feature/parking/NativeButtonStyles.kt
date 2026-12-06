package com.seemsfunny.applications.feature.parking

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

private val NativePrimaryTop = Color(0xFF2F8DFF)
private val NativePrimaryBottom = Color(0xFF136DF0)
private val NativeSecondaryTop = Color(0xFF255C99)
private val NativeSecondaryBottom = Color(0xFF1E4E8D)
private val NativePrimaryBorder = Color(0x3DB4DDFF)
private val NativeSecondaryBorder = Color(0xFF6098D6)
private val NativeButtonForeground = Color(0xFFF6FBFF)
private val NativeButtonAccent = Color(0xFF34A0FF)
private val NativeButtonRadius = 16.dp
private val NativeButtonMinHeight = 44.dp
private val NativeButtonPadding = PaddingValues(horizontal = 10.dp, vertical = 13.dp)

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
    val buttonModifier = modifier
        .heightIn(min = NativeButtonMinHeight)
        .shadow(24.dp, shape)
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
        border = BorderStroke(1.dp, if (enabled) NativeButtonBorder else NativeButtonBorder.copy(alpha = 0.45f))
    ) {
        CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(fontSize = Bold.sp, fontWeight = FontWeight.Bold)) {
            Row(Modifier.fillMaxWidth().padding(contentPadding), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically, content = content)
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
        package com.seemsfunny.applications.feature.parking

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

private val NativePrimaryTop = Color(0xFF2F8DFF)
private val NativePrimaryBottom = Color(0xFF136DF0)
private val NativeSecondaryTop = Color(0xFF255C99)
private val NativeSecondaryBottom = Color(0xFF1E4E8D)
private val NativePrimaryBorder = Color(0x3DB4DDFF)
private val NativeSecondaryBorder = Color(0xFF6098D6)
private val NativeButtonForeground = Color(0xFFF6FBFF)
private val NativeButtonAccent = Color(0xFF34A0FF)
private val NativeButtonRadius = 16.dp
private val NativeButtonMinHeight = 44.dp
private val NativeButtonPadding = PaddingValues(horizontal = 10.dp, vertical = 13.dp)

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
    val buttonModifier = modifier
        .heightIn(min = NativeButtonMinHeight)
        .shadow(24.dp, shape)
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
        border = BorderStroke(1.dp, if (enabled) NativeButtonBorder else NativeButtonBorder.copy(alpha = 0.45f))
    ) {
        CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(fontSize = Bold.sp, fontWeight = FontWeight.Bold)) {
            Row(Modifier.fillMaxWidth().padding(contentPadding), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically, content = content)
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
        border = BorderStroke(1.dp, NativePrimaryBorder.copy(alpha = if (enabled) 1f else 0.45f))
    ) {
        CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(fontSize = Bold.sp, fontWeight = FontWeight.SemiBold)) {
            Row(Modifier.fillMaxWidth().padding(contentPadding), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically, content = content)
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
        modifier = modifier.heightIn(min = 32.dp),
        shape = RoundedCornerShape(NativeButtonRadius),
        color = Color.Transparent,
        contentColor = if (enabled) NativeButtonAccent else NativeButtonAccent.copy(alpha = 0.5f)
    ) {
        CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(fontSize = Bold.sp, fontWeight = FontWeight.SemiBold)) {
            Row(Modifier.padding(contentPadding), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically, content = content)
        }
    }
}
