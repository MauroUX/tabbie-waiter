// Change tk-10-tarjeta-y-cronometro (TK-10) · Arreglo de la revisión adversarial del PR #35,
// hallazgo 1, que amplía DP-201 (design D7). Si un pedido pagado se cancela, el back recalcula el
// total y no revierte amountPaid (contexto, C6): la mesa queda con total $ 0,00 y algo pagado. Ahí la
// línea de montos no dice "Sin consumo", sino "Pagado $ X de $ 0,00", con la misma LineaDePagado.
// Con total $ 0,00 y lo pagado en 0 o nulo, sigue "Sin consumo"; con total nulo sigue "Sin consumo"
// aunque haya algo pagado (ya lo fija PantallaTarjetaTest). La mesa con total $ 0,00 y algo pagado
// sigue saldada, así que no tiene píldora (HU-02.h4).
// Compose UI test sobre Robolectric, con cada estado puesto directo y la hora fija, como
// PantallaTarjetaTest: los montos se leen de montos-mesa-N y la tarjeta, de mesa-N.
// Cubre: HU-02.c4 con total 0,00 y pagado 2.000,00 (control: total 0,00 y pagado 0,00 dice "Sin
// consumo"); los bordes de pagado 0,01 y nulo con total 0,00; total nulo con pagado 2.000,00 (control:
// el caso anterior en la misma pantalla); y HU-02.h4, sin píldora (control: una mesa sin saldar la
// tiene).
package com.tabbie.waiter.salon

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import com.tabbie.waiter.salon.MesasDePrueba.confirmado
import com.tabbie.waiter.salon.MesasDePrueba.item
import java.math.BigDecimal
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h600dp-land-tvdpi")
class PagadoSinConsumoTest {
    @get:Rule
    val compose = createComposeRule()

    /** La hora fija de los tests: un segundo par. */
    private val t: Instant = Instant.parse("2026-12-08T21:00:00Z")

    /** El espacio sin corte entre $ y el número (guía, sección 6.1). */
    private val nbsp = " "

    // ---------- Las mesas de los tests ----------

    /**
     * Una mesa con [total] y [pagado] (texto decimal, o nulo), con un pedido confirmado 125 s antes
     * de la hora fija: sin saldar, tiene píldora; saldada, no.
     */
    private fun mesa(numero: Int, total: String?, pagado: String?) = MesaActiva(
        numero = numero,
        sesionDeMesaId = 100 + numero,
        pedidos = listOf(
            confirmado(numero * 100 + 1, item(numero * 1000 + 1, 1, "Provoleta", "Entradas"))
                .copy(confirmadoEn = t.minusSeconds(125))
        ),
        total = total?.let { BigDecimal(it) },
        comensales = Comensales(cantidad = 2, nombres = listOf("Ana", "Beto")),
        pagado = pagado?.let { BigDecimal(it) },
        ocupadaDesde = t.minusSeconds(25 * 60),
        umbrales = Umbrales(amarillo = 60, rojo = 120, rojoParpadeante = 180)
    )

    // ---------- Cómo se muestra ----------

    private fun mostrar(vararg mesas: MesaActiva) {
        compose.setContent {
            TabbieTheme {
                PantallaOrdenes(
                    estado = EstadoSalon.ConMesas(mesas.toList()),
                    pestana = Pestana.PENDIENTES,
                    alElegirPestana = {},
                    alVolverACargar = {},
                    ahora = { t }
                )
            }
        }
        // Deja terminar la transición de color de 300 ms y lo que haya pendiente.
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
    }

    // ---------- Lo que se mira ----------

