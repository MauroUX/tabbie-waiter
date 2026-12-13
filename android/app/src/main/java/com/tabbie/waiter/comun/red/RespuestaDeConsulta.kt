package com.tabbie.waiter.comun.red

import java.io.IOException
import java.net.UnknownServiceException
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerializationException
import retrofit2.HttpException

/** Lo que dejó una consulta: los datos, o por qué falló (sin la excepción ni su mensaje, PA-6). */
sealed interface RespuestaDeConsulta<out T> {
    data class Datos<T>(val valor: T) : RespuestaDeConsulta<T>

    /** [sinConexion]: falló la red o venció el tope; si no, la respuesta no sirvió. */
    data class Fallo(val sinConexion: Boolean, val motivo: String, val codigo: Int? = null) :
        RespuestaDeConsulta<Nothing> {
        /** Los datos del registro: el motivo y, si hubo, el código HTTP. */
        fun paraElRegistro(): Array<Pair<String, Any>> = buildList<Pair<String, Any>> {
            add("motivo" to motivo)
            codigo?.let { add("codigo" to it) }
        }.toTypedArray()
    }
}

/**
 * Una consulta con el tope total de 4 s (DP-100, DP-26): [bloque] corre en [contexto] y no se repite.
 * Una cancelación de afuera se vuelve a lanzar; solo el tope vencido es "sin-respuesta".
 */
suspend fun <T> consultaConTope(
    contexto: CoroutineContext,
    bloque: suspend () -> T
): RespuestaDeConsulta<T> = try {
    // withTimeoutOrNull solo traga su propio tope: el de quien llama sale como cancelación.
    withContext(contexto) {
        withTimeoutOrNull(ClienteHttp.ESPERA_CONSULTA) { RespuestaDeConsulta.Datos(bloque()) }
    } ?: RespuestaDeConsulta.Fallo(sinConexion = true, motivo = "sin-respuesta")
} catch (e: UnknownServiceException) {
    RespuestaDeConsulta.Fallo(sinConexion = true, motivo = "http-sin-cifrar-bloqueado")
} catch (e: IOException) {
    RespuestaDeConsulta.Fallo(sinConexion = true, motivo = "sin-conexion")
} catch (e: HttpException) {
    RespuestaDeConsulta.Fallo(false, "respuesta-http", e.code())
} catch (e: SerializationException) {
    RespuestaDeConsulta.Fallo(sinConexion = false, motivo = "respuesta-invalida")
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    RespuestaDeConsulta.Fallo(sinConexion = false, motivo = "error-inesperado")
}
