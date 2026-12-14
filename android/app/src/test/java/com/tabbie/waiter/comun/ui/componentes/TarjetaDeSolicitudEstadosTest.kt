// Change tk-15-confirmar-o-eliminar (TK-15) · Los estados nuevos de TarjetaDeSolicitud (design D7;
// guía 4.10 y 5.5), con Compose UI test sobre Robolectric. Cómo se ven lo comprueba CapturasTest con
// sus @Preview (TarjetaDeSolicitudEstadosPreviews).
// Estados:
// - Por defecto, igual que en TK-14: los dos botones con su rótulo y disponibles, sin aviso (el
//   control: la misma tarjeta con confirmar en curso deja de estarlo).
// - Confirmar en curso con su rótulo ("Confirmando…" o "Actualizando…", HU-07.c2 y h1): reemplaza a
//   "Confirmar pago", y con "Eliminar" deshabilitado ninguno de los dos llama.
// - Eliminar en curso con su rótulo ("Eliminando…" o "Actualizando…", HU-07.c3 y h1): reemplaza a
//   "Eliminar", y con "Confirmar pago" deshabilitado ninguno llama.
// - Cada botón deshabilitado por su parámetro no llama; el otro sigue llamando.
// - El aviso (HU-07.h1, P-10) va dentro de la tarjeta, arriba de "Confirmar pago", que sigue
//   disponible; sin aviso, no hay ninguno.
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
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
class TarjetaDeSolicitudEstadosTest {
    @get:Rule
    val compose = createComposeRule()

    private val nbsp = " "
    private val toques = mutableListOf<String>()

    private val confirmar = "Confirmar pago"
    private val confirmando = "Confirmando…"
    private val eliminar = "Eliminar"
    private val eliminando = "Eliminando…"
    private val actualizando = "Actualizando…"
    private val error = "No se pudo confirmar el pago. La solicitud sigue pendiente."

    /** Los parámetros nuevos de la tarjeta; cambiarlos la vuelve a dibujar. */
    private data class Parametros(
        val confirmarEnCurso: String? = null,
        val eliminarEnCurso: String? = null,
        val confirmarHabilitado: Boolean = true,
        val eliminarHabilitado: Boolean = true,
        val aviso: (@Composable () -> Unit)? = null
    )

    private var parametros by mutableStateOf(Parametros())
    private var mostrada = false

    /** Dibuja la tarjeta con estos parámetros: la primera vez la monta, después la cambia. */
    private fun tarjeta(
        confirmarEnCurso: String? = null,
        eliminarEnCurso: String? = null,
        confirmarHabilitado: Boolean = true,
        eliminarHabilitado: Boolean = true,
        aviso: (@Composable () -> Unit)? = null
    ) {
        val nuevos = Parametros(
            confirmarEnCurso,
            eliminarEnCurso,
            confirmarHabilitado,
            eliminarHabilitado,
            aviso
        )
        if (mostrada) {
            compose.runOnIdle { parametros = nuevos }
            compose.waitForIdle()
            return
        }
        parametros = nuevos
        mostrada = true
        compose.setContent {
            TabbieTheme {
                TarjetaDeSolicitud(
                    comensal = "Gonzalo",
                    monto = "$${nbsp}1.500,00",
                    medioDePago = "POS",
                    propina = "$${nbsp}150,00",
                    alConfirmar = { toques += "confirmar" },
                    alEliminar = { toques += "eliminar" },
                    modifier = Modifier.testTag(SOLICITUD).width(251.dp),
                    confirmarEnCurso = parametros.confirmarEnCurso,
                    eliminarEnCurso = parametros.eliminarEnCurso,
                    confirmarHabilitado = parametros.confirmarHabilitado,
                    eliminarHabilitado = parametros.eliminarHabilitado,
                    aviso = parametros.aviso
                )
            }
        }
    }

    private fun dentroDe(tag: String) = hasAnyAncestor(hasTestTag(tag))

    private fun boton(rotulo: String) = compose.onNode(
        hasClickAction() and
            (hasText(rotulo) or hasAnyDescendant(hasText(rotulo))) and
            dentroDe(SOLICITUD),
        useUnmergedTree = true
    )

