// Change tk-07-cliente-de-acciones (TK-07) · Las repeticiones de WS-c11 en tiempo real (scenario
// WS-c11, "se repite 10 veces con cada forma, en tiempo real y en paralelo, y pasa solo si las 20
// cumplen"; design D8, DP-122). No corre en la CI: Gradle excluye el paquete tiemporeal salvo con
// -PtiempoReal.
// Cada repetición tiene su MockWebServer (ReplicaDeT11) y su app real (AppDeT11), con el cliente de
// las acciones en su contexto por defecto (IO) y el callTimeout real de OkHttp, y el registro de
// diagnóstico con la hora real en una lista: acá, y solo acá, la hora sale del reloj del sistema.
// Las 20 corren en paralelo. Cada una cumple si:
// - la réplica recibió una sola T11;
// - retiene: la acción es sin respuesta, y el registro anota su resultado entre 10000 y 10500 ms
//   después de "accion enviada"; se desconecta: la acción es fallida;
// - una T05 y una T06 llegaron después de la T11 y antes de que la acción volviera;
// - el registro anota una sola "accion enviada", y "accion terminada" a 14000 ms o menos de ella.
// Cada una deja su registro en build/evidencias/tk-07/WS-c11-<forma>-<n>.log, y la tanda deja la
// tabla en build/evidencias/tk-07/WS-c11.md antes de fallar. Ninguna se descarta ni se promedia.
package com.tabbie.waiter.tiemporeal

import com.tabbie.waiter.comun.diagnostico.RegistroEnLogcat
import com.tabbie.waiter.comun.red.AppDeT11
import com.tabbie.waiter.comun.red.CUERPO_DE_T11
import com.tabbie.waiter.comun.red.FormaDeT11
import com.tabbie.waiter.comun.red.PETICION_T05
import com.tabbie.waiter.comun.red.PETICION_T06
import com.tabbie.waiter.comun.red.PETICION_T11
import com.tabbie.waiter.comun.red.ReplicaDeT11
import com.tabbie.waiter.comun.red.ResultadoDeAccion
import com.tabbie.waiter.comun.red.SESION_DE_LA_MESA_1
import java.io.File
import java.time.Clock
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockWebServer
import org.junit.Assert.assertTrue
import org.junit.Test

class WsC11EnTiempoRealTest {
    private val repeticiones = 10

    /** Relativa al directorio de trabajo de la prueba, que es android/app. */
    private val carpeta = File("build/evidencias/tk-07")

    /** Lo que midió una repetición: una fila de la tabla. */
    private data class Fila(
        val numero: Int,
        val forma: FormaDeT11,
        val peticionesDeT11: Int?,
        val resultado: String,
        val msHastaElResultado: Long?,
        val msHastaTerminada: Long?,
        val cumple: Boolean,
        val detalle: String
    )

    private fun ms(desde: Instant, hasta: Instant): Long =
        java.time.Duration.between(desde, hasta).toMillis()

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `WS-c11 · 10 repeticiones con cada forma, en tiempo real y en paralelo, cumplen las 20`() {
        val filas = runBlocking {
            FormaDeT11.entries.flatMap { forma -> (1..repeticiones).map { forma to it } }
                .map { (forma, numero) -> async(Dispatchers.IO) { repetir(forma, numero) } }
                .awaitAll()
        }
        guardarTabla(filas)
        val noCumplen = filas.filterNot { it.cumple }
        assertTrue(
            "WS-c11: no cumplen ${noCumplen.size} de ${filas.size}: " +
                noCumplen.joinToString { "${it.forma.texto}-${it.numero} (${it.detalle})" },
            noCumplen.isEmpty() && filas.size == 2 * repeticiones
        )
    }

    private suspend fun repetir(forma: FormaDeT11, numero: Int): Fila {
        val lineas: MutableList<String> = CopyOnWriteArrayList()
        val registro = RegistroEnLogcat(Clock.systemUTC()) { lineas.add(it) }
        val replica = ReplicaDeT11(forma)
        val servidor = MockWebServer()
        servidor.dispatcher = replica
        return try {
            servidor.start()
            val app = AppDeT11(servidor.url("/").toString(), registro)
            val terminada = app.acciones.ejecutar("T11") {
                enviar { app.pruebaT11.registrarCobro(SESION_DE_LA_MESA_1, CUERPO_DE_T11) }
            }
            val vistasAlVolver = replica.peticiones.toList()
            medir(forma, numero, terminada.envio, vistasAlVolver, replica, lineas.toList())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Fila(
                numero,
                forma,
                null,
                "—",
                null,
                null,
                false,
                "no terminó: ${e.javaClass.simpleName}"
            )
        } finally {
            runCatching { servidor.close() }
            runCatching { guardarRegistro(forma, numero, lineas.toList()) }
        }
    }

