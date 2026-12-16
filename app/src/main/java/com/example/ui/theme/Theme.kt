package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val PlayhouseColorScheme = darkColorScheme(
    primary = SodiumAmber,
    onPrimary = VoidBlack,
    primaryContainer = RustedSurface,
    onPrimaryContainer = SodiumGlow,
    secondary = GrabCyan,
    onSecondary = VoidBlack,
    tertiary = GrabCrimson,
    onTertiary = ParchmentWhite,
    background = VoidBlack,
    onBackground = ParchmentWhite,
    surface = FactoryAbyss,
    onSurface = ParchmentWhite,
    surfaceVariant = ConcretePanel,
    onSurfaceVariant = DustyGray,
    outline = SteelBorder,
    error = BloodAlert,
    onError = ParchmentWhite
)

@Composable
fun PLAYHOUSETheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PlayhouseColorScheme,
        typography = Typography,
        content = content
    )
}
