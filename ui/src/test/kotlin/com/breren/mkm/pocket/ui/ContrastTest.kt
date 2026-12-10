/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:09.798094
+ Revised: 	2026/12/10 16:53:58.987262
*/

/*
 * Every text colour of both looks reads at 4.5:1 or more (WCAG AA) on what
 * it is drawn on: the Material roles the screens use, in light and in dark.
 */
package com.breren.mkm.pocket.ui

import androidx.compose.ui.graphics.Color
import com.breren.mkm.pocket.ui.shared.PocketPalette
import com.breren.mkm.pocket.ui.shared.PocketPalettes
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class ContrastTest {
    private val looks = listOf(PocketPalettes.light, PocketPalettes.dark)

    @Test
    fun everyTextColourReadsOnItsBackgroundInBothLooks() {
        looks.forEach { palette ->
            pairs(palette).forEach { (name, pair) ->
                val ratio = contrast(pair.first, pair.second)
                assertTrue("${look(palette)} $name: $ratio", ratio >= AA)
            }
        }
    }

    private fun pairs(palette: PocketPalette): Map<String, Pair<Color, Color>> {
        val scheme = palette.scheme
        return mapOf(
            "onBackground" to (scheme.onBackground to scheme.background),
            "onSurface" to (scheme.onSurface to scheme.surface),
            "onSurfaceVariant" to (scheme.onSurfaceVariant to scheme.surfaceVariant),
            "onSurfaceVariant on surface" to (scheme.onSurfaceVariant to scheme.surface),
            "onPrimary" to (scheme.onPrimary to scheme.primary),
            "primary on background" to (scheme.primary to scheme.background),
            "onPrimaryContainer" to (scheme.onPrimaryContainer to scheme.primaryContainer),
            "onError" to (scheme.onError to scheme.error),
            "onErrorContainer" to (scheme.onErrorContainer to scheme.errorContainer),
            "onSecondary" to (scheme.onSecondary to scheme.secondary),
            "onSecondaryContainer" to (scheme.onSecondaryContainer to scheme.secondaryContainer),
            "onTertiary" to (scheme.onTertiary to scheme.tertiary),
            "onTertiaryContainer" to (scheme.onTertiaryContainer to scheme.tertiaryContainer),
            "inverseOnSurface" to (scheme.inverseOnSurface to scheme.inverseSurface),
            "onSurface on a dialog" to (scheme.onSurface to scheme.surfaceContainerHigh),
            "onSurface on a menu" to (scheme.onSurface to scheme.surfaceContainer),
            "primary on a dialog" to (scheme.primary to scheme.surfaceContainerHigh),
            "onSurfaceVariant on the top container" to (scheme.onSurfaceVariant to scheme.surfaceContainerHighest),
        )
    }

    private fun look(palette: PocketPalette) = if (palette.isDark) "dark" else "light"

    private fun contrast(
        a: Color,
        b: Color,
    ): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + OFFSET) / (min(la, lb) + OFFSET)
    }

    private fun luminance(color: Color): Double =
        RED * channel(color.red) + GREEN * channel(color.green) + BLUE * channel(color.blue)

    private fun channel(value: Float): Double =
        if (value <= LINEAR_LIMIT) value / LINEAR_DIVISOR else ((value + GAMMA_OFFSET) / GAMMA_DIVISOR).pow(GAMMA)

    private companion object {
        const val AA = 4.5
        const val OFFSET = 0.05
        const val RED = 0.2126
        const val GREEN = 0.7152
        const val BLUE = 0.0722
        const val LINEAR_LIMIT = 0.03928
        const val LINEAR_DIVISOR = 12.92
        const val GAMMA_OFFSET = 0.055
        const val GAMMA_DIVISOR = 1.055
        const val GAMMA = 2.4
    }
}
