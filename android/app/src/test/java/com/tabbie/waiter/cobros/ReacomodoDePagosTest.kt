// Change tk-15-confirmar-o-eliminar (TK-15) · El reacomodo de DS-30 en "Pagos" (design D8, DP-212):
// cuando sale una solicitud o una mesa, la grilla no entrega toques durante la animación (200 ms) ni
// durante la pausa siguiente (300 ms): 500 ms desde el cuadro que dibuja la grilla con una menos. Una
// que llega no pausa, y otra que sale durante la pausa la vuelve a empezar.
// Compose UI test sobre Robolectric, a 960 × 600 dp, con PantallaPagos sin estado y el reloj de
// Compose a mano (mainClock.autoAdvance = false). El cambio se pone en el estado y se dibuja con un
// cuadro (advanceTimeByFrame): ese cuadro es el instante 0. Después el reloj avanza sin redondear a
// cuadros (ignoreFrameDuration), y el toque es un down y un up en el mismo instante, sobre
// "Confirmar pago" de la solicitud de Gonzalo, que no se mueve.
// Bordes: un toque a los 499 ms no llama a alConfirmar; a los 500 ms, sí. El test de los 500 ms
// mira también los 499 en la misma corrida, y el de la que llega, que después de una que sale el
// toque inmediato no llega (sus controles positivos).
package com.tabbie.waiter.cobros

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.carla
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.gonzalo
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
class ReacomodoDePagosTest {
    @get:Rule
    val compose = createComposeRule()

    private var estado by mutableStateOf<EstadoPagos>(EstadoPagos.Cargando)
    private val confirmados = mutableListOf<String>()

    private val ana = SolicitudDeLaReplica(
        id = "sol-ana",
        mesa = 4,
        sesion = 104,
        userId = "17",
        nombre = "Ana",
        amount = "1500",
        noTipAmount = "1500",
        method = "Cash"
    )

    private fun mesa(numero: Int, vararg solicitudes: SolicitudDeLaReplica) =
        MesaDePagos(numero, 100 + numero, solicitudes.map { it.leida() })

    /** Gonzalo en la mesa 1, Carla en la 2 y Ana en la 4, como en P-04. */
    private val tresSolicitudes = EstadoPagos.ConMesas(
        listOf(mesa(1, gonzalo), mesa(2, carla), mesa(4, ana))
    )

    private fun mostrar(inicial: EstadoPagos) {
        estado = inicial
        compose.setContent {
            TabbieTheme {
                PantallaPagos(
                    estado = estado,
                    alVolverACargar = {},
                    alConfirmar = { confirmados += it },
                    alEliminar = {}
                )
            }
        }
        compose.waitForIdle()
    }

    /** Un down y un up en el mismo instante sobre "Confirmar pago" de Gonzalo. */
    private fun tocarConfirmarDeGonzalo() {
        val tag = "confirmar-${gonzalo.id}"
        compose.onNode(
            hasClickAction() and (hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))),
            useUnmergedTree = true
        ).performTouchInput {
            down(center)
            up()
        }
    }

    /** Pone [nuevo] y lo dibuja con un cuadro: desde acá se cuentan los milisegundos. */
    private fun cambiarA(nuevo: EstadoPagos) {
        compose.runOnUiThread { estado = nuevo }
        compose.waitForIdle()
        compose.mainClock.advanceTimeByFrame()
    }

    private fun avanzar(milisegundos: Long) {
        compose.mainClock.advanceTimeBy(milisegundos, ignoreFrameDuration = true)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Reacomodo · borde · un toque a los 499 ms de que sale una solicitud no llega a la grilla`() {
        mostrar(tresSolicitudes)
        // Control positivo: sin cambios, el mismo toque llega.
        tocarConfirmarDeGonzalo()
        assertEquals(listOf(gonzalo.id), confirmados)
        confirmados.clear()
        compose.mainClock.autoAdvance = false

        cambiarA(EstadoPagos.ConMesas(listOf(mesa(1, gonzalo), mesa(2), mesa(4, ana))))
        avanzar(499)
        tocarConfirmarDeGonzalo()

        assertEquals(emptyList<String>(), confirmados)
    }

    @Test
    fun `Reacomodo · borde · un toque a los 500 ms de que sale una solicitud llega`() {
        mostrar(tresSolicitudes)
        compose.mainClock.autoAdvance = false

        cambiarA(EstadoPagos.ConMesas(listOf(mesa(1, gonzalo), mesa(2), mesa(4, ana))))
        // Control positivo, en la misma corrida: a los 499 ms el toque no llegó.
        avanzar(499)
        tocarConfirmarDeGonzalo()
        assertEquals(emptyList<String>(), confirmados)

        avanzar(1)
        tocarConfirmarDeGonzalo()

        assertEquals(listOf(gonzalo.id), confirmados)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Reacomodo · borde · con una mesa menos, un toque a los 499 ms no llega y a los 500 ms sí`() {
        mostrar(tresSolicitudes)
        compose.mainClock.autoAdvance = false

        cambiarA(EstadoPagos.ConMesas(listOf(mesa(1, gonzalo), mesa(4, ana))))
        avanzar(499)
        tocarConfirmarDeGonzalo()
        assertEquals(emptyList<String>(), confirmados)

        avanzar(1)
        tocarConfirmarDeGonzalo()
        assertEquals(listOf(gonzalo.id), confirmados)
    }

    @Test
    fun `Reacomodo · una solicitud que llega no pausa los toques`() {
        mostrar(EstadoPagos.ConMesas(listOf(mesa(1, gonzalo), mesa(2), mesa(4, ana))))
        compose.mainClock.autoAdvance = false

        cambiarA(tresSolicitudes)
        tocarConfirmarDeGonzalo()

        assertEquals(listOf(gonzalo.id), confirmados)

        // Control positivo: después de una que sale, el mismo toque inmediato no llega.
        cambiarA(EstadoPagos.ConMesas(listOf(mesa(1, gonzalo), mesa(2), mesa(4, ana))))
        tocarConfirmarDeGonzalo()
        assertEquals(listOf(gonzalo.id), confirmados)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Reacomodo · borde · otra que sale durante la pausa la vuelve a empezar, 499 ms no llega y 500 sí`() {
        mostrar(tresSolicitudes)
        compose.mainClock.autoAdvance = false

        cambiarA(EstadoPagos.ConMesas(listOf(mesa(1, gonzalo), mesa(2), mesa(4, ana))))
        // 288 ms, en cuadros enteros: la segunda salida se dibuja en el cuadro siguiente.
        compose.mainClock.advanceTimeBy(288)
        cambiarA(EstadoPagos.ConMesas(listOf(mesa(1, gonzalo), mesa(2), mesa(4))))

        // A los 499 ms de la segunda (ya pasaron los 500 de la primera): no llega.
        avanzar(499)
        tocarConfirmarDeGonzalo()
        assertEquals(emptyList<String>(), confirmados)

        avanzar(1)
        tocarConfirmarDeGonzalo()
        assertEquals(listOf(gonzalo.id), confirmados)
    }
}
