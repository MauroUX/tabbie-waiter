package com.tabbie.waiter.cobros

import com.tabbie.waiter.comun.diagnostico.Origen
import com.tabbie.waiter.comun.diagnostico.RegistroDiagnostico
import com.tabbie.waiter.comun.eventos.EventoDeTabbie
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.ConsultaPeriodica
import com.tabbie.waiter.comun.red.RespuestaDeConsulta
import com.tabbie.waiter.comun.red.consultaConTope
import com.tabbie.waiter.salon.EstadoSalon
import com.tabbie.waiter.sesion.SesionEnMemoria
import java.math.BigDecimal
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class SolicitudDeCobro(
    val id: String,
    val mesa: Int,
    val sesionDeMesaId: Int,
    val userId: String?,
    val monto: BigDecimal,
    val montoSinPropina: BigDecimal?,
    val metodo: String,
    val nombre: String? = null
) {
    /** Sin el nombre del comensal: un registro o un mensaje de error que la imprima no lo filtra (PA-6). */
    override fun toString(): String =
        "SolicitudDeCobro(id=$id, mesa=$mesa, sesionDeMesaId=$sesionDeMesaId, metodo=$metodo)"
}

/** Lo que encontró la actualización de solicitudes antes de terminar una acción (DP-153). */
sealed interface ResultadoDeSolicitudes {
    data class Solicitudes(val solicitudes: List<SolicitudDeCobro>) : ResultadoDeSolicitudes

    data object SinConexion : ResultadoDeSolicitudes

    data object Fallida : ResultadoDeSolicitudes

    data object SinSesion : ResultadoDeSolicitudes
}

data class Cobro(val id: Int, val monto: BigDecimal, val metodo: String?, val userId: Int?)

data class EstadoDeCobros(
    val solicitudes: List<SolicitudDeCobro>? = null,
    val cobros: Map<Int, List<Cobro>> = emptyMap(),
    val errorSinDatos: Boolean = false
)

/**
 * Las solicitudes de cobro (T06) y los cobros de cada mesa (T07), cada 15 s (DP-109). T06 sale también
 * en el momento si llega un evento de solicitud (DP-110). Se usa desde un solo hilo; solo la red va a
 * [contextoDelTope].
 */
