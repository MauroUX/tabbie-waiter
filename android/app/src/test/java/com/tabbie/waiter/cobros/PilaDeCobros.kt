// Change tk-15-confirmar-o-eliminar (TK-15) · La pila real de "Confirmar pago" y "Eliminar" contra
// MockWebServer, compartida por ConfirmarPagoTest, EliminarSolicitudTest y BloqueoPorSolicitudTest
// (design D1 a D4 y D6). No cubre ningún scenario por sí sola.
//
// - ReplicaDeCobros: una réplica con estado, como la de verdad (TK-13, DP-157, DP-159): T05 devuelve
//   las mesas ocupadas; T06, las solicitudes de ahora; T12 cobra y borra la solicitud de su
//   paymentRequestId (sin evento, C9) y responde 201; T13 la borra y responde 200, o 404 si no
//   estaba. El test puede forzar un código, cortar la conexión al empezar la respuesta
//   (SocketEffect.CloseSocket) o dejarla sin responder (SocketEffect.Stall), y decidir si un T12 o un
//   T13 que falla igual se registró. Anota cada petición ("MÉTODO /ruta") y el cuerpo de cada T12.
// - ApiSinTiempoReal: ApiTabbie real (Retrofit sobre el cliente de comun/red/) envuelta por
//   delegación, como en MandarACocinaTest: cada T05, T06, T12 y T13 sale de verdad hacia
//   MockWebServer, el hilo de la prueba espera a que la réplica la reciba y la respuesta se lee
//   bloqueando ese hilo. Así cada petición dura 0 ms virtuales, salvo la demora que pide el test
//   (por número de llamada, desde 1) y la petición sin respuesta, que se espera sin bloquear: el
//   tope virtual (4 s de las consultas, 10 s de la acción) la corta.
// - Las solicitudes de los tests, con su JSON de T06 (esquema EventoSolicitudDeCobro de
//   docs/api/openapi.yaml) y la SolicitudDeCobro que la app lee de él. Todo es sintético.
package com.tabbie.waiter.cobros

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.comun.acciones.ReglasDeAcciones
import com.tabbie.waiter.comun.red.ActualizacionDeSalonYCobros
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.ClienteDeAcciones
import com.tabbie.waiter.comun.red.ClienteHttp
import com.tabbie.waiter.comun.red.PETICION_T05
import com.tabbie.waiter.comun.red.PETICION_T06
import com.tabbie.waiter.salon.RepositorioDeSalon
import com.tabbie.waiter.sesion.SesionEnMemoria
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import mockwebserver3.SocketEffect

/**
 * Una solicitud de cobro de los tests. [userId] es el valor tal como lo guarda la app ("12",
 * "guest"; null si no viene); [amount] y [noTipAmount], los montos como texto decimal.
 */
data class SolicitudDeLaReplica(
    val id: String,
    val mesa: Int,
    val sesion: Int,
    val userId: String?,
    val nombre: String?,
    val amount: String,
    val noTipAmount: String?,
    val method: String
) {
    /** El elemento de T06: el userId numérico va como número, y el que no, como texto. */
    fun json(): String = SolicitudesDePrueba.json(
        id,
        mesa,
        sesion,
        userId = userId?.let { if (it.toLongOrNull() != null) it else "\"$it\"" },
        userName = nombre,
        amount = amount,
        noTipAmount = noTipAmount,
        method = method
    )

    /** La SolicitudDeCobro que la app lee de [json]: lo que dibuja "Pagos" y abre el diálogo. */
    fun leida(): SolicitudDeCobro = SolicitudesDePrueba.solicitud(
        id,
        mesa,
        sesion,
        userId = userId,
        nombre = nombre,
        monto = amount,
        montoSinPropina = noTipAmount,
        metodo = method
    )
}

/** Las solicitudes de los tests, con los nombres del salón de ejemplo (inventados). */
object SolicitudesDeAcciones {
    /** HU-07.c1 y c2: Gonzalo (userId 12) en la mesa 1, $ 1.500,00 por POS con $ 150,00 de propina. */
    val gonzalo = SolicitudDeLaReplica(
        id = "sol-gonzalo",
        mesa = 1,
        sesion = 101,
        userId = "12",
        nombre = "Gonzalo",
        amount = "1650",
        noTipAmount = "1500",
        method = "POS"
    )

    /** HU-07.c3: Carla (userId 14) en la mesa 2, $ 1.000,00 en efectivo, sin propina. */
    val carla = SolicitudDeLaReplica(
        id = "sol-carla",
        mesa = 2,
        sesion = 102,
        userId = "14",
        nombre = "Carla",
        amount = "1000",
        noTipAmount = "1000",
        method = "Cash"
    )

