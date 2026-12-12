// Change tk-06-aviso-y-reconexion (TK-06) · Ayuda de las repeticiones en tiempo real de WS-c5, WS-c6,
// WS-c7 y WS-c9 (DP-122, design D8). No corre en la CI: Gradle excluye el paquete tiemporeal salvo
// con -PtiempoReal.
// Cada repetición tiene su MockWebServer, que hace de réplica con dos mesas y anota la hora de cada
// respuesta de T05 y de cada T05 que retiene sin contestar; su cliente HTTP; su sesión; y la app real (la sincronización, el Monitor con su
// umbral real, el Salón, Cobros y Eventos) en su propio hilo, con el registro de diagnóstico con la
// hora real en una lista. Es la medición: acá, y solo acá, la hora sale del reloj del sistema.
package com.tabbie.waiter.tiemporeal

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.ReplicaConCortes
import com.tabbie.waiter.Sincronizacion
import com.tabbie.waiter.cobros.RepositorioDeCobros
import com.tabbie.waiter.comun.diagnostico.RegistroEnLogcat
import com.tabbie.waiter.comun.eventos.Eventos
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.ClienteHttp
import com.tabbie.waiter.comun.red.MonitorDeConexion
import com.tabbie.waiter.esperarHasta
import com.tabbie.waiter.salon.RepositorioDeSalon
import com.tabbie.waiter.sesion.SesionEnMemoria
import java.io.File
import java.time.Clock
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import mockwebserver3.MockWebServer

/** Las dos formas de corte de walking-skeleton.md, sección 4. */
enum class Forma(val texto: String) {
    SIN_RED("sin-red"),
    NO_RESPONDE("no-responde")
}

/** Lo que anota la recuperación (WS-c7 y WS-c9), en cualquier orden. */
val RECUPERACION = listOf(
    " mesas actualizadas origen=reconexion ",
    " solicitudes actualizadas origen=reconexion ",
    " cobros actualizados origen=reconexion sesion=11 ",
    " cobros actualizados origen=reconexion sesion=12 ",
    " conexion de eventos abierta origen=reconexion respuesta=200 ",
    " aviso de sin conexion quitado origen=monitor"
)

const val AVISO_MOSTRADO = " aviso de sin conexion mostrado origen=monitor"

/** La hora con que el registro empieza [linea]. */
fun horaDe(linea: String): Instant = Instant.parse(linea.substringBefore(' '))

/** Espera a que se cumpla [condicion], como mucho [plazo]; dice si se cumplió. */
suspend fun esperarHastaQue(plazo: Duration, condicion: () -> Boolean): Boolean =
    withTimeoutOrNull(plazo) {
        while (!condicion()) delay(10)
        true
    } ?: false

class AppContraMockWebServer(val forma: Forma) {
    val reloj: Clock = Clock.systemUTC()
    val lineas: MutableList<String> = CopyOnWriteArrayList()
    private val registro = RegistroEnLogcat(reloj) { lineas.add(it) }
    private val respuestasDeT05 = Channel<Instant>(Channel.CONFLATED)

    /** La hora de cada T05 que el servidor retuvo sin contestar, con no responde, en orden. */
    private val t05Retenidas: MutableList<Instant> = CopyOnWriteArrayList()
    val cortes = ReplicaConCortes(
        alResponderMesas = { respuestasDeT05.trySend(reloj.instant()) },
        alRetenerMesas = { t05Retenidas.add(reloj.instant()) }
    )

    @Volatile
    private var servidor: MockWebServer
    private val puerto: Int
    private val hilo = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val alcance = CoroutineScope(SupervisorJob() + hilo)
    private val sincronizacion: Sincronizacion
    private var app: Job? = null

    @Volatile
    private var horaDeEmision: Instant? = null

    init {
        cortes.replica.mesas = mesas(con601 = false)
        servidor = cortes.levantar()
        puerto = servidor.port
        val sesionEnMemoria = SesionEnMemoria()
        sesionEnMemoria.guardar(DatosDePrueba.sesion())
        val urlBase = servidor.url("/").toString()
        val api = ClienteHttp.crearRetrofit(urlBase, sesionEnMemoria).create(ApiTabbie::class.java)
        val monitor = MonitorDeConexion(registro)
        sincronizacion = Sincronizacion(
            sesionEnMemoria.sesion,
            Eventos(ClienteHttp.crear(sesionEnMemoria), urlBase, registro, monitor = monitor),
            RepositorioDeSalon(api, sesionEnMemoria, registro, monitor = monitor),
            RepositorioDeCobros(api, sesionEnMemoria, registro),
            monitor
        )
    }

    /** T05 con las mesas 1 y 2 y un pedido en cada una; con [con601], la mesa 1 suma el 601. */
    private fun mesas(con601: Boolean): String {
        val deLaMesa1 = listOfNotNull(
            DatosDePrueba.pedidoDeT05(501, "confirmed", 1),
            if (con601) DatosDePrueba.pedidoDeT05(601, "confirmed", 1) else null
        )
        return DatosDePrueba.respuestaDeT05(
            DatosDePrueba.mesaConPedidos(21, 1, 11, *deLaMesa1.toTypedArray()),
            DatosDePrueba.mesaConPedidos(22, 2, 12, DatosDePrueba.pedidoDeT05(502, "confirmed", 2))
        )
    }

