// Change tk-15-confirmar-o-eliminar (TK-15) · "Pagos" con las acciones de cada solicitud (design D5,
// D7 y D9; guía 4.10 y 5.5; P-06, P-08, P-08b, P-10), con Compose UI test sobre Robolectric, a
// 960 × 600 dp, y PantallaPagos sin estado, con cada estado puesto directo.
// Scenarios y estados:
// - Los estados de la tarjeta de D7: libre (los dos botones disponibles); confirmar-pago en curso
//   ("Confirmando…", HU-07.c2) y actualizando ("Actualizando…", HU-07.h1), con "Eliminar"
//   deshabilitado; eliminar-solicitud en curso ("Eliminando…", HU-07.c3) y actualizando
//   ("Actualizando…", HU-07.h1), con "Confirmar pago" deshabilitado. En curso ningún botón de esa
//   solicitud llama a nada, y las otras solicitudes siguen disponibles; cuando termina, vuelven.
// - HU-07.h1: el aviso de error dentro de la solicitud (aviso-<id>), arriba de "Confirmar pago",
//   que vuelve a estar disponible (P-10), al confirmar y al eliminar; solo en su solicitud.
// - El aviso al pie (aviso-al-pie), debajo de la grilla (HU-07.c2, c3, h1, h2).
// - HU-07.c1 y h4: con un DialogoDePago, el diálogo sobre la pantalla; "Confirmar pago" y "Volver"
//   del diálogo llaman a alConfirmarEnDialogo y alVolverDelDialogo, no a los de la tarjeta; sin
//   diálogo, no hay ninguno.
// - HU-07.c3: tocar "Eliminar" llama una vez con el requestId y no aparece ningún diálogo (el
//   control: con un DialogoDePago, sí aparece).
// Los botones se buscan por los testTag del contrato (confirmar-<id>, eliminar-<id>), con el nodo
// que se toca en el tag o adentro; los avisos de prueba usan el recurso de la app con el texto de la
// guía (TextosDePagos.textoDeLaGuia).
package com.tabbie.waiter.cobros

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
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
import androidx.compose.ui.unit.DpRect
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.carla
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.gonzalo
import com.tabbie.waiter.cobros.TextosDePagos.ACTUALIZANDO
import com.tabbie.waiter.cobros.TextosDePagos.CONFIRMANDO
import com.tabbie.waiter.cobros.TextosDePagos.CONFIRMAR
import com.tabbie.waiter.cobros.TextosDePagos.CONFIRMAR_FALLO_SIGUE
import com.tabbie.waiter.cobros.TextosDePagos.ELIMINANDO
import com.tabbie.waiter.cobros.TextosDePagos.ELIMINAR
import com.tabbie.waiter.cobros.TextosDePagos.ELIMINAR_FALLO
import com.tabbie.waiter.cobros.TextosDePagos.VOLVER
import com.tabbie.waiter.cobros.TextosDePagos.confirmado
import com.tabbie.waiter.cobros.TextosDePagos.textoDeLaGuia
import com.tabbie.waiter.cobros.TextosDePagos.titulo
import com.tabbie.waiter.comun.acciones.Aviso
import com.tabbie.waiter.comun.acciones.EstadoDeAccion
import com.tabbie.waiter.comun.ui.componentes.TipoDeAviso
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
class PantallaPagosAccionesTest {
    @get:Rule
    val compose = createComposeRule()

    private var estado by mutableStateOf<EstadoPagos>(EstadoPagos.Cargando)
    private var acciones by mutableStateOf<Map<String, AccionEnSolicitud>>(emptyMap())
    private var avisos by mutableStateOf<Map<String, Aviso.EnTarjeta>>(emptyMap())
    private var avisoAlPie by mutableStateOf<Aviso.AlPie?>(null)
    private var dialogo by mutableStateOf<DialogoDePago?>(null)

    private val confirmados = mutableListOf<String>()
    private val eliminados = mutableListOf<String>()
    private var confirmacionesEnElDialogo = 0
    private var vueltasDelDialogo = 0

    /** La mesa 1 con la solicitud de Gonzalo y la 2 con la de Carla, como en P-04. */
    private val dosMesas = EstadoPagos.ConMesas(
        listOf(
            MesaDePagos(1, 101, listOf(gonzalo.leida())),
            MesaDePagos(2, 102, listOf(carla.leida()))
        )
    )

    private fun mostrar(inicial: EstadoPagos = dosMesas) {
        estado = inicial
        compose.setContent {
            TabbieTheme {
                PantallaPagos(
                    estado = estado,
                    alVolverACargar = {},
                    alConfirmar = { confirmados += it },
                    alEliminar = { eliminados += it },
                    acciones = acciones,
                    avisos = avisos,
                    avisoAlPie = avisoAlPie,
                    dialogo = dialogo,
                    alConfirmarEnDialogo = { confirmacionesEnElDialogo++ },
                    alVolverDelDialogo = { vueltasDelDialogo++ }
                )
            }
        }
    }

