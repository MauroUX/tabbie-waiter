// Change tk-06-aviso-y-reconexion (TK-06) · Las repeticiones en tiempo real de WS-c5, WS-c6, WS-c7 y
// WS-c9 (DP-122, design D8), con el umbral real del Monitor (6,5 s) y T05 cada 1 s, contra
// MockWebServer. No corre en la CI: Gradle excluye el paquete tiemporeal salvo con -PtiempoReal.
// Cubre los scenarios de spec.md:
// - WS-c5: con las dos formas de corte, el aviso aparece entre los 5 y los 7 s del corte, se anota
//   una sola vez, y la conexión de eventos se cierra por el corte si seguía abierta; 5 por forma.
// - WS-c6: un corte de 3 s no muestra el aviso hasta 10 s después de restablecer; hubo al menos una
//   consulta de mesas fallida desde el corte, y la conexión de eventos, si se cerró, se reabrió;
//   5 por forma.
// - WS-c7: después de un corte de 20 s con el aviso a la vista, la recuperación entera se anota en
//   5 s o menos desde que se restableció, y desde el corte solo llegan GET; 5 por forma. Con no
//   responde, el corte dura al menos 20 s: pasados los 20 s se espera la próxima T05 retenida y se
//   restablece a los 50, 1000, 2000, 3000 o 3950 ms de esa petición (DP-118), así una de las cinco
//   cae justo después de una T05 que queda colgada hasta su tope, el peor caso. La tabla de WS-c7
//   suma la fase medida desde la última T05 retenida ("—" sin red).
// - WS-c9: MockWebServer cerrado 60 s y vuelto a levantar en el mismo puerto: el aviso mientras está
//   cerrado, la recuperación en 5 s o menos, y después un pedido emitido por la conexión reabierta,
//   anotado con origen evento en 2 s o menos; 3 repeticiones.
// El corte cae a 0, 200, 400, 600 u 800 ms de una respuesta de T05 (WS-c9: 0, 333 o 667), uno
// distinto en cada repetición de la misma forma. Las repeticiones de un criterio corren en paralelo,
// cada una con su MockWebServer, su cliente y su app en su hilo. Cada una deja su registro en
// build/evidencias/tk-06/<criterio>-<forma>-<n>.log, y la tanda deja la tabla en
// build/evidencias/tk-06/<criterio>.md antes de fallar. Ninguna se descarta ni se promedia.
package com.tabbie.waiter.tiemporeal

import java.time.Instant
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertTrue
import org.junit.Test

class CortesEnTiempoRealTest {
    private val cincoDesfases = listOf(0L, 200L, 400L, 600L, 800L)

    /** WS-c7 con no responde: a cuántos ms de la última T05 retenida vuelve la comunicación. */
    private val cincoFases = listOf(50L, 1_000L, 2_000L, 3_000L, 3_950L)
    private val ambasFormas = listOf(Forma.SIN_RED, Forma.NO_RESPONDE)

    private val pedidoPorEvento = " pedido confirmado origen=evento pedido=601 mesa=1 sesion=11"
    private val conexionAbierta = " conexion de eventos abierta "
    private val conexionCerrada = " conexion de eventos cerrada "

    private fun ms(desde: Instant, hasta: Instant): Long =
        java.time.Duration.between(desde, hasta).toMillis()

    /** Espera, en tiempo real, hasta [milisegundos] después de [desde]. */
    private suspend fun AppContraMockWebServer.esperarHastaLos(milisegundos: Long, desde: Instant) {
        delay((milisegundos - ms(desde, ahora())).coerceAtLeast(0))
    }

