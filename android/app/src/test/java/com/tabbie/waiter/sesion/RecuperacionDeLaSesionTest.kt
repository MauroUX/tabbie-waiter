// Change tk-11-inicio-de-sesion (TK-11) · Sesión al abrir la app: recuperar() y descartar()
// (design D3, DP-177, DP-178, DP-182), con el almacén falso (AlmacenDeSesionFalso), Firebase con
// MockK, un Clock fijo en 2026-12-13T12:00:00Z, un registro real y el tiempo virtual de runTest.
// La API es un MockK sin respuestas: recuperar y descartar no hacen peticiones.
// Cubre el scenario HU-01.h3 (la sesión guardada vigente vuelve a memoria y se anota sin el JWT)
// y sus bordes: el exp a un segundo después de la hora (ConSesion) frente al exp igual a la hora
// (vencida: se borra, se cierra Firebase y SinSesion); la sesión ilegible; la vacía; el estado
// Leyendo mientras el almacén no contesta; la lectura que no pisa un estado ya decidido; y
// descartar(), solo, después de recuperar() y durante una lectura que todavía no contestó.
package com.tabbie.waiter.sesion

import app.cash.turbine.test
import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.comun.almacenamiento.LecturaDeSesion
import com.tabbie.waiter.comun.diagnostico.RegistroEnLogcat
import com.tabbie.waiter.comun.red.ApiTabbie
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecuperacionDeLaSesionTest {
    private val ahora: Instant = Instant.parse("2026-12-13T12:00:00Z")
    private val reloj: Clock = Clock.fixed(ahora, ZoneOffset.UTC)
    private val restaurante = DatosDePrueba.RESTAURANTE_1

    private val firebase = mockk<AutenticacionFirebase>()
    private val api = mockk<ApiTabbie>()
    private val sesionEnMemoria = SesionEnMemoria()
    private val almacen = AlmacenDeSesionFalso()
    private val lineas: MutableList<String> = CopyOnWriteArrayList()
    private val registro = RegistroEnLogcat(reloj) { lineas.add(it) }

    @Before
    fun preparar() {
        every { firebase.cerrarSesion() } just runs
    }

    private fun repositorio() =
        RepositorioDeSesion(api, firebase, sesionEnMemoria, almacen, reloj, registro)

    private fun sesionQueVence(vence: Instant) = SesionActiva(
        jwt = DatosDePrueba.jwt(exp = vence),
        vence = vence,
        restaurantId = restaurante,
        rol = "waiter"
    )

    private fun guardada(sesion: SesionActiva) = LecturaDeSesion.Guardada(sesion)

    private fun lineasCon(texto: String): List<String> = lineas.filter { it.contains(texto) }

    private fun partesDelJwt(jwt: String): List<String> = listOf(jwt) + jwt.split('.')

    /** Quedó sin sesión: SinSesion, nada en memoria. */
    private fun quedoSinSesion() {
        assertEquals(EstadoDeSesion.SinSesion, sesionEnMemoria.estado.value)
        assertNull(sesionEnMemoria.sesion.value)
        assertNull(sesionEnMemoria.jwtActual())
    }

    // ---------- HU-01.h3 ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-01_h3 · una sesión guardada vigente vuelve a memoria y se anota sesion recuperada sin el JWT`() =
        runTest {
            val vence = Instant.parse("2026-12-13T20:00:00Z")
            val sesion = sesionQueVence(vence)
            almacen.lectura = guardada(sesion)

            repositorio().recuperar()

            assertEquals(EstadoDeSesion.ConSesion(sesion), sesionEnMemoria.estado.value)
            assertEquals(sesion, sesionEnMemoria.sesion.value)
            assertEquals(sesion.jwt, sesionEnMemoria.jwtActual())
            val recuperadas = lineasCon(" sesion recuperada origen=sesion-guardada")
            assertEquals("Se esperaba una línea de sesion recuperada", 1, recuperadas.size)
            val linea = recuperadas.single()
            assertTrue(linea.startsWith("2026-12-13T12:00:00Z "))
            assertTrue(linea.contains(" rol=waiter"))
            assertTrue(linea.contains(" restaurante=$restaurante"))
            assertTrue(linea.contains(" vence=2026-12-13T20:00:00Z"))
            partesDelJwt(sesion.jwt).forEachIndexed { indice, parte ->
                assertFalse("La línea tiene la parte $indice del JWT", linea.contains(parte))
            }
            // Una sesión vigente no se descarta.
            assertEquals(0, almacen.borrados)
            verify(exactly = 0) { firebase.cerrarSesion() }
        }

    @Test
    fun `HU-01_h3 · borde del exp · un segundo después de la hora se recupera`() = runTest {
        val sesion = sesionQueVence(ahora.plusSeconds(1))
        almacen.lectura = guardada(sesion)

        repositorio().recuperar()

        assertEquals(EstadoDeSesion.ConSesion(sesion), sesionEnMemoria.estado.value)
        assertEquals(1, lineasCon(" sesion recuperada ").size)
        assertTrue(lineasCon(" sesion vencida").isEmpty())
        assertEquals(0, almacen.borrados)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-01_h3 · borde del exp · igual a la hora está vencida, se borra, se cierra Firebase y SinSesion`() =
        runTest {
            almacen.lectura = guardada(sesionQueVence(ahora))

            repositorio().recuperar()

            quedoSinSesion()
            assertEquals(1, almacen.borrados)
            verify(exactly = 1) { firebase.cerrarSesion() }
            assertEquals(1, lineasCon(" sesion vencida").size)
            assertTrue(lineasCon(" sesion recuperada ").isEmpty())
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-01_h3 · una sesión guardada ilegible se borra, se cierra Firebase y queda SinSesion`() =
        runTest {
            almacen.lectura = LecturaDeSesion.Ilegible

            repositorio().recuperar()

            quedoSinSesion()
            assertEquals(1, almacen.borrados)
            verify(exactly = 1) { firebase.cerrarSesion() }
            assertEquals(1, lineasCon(" sesion guardada ilegible").size)
            assertTrue(lineasCon(" sesion recuperada ").isEmpty())
        }

    @Test
    fun `HU-01_h3 · sin sesión guardada queda SinSesion sin anotar nada`() = runTest {
        almacen.lectura = LecturaDeSesion.Vacia

        repositorio().recuperar()

        quedoSinSesion()
        // Control positivo: el almacén se leyó.
        assertEquals(1, almacen.lecturas)
        assertEquals(emptyList<String>(), lineas)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-01_h3 · mientras el almacén no contesta el estado es Leyendo, y después pasa a ConSesion`() =
        runTest {
            val sesion = sesionQueVence(Instant.parse("2026-12-13T20:00:00Z"))
            val pendiente = CompletableDeferred<LecturaDeSesion>()
            almacen.lecturaPendiente = pendiente
            val repositorio = repositorio()

            sesionEnMemoria.estado.test {
                assertEquals(EstadoDeSesion.Leyendo, awaitItem())
                launch { repositorio.recuperar() }
                runCurrent()

                assertEquals(1, almacen.lecturas)
                assertEquals(EstadoDeSesion.Leyendo, sesionEnMemoria.estado.value)
                assertNull(sesionEnMemoria.sesion.value)
                expectNoEvents()

                pendiente.complete(guardada(sesion))
                assertEquals(EstadoDeSesion.ConSesion(sesion), awaitItem())
            }
        }

    @Test
    fun `Sesión · recuperar no pisa un estado ya decidido · SinSesion`() = runTest {
        sesionEnMemoria.quitar()
        almacen.lectura = guardada(sesionQueVence(Instant.parse("2026-12-13T20:00:00Z")))

        repositorio().recuperar()

        quedoSinSesion()
        assertTrue(lineasCon(" sesion recuperada ").isEmpty())
    }

    @Test
    fun `Sesión · recuperar no pisa un estado ya decidido · ConSesion`() = runTest {
        val iniciada = sesionQueVence(Instant.parse("2026-12-13T20:00:00Z"))
        sesionEnMemoria.guardar(iniciada)
        almacen.lectura = guardada(sesionQueVence(Instant.parse("2026-12-13T21:00:00Z")))

        repositorio().recuperar()

        assertEquals(EstadoDeSesion.ConSesion(iniciada), sesionEnMemoria.estado.value)
        assertTrue(lineasCon(" sesion recuperada ").isEmpty())
    }

    // ---------- descartar() ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Sesión · descartar borra la sesión guardada, cierra Firebase, deja SinSesion y anota sesion descartada`() =
        runTest {
            sesionEnMemoria.guardar(sesionQueVence(Instant.parse("2026-12-13T20:00:00Z")))

            repositorio().descartar()

            quedoSinSesion()
            assertEquals(1, almacen.borrados)
            verify(exactly = 1) { firebase.cerrarSesion() }
            assertEquals(1, lineasCon(" sesion descartada").size)
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Sesión · descartar y después recuperar con una sesión vigente en el almacén deja SinSesion`() =
        runTest {
            almacen.lectura = guardada(sesionQueVence(Instant.parse("2026-12-13T20:00:00Z")))
            // El falso sigue devolviendo la sesión aunque se borre: la lectura no tiene que aplicarla.
            almacen.borrarVacia = false
            val repositorio = repositorio()

            repositorio.descartar()
            repositorio.recuperar()

            quedoSinSesion()
            assertEquals(1, almacen.borrados)
            assertTrue(lineasCon(" sesion recuperada ").isEmpty())
            // Control positivo: el descarte pasó.
            assertEquals(1, lineasCon(" sesion descartada").size)
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Sesión · descartar durante una lectura que no contestó deja SinSesion cuando la lectura termina`() =
        runTest {
            val pendiente = CompletableDeferred<LecturaDeSesion>()
            almacen.lecturaPendiente = pendiente
            almacen.borrarVacia = false
            val repositorio = repositorio()

            launch { repositorio.recuperar() }
            runCurrent()
            assertEquals(1, almacen.lecturas)
            launch { repositorio.descartar() }
            runCurrent()
            pendiente.complete(guardada(sesionQueVence(Instant.parse("2026-12-13T20:00:00Z"))))
            advanceUntilIdle()

            quedoSinSesion()
            assertEquals(1, almacen.borrados)
            verify(exactly = 1) { firebase.cerrarSesion() }
            assertEquals(1, lineasCon(" sesion descartada").size)
        }
}
