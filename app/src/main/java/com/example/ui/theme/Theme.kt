package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class ApakabarColors(
    val chatCanvas: Color,
    val outgoingBubble: Color,
    val incomingBubble: Color,
    val replyBackground: Color,
    val readTickBlue: Color,
    val mutedText: Color,
    val divider: Color,
    val topBarContainer: Color,
    val topBarContent: Color,
    val isDark: Boolean,
)

val LocalApakabarColors = staticCompositionLocalOf {
    ApakabarColors(
        chatCanvas = LightChatCanvas,
        outgoingBubble = LightOutgoingBubble,
        incomingBubble = LightIncomingBubble,
        replyBackground = LightReplyBg,
        readTickBlue = ReadTickBlue,
        mutedText = LightOnSurfaceMuted,
        divider = LightDivider,
        topBarContainer = EmeraldPrimary,
        topBarContent = Color.White,
        isDark = false
    )
}

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1F4CC),
    onPrimaryContainer = Color(0xFF002116),
    secondary = TealBright,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE7FCE3),
    onSecondaryContainer = Color(0xFF075E54),
    tertiary = MintAccent,
    onTertiary = Color(0xFF002110),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightBackground,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceMuted,
    surfaceContainerLowest = LightBackground,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceVariant,
    outline = Color(0xFFD1D7DB),
    outlineVariant = LightDivider,
    error = Color(0xFFD32F2F),
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = TealBright,
    onPrimary = Color(0xFF00382B),
    primaryContainer = DarkOutgoingBubble,
    onPrimaryContainer = Color(0xFFD9FDD3),
    secondary = MintAccent,
    onSecondary = Color(0xFF00381C),
    secondaryContainer = Color(0xFF182229),
    onSecondaryContainer = Color(0xFFD1F4CC),
    tertiary = ReadTickBlue,
    onTertiary = Color(0xFF002A3A),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceMuted,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = Color(0xFF2A3942),
    outline = Color(0xFF374248),
    outlineVariant = DarkDivider,
    error = Color(0xFFEF5350),
    onError = Color(0xFF3B0909)
)

@Composable
fun ApakabarTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val customColors = if (darkTheme) {
        ApakabarColors(
            chatCanvas = DarkChatCanvas,
            outgoingBubble = DarkOutgoingBubble,
            incomingBubble = DarkIncomingBubble,
            replyBackground = DarkReplyBg,
            readTickBlue = ReadTickBlue,
            mutedText = DarkOnSurfaceMuted,
            divider = DarkDivider,
            topBarContainer = DarkSurfaceVariant,
            topBarContent = DarkOnSurface,
            isDark = true
        )
    } else {
        ApakabarColors(
            chatCanvas = LightChatCanvas,
            outgoingBubble = LightOutgoingBubble,
            incomingBubble = LightIncomingBubble,
            replyBackground = LightReplyBg,
            readTickBlue = ReadTickBlue,
            mutedText = LightOnSurfaceMuted,
            divider = LightDivider,
            topBarContainer = EmeraldPrimary,
            topBarContent = Color.White,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalApakabarColors provides customColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
