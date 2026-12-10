/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:09.352206
+ Revised: 	2026/12/10 13:59:13.744040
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

/** Both looks. */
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