    /** Corre una repetición por forma y desfase, todas en paralelo; escribe la evidencia y falla si alguna no cumple. */
    private fun tanda(
        criterio: String,
        titulo: String,
        formas: List<Forma>,
        desfases: List<Long>,
        medir: suspend (AppContraMockWebServer, Int, Long) -> Repeticion,
        conFase: Boolean = false
    ) {
        val filas = runBlocking {
            formas.flatMap { forma ->
                desfases.mapIndexed { indice, desfase -> Triple(forma, indice + 1, desfase) }
            }.map { (forma, numero, desfase) ->
                async(Dispatchers.IO) { repetir(criterio, forma, numero, desfase, medir) }
            }.awaitAll()
        }
        Evidencias.guardarTabla(criterio, titulo, filas, conFase)
        val noCumplen = filas.filterNot { it.cumple }
        assertTrue(
            "$criterio: no cumplen ${noCumplen.size} de ${filas.size}: " +
                noCumplen.joinToString { "${it.forma.texto}-${it.numero} (${it.detalle})" },
            noCumplen.isEmpty()
        )
    }

    private suspend fun repetir(
        criterio: String,
        forma: Forma,
        numero: Int,
        desfase: Long,
        medir: suspend (AppContraMockWebServer, Int, Long) -> Repeticion
    ): Repeticion {
        var app: AppContraMockWebServer? = null
        return try {
            val creada = AppContraMockWebServer(forma)
            app = creada
            medir(creada, numero, desfase)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Repeticion(forma, numero, desfase, null, null, null, false, "no terminó: ${e.message}")
        } finally {
            app?.let { creada ->
                withContext(NonCancellable) { runCatching { creada.cerrar() } }
                runCatching { Evidencias.guardarRegistro(criterio, forma, numero, creada.lineas) }
            }
        }
    }

    /** Arranca la app, espera una respuesta de T05 y corta [desfase] ms después. */
    private suspend fun AppContraMockWebServer.arrancarYCortar(desfase: Long): Corte {
        arrancar()
        val ultimaT05 = proximaRespuestaDeT05()
        delay(desfase)
        val desdeLinea = lineas.size
        val desdePeticion = cortes.peticiones.size
        val hora = cortar()
        return Corte(hora, ms(ultimaT05, hora), desdeLinea, desdePeticion)
    }

    private class Corte(
        val hora: Instant,
        val desfase: Long,
        val desdeLinea: Int,
        val desdePeticion: Int
    )

    /** Espera hasta 10 s la recuperación anotada desde [desdeLinea]; la hora de la última, o null y lo que falta. */
    private suspend fun AppContraMockWebServer.esperarLaRecuperacion(
        desdeLinea: Int
    ): Pair<Instant?, List<String>> {
        esperarHastaQue(10.seconds) {
            val anotadas = lineasDesde(desdeLinea)
            RECUPERACION.all { texto -> anotadas.any { it.contains(texto) } }
        }
        val anotadas = lineasDesde(desdeLinea)
        val encontradas = RECUPERACION.map { texto -> anotadas.firstOrNull { it.contains(texto) } }
        val faltan = RECUPERACION.zip(encontradas)
            .filter { it.second == null }
            .map { it.first.trim() }
        val ultima = if (faltan.isEmpty()) {
            encontradas.filterNotNull().maxOf { horaDe(it) }
        } else {
            null
        }
        return ultima to faltan
    }

