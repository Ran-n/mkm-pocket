/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:09.352206
+ Revised: 	2026/12/10 16:53:58.822734
*/

/*
 * The app's look: Material 3 colour schemes for light and dark, chosen by
 * the phone's setting; every text colour reads at 4.5:1 or more on what it
 * is drawn on (ui/src/test/.../ContrastTest.kt).
 */
package com.breren.mkm.pocket.ui.shared

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** The colours of one look. */
@Immutable
data class PocketPalette(
    val isDark: Boolean,
    val scheme: ColorScheme,
)

/** Both looks: every Material role set from the one teal family, so no menu, dialog or outline falls back to
 * Material's default purple. */
object PocketPalettes {
    val light =
        PocketPalette(
            isDark = false,
            scheme =
                lightColorScheme(
                    primary = Color(0xFF00696E),
                    onPrimary = Color(0xFFFFFFFF),
                    primaryContainer = Color(0xFF9CF1F7),
                    onPrimaryContainer = Color(0xFF002022),
                    background = Color(0xFFF5FAFB),
                    onBackground = Color(0xFF171D1D),
                    surface = Color(0xFFF5FAFB),
                    onSurface = Color(0xFF171D1D),
                    surfaceVariant = Color(0xFFDAE4E5),
                    onSurfaceVariant = Color(0xFF3F4949),
                    error = Color(0xFFBA1A1A),
                    onError = Color(0xFFFFFFFF),
                    errorContainer = Color(0xFFFFDAD6),
                    onErrorContainer = Color(0xFF410002),
                    secondary = Color(0xFF4A6365),
                    onSecondary = Color(0xFFFFFFFF),
                    secondaryContainer = Color(0xFFCCE8E9),
                    onSecondaryContainer = Color(0xFF051F21),
                    tertiary = Color(0xFF4B607C),
                    onTertiary = Color(0xFFFFFFFF),
                    tertiaryContainer = Color(0xFFD3E4FF),
                    onTertiaryContainer = Color(0xFF041C35),
                    outline = Color(0xFF6F7979),
                    outlineVariant = Color(0xFFBEC8C9),
                    inverseSurface = Color(0xFF2B3132),
                    inverseOnSurface = Color(0xFFECF2F2),
                    inversePrimary = Color(0xFF80D4DA),
                    surfaceTint = Color(0xFF00696E),
                    surfaceDim = Color(0xFFD5DBDB),
                    surfaceBright = Color(0xFFF5FAFB),
                    surfaceContainerLowest = Color(0xFFFFFFFF),
                    surfaceContainerLow = Color(0xFFEFF5F5),
                    surfaceContainer = Color(0xFFE9EFEF),
                    surfaceContainerHigh = Color(0xFFE3E9E9),
                    surfaceContainerHighest = Color(0xFFDDE4E4),
                ),
        )

    val dark =
        PocketPalette(
            isDark = true,
            scheme =
                darkColorScheme(
                    primary = Color(0xFF4FD8E0),
                    onPrimary = Color(0xFF003739),
                    primaryContainer = Color(0xFF004F53),
                    onPrimaryContainer = Color(0xFF9CF1F7),
                    background = Color(0xFF0E1415),
                    onBackground = Color(0xFFDDE4E4),
                    surface = Color(0xFF0E1415),
                    onSurface = Color(0xFFDDE4E4),
                    surfaceVariant = Color(0xFF3F4949),
                    onSurfaceVariant = Color(0xFFBEC8C9),
                    error = Color(0xFFFFB4AB),
                    onError = Color(0xFF690005),
                    errorContainer = Color(0xFF93000A),
                    onErrorContainer = Color(0xFFFFDAD6),
                    secondary = Color(0xFFB0CCCD),
                    onSecondary = Color(0xFF1B3436),
                    secondaryContainer = Color(0xFF324B4D),
                    onSecondaryContainer = Color(0xFFCCE8E9),
                    tertiary = Color(0xFFB3C8E8),
                    onTertiary = Color(0xFF1C314B),
                    tertiaryContainer = Color(0xFF334863),
                    onTertiaryContainer = Color(0xFFD3E4FF),
                    outline = Color(0xFF899393),
                    outlineVariant = Color(0xFF3F4949),
                    inverseSurface = Color(0xFFDDE4E4),
                    inverseOnSurface = Color(0xFF2B3132),
                    inversePrimary = Color(0xFF00696E),
                    surfaceTint = Color(0xFF4FD8E0),
                    surfaceDim = Color(0xFF0E1415),
                    surfaceBright = Color(0xFF343A3B),
                    surfaceContainerLowest = Color(0xFF090F10),
                    surfaceContainerLow = Color(0xFF171D1D),
                    surfaceContainer = Color(0xFF1B2121),
                    surfaceContainerHigh = Color(0xFF252B2C),
                    surfaceContainerHighest = Color(0xFF303636),
                ),
        )
}

/** The palette in use. */
val LocalPocketPalette = staticCompositionLocalOf { PocketPalettes.light }

/** Draws [content] in the look that follows the phone ([dark] overrides it, for tests and previews). */
@Composable
fun PocketTheme(
    dark: Boolean = isSystemInDarkTheme(), // flag-ok: the phone's light/dark setting, Compose's own convention
    content: @Composable () -> Unit,
) {
    val palette = if (dark) PocketPalettes.dark else PocketPalettes.light
    CompositionLocalProvider(LocalPocketPalette provides palette) {
        MaterialTheme(colorScheme = palette.scheme, content = content)
    }
}
