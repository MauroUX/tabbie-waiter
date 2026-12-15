// Change tk-15-confirmar-o-eliminar (TK-15) · AccionesDePagosViewModel (design D1, D4, D5 y D7;
// DP-209): el diálogo de "Confirmar pago", las acciones y los avisos de "Pagos" por requestId.
// ReglasDeAcciones real en backgroundScope, con un ClienteDeAcciones real cuyo Actualizador responde
// cuando el test lo suelta; ConfirmarPago y EliminarSolicitud reales sobre ApiTabbie en MockK (el
// borde con la red) y un RepositorioDeCobros real sobre esa API. T12 y T13 quedan en curso hasta que
// el test los completa. Tiempo virtual de runTest, con Main en el mismo reloj.
// Scenarios:
// - HU-07.c1: abrir la confirmación muestra el diálogo con la solicitud tal como estaba al tocar,
//   sin ninguna petición; si la solicitud deja de verse (evento o T06), el diálogo sigue igual.
// - HU-07.c2: confirmar lanza la acción con la solicitud del diálogo; "Confirmando" mientras está en
//   curso, sin poder cerrarlo; se cierra cuando la acción termina bien. Sin diálogo, confirmar no
//   hace nada.
// - HU-07.h1: si el T12 falla, el diálogo se cierra al pasar a Actualizando, y la solicitud queda en
//   "Actualizando" con confirmar-pago hasta que termina la actualización, con el aviso después.
// - HU-07.h4: cerrar la confirmación la cierra sin ninguna petición.
// - HU-07.h5: sin comensal identificado ("guest", "0", "-1" o ausente), no se abre el diálogo.
// - HU-07.c3: eliminar no abre el diálogo, manda un solo T13 sin revisión, y queda "Eliminando".
// - HU-07.h2 (el bloqueo): con la solicitud tomada por eliminar, no se abre el diálogo.
// Además: las acciones de otras claves (otra funcionalidad) no aparecen en Pagos.
package com.tabbie.waiter.cobros

