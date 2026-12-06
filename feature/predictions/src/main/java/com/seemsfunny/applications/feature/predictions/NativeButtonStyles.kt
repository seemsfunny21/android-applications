package com.seemsfunny.applications.feature.predictions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.CompositionLocalProvider

private val NativeButtonBackground = Color.Transparent
private val NativeButtonBorder = Color(0x8839D98A)
private val NativeButtonForeground = Color(0xFFF2FFF8)
private val NativeButtonAccent = Color(0xFF39D98A)
private val NativeButtonSelectedBackground = Color(0xFF176A4C)
private val NativeButtonSelectedBorder = Color(0x8839D98A)
private val NativeButtonRadius = 10.dp
private val NativeButtonMinHeight = 40.dp
private val NativeButtonPadding = PaddingValues(horizontal = 5.dp, vertical = 8.dp)

@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = NativeButtonPadding,
    colors: ButtonColors? = null,
    content: @Composable RowScope.() -> Unit
) {
    val background = colors?.containerColor(enabled)?.value ?: NativeButtonBackground
    val foreground = colors?.contentColor(enabled)?.value ?: NativeButtonForeground
    val selectedBorder = if (colors != null) NativeButtonSelectedBorder else NativeButtonBorder
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = NativeButtonMinHeight),
        shape = RoundedCornerShape(NativeButtonRadius),
        color = if (enabled) background else background.copy(alpha = 0.55f),
        contentColor = if (enabled) foreground else foreground.copy(alpha = 0.68f),
        border = BorderStroke(1.dp, if (enabled) selectedBorder else selectedBorder.copy(alpha = 0.45f)),
        shadowElevation = if (false ) 1.dp else 0.dp
    ) {
        CompositionLocalProvider(
            LocalTextStyle provides LocalTextStyle.current.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(contentPadding),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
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
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = NativeButtonMinHeight),
        shape = RoundedCornerShape(NativeButtonRadius),
        color = Color.Transparent,
        contentColor = NativeButtonForeground,
        border = BorderStroke(1.dp, if (enabled) NativeButtonBorder else NativeButtonBorder.copy(alpha = 0.45f))
    ) {
        CompositionLocalProvider(
            LocalTextStyle provides LocalTextStyle.current.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(contentPadding),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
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
        contentColor = NativeButtonAccent,
        border = null
    ) {
        CompositionLocalProvider(
            LocalTextStyle provides LocalTextStyle.current.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(contentPadding),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }
    }
}
