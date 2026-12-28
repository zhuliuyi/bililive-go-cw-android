package com.zhuliuyi.bililivego.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val BiliBlue = Color(0xFF00A1D6)
private val BiliPink = Color(0xFFFB7299)

private val LightColors = lightColorScheme(
    primary = BiliBlue,
    onPrimary = Color.White,
    secondary = BiliPink,
    onSecondary = Color.White,
    background = Color(0xFFF6F8FA),
    surface = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF4CC9F0),
    onPrimary = Color(0xFF003546),
    secondary = BiliPink,
    onSecondary = Color(0xFF4A0D20),
    background = Color(0xFF101418),
    surface = Color(0xFF181E24),
)

@Composable
fun BililiveTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content,
    )
}
