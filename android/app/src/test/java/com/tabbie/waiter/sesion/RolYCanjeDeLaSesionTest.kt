// Change tk-11-inicio-de-sesion (TK-11) · Sesión al iniciar sesión: el rol, la sesión
// guardada y los fallos sin rastros (design D3 y D4). Con la API real de ClienteHttp contra
// MockWebServer (una por test), Firebase con MockK, el almacén falso (AlmacenDeSesionFalso),
// un Clock fijo y un registro real.
// Cubre los scenarios HU-01.c1 (Sesión: guarda y después pone en memoria), HU-01.c2 (el rol
// que no es waiter: cierra Firebase, no guarda y la memoria nunca pasa por ConSesion, con
// Turbine), HU-01.h1 (Firebase rechaza y el canje responde 401), HU-01.h2 (Firebase sin
// conexión y el canje cortado, contando las peticiones) y HU-01.h5 (el rechazo no llama al
// almacén y sí cierra Firebase).
// Bordes: el rol "waiter" entra (HU-01.c1) frente a "user" (HU-01.c2) y "Waiter"; el guardado
// que funciona (HU-01.c1) frente al que lanza IOException (el mozo entra igual). Y cada fallo
// del canje (5xx, HTTP sin cifrar, respuesta ilegible, JWT sin exp, error inesperado) cierra
// Firebase y no guarda nada. Ninguna petición se repite: se cuentan las de MockWebServer.
package com.tabbie.waiter.sesion

