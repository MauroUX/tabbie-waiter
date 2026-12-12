// Change tk-07-cliente-de-acciones (TK-07) · Los segundos envíos de OkHttp (scenario WS-c11, "los
// segundos envíos de OkHttp (301, 302, 303, 307, 308 y 503 con Retry-After: 0) y que una consulta
// no cambia"; design D1, DP-150). MockWebServer real, en runBlocking.
// La sonda previa (docs/evidencias/tk-07/repeticiones-de-okhttp.md) mostró que OkHttp repite un
// POST ante un 307, 308 o 503 con Retry-After: 0, y lo convierte en GET ante un 301, 302 o 303, aun
// con retryOnConnectionFailure(false). Cubre:
// - con cada una de esas primeras respuestas, seguida de un 201 encolado que haría pasar una
//   repetición: T11 por el cliente de las acciones termina rechazada con el código de la primera,
//   la réplica recibe una sola petición y el registro anota el código y
//   motivo=segundo-envio-bloqueado;
// - la guardia del cliente, sin el cliente de las acciones: un POST ante un 307 lanza
//   SegundoEnvioBloqueado con el código 307, y sale una sola petición;
// - los controles: un 201 directo es hecha; un 503 sin Retry-After es rechazada, sin segundo envío
//   ni ese motivo; y una consulta GET (T06) ante un 307 sigue la redirección, como siempre.
package com.tabbie.waiter.comun.red

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.cobros.ResultadoDeSolicitudes
import com.tabbie.waiter.salon.ResultadoMesas
import com.tabbie.waiter.sesion.SesionEnMemoria
import java.io.IOException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RepeticionesDelClienteTest {
    private val servidor = MockWebServer()
    private val registro = RegistroEnLista()
    private val hora = DatosDePrueba.HORA
    private val sesionEnMemoria = SesionEnMemoria()
    private val rutaT11 = "/table-sessions/11/add-payment"

    @Before
    fun arrancar() {
        servidor.start()
        sesionEnMemoria.guardar(DatosDePrueba.sesion())
    }

    @After
    fun detener() {
        servidor.close()
    }

    private val cliente by lazy { ClienteHttp.crear(sesionEnMemoria) }
    private val retrofit by lazy {
        ClienteHttp.crearRetrofit(servidor.url("/").toString(), cliente)
    }
    private val pruebaT11 by lazy { retrofit.create(PruebaT11::class.java) }
    private val api by lazy { retrofit.create(ApiTabbie::class.java) }

    /** El cliente de las acciones con un Actualizador de prueba, sin red. */
    private val acciones by lazy {
        ClienteDeAcciones(
            Actualizador {
                Actualizacion(
                    ResultadoMesas.Mesas(emptyList()),
                    ResultadoDeSolicitudes.Solicitudes(emptyList())
                )
            },
            registro.registro
        )
    }

    private fun json(codigo: Int, cuerpo: String = "{}"): MockResponse = MockResponse.Builder()
        .code(codigo)
        .addHeader("Content-Type", "application/json")
        .body(cuerpo)
        .build()

    private fun redireccion(codigo: Int, destino: String): MockResponse = MockResponse.Builder()
        .code(codigo)
        .addHeader("Location", servidor.url(destino).toString())
        .build()

    private fun servicioNoDisponible(conRetryAfter: Boolean): MockResponse {
        val respuesta = MockResponse.Builder().code(503)
        if (conRetryAfter) respuesta.addHeader("Retry-After", "0")
        return respuesta.build()
    }

    private fun registrarCobro(): ResultadoDeAccion<JsonObject> = runBlocking {
        acciones.ejecutar("T11") {
            enviar { pruebaT11.registrarCobro(SESION_DE_LA_MESA_1, CUERPO_DE_T11) }
        }.envio
    }

    private fun resultado(datos: String) =
        "$hora resultado de la accion origen=accion accion=T11 resultado=$datos"

    /** [primera] pide un segundo envío; si saliera, el 201 encolado detrás lo haría pasar. */
    private fun comprobarUnSoloEnvio(primera: MockResponse, codigo: Int) {
        servidor.enqueue(primera)
        servidor.enqueue(json(201))

        val envio = registrarCobro()

        assertEquals(ResultadoDeAccion.Rechazada(codigo), envio)
        assertEquals(1, servidor.requestCount)
        assertEquals(rutaT11, servidor.takeRequest().url.encodedPath)
        assertEquals(
            1,
            registro.lineas.count {
                it == resultado("rechazada codigo=$codigo motivo=segundo-envio-bloqueado")
            }
        )
    }

    @Test
    fun `WS-c11 · un 301 a una acción no se sigue, es rechazada y sale una sola petición`() =
        comprobarUnSoloEnvio(redireccion(301, "/otra"), 301)

    @Test
    fun `WS-c11 · un 302 a una acción no se sigue, es rechazada y sale una sola petición`() =
        comprobarUnSoloEnvio(redireccion(302, "/otra"), 302)

    @Test
    fun `WS-c11 · un 303 a una acción no se sigue, es rechazada y sale una sola petición`() =
        comprobarUnSoloEnvio(redireccion(303, "/otra"), 303)

    @Test
    fun `WS-c11 · un 307 a una acción no se sigue, es rechazada y sale una sola petición`() =
        comprobarUnSoloEnvio(redireccion(307, rutaT11), 307)

    @Test
    fun `WS-c11 · un 308 a una acción no se sigue, es rechazada y sale una sola petición`() =
        comprobarUnSoloEnvio(redireccion(308, rutaT11), 308)

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `WS-c11 · un 503 con Retry-After 0 a una acción no se repite, es rechazada y sale una sola petición`() =
        comprobarUnSoloEnvio(servicioNoDisponible(conRetryAfter = true), 503)

    @Test
    fun `WS-c11 · la guardia del cliente corta el segundo envío de un POST ante un 307`() {
        servidor.enqueue(redireccion(307, rutaT11))
        servidor.enqueue(json(201))
        val peticion = Request.Builder()
            .url(servidor.url(rutaT11))
            .post(CUERPO_DE_T11.toString().toRequestBody("application/json".toMediaType()))
            .build()

        val error = runCatching { cliente.newCall(peticion).execute().close() }.exceptionOrNull()

        val bloqueado = error as? SegundoEnvioBloqueado
        assertNotNull("Se esperaba SegundoEnvioBloqueado y llegó: $error", bloqueado)
        assertTrue(error is IOException)
        assertEquals(307, bloqueado?.codigo)
        assertEquals(1, servidor.requestCount)
    }

    @Test
    fun `Control · un 201 a una acción es hecha, con una sola petición`() {
        servidor.enqueue(json(201, """{"id":1}"""))

        val envio = registrarCobro()

        assertEquals(ResultadoDeAccion.Hecha(Json.parseToJsonElement("""{"id":1}""")), envio)
        assertEquals(1, servidor.requestCount)
        assertEquals(1, registro.lineas.count { it == resultado("hecha") })
    }

    @Test
    fun `Control · un 503 sin Retry-After a una acción es rechazada, con una sola petición`() {
        servidor.enqueue(servicioNoDisponible(conRetryAfter = false))
        servidor.enqueue(json(201))

        val envio = registrarCobro()

        assertEquals(ResultadoDeAccion.Rechazada(503), envio)
        assertEquals(1, servidor.requestCount)
        assertEquals(1, registro.lineas.count { it == resultado("rechazada codigo=503") })
        assertFalse(registro.lineas.any { it.contains("segundo-envio-bloqueado") })
    }

    @Test
    fun `Control · una consulta GET ante un 307 sigue la redirección, como siempre`() {
        val solicitud = DatosDePrueba.solicitud("sol-1", numeroDeMesa = 1, sesionId = 11)
        servidor.enqueue(redireccion(307, "/payments/in-person-requests-movidas"))
        servidor.enqueue(json(200, "[$solicitud]"))

        val solicitudes = runBlocking { api.solicitudes() }

        assertEquals(Json.parseToJsonElement("[$solicitud]"), solicitudes)
        assertEquals(2, servidor.requestCount)
        assertEquals("/payments/in-person-requests", servidor.takeRequest().url.encodedPath)
        assertEquals(
            "/payments/in-person-requests-movidas",
            servidor.takeRequest().url.encodedPath
        )
    }
}
