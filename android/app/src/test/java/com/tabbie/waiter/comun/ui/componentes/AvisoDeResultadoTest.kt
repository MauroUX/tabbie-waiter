// Change tk-12-mandar-a-cocina (TK-12) · El aviso de resultado (design D7, DP-171; guía, sección
// 4.10), con Compose UI test sobre Robolectric: AvisoEnTarjeta de cada tipo muestra su texto, y
// AvisoAlPie muestra el suyo, mide 48 dp de alto como mínimo (con una línea, 48; con un texto que
// no entra en una línea, más, sin cortarlo) y ocupa de lado a lado el ancho que le dan. Cómo se ven
// lo comprueba CapturasTest con sus @Preview.
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h600dp-land-tvdpi")
class AvisoDeResultadoTest {
    @get:Rule
    val compose = createComposeRule()

    private fun mostrar(contenido: @Composable () -> Unit) {
        compose.setContent { TabbieTheme { contenido() } }
    }

    private fun comprobarEnTarjeta(tipo: TipoDeAviso, texto: String) {
        mostrar { AvisoEnTarjeta(tipo, texto, Modifier.width(320.dp)) }

        compose.onNodeWithText(texto).assertIsDisplayed()
    }

    @Test
    fun `Aviso en la tarjeta · de error, muestra su texto`() = comprobarEnTarjeta(
        TipoDeAviso.Error,
        "No se pudo confirmar el envío. Revisa la mesa antes de volver a intentar."
    )

    @Test
    fun `Aviso en la tarjeta · de éxito, muestra su texto`() =
        comprobarEnTarjeta(TipoDeAviso.Exito, "Pedidos de la mesa 4 mandados a cocina.")

    @Test
    fun `Aviso en la tarjeta · de información, muestra su texto`() = comprobarEnTarjeta(
        TipoDeAviso.Informacion,
        "Llegó un pedido nuevo durante el envío y quedó en Pendientes."
    )

    @Test
    fun `Aviso al pie · con una línea, muestra su texto y mide 48 dp de alto`() {
        val texto = "Pedidos de la mesa 4 mandados a cocina."
        mostrar { AvisoAlPie(texto, Modifier.testTag("aviso")) }

        compose.onNodeWithText(texto).assertIsDisplayed()
        val alto = compose.onNodeWithTag("aviso").getUnclippedBoundsInRoot().height
        assertTrue("El aviso al pie mide $alto de alto, menos de 48 dp", alto >= 48.dp)
    }

    @Test
    fun `Aviso al pie · con un texto que no entra en una línea, crece y no lo corta`() {
        val texto = "2 pedidos de la mesa 4 no se mandaron a cocina."
        mostrar {
            Box(Modifier.width(160.dp)) { AvisoAlPie(texto, Modifier.testTag("aviso")) }
        }

        compose.onNodeWithText(texto).assertIsDisplayed()
        val alto = compose.onNodeWithTag("aviso").getUnclippedBoundsInRoot().height
        assertTrue("El aviso al pie no creció con el texto: mide $alto", alto > 48.dp)
    }

    @Test
    fun `Aviso al pie · ocupa de lado a lado el ancho que le dan`() {
        mostrar {
            Box(Modifier.width(600.dp)) {
                AvisoAlPie("La mesa 4 ya no tiene pedidos.", Modifier.testTag("aviso"))
            }
        }

        val ancho = compose.onNodeWithTag("aviso").getUnclippedBoundsInRoot().width
        assertEquals(600f, ancho.value, 0.5f)
    }
}
