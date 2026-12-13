// Change tk-05-eventos-y-consulta-periodica (TK-05) · La conexión de eventos (GET /sse/waiters), con
// MockWebServer como réplica y el cliente real de ClienteHttp.
// Cubre: una sola conexión, con el JWT en el encabezado y sin query (WS-c1, 0008); la conexión
// rechazada, cortada o cerrada por el servidor, que termina, se anota y no se reabre (DP-111); los
// eventos ilegibles, que no la cortan (WS-c2, WS-c3); la colección cancelada, que la cierra; y el
// silencio más largo que las esperas del cliente base, que no es un error (DP-108). Este último es
// el único con una espera real, de 600 ms.
// Change tk-14-pagos-solicitudes (TK-14): la solicitud esperada lleva el nombre que manda el JSON (userName), que Cobros ahora lee.
package com.tabbie.waiter.comun.eventos

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.PLAZO
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.ReplicaDePrueba
import com.tabbie.waiter.StreamAbierto
import com.tabbie.waiter.cobros.SolicitudDeCobro
import com.tabbie.waiter.comun.red.ClienteHttp
import com.tabbie.waiter.esperarHasta
import com.tabbie.waiter.sesion.SesionEnMemoria
import java.math.BigDecimal
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class EventosTest {
    private val servidor = MockWebServer()
    private val stream = StreamAbierto()
    private val sesion = DatosDePrueba.sesion()
    private val sesionEnMemoria = SesionEnMemoria()
    private val registro = RegistroEnLista()
    private val cliente = ClienteHttp.crear(sesionEnMemoria)

    private val conexion = "${DatosDePrueba.HORA} conexion de eventos"
    private val abierta =
        "$conexion abierta origen=sesion respuesta=200 vence=2026-11-20T06:00:00Z"
    private val pedido601 = EventoDeTabbie.PedidoConfirmado(601, mesa = 1, sesionDeMesaId = 11)

    @Before
    fun arrancar() {
        sesionEnMemoria.guardar(sesion)
        servidor.start()
    }

    @After
    fun detener() {
        stream.soltar()
        servidor.close()
    }

    private fun eventos(base: OkHttpClient = cliente) =
        Eventos(base, servidor.url("/").toString(), registro.registro)

    private fun conPlazo(prueba: suspend CoroutineScope.() -> Unit) = runBlocking {
        withTimeout(PLAZO, prueba)
    }

    private fun lineasDeLaConexion() = registro.lineas.filter { it.startsWith(conexion) }

    private fun cerrada(motivo: String) = "$conexion cerrada origen=eventos motivo=$motivo"

    private fun evento601() = DatosDePrueba.eventoSse(
        DatosDePrueba.EVENTO_PEDIDO,
        DatosDePrueba.dataDePedido(601, numeroDeMesa = 1, sesionId = 11)
    )

    /** Un stream que trae [eventos] y que el servidor cierra al terminar. */
    private fun streamQueSeCierra(vararg eventos: String): MockResponse.Builder =
        MockResponse.Builder()
            .code(200)
            .addHeader("Content-Type", "text/event-stream")
            .body(eventos.joinToString(""))

    @Test
    fun `WS-c1 · abre una sola conexión, con el JWT en el encabezado y sin query`() = conPlazo {
        servidor.enqueue(stream.comoRespuesta())

        val coleccion = launch { eventos().escuchar(sesion).collect {} }
        esperarHasta("se anota la conexión abierta") { lineasDeLaConexion().isNotEmpty() }

        assertEquals(listOf(abierta), lineasDeLaConexion())
        val peticion = checkNotNull(servidor.takeRequest(1, TimeUnit.SECONDS))
        assertEquals("GET", peticion.method)
        assertEquals(ReplicaDePrueba.RUTA_EVENTOS, peticion.url.encodedPath)
        assertNull("La URL del stream lleva query", peticion.url.query)
        assertEquals("Bearer ${sesion.jwt}", peticion.headers["Authorization"])
        assertEquals(1, servidor.requestCount)
        assertFalse(
            "El registro contiene el JWT",
            registro.lineas.any { it.contains(sesion.jwt) }
        )
        coleccion.cancelAndJoin()
    }

    @Test
    fun `WS-c2 · un evento llega por la conexión abierta, sin que se cierre`() = conPlazo {
        servidor.enqueue(stream.comoRespuesta())
        val recibidos = mutableListOf<EventoDeTabbie>()
        val coleccion = launch { eventos().escuchar(sesion).collect { recibidos.add(it) } }

        stream.emitir(
            DatosDePrueba.EVENTO_PEDIDO,
            DatosDePrueba.dataDePedido(601, numeroDeMesa = 1, sesionId = 11)
        )
        esperarHasta("llega el pedido") { recibidos.isNotEmpty() }

        assertEquals(listOf<EventoDeTabbie>(pedido601), recibidos)
        assertEquals(listOf(abierta), lineasDeLaConexion())
        coleccion.cancelAndJoin()
    }

    @Test
    fun `WS-c2 · los eventos ilegibles no cortan la conexión y los legibles llegan`() = conPlazo {
        servidor.enqueue(
            streamQueSeCierra(
                DatosDePrueba.eventoSse(DatosDePrueba.EVENTO_PEDIDO, "esto no es JSON"),
                DatosDePrueba.eventoSse(DatosDePrueba.EVENTO_SOLICITUD, "esto no es JSON"),
                DatosDePrueba.eventoSse("otro-evento", "esto no es JSON"),
                evento601(),
                DatosDePrueba.eventoSse(
                    DatosDePrueba.EVENTO_SOLICITUD,
                    DatosDePrueba.solicitud("sol-1", numeroDeMesa = 1, sesionId = 11)
                )
            ).build()
        )

        val recibidos = eventos().escuchar(sesion).toList()

        val solicitud = SolicitudDeCobro(
            id = "sol-1",
            mesa = 1,
            sesionDeMesaId = 11,
            userId = "101",
            monto = BigDecimal("1500"),
            montoSinPropina = BigDecimal("1400"),
            metodo = "Cash",
            nombre = DatosDePrueba.nombreDeComensal(1)
        )
        assertEquals(
            listOf(
                EventoDeTabbie.PedidoIlegible,
                EventoDeTabbie.SolicitudIlegible,
                pedido601,
                EventoDeTabbie.SolicitudPedida(solicitud)
            ),
            recibidos
        )
        assertEquals(1, servidor.requestCount)
    }

    @Test
    fun `Eventos · si el servidor cierra, termina, lo anota y no la reabre`() = conPlazo {
        servidor.enqueue(streamQueSeCierra(evento601()).build())
        // Si la conexión se reabriera, esta respuesta traería el pedido otra vez.
        servidor.enqueue(streamQueSeCierra(evento601()).build())

        val recibidos = eventos().escuchar(sesion).toList()

        assertEquals(listOf<EventoDeTabbie>(pedido601), recibidos)
        esperarHasta("se anota el cierre") { lineasDeLaConexion().size >= 2 }
        assertEquals(listOf(abierta, cerrada("cerrada-por-el-servidor")), lineasDeLaConexion())
        assertEquals(1, servidor.requestCount)
    }

    @Test
    fun `Eventos · rechazada con 401, termina, lo anota y no la reabre`() = conPlazo {
        servidor.enqueue(
            MockResponse.Builder()
                .code(401)
                .addHeader("Content-Type", "application/json")
                .body("""{"statusCode":401,"message":"Unauthorized","error":"Unauthorized"}""")
                .build()
        )
        // Si la conexión se reabriera, esta respuesta traería un pedido.
        servidor.enqueue(streamQueSeCierra(evento601()).build())

        val recibidos = eventos().escuchar(sesion).toList()

        assertEquals(emptyList<EventoDeTabbie>(), recibidos)
        esperarHasta("se anota el cierre") { lineasDeLaConexion().isNotEmpty() }
        assertEquals(
            listOf("${cerrada("respuesta-http")} respuesta=401"),
            lineasDeLaConexion()
        )
        assertEquals(1, servidor.requestCount)
    }

    @Test
    fun `Eventos · sin conexión, termina, lo anota y no la reabre`() = conPlazo {
        servidor.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.CloseSocket()).build())
        // Si la conexión se reabriera, esta respuesta traería un pedido.
        servidor.enqueue(streamQueSeCierra(evento601()).build())

        val recibidos = eventos().escuchar(sesion).toList()

        assertEquals(emptyList<EventoDeTabbie>(), recibidos)
        esperarHasta("se anota el cierre") { lineasDeLaConexion().isNotEmpty() }
        assertEquals(listOf(cerrada("sin-conexion")), lineasDeLaConexion())
        assertEquals(1, servidor.requestCount)
    }

    @Test
    fun `Eventos · cancelar la colección cierra la conexión y lo anota una sola vez`() = conPlazo {
        servidor.enqueue(stream.comoRespuesta())
        val coleccion = launch { eventos().escuchar(sesion).collect {} }
        esperarHasta("se anota la conexión abierta") { lineasDeLaConexion().isNotEmpty() }
        // Control positivo: la conexión ocupa una llamada en el despachador del cliente base.
        assertEquals(1, cliente.dispatcher.runningCallsCount())

        coleccion.cancelAndJoin()

        esperarHasta("la conexión se cierra") { cliente.dispatcher.runningCallsCount() == 0 }
        assertEquals(listOf(abierta, cerrada("sesion-terminada")), lineasDeLaConexion())
        assertEquals(1, servidor.requestCount)
    }

    @Test
    fun `Eventos · un silencio más largo que las esperas del cliente base no la corta`() =
        conPlazo {
            val base = OkHttpClient.Builder()
                .callTimeout(200, TimeUnit.MILLISECONDS)
                .readTimeout(200, TimeUnit.MILLISECONDS)
                .build()
            servidor.enqueue(
                streamQueSeCierra(evento601()).bodyDelay(600, TimeUnit.MILLISECONDS).build()
            )

            val recibidos = eventos(base).escuchar(sesion).toList()

            assertEquals(listOf<EventoDeTabbie>(pedido601), recibidos)
            esperarHasta("se anota el cierre") { lineasDeLaConexion().size >= 2 }
            assertEquals(
                listOf(abierta, cerrada("cerrada-por-el-servidor")),
                lineasDeLaConexion()
            )
        }
}
