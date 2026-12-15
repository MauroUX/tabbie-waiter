// Change tk-15-confirmar-o-eliminar (TK-15) · El diálogo "¿Confirmar el pago de la mesa N?"
// (DialogoConfirmarPago; design D5, DP-209; guía 4.8 y 6.3, DS-31; P-07 y P-08), con Compose UI test
// sobre Robolectric, a 960 × 600 dp, y cada DialogoDePago puesto directo.
// Scenarios:
// - HU-07.c1: el título con la mesa, los pares "Comensal", "Monto", "Propina", "Total con propina"
//   y "Tipo de pago" (cada valor en la fila de su rótulo, a la derecha), la línea de DS-31 y los
//   botones "Volver" y "Confirmar pago". Bordes de la propina: sin propina (noTipAmount = amount) y
//   sin noTipAmount, "$ 0,00" y el total igual al amount (decisión del humano); con un centavo de
//   diferencia, "$ 0,01". "Efectivo" para Cash, y otro método tal cual. "Comensal sin nombre" sin
//   userName y con uno con forma de email (DP-186). "Confirmar pago" llama una vez.
// - HU-07.h4: "Volver", el velo y "Atrás" llaman a alVolver una vez, sin confirmar.
// - HU-07.c2: confirmando, "Confirmando…" en lugar de "Confirmar pago", "Volver" deshabilitado, y
//   ni los botones, ni el velo, ni "Atrás" llaman a nada; los datos siguen a la vista.
// Los textos se buscan dentro del testTag "dialogo" de DialogoDeConfirmacion, en el árbol sin
// fusionar; el velo, por su testTag "velo"; "Atrás", con el dispatcher del diálogo, como en
// ComponentesTest.
package com.tabbie.waiter.cobros

import androidx.activity.ComponentDialog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.carla
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.gonzalo
import com.tabbie.waiter.cobros.TextosDePagos.CONFIRMANDO
import com.tabbie.waiter.cobros.TextosDePagos.CONFIRMAR
import com.tabbie.waiter.cobros.TextosDePagos.LINEA_DEL_DIALOGO
import com.tabbie.waiter.cobros.TextosDePagos.SIN_NOMBRE
import com.tabbie.waiter.cobros.TextosDePagos.VOLVER
import com.tabbie.waiter.cobros.TextosDePagos.titulo
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h600dp-land-tvdpi")
class DialogoConfirmarPagoTest {
    @get:Rule
    val compose = createComposeRule()

    private val nbsp = " "

    private var dialogo by mutableStateOf(DialogoDePago(gonzalo.leida(), confirmando = false))
    private var confirmaciones = 0
    private var vueltas = 0

    private fun mostrar(inicial: DialogoDePago) {
        dialogo = inicial
        compose.setContent {
            TabbieTheme {
                DialogoConfirmarPago(
                    dialogo = dialogo,
                    mesa = dialogo.solicitud.mesa,
                    alConfirmar = { confirmaciones++ },
                    alVolver = { vueltas++ }
                )
            }
        }
    }

    // ---------- Lo que se mira ----------

    private fun dentroDelDialogo() = hasAnyAncestor(hasTestTag(DIALOGO))

    private fun texto(texto: String) =
        compose.onNode(hasText(texto) and dentroDelDialogo(), useUnmergedTree = true)

