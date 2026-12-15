// Change tk-15-confirmar-o-eliminar (TK-15) · "Pagos" con AccionesDePagosViewModel real, de punta a
// punta en la app: PantallaPagos dibuja el diálogo, las acciones y los avisos del ViewModel, y sus
// toques van al ViewModel; ReglasDeAcciones, ConfirmarPago, EliminarSolicitud, Salón y Cobros son
// los reales, contra MockWebServer (ReplicaDeCobros), con esperas con plazo (waitUntil). Compose UI
// test sobre Robolectric, a 960 × 600 dp. El estado de "Pagos" lo pone el test (lo que dibuja
// PagosViewModel no es de este change).
// Scenarios:
// - HU-07.c1: tocar "Confirmar pago" abre el diálogo con el comensal, el monto, la propina, el
//   total y el tipo de pago, sin ninguna petición; si la solicitud deja de verse con el diálogo
//   abierto, el diálogo sigue con los mismos datos.
// - HU-07.h4: "Volver", el velo o "Atrás" cierran el diálogo sin ninguna petición, y la solicitud
//   sigue con sus datos y "Confirmar pago" disponible.
// - HU-07.c3: tocar "Eliminar" no abre ningún diálogo, sale un solo DELETE, y el aviso al pie dice
//   "Solicitud de Carla eliminada en la mesa 2."
package com.tabbie.waiter.cobros

import androidx.activity.ComponentDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.click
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
import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.cobros.ReplicaDeCobros.Companion.t12
import com.tabbie.waiter.cobros.ReplicaDeCobros.Companion.t13
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.carla
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.gonzalo
import com.tabbie.waiter.cobros.TextosDePagos.CONFIRMAR
import com.tabbie.waiter.cobros.TextosDePagos.VOLVER
import com.tabbie.waiter.cobros.TextosDePagos.eliminada
import com.tabbie.waiter.cobros.TextosDePagos.titulo
import com.tabbie.waiter.comun.acciones.ReglasDeAcciones
import com.tabbie.waiter.comun.red.ActualizacionDeSalonYCobros
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.ClienteDeAcciones
import com.tabbie.waiter.comun.red.ClienteHttp
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import com.tabbie.waiter.salon.RepositorioDeSalon
import com.tabbie.waiter.sesion.SesionEnMemoria
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h600dp-land-tvdpi")
class PagosConAccionesTest {
    @get:Rule
    val compose = createComposeRule()

    private val nbsp = " "
    private val esperaMs = 5_000L
    private val servidor = MockWebServer()
    private val replica = ReplicaDeCobros()
    private val registro = RegistroEnLista()
    private val sesion = SesionEnMemoria()

    /** El alcance de la app donde corren las acciones (DP-166), en el hilo principal. */
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var estado by mutableStateOf<EstadoPagos>(EstadoPagos.Cargando)

    /** La mesa 1 con la solicitud de Gonzalo y la 2 con la de Carla. */
    private val dosMesas = EstadoPagos.ConMesas(
        listOf(
            MesaDePagos(1, 101, listOf(gonzalo.leida())),
            MesaDePagos(2, 102, listOf(carla.leida()))
        )
    )

    @Before
    fun arrancar() {
        servidor.dispatcher = replica
        servidor.start()
        sesion.guardar(DatosDePrueba.sesion())
        replica.ocuparMesa(1, 101)
        replica.ocuparMesa(2, 102)
        replica.ponerSolicitud(gonzalo)
        replica.ponerSolicitud(carla)
    }

    @After
    fun detener() {
        alcance.cancel()
        servidor.close()
    }

