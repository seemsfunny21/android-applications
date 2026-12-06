package com.seemsfunny.applications.feature.voltes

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
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.CompositionLocalProvider

private val NativeButtonBackground = Color(0xFF307DDD)
private val NativeButtonBorder = Color(0xFF80B8FF)
private val NativeButtonForeground = Color(0xFFF2F8FF)
private val NativeButtonAccent = Color(0xFF70BFFF)
private val NativeButtonSecondaryBackground = Color(0xFF22558F)
private val NativeButtonSecondaryBorder = Color(0xFF547EB0)
private val NativeButtonSelectedBorder = Color(0xFF80B8FF)
private val NativeButtonRadius = 13.dp
private val NativeButtonMinHeight = 40.dp
private val NativeButtonPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)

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
            LocalTextStyle provides LocalTextStyle.current.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold)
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
        color = NativeButtonSecondaryBackground,
        contentColor = NativeButtonForeground,
        border = BorderStroke(1.dp, if (enabled) NativeButtonSecondaryBorder else NativeButtonSecondaryBorder.copy(alpha = 0.45f))
    ) {
        CompositionLocalProvider(
            LocalTextStyle provides LocalTextStyle.current.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold)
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
        modifier = modifier.heightIn(min = NativeButtonMinHeight),
        shape = RoundedCornerShape(NativeButtonRadius),
        color = NativeButtonSecondaryBackground,
        contentColor = NativeButtonForeground,
        border = BorderStroke(1.dp, NativeButtonSecondaryBorder)
    ) {
        CompositionLocalProvider(
            LocalTextStyle provides LocalTextStyle.current.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold)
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