import androidx.lifecycle.ViewModelStore
import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.carla
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.gonzalo
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.sinComensal
import com.tabbie.waiter.comun.acciones.Accion
import com.tabbie.waiter.comun.acciones.Aviso
import com.tabbie.waiter.comun.acciones.ClaveDeAccion
import com.tabbie.waiter.comun.acciones.EstadoDeAccion
import com.tabbie.waiter.comun.acciones.ReglasDeAcciones
import com.tabbie.waiter.comun.acciones.Revision
import com.tabbie.waiter.comun.acciones.TrasLosEnvios
import com.tabbie.waiter.comun.eventos.EventoDeTabbie
import com.tabbie.waiter.comun.red.AccionTerminada
import com.tabbie.waiter.comun.red.Actualizacion
import com.tabbie.waiter.comun.red.Actualizador
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.ClienteDeAcciones
import com.tabbie.waiter.comun.red.Envios
import com.tabbie.waiter.comun.ui.componentes.TipoDeAviso
import com.tabbie.waiter.salon.MesaActiva
import com.tabbie.waiter.salon.ResultadoMesas
import com.tabbie.waiter.sesion.SesionEnMemoria
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class AccionesDePagosViewModelTest {
    private val registro = RegistroEnLista()
    private val sesionEnMemoria = SesionEnMemoria()
    private val api = mockk<ApiTabbie>()
    private val almacen = ViewModelStore()

    /** Lo que trae cada T06: la réplica de mentira de este test. */
    private var enLaReplica: List<SolicitudDeLaReplica> = emptyList()

    /** El T12 y el T13 quedan en curso hasta que el test los completa. */
    private val t12 = CompletableDeferred<Unit>()
    private val t13 = CompletableDeferred<Unit>()

    private val actualizador = ActualizadorRetenido()

    private lateinit var cobros: RepositorioDeCobros
    private lateinit var reglas: ReglasDeAcciones

    @Before
    fun arrancar() {
        // El viewModelScope usa Main, en el mismo reloj virtual.
        Dispatchers.setMain(UnconfinedTestDispatcher())
        sesionEnMemoria.guardar(DatosDePrueba.sesion())
        coEvery { api.solicitudes() } coAnswers { t06(enLaReplica) }
        coEvery { api.confirmarPago(any(), any()) } coAnswers { t12.await() }
        coEvery { api.eliminarSolicitud(any()) } coAnswers { t13.await() }
    }

    @After
    fun detener() {
        almacen.clear()
        Dispatchers.resetMain()
    }

    /** Un Actualizador que no responde hasta que el test completa [respuesta]. */
    private class ActualizadorRetenido : Actualizador {
        val respuesta = CompletableDeferred<Actualizacion>()

        override suspend fun actualizar(): Actualizacion = respuesta.await()
    }

    private fun t06(solicitudes: List<SolicitudDeLaReplica>): JsonArray =
        Json.parseToJsonElement(solicitudes.joinToString(",", "[", "]") { it.json() }).jsonArray

    /** Lo que encuentra la actualización: las mesas 1 y 2, y [solicitudes]. */
    private fun actualizacion(vararg solicitudes: SolicitudDeLaReplica) = Actualizacion(
        ResultadoMesas.Mesas(listOf(MesaActiva(1, 101), MesaActiva(2, 102))),
        ResultadoDeSolicitudes.Solicitudes(solicitudes.map { it.leida() })
    )

    private fun TestScope.vista(): AccionesDePagosViewModel {
        cobros = RepositorioDeCobros(
            api,
            sesionEnMemoria,
            registro.registro,
            contextoDelTope = EmptyCoroutineContext
        )
        val cliente = ClienteDeAcciones(
            actualizador,
            registro.registro,
            contextoDelTope = EmptyCoroutineContext
        )
        reglas = ReglasDeAcciones(
            cliente,
            backgroundScope,
            sesionEnMemoria.sesion,
            registro.registro,
            null
        )
        val vista = AccionesDePagosViewModel(
            reglas,
            ConfirmarPago(api, cobros, registro.registro),
            EliminarSolicitud(api, registro.registro)
        )
        almacen.put("pagos", vista)
        backgroundScope.launch { vista.dialogo.collect {} }
        backgroundScope.launch { vista.acciones.collect {} }
        backgroundScope.launch { vista.avisos.collect {} }
        backgroundScope.launch { vista.avisoAlPie.collect {} }
        runCurrent()
        return vista
    }

    private fun ningunaPeticion() {
        coVerify(exactly = 0) { api.solicitudes() }
        coVerify(exactly = 0) { api.confirmarPago(any(), any()) }
        coVerify(exactly = 0) { api.eliminarSolicitud(any()) }
    }

    private val sinAcciones = emptyMap<String, AccionEnSolicitud>()
    private val confirmando = AccionEnSolicitud(ConfirmarPago.ACCION, EstadoDeAccion.EnCurso)
    private val actualizandoLaConfirmacion =
        AccionEnSolicitud(ConfirmarPago.ACCION, EstadoDeAccion.Actualizando)
    private val eliminando = AccionEnSolicitud(EliminarSolicitud.ACCION, EstadoDeAccion.EnCurso)

    // ---------- HU-07.c1 ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_c1 · abrir la confirmación muestra el diálogo con la solicitud, sin ninguna petición`() =
        runTest {
            val vista = vista()
            assertNull(vista.dialogo.value)

            vista.abrirConfirmacion(gonzalo.leida())
            runCurrent()

            assertEquals(DialogoDePago(gonzalo.leida(), confirmando = false), vista.dialogo.value)
            assertEquals(sinAcciones, vista.acciones.value)
            ningunaPeticion()
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_c1 · si la solicitud deja de verse por un evento o una T06, el diálogo sigue con los mismos datos`() =
        runTest {
            enLaReplica = listOf(gonzalo)
            val vista = vista()
            cobros.actualizarSolicitudes()
            vista.abrirConfirmacion(gonzalo.leida())
            runCurrent()

            // Un evento la quita de la pantalla.
            cobros.alLlegar(EventoDeTabbie.SolicitudQuitada(gonzalo.id))
            runCurrent()
            assertEquals(emptyList<SolicitudDeCobro>(), cobros.estado.value.solicitudes)
            assertEquals(DialogoDePago(gonzalo.leida(), confirmando = false), vista.dialogo.value)

            // Y una T06 que ya no la trae, tampoco lo cierra.
            enLaReplica = emptyList()
            cobros.actualizarSolicitudes()
            runCurrent()
            assertEquals(DialogoDePago(gonzalo.leida(), confirmando = false), vista.dialogo.value)
            coVerify(exactly = 0) { api.confirmarPago(any(), any()) }
        }

    // ---------- HU-07.h5 ----------

    @Test
    fun `HU-07_h5 · sin comensal identificado no se abre el diálogo ni sale ninguna petición`() =
        runTest {
            val vista = vista()

            listOf("guest", "0", "-1", null).forEachIndexed { indice, userId ->
                vista.abrirConfirmacion(sinComensal("sol-sin-$indice", userId).leida())
                runCurrent()
                assertNull("userId $userId", vista.dialogo.value)
            }

            ningunaPeticion()
            // Control positivo: con userId 12, el mismo llamado sí lo abre.
            vista.abrirConfirmacion(gonzalo.leida())
            assertEquals(DialogoDePago(gonzalo.leida(), confirmando = false), vista.dialogo.value)
        }

    // ---------- HU-07.h4 ----------

    @Test
    fun `HU-07_h4 · cerrar la confirmación la cierra sin ninguna petición`() = runTest {
        val vista = vista()
        vista.abrirConfirmacion(gonzalo.leida())
        runCurrent()

        vista.cerrarConfirmacion()
        runCurrent()

        assertNull(vista.dialogo.value)
        assertEquals(sinAcciones, vista.acciones.value)
        ningunaPeticion()
        // Control positivo: se puede volver a abrir.
        vista.abrirConfirmacion(gonzalo.leida())
        assertEquals(DialogoDePago(gonzalo.leida(), confirmando = false), vista.dialogo.value)
    }

    // ---------- HU-07.c2 ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_c2 · confirmar muestra Confirmando mientras está en curso, no se cierra, y al terminar bien se cierra`() =
        runTest {
            enLaReplica = listOf(gonzalo)
            val vista = vista()
            vista.abrirConfirmacion(gonzalo.leida())

            vista.confirmar()
            runCurrent()

            // La revisión salió y el T12 está en curso, con la solicitud del diálogo.
            coVerify(exactly = 1) { api.solicitudes() }
            coVerify(exactly = 1) {
                api.confirmarPago(101, match { it.paymentRequestId == gonzalo.id })
            }
            assertEquals(DialogoDePago(gonzalo.leida(), confirmando = true), vista.dialogo.value)
            assertEquals(
                mapOf(gonzalo.id to confirmando),
                vista.acciones.value
            )

            // Mientras confirma, ni "Volver", ni el velo, ni "Atrás" lo cierran.
            vista.cerrarConfirmacion()
            runCurrent()
            assertEquals(DialogoDePago(gonzalo.leida(), confirmando = true), vista.dialogo.value)

            // El T12 responde bien: sigue en curso mientras actualiza.
            t12.complete(Unit)
            runCurrent()
            assertEquals(DialogoDePago(gonzalo.leida(), confirmando = true), vista.dialogo.value)

            actualizador.respuesta.complete(actualizacion())
            runCurrent()
            assertNull(vista.dialogo.value)
            assertEquals(sinAcciones, vista.acciones.value)
            assertEquals(emptyMap<String, Aviso.EnTarjeta>(), vista.avisos.value)
            assertNotNull(vista.avisoAlPie.value)
            coVerify(exactly = 1) { api.confirmarPago(any(), any()) }
        }

    @Test
    fun `HU-07_c2 · confirmar sin el diálogo abierto no hace nada`() = runTest {
        enLaReplica = listOf(gonzalo)
        val vista = vista()

        vista.confirmar()
        runCurrent()

        assertNull(vista.dialogo.value)
        assertEquals(sinAcciones, vista.acciones.value)
        ningunaPeticion()
    }

    // ---------- HU-07.h1 ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h1 · si el T12 falla, el diálogo se cierra al pasar a Actualizando y el aviso llega al terminar`() =
        runTest {
            enLaReplica = listOf(gonzalo)
            val vista = vista()
            vista.abrirConfirmacion(gonzalo.leida())
            vista.confirmar()
            runCurrent()
            assertEquals(DialogoDePago(gonzalo.leida(), confirmando = true), vista.dialogo.value)

            t12.completeExceptionally(
                HttpException(Response.error<Any>(500, "{}".toResponseBody()))
            )
            runCurrent()

            assertNull(vista.dialogo.value)
            assertEquals(
                mapOf(gonzalo.id to actualizandoLaConfirmacion),
                vista.acciones.value
            )
            // Un toque en "Confirmar pago" en ese lapso no abre otro diálogo.
            vista.abrirConfirmacion(gonzalo.leida())
            runCurrent()
            assertNull(vista.dialogo.value)

            // La actualización la trae: aviso de error en la solicitud.
            actualizador.respuesta.complete(actualizacion(gonzalo))
            runCurrent()
            assertEquals(sinAcciones, vista.acciones.value)
            assertEquals(setOf(gonzalo.id), vista.avisos.value.keys)
            assertEquals(TipoDeAviso.Error, vista.avisos.value[gonzalo.id]?.tipo)
            assertNull(vista.avisoAlPie.value)
            coVerify(exactly = 1) { api.confirmarPago(any(), any()) }
        }

    // ---------- HU-07.c3 ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_c3 · eliminar no abre el diálogo, manda un solo T13 sin revisión y queda Eliminando`() =
        runTest {
            enLaReplica = listOf(gonzalo, carla)
            val vista = vista()

            vista.eliminar(carla.leida())
            runCurrent()

            assertNull(vista.dialogo.value)
            assertEquals(
                mapOf(carla.id to eliminando),
                vista.acciones.value
            )
            coVerify(exactly = 1) { api.eliminarSolicitud(carla.id) }
            coVerify(exactly = 0) { api.solicitudes() }
            coVerify(exactly = 0) { api.confirmarPago(any(), any()) }

            t13.complete(Unit)
            runCurrent()
            actualizador.respuesta.complete(actualizacion(gonzalo))
            runCurrent()
            assertNull(vista.dialogo.value)
            assertEquals(sinAcciones, vista.acciones.value)
            assertNotNull(vista.avisoAlPie.value)
            coVerify(exactly = 1) { api.eliminarSolicitud(any()) }
        }

    // ---------- HU-07.h2: el bloqueo por solicitud ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h2 · con la solicitud tomada por Eliminar, Confirmar pago no abre el diálogo, y otra solicitud sí`() =
        runTest {
            enLaReplica = listOf(gonzalo, carla)
            val vista = vista()
            vista.eliminar(gonzalo.leida())
            runCurrent()

            vista.abrirConfirmacion(gonzalo.leida())
            runCurrent()
            assertNull(vista.dialogo.value)

            vista.abrirConfirmacion(carla.leida())
            runCurrent()
            assertEquals(DialogoDePago(carla.leida(), confirmando = false), vista.dialogo.value)
            coVerify(exactly = 0) { api.solicitudes() }
            coVerify(exactly = 0) { api.confirmarPago(any(), any()) }
        }

    // ---------- Solo las acciones de las solicitudes ----------

    /** Una acción de otra funcionalidad, que queda en curso para siempre. */
    private class AccionAjena(objetivo: String) : Accion<Unit, Unit> {
        override val clave = ClaveDeAccion("mandar-a-cocina", objetivo)

        override suspend fun revisar(): Revision<Unit> = awaitCancellation()

        override suspend fun enviar(envios: Envios, datos: Unit) = Unit

        override fun trasLosEnvios(envio: Unit): TrasLosEnvios = TrasLosEnvios.SigueEnCurso

        override fun desenlace(datos: Unit, terminada: AccionTerminada<Unit>): Aviso? = null
    }

    @Test
    fun `Acciones de Pagos · las de otras claves no aparecen en las solicitudes`() = runTest {
        enLaReplica = listOf(carla)
        val vista = vista()
        reglas.lanzar(AccionAjena(carla.id))
        runCurrent()
        assertEquals(sinAcciones, vista.acciones.value)

        vista.eliminar(carla.leida())
        runCurrent()

        assertEquals(
            mapOf(carla.id to eliminando),
            vista.acciones.value
        )
        assertEquals(
            mapOf(
                ClaveDeAccion("mandar-a-cocina", carla.id) to EstadoDeAccion.EnCurso,
                claveDeSolicitud(carla.id) to EstadoDeAccion.EnCurso
            ),
            reglas.estados.value
        )
    }
}
