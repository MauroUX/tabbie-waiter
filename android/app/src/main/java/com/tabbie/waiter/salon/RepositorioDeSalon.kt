package com.tabbie.waiter.salon

import com.tabbie.waiter.comun.diagnostico.Origen
import com.tabbie.waiter.comun.diagnostico.RegistroDiagnostico
import com.tabbie.waiter.comun.eventos.EventoDeTabbie
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.ComensalDeRed
import com.tabbie.waiter.comun.red.Conexion
import com.tabbie.waiter.comun.red.ConsultaPeriodica
import com.tabbie.waiter.comun.red.ItemDeRed
import com.tabbie.waiter.comun.red.MesaDeRed
import com.tabbie.waiter.comun.red.MonitorDeConexion
import com.tabbie.waiter.comun.red.RespuestaDeConsulta
import com.tabbie.waiter.comun.red.UmbralesDeRed
import com.tabbie.waiter.comun.red.consultaConTope
import com.tabbie.waiter.sesion.SesionEnMemoria
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * El estado del Salón (DP-109): T05 cada 1 s (el sondeo del Monitor de conexión, DP-115), y en el momento si llega un evento de pedido (DP-110).
 * Una sola instancia, usada desde un solo hilo; solo la red va a [contextoDelTope].
 */
@Singleton
class RepositorioDeSalon(
    private val api: ApiTabbie,
    private val sesionEnMemoria: SesionEnMemoria,
    private val registro: RegistroDiagnostico,
    private val contextoDelTope: CoroutineContext = Dispatchers.IO,
    private val monitor: MonitorDeConexion = MonitorDeConexion(registro)
) {
    @Inject
    constructor(
        api: ApiTabbie,
        sesionEnMemoria: SesionEnMemoria,
        registro: RegistroDiagnostico,
        monitor: MonitorDeConexion
    ) : this(api, sesionEnMemoria, registro, Dispatchers.IO, monitor)

    private val actual = MutableStateFlow<EstadoSalon>(EstadoSalon.Cargando)
    private val periodica = ConsultaPeriodica(CADA_CUANTO) { consultarMesas(it) }

    val estado: StateFlow<EstadoSalon> = actual.asStateFlow()

    /** El estado del Monitor de conexión, para el aviso (TK-06). */
    val conexion: StateFlow<Conexion> get() = monitor.estado

    /** No vuelve: se cancela. */
    suspend fun mantenerAlDia() = periodica.correr()

    fun alLlegar(evento: EventoDeTabbie) {
        when (evento) {
            is EventoDeTabbie.PedidoConfirmado -> {
                registro.anotar(
                    "evento de pedido recibido",
                    Origen.EVENTO.texto,
                    "pedido" to evento.pedidoId,
                    "mesa" to evento.mesa,
                    "sesion" to evento.sesionDeMesaId
                )
                periodica.avisar()
            }

            EventoDeTabbie.PedidoIlegible -> {
                registro.anotar("evento de pedido ilegible", Origen.EVENTO.texto)
                periodica.avisar()
            }

            else -> Unit
        }
    }

    /** Solo con un error: vuelve a Cargando y consulta en el momento. */
    fun volverACargar() {
        if (actual.value != EstadoSalon.Error) return
        actual.value = EstadoSalon.Cargando
        periodica.adelantar()
    }

    fun vaciar() {
        actual.value = EstadoSalon.Cargando
    }

    /** Una consulta de T05 con el restaurantId de la sesión (PA-2); anota y actualiza el estado. */
    suspend fun consultarMesas(origen: Origen = Origen.CONSULTA): ResultadoMesas {
        val restaurantId = sesionEnMemoria.sesion.value?.restaurantId
            ?: return fallo(ResultadoMesas.SinSesion, origen, "motivo" to "sin-sesion")
        val respuesta = consultaConTope(contextoDelTope) { api.mesasActivas(restaurantId) }
        // Con el aviso a la vista, esta es la primera respuesta de la vuelta (DP-118).
        val deLaVuelta = if (monitor.estado.value ==
            Conexion.SIN_CONEXION
        ) {
            Origen.RECONEXION
        } else {
            origen
        }
        return when (respuesta) {
            is RespuestaDeConsulta.Datos -> aplicar(respuesta.valor, deLaVuelta).also {
                monitor.huboRespuesta()
            }

            is RespuestaDeConsulta.Fallo -> if (respuesta.sinConexion) {
                fallo(ResultadoMesas.SinConexion, origen, *respuesta.paraElRegistro()).also {
                    monitor.sinRespuesta()
                }
            } else {
                fallo(ResultadoMesas.Fallida, deLaVuelta, *respuesta.paraElRegistro()).also {
                    monitor.huboRespuesta()
                }
            }
        }
    }

    private fun aplicar(respuesta: List<MesaDeRed>, origen: Origen): ResultadoMesas.Mesas {
        val mesas = respuesta.mapNotNull { mesa ->
            mesa.activeSession?.let { sesion ->
                MesaActiva(
                    numero = mesa.number,
                    sesionDeMesaId = sesion.id,
                    pedidos = sesion.orders.mapNotNull { pedido ->
                        estadoDe(pedido.status)?.let {
                            Pedido(
                                pedido.id,
                                it,
                                pedido.items.map(::itemDe),
                                instanteDe(pedido.confirmedAt)
                            )
                        }
                    },
                    total = sesion.total,
                    comensales = comensalesDe(sesion.users),
                    pagado = sesion.amountPaid,
                    ocupadaDesde = instanteDe(sesion.createdAt),
                    pideAyuda = sesion.requestingHelp ?: false,
                    umbrales = umbralesDe(mesa.restaurant)
                )
            }
        }
        val antes = mesasActuales()
        if (antes != mesas || origen == Origen.RECONEXION) {
            registro.anotar(
                "mesas actualizadas",
                origen.texto,
                "cantidad" to mesas.size,
                "sesiones" to mesas.joinToString(separator = ",", prefix = "[", postfix = "]") {
                    it.sesionDeMesaId.toString()
                }
            )
            val conocidos = antes.orEmpty().flatMap { mesa -> mesa.pedidos.map { it.id } }.toSet()
            mesas.forEach { mesa ->
                mesa.pedidos
                    .filter { it.estado == EstadoDePedido.CONFIRMADO && it.id !in conocidos }
                    .forEach {
                        registro.anotar(
                            "pedido confirmado",
                            origen.texto,
                            "pedido" to it.id,
                            "mesa" to mesa.numero,
                            "sesion" to mesa.sesionDeMesaId
                        )
                    }
            }
        }
        actual.value = if (mesas.isEmpty()) EstadoSalon.SinMesas else EstadoSalon.ConMesas(mesas)
        return ResultadoMesas.Mesas(mesas)
    }

    /** Las mesas que ya se vieron, o null si todavía no hay datos. */
    private fun mesasActuales(): List<MesaActiva>? = when (val ahora = actual.value) {
        is EstadoSalon.ConMesas -> ahora.mesas
        EstadoSalon.SinMesas -> emptyList()
        else -> null
    }

    /** Solo lo que la pantalla muestra; las opciones, por id de la elegida y por id del valor (DP-141). */
    private fun itemDe(item: ItemDeRed) = ItemDePedido(
        id = item.id,
        cantidad = item.quantity,
        producto = item.product?.name,
        categoria = item.product?.category,
        opciones = item.selectedOptions
            .sortedBy { it.id }
            .flatMap { opcion -> opcion.values.sortedBy { it.id }.map { it.description } }
    )

    /** Una fecha ISO 8601 con desfasaje; una ilegible queda nula y no tira la consulta (DP-195). */
    private fun instanteDe(texto: String?): Instant? = texto?.let {
        try {
            OffsetDateTime.parse(it).toInstant()
        } catch (_: DateTimeParseException) {
            null
        }
    }

    /** Todos cuentan; se guardan solo los nombres que se pueden mostrar (DP-196). */
    private fun comensalesDe(usuarios: List<ComensalDeRed>) = Comensales(
        cantidad = usuarios.size,
        nombres = usuarios.mapNotNull { it.name?.trim() }
            .filter { it.isNotEmpty() && '@' !in it }
    )

    private fun umbralesDe(restaurante: UmbralesDeRed?): Umbrales {
        val porDefecto = Umbrales()
        return Umbrales(
            amarillo = restaurante?.yellowTicketSeconds ?: porDefecto.amarillo,
            rojo = restaurante?.redTicketSeconds ?: porDefecto.rojo,
            rojoParpadeante = restaurante?.redPulseTicketSeconds ?: porDefecto.rojoParpadeante
        )
    }

    /** Un `status` que la app no conoce no entra: descarta el pedido, no la consulta. */
    private fun estadoDe(status: String): EstadoDePedido? = when (status) {
        "confirmed" -> EstadoDePedido.CONFIRMADO
        "in_kitchen" -> EstadoDePedido.EN_COCINA
        "canceled" -> EstadoDePedido.CANCELADO
        else -> null
    }

    /** Anota la falla; sin datos y con respuesta fallida, el estado pasa a Error, y con datos conserva lo que había. */
    private fun fallo(
        resultado: ResultadoMesas,
        origen: Origen,
        vararg datos: Pair<String, Any>
    ): ResultadoMesas {
        registro.anotar("consulta de mesas fallida", origen.texto, *datos)
        if (mesasActuales() == null) {
            // Sin respuesta y sin datos, el Salón sigue como estaba (cargando): el aviso es del Monitor.
            if (resultado != ResultadoMesas.SinConexion) actual.value = EstadoSalon.Error
        }
        return resultado
    }

    private companion object {
        val CADA_CUANTO = 1.seconds
    }
}