    private fun noHay(texto: String) {
        compose.onAllNodes(hasText(texto, substring = true), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    /** El botón con [rotulo] del diálogo: el nodo que se toca, con el rótulo en él o adentro. */
    private fun boton(rotulo: String) = compose.onNode(
        hasClickAction() and
            (hasText(rotulo) or hasAnyDescendant(hasText(rotulo))) and
            dentroDelDialogo(),
        useUnmergedTree = true
    )

    /**
     * [valor] está a la vista en la fila de [rotulo], a su derecha. El mismo valor puede estar en
     * otra fila (el monto y el total sin propina), así que se busca entre todos los que lo dicen.
     */
    private fun elPar(rotulo: String, valor: String) {
        val deRotulo = texto(rotulo).assertIsDisplayed().getUnclippedBoundsInRoot()
        val valores = compose.onAllNodes(
            hasText(valor) and dentroDelDialogo(),
            useUnmergedTree = true
        )
        val cuantos = valores.fetchSemanticsNodes().size
        assertTrue("«$valor» no está en el diálogo", cuantos > 0)
        val enSuFila = (0 until cuantos).map { valores[it] }.filter { nodo ->
            val deValor = nodo.getUnclippedBoundsInRoot()
            deValor.top < deRotulo.bottom && deRotulo.top < deValor.bottom &&
                deValor.left >= deRotulo.right
        }
        assertEquals("«$valor» en la fila de «$rotulo», a su derecha", 1, enSuFila.size)
        enSuFila.single().assertIsDisplayed()
    }

    private fun tocarElVelo() {
        compose.onNodeWithTag(VELO, useUnmergedTree = true).performTouchInput { click(topLeft) }
        compose.waitForIdle()
    }

    private fun tocarAtras() {
        compose.waitForIdle()
        val abierto = ShadowDialog.getLatestDialog() as? ComponentDialog
        checkNotNull(abierto) { "No hay ningún diálogo abierto." }
        compose.runOnUiThread { abierto.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun volvioYConfirmo(volvio: Int, confirmo: Int) {
        assertEquals("Llamadas a alVolver", volvio, vueltas)
        assertEquals("Llamadas a alConfirmar", confirmo, confirmaciones)
    }

    /** Todos los textos del árbol sin fusionar: los escritos y las descripciones. */
    private fun textosDeLaPantalla(): List<String> = compose
        .onAllNodes(SemanticsMatcher("cualquiera") { true }, useUnmergedTree = true)
        .fetchSemanticsNodes()
        .flatMap { nodo ->
            nodo.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                nodo.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        }

    // ---------- HU-07.c1 ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_c1 · el diálogo muestra el título con la mesa, los cinco pares, la línea de DS-31 y los dos botones`() {
        mostrar(DialogoDePago(gonzalo.leida(), confirmando = false))

        texto(titulo(1)).assertIsDisplayed()
        elPar("Comensal", "Gonzalo")
        elPar("Monto", "$${nbsp}1.500,00")
        elPar("Propina", "$${nbsp}150,00")
        elPar("Total con propina", "$${nbsp}1.650,00")
        elPar("Tipo de pago", "POS")
        texto(LINEA_DEL_DIALOGO).assertIsDisplayed()
        boton(VOLVER).assertIsDisplayed().assertIsEnabled()
        boton(CONFIRMAR).assertIsDisplayed().assertIsEnabled()
        noHay(CONFIRMANDO)
        volvioYConfirmo(volvio = 0, confirmo = 0)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_c1 · borde de la propina · sin propina dice Propina $ 0,00, el total es el amount y Cash es Efectivo`() {
        mostrar(DialogoDePago(carla.leida(), confirmando = false))

        texto(titulo(2)).assertIsDisplayed()
        elPar("Comensal", "Carla")
        elPar("Monto", "$${nbsp}1.000,00")
        elPar("Propina", "$${nbsp}0,00")
        elPar("Total con propina", "$${nbsp}1.000,00")
        elPar("Tipo de pago", "Efectivo")
        noHay("Cash")
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_c1 · borde de la propina · con un centavo de diferencia dice Propina $ 0,01`() {
        val unCentavo = gonzalo.copy(amount = "1500.01", noTipAmount = "1500")
        mostrar(DialogoDePago(unCentavo.leida(), confirmando = false))

        elPar("Monto", "$${nbsp}1.500,00")
        elPar("Propina", "$${nbsp}0,01")
        elPar("Total con propina", "$${nbsp}1.500,01")
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_c1 · borde de la propina · sin noTipAmount, el monto es el amount y la propina $ 0,00`() {
        val sinNoTip = gonzalo.copy(amount = "1200", noTipAmount = null)
        mostrar(DialogoDePago(sinNoTip.leida(), confirmando = false))

        elPar("Monto", "$${nbsp}1.200,00")
        elPar("Propina", "$${nbsp}0,00")
        elPar("Total con propina", "$${nbsp}1.200,00")
    }

    @Test
    fun `HU-07_c1 · otro tipo de pago se muestra tal cual`() {
        mostrar(DialogoDePago(gonzalo.copy(method = "Transferencia").leida(), confirmando = false))

        elPar("Tipo de pago", "Transferencia")
    }

    @Test
    fun `HU-07_c1 · un comensal identificado sin nombre dice Comensal sin nombre`() {
        mostrar(DialogoDePago(gonzalo.copy(nombre = null).leida(), confirmando = false))

        elPar("Comensal", SIN_NOMBRE)
    }

    @Test
    fun `HU-07_c1 · un userName con forma de email dice Comensal sin nombre, sin el @`() {
        mostrar(
            DialogoDePago(gonzalo.copy(nombre = "gonzalo@example.com").leida(), confirmando = false)
        )

        elPar("Comensal", SIN_NOMBRE)
        val textos = textosDeLaPantalla()
        // Control positivo: el árbol tiene los textos del diálogo.
        assertTrue("No se leyó el árbol: $textos", textos.contains(titulo(1)))
        assertEquals(emptyList<String>(), textos.filter { it.contains("@") })
    }

    @Test
    fun `HU-07_c1 · Confirmar pago llama a alConfirmar una vez, sin volver`() {
        mostrar(DialogoDePago(gonzalo.leida(), confirmando = false))

        boton(CONFIRMAR).performClick()
        compose.waitForIdle()

        volvioYConfirmo(volvio = 0, confirmo = 1)
    }

    // ---------- HU-07.h4 ----------

    @Test
    fun `HU-07_h4 · Volver llama a alVolver una vez, sin confirmar`() {
        mostrar(DialogoDePago(gonzalo.leida(), confirmando = false))

        boton(VOLVER).performClick()
        compose.waitForIdle()

        volvioYConfirmo(volvio = 1, confirmo = 0)
    }

    @Test
    fun `HU-07_h4 · tocar el velo llama a alVolver una vez, sin confirmar`() {
        mostrar(DialogoDePago(gonzalo.leida(), confirmando = false))

        tocarElVelo()

        volvioYConfirmo(volvio = 1, confirmo = 0)
    }

    @Test
    fun `HU-07_h4 · Atrás llama a alVolver una vez, sin confirmar`() {
        mostrar(DialogoDePago(gonzalo.leida(), confirmando = false))

        tocarAtras()

        volvioYConfirmo(volvio = 1, confirmo = 0)
    }

    // ---------- HU-07.c2 ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_c2 · confirmando dice Confirmando, Volver está deshabilitado, y ni el velo ni Atrás lo cierran`() {
        mostrar(DialogoDePago(gonzalo.leida(), confirmando = true))

        texto(titulo(1)).assertIsDisplayed()
        elPar("Comensal", "Gonzalo")
        elPar("Monto", "$${nbsp}1.500,00")
        compose.onAllNodes(hasText(CONFIRMAR) and dentroDelDialogo(), useUnmergedTree = true)
            .assertCountEquals(0)
        compose.onNode(
            (hasText(CONFIRMANDO) or hasAnyDescendant(hasText(CONFIRMANDO))) and
                hasClickAction() and
                dentroDelDialogo(),
            useUnmergedTree = true
        ).assertIsDisplayed().assertIsNotEnabled().performClick()
        boton(VOLVER).assertIsDisplayed().assertIsNotEnabled().performClick()
        tocarElVelo()
        tocarAtras()

        volvioYConfirmo(volvio = 0, confirmo = 0)
        texto(titulo(1)).assertIsDisplayed()

        // Control positivo: cuando deja de confirmar, el velo vuelve a cerrar.
        compose.runOnIdle { dialogo = DialogoDePago(gonzalo.leida(), confirmando = false) }
        tocarElVelo()
        volvioYConfirmo(volvio = 1, confirmo = 0)
    }

    private companion object {
        const val DIALOGO = "dialogo"
        const val VELO = "velo"
    }
}
