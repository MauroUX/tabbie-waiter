package com.tabbie.waiter.comun.eventos

import com.tabbie.waiter.cobros.LectorDeSolicitudes
import com.tabbie.waiter.cobros.SolicitudDeCobro
import com.tabbie.waiter.comun.diagnostico.RegistroDiagnostico
import com.tabbie.waiter.comun.red.ClienteHttp
import com.tabbie.waiter.comun.red.Conexion
import com.tabbie.waiter.comun.red.MonitorDeConexion
import com.tabbie.waiter.comun.red.Vuelta
import com.tabbie.waiter.sesion.SesionActiva
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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

/** Cómo terminó una conexión: si llegó a abrirse y con qué código la rechazaron, si lo hubo. */
private data class Cierre(val abrio: Boolean, val codigo: Int?)

/**
 * La conexión de eventos (GET /sse/waiters, 0008). [escuchar] abre una sola; [mantenerAbierta] la
 * reabre sola (DP-119, design D4) con el Monitor de conexión y una espera creciente.
 */
class Eventos(
    private val cliente: OkHttpClient,
    private val urlBase: String,
    private val registro: RegistroDiagnostico,
    private val monitor: MonitorDeConexion = MonitorDeConexion(registro),
    private val esperar: suspend (Duration) -> Unit = { delay(it) },
    private val topeDeApertura: Duration = ClienteHttp.ESPERA_CONSULTA
) {
    /**
     * La conexión que se reabre sola (TK-06, DP-119). La primera apertura lleva `origen=sesion` y
     * las demás `origen=reconexion`. Con el aviso a la vista no está abierta, y vuelve con la
     * comunicación; si se cae con comunicación, espera 500, 1000, 2000 y 4000 ms (tope) entre
     * aperturas, o menos si el Monitor avisa una vuelta. Con un 401 termina; cancelar la colección
     * la cierra y no la reabre.
     */
    fun mantenerAbierta(sesion: SesionActiva): Flow<EventoDeTabbie> = channelFlow {
        // Las vueltas se juntan desde el principio, para no perder una que llegue entre dos pasos.
        val vueltas = Channel<Vuelta>(Channel.CONFLATED)
        val juntaVueltas = launch(start = CoroutineStart.UNDISPATCHED) {
            monitor.vueltas.collect { vueltas.trySend(it) }
        }
        var intentos = 0
        var espera = ESPERA_INICIAL
        while (true) {
            monitor.estado.first { it == Conexion.CON_CONEXION }
            val origen = if (intentos == 0) ORIGEN_SESION else ORIGEN_RECONEXION
            intentos++
            var cortada = false
            var colgada = false
            val abierta = AtomicBoolean(false)
            vueltas.tryReceive() // una vuelta de antes no corta esta apertura
            var cierre = Cierre(abrio = false, codigo = null)
            val lectura = launch {
                abrir(
                    sesion,
                    origen,
                    motivoSiLaCancelan = {
                        when {
                            cortada -> MOTIVO_CORTE
                            colgada -> MOTIVO_SIN_RESPUESTA
                            else -> MOTIVO_SESION
                        }
                    },
                    alCerrar = { cierre = it },
                    alAbrir = { abierta.set(true) }
                ).collect { send(it) }
            }
            val vigilancia = launch {
                monitor.estado.first { it == Conexion.SIN_CONEXION }
                cortada = true
                lectura.cancel()
            }
            // Una vuelta con la apertura sin respuesta la corta: se reabre en el momento (DP-119).
            val vigilanciaDeVueltas = launch {
                while (true) {
                    val vuelta = vueltas.receive()
                    // La que quita el aviso es la que motivó esta apertura: no la corta.
                    if (!abierta.get() && !vuelta.quitaElAviso) {
                        colgada = true
                        lectura.cancel()
                        break
                    }
                }
            }
            lectura.join()
            vigilancia.cancel()
            vigilanciaDeVueltas.cancel()

            if (colgada && !cortada) continue
            // Cortada por el aviso: vuelve con la comunicación, sin espera.
            if (cortada) continue
            if (cierre.codigo == NO_AUTORIZADO) {
                juntaVueltas.cancel()
                break
            }
            if (cierre.abrio) espera = ESPERA_INICIAL
            if (monitor.estado.value == Conexion.SIN_CONEXION) continue

            vueltas.tryReceive()
            registro.anotar(
                "conexion de eventos en espera",
                ORIGEN,
                "espera" to "${espera.inWholeMilliseconds}ms"
            )
            val pedida = espera
            espera = minOf(espera * 2, ESPERA_TOPE)
            val esperando = launch { esperar(pedida) }
            val vuelta = launch {
                vueltas.receive()
                esperando.cancel()
            }
            esperando.join()
            vuelta.cancel()
        }
    }

    /**
     * Abre la conexión y entrega cada evento. El flujo termina, sin excepción, cuando la conexión
     * se cierra o es rechazada; cancelar la colección la cierra. Nada de lo que se anota lleva la
     * URL, el JWT ni el contenido de un evento (PA-6).
     */
    fun escuchar(sesion: SesionActiva, origen: String = ORIGEN_SESION): Flow<EventoDeTabbie> =
        abrir(sesion, origen, { MOTIVO_SESION }, {})

    private fun abrir(
        sesion: SesionActiva,
        origen: String,
        motivoSiLaCancelan: () -> String,
        alCerrar: (Cierre) -> Unit,
        alAbrir: () -> Unit = {}
    ): Flow<EventoDeTabbie> = callbackFlow {
        val url = urlBase.toHttpUrl().newBuilder().addPathSegments(RUTA).build()
        val peticion = Request.Builder().url(url).build()
        val cerrada = AtomicBoolean(false)
        val abierta = AtomicBoolean(false)

        fun cerrar(motivo: String, codigo: Int? = null, vararg extra: Pair<String, Any>) {
            if (cerrada.compareAndSet(false, true)) {
                registro.anotar("conexion de eventos cerrada", ORIGEN, "motivo" to motivo, *extra)
                alCerrar(Cierre(abierta.get(), codigo))
            }
            close()
        }

        val oyente = object : EventSourceListener() {
            override fun onOpen(eventSource: EventSource, response: Response) {
                abierta.set(true)
                alAbrir()
                registro.anotar(
                    "conexion de eventos abierta",
                    origen,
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
                        cerrar("respuesta-http", codigo, "respuesta" to codigo)

                    t is IOException -> cerrar("sin-conexion")

                    else -> cerrar("error-inesperado")
                }
            }
        }
        val fuente = EventSources.createFactory(ClienteHttp.paraEventos(cliente))
            .newEventSource(peticion, oyente)
        // Una apertura sin respuesta no queda colgada: se cierra al vencer el tope (D4).
        val tope = launch {
            delay(topeDeApertura)
            if (!abierta.get()) cerrar("sin-respuesta")
        }
        awaitClose {
            tope.cancel()
            if (cerrada.compareAndSet(false, true)) {
                registro.anotar(
                    "conexion de eventos cerrada",
                    ORIGEN,
                    "motivo" to motivoSiLaCancelan()
                )
            }
            fuente.cancel()
        }
    }.buffer(Channel.UNLIMITED)

    private companion object {
        const val RUTA = "sse/waiters"
        const val ORIGEN = "eventos"
        const val ORIGEN_SESION = "sesion"
        const val ORIGEN_RECONEXION = "reconexion"
        const val MOTIVO_SESION = "sesion-terminada"
        const val MOTIVO_CORTE = "corte-detectado"
        const val MOTIVO_SIN_RESPUESTA = "sin-respuesta"
        const val NO_AUTORIZADO = 401
        val CORRECTAS = 200..299
        val ESPERA_INICIAL = 500.milliseconds
        val ESPERA_TOPE = 4.seconds
    }
}
