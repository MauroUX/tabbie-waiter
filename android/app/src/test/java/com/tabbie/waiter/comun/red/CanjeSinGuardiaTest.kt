// Change tk-07-cliente-de-acciones (TK-07) · Revisión adversarial del PR #30, hallazgo R6: el canje
// del ID token por el JWT (T01, POST /auth/login) no pasa por la guardia del segundo envío
// (DP-150), que es solo para las acciones. MockWebServer real, en runBlocking, con el cliente de
// ClienteHttp.crearRetrofit(url, proveedor). Cubre:
// - el canje ante un 503 con Retry-After: 0 seguido de un 200 con el cuerpo de canje: devuelve la
//   respuesta, sin lanzar, y la réplica recibió dos POST /auth/login;
// - el canje ante un 307 a /auth/login2 seguido de un 200: sigue la redirección (dos peticiones, la
//   segunda POST a /auth/login2) y devuelve la respuesta;
// - control: una acción (T11, POST /table-sessions/11/add-payment, declarada en PruebaT11) ante un
//   503 con Retry-After: 0 sigue saliendo una sola vez.
package com.tabbie.waiter.comun.red

import com.tabbie.waiter.DatosDePrueba
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CanjeSinGuardiaTest {
    private val servidor = MockWebServer()
    private val jwt = DatosDePrueba.jwt(exp = DatosDePrueba.VENCE)
    private val canje = CuerpoDeCanje(firebaseIdToken = DatosDePrueba.ID_TOKEN_SINTETICO)

    @Before
    fun arrancar() {
        servidor.start()
    }

    @After
    fun detener() {
        servidor.close()
    }

    // Al canjear todavía no hay sesión: el proveedor no tiene JWT.
    private val apiSinSesion by lazy {
        ClienteHttp.crearRetrofit(servidor.url("/").toString(), ProveedorDeJwt { null })
            .create(ApiTabbie::class.java)
    }

    private val pruebaT11 by lazy {
        ClienteHttp.crearRetrofit(servidor.url("/").toString(), ProveedorDeJwt { jwt })
            .create(PruebaT11::class.java)
    }

    private fun json(codigo: Int, cuerpo: String): MockResponse = MockResponse.Builder()
        .code(codigo)
        .addHeader("Content-Type", "application/json")
        .body(cuerpo)
        .build()

    private fun servicioNoDisponibleConRetryAfter0(): MockResponse = MockResponse.Builder()
        .code(503)
        .addHeader("Retry-After", "0")
        .build()

    private fun tomarPeticion(): RecordedRequest {
        val peticion = servidor.takeRequest(1, TimeUnit.SECONDS)
        return checkNotNull(peticion) { "La réplica no recibió la petición esperada" }
    }

    /** Canjea y devuelve la respuesta; si el canje lanza, falla con la excepción. */
    private fun canjear() = runBlocking {
        val intento = runCatching { apiSinSesion.canjear(canje) }
        checkNotNull(intento.getOrNull()) {
            "El canje lanzó ${intento.exceptionOrNull()} en vez de devolver la respuesta"
        }
    }

    @Test
    fun `R6 · el canje ante un 503 con Retry-After 0 se repite y devuelve la respuesta`() {
        servidor.enqueue(servicioNoDisponibleConRetryAfter0())
        servidor.enqueue(json(200, DatosDePrueba.respuestaDeCanje(jwt)))

        val respuesta = canjear()

        assertEquals(jwt, respuesta.accessToken)
        assertEquals(2, servidor.requestCount)
        repeat(2) {
            val peticion = tomarPeticion()
            assertEquals("POST", peticion.method)
            assertEquals("/auth/login", peticion.url.encodedPath)
        }
    }

    @Test
    fun `R6 · el canje ante un 307 sigue la redirección y devuelve la respuesta`() {
        servidor.enqueue(
            MockResponse.Builder()
                .code(307)
                .addHeader("Location", servidor.url("/auth/login2").toString())
                .build()
        )
        servidor.enqueue(json(200, DatosDePrueba.respuestaDeCanje(jwt)))

        val respuesta = canjear()

        assertEquals(jwt, respuesta.accessToken)
        assertEquals(2, servidor.requestCount)
        val primera = tomarPeticion()
        assertEquals("POST", primera.method)
        assertEquals("/auth/login", primera.url.encodedPath)
        val segunda = tomarPeticion()
        assertEquals("POST", segunda.method)
        assertEquals("/auth/login2", segunda.url.encodedPath)
    }

    @Test
    fun `R6 · control, una acción ante un 503 con Retry-After 0 sale una sola vez`() {
        servidor.enqueue(servicioNoDisponibleConRetryAfter0())
        // Si la acción se repitiera, este 201 la haría pasar.
        servidor.enqueue(json(201, "{}"))

        val error = runBlocking {
            runCatching {
                pruebaT11.registrarCobro(SESION_DE_LA_MESA_1, CUERPO_DE_T11)
            }.exceptionOrNull()
        }

        assertTrue("La acción devolvió una respuesta: se repitió", error != null)
        assertEquals(1, servidor.requestCount)
        assertEquals("/table-sessions/11/add-payment", tomarPeticion().url.encodedPath)
    }
}
