package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class MumuExtendedColors(
    val recordActive: Color,
    val recordContainer: Color,
    val readyAccent: Color,
    val readyContainer: Color,
    val incomingBadge: Color,
    val outgoingBadge: Color,
    val manualBadge: Color,
    val studioGlowStart: Color,
    val studioGlowEnd: Color
)

val LocalMumuColors = staticCompositionLocalOf {
    MumuExtendedColors(
        recordActive = RecordCrimson,
        recordContainer = RecordCrimsonSoft,
        readyAccent = SageEmerald,
        readyContainer = SageEmeraldDarkBg,
        incomingBadge = IncomingBlue,
        outgoingBadge = OutgoingAmber,
        manualBadge = ManualViolet,
        studioGlowStart = AmberFlame,
        studioGlowEnd = RecordCrimson
    )
}

private val MumuDarkColorScheme = darkColorScheme(
    primary = AmberFlame,
    onPrimary = Color(0xFF1F1200),
    primaryContainer = AmberContainerDark,
    onPrimaryContainer = AmberGlow,
    secondary = AmberGlow,
    onSecondary = Color(0xFF2B1A00),
    secondaryContainer = StudioElevated,
    onSecondaryContainer = WarmSand,
    tertiary = SageEmerald,
    onTertiary = Color(0xFF002116),
    tertiaryContainer = SageEmeraldDarkBg,
    onTertiaryContainer = Color(0xFF6EE7B7),
    error = RecordCrimson,
    onError = Color.White,
    errorContainer = RecordCrimsonSoft,
    onErrorContainer = Color(0xFFFCA5A5),
    background = StudioObsidian,
    onBackground = WarmSand,
    surface = StudioEspresso,
    onSurface = WarmSand,
    surfaceVariant = StudioCharcoal,
    onSurfaceVariant = MutedStone,
    surfaceContainerLowest = StudioObsidian,
    surfaceContainerLow = StudioEspresso,
    surfaceContainer = StudioCharcoal,
    surfaceContainerHigh = StudioElevated,
    surfaceContainerHighest = Color(0xFF3C332E),
    outline = StudioOutline,
    outlineVariant = Color(0xFF332B27)
)

private val MumuLightColorScheme = lightColorScheme(
    primary = AmberPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = AmberContainerLight,
    onPrimaryContainer = AmberDeep,
    secondary = Color(0xFF8C5A2B),
    onSecondary = Color.White,
    secondaryContainer = ParchmentContainer,
    onSecondaryContainer = EspressoInk,
    tertiary = Color(0xFF047857),
    onTertiary = Color.White,
    tertiaryContainer = SageEmeraldLightBg,
    onTertiaryContainer = Color(0xFF064E3B),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = RecordCrimsonLightBg,
    onErrorContainer = Color(0xFF7F1D1D),
    background = ParchmentBg,
    onBackground = EspressoInk,
    surface = ParchmentSurface,
    onSurface = EspressoInk,
    surfaceVariant = ParchmentContainer,
    onSurfaceVariant = EspressoMuted,
    surfaceContainerLowest = ParchmentSurface,
    surfaceContainerLow = Color(0xFFF7F1EA),
    surfaceContainer = ParchmentContainer,
    surfaceContainerHigh = ParchmentContainerHigh,
    surfaceContainerHighest = Color(0xFFDFD2C3),
    outline = ParchmentOutline,
    outlineVariant = Color(0xFFE7DCD0)
)

private val MumuShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MumuKaydediciTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MumuDarkColorScheme else MumuLightColorScheme
    val extendedColors = if (darkTheme) {
        MumuExtendedColors(
            recordActive = RecordCrimson,
            recordContainer = RecordCrimsonSoft,
            readyAccent = SageEmerald,
            readyContainer = SageEmeraldDarkBg,
            incomingBadge = IncomingBlue,
            outgoingBadge = OutgoingAmber,
            manualBadge = ManualViolet,
            studioGlowStart = AmberFlame,
            studioGlowEnd = RecordCrimson
        )
    } else {
        MumuExtendedColors(
            recordActive = Color(0xFFDC2626),
            recordContainer = RecordCrimsonLightBg,
            readyAccent = Color(0xFF059669),
            readyContainer = SageEmeraldLightBg,
            incomingBadge = Color(0xFF0284C7),
            outgoingBadge = AmberPrimaryLight,
            manualBadge = Color(0xFF7C3AED),
            studioGlowStart = AmberPrimaryLight,
            studioGlowEnd = Color(0xFFDC2626)
        )
    }

    CompositionLocalProvider(LocalMumuColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MumuTypography,
            shapes = MumuShapes,
            content = content
        )
    }
}