import app.cash.turbine.test
import com.tabbie.waiter.DatosDePrueba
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
import java.io.IOException
import java.net.UnknownServiceException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RolYCanjeDeLaSesionTest {
    private val ahora: Instant = Instant.parse("2026-12-13T12:00:00Z")
    private val reloj: Clock = Clock.fixed(ahora, ZoneOffset.UTC)

    /** El JWT vence ocho horas después de la hora de referencia. */
    private val vence: Instant = Instant.parse("2026-12-13T20:00:00Z")
    private val restaurante = DatosDePrueba.RESTAURANTE_1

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
        // Al iniciar sesión, la app ya decidió que no hay sesión guardada.
        sesionEnMemoria.quitar()
    }

    @After
    fun detener() {
        servidor.close()
    }

    private fun apiDelServidor(): ApiTabbie = ClienteHttp
        .crearRetrofit(servidor.url("/").toString(), sesionEnMemoria)
        .create(ApiTabbie::class.java)

    private fun repositorio(api: ApiTabbie = apiDelServidor()) =
        RepositorioDeSesion(api, firebase, sesionEnMemoria, almacen, reloj, registro)

    private fun firebaseResponde(resultado: ResultadoFirebase) {
        coEvery { firebase.iniciarSesion(email, contrasena) } returns resultado
    }

    private fun firebaseDaElIdToken() = firebaseResponde(ResultadoFirebase.IdToken(idToken))

    private fun respuesta(codigo: Int, cuerpo: String): MockResponse = MockResponse.Builder()
        .code(codigo)
        .addHeader("Content-Type", "application/json")
        .body(cuerpo)
        .build()

    private fun canjeCon(rol: String, jwt: String = DatosDePrueba.jwt(exp = vence, rol = rol)) {
        servidor.enqueue(respuesta(201, DatosDePrueba.respuestaDeCanje(jwt, restaurante, rol)))
    }

    private fun corte(): MockResponse =
        MockResponse.Builder().onResponseStart(SocketEffect.CloseSocket()).build()

    private fun sesionDelMozo(jwt: String) =
        SesionActiva(jwt = jwt, vence = vence, restaurantId = restaurante, rol = "waiter")

    private fun lineasCon(texto: String): List<String> = lineas.filter { it.contains(texto) }

    /** Nada quedó de la sesión: ni en el almacén, ni en memoria. */
    private fun noQuedoNada() {
        assertEquals(
            "Se guardó una sesión en el almacén",
            emptyList<SesionActiva>(),
            almacen.guardadas
        )
        assertEquals(EstadoDeSesion.SinSesion, sesionEnMemoria.estado.value)
        assertNull(sesionEnMemoria.sesion.value)
        assertNull(sesionEnMemoria.jwtActual())
        assertTrue("Se anotó una sesión iniciada", lineasCon(" sesion iniciada ").isEmpty())
    }

    private fun firebaseSeCerroUnaVez() {
        verify(exactly = 1) { firebase.cerrarSesion() }
    }

    private fun firebaseSeLlamoUnaVez() {
        coVerify(exactly = 1) { firebase.iniciarSesion(email, contrasena) }
    }

    // ---------- HU-01.c1 y el borde del rol: "waiter" entra ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-01_c1 · con el rol waiter guarda la sesión, después la pone en memoria y anota sesion iniciada`() =
        runTest {
            firebaseDaElIdToken()
            val jwt = DatosDePrueba.jwt(exp = vence)
            canjeCon("waiter", jwt)
            val esperada = sesionDelMozo(jwt)

            val resultado = repositorio().iniciarSesion(email, contrasena)

            assertEquals(ResultadoInicioDeSesion.Iniciada, resultado)
            assertEquals(listOf(esperada), almacen.guardadas)
            // Primero el almacén: cuando se guardó, la memoria todavía no tenía la sesión.
            assertEquals(listOf(EstadoDeSesion.SinSesion), almacen.estadoAlGuardar)
            assertEquals(EstadoDeSesion.ConSesion(esperada), sesionEnMemoria.estado.value)
            assertEquals(esperada, sesionEnMemoria.sesion.value)
            assertEquals(jwt, sesionEnMemoria.jwtActual())
            assertEquals(
                listOf(
                    "2026-12-13T12:00:00Z sesion iniciada origen=inicio-de-sesion rol=waiter " +
                        "restaurante=$restaurante vence=2026-12-13T20:00:00Z"
                ),
                lineas
            )
            firebaseSeLlamoUnaVez()
            assertEquals(1, servidor.requestCount)
        }

    // ---------- HU-01.c2 y HU-01.h5: el rol que no es waiter ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-01_c2 · con el rol user cierra Firebase, no guarda nada y la memoria nunca pasa por ConSesion`() =
        runTest {
            firebaseDaElIdToken()
            val jwt = DatosDePrueba.jwt(exp = vence, rol = "user")
            canjeCon("user", jwt)

            sesionEnMemoria.estado.test {
                assertEquals(EstadoDeSesion.SinSesion, awaitItem())

                val resultado = repositorio().iniciarSesion(email, contrasena)

                assertEquals(ResultadoInicioDeSesion.NoEsMozo, resultado)
                expectNoEvents()
            }
            noQuedoNada()
            firebaseSeCerroUnaVez()
            val rechazos = lineasCon(" sesion rechazada origen=inicio-de-sesion")
            assertEquals("Se esperaba una línea de sesion rechazada", 1, rechazos.size)
            assertTrue(rechazos.single().startsWith("2026-12-13T12:00:00Z "))
            assertTrue(rechazos.single().contains(" motivo=no-es-mozo"))
            assertTrue(rechazos.single().contains(" rol=user"))
            assertFalse("La línea del rechazo tiene el JWT", rechazos.single().contains(jwt))
            firebaseSeLlamoUnaVez()
            assertEquals(1, servidor.requestCount)
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-01_h5 · el rechazo por el rol no llama al almacén y sí cierra la sesión de Firebase`() =
        runTest {
            firebaseDaElIdToken()
            canjeCon("user")

            val resultado = repositorio().iniciarSesion(email, contrasena)

            assertEquals(ResultadoInicioDeSesion.NoEsMozo, resultado)
            assertEquals("Se llamó a guardar", 0, almacen.estadoAlGuardar.size)
            firebaseSeCerroUnaVez()
            noQuedoNada()
        }

    @Test
    fun `HU-01_c2 · borde del rol · Waiter con mayúscula no entra`() = runTest {
        firebaseDaElIdToken()
        canjeCon("Waiter")

        sesionEnMemoria.estado.test {
            assertEquals(EstadoDeSesion.SinSesion, awaitItem())

            val resultado = repositorio().iniciarSesion(email, contrasena)

            assertEquals(ResultadoInicioDeSesion.NoEsMozo, resultado)
            expectNoEvents()
        }
        noQuedoNada()
        firebaseSeCerroUnaVez()
        val rechazos = lineasCon(" sesion rechazada origen=inicio-de-sesion")
        assertEquals(1, rechazos.size)
        assertTrue(rechazos.single().contains(" motivo=no-es-mozo"))
        assertTrue(rechazos.single().contains(" rol=Waiter"))
        assertEquals(1, servidor.requestCount)
    }

    // ---------- El borde del guardado ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Sesión · borde del guardado · con IOException el mozo entra igual y se anota sesion no guardada`() =
        runTest {
            firebaseDaElIdToken()
            val jwt = DatosDePrueba.jwt(exp = vence)
            canjeCon("waiter", jwt)
            almacen.falloAlGuardar = IOException("disco-lleno-de-prueba")
            val esperada = sesionDelMozo(jwt)

            val resultado = repositorio().iniciarSesion(email, contrasena)

            assertEquals(ResultadoInicioDeSesion.Iniciada, resultado)
            assertEquals(EstadoDeSesion.ConSesion(esperada), sesionEnMemoria.estado.value)
            assertEquals(jwt, sesionEnMemoria.jwtActual())
            // Control positivo: el almacén sí recibió el pedido de guardar.
            assertEquals(1, almacen.estadoAlGuardar.size)
            val noGuardada = lineasCon(" sesion no guardada origen=inicio-de-sesion")
            assertEquals("Se esperaba una línea de sesion no guardada", 1, noGuardada.size)
            assertFalse(noGuardada.single().contains(jwt))
            val iniciada = lineasCon(" sesion iniciada origen=inicio-de-sesion rol=waiter ")
            assertEquals(1, iniciada.size)
            assertEquals(1, servidor.requestCount)
        }

    // ---------- HU-01.h1 ----------

    @Test
    fun `HU-01_h1 · Firebase rechaza las credenciales · Rechazada sin canje ni guardado`() =
        runTest {
            firebaseResponde(ResultadoFirebase.CredencialesRechazadas)

            val resultado = repositorio().iniciarSesion(email, contrasena)

            assertEquals(ResultadoInicioDeSesion.Rechazada, resultado)
            noQuedoNada()
            firebaseSeLlamoUnaVez()
            assertEquals(0, servidor.requestCount)
        }

    @Test
    fun `HU-01_h1 · el canje responde 401 · Rechazada, cierra Firebase y no guarda`() = runTest {
        firebaseDaElIdToken()
        servidor.enqueue(respuesta(401, """{"statusCode":401,"message":"Unauthorized"}"""))

        val resultado = repositorio().iniciarSesion(email, contrasena)

        assertEquals(ResultadoInicioDeSesion.Rechazada, resultado)
        noQuedoNada()
        firebaseSeCerroUnaVez()
        firebaseSeLlamoUnaVez()
        assertEquals(1, servidor.requestCount)
    }

    // ---------- HU-01.h2 ----------

    @Test
    fun `HU-01_h2 · Firebase sin conexión · SinConexion sin canje ni guardado`() = runTest {
        firebaseResponde(ResultadoFirebase.SinConexion)

        val resultado = repositorio().iniciarSesion(email, contrasena)

        assertEquals(ResultadoInicioDeSesion.SinConexion, resultado)
        noQuedoNada()
        firebaseSeLlamoUnaVez()
        assertEquals(0, servidor.requestCount)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-01_h2 · el canje se corta · SinConexion, cierra Firebase, no guarda y no lo repite`() =
        runTest {
            firebaseDaElIdToken()
            servidor.enqueue(corte())
            // Si el canje se repitiera, esta respuesta iniciaría la sesión.
            canjeCon("waiter")

            val resultado = repositorio().iniciarSesion(email, contrasena)

            assertEquals(ResultadoInicioDeSesion.SinConexion, resultado)
            noQuedoNada()
            firebaseSeCerroUnaVez()
            firebaseSeLlamoUnaVez()
            assertEquals(1, servidor.requestCount)
        }

    // ---------- Los demás fallos del canje, sin rastros (D4) ----------

    @Test
    fun `Sesión · el canje responde 500 · Fallida, cierra Firebase y no guarda`() = runTest {
        firebaseDaElIdToken()
        servidor.enqueue(respuesta(500, """{"statusCode":500,"message":"Internal error"}"""))

        val resultado = repositorio().iniciarSesion(email, contrasena)

        assertEquals(ResultadoInicioDeSesion.Fallida, resultado)
        noQuedoNada()
        firebaseSeCerroUnaVez()
        assertEquals(1, servidor.requestCount)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Sesión · el canje bloqueado por HTTP sin cifrar · SinConexion, cierra Firebase y no guarda`() =
        runTest {
            firebaseDaElIdToken()
            val api = mockk<ApiTabbie>()
            coEvery { api.canjear(any()) } throws
                UnknownServiceException("CLEARTEXT communication not permitted by network policy")

            val resultado = repositorio(api).iniciarSesion(email, contrasena)

            assertEquals(ResultadoInicioDeSesion.SinConexion, resultado)
            noQuedoNada()
            firebaseSeCerroUnaVez()
            coVerify(exactly = 1) { api.canjear(match { it.firebaseIdToken == idToken }) }
        }

    @Test
    fun `Sesión · el canje responde algo ilegible · Fallida, cierra Firebase y no guarda`() =
        runTest {
            firebaseDaElIdToken()
            servidor.enqueue(respuesta(201, "esto no es JSON"))

            val resultado = repositorio().iniciarSesion(email, contrasena)

            assertEquals(ResultadoInicioDeSesion.Fallida, resultado)
            noQuedoNada()
            firebaseSeCerroUnaVez()
            assertEquals(1, servidor.requestCount)
        }

    @Test
    fun `Sesión · el JWT del canje no trae exp · Fallida, cierra Firebase y no guarda`() = runTest {
        firebaseDaElIdToken()
        canjeCon("waiter", DatosDePrueba.jwt(exp = null))

        val resultado = repositorio().iniciarSesion(email, contrasena)

        assertEquals(ResultadoInicioDeSesion.Fallida, resultado)
        noQuedoNada()
        firebaseSeCerroUnaVez()
        assertEquals(1, servidor.requestCount)
    }

    @Test
    fun `Sesión · un error inesperado en el canje · Fallida, cierra Firebase y no guarda`() =
        runTest {
            firebaseDaElIdToken()
            val api = mockk<ApiTabbie>()
            coEvery { api.canjear(any()) } throws IllegalStateException("detalle-que-no-se-anota")

            val resultado = repositorio(api).iniciarSesion(email, contrasena)

            assertEquals(ResultadoInicioDeSesion.Fallida, resultado)
            noQuedoNada()
            firebaseSeCerroUnaVez()
            coVerify(exactly = 1) { api.canjear(match { it.firebaseIdToken == idToken }) }
        }
}
