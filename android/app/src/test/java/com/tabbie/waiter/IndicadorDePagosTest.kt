// Change tk-14-pagos-solicitudes (TK-14) · El indicador sobre "Pagos" (design D4 y D9): la insignia
// de NavegacionPrincipal, con Compose UI test sobre Robolectric a 960 × 600 dp, y el
// IndicadorDePagosViewModel, que cuenta lo mismo que se ve en "Pagos".
// Cubre HU-06.h1: los bordes de la insignia (0 no se ve; 1 y 3 con su descripción en singular y en
// plural; 99; 100 dice "99+"), que se ve con "Órdenes" y con "Pagos" activa, solo en "Pagos"; y que
// NavegacionConectada la lee del IndicadorDePagosViewModel. Y, del ViewModel, HU-06.h1 (cuenta lo que
// se ve: sin MercadoPago ni sesiones ausentes de Salón, y sube con el evento) y HU-06.h3 (baja con el
// evento de la quitada).
// Los ViewModels de las pruebas sin pantalla corren con el Dispatcher principal reemplazado por uno
// de prueba, solo dentro de cada prueba; Cobros es el real, con ApiTabbie en MockK, y el Salón va en
// MockK.
package com.tabbie.waiter

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.cobros.EstadoDeCobros
import com.tabbie.waiter.cobros.IndicadorDePagosViewModel
import com.tabbie.waiter.cobros.RepositorioDeCobros
import com.tabbie.waiter.cobros.SolicitudesDePrueba
import com.tabbie.waiter.cobros.SolicitudesDePrueba.solicitud
import com.tabbie.waiter.comun.eventos.EventoDeTabbie
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.Conexion
import com.tabbie.waiter.comun.red.MonitorDeConexion
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import com.tabbie.waiter.salon.EstadoSalon
import com.tabbie.waiter.salon.MesaActiva
import com.tabbie.waiter.salon.RepositorioDeSalon
import com.tabbie.waiter.sesion.SesionEnMemoria
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h600dp-land-tvdpi")
class IndicadorDePagosTest {
    @get:Rule
    val compose = createComposeRule()

    private val tagOrdenes = "item-ordenes"
    private val tagPagos = "item-pagos"
    private val tagInsignia = "insignia"

    private var seccion by mutableStateOf(Seccion.ORDENES)
    private var solicitudes by mutableStateOf(0)

    // ---------- La insignia en NavegacionPrincipal ----------

    private fun mostrar() {
        compose.setContent {
            TabbieTheme {
                NavegacionPrincipal(
                    seccion = seccion,
                    sinConexion = false,
                    alElegirSeccion = { seccion = it },
                    solicitudesEnPagos = solicitudes
                ) { Text("Contenido de la sección") }
            }
        }
    }

    private fun dentroDe(tag: String) = hasAnyAncestor(hasTestTag(tag))

    private fun insigniaEnPagos() =
        compose.onAllNodes(hasTestTag(tagInsignia) and dentroDe(tagPagos), useUnmergedTree = true)