    /** Otra solicitud de la mesa 1, de Inés (userId 15), para el evento que llega en la revisión. */
    val ines = SolicitudDeLaReplica(
        id = "sol-ines",
        mesa = 1,
        sesion = 101,
        userId = "15",
        nombre = "Inés",
        amount = "800",
        noTipAmount = "800",
        method = "Cash"
    )

    /** HU-07.h5: una solicitud sin comensal identificado ([userId]) en la [mesa], $ 500,00. */
    fun sinComensal(id: String, userId: String?, mesa: Int = 3, sesion: Int = 103) =
        SolicitudDeLaReplica(
            id = id,
            mesa = mesa,
            sesion = sesion,
            userId = userId,
            nombre = "Nombre Que No Se Ve",
            amount = "500",
            noTipAmount = "500",
            method = "Cash"
        )
}

/** La réplica de T05, T06, T12 y T13 (ver la cabecera). */
class ReplicaDeCobros : Dispatcher() {
    /** Número de mesa → id de su sesión, para T05. */
    private val sesiones = ConcurrentHashMap<Int, Int>()

    /** Las solicitudes de T06, en el orden en que entraron: id → JSON. */
    private val solicitudes = LinkedHashMap<String, String>()

    /** Código con el que responde T12, sin registrar nada salvo [t12RegistraAunqueFalle]. */
    @Volatile
    var codigoDeT12: Int? = null

    @Volatile
    var t12SinRespuesta = false

    @Volatile
    var t12SeCorta = false

    /** Con un T12 que falla, que no responde o que se corta: igual cobró y borró la solicitud. */
    @Volatile
    var t12RegistraAunqueFalle = false

    /** Código con el que responde T13, sin borrar nada salvo [t13BorraAunqueFalle]. */
    @Volatile
    var codigoDeT13: Int? = null

    @Volatile
    var t13SinRespuesta = false

    @Volatile
    var t13SeCorta = false

    /** Con un T13 que falla, que no responde o que se corta: igual borró la solicitud. */
    @Volatile
    var t13BorraAunqueFalle = false

    /** Los números de T06 (desde 1, en el orden en que llegan) que responden 500. */
    val t06QueFallan: MutableSet<Int> = ConcurrentHashMap.newKeySet()

    /** Los números de T06 (desde 1) que la réplica recibe y no responde. */
    val t06SinRespuesta: MutableSet<Int> = ConcurrentHashMap.newKeySet()

    @Volatile
    var t05Falla = false

    @Volatile
    var t05SinRespuesta = false

    /** Cada petición recibida, "MÉTODO /ruta", en orden. */
    val peticiones: MutableList<String> = CopyOnWriteArrayList()

    /** El cuerpo de cada T12, tal como llegó. */
    val cuerposDeT12: MutableList<String> = CopyOnWriteArrayList()

    private var t06Recibidas = 0
    private val candado = ReentrantLock()
    private val llegoOtra = candado.newCondition()

    fun ocuparMesa(numero: Int, sesion: Int = 100 + numero) {
        sesiones[numero] = sesion
    }

    fun ponerSolicitud(solicitud: SolicitudDeLaReplica) = candado.withLock {
        solicitudes[solicitud.id] = solicitud.json()
    }

    fun quitarSolicitud(id: String) = candado.withLock {
        solicitudes.remove(id)
    }

    fun tieneSolicitud(id: String): Boolean = candado.withLock { id in solicitudes }

    fun cuantas(peticion: String): Int = peticiones.count { it == peticion }

    /** Espera, bloqueando el hilo hasta 5 s, a que la réplica haya recibido [cantidad]. */
    fun esperarQueLleguen(cantidad: Int): Boolean = candado.withLock {
        var restante = TimeUnit.SECONDS.toNanos(5)
        while (peticiones.size < cantidad) {
            if (restante <= 0) return false
            restante = llegoOtra.awaitNanos(restante)
        }
        true
    }

    private fun json(codigo: Int, cuerpo: String): MockResponse = MockResponse.Builder()
        .code(codigo)
        .addHeader("Content-Type", "application/json")
        .body(cuerpo)
        .build()

    private fun error(codigo: Int) = json(
        codigo,
        """{"statusCode":$codigo,"message":"Rechazo de la réplica de prueba","error":"Error"}"""
    )

    private val sinResponder: MockResponse
        get() = MockResponse.Builder().onResponseStart(SocketEffect.Stall).build()

    private val cortada: MockResponse
        get() = MockResponse.Builder().onResponseStart(SocketEffect.CloseSocket()).build()