    // ---------- Lo que se mira ----------

    private fun dentroDe(tag: String) = hasAnyAncestor(hasTestTag(tag))

    private fun enElTag(tag: String) = hasTestTag(tag) or dentroDe(tag)

    private fun item(id: String) = "solicitud-$id"

    private fun confirmar(id: String) = "confirmar-$id"

    private fun eliminar(id: String) = "eliminar-$id"

    private fun avisoDe(id: String) = "aviso-$id"

    /** El nodo que se toca del botón con el testTag [tag] (el tag en él, o en algo que lo tiene). */
    private fun boton(tag: String): SemanticsNodeInteraction =
        compose.onNode(hasClickAction() and enElTag(tag), useUnmergedTree = true)

    /** El botón del diálogo con [rotulo]: el rótulo en el nodo que se toca, o adentro. */
    private fun botonDelDialogo(rotulo: String) = compose.onNode(
        hasClickAction() and
            (hasText(rotulo) or hasAnyDescendant(hasText(rotulo))) and
            dentroDe(DIALOGO),
        useUnmergedTree = true
    )

    private fun noHay(buscado: SemanticsMatcher) {
        compose.onAllNodes(buscado, useUnmergedTree = true).assertCountEquals(0)
    }

    /** El botón con el testTag [tag] dice [rotulo], y ninguno de los otros [rotulos]. */
    private fun elBotonDice(tag: String, rotulo: String, vararg otros: String) {
        compose.onNode(enElTag(tag) and hasText(rotulo), useUnmergedTree = true)
            .assertIsDisplayed()
        otros.filter { it != rotulo }.forEach { noHay(enElTag(tag) and hasText(it)) }
    }

    private fun limites(tag: String): DpRect = compose
        .onNode(hasTestTag(tag), useUnmergedTree = true)
        .getUnclippedBoundsInRoot()

    private fun dice(tag: String, texto: String) =
        hasTestTag(tag) and (hasText(texto) or hasAnyDescendant(hasText(texto)))

    private val rotulosDeConfirmar = arrayOf(CONFIRMAR, CONFIRMANDO, ACTUALIZANDO)
    private val rotulosDeEliminar = arrayOf(ELIMINAR, ELIMINANDO, ACTUALIZANDO)

    /** La solicitud de Carla, que no tiene ninguna acción, sigue con los dos botones. */
    private fun carlaSigueDisponible() {
        boton(confirmar(carla.id)).assertIsDisplayed().assertIsEnabled()
        boton(eliminar(carla.id)).assertIsDisplayed().assertIsEnabled()
        elBotonDice(confirmar(carla.id), CONFIRMAR, *rotulosDeConfirmar)
    }

    /** Ningún botón de la solicitud de Gonzalo llama a nada. */
    private fun gonzaloNoLlamaANada() {
        boton(confirmar(gonzalo.id)).performClick()
        boton(eliminar(gonzalo.id)).performClick()
        compose.waitForIdle()
        assertEquals(emptyList<String>(), confirmados)
        assertEquals(emptyList<String>(), eliminados)
    }

    // ---------- Los estados de la tarjeta de solicitud (D7) ----------

