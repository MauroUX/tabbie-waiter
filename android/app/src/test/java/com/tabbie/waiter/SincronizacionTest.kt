// Change tk-05-eventos-y-consulta-periodica (TK-05) · La sesión arranca y frena los eventos y las
// consultas (DP-109), con los repositorios y la conexión de eventos en MockK.
// Cubre: sin sesión no arranca nada; con sesión vacía y arranca; al irse o cambiar la sesión corta
// todo y vacía; cada evento va a los dos repositorios; y si la conexión de eventos termina, las
// consultas siguen (DP-111).
// Change tk-06-aviso-y-reconexion (TK-06): la conexión de eventos se mantiene abierta con
// Eventos.mantenerAbierta() (DP-119), que reemplaza a escuchar() en el armado y en los verify, y
// Sincronizacion recibe el Monitor de conexión (DP-123), también de MockK. Lo que afirma cada test
// de TK-05 no cambia.
// Cubre además: con sesión vigila la conexión, y al cambiar o irse la sesión reinicia el Monitor
// (design D7); la vuelta que quita el aviso reconecta Cobros una vez (WS-c7, DP-118); y una vuelta
// sin aviso no lo reconecta.
package com.tabbie.waiter

import com.tabbie.waiter.cobros.RepositorioDeCobros
import com.tabbie.waiter.comun.eventos.EventoDeTabbie
import com.tabbie.waiter.comun.eventos.Eventos
import com.tabbie.waiter.comun.red.Conexion
import com.tabbie.waiter.comun.red.MonitorDeConexion
import com.tabbie.waiter.comun.red.Vuelta
import com.tabbie.waiter.salon.EstadoSalon
import com.tabbie.waiter.salon.RepositorioDeSalon
import com.tabbie.waiter.sesion.SesionActiva
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SincronizacionTest {
    private val sesion = DatosDePrueba.sesion()
    private val otraSesion = SesionActiva(
        jwt = DatosDePrueba.jwt(exp = DatosDePrueba.VENCE),
        vence = DatosDePrueba.VENCE,
        restaurantId = "5a1a0000-0000-4000-8000-0000000000dd",
        rol = "waiter"
    )
    private val sesiones = MutableStateFlow<SesionActiva?>(null)
    private val mesas = MutableStateFlow<EstadoSalon>(EstadoSalon.Cargando)
    private val recibidos = Channel<EventoDeTabbie>(Channel.UNLIMITED)
    private val vueltas = MutableSharedFlow<Vuelta>(extraBufferCapacity = 8)

    private val eventos = mockk<Eventos>()
    private val salon = mockk<RepositorioDeSalon>()
    private val cobros = mockk<RepositorioDeCobros>()
    private val monitor = mockk<MonitorDeConexion>()

    /** Lo que le pasó a cada pieza, en orden. */
    private val pasosDeSalon = mutableListOf<String>()
    private val pasosDeCobros = mutableListOf<String>()
    private val pasosDeEventos = mutableListOf<String>()
    private val pasosDelMonitor = mutableListOf<String>()

    @Before
    fun preparar() {
        every { salon.estado } returns mesas
        every { salon.vaciar() } answers { pasosDeSalon.add("vacía") }
        every { salon.alLlegar(any()) } returns Unit
        coEvery { salon.mantenerAlDia() } coAnswers { hastaQueLoCorten(pasosDeSalon) }
        every { cobros.vaciar() } answers { pasosDeCobros.add("vacía") }
        every { cobros.alLlegar(any()) } returns Unit
        every { cobros.reconectar() } returns Unit
        coEvery { cobros.mantenerAlDia(any()) } coAnswers { hastaQueLoCorten(pasosDeCobros) }
        every { eventos.mantenerAbierta(any()) } answers {
            flow {
                pasosDeEventos.add("arranca")
                try {
                    emitAll(recibidos.receiveAsFlow())
                } finally {
                    pasosDeEventos.add("corta")
                }
            }
        }
        every { monitor.estado } returns MutableStateFlow(Conexion.CON_CONEXION)
        every { monitor.vueltas } returns vueltas
        every { monitor.reiniciar() } answers { pasosDelMonitor.add("reinicia") }
        coEvery { monitor.vigilar() } coAnswers { hastaQueLoCorten(pasosDelMonitor) }
    }

    private suspend fun hastaQueLoCorten(pasos: MutableList<String>): Nothing {
        pasos.add("arranca")
        try {
            awaitCancellation()
        } finally {
            pasos.add("corta")
        }
    }

    private fun TestScope.correr() {
        val sincronizacion = Sincronizacion(sesiones, eventos, salon, cobros, monitor)
        backgroundScope.launch { sincronizacion.correr() }
        runCurrent()
    }

    private fun TestScope.cambiarSesion(sesion: SesionActiva?) {
        pasosDeSalon.clear()
        pasosDeCobros.clear()
        pasosDeEventos.clear()
        pasosDelMonitor.clear()
        sesiones.value = sesion
        runCurrent()
    }

    @Test
    fun `Sincronización · sin sesión no arranca nada, y arranca cuando la hay`() = runTest {
        correr()

        assertEquals(0, pasosDeSalon.count { it == "arranca" })
        assertEquals(0, pasosDeCobros.count { it == "arranca" })
        assertEquals(emptyList<String>(), pasosDeEventos)

        cambiarSesion(sesion)

        assertEquals(listOf("vacía", "arranca"), pasosDeSalon.distinct())
        assertEquals(listOf("vacía", "arranca"), pasosDeCobros.distinct())
        assertEquals(listOf("arranca"), pasosDeEventos)
        assertEquals(1, pasosDeSalon.count { it == "arranca" })
        assertEquals(1, pasosDeCobros.count { it == "arranca" })
    }

    @Test
    fun `Sincronización · con sesión escucha los eventos y le da las mesas del salón a cobros`() =
        runTest {
            sesiones.value = sesion

            correr()

            coVerify(exactly = 1) { salon.mantenerAlDia() }
            coVerify(exactly = 1) { cobros.mantenerAlDia(refEq(mesas)) }
            verify(exactly = 1) { eventos.mantenerAbierta(sesion) }
            assertEquals(listOf("arranca"), pasosDeEventos)
        }

    @Test
    fun `Sincronización · al irse la sesión corta todo y después vacía`() = runTest {
        sesiones.value = sesion
        correr()

        cambiarSesion(null)

        assertEquals(listOf("corta", "vacía"), pasosDeSalon.distinct())
        assertEquals(listOf("corta", "vacía"), pasosDeCobros.distinct())
        assertEquals(listOf("corta"), pasosDeEventos)
    }

    @Test
    fun `Sincronización · al cambiar la sesión corta la anterior, vacía y arranca la nueva`() =
        runTest {
            sesiones.value = sesion
            correr()

            cambiarSesion(otraSesion)

            assertEquals(listOf("corta", "vacía", "arranca"), pasosDeSalon.distinct())
            assertEquals(listOf("corta", "vacía", "arranca"), pasosDeCobros.distinct())
            assertEquals(listOf("corta", "arranca"), pasosDeEventos)
            verify(exactly = 1) { eventos.mantenerAbierta(otraSesion) }
        }

    @Test
    fun `Sincronización · cada evento va a los dos repositorios, una vez`() = runTest {
        sesiones.value = sesion
        correr()
        val deTabbie = listOf(
            EventoDeTabbie.PedidoConfirmado(601, 1, 11),
            EventoDeTabbie.PedidoIlegible,
            EventoDeTabbie.SolicitudQuitada("sol-1"),
            EventoDeTabbie.SolicitudIlegible
        )

        deTabbie.forEach { recibidos.trySend(it) }
        runCurrent()

        deTabbie.forEach { evento ->
            verify(exactly = 1) { salon.alLlegar(evento) }
            verify(exactly = 1) { cobros.alLlegar(evento) }
        }
    }

    @Test
    fun `Sincronización · si la conexión de eventos termina, las consultas siguen`() = runTest {
        every { eventos.mantenerAbierta(any()) } returns emptyFlow()
        sesiones.value = sesion

        correr()

        verify(exactly = 1) { eventos.mantenerAbierta(sesion) }
        assertEquals("arranca", pasosDeSalon.last())
        assertEquals("arranca", pasosDeCobros.last())

        // Y la sesión las sigue frenando.
        cambiarSesion(null)
        assertEquals(listOf("corta", "vacía"), pasosDeSalon.distinct())
        assertEquals(listOf("corta", "vacía"), pasosDeCobros.distinct())
    }

    // ---------- El Monitor de conexión (TK-06) ----------

    @Test
    fun `Sincronización · con sesión vigila la conexión y al cambiar o irse reinicia el Monitor`() =
        runTest {
            correr()
            // Sin sesión lo reinicia, pero no lo pone a vigilar.
            assertEquals(listOf("reinicia"), pasosDelMonitor)

            cambiarSesion(sesion)
            assertEquals(listOf("reinicia", "arranca"), pasosDelMonitor)

            cambiarSesion(otraSesion)
            assertEquals(listOf("corta", "reinicia", "arranca"), pasosDelMonitor)

            cambiarSesion(null)
            assertEquals(listOf("corta", "reinicia"), pasosDelMonitor)
            coVerify(exactly = 2) { monitor.vigilar() }
        }

    @Test
    fun `WS-c7 · la vuelta que quita el aviso reconecta Cobros una vez`() = runTest {
        sesiones.value = sesion
        correr()
        verify(exactly = 0) { cobros.reconectar() }

        vueltas.tryEmit(Vuelta(quitaElAviso = true))
        runCurrent()

        verify(exactly = 1) { cobros.reconectar() }
    }

    @Test
    fun `Sincronización · una vuelta sin aviso no reconecta Cobros`() = runTest {
        sesiones.value = sesion
        correr()

        vueltas.tryEmit(Vuelta(quitaElAviso = false))
        runCurrent()
        verify(exactly = 0) { cobros.reconectar() }

        // Control positivo: la que quita el aviso, por el mismo camino, sí lo reconecta.
        vueltas.tryEmit(Vuelta(quitaElAviso = true))
        runCurrent()
        verify(exactly = 1) { cobros.reconectar() }
    }
}