    private fun t05(): String {
        val mesas = sesiones.keys.sorted().map { numero ->
            DatosDePrueba.mesaConOrdenesDeT05(
                20 + numero,
                numero,
                sesiones.getValue(numero),
                "\"4500.00\""
            )
        }
        return DatosDePrueba.respuestaDeT05(*mesas.toTypedArray())
    }

    private fun t06(): MockResponse {
        val numero = ++t06Recibidas
        return when (numero) {
            in t06SinRespuesta -> sinResponder
            in t06QueFallan -> error(500)
            else -> json(200, solicitudes.values.joinToString(",", "[", "]"))
        }
    }

    private fun t12(sesion: Int, cuerpo: String): MockResponse {
        val solicitud = runCatching {
            Json.parseToJsonElement(cuerpo).jsonObject["paymentRequestId"]
                ?.jsonPrimitive?.contentOrNull
        }.getOrNull()
        val falla = t12SinRespuesta || t12SeCorta || codigoDeT12 != null
        if (solicitud != null && (!falla || t12RegistraAunqueFalle)) {
            solicitudes.remove(solicitud)
        }
        val codigo = codigoDeT12
        return when {
            t12SinRespuesta -> sinResponder

            t12SeCorta -> cortada

            codigo != null -> error(codigo)

            else -> json(
                201,
                """{"id":$sesion,"tableId":21,"amountPaid":"1500.00","tips":"150.00",""" +
                    """"total":"4500.00","requestingHelp":false,""" +
                    """"createdAt":"2026-11-19T21:30:00.000Z","closedAt":null}"""
            )
        }
    }

    private fun t13(id: String): MockResponse {
        val falla = t13SinRespuesta || t13SeCorta || codigoDeT13 != null
        val estaba = id in solicitudes
        if (!falla || t13BorraAunqueFalle) solicitudes.remove(id)
        val codigo = codigoDeT13
        return when {
            t13SinRespuesta -> sinResponder

            t13SeCorta -> cortada

            codigo != null -> error(codigo)

            !estaba -> error(404)

            else -> json(
                200,
                """{"requestId":"$id","restaurantId":"${DatosDePrueba.RESTAURANTE_1}"}"""
            )
        }
    }

    override fun dispatch(request: RecordedRequest): MockResponse {
        val ruta = request.url.encodedPath
        val peticion = "${request.method} $ruta"
        val sesionDeT12 = RUTA_T12.matchEntire(ruta)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val idDeT13 = RUTA_T13.matchEntire(ruta)?.groupValues?.getOrNull(1)
        return candado.withLock {
            val respuesta = when {
                peticion == PETICION_T05 && t05SinRespuesta -> sinResponder

                peticion == PETICION_T05 && t05Falla -> error(500)

                peticion == PETICION_T05 -> json(200, t05())

                peticion == PETICION_T06 -> t06()

                request.method == "POST" && sesionDeT12 != null -> {
                    val cuerpo = request.body?.utf8().orEmpty()
                    cuerposDeT12 += cuerpo
                    t12(sesionDeT12, cuerpo)
                }

                request.method == "DELETE" && idDeT13 != null -> t13(idDeT13)

                else -> error(404)
            }
            peticiones.add(peticion)
            llegoOtra.signalAll()
            respuesta
        }
    }

    companion object {
        val RUTA_T12 = Regex("""/table-sessions/(\d+)/pay""")
        val RUTA_T13 = Regex("""/payments/in-person-requests/([^/]+)""")

        fun t12(sesion: Int) = "POST /table-sessions/$sesion/pay"

        fun t13(id: String) = "DELETE /payments/in-person-requests/$id"
    }
}