    @Test
    fun `Solicitud · libre · Confirmar pago y Eliminar están disponibles y llaman una vez`() {
        mostrar()

        elBotonDice(confirmar(gonzalo.id), CONFIRMAR, *rotulosDeConfirmar)
        elBotonDice(eliminar(gonzalo.id), ELIMINAR, *rotulosDeEliminar)
        boton(confirmar(gonzalo.id)).assertIsEnabled().performClick()
        boton(eliminar(gonzalo.id)).assertIsEnabled().performClick()
        compose.waitForIdle()

        assertEquals(listOf(gonzalo.id), confirmados)
        assertEquals(listOf(gonzalo.id), eliminados)
        noHay(hasTestTag(avisoDe(gonzalo.id)))

        // Control positivo: con confirmar-pago en curso deja de estar libre, y al soltarse vuelve.
        compose.runOnIdle {
            acciones =
                mapOf(gonzalo.id to AccionEnSolicitud("confirmar-pago", EstadoDeAccion.EnCurso))
        }
        elBotonDice(confirmar(gonzalo.id), CONFIRMANDO, *rotulosDeConfirmar)
        boton(eliminar(gonzalo.id)).assertIsNotEnabled()
        compose.runOnIdle { acciones = emptyMap() }
        elBotonDice(confirmar(gonzalo.id), CONFIRMAR, *rotulosDeConfirmar)
        boton(confirmar(gonzalo.id)).assertIsEnabled()
        boton(eliminar(gonzalo.id)).assertIsEnabled()
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_c2 · confirmando, Confirmar pago dice Confirmando y no se toca, y Eliminar está deshabilitado`() {
        acciones = mapOf(gonzalo.id to AccionEnSolicitud("confirmar-pago", EstadoDeAccion.EnCurso))
        mostrar()

        elBotonDice(confirmar(gonzalo.id), CONFIRMANDO, *rotulosDeConfirmar)
        boton(confirmar(gonzalo.id)).assertIsNotEnabled()
        boton(eliminar(gonzalo.id)).assertIsNotEnabled()
        gonzaloNoLlamaANada()
        carlaSigueDisponible()

        // Control positivo: cuando termina, los dos vuelven a llamar.
        compose.runOnIdle { acciones = emptyMap() }
        elBotonDice(confirmar(gonzalo.id), CONFIRMAR, *rotulosDeConfirmar)
        boton(confirmar(gonzalo.id)).assertIsEnabled().performClick()
        boton(eliminar(gonzalo.id)).assertIsEnabled().performClick()
        compose.waitForIdle()
        assertEquals(listOf(gonzalo.id), confirmados)
        assertEquals(listOf(gonzalo.id), eliminados)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h1 · confirmar actualizando, Confirmar pago dice Actualizando y Eliminar está deshabilitado`() {
        acciones =
            mapOf(gonzalo.id to AccionEnSolicitud("confirmar-pago", EstadoDeAccion.Actualizando))
        mostrar()

        elBotonDice(confirmar(gonzalo.id), ACTUALIZANDO, *rotulosDeConfirmar)
        boton(confirmar(gonzalo.id)).assertIsNotEnabled()
        boton(eliminar(gonzalo.id)).assertIsNotEnabled()
        elBotonDice(eliminar(gonzalo.id), ELIMINAR, *rotulosDeEliminar)
        gonzaloNoLlamaANada()
        carlaSigueDisponible()
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_c3 · eliminando, Eliminar dice Eliminando y no se toca, y Confirmar pago está deshabilitado`() {
        acciones =
            mapOf(gonzalo.id to AccionEnSolicitud("eliminar-solicitud", EstadoDeAccion.EnCurso))
        mostrar()

        elBotonDice(eliminar(gonzalo.id), ELIMINANDO, *rotulosDeEliminar)
        elBotonDice(confirmar(gonzalo.id), CONFIRMAR, *rotulosDeConfirmar)
        boton(eliminar(gonzalo.id)).assertIsNotEnabled()
        boton(confirmar(gonzalo.id)).assertIsNotEnabled()
        gonzaloNoLlamaANada()
        carlaSigueDisponible()
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h1 · eliminar actualizando, Eliminar dice Actualizando y Confirmar pago está deshabilitado`() {
        acciones = mapOf(
            gonzalo.id to AccionEnSolicitud("eliminar-solicitud", EstadoDeAccion.Actualizando)
        )
        mostrar()

        elBotonDice(eliminar(gonzalo.id), ACTUALIZANDO, *rotulosDeEliminar)
        elBotonDice(confirmar(gonzalo.id), CONFIRMAR, *rotulosDeConfirmar)
        boton(eliminar(gonzalo.id)).assertIsNotEnabled()
        boton(confirmar(gonzalo.id)).assertIsNotEnabled()
        gonzaloNoLlamaANada()
        carlaSigueDisponible()
    }

    // ---------- El aviso dentro de la solicitud (HU-07.h1, P-10) ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h1 · el aviso de error va dentro de la solicitud, arriba de Confirmar pago, que vuelve a estar disponible`() {
        mostrar()
        // Control positivo: sin avisos, no hay ninguno.
        noHay(hasTestTag(avisoDe(gonzalo.id)))

        compose.runOnIdle {
            avisos = mapOf(
                gonzalo.id to Aviso.EnTarjeta(
                    TipoDeAviso.Error,
                    textoDeLaGuia({ it == CONFIRMAR_FALLO_SIGUE })
                )
            )
        }

        compose.onNode(
            dice(avisoDe(gonzalo.id), CONFIRMAR_FALLO_SIGUE) and dentroDe(item(gonzalo.id)),
            useUnmergedTree = true
        ).assertIsDisplayed()
        assertTrue(
            "El aviso no va arriba de Confirmar pago",
            limites(avisoDe(gonzalo.id)).bottom <= limites(confirmar(gonzalo.id)).top
        )
        boton(confirmar(gonzalo.id)).assertIsEnabled().performClick()
        compose.waitForIdle()
        assertEquals(listOf(gonzalo.id), confirmados)
        // Solo en su solicitud.
        noHay(hasTestTag(avisoDe(carla.id)))
        noHay(hasText(CONFIRMAR_FALLO_SIGUE) and dentroDe(item(carla.id)))
    }

    @Test
    fun `HU-07_h1 · el aviso de Eliminar que falló va dentro de esa solicitud`() {
        avisos = mapOf(
            carla.id to Aviso.EnTarjeta(TipoDeAviso.Error, textoDeLaGuia({ it == ELIMINAR_FALLO }))
        )
        mostrar()

        compose.onNode(
            dice(avisoDe(carla.id), ELIMINAR_FALLO) and dentroDe(item(carla.id)),
            useUnmergedTree = true
        ).assertIsDisplayed()
        assertTrue(
            "El aviso no va arriba de Confirmar pago",
            limites(avisoDe(carla.id)).bottom <= limites(confirmar(carla.id)).top
        )
        boton(eliminar(carla.id)).assertIsEnabled()
        noHay(hasTestTag(avisoDe(gonzalo.id)))
    }

    // ---------- El aviso al pie ----------

    @Test
    fun `HU-07_c2 · el aviso al pie dice el resultado y va debajo de la grilla`() {
        mostrar()
        // Control positivo: sin aviso, no hay franja.
        noHay(hasTestTag(AVISO_AL_PIE))

        compose.runOnIdle {
            avisoAlPie = Aviso.AlPie(
                textoDeLaGuia({ it.contains("confirmado en la mesa") }, "Gonzalo", 1)
            )
        }

        compose.onNode(dice(AVISO_AL_PIE, confirmado("Gonzalo", 1)), useUnmergedTree = true)
            .assertIsDisplayed()
        assertTrue(
            "El aviso al pie no va debajo de la grilla",
            limites(GRILLA).bottom <= limites(AVISO_AL_PIE).top
        )

        compose.runOnIdle { avisoAlPie = null }
        noHay(hasTestTag(AVISO_AL_PIE))
    }

    // ---------- El diálogo sobre la pantalla (HU-07.c1, HU-07.h4) ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_c1 · con el diálogo, Confirmar pago y Volver del diálogo llaman a lo suyo y no a la tarjeta`() {
        mostrar()
        // Control positivo: sin diálogo, no hay ninguno.
        noHay(hasTestTag(DIALOGO))

        compose.runOnIdle { dialogo = DialogoDePago(gonzalo.leida(), confirmando = false) }

        compose.onNode(hasText(titulo(1)) and dentroDe(DIALOGO), useUnmergedTree = true)
            .assertIsDisplayed()
        botonDelDialogo(CONFIRMAR).performClick()
        botonDelDialogo(VOLVER).performClick()
        compose.waitForIdle()

        assertEquals(1, confirmacionesEnElDialogo)
        assertEquals(1, vueltasDelDialogo)
        assertEquals(emptyList<String>(), confirmados)
        assertEquals(emptyList<String>(), eliminados)
    }