    private fun esODentroDe(tag: String) = hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))

    private fun hay(tag: String) {
        compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).assertCountEquals(1)
    }

    private fun noHay(tag: String) {
        compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).assertCountEquals(0)
    }

    /**
     * Los textos de [tag] y de lo que tiene adentro, de arriba abajo y de izquierda a derecha,
     * separados por un espacio y con los espacios repetidos juntados.
     */
    private fun textoDe(tag: String): String = compose
        .onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Text) and esODentroDe(tag),
            useUnmergedTree = true
        )
        .fetchSemanticsNodes()
        .sortedWith(compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left }))
        .joinToString(" ") { nodo ->
            nodo.config[SemanticsProperties.Text].joinToString("") { it.text }
        }
        .replace(Regex(" +"), " ")
        .trim()

    private fun pagadoDe(pagado: String, total: String) = "Pagado $$nbsp$pagado de $$nbsp$total"

    // ---------- HU-02.c4 ----------

    @Test
    fun `HU-02_c4 · con total 0,00 y pagado 2_000,00 la línea dice lo pagado, no Sin consumo`() {
        mostrar(mesa(1, "0.00", "2000.00"), mesa(2, "0.00", "0.00"))

        assertEquals(pagadoDe("2.000,00", "0,00"), textoDe("montos-mesa-1"))
        assertFalse(
            "La mesa 1 dice Sin consumo: ${textoDe("mesa-1")}",
            textoDe("mesa-1").contains("Sin consumo")
        )
        // Control positivo: con total 0,00 y nada pagado, en la misma pantalla, sigue Sin consumo.
        assertEquals("Sin consumo", textoDe("montos-mesa-2"))
    }

    // ---------- Bordes de Sin consumo con total 0,00 ----------

    @Test
    fun `Borde de Sin consumo · con total 0,00 y pagado 0,01 la línea dice lo pagado`() {
        mostrar(mesa(1, "0.00", "0.01"))

        assertEquals(pagadoDe("0,01", "0,00"), textoDe("montos-mesa-1"))
        assertFalse(
            "La mesa 1 dice Sin consumo: ${textoDe("mesa-1")}",
            textoDe("mesa-1").contains("Sin consumo")
        )
    }

    @Test
    fun `Borde de Sin consumo · con total 0,00 y sin pagado la línea dice Sin consumo`() {
        mostrar(mesa(1, "0.00", null), mesa(2, "0.00", "2000.00"))

        assertEquals("Sin consumo", textoDe("montos-mesa-1"))
        assertFalse(
            "La mesa 1 dice lo pagado: ${textoDe("mesa-1")}",
            textoDe("mesa-1").contains("Pagado")
        )
        // Control positivo: con total 0,00 y algo pagado, en la misma pantalla, dice lo pagado.
        assertEquals(pagadoDe("2.000,00", "0,00"), textoDe("montos-mesa-2"))
    }

    @Test
    fun `Borde de Sin consumo · sin total y con pagado 2_000,00 la línea sigue en Sin consumo`() {
        mostrar(mesa(1, null, "2000.00"), mesa(2, "0.00", "2000.00"))

        assertEquals("Sin consumo", textoDe("montos-mesa-1"))
        assertFalse(
            "La mesa 1 dice lo pagado: ${textoDe("mesa-1")}",
            textoDe("mesa-1").contains("Pagado")
        )
        // Control positivo: con total 0,00 y lo mismo pagado, en la misma pantalla, dice lo pagado.
        assertEquals(pagadoDe("2.000,00", "0,00"), textoDe("montos-mesa-2"))
    }

    // ---------- HU-02.h4 ----------

    @Test
    fun `HU-02_h4 · con total 0,00 y pagado 2_000,00 la mesa sigue saldada, sin píldora`() {
        mostrar(mesa(1, "0.00", "2000.00"), mesa(2, "3000.00", "0.00"))

        noHay("cronometro-mesa-1")
        assertEquals(pagadoDe("2.000,00", "0,00"), textoDe("montos-mesa-1"))
        // Control positivo: la mesa sin saldar, con el mismo pedido confirmado, tiene su píldora.
        hay("cronometro-mesa-2")
        assertEquals("02:05", textoDe("cronometro-mesa-2"))
    }
}