    private suspend fun avisoEntre5y7(
        app: AppContraMockWebServer,
        numero: Int,
        desfase: Long
    ): Repeticion {
        val corte = app.arrancarYCortar(desfase)
        esperarHastaQue(10.seconds) {
            app.lineasDesde(corte.desdeLinea).any { it.contains(AVISO_MOSTRADO) }
        }
        // El corte sigue 2 s más: el aviso no se anota otra vez, y la conexión se cierra si seguía abierta.
        delay(2_000)
        val todas = app.lineasDesde(0)
        val desdeElCorte = todas.drop(corte.desdeLinea)
        val avisos = desdeElCorte.filter { it.contains(AVISO_MOSTRADO) }
        val aviso = avisos.firstOrNull()
        val demora = aviso?.let { ms(corte.hora, horaDe(it)) }
        val hastaElAviso = if (aviso == null) todas else todas.take(todas.indexOf(aviso))
        val seguiaAbierta = hastaElAviso
            .lastOrNull { it.contains(conexionAbierta) || it.contains(conexionCerrada) }
            ?.contains(conexionAbierta) == true
        val cerroPorElCorte = desdeElCorte.any {
            it.contains(" conexion de eventos cerrada origen=eventos motivo=corte-detectado")
        }
        val cumple = demora != null && demora in 5_000..7_000 && avisos.size == 1 &&
            (!seguiaAbierta || cerroPorElCorte)
        return Repeticion(
            app.forma,
            numero,
            corte.desfase,
            corte.hora,
            aviso?.let { horaDe(it) },
            demora,
            cumple,
            "avisos anotados: ${avisos.size}; la conexión de eventos seguía abierta: " +
                "${if (seguiaAbierta) "sí" else "no"}; cerrada por el corte: " +
                if (cerroPorElCorte) "sí" else "no"
        )
    }

    private suspend fun corteCortoSinAviso(
        app: AppContraMockWebServer,
        numero: Int,
        desfase: Long
    ): Repeticion {
        val corte = app.arrancarYCortar(desfase)
        app.esperarHastaLos(3_000, desde = corte.hora)
        val restablecida = app.restablecer()
        app.esperarHastaLos(10_000, desde = restablecida)

        val desdeElCorte = app.lineasDesde(corte.desdeLinea)
        val avisos = desdeElCorte.filter { it.contains(AVISO_MOSTRADO) }
        // La del tope de un sondeo que salió durante el corte puede anotarse después de restablecer.
        val fallidas = desdeElCorte.count { it.contains(" consulta de mesas fallida ") }
        val ultimoCierre = desdeElCorte.indexOfLast { it.contains(conexionCerrada) }
        val reabierta = ultimoCierre < 0 ||
            desdeElCorte.drop(ultimoCierre + 1).any {
                it.contains(" conexion de eventos abierta origen=reconexion respuesta=200 ")
            }
        val cumple = avisos.isEmpty() && fallidas > 0 && reabierta
        return Repeticion(
            app.forma,
            numero,
            corte.desfase,
            corte.hora,
            avisos.firstOrNull()?.let { horaDe(it) },
            null,
            cumple,
            "corte de ${ms(corte.hora, restablecida)} ms; " +
                "avisos hasta 10 s después: ${avisos.size}; " +
                "consultas de mesas fallidas: $fallidas; la conexión de eventos, si se cerró, " +
                "se reabrió: ${if (reabierta) "sí" else "no"}"
        )
    }

    private suspend fun recuperacionTrasVeinte(
        app: AppContraMockWebServer,
        numero: Int,
        desfase: Long
    ): Repeticion {
        val corte = app.arrancarYCortar(desfase)
        app.esperarHastaLos(20_000, desde = corte.hora)
        // No responde: pasados los 20 s, la vuelta cae a [fasePedida] ms de la próxima T05 retenida.
        val fasePedida = if (app.forma == Forma.NO_RESPONDE) cincoFases[numero - 1] else null
        if (fasePedida != null) {
            val retenida = app.proximaT05Retenida()
            app.esperarHastaLos(fasePedida, desde = retenida)
        }
        val avisoAntes = app.lineasDesde(corte.desdeLinea).any { it.contains(AVISO_MOSTRADO) }
        val desdeLaVuelta = app.lineas.size
        val restablecida = app.restablecer()
        // La fase medida, desde la última T05 retenida antes de restablecer.
        val fase = fasePedida?.let { app.ultimaT05RetenidaHasta(restablecida) }
            ?.let { ms(it, restablecida) }

        val (ultima, faltan) = app.esperarLaRecuperacion(desdeLaVuelta)
        val demora = ultima?.let { ms(restablecida, it) }
        val noGet = app.cortes.peticiones
            .drop(corte.desdePeticion)
            .filterNot { it.startsWith("GET ") }
        val cumple = avisoAntes && demora != null && demora <= 5_000 && noGet.isEmpty()
        return Repeticion(
            app.forma,
            numero,
            corte.desfase,
            corte.hora,
            ultima,
            demora,
            cumple,
            "aviso antes de restablecer: ${if (avisoAntes) "sí" else "no"}; restablecida a las " +
                "$restablecida; fase pedida: ${fasePedida ?: "—"} ms; " +
                "faltan: ${faltan.ifEmpty { listOf("nada") }}; no GET: $noGet",
            fase
        )
    }

