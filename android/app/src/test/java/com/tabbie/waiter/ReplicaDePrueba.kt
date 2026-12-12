// Change tk-05-eventos-y-consulta-periodica (TK-05) · Ayudas de las pruebas de los eventos con MockWebServer: el
// stream de /sse/waiters, que sigue abierto mientras el test no lo suelte; una réplica que responde por ruta; y la
// espera de una condición, siempre con plazo.
// Change tk-06-aviso-y-reconexion (TK-06): emitir() recibe antesDeEscribir, que corre en el hilo del
// stream justo antes de escribir el evento. Así una prueba cambia lo que devuelve T05 justo cuando sale
// el evento: la T05 que el evento dispara ya ve el cambio, y la consulta periódica, cada 1 s (DP-115),
// tiene una ventana de microsegundos para traer el pedido antes que su evento.
package com.tabbie.waiter

import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockResponseBody
import mockwebserver3.RecordedRequest
import mockwebserver3.SocketEffect
import okio.BufferedSink

/** Lo más que se espera una condición. Si se vence, la prueba falla en vez de colgarse. */
val PLAZO = 10.seconds

/** Espera a que se cumpla [condicion], sin ocupar el hilo; si se vence [PLAZO], falla con [que]. */
suspend fun esperarHasta(que: String, condicion: () -> Boolean) {
    withTimeoutOrNull(PLAZO) {
        while (!condicion()) delay(10)
        true
    } ?: throw AssertionError("Se venció el plazo y no pasó: $que")
}

/**
 * El cuerpo de un stream que sigue abierto: manda cada evento de [emitir] en el momento, y termina
 * con [soltar], que el test llama siempre en su @After, antes de cerrar el servidor.
 */
class StreamAbierto : MockResponseBody {
    private val pendientes = LinkedBlockingQueue<Pair<String, () -> Unit>>()

    @Volatile
    private var abierto = true

    override val contentLength: Long = -1

    /** Manda el evento en el momento; [antesDeEscribir] corre en el hilo del stream, justo antes. */
    fun emitir(tipo: String, data: String, antesDeEscribir: () -> Unit = {}) {
        pendientes.add(DatosDePrueba.eventoSse(tipo, data) to antesDeEscribir)
    }

    fun soltar() {
        abierto = false
    }

    override fun writeTo(sink: BufferedSink) {
        sink.flush()
        while (abierto) {
            val (evento, antesDeEscribir) =
                pendientes.poll(50, TimeUnit.MILLISECONDS) ?: continue
            antesDeEscribir()
            sink.writeUtf8(evento)
            sink.flush()
        }
    }

    /** La respuesta 200 de /sse/waiters: sin largo conocido, hasta que el servidor la corta. */
    fun comoRespuesta(): MockResponse = MockResponse.Builder()
        .code(200)
        .body(this)
        .removeHeader("Content-Length")
        .addHeader("Content-Type", "text/event-stream")
        .onResponseEnd(SocketEffect.CloseSocket())
        .build()
}

/** Una réplica que responde por ruta. Cada respuesta se puede cambiar durante la prueba. */
class ReplicaDePrueba : Dispatcher() {
    val stream = StreamAbierto()

    /** Las rutas pedidas, en orden. Cada una se agrega con su respuesta ya elegida. */
    val rutas: MutableList<String> = CopyOnWriteArrayList()

    @Volatile
    var canje = "{}"

    @Volatile
    var mesas = "[]"

    @Volatile
    var solicitudes = "[]"

    @Volatile
    var cobros = "[]"

    private fun json(codigo: Int, cuerpo: String): MockResponse = MockResponse.Builder()
        .code(codigo)
        .addHeader("Content-Type", "application/json")
        .body(cuerpo)
        .build()

    override fun dispatch(request: RecordedRequest): MockResponse {
        val ruta = request.url.encodedPath
        val respuesta = when {
            ruta == RUTA_EVENTOS -> stream.comoRespuesta()
            ruta == RUTA_SOLICITUDES -> json(200, solicitudes)
            ruta == "/auth/login" -> json(201, canje)
            ruta == "/restaurants/${DatosDePrueba.RESTAURANTE_1}/tables/active" -> json(200, mesas)
            ruta.startsWith("/table-sessions/") && ruta.endsWith("/payments") -> json(200, cobros)
            else -> json(404, "{}")
        }
        rutas.add(ruta)
        return respuesta
    }

    companion object {
        const val RUTA_EVENTOS = "/sse/waiters"
        const val RUTA_SOLICITUDES = "/payments/in-person-requests"
    }
}