    private fun medir(
        forma: FormaDeT11,
        numero: Int,
        envio: ResultadoDeAccion<*>,
        vistasAlVolver: List<String>,
        replica: ReplicaDeT11,
        lineas: List<String>
    ): Fila {
        val peticionesDeT11 = replica.peticiones.count { it == PETICION_T11 }
        val enviadas = lineas.filter { it.contains(" accion enviada origen=accion accion=T11") }
        val enviada = enviadas.firstOrNull()?.let { horaDe(it) }
        val lineaDelResultado =
            lineas.firstOrNull { it.contains(" resultado de la accion origen=accion accion=T11 ") }
        val terminadaEn = lineas
            .firstOrNull { it.contains(" accion terminada origen=accion accion=T11") }
            ?.let { horaDe(it) }
        val msHastaElResultado = if (enviada != null && lineaDelResultado != null) {
            ms(enviada, horaDe(lineaDelResultado))
        } else {
            null
        }
        val msHastaTerminada =
            if (enviada != null && terminadaEn != null) ms(enviada, terminadaEn) else null

        val resultadoCumple = when (forma) {
            FormaDeT11.RETIENE ->
                envio == ResultadoDeAccion.SinRespuesta &&
                    lineaDelResultado?.contains(" resultado=sin-respuesta") == true &&
                    msHastaElResultado != null && msHastaElResultado in 10_000L..10_500L

            FormaDeT11.SE_DESCONECTA ->
                envio is ResultadoDeAccion.Fallida &&
                    lineaDelResultado?.contains(" resultado=fallida") == true
        }
        val actualizoEntreT11YElFin = vistasAlVolver.firstOrNull() == PETICION_T11 &&
            vistasAlVolver.drop(1).sorted() == listOf(PETICION_T05, PETICION_T06).sorted()
        val terminoATiempo = msHastaTerminada != null && msHastaTerminada <= 14_000
        val cumple = peticionesDeT11 == 1 && enviadas.size == 1 && resultadoCumple &&
            actualizoEntreT11YElFin && terminoATiempo
        return Fila(
            numero,
            forma,
            peticionesDeT11,
            envio.toString(),
            msHastaElResultado,
            msHastaTerminada,
            cumple,
            "accion enviada anotada: ${enviadas.size}; peticiones hasta el fin: " +
                vistasAlVolver.joinToString(" → ")
        )
    }

    private fun guardarRegistro(forma: FormaDeT11, numero: Int, lineas: List<String>) {
        carpeta.mkdirs()
        File(carpeta, "WS-c11-${forma.texto}-$numero.log")
            .writeText(lineas.joinToString(separator = "\n", postfix = "\n"))
    }

    private fun guardarTabla(filas: List<Fila>) {
        carpeta.mkdirs()
        val texto = buildString {
            appendLine(
                "# WS-c11 · Un cobro manual de \$100 que no responde o se corta llega una sola vez"
            )
            appendLine()
            appendLine(
                "| Repetición | Forma | Peticiones de T11 | Resultado | ms hasta el resultado | " +
                    "ms hasta terminada | Cumple | Detalle |"
            )
            appendLine("|---".repeat(8) + "|")
            filas.forEach { fila ->
                appendLine(
                    "| ${fila.numero} | ${fila.forma.texto} | ${fila.peticionesDeT11 ?: "—"} | " +
                        "${fila.resultado} | ${fila.msHastaElResultado ?: "—"} | " +
                        "${fila.msHastaTerminada ?: "—"} | ${if (fila.cumple) "sí" else "no"} | " +
                        "${fila.detalle} |"
                )
            }
            appendLine()
            appendLine("Cumplen ${filas.count { it.cumple }} de ${filas.size}.")
        }
        File(carpeta, "WS-c11.md").writeText(texto)
    }
}
