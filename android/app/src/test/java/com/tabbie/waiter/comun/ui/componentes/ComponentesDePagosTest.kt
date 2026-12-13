// Change tk-14-pagos-solicitudes (TK-14) · Comportamiento de los componentes nuevos de "Pagos"
// (design D8), con Compose UI test sobre Robolectric: TarjetaDeSolicitud, Insignia y el parámetro
// nuevo de ItemDeBarraLateral. Cómo se ven lo comprueba CapturasTest con sus @Preview.
// Cubre: la tarjeta con comensal, con y sin propina, y sus dos botones, que llaman una vez; la
// variante sin comensal identificado ("Comensal sin identificar", la explicación, "Confirmar pago"
// deshabilitado y "Eliminar" disponible); los bordes de la insignia, 0 (no se dibuja) y 1, 99 y 100
// ("99+"), con su descripción; y el ítem de la barra con la insignia, y sin ella por defecto.
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isNotSelected
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h600dp-land-tvdpi")
class ComponentesDePagosTest {
    @get:Rule
    val compose = createComposeRule()

    private val nbsp = " "
    private val sinIdentificar = "Comensal sin identificar"
    private val explicacion = "No se puede confirmar sin comensal. Registra el monto como cobro " +
        "manual y después elimina esta solicitud."
    private val toques = mutableListOf<String>()

    private fun mostrar(contenido: @Composable () -> Unit) {
        compose.setContent { TabbieTheme { contenido() } }
    }

    private fun dentroDe(tag: String) = hasAnyAncestor(hasTestTag(tag))

    private fun texto(tag: String, texto: String) =
        compose.onNode(hasText(texto) and dentroDe(tag), useUnmergedTree = true)

    private fun noHay(tag: String, texto: String) {
        compose.onAllNodes(
            hasText(texto, substring = true) and (hasTestTag(tag) or dentroDe(tag)),
            useUnmergedTree = true
        ).assertCountEquals(0)
    }

    private fun boton(tag: String, rotulo: String) = compose.onNode(
        hasClickAction() and
            (hasText(rotulo) or hasAnyDescendant(hasText(rotulo))) and
            dentroDe(tag),
        useUnmergedTree = true
    )

    // ---------- TarjetaDeSolicitud ----------

    private fun tarjeta(comensal: String?, monto: String, medio: String, propina: String?) =
        mostrar {
            TarjetaDeSolicitud(
                comensal = comensal,
                monto = monto,
                medioDePago = medio,
                propina = propina,
                alConfirmar = { toques += "confirmar" },
                alEliminar = { toques += "eliminar" },
                modifier = Modifier.testTag("solicitud").width(251.dp)
            )
        }

    @Test
    fun `Tarjeta de solicitud · con comensal y propina muestra todo y los dos botones`() {
        tarjeta("Gonzalo", "$${nbsp}1.500,00", "POS", "$${nbsp}150,00")

        listOf("Gonzalo", "$${nbsp}1.500,00", "Propina $${nbsp}150,00", "POS").forEach {
            texto("solicitud", it).assertIsDisplayed()
        }
        boton("solicitud", "Confirmar pago").assertIsDisplayed().assertIsEnabled()
        boton("solicitud", "Eliminar").assertIsDisplayed().assertIsEnabled()
        noHay("solicitud", sinIdentificar)
        noHay("solicitud", explicacion)
    }

    @Test
    fun `Tarjeta de solicitud · sin propina no tiene la línea de la propina`() {
        tarjeta("Carla", "$${nbsp}1.000,00", "Efectivo", null)

        listOf("Carla", "$${nbsp}1.000,00", "Efectivo").forEach {
            texto("solicitud", it).assertIsDisplayed()
        }
        noHay("solicitud", "Propina")
    }

    @Test
    fun `Tarjeta de solicitud · cada botón llama a su acción una vez`() {
        tarjeta("Gonzalo", "$${nbsp}1.500,00", "POS", "$${nbsp}150,00")

        boton("solicitud", "Confirmar pago").performClick()
        assertEquals(listOf("confirmar"), toques)
        boton("solicitud", "Eliminar").performClick()
        assertEquals(listOf("confirmar", "eliminar"), toques)
    }

    @Test
    fun `Tarjeta de solicitud · sin comensal dice Comensal sin identificar y no confirma`() {
        tarjeta(null, "$${nbsp}500,00", "Efectivo", null)

        listOf(sinIdentificar, "$${nbsp}500,00", "Efectivo", explicacion).forEach {
            texto("solicitud", it).assertIsDisplayed()
        }
        boton("solicitud", "Confirmar pago").assertIsDisplayed().assertIsNotEnabled()
        boton("solicitud", "Eliminar").assertIsDisplayed().assertIsEnabled()

        boton("solicitud", "Confirmar pago").performClick()
        boton("solicitud", "Eliminar").performClick()
        assertEquals(listOf("eliminar"), toques)
    }

    // ---------- Insignia (guía, sección 4.6) ----------

    private fun insignia(cantidad: Int, descripcion: String) = mostrar {
        Column(Modifier.testTag("muestra")) {
            Insignia(cantidad = cantidad, descripcion = descripcion)
        }
    }

    private fun laInsigniaDice(numero: String, descripcion: String) {
        compose.onNode(
            hasTestTag("insignia") and hasContentDescription(descripcion),
            useUnmergedTree = true
        ).assertIsDisplayed()
        compose.onNode(
            hasText(numero) and (hasTestTag("insignia") or dentroDe("insignia")),
            useUnmergedTree = true
        ).assertIsDisplayed()
    }