    private fun vista(): AccionesDePagosViewModel {
        val api = ClienteHttp.crearRetrofit(servidor.url("/").toString(), sesion)
            .create(ApiTabbie::class.java)
        val salon = RepositorioDeSalon(api, sesion, registro.registro)
        val cobros = RepositorioDeCobros(api, sesion, registro.registro)
        val cliente = ClienteDeAcciones(
            ActualizacionDeSalonYCobros(salon, cobros, sesion.sesion),
            registro.registro
        )
        val reglas = ReglasDeAcciones(cliente, alcance, sesion.sesion, registro.registro, null)
        return AccionesDePagosViewModel(
            reglas,
            ConfirmarPago(api, cobros, registro.registro),
            EliminarSolicitud(api, registro.registro)
        )
    }

    /** Lo que haría la pantalla conectada: dibuja lo del ViewModel y le pasa los toques. */
    @Composable
    private fun PagosConVista(vista: AccionesDePagosViewModel) {
        val dialogo by vista.dialogo.collectAsState()
        val acciones by vista.acciones.collectAsState()
        val avisos by vista.avisos.collectAsState()
        val avisoAlPie by vista.avisoAlPie.collectAsState()
        PantallaPagos(
            estado = estado,
            alVolverACargar = {},
            alConfirmar = { id -> solicitud(id)?.let(vista::abrirConfirmacion) },
            alEliminar = { id -> solicitud(id)?.let(vista::eliminar) },
            acciones = acciones,
            avisos = avisos,
            avisoAlPie = avisoAlPie,
            dialogo = dialogo,
            alConfirmarEnDialogo = vista::confirmar,
            alVolverDelDialogo = vista::cerrarConfirmacion
        )
    }

    private fun solicitud(id: String): SolicitudDeCobro? =
        (estado as? EstadoPagos.ConMesas)?.mesas?.flatMap { it.solicitudes }?.firstOrNull {
            it.id == id
        }

    private fun mostrar(): AccionesDePagosViewModel {
        estado = dosMesas
        val vista = vista()
        compose.setContent { TabbieTheme { PagosConVista(vista) } }
        compose.waitForIdle()
        return vista
    }

    // ---------- Lo que se mira ----------

    private fun dentroDe(tag: String) = hasAnyAncestor(hasTestTag(tag))

    private fun enElTag(tag: String) = hasTestTag(tag) or dentroDe(tag)

    private fun boton(tag: String) =
        compose.onNode(hasClickAction() and enElTag(tag), useUnmergedTree = true)

    private fun botonDelDialogo(rotulo: String) = compose.onNode(
        hasClickAction() and
            (hasText(rotulo) or hasAnyDescendant(hasText(rotulo))) and
            dentroDe(DIALOGO),
        useUnmergedTree = true
    )

    private fun enElDialogo(texto: String) =
        compose.onNode(hasText(texto) and dentroDe(DIALOGO), useUnmergedTree = true)

    private fun hay(buscado: SemanticsMatcher): Boolean = compose
        .onAllNodes(buscado, useUnmergedTree = true)
        .fetchSemanticsNodes()
        .isNotEmpty()

    private fun noHayDialogo() {
        compose.onAllNodes(hasTestTag(DIALOGO), useUnmergedTree = true).assertCountEquals(0)
    }

    /** El diálogo de Gonzalo, con sus cinco valores. */
    private fun elDialogoDeGonzalo() {
        enElDialogo(titulo(1)).assertIsDisplayed()
        listOf("Gonzalo", "$${nbsp}1.500,00", "$${nbsp}150,00", "$${nbsp}1.650,00", "POS")
            .forEach { enElDialogo(it).assertIsDisplayed() }
    }

    private fun abrirElDialogoDeGonzalo() {
        boton("confirmar-${gonzalo.id}").performClick()
        compose.waitUntil("se abre el diálogo", esperaMs) { hay(hasTestTag(DIALOGO)) }
        elDialogoDeGonzalo()
    }