/** ApiTabbie real, con T05, T06, T12 y T13 hechas sin que corra el tiempo virtual (cabecera). */
class ApiSinTiempoReal(
    private val real: ApiTabbie,
    private val replica: ReplicaDeCobros,
    private val red: CoroutineScope
) : ApiTabbie by real {
    /** Cuánto tarda la app en ver la respuesta de la n-ésima T05 o T06 (desde 1), en ms virtuales. */
    val demorasDeT05 = ConcurrentHashMap<Int, Long>()
    val demorasDeT06 = ConcurrentHashMap<Int, Long>()

    @Volatile
    var demoraDeT12 = 0L

    @Volatile
    var demoraDeT13 = 0L

    private var llamadasDeT05 = 0
    private var llamadasDeT06 = 0

    override suspend fun mesasActivas(restaurantId: String) =
        pedir(demorasDeT05[++llamadasDeT05] ?: 0, replica.t05SinRespuesta) {
            real.mesasActivas(restaurantId)
        }

    override suspend fun solicitudes() = (++llamadasDeT06).let { numero ->
        pedir(demorasDeT06[numero] ?: 0, numero in replica.t06SinRespuesta) {
            real.solicitudes()
        }
    }

    override suspend fun confirmarPago(sesionDeMesaId: Int, cuerpo: CuerpoDeConfirmacion) =
        pedir(demoraDeT12, replica.t12SinRespuesta) {
            real.confirmarPago(sesionDeMesaId, cuerpo)
        }

    override suspend fun eliminarSolicitud(requestId: String) =
        pedir(demoraDeT13, replica.t13SinRespuesta) {
            real.eliminarSolicitud(requestId)
        }

    private suspend fun <T> pedir(
        demoraMs: Long,
        sinRespuesta: Boolean,
        peticion: suspend () -> T
    ): T {
        val recibidas = replica.peticiones.size
        val enCamino = red.async { peticion() }
        try {
            check(replica.esperarQueLleguen(recibidas + 1)) {
                "La petición no llegó a la réplica en 5 s"
            }
            // Sin respuesta: se espera sin bloquear, y el tope virtual la corta.
            if (sinRespuesta) return enCamino.await()
            if (demoraMs > 0) delay(demoraMs)
            return runBlocking { enCamino.await() }
        } finally {
            enCamino.cancel()
        }
    }
}

/** La pila entera: la réplica, la API, Salón, Cobros, las dos acciones y las reglas. */
class PilaDeCobros {
    val registro = RegistroEnLista()
    val replica = ReplicaDeCobros()
    val servidor = MockWebServer()
    val sesionEnMemoria = SesionEnMemoria()

    /** Donde corren las peticiones reales, fuera del tiempo virtual. */
    private val red = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun arrancar() {
        servidor.dispatcher = replica
        servidor.start()
        sesionEnMemoria.guardar(DatosDePrueba.sesion())
    }

    fun detener() {
        red.cancel()
        servidor.close()
    }

    val api: ApiSinTiempoReal by lazy {
        ApiSinTiempoReal(
            ClienteHttp.crearRetrofit(servidor.url("/").toString(), sesionEnMemoria)
                .create(ApiTabbie::class.java),
            replica,
            red
        )
    }
    val salon by lazy {
        RepositorioDeSalon(
            api,
            sesionEnMemoria,
            registro.registro,
            contextoDelTope = EmptyCoroutineContext
        )
    }
    val cobros by lazy {
        RepositorioDeCobros(
            api,
            sesionEnMemoria,
            registro.registro,
            contextoDelTope = EmptyCoroutineContext
        )
    }
    val confirmarPago by lazy { ConfirmarPago(api, cobros, registro.registro) }
    val eliminarSolicitud by lazy { EliminarSolicitud(api, registro.registro) }

    /** Las reglas sobre [alcance] (el backgroundScope del test), con la sesión del mozo. */
    fun reglas(alcance: CoroutineScope): ReglasDeAcciones {
        val cliente = ClienteDeAcciones(
            ActualizacionDeSalonYCobros(salon, cobros, sesionEnMemoria.sesion),
            registro.registro,
            contextoDelTope = EmptyCoroutineContext
        )
        return ReglasDeAcciones(cliente, alcance, sesionEnMemoria.sesion, registro.registro, null)
    }

    /** Las solicitudes que Cobros tiene ahora: lo que dibuja "Pagos". */
    fun solicitudesEnPantalla(): List<SolicitudDeCobro>? = cobros.estado.value.solicitudes

    /** Las líneas del registro de [evento] de la acción [accion], con o sin más campos. */
    fun lineasDe(evento: String, accion: String): List<String> = registro.lineas.filter {
        it.startsWith("${DatosDePrueba.HORA} $evento ") &&
            it.split(" ").contains("accion=$accion")
    }

    /** Las líneas "accion sin actuar" de [accion] con el [motivo]. */
    fun sinActuar(accion: String, motivo: String): List<String> =
        lineasDe("accion sin actuar", accion).filter { it.split(" ").contains("motivo=$motivo") }

    /** Nada de cuerpos, URLs, JWT, nombres de comensales ni emails en el registro (PA-6). */
    fun sinDatosSensibles(vararg nombres: String) {
        (
            listOf(
                "/pay",
                "table-sessions",
                "in-person-requests",
                "http://",
                servidor.url("/").toString(),
                DatosDePrueba.jwt(exp = DatosDePrueba.VENCE),
                "@",
                "paymentRequestId",
                "noTipAmount",
                "Rechazo de la réplica",
                "statusCode"
            ) + nombres
            ).forEach { prohibido ->
            check(registro.lineas.none { it.contains(prohibido) }) {
                "El registro contiene «$prohibido»: ${registro.lineas}"
            }
        }
    }
}
