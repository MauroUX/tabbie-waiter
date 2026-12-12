package com.tabbie.waiter.comun.red

import com.tabbie.waiter.comun.diagnostico.RegistroDiagnostico
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull

enum class Conexion { CON_CONEXION, SIN_CONEXION }

/** Volvió la comunicación; [quitaElAviso] si el aviso estaba a la vista. */
data class Vuelta(val quitaElAviso: Boolean)

/**
 * El Monitor de conexión (TK-06, DP-115, DP-116). El aviso sale cuando pasan [avisoA] sin una
 * respuesta del sondeo, contados desde que [vigilar] arranca o desde la última respuesta; un sondeo
 * sin respuesta ([sinRespuesta]) no cambia la cuenta. Se usa desde un solo hilo.
 */
@Singleton
class MonitorDeConexion(
    private val registro: RegistroDiagnostico,
    private val avisoA: Duration = AVISO_A
) {
    @Inject
    constructor(registro: RegistroDiagnostico) : this(registro, AVISO_A)

    private val actual = MutableStateFlow(Conexion.CON_CONEXION)
    private val avisadas = MutableSharedFlow<Vuelta>(extraBufferCapacity = BUFFER_DE_VUELTAS)
    private val respuestas = Channel<Unit>(Channel.CONFLATED)
    private var huboSinRespuesta = false

    val estado: StateFlow<Conexion> = actual.asStateFlow()

    /** Sin repetición: quien no escucha en el momento no recibe la vuelta. */
    val vueltas: SharedFlow<Vuelta> = avisadas.asSharedFlow()

    /** Llegó una respuesta del sondeo, cualquiera que sea (DP-116). */
    fun huboRespuesta() {
        val conAviso = actual.value == Conexion.SIN_CONEXION
        if (conAviso) {
            actual.value = Conexion.CON_CONEXION
            registro.anotar("aviso de sin conexion quitado", ORIGEN)
        }
        if (conAviso || huboSinRespuesta) avisadas.tryEmit(Vuelta(quitaElAviso = conAviso))
        huboSinRespuesta = false
        respuestas.trySend(Unit)
    }

    /** El sondeo no tuvo respuesta: no cambia el estado ni la cuenta. */
    fun sinRespuesta() {
        huboSinRespuesta = true
    }

    /** No vuelve: se cancela. */
    suspend fun vigilar() {
        respuestas.tryReceive()
        while (true) {
            val llego = withTimeoutOrNull(avisoA) { respuestas.receive() }
            if (llego == null) {
                if (actual.value == Conexion.CON_CONEXION) {
                    actual.value = Conexion.SIN_CONEXION
                    registro.anotar("aviso de sin conexion mostrado", ORIGEN)
                }
                respuestas.receive()
            }
        }
    }

    /** La sesión cambió o se fue: vuelve a con conexión, sin anotar ni avisar. */
    fun reiniciar() {
        actual.value = Conexion.CON_CONEXION
        huboSinRespuesta = false
        respuestas.tryReceive()
    }

    companion object {
        val AVISO_A: Duration = 6_500.milliseconds
        private const val ORIGEN = "monitor"
        private const val BUFFER_DE_VUELTAS = 16
    }
}
