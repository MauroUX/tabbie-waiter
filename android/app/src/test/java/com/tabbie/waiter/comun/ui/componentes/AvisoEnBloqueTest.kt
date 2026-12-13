// Change tk-11-inicio-de-sesion (TK-11) · AvisoEnBloque, la variante de error del aviso de la guía
// (sección 4.10; design D5, DP-180), con Compose UI test sobre Robolectric.
// Cubre: muestra su texto, es una región viva educada (el lector de pantalla lo anuncia al
// aparecer) y el modifier llega al bloque. Cómo se ve lo comprueba CapturasTest con
// AvisoEnBloqueError.
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w960dp-h600dp-land-tvdpi")
class AvisoEnBloqueTest {
    @get:Rule
    val compose = createComposeRule()

    private val texto = "El email o la contraseña no son correctos."

    private fun mostrar() {
        compose.setContent {
            TabbieTheme { AvisoEnBloque(texto = texto, modifier = Modifier.testTag("aviso")) }
        }
    }

    private val conElTexto = hasText(texto) or hasAnyDescendant(hasText(texto))

    @Test
    fun `Aviso en bloque · muestra su texto`() {
        mostrar()

        compose.onNodeWithText(texto, useUnmergedTree = true).assertIsDisplayed()
        compose.onNode(hasTestTag("aviso") and conElTexto, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `Aviso en bloque · es una región viva educada con el texto`() {
        mostrar()

        val regionViva =
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        compose.onNode(regionViva and conElTexto, useUnmergedTree = true).assertExists()
    }
}