@Singleton
class RepositorioDeCobros(
    private val api: ApiTabbie,
    private val sesionEnMemoria: SesionEnMemoria,
    private val registro: RegistroDiagnostico,
    private val contextoDelTope: CoroutineContext = Dispatchers.IO
) {
    @Inject
    constructor(
        api: ApiTabbie,
        sesionEnMemoria: SesionEnMemoria,
        registro: RegistroDiagnostico
    ) : this(api, sesionEnMemoria, registro, Dispatchers.IO)

    private val actual = MutableStateFlow(EstadoDeCobros())
    private val solicitudesPeriodicas = ConsultaPeriodica(CADA_CUANTO) { consultarSolicitudes(it) }

    /** Sube con cada evento de solicitud: una T06 que salió antes no pisa lo que cambió el evento. */
    private var versionDeEventos = 0
    private var solicitudesVistas = false

    /** Cada T06 toma un número al salir; una respuesta no se aplica si una que salió después ya se aplicó. */
    private var t06Salidas = 0
    private var t06Aplicada = 0

    /** Las T06 en curso y lo que cambiaron los eventos que llegaron mientras tanto (D2 y D6 de TK-15). */
    private val t06EnCurso = mutableListOf<CambiosDuranteLaT06>()

    private class CambiosDuranteLaT06 {
        val agregadas = mutableListOf<SolicitudDeCobro>()
        val quitadas = mutableSetOf<String>()

        val hay get() = agregadas.isNotEmpty() || quitadas.isNotEmpty()

        fun agrego(solicitud: SolicitudDeCobro) {
            quitadas -= solicitud.id
            agregadas.removeAll { it.id == solicitud.id }
            agregadas += solicitud
        }

        fun quito(solicitudId: String) {
            agregadas.removeAll { it.id == solicitudId }
            quitadas += solicitudId
        }
    }

    /** La ronda de T07, desde que arranca; null antes (todavía no hay mesas) y después de cortarse. */
    private var rondas: ConsultaPeriodica? = null

    /** Se reconectó antes de la primera ronda de T07: esa primera sale con origen reconexión. */
    private var primeraRondaConReconexion = false

    val estado: StateFlow<EstadoDeCobros> = actual.asStateFlow()

    /** No vuelve: se cancela. T07 arranca cuando [mesas] tiene datos por primera vez. */
    suspend fun mantenerAlDia(mesas: StateFlow<EstadoSalon>) {
        coroutineScope {
            launch { solicitudesPeriodicas.correr() }
            launch {
                mesas.first { it is EstadoSalon.ConMesas || it is EstadoSalon.SinMesas }
                val periodica = ConsultaPeriodica(CADA_CUANTO) { origen ->
                    val deLaRonda = if (primeraRondaConReconexion) Origen.RECONEXION else origen
                    primeraRondaConReconexion = false
                    rondaDeCobros(mesas, deLaRonda)
                }
                rondas = periodica
                try {
                    periodica.correr()
                } finally {
                    rondas = null
                }
            }
        }
    }

    fun alLlegar(evento: EventoDeTabbie) {
        when (evento) {
            is EventoDeTabbie.SolicitudPedida -> {
                versionDeEventos++
                t06EnCurso.forEach { it.agrego(evento.solicitud) }
                agregar(evento.solicitud)
                solicitudesPeriodicas.avisar()
            }

            is EventoDeTabbie.SolicitudQuitada -> {
                versionDeEventos++
                t06EnCurso.forEach { it.quito(evento.solicitudId) }
                quitar(evento.solicitudId)
                solicitudesPeriodicas.avisar()
            }

            EventoDeTabbie.SolicitudIlegible -> {
                versionDeEventos++
                registro.anotar("evento de solicitud ilegible", Origen.EVENTO.texto)
                solicitudesPeriodicas.avisar()
            }

            else -> Unit
        }
    }

    /** Volvió la comunicación (TK-06): corta T06 y T07 en curso y las saca con origen reconexión. */
    fun reconectar() {
        solicitudesPeriodicas.reconectar()
        rondas?.reconectar() ?: run { primeraRondaConReconexion = true }
    }

    /**
     * La T06 de la revisión previa de confirmar: devuelve lo que trajo esa T06, sin las solicitudes que
     * quitó un evento llegado mientras estaba en curso, y sin sumar las que agregó (D2 y D6 de TK-15).
     */
    suspend fun revisarSolicitudes(): ResultadoDeSolicitudes =
        consultarSolicitudes(Origen.ACCION, loQueTrajo = true)

    /**
     * La T06 de la actualización antes de terminar una acción (DP-153): lo que trajo, más las que agregó
     * un evento llegado mientras estaba en curso, sin las que quitó (D2 y D6 de TK-15).
     */
    suspend fun actualizarSolicitudes(): ResultadoDeSolicitudes =
        consultarSolicitudes(Origen.ACCION)

    /**
     * "Volver a cargar" del error de "Pagos": lo que pide el mozo, no un reintento. Solo actúa si T06
     * falló sin datos (D5): vuelve a carga y saca la consulta en el momento.
     */
    fun volverACargar() {
        if (!actual.value.errorSinDatos) return
        actual.value = actual.value.copy(errorSinDatos = false)
        solicitudesPeriodicas.adelantar()
    }

    fun vaciar() {
        versionDeEventos++
        solicitudesVistas = false
        primeraRondaConReconexion = false
        actual.value = EstadoDeCobros()
    }

    private fun agregar(solicitud: SolicitudDeCobro) {
        // Sin la primera T06 no hay lista que completar (DP-111): la T06 que sale con el evento la trae.
        val actuales = actual.value.solicitudes ?: return
        if (actuales.any { it.id == solicitud.id }) return
        actual.value = actual.value.copy(solicitudes = actuales + solicitud)
        anotarSolicitud("solicitud agregada", Origen.EVENTO, solicitud)
    }

    private fun quitar(solicitudId: String) {
        val actuales = actual.value.solicitudes.orEmpty()
        val quitada = actuales.firstOrNull { it.id == solicitudId } ?: return
        actual.value = actual.value.copy(solicitudes = actuales - quitada)
        anotarSolicitud("solicitud quitada", Origen.EVENTO, quitada)
    }

    private fun anotarSolicitud(que: String, origen: Origen, solicitud: SolicitudDeCobro) {
        registro.anotar(
            que,
            origen.texto,
            "solicitud" to solicitud.id,
            "mesa" to solicitud.mesa,
            "sesion" to solicitud.sesionDeMesaId
        )
    }

    private suspend fun consultarSolicitudes(
        origen: Origen,
        loQueTrajo: Boolean = false
    ): ResultadoDeSolicitudes {
        val cambios = CambiosDuranteLaT06()
        t06EnCurso += cambios
        try {
            return consultarSolicitudes(origen, loQueTrajo, cambios)
        } finally {
            t06EnCurso -= cambios
        }
    }

    private suspend fun consultarSolicitudes(
        origen: Origen,
        loQueTrajo: Boolean,
        cambios: CambiosDuranteLaT06
    ): ResultadoDeSolicitudes {
        val version = versionDeEventos
        val numero = ++t06Salidas
        val respuesta = consultar { api.solicitudes() }
        if (respuesta is RespuestaDeConsulta.Fallo) {
            registro.anotar(
                "consulta de solicitudes fallida",
                origen.texto,
                *respuesta.paraElRegistro()
            )
            val sinDatos = actual.value.solicitudes == null
            if (sinDatos && respuesta.sinConexion) {
                // Un corte no es un error de T06: "Pagos" vuelve a carga, con el aviso de la navegación.
                actual.value = actual.value.copy(errorSinDatos = false)
            } else if (sinDatos && respuesta.motivo != "sin-sesion") {
                actual.value = actual.value.copy(errorSinDatos = true)
            }
            return when {
                respuesta.sinConexion -> ResultadoDeSolicitudes.SinConexion
                respuesta.motivo == "sin-sesion" -> ResultadoDeSolicitudes.SinSesion
                else -> ResultadoDeSolicitudes.Fallida
            }
        }
        val elementos = (respuesta as RespuestaDeConsulta.Datos).valor
        val leidas = elementos.map { LectorDeSolicitudes.leer(it) }
        val solicitudes = leidas.filterNotNull()
        // Ya llegó otro evento, que pidió otra consulta: esta respuesta puede estar vieja y no se
        // aplica al estado (DP-110). Lo que devuelve suma o resta lo que cambiaron los eventos que
        // llegaron mientras estaba en curso: la revisión, solo lo que quitaron; la actualización,
        // también lo que agregaron (D2 y D6 de TK-15).
        if (version != versionDeEventos || numero < t06Aplicada) {
            val sinQuitadas = solicitudes.filter { it.id !in cambios.quitadas }
            val devuelta = when {
                !cambios.hay -> if (loQueTrajo) solicitudes else actual.value.solicitudes.orEmpty()

                loQueTrajo -> sinQuitadas

                else -> sinQuitadas + cambios.agregadas.filter { agregada ->
                    solicitudes.none { it.id == agregada.id }
                }
            }
            return ResultadoDeSolicitudes.Solicitudes(devuelta)
        }
        t06Aplicada = numero
        aplicar(solicitudes, ilegibles = leidas.size - solicitudes.size, origen = origen)
        return ResultadoDeSolicitudes.Solicitudes(actual.value.solicitudes.orEmpty())
    }

    private fun aplicar(recibidas: List<SolicitudDeCobro>, ilegibles: Int, origen: Origen) {
        val antes = actual.value.solicitudes
        // T06 llega sin orden: lo que ya estaba conserva su lugar y lo nuevo va al final.
        val porId = recibidas.associateBy { it.id }
        val idsAntes = antes.orEmpty().map { it.id }.toSet()
        val solicitudes = antes.orEmpty().mapNotNull { porId[it.id] } +
            recibidas.filter { it.id !in idsAntes }
        if (!solicitudesVistas || antes != solicitudes || origen == Origen.RECONEXION) {
            registro.anotar(
                "solicitudes actualizadas",
                origen.texto,
                *buildList<Pair<String, Any>> {
                    add("cantidad" to solicitudes.size)
                    if (ilegibles > 0) add("ilegibles" to ilegibles)
                }.toTypedArray()
            )
            val idsAhora = solicitudes.map { it.id }.toSet()
            solicitudes.filter { it.id !in idsAntes }
                .forEach { anotarSolicitud("solicitud agregada", origen, it) }
            antes.orEmpty().filter { it.id !in idsAhora }
                .forEach { anotarSolicitud("solicitud quitada", origen, it) }
        }
        solicitudesVistas = true
        actual.value = actual.value.copy(solicitudes = solicitudes, errorSinDatos = false)
    }

    /** T07 de a una mesa por vez: el cliente deja 5 conexiones por host y el stream ya ocupa una. */
    private suspend fun rondaDeCobros(mesas: StateFlow<EstadoSalon>, origen: Origen) {
        val sesiones = when (val ahora = mesas.value) {
            is EstadoSalon.ConMesas -> ahora.mesas.map { it.sesionDeMesaId }
            EstadoSalon.SinMesas -> emptyList()
            else -> return
        }
        actual.value = actual.value.copy(cobros = actual.value.cobros.filterKeys { it in sesiones })
        if (sesiones.isEmpty() && origen == Origen.RECONEXION) {
            registro.anotar("cobros actualizados", origen.texto, "cantidad" to 0)
        }
        sesiones.forEach { consultarCobros(it, origen) }
    }

    private suspend fun consultarCobros(sesionDeMesaId: Int, origen: Origen) {
        when (val respuesta = consultar { api.cobros(sesionDeMesaId) }) {
            is RespuestaDeConsulta.Fallo -> registro.anotar(
                "consulta de cobros fallida",
                origen.texto,
                "sesion" to sesionDeMesaId,
                *respuesta.paraElRegistro()
            )

            is RespuestaDeConsulta.Datos -> {
                val cobros = respuesta.valor.map { Cobro(it.id, it.amount, it.method, it.userId) }
                val cambio = actual.value.cobros[sesionDeMesaId] != cobros
                if (!cambio && origen != Origen.RECONEXION) return
                actual.value =
                    actual.value.copy(cobros = actual.value.cobros + (sesionDeMesaId to cobros))
                registro.anotar(
                    "cobros actualizados",
                    origen.texto,
                    "sesion" to sesionDeMesaId,
                    "cantidad" to cobros.size
                )
            }
        }
    }

    private suspend fun <T> consultar(bloque: suspend () -> T): RespuestaDeConsulta<T> =
        if (sesionEnMemoria.sesion.value == null) {
            RespuestaDeConsulta.Fallo(sinConexion = false, motivo = "sin-sesion")
        } else {
            consultaConTope(contextoDelTope, bloque)
        }

    private companion object {
        val CADA_CUANTO = 15.seconds
    }
}