    /** Arranca la app en su hilo y espera a que esté al día. */
    suspend fun arrancar() {
        app = alcance.launch { sincronizacion.correr() }
        listOf(
            " conexion de eventos abierta origen=sesion respuesta=200 ",
            " mesas actualizadas origen=consulta cantidad=2 sesiones=[11,12]",
            " solicitudes actualizadas origen=consulta cantidad=0",
            " cobros actualizados origen=consulta sesion=11 cantidad=0",
            " cobros actualizados origen=consulta sesion=12 cantidad=0"
        ).forEach { texto ->
            esperarHasta("al arrancar: $texto") { lineasDesde(0).any { it.contains(texto) } }
        }
    }

    /** Espera la próxima respuesta de T05, sin contar las de antes, y devuelve su hora. */
    suspend fun proximaRespuestaDeT05(): Instant {
        var vieja = respuestasDeT05.tryReceive()
        while (vieja.isSuccess) vieja = respuestasDeT05.tryReceive()
        return respuestasDeT05.receive()
    }

    /** Espera la próxima T05 que el servidor retiene, sin contar las de antes, y devuelve su hora. */
    suspend fun proximaT05Retenida(): Instant {
        val antes = t05Retenidas.size
        esperarHasta("el servidor retiene otra T05") { t05Retenidas.size > antes }
        return t05Retenidas[antes]
    }

    /** La hora de la última T05 retenida no después de [hora], o null si no hubo ninguna. */
    fun ultimaT05RetenidaHasta(hora: Instant): Instant? =
        t05Retenidas.toList().lastOrNull { !it.isAfter(hora) }

    /** Corta la comunicación y devuelve la hora del corte. Bloquea: va fuera del hilo de la app. */
    fun cortar(): Instant {
        val hora = reloj.instant()
        when (forma) {
            Forma.SIN_RED -> cortes.cortarSinRed(servidor)
            Forma.NO_RESPONDE -> cortes.cortado = true
        }
        return hora
    }

    /** Restablece la comunicación y devuelve la hora; sin red, cuando el servidor nuevo ya acepta. */
    fun restablecer(): Instant {
        when (forma) {
            Forma.SIN_RED -> servidor = cortes.levantarDeNuevo(puerto)
            Forma.NO_RESPONDE -> cortes.cortado = false
        }
        return reloj.instant()
    }

    /**
     * Emite el pedido 601 por la conexión abierta. Justo antes de escribirlo, lo suma a T05 y anota la
     * hora, que devuelve.
     */
    suspend fun emitirPedido(): Instant {
        cortes.stream.emitir(
            DatosDePrueba.EVENTO_PEDIDO,
            DatosDePrueba.dataDePedido(601, numeroDeMesa = 1, sesionId = 11)
        ) {
            cortes.replica.mesas = mesas(con601 = true)
            horaDeEmision = reloj.instant()
        }
        esperarHasta("el stream va a escribir el pedido") { horaDeEmision != null }
        return checkNotNull(horaDeEmision)
    }

    fun lineasDesde(indice: Int): List<String> = lineas.toList().drop(indice)

    fun ahora(): Instant = reloj.instant()

    /** Corta la app y cierra el servidor. */
    suspend fun cerrar() {
        app?.cancelAndJoin()
        cortes.soltarLosStreams()
        servidor.close()
        hilo.close()
    }
}

/** La evidencia de cada criterio: el registro de cada repetición y la tabla (DP-122). */
object Evidencias {
    /** Relativa al directorio de trabajo de la prueba, que es android/app. */
    private val carpeta = File("build/evidencias/tk-06")

    fun guardarRegistro(criterio: String, forma: Forma, numero: Int, lineas: List<String>) {
        carpeta.mkdirs()
        File(carpeta, "$criterio-${forma.texto}-$numero.log")
            .writeText(lineas.joinToString(separator = "\n", postfix = "\n"))
    }

    /** Con [conFase], suma la columna de la fase de la vuelta respecto de la última T05 retenida. */
    fun guardarTabla(
        criterio: String,
        titulo: String,
        filas: List<Repeticion>,
        conFase: Boolean = false
    ) {
        carpeta.mkdirs()
        val texto = buildString {
            appendLine("# $criterio · $titulo")
            appendLine()
            appendLine(
                "| Repetición | Forma | Desfase del corte (ms) | " +
                    (if (conFase) "Fase de la vuelta (ms) | " else "") +
                    "Hora del corte | Hora medida | Demora (ms) | Cumple | Detalle |"
            )
            appendLine("|---".repeat(if (conFase) 9 else 8) + "|")
            filas.forEach { fila ->
                appendLine(
                    "| ${fila.numero} | ${fila.forma.texto} | ${fila.desfase ?: "—"} | " +
                        (if (conFase) "${fila.fase ?: "—"} | " else "") +
                        "${fila.horaDelCorte ?: "—"} | ${fila.horaMedida ?: "—"} | " +
                        "${fila.demora ?: "—"} | ${if (fila.cumple) "sí" else "no"} | ${fila.detalle} |"
                )
            }
            appendLine()
            appendLine("Cumplen ${filas.count { it.cumple }} de ${filas.size}.")
        }
        File(carpeta, "$criterio.md").writeText(texto)
    }
}

/**
 * Una fila de la tabla: lo que midió una repetición. [fase] es cuántos ms después de la última T05
 * retenida se restableció la comunicación (WS-c7 con no responde); en las demás, null.
 */
data class Repeticion(
    val forma: Forma,
    val numero: Int,
    val desfase: Long?,
    val horaDelCorte: Instant?,
    val horaMedida: Instant?,
    val demora: Long?,
    val cumple: Boolean,
    val detalle: String,
    val fase: Long? = null
)
