/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/14 04:45:00.513803
+ Revised: 	2026/12/14 23:00:39.875959
*/

/*
 * The launcher shows the app's own icon, never Android Studio's template:
 * the manifest points at the adaptive icon, whose background, foreground and
 * themed (monochrome) layers are this app's drawables, and none of them is
 * the template's green robot.
 */
package com.breren.mkm.pocket.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class LauncherIconTest {
    private val root = File(System.getProperty(REPO_ROOT) ?: error("$REPO_ROOT isn't set (app/build.gradle.kts)"))
    private val res = File(root, "app/src/main/res")

    @Test
    fun theManifestUsesTheAdaptiveIcon() {
        val application = read(File(root, "app/src/main/AndroidManifest.xml")).elements("application").single()
        assertEquals("@mipmap/ic_launcher", application.getAttributeNS(ANDROID, "icon"))
        assertTrue(File(res, "mipmap-anydpi-v26/ic_launcher.xml").isFile)
    }

    @Test
    fun everyLayerIsTheAppsOwnDrawable() {
        val icon = read(File(res, "mipmap-anydpi-v26/ic_launcher.xml"))
        val layers =
            LAYERS.associateWith { layer ->
                icon.elements(layer).single().getAttributeNS(ANDROID, "drawable")
            }
        assertEquals(LAYERS.associateWith { "@drawable/ic_launcher_$it" }, layers)
        LAYERS.forEach { layer ->
            val file = File(res, "drawable/ic_launcher_$layer.xml")
            assertTrue("$file is missing", file.isFile)
            assertFalse(
                "$file still has the template's green",
                file.readText().contains(TEMPLATE_GREEN, ignoreCase = true),
            )
        }
    }

    private fun read(file: File): Document =
        DocumentBuilderFactory
            .newInstance()
            .apply { isNamespaceAware = true }
            .newDocumentBuilder()
            .parse(file)

    private fun Document.elements(tag: String): List<Element> =
        getElementsByTagName(tag).let { list -> (0 until list.length).map { list.item(it) as Element } }

    private companion object {
        const val REPO_ROOT = "mkmPocket.repoRoot"
        const val ANDROID = "http://schemas.android.com/apk/res/android"
        const val TEMPLATE_GREEN = "3DDC84"
        val LAYERS = listOf("background", "foreground", "monochrome")
    }
}