    @Test
    fun `Borde de la insignia · con 0 no se dibuja`() {
        // Control positivo: arranca en 1, con la insignia "1" a la vista, y después pasa a 0.
        var cantidad by mutableStateOf(1)
        mostrar {
            Column(Modifier.testTag("muestra")) {
                Insignia(
                    cantidad = cantidad,
                    descripcion = if (cantidad == 1) {
                        "1 solicitud de cobro"
                    } else {
                        "$cantidad solicitudes de cobro"
                    }
                )
            }
        }
        laInsigniaDice("1", "1 solicitud de cobro")

        cantidad = 0
        compose.waitForIdle()

        compose.onAllNodes(hasTestTag("insignia"), useUnmergedTree = true).assertCountEquals(0)
        compose.onAllNodes(hasText("0"), useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun `Borde de la insignia · con 1 dice 1`() {
        insignia(1, "1 solicitud de cobro")

        laInsigniaDice("1", "1 solicitud de cobro")
    }

    @Test
    fun `Borde de la insignia · con 99 dice 99`() {
        insignia(99, "99 solicitudes de cobro")

        laInsigniaDice("99", "99 solicitudes de cobro")
        compose.onAllNodes(hasText("99+"), useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun `Borde de la insignia · con 100 dice 99+`() {
        insignia(100, "100 solicitudes de cobro")

        laInsigniaDice("99+", "100 solicitudes de cobro")
        compose.onAllNodes(hasText("100"), useUnmergedTree = true).assertCountEquals(0)
    }

    // ---------- ItemDeBarraLateral con su insignia ----------

    private fun barraConInsignia(insignia: Int, descripcion: String?) = mostrar {
        BarraLateral(Modifier.height(400.dp)) {
            ItemDeBarraLateral(
                icono = R.drawable.ic_receipt_long,
                rotulo = "Órdenes",
                activo = false,
                alTocar = { toques += "Órdenes" },
                modifier = Modifier.testTag("item-ordenes")
            )
            ItemDeBarraLateral(
                icono = R.drawable.ic_payments,
                rotulo = "Pagos",
                activo = true,
                alTocar = { toques += "Pagos" },
                modifier = Modifier.testTag("item-pagos"),
                insignia = insignia,
                descripcionDeInsignia = descripcion
            )
        }
    }

    @Test
    fun `Ítem de barra lateral · con insignia 3 la muestra en su ítem y sigue siendo el activo`() {
        barraConInsignia(3, "3 solicitudes de cobro")

        compose.onNode(
            hasTestTag("insignia") and dentroDe("item-pagos") and
                hasContentDescription("3 solicitudes de cobro"),
            useUnmergedTree = true
        ).assertIsDisplayed()
        compose.onNode(
            hasText("3") and (hasTestTag("insignia") or dentroDe("insignia")),
            useUnmergedTree = true
        ).assertIsDisplayed()
        compose.onAllNodes(
            hasTestTag("insignia") and dentroDe("item-ordenes"),
            useUnmergedTree = true
        ).assertCountEquals(0)
        compose.onNodeWithText("Pagos", useUnmergedTree = true).assertIsDisplayed()
        compose.onNode(
            hasTestTag("item-pagos") and (isSelected() or hasAnyDescendant(isSelected())),
            useUnmergedTree = true
        ).assertExists()
        compose.onNode(
            hasTestTag("item-ordenes") and (isNotSelected() or hasAnyDescendant(isNotSelected())),
            useUnmergedTree = true
        ).assertExists()

        compose.onNode(hasTestTag("item-pagos")).performClick()
        assertEquals(listOf("Pagos"), toques)
    }

    @Test
    fun `Ítem de barra lateral · sin insignia, por defecto, no la dibuja`() {
        mostrar {
            BarraLateral(Modifier.height(400.dp)) {
                // Con los valores por defecto de insignia y descripcionDeInsignia.
                ItemDeBarraLateral(
                    icono = R.drawable.ic_payments,
                    rotulo = "Pagos",
                    activo = true,
                    alTocar = {},
                    modifier = Modifier.testTag("item-por-defecto")
                )
                // Control positivo: el mismo ítem con insignia 1.
                ItemDeBarraLateral(
                    icono = R.drawable.ic_receipt_long,
                    rotulo = "Órdenes",
                    activo = false,
                    alTocar = {},
                    modifier = Modifier.testTag("item-con-insignia"),
                    insignia = 1,
                    descripcionDeInsignia = "1 solicitud de cobro"
                )
            }
        }

        compose.onNode(
            hasTestTag("insignia") and dentroDe("item-con-insignia") and
                hasContentDescription("1 solicitud de cobro"),
            useUnmergedTree = true
        ).assertIsDisplayed()
        compose.onNode(
            hasText("1") and (hasTestTag("insignia") or dentroDe("insignia")) and
                dentroDe("item-con-insignia"),
            useUnmergedTree = true
        ).assertIsDisplayed()
        compose.onAllNodes(hasTestTag("insignia"), useUnmergedTree = true).assertCountEquals(1)
        compose.onAllNodes(
            hasTestTag("insignia") and dentroDe("item-por-defecto"),
            useUnmergedTree = true
        ).assertCountEquals(0)
        // Control positivo: el ítem está.
        compose.onNodeWithText("Pagos", useUnmergedTree = true).assertIsDisplayed()
    }
}
