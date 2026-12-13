// Change tk-11-inicio-de-sesion (TK-11) · Revisión adversarial del PR #33, hallazgos 1 y 2: la
// tablet nunca queda con sesión de Firebase y sin sesión de la app (design D3 y D4, DP-179).
// Con la API real de ClienteHttp contra MockWebServer (una por test), Firebase con MockK, el
// almacén falso (AlmacenDeSesionFalso), un Clock fijo y un registro real.
// Cubre: Firebase responde SinConexion (el SDK pudo haber iniciado sesión y fallar al pedir el ID
// token) y Fallida: en los dos se cierra Firebase; el canje que se cancela mientras espera la
// respuesta (MockWebServer la retiene con SocketEffect.Stall): se cierra Firebase, no se guarda y
// la memoria nunca pasa por ConSesion; y HU-01.h3 sin sesión guardada: se cierra Firebase sin
// anotar nada. El lado de la sesión vigente, que no cierra Firebase, ya lo prueba
// RecuperacionDeLaSesionTest.
package com.tabbie.waiter.sesion

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.comun.almacenamiento.LecturaDeSesion
import com.tabbie.waiter.comun.diagnostico.RegistroEnLogcat
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.ClienteHttp
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CierreDeFirebaseTest {
    private val ahora: Instant = Instant.parse("2026-12-13T12:00:00Z")
    private val reloj: Clock = Clock.fixed(ahora, ZoneOffset.UTC)

    private val servidor = MockWebServer()
    private val firebase = mockk<AutenticacionFirebase>()
    private val sesionEnMemoria = SesionEnMemoria()
    private val almacen = AlmacenDeSesionFalso(sesionEnMemoria = sesionEnMemoria)
    private val lineas: MutableList<String> = CopyOnWriteArrayList()
    private val registro = RegistroEnLogcat(reloj) { lineas.add(it) }

    private val email = DatosDePrueba.EMAIL_MOZO
    private val contrasena = DatosDePrueba.CONTRASENA_SINTETICA
    private val idToken = DatosDePrueba.ID_TOKEN_SINTETICO

    @Before
    fun arrancar() {
        servidor.start()
        every { firebase.cerrarSesion() } just runs
    }

    @After
    fun detener() {
        servidor.close()
    }

    private fun apiDelServidor(): ApiTabbie = ClienteHttp
        .crearRetrofit(servidor.url("/").toString(), sesionEnMemoria)
        .create(ApiTabbie::class.java)

    private fun repositorio() =
        RepositorioDeSesion(apiDelServidor(), firebase, sesionEnMemoria, almacen, reloj, registro)

    /** Al iniciar sesión, la app ya decidió que no hay sesión guardada. */
    private fun sinSesionGuardada() {
        sesionEnMemoria.quitar()
    }

    private fun firebaseResponde(resultado: ResultadoFirebase) {
        coEvery { firebase.iniciarSesion(email, contrasena) } returns resultado
    }

    private fun firebaseSeCerroUnaVez() {
        verify(exactly = 1) { firebase.cerrarSesion() }
    }

    private fun nadaGuardado() {
        assertEquals(
            "Se guardó una sesión en el almacén",
            emptyList<SesionActiva>(),
            almacen.guardadas
        )
    }

    private fun memoriaSinSesion() {
        assertEquals(EstadoDeSesion.SinSesion, sesionEnMemoria.estado.value)
        assertNull(sesionEnMemoria.sesion.value)
        assertNull(sesionEnMemoria.jwtActual())
    }

    // ---------- DP-179: los fallos de Firebase también lo cierran ----------

    @Test
    fun `DP-179 · Firebase sin conexión después de iniciar · SinConexion y cierra Firebase`() =
        runTest {
            sinSesionGuardada()
            firebaseResponde(ResultadoFirebase.SinConexion)

            val resultado = repositorio().iniciarSesion(email, contrasena)

            assertEquals(ResultadoInicioDeSesion.SinConexion, resultado)
            firebaseSeCerroUnaVez()
            assertEquals("Se pidió el canje", 0, servidor.requestCount)
            nadaGuardado()
            memoriaSinSesion()
            coVerify(exactly = 1) { firebase.iniciarSesion(email, contrasena) }
        }

    @Test
    fun `DP-179 · Firebase falla sin excepción conocida · Fallida y cierra Firebase`() = runTest {
        sinSesionGuardada()
        firebaseResponde(ResultadoFirebase.Fallida)

        val resultado = repositorio().iniciarSesion(email, contrasena)

        assertEquals(ResultadoInicioDeSesion.Fallida, resultado)
        firebaseSeCerroUnaVez()
        nadaGuardado()
        assertEquals("Se pidió el canje", 0, servidor.requestCount)
    }

    // ---------- DP-179: el canje cancelado mientras espera ----------

    @Test
    fun `DP-179 · el canje se cancela mientras espera · cierra Firebase y no guarda`() = runTest {
        sinSesionGuardada()
        firebaseResponde(ResultadoFirebase.IdToken(idToken))
        // La réplica recibe el canje y no contesta nunca.
        servidor.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.Stall).build())
        val estados: MutableList<EstadoDeSesion> = CopyOnWriteArrayList()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            sesionEnMemoria.estado.collect { estados.add(it) }
        }
        val repositorio = repositorio()

        val intento = launch { repositorio.iniciarSesion(email, contrasena) }
        runCurrent()
        val canje = checkNotNull(servidor.takeRequest(5, TimeUnit.SECONDS)) {
            "El canje no llegó a la réplica"
        }
        // Control positivo: lo que quedó esperando es el canje.
        assertEquals("/auth/login", canje.url.encodedPath)
        intento.cancelAndJoin()

        assertTrue("El intento no terminó cancelado", intento.isCancelled)
        firebaseSeCerroUnaVez()
        nadaGuardado()
        assertTrue(
            "La memoria pasó por ConSesion: $estados",
            estados.none { it is EstadoDeSesion.ConSesion }
        )
        memoriaSinSesion()
        assertEquals("El canje se repitió", 1, servidor.requestCount)
    }

    // ---------- HU-01.h3: sin sesión guardada ----------

    @Test
    fun `HU-01_h3 · sin sesión guardada cierra Firebase sin anotar nada`() = runTest {
        almacen.lectura = LecturaDeSesion.Vacia

        repositorio().recuperar()

        memoriaSinSesion()
        firebaseSeCerroUnaVez()
        assertEquals(emptyList<String>(), lineas)
        // Control positivo: el almacén se leyó.
        assertEquals(1, almacen.lecturas)
    }
}
