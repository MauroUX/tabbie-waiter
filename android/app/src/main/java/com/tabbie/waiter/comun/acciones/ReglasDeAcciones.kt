package com.tabbie.waiter.comun.acciones

import com.tabbie.waiter.comun.diagnostico.Origen
import com.tabbie.waiter.comun.diagnostico.RegistroDiagnostico
import com.tabbie.waiter.comun.red.ClienteDeAcciones
import com.tabbie.waiter.comun.ui.componentes.TipoDeAviso
import com.tabbie.waiter.sesion.SesionActiva
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

/**
 * Las reglas comunes de las acciones que cambian datos (0007, D1 a D3 de TK-12): el bloqueo por
 * clave, la revisión previa, los envíos con su actualización y el aviso de resultado. Una acción
 * corre en [alcance], el de la app: sigue aunque se limpie el ViewModel que la lanzó, y se corta si
 * cambia la sesión (PA-2). Se usa desde un solo hilo, el principal.
 */
class ReglasDeAcciones(
    private val cliente: ClienteDeAcciones,
    private val alcance: CoroutineScope,
    sesiones: StateFlow<SesionActiva?>,
    private val registro: RegistroDiagnostico,
    private val puntoDeEspera: PuntoDeEsperaDePrueba?
) {
    private val enCurso = MutableStateFlow(emptyMap<ClaveDeAccion, EstadoDeAccion>())
    private val enTarjeta = MutableStateFlow(emptyMap<ClaveDeAccion, Aviso.EnTarjeta>())
    private val alPie = MutableStateFlow<Aviso.AlPie?>(null)
    private val nombres = MutableStateFlow(emptyMap<ClaveDeAccion, String>())

    /** La acción de cada clave tomada, para cortarla y para saber de quién es la clave. */
    private val trabajos = mutableMapOf<ClaveDeAccion, Job>()
    private val vencimientosDeLaTarjeta = mutableMapOf<ClaveDeAccion, Job>()
    private var vencimientoDelPie: Job? = null

    /** Ausente = disponible. */
    val estados: StateFlow<Map<ClaveDeAccion, EstadoDeAccion>> = enCurso.asStateFlow()
    val avisosEnTarjeta: StateFlow<Map<ClaveDeAccion, Aviso.EnTarjeta>> = enTarjeta.asStateFlow()
    val avisoAlPie: StateFlow<Aviso.AlPie?> = alPie.asStateFlow()

    /** Qué acción tiene tomada cada clave, por su nombre (D1 de TK-15). */
    val nombresEnCurso: StateFlow<Map<ClaveDeAccion, String>> = nombres.asStateFlow()

    init {
        val inicial = sesiones.value
        alcance.launch {
            var anterior = inicial
            sesiones.collect { actual ->
                if (actual != anterior) {
                    anterior = actual
                    cortarTodo()
                }
            }
        }
    }

    /**
     * Lanza [accion] y devuelve true; con su clave ya en curso, devuelve false sin hacer nada
     * (HU-04.h5). La clave queda tomada antes de que la acción suspenda.
     */
    fun lanzar(accion: Accion<*, *>): Boolean = lanzarTipada(accion)

    private fun <P, R> lanzarTipada(accion: Accion<P, R>): Boolean {
        val clave = accion.clave
        if (clave in enCurso.value) return false
        nombres.update { it + (clave to accion.nombre) }
        enCurso.update { it + (clave to EstadoDeAccion.EnCurso) }
        quitarDeLaTarjeta(clave)
        val trabajo = alcance.launch(start = CoroutineStart.LAZY) {
            correr(accion, coroutineContext.job)
        }
        trabajos[clave] = trabajo
        trabajo.start()
        return true
    }

    private suspend fun <P, R> correr(accion: Accion<P, R>, propio: Job) {
        val clave = accion.clave
        try {
            when (val revision = accion.revisar()) {
                is Revision.NoActuar -> dejar(clave, revision.aviso)

                is Revision.Actuar -> {
                    puntoDeEspera?.trasLaRevision(clave)
                    val terminada = cliente.ejecutar(
                        accion.nombre,
                        alActualizar = { envio: R ->
                            trasLosEnvios(clave, accion.trasLosEnvios(envio))
                        }
                    ) { accion.enviar(this, revision.datos) }
                    // El aviso de la tarjeta es el del desenlace; si no hay, se quita el anterior.
                    quitarDeLaTarjeta(clave)
                    dejar(clave, accion.desenlace(revision.datos, terminada))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // ClienteDeAcciones ya actualizó antes de relanzarla. Sin el mensaje (PA-6).
            registro.anotar(
                "accion con error inesperado",
                Origen.ACCION.texto,
                "accion" to accion.nombre
            )
        } finally {
            liberar(clave, propio)
        }
    }

    private fun trasLosEnvios(clave: ClaveDeAccion, tras: TrasLosEnvios) {
        when (tras) {
            TrasLosEnvios.SigueEnCurso -> Unit

            is TrasLosEnvios.Actualizando -> {
                enCurso.update { it + (clave to EstadoDeAccion.Actualizando) }
                tras.aviso?.let { ponerEnLaTarjeta(clave, it) }
            }
        }
    }

    /** Solo libera la clave si sigue siendo de [propio]: una cancelada no toca la de la nueva. */
    private fun liberar(clave: ClaveDeAccion, propio: Job) {
        if (trabajos[clave] !== propio) return
        trabajos.remove(clave)
        enCurso.update { it - clave }
        nombres.update { it - clave }
    }

    private fun dejar(clave: ClaveDeAccion, aviso: Aviso?) {
        when (aviso) {
            is Aviso.EnTarjeta -> ponerEnLaTarjeta(clave, aviso)
            is Aviso.AlPie -> ponerAlPie(aviso)
            null -> Unit
        }
    }

    private fun ponerEnLaTarjeta(clave: ClaveDeAccion, aviso: Aviso.EnTarjeta) {
        vencimientosDeLaTarjeta.remove(clave)?.cancel()
        enTarjeta.update { it + (clave to aviso) }
        // Solo el de éxito vence; el de error o de información queda hasta la próxima acción.
        if (aviso.tipo == TipoDeAviso.Exito) {
            vencimientosDeLaTarjeta[clave] = alcance.launch {
                delay(DURACION_AVISO_DE_EXITO)
                enTarjeta.update { it - clave }
                vencimientosDeLaTarjeta.remove(clave)
            }
        }
    }

    private fun quitarDeLaTarjeta(clave: ClaveDeAccion) {
        vencimientosDeLaTarjeta.remove(clave)?.cancel()
        enTarjeta.update { it - clave }
    }

    private fun ponerAlPie(aviso: Aviso.AlPie) {
        vencimientoDelPie?.cancel()
        alPie.value = aviso
        vencimientoDelPie = alcance.launch {
            delay(DURACION_AVISO_AL_PIE)
            alPie.value = null
            vencimientoDelPie = null
        }
    }

    /** Cambió la sesión: se corta lo que corre y no queda nada de la anterior (PA-2). */
    private fun cortarTodo() {
        val cortadas = trabajos.values.toList()
        trabajos.clear()
        cortadas.forEach { it.cancel() }
        vencimientosDeLaTarjeta.values.toList().forEach { it.cancel() }
        vencimientosDeLaTarjeta.clear()
        vencimientoDelPie?.cancel()
        vencimientoDelPie = null
        enCurso.value = emptyMap()
        nombres.value = emptyMap()
        enTarjeta.value = emptyMap()
        alPie.value = null
    }

    companion object {
        val DURACION_AVISO_AL_PIE = 6.seconds
        val DURACION_AVISO_DE_EXITO = 4.seconds
    }
}