    private suspend fun reinicioDeSesentaSegundos(
        app: AppContraMockWebServer,
        numero: Int,
        desfase: Long
    ): Repeticion {
        val corte = app.arrancarYCortar(desfase)
        app.esperarHastaLos(60_000, desde = corte.hora)
        val aviso = app.lineasDesde(corte.desdeLinea).firstOrNull { it.contains(AVISO_MOSTRADO) }
        val avisoMientras = aviso != null && !horaDe(aviso).isBefore(corte.hora)
        val desdeLaVuelta = app.lineas.size
        val restablecida = app.restablecer()

        val (ultima, faltan) = app.esperarLaRecuperacion(desdeLaVuelta)
        val demora = ultima?.let { ms(restablecida, it) }
        var demoraDelPedido: Long? = null
        if (ultima != null) {
            val emitido = app.emitirPedido()
            esperarHastaQue(5.seconds) { app.lineasDesde(0).any { it.contains(pedidoPorEvento) } }
            demoraDelPedido = app.lineasDesde(0)
                .firstOrNull { it.contains(pedidoPorEvento) }
                ?.let { ms(emitido, horaDe(it)) }
        }
        val cumple = avisoMientras && demora != null && demora <= 5_000 &&
            demoraDelPedido != null && demoraDelPedido <= 2_000
        return Repeticion(
            app.forma,
            numero,
            corte.desfase,
            corte.hora,
            ultima,
            demora,
            cumple,
            "aviso mientras estaba cerrado: ${if (avisoMientras) "sí" else "no"}; volvió a " +
                "aceptar a las $restablecida; faltan: ${faltan.ifEmpty { listOf("nada") }}; " +
                "pedido por evento en ${demoraDelPedido ?: "—"} ms"
        )
    }

    @Test
    fun `WS-c5 · con las dos formas de corte, el aviso sale entre los 5 y 7 s, 10 de 10 veces`() =
        tanda(
            "WS-c5",
            "El aviso aparece entre los 5 y los 7 s del corte",
            ambasFormas,
            cincoDesfases,
            ::avisoEntre5y7
        )

    @Test
    fun `WS-c6 · un corte de 3 s, de las dos formas, no muestra el aviso, 10 de 10 veces`() = tanda(
        "WS-c6",
        "Un corte de 3 s no muestra el aviso",
        ambasFormas,
        cincoDesfases,
        ::corteCortoSinAviso
    )

    @Test
    fun `WS-c7 · tras un corte de 20 s, la app se recupera sola en 5 s o menos, 10 de 10 veces`() =
        tanda(
            "WS-c7",
            "Después de un corte de 20 s, la recuperación en 5 s o menos",
            ambasFormas,
            cincoDesfases,
            ::recuperacionTrasVeinte,
            conFase = true
        )

    @Test
    fun `WS-c9 · con MockWebServer detenido 60 s, la app se reconecta sola, 3 de 3 veces`() = tanda(
        "WS-c9",
        "MockWebServer detenido 60 s y vuelto a levantar en el mismo puerto",
        listOf(Forma.SIN_RED),
        listOf(0L, 333L, 667L),
        ::reinicioDeSesentaSegundos
    )
}