    /** La solicitud de Gonzalo sigue como estaba, con "Confirmar pago" disponible. */
    private fun gonzaloSigueIgual() {
        listOf("Gonzalo", "$${nbsp}1.500,00", "Propina $${nbsp}150,00", "POS").forEach {
            compose.onNode(
                hasText(it) and dentroDe("solicitud-${gonzalo.id}"),
                useUnmergedTree = true
            ).assertIsDisplayed()
        }
        boton("confirmar-${gonzalo.id}").assertIsDisplayed().assertIsEnabled()
    }

    // ---------- HU-07.c1 ----------

    @Test
    fun `HU-07_c1 · tocar Confirmar pago abre el diálogo con sus datos, sin ninguna petición`() {
        mostrar()
        noHayDialogo()

        abrirElDialogoDeGonzalo()

        enElDialogo(CONFIRMAR).assertIsDisplayed()
        enElDialogo(VOLVER).assertIsDisplayed()
        assertEquals(0, servidor.requestCount)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_c1 · si la solicitud deja de verse con el diálogo abierto, el diálogo sigue con los mismos datos`() {
        mostrar()
        abrirElDialogoDeGonzalo()

        compose.runOnIdle {
            estado = EstadoPagos.ConMesas(
                listOf(MesaDePagos(1, 101, emptyList()), MesaDePagos(2, 102, listOf(carla.leida())))
            )
        }
        compose.waitForIdle()

        elDialogoDeGonzalo()
        assertEquals(0, servidor.requestCount)
    }

    // ---------- HU-07.h4 ----------

    @Test
    fun `HU-07_h4 · Volver cierra el diálogo sin ninguna petición y la solicitud sigue igual`() {
        mostrar()
        abrirElDialogoDeGonzalo()

        botonDelDialogo(VOLVER).performClick()
        compose.waitUntil("se cierra el diálogo", esperaMs) { !hay(hasTestTag(DIALOGO)) }

        noHayDialogo()
        gonzaloSigueIgual()
        assertEquals(0, servidor.requestCount)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h4 · tocar el velo cierra el diálogo sin ninguna petición y la solicitud sigue igual`() {
        mostrar()
        abrirElDialogoDeGonzalo()

        compose.onNodeWithTag(VELO, useUnmergedTree = true).performTouchInput { click(topLeft) }
        compose.waitUntil("se cierra el diálogo", esperaMs) { !hay(hasTestTag(DIALOGO)) }

        noHayDialogo()
        gonzaloSigueIgual()
        assertEquals(0, servidor.requestCount)
    }

    @Test
    fun `HU-07_h4 · Atrás cierra el diálogo sin ninguna petición y la solicitud sigue igual`() {
        mostrar()
        abrirElDialogoDeGonzalo()

        val abierto = ShadowDialog.getLatestDialog() as? ComponentDialog
        checkNotNull(abierto) { "No hay ningún diálogo abierto." }
        compose.runOnUiThread { abierto.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntil("se cierra el diálogo", esperaMs) { !hay(hasTestTag(DIALOGO)) }

        noHayDialogo()
        gonzaloSigueIgual()
        assertEquals(0, servidor.requestCount)
    }

    // ---------- HU-07.c3 ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_c3 · tocar Eliminar no abre ningún diálogo, sale un solo DELETE y el aviso al pie lo dice`() {
        mostrar()

        boton("eliminar-${carla.id}").performClick()
        compose.waitUntil("el aviso al pie dice que se eliminó", esperaMs) {
            hay(
                hasTestTag(AVISO_AL_PIE) and
                    (
                        hasText(eliminada("Carla", 2)) or
                            hasAnyDescendant(hasText(eliminada("Carla", 2)))
                        )
            )
        }

        noHayDialogo()
        assertEquals(1, replica.cuantas(t13(carla.id)))
        assertEquals(0, replica.cuantas(t12(102)))
        assertEquals(0, replica.cuantas(t12(101)))
        assertEquals(false, replica.tieneSolicitud(carla.id))
    }

    private companion object {
        const val DIALOGO = "dialogo"
        const val VELO = "velo"
        const val AVISO_AL_PIE = "aviso-al-pie"
    }
}