    @Test
    fun `HU-07_c2 · con el diálogo confirmando, dice Confirmando dentro del diálogo`() {
        acciones = mapOf(gonzalo.id to AccionEnSolicitud("confirmar-pago", EstadoDeAccion.EnCurso))
        dialogo = DialogoDePago(gonzalo.leida(), confirmando = true)
        mostrar()

        compose.onNode(hasText(CONFIRMANDO) and dentroDe(DIALOGO), useUnmergedTree = true)
            .assertIsDisplayed()
        botonDelDialogo(VOLVER).assertIsNotEnabled()
    }

    // ---------- HU-07.c3 ----------

    @Test
    fun `HU-07_c3 · tocar Eliminar llama una vez con el requestId y no aparece ningún diálogo`() {
        mostrar()

        boton(eliminar(carla.id)).performClick()
        compose.waitForIdle()

        assertEquals(listOf(carla.id), eliminados)
        assertEquals(emptyList<String>(), confirmados)
        noHay(hasTestTag(DIALOGO))
        noHay(hasText("¿", substring = true))

        // Control positivo: el diálogo sí aparece cuando hay un DialogoDePago; el toque no lo pidió.
        compose.runOnIdle { dialogo = DialogoDePago(carla.leida(), confirmando = false) }
        compose.onNode(hasText(titulo(2)) and dentroDe(DIALOGO), useUnmergedTree = true)
            .assertIsDisplayed()
        assertEquals(listOf(carla.id), eliminados)
    }

    private companion object {
        const val AVISO_AL_PIE = "aviso-al-pie"
        const val GRILLA = "grilla-pagos"
        const val DIALOGO = "dialogo"
    }
}