    private fun noHay(texto: String) {
        compose.onAllNodes(hasText(texto) and dentroDe(SOLICITUD), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    /** Toca los dos botones de la tarjeta, por su rótulo de ahora. */
    private fun tocar(rotuloDeConfirmar: String, rotuloDeEliminar: String) {
        boton(rotuloDeConfirmar).performClick()
        boton(rotuloDeEliminar).performClick()
        compose.waitForIdle()
    }

    private fun losDatosSiguen() {
        listOf("Gonzalo", "$${nbsp}1.500,00", "Propina $${nbsp}150,00", "POS").forEach {
            compose.onNode(hasText(it) and dentroDe(SOLICITUD), useUnmergedTree = true)
                .assertIsDisplayed()
        }
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Tarjeta de solicitud · por defecto, los dos botones con su rótulo, disponibles y sin aviso`() {
        tarjeta()

        boton(confirmar).assertIsDisplayed().assertIsEnabled()
        boton(eliminar).assertIsDisplayed().assertIsEnabled()
        listOf(confirmando, eliminando, actualizando).forEach { noHay(it) }
        compose.onAllNodes(hasTestTag(AVISO), useUnmergedTree = true).assertCountEquals(0)
        tocar(confirmar, eliminar)
        assertEquals(listOf("confirmar", "eliminar"), toques)

        // Control positivo: la misma tarjeta, con confirmar en curso, deja de estar por defecto.
        tarjeta(confirmarEnCurso = confirmando, eliminarHabilitado = false)
        boton(confirmando).assertIsDisplayed()
        noHay(confirmar)
        boton(eliminar).assertIsNotEnabled()
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Tarjeta de solicitud · confirmando, Confirmar pago dice Confirmando y con Eliminar deshabilitado ninguno llama`() {
        tarjeta(confirmarEnCurso = confirmando, eliminarHabilitado = false)

        boton(confirmando).assertIsDisplayed()
        noHay(confirmar)
        boton(eliminar).assertIsDisplayed().assertIsNotEnabled()
        losDatosSiguen()
        tocar(confirmando, eliminar)
        assertEquals(emptyList<String>(), toques)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Tarjeta de solicitud · actualizando la confirmación, Confirmar pago dice Actualizando y ninguno llama`() {
        tarjeta(confirmarEnCurso = actualizando, eliminarHabilitado = false)

        boton(actualizando).assertIsDisplayed()
        noHay(confirmar)
        noHay(confirmando)
        boton(eliminar).assertIsDisplayed().assertIsNotEnabled()
        losDatosSiguen()
        tocar(actualizando, eliminar)
        assertEquals(emptyList<String>(), toques)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Tarjeta de solicitud · eliminando, Eliminar dice Eliminando y con Confirmar pago deshabilitado ninguno llama`() {
        tarjeta(eliminarEnCurso = eliminando, confirmarHabilitado = false)

        boton(eliminando).assertIsDisplayed()
        noHay(eliminar)
        boton(confirmar).assertIsDisplayed().assertIsNotEnabled()
        losDatosSiguen()
        tocar(confirmar, eliminando)
        assertEquals(emptyList<String>(), toques)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Tarjeta de solicitud · actualizando la eliminación, Eliminar dice Actualizando y ninguno llama`() {
        tarjeta(eliminarEnCurso = actualizando, confirmarHabilitado = false)

        boton(actualizando).assertIsDisplayed()
        noHay(eliminar)
        noHay(eliminando)
        boton(confirmar).assertIsDisplayed().assertIsNotEnabled()
        losDatosSiguen()
        tocar(confirmar, actualizando)
        assertEquals(emptyList<String>(), toques)
    }

    @Test
    fun `Tarjeta de solicitud · cada botón deshabilitado no llama, y el otro sí`() {
        tarjeta(confirmarHabilitado = false)
        boton(confirmar).assertIsNotEnabled()
        boton(eliminar).assertIsEnabled()
        tocar(confirmar, eliminar)
        assertEquals(listOf("eliminar"), toques)

        toques.clear()
        tarjeta(eliminarHabilitado = false)
        boton(confirmar).assertIsEnabled()
        boton(eliminar).assertIsNotEnabled()
        tocar(confirmar, eliminar)
        assertEquals(listOf("confirmar"), toques)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Tarjeta de solicitud · con aviso, va dentro de la tarjeta, arriba de Confirmar pago, que sigue disponible`() {
        tarjeta(aviso = { AvisoEnTarjeta(TipoDeAviso.Error, error, Modifier.testTag(AVISO)) })

        compose.onNode(
            hasTestTag(AVISO) and dentroDe(SOLICITUD) and
                (hasText(error) or hasAnyDescendant(hasText(error))),
            useUnmergedTree = true
        ).assertIsDisplayed()
        val delAviso = compose.onNode(hasTestTag(AVISO), useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val deConfirmar = boton(confirmar).getUnclippedBoundsInRoot()
        assertTrue("El aviso no va arriba de Confirmar pago", delAviso.bottom <= deConfirmar.top)
        boton(confirmar).assertIsEnabled()
        losDatosSiguen()
        tocar(confirmar, eliminar)
        assertEquals(listOf("confirmar", "eliminar"), toques)
    }

    private companion object {
        const val SOLICITUD = "solicitud"
        const val AVISO = "aviso"
    }
}
