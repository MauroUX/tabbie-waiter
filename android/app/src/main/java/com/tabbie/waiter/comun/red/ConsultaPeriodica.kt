package com.tabbie.waiter.comun.red

import com.tabbie.waiter.comun.diagnostico.Origen
import kotlin.time.Duration
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select

/**
 * Una consulta que se repite, de a una por vez (DP-110): sale al empezar y [cada] tiempo desde que
 * empezó la última. Un evento la adelanta ([avisar]); "Volver a cargar" también ([adelantar]).
 * Se usa desde un solo hilo.
 */
class ConsultaPeriodica(
    private val cada: Duration,
    private val consultar: suspend (Origen) -> Unit
) {
    private val senal = Channel<Unit>(Channel.CONFLATED)
    private var enCurso: Job? = null
    private var origenEnCurso = Origen.CONSULTA
    private var avisada = false
    private var adelantada = false
    private var reconectada = false

    /** No vuelve: se cancela. */
    suspend fun correr() {
        senal.tryReceive()
        coroutineScope {
            var origen = Origen.CONSULTA
            while (true) {
                avisada = false
                adelantada = false
                reconectada = false
                val consulta = launch { consultar(origen) }
                val reloj = launch { delay(cada) }
                enCurso = consulta
                origenEnCurso = origen
                while (!(consulta.isCompleted && hayQueSalir(reloj))) {
                    select<Unit> {
                        if (!consulta.isCompleted) consulta.onJoin {}
                        if (!reloj.isCompleted) reloj.onJoin {}
                        senal.onReceive {}
                    }
                }
                reloj.cancel()
                origen = when {
                    reconectada -> Origen.RECONEXION
                    avisada -> Origen.EVENTO
                    else -> Origen.CONSULTA
                }
            }
        }
    }

    private fun hayQueSalir(reloj: Job) = avisada || adelantada || reconectada || reloj.isCompleted

    /** Llegó un evento: corta la consulta periódica en curso, o espera a la de un evento. */
    fun avisar() {
        avisada = true
        if (origenEnCurso == Origen.CONSULTA) enCurso?.cancel()
        senal.trySend(Unit)
    }

    /** Volvió la comunicación (TK-06): corta la que esté en curso y saca una con origen reconexión. */
    fun reconectar() {
        reconectada = true
        enCurso?.cancel()
        senal.trySend(Unit)
    }

    /** "Volver a cargar": solo cuenta si no hay una consulta en curso. */
    fun adelantar() {
        if (enCurso?.isCompleted == false) return
        adelantada = true
        senal.trySend(Unit)
    }
}