    /** La insignia de "Pagos" dice [numero], con [descripcion], y no hay otra en "Órdenes". */
    private fun laInsigniaDice(numero: String, descripcion: String) {
        compose.onNode(
            hasTestTag(tagInsignia) and dentroDe(tagPagos) and hasContentDescription(descripcion),
            useUnmergedTree = true
        ).assertIsDisplayed()
        compose.onNode(
            hasText(numero) and (hasTestTag(tagInsignia) or dentroDe(tagInsignia)) and
                dentroDe(tagPagos),
            useUnmergedTree = true
        ).assertIsDisplayed()
        insigniaEnPagos().assertCountEquals(1)
        compose.onAllNodes(hasTestTag(tagInsignia) and dentroDe(tagOrdenes), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    fun `Borde de la insignia · con 0 solicitudes no se ve`() {
        // Control positivo: con 1 solicitud, la misma navegación sí muestra la insignia "1".
        solicitudes = 1
        mostrar()
        laInsigniaDice("1", "1 solicitud de cobro")

        solicitudes = 0
        compose.waitForIdle()

        // Control positivo: el ítem "Pagos" está.
        compose.onNode(hasTestTag(tagPagos), useUnmergedTree = true).assertIsDisplayed()
        compose.onAllNodes(hasTestTag(tagInsignia), useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun `HU-06_h1 · con 1 solicitud la insignia dice 1, con 1 solicitud de cobro`() {
        solicitudes = 1
        mostrar()

        laInsigniaDice("1", "1 solicitud de cobro")
    }

    @Test
    fun `HU-06_h1 · con 3 solicitudes la insignia dice 3, con 3 solicitudes de cobro`() {
        solicitudes = 3
        mostrar()

        laInsigniaDice("3", "3 solicitudes de cobro")
    }

    @Test
    fun `Borde de la insignia · con 99 dice 99`() {
        solicitudes = 99
        mostrar()

        laInsigniaDice("99", "99 solicitudes de cobro")
    }

    @Test
    fun `Borde de la insignia · con 100 dice 99+`() {
        solicitudes = 100
        mostrar()

        laInsigniaDice("99+", "100 solicitudes de cobro")
    }

    @Test
    fun `HU-06_h1 · la insignia se ve con Órdenes y con Pagos activa, y sube en uno`() {
        solicitudes = 2
        mostrar()
        laInsigniaDice("2", "2 solicitudes de cobro")

        solicitudes = 3
        compose.waitForIdle()
        laInsigniaDice("3", "3 solicitudes de cobro")

        seccion = Seccion.PAGOS
        compose.waitForIdle()
        laInsigniaDice("3", "3 solicitudes de cobro")
    }

    @Test
    fun `HU-06_h1 · NavegacionConectada muestra el conteo del IndicadorDePagosViewModel`() {
        val salon = mockk<RepositorioDeSalon>()
        every { salon.estado } returns
            MutableStateFlow<EstadoSalon>(EstadoSalon.ConMesas(listOf(MesaActiva(1, 11))))
        val cobros = mockk<RepositorioDeCobros>()
        val estadoDeCobros = MutableStateFlow(
            EstadoDeCobros(solicitudes = listOf(solicitud("sol-a", 1, 11)))
        )
        every { cobros.estado } returns estadoDeCobros
        val monitor = mockk<MonitorDeConexion>()
        every { monitor.estado } returns MutableStateFlow(Conexion.CON_CONEXION)
        val navegacion = NavegacionViewModel(monitor)
        val indicador = IndicadorDePagosViewModel(salon, cobros)
        compose.setContent {
            TabbieTheme {
                NavegacionConectada(
                    viewModel = navegacion,
                    indicador = indicador,
                    ordenes = { Text("Órdenes de prueba") },
                    pagos = { Text("Pagos de prueba") }
                )
            }
        }

        compose.waitUntil("aparece la insignia en Pagos", 5_000) {
            insigniaEnPagos().fetchSemanticsNodes().isNotEmpty()
        }
        laInsigniaDice("1", "1 solicitud de cobro")

        estadoDeCobros.value = EstadoDeCobros(
            solicitudes = listOf(solicitud("sol-a", 1, 11), solicitud("sol-b", 1, 11))
        )
        compose.waitUntil("la insignia sube a 2", 5_000) {
            compose.onAllNodes(
                hasTestTag(tagInsignia) and hasContentDescription("2 solicitudes de cobro"),
                useUnmergedTree = true
            ).fetchSemanticsNodes().isNotEmpty()
        }
        laInsigniaDice("2", "2 solicitudes de cobro")
    }

    // ---------- IndicadorDePagosViewModel ----------

    private val api = mockk<ApiTabbie>()
    private val mesas = MutableStateFlow<EstadoSalon>(
        EstadoSalon.ConMesas(listOf(MesaActiva(1, 11), MesaActiva(2, 12)))
    )

    private fun t06(vararg solicitudes: String): JsonArray =
        Json.parseToJsonElement(solicitudes.joinToString(",", "[", "]")).jsonArray

    /** Corre [prueba] con el Dispatcher principal reemplazado por uno de prueba, y lo restaura. */
    private fun conMainDePrueba(prueba: suspend TestScope.() -> Unit) {
        val despachador = StandardTestDispatcher()
        Dispatchers.setMain(despachador)
        try {
            runTest(despachador) { prueba() }
        } finally {
            Dispatchers.resetMain()
        }
    }

    /** Cobros real, con la primera T06 hecha; las siguientes no responden durante la prueba. */
    private suspend fun cobrosCon(vararg primeraT06: String): RepositorioDeCobros {
        var consultas = 0
        coEvery { api.solicitudes() } coAnswers {
            consultas++
            if (consultas > 1) delay(60_000)
            t06(*primeraT06)
        }
        coEvery { api.cobros(any()) } returns emptyList()
        val sesion = SesionEnMemoria()
        sesion.guardar(DatosDePrueba.sesion())
        val repositorio = RepositorioDeCobros(
            api,
            sesion,
            RegistroEnLista().registro,
            contextoDelTope = EmptyCoroutineContext
        )
        repositorio.actualizarSolicitudes()
        return repositorio
    }

    private fun indicador(cobros: RepositorioDeCobros): IndicadorDePagosViewModel {
        val salon = mockk<RepositorioDeSalon>()
        every { salon.estado } returns mesas
        return IndicadorDePagosViewModel(salon, cobros)
    }

    @Test
    fun `HU-06_h1 · el indicador cuenta lo que se ve, sin MercadoPago ni sesiones ausentes`() =
        conMainDePrueba {
            val cobros = cobrosCon(
                SolicitudesDePrueba.json("sol-a", 1, 11),
                SolicitudesDePrueba.json("sol-b", 2, 12, method = "POS"),
                SolicitudesDePrueba.json("sol-m", 1, 11, method = "Mercadopago"),
                SolicitudesDePrueba.json("mp-12-34-1700000000", 2, 12, method = "POS"),
                SolicitudesDePrueba.json("sol-x", 9, 99)
            )
            // Control positivo: Cobros tiene las cinco.
            assertEquals(5, cobros.estado.value.solicitudes?.size)

            val viewModel = indicador(cobros)
            runCurrent()

            assertEquals(2, viewModel.cantidad.value)
        }

    @Test
    fun `HU-06_h1 · el indicador sube en uno con el evento, sin esperar a T06`() = conMainDePrueba {
        val cobros = cobrosCon(SolicitudesDePrueba.json("sol-a", 1, 11))
        val viewModel = indicador(cobros)
        runCurrent()
        assertEquals(1, viewModel.cantidad.value)

        cobros.alLlegar(EventoDeTabbie.SolicitudPedida(solicitud("sol-b", 2, 12)))
        runCurrent()
        assertEquals(2, viewModel.cantidad.value)

        // Una de MercadoPago que llega por el mismo evento no lo cambia.
        cobros.alLlegar(
            EventoDeTabbie.SolicitudPedida(solicitud("sol-m", 2, 12, metodo = "Mercadopago"))
        )
        runCurrent()
        assertEquals(2, viewModel.cantidad.value)
    }

    @Test
    fun `HU-06_h3 · el indicador baja en uno con el evento de la quitada`() = conMainDePrueba {
        val cobros = cobrosCon(
            SolicitudesDePrueba.json("sol-a", 1, 11),
            SolicitudesDePrueba.json("sol-b", 2, 12)
        )
        val viewModel = indicador(cobros)
        runCurrent()
        assertEquals(2, viewModel.cantidad.value)

        cobros.alLlegar(EventoDeTabbie.SolicitudQuitada("sol-a"))
        runCurrent()

        assertEquals(1, viewModel.cantidad.value)
    }

    @Test
    fun `HU-06_h4 · el indicador baja cuando la mesa sale de Salón, sin esperar a T06`() =
        conMainDePrueba {
            val cobros = cobrosCon(
                SolicitudesDePrueba.json("sol-a", 1, 11),
                SolicitudesDePrueba.json("sol-b", 2, 12)
            )
            val viewModel = indicador(cobros)
            runCurrent()
            assertEquals(2, viewModel.cantidad.value)

            mesas.value = EstadoSalon.ConMesas(listOf(MesaActiva(2, 12)))
            runCurrent()

            assertEquals(1, viewModel.cantidad.value)
            mesas.value = EstadoSalon.SinMesas
            runCurrent()
            assertEquals(0, viewModel.cantidad.value)
        }
}
