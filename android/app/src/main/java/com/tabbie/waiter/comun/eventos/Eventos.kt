package com.tabbie.waiter.comun.eventos

import com.tabbie.waiter.cobros.LectorDeSolicitudes
import com.tabbie.waiter.cobros.SolicitudDeCobro
import com.tabbie.waiter.comun.diagnostico.RegistroDiagnostico
import com.tabbie.waiter.comun.red.ClienteHttp
import com.tabbie.waiter.sesion.SesionActiva
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources

sealed interface EventoDeTabbie {
    data class PedidoConfirmado(val pedidoId: Int, val mesa: Int, val sesionDeMesaId: Int) :
        EventoDeTabbie

    data object PedidoIlegible : EventoDeTabbie

    data class SolicitudPedida(val solicitud: SolicitudDeCobro) : EventoDeTabbie

    data class SolicitudQuitada(val solicitudId: String) : EventoDeTabbie

    data object SolicitudIlegible : EventoDeTabbie
}

/** Lee los eventos de /sse/waiters (T16, T17); lo que no se puede leer es "ilegible", nunca una excepción. */
object LectorDeEventos {
    const val PEDIDO = "order-confirmed-notification"
    const val SOLICITUD = "in-person-payment-request"
    const val SOLICITUD_QUITADA = "in-person-payment-request-deleted"

    /** Null si [tipo] no es uno de los tres. */
    fun leer(tipo: String?, data: String): EventoDeTabbie? = when (tipo) {
        PEDIDO -> leerPedido(data)

        SOLICITUD -> objeto(data)?.let { LectorDeSolicitudes.leer(it) }
            ?.let { EventoDeTabbie.SolicitudPedida(it) } ?: EventoDeTabbie.SolicitudIlegible

        SOLICITUD_QUITADA -> texto(objeto(data)?.get("requestId"))
            ?.let { EventoDeTabbie.SolicitudQuitada(it) } ?: EventoDeTabbie.SolicitudIlegible

        else -> null
    }

    /** El pedido viene en dos pasos: `data` trae un `body` que es otro JSON en un texto (DP-78). */
    private fun leerPedido(data: String): EventoDeTabbie {
        val body = objeto(data)?.get("body") as? JsonPrimitive
        val pedido = body?.takeIf { it.isString }?.let { objeto(it.content) }
        val id = entero(pedido?.get("orderId"))
        val mesa = entero(pedido?.get("tableNumber"))
        val sesion = entero(pedido?.get("tableSessionId"))
        return if (id != null && mesa != null && sesion != null) {
            EventoDeTabbie.PedidoConfirmado(id, mesa, sesion)
        } else {
            EventoDeTabbie.PedidoIlegible
        }
    }

    private fun objeto(texto: String): JsonObject? = try {
        Json.parseToJsonElement(texto) as? JsonObject
    } catch (e: IllegalArgumentException) {
        null
    }

    private fun texto(elemento: JsonElement?): String? = (elemento as? JsonPrimitive)?.contentOrNull

    private fun entero(elemento: JsonElement?): Int? = (elemento as? JsonPrimitive)?.intOrNull
}

/** La conexión de eventos (GET /sse/waiters, 0008): una sola, sin reabrirla (DP-111). */
class Eventos(
    private val cliente: OkHttpClient,
    private val urlBase: String,
    private val registro: RegistroDiagnostico
) {
    /**
     * Abre la conexión y entrega cada evento. El flujo termina, sin excepción, cuando la conexión
     * se cierra o es rechazada; cancelar la colección la cierra. Nada de lo que se anota lleva la
     * URL, el JWT ni el contenido de un evento (PA-6).
     */
    fun escuchar(sesion: SesionActiva): Flow<EventoDeTabbie> = callbackFlow {
        val url = urlBase.toHttpUrl().newBuilder().addPathSegments(RUTA).build()
        val peticion = Request.Builder().url(url).build()
        val cerrada = AtomicBoolean(false)

        fun cerrar(motivo: String, vararg extra: Pair<String, Any>) {
            if (cerrada.compareAndSet(false, true)) {
                registro.anotar(
                    "conexion de eventos cerrada",
                    ORIGEN,
                    "motivo" to motivo,
                    *extra
                )
            }
            close()
        }

        val oyente = object : EventSourceListener() {
            override fun onOpen(eventSource: EventSource, response: Response) {
                registro.anotar(
                    "conexion de eventos abierta",
                    "sesion",
                    "respuesta" to response.code,
                    "vence" to sesion.vence
                )
            }

            override fun onEvent(
                eventSource: EventSource,
                id: String?,
                type: String?,
                data: String
            ) {
                LectorDeEventos.leer(type, data)?.let { trySend(it) }
            }

            override fun onClosed(eventSource: EventSource) {
                cerrar("cerrada-por-el-servidor")
            }

            override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                val codigo = response?.code
                response?.close()
                when {
                    codigo != null && codigo !in CORRECTAS ->
                        cerrar("respuesta-http", "respuesta" to codigo)

                    t is IOException -> cerrar("sin-conexion")

                    else -> cerrar("error-inesperado")
                }
            }
        }
        val fuente = EventSources.createFactory(ClienteHttp.paraEventos(cliente))
            .newEventSource(peticion, oyente)
        awaitClose {
            if (cerrada.compareAndSet(false, true)) {
                registro.anotar(
                    "conexion de eventos cerrada",
                    ORIGEN,
                    "motivo" to "sesion-terminada"
                )
            }
            fuente.cancel()
        }
    }.buffer(Channel.UNLIMITED)

    private companion object {
        const val RUTA = "sse/waiters"
        const val ORIGEN = "eventos"
        val CORRECTAS = 200..299
    }
}
