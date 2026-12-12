// Change tk-06-aviso-y-reconexion (TK-06) · El Monitor de conexión (DP-115, DP-116, DP-117, DP-118,
// DP-120), con el tiempo virtual de runTest y el registro real con la hora fija.
// Cubre: WS-c5, el aviso a los 6500 ms de la última respuesta del sondeo (o del arranque) y no a
// los 6499, aunque haya sondeos sin respuesta, anotado una sola vez; WS-c6, la respuesta que
// reinicia la cuenta (6499 → 12999) y la vuelta sin aviso después de un sondeo sin respuesta; WS-c7,
// la respuesta que quita el aviso, lo anota y avisa la vuelta que quita el aviso; dos respuestas
// seguidas, que no avisan ninguna vuelta; y reiniciar(), que no anota ni avisa.
package com.tabbie.waiter.comun.red

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.RegistroEnLista
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MonitorDeConexionTest {
    private val registro = RegistroEnLista()
    private val hora = DatosDePrueba.HORA
    private val mostrado = "$hora aviso de sin conexion mostrado origen=monitor"
    private val quitado = "$hora aviso de sin conexion quitado origen=monitor"
    private val vueltas = mutableListOf<Vuelta>()

    /** Un Monitor con el umbral de la app, que ya vigila; sus vueltas se juntan en [vueltas]. */
    private fun TestScope.vigilando(): MonitorDeConexion {
        val monitor = MonitorDeConexion(registro.registro)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            monitor.vueltas.collect { vueltas.add(it) }
        }
        backgroundScope.launch { monitor.vigilar() }
        runCurrent()
        return monitor
    }

    private fun TestScope.avanzar(milisegundos: Long) {
        advanceTimeBy(milisegundos)
        runCurrent()
    }

    private fun TestScope.responde(monitor: MonitorDeConexion) {
        monitor.huboRespuesta()
        runCurrent()
    }

    private fun TestScope.noResponde(monitor: MonitorDeConexion) {
        monitor.sinRespuesta()
        runCurrent()
    }

    @Test
    fun `WS-c5 · el aviso sale a los 6500 ms de la última respuesta y no a los 6499`() = runTest {
        val monitor = vigilando()
        avanzar(1_000)
        responde(monitor)

        avanzar(6_499)
        assertEquals(Conexion.CON_CONEXION, monitor.estado.value)
        assertEquals(emptyList<String>(), registro.lineas)

        avanzar(1)
        assertEquals(Conexion.SIN_CONEXION, monitor.estado.value)
        assertEquals(listOf(mostrado), registro.lineas)
    }

    @Test
    fun `WS-c5 · cuenta desde la última respuesta aunque haya sondeos sin respuesta después`() =
        runTest {
            val monitor = vigilando()
            avanzar(1_000)
            responde(monitor)
            repeat(6) {
                avanzar(1_000)
                noResponde(monitor)
                assertEquals(Conexion.CON_CONEXION, monitor.estado.value)
            }

            // Van 7000 ms desde el arranque: 6000 desde la respuesta.
            avanzar(499)
            assertEquals(Conexion.CON_CONEXION, monitor.estado.value)
            assertEquals(emptyList<String>(), registro.lineas)

            avanzar(1)
            assertEquals(Conexion.SIN_CONEXION, monitor.estado.value)
            assertEquals(listOf(mostrado), registro.lineas)
        }

    @Test
    fun `WS-c5 · sin respuestas desde que arranca, el aviso sale a los 6500 ms, no a los 6499`() =
        runTest {
            val monitor = vigilando()
            assertEquals(Conexion.CON_CONEXION, monitor.estado.value)

            avanzar(6_499)
            assertEquals(Conexion.CON_CONEXION, monitor.estado.value)
            assertEquals(emptyList<String>(), registro.lineas)

            avanzar(1)
            assertEquals(Conexion.SIN_CONEXION, monitor.estado.value)
            assertEquals(listOf(mostrado), registro.lineas)
        }

    @Test
    fun `WS-c5 · el aviso se anota una sola vez aunque siga sin respuesta`() = runTest {
        val monitor = vigilando()
        avanzar(6_500)
        assertEquals(listOf(mostrado), registro.lineas)

        repeat(30) {
            avanzar(1_000)
            noResponde(monitor)
        }
        avanzar(60_000)

        assertEquals(Conexion.SIN_CONEXION, monitor.estado.value)
        assertEquals(listOf(mostrado), registro.lineas)
        assertEquals(emptyList<Vuelta>(), vueltas)
    }

    @Test
    fun `WS-c6 · una respuesta a los 6499 ms reinicia la cuenta, y el aviso sale a los 12999`() =
        runTest {
            val monitor = vigilando()
            avanzar(6_499)
            responde(monitor)

            avanzar(1)
            assertEquals(Conexion.CON_CONEXION, monitor.estado.value)
            assertEquals(emptyList<String>(), registro.lineas)

            // 12998 ms desde el arranque: 6499 desde la respuesta.
            avanzar(6_498)
            assertEquals(Conexion.CON_CONEXION, monitor.estado.value)
            assertEquals(emptyList<String>(), registro.lineas)

            avanzar(1)
            assertEquals(Conexion.SIN_CONEXION, monitor.estado.value)
            assertEquals(listOf(mostrado), registro.lineas)
        }

    @Test
    fun `WS-c6 · una respuesta después de un sondeo sin respuesta avisa la vuelta sin aviso`() =
        runTest {
            val monitor = vigilando()
            avanzar(1_000)
            responde(monitor)
            avanzar(1_000)
            noResponde(monitor)
            assertEquals(emptyList<Vuelta>(), vueltas)

            avanzar(1_000)
            responde(monitor)

            assertEquals(listOf(Vuelta(quitaElAviso = false)), vueltas)
            assertEquals(Conexion.CON_CONEXION, monitor.estado.value)
            assertEquals(emptyList<String>(), registro.lineas)

            // El sondeo sin respuesta ya quedó atrás: la respuesta siguiente no avisa otra vuelta.
            avanzar(1_000)
            responde(monitor)
            assertEquals(listOf(Vuelta(quitaElAviso = false)), vueltas)
        }

    @Test
    fun `Monitor · dos respuestas seguidas no emiten ninguna vuelta`() = runTest {
        val monitor = vigilando()
        avanzar(1_000)
        responde(monitor)
        avanzar(1_000)
        responde(monitor)

        assertEquals(emptyList<Vuelta>(), vueltas)
        assertEquals(emptyList<String>(), registro.lineas)

        // Control positivo: con un sondeo sin respuesta en el medio, la vuelta sí llega.
        noResponde(monitor)
        responde(monitor)
        assertEquals(listOf(Vuelta(quitaElAviso = false)), vueltas)
    }

    @Test
    fun `WS-c7 · con el aviso, la primera respuesta lo quita, lo anota y avisa la vuelta`() =
        runTest {
            val monitor = vigilando()
            avanzar(6_500)
            noResponde(monitor)
            assertEquals(Conexion.SIN_CONEXION, monitor.estado.value)

            monitor.huboRespuesta()
            // El estado cambia en el momento, sin esperar al vigilante.
            assertEquals(Conexion.CON_CONEXION, monitor.estado.value)
            runCurrent()

            assertEquals(listOf(mostrado, quitado), registro.lineas)
            assertEquals(listOf(Vuelta(quitaElAviso = true)), vueltas)

            // Una segunda respuesta no quita nada otra vez ni avisa otra vuelta.
            avanzar(1_000)
            responde(monitor)
            assertEquals(listOf(mostrado, quitado), registro.lineas)
            assertEquals(listOf(Vuelta(quitaElAviso = true)), vueltas)
        }

    @Test
    fun `Monitor · reiniciar vuelve a con conexión sin anotar ni emitir`() = runTest {
        val monitor = vigilando()
        avanzar(1_000)
        noResponde(monitor)
        avanzar(5_500)
        assertEquals(Conexion.SIN_CONEXION, monitor.estado.value)
        assertEquals(listOf(mostrado), registro.lineas)

        monitor.reiniciar()
        runCurrent()
        assertEquals(Conexion.CON_CONEXION, monitor.estado.value)
        assertEquals(listOf(mostrado), registro.lineas)
        assertEquals(emptyList<Vuelta>(), vueltas)

        // Olvidó el sondeo sin respuesta: la respuesta siguiente no avisa ninguna vuelta.
        responde(monitor)
        assertEquals(emptyList<Vuelta>(), vueltas)
        assertEquals(listOf(mostrado), registro.lineas)
    }
}
