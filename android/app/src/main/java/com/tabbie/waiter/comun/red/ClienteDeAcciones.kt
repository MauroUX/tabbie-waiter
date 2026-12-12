package com.tabbie.waiter.comun.red

import com.tabbie.waiter.cobros.RepositorioDeCobros
import com.tabbie.waiter.cobros.ResultadoDeSolicitudes
import com.tabbie.waiter.comun.diagnostico.Origen
import com.tabbie.waiter.comun.diagnostico.RegistroDiagnostico
import com.tabbie.waiter.salon.RepositorioDeSalon
import com.tabbie.waiter.salon.ResultadoMesas
import com.tabbie.waiter.sesion.SesionActiva
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.UnknownHostException
import java.net.UnknownServiceException
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerializationException
import retrofit2.HttpException

/** Cómo terminó una petición de una acción (DP-151). */
sealed interface ResultadoDeAccion<out T> {
    data class Hecha<T>(val valor: T) : ResultadoDeAccion<T>

    data class Rechazada(val codigo: Int) : ResultadoDeAccion<Nothing>

    data object SinRespuesta : ResultadoDeAccion<Nothing>

    data class Fallida(val motivo: String) : ResultadoDeAccion<Nothing>
}

/** Lo que encontró la actualización antes de terminar la acción (DP-153). */
data class Actualizacion(val mesas: ResultadoMesas, val solicitudes: ResultadoDeSolicitudes)

data class AccionTerminada<out R>(val envio: R, val actualizacion: Actualizacion)

fun interface Actualizador {
    suspend fun actualizar(): Actualizacion
}

interface Envios {
    suspend fun <T> enviar(peticion: suspend () -> T): ResultadoDeAccion<T>
}

/**
 * Manda las peticiones de una acción sin repetirlas y actualiza mesas y solicitudes antes de terminar
 * (DP-151 a DP-153). Se llama desde el hilo principal (`viewModelScope`), como se usan Salón y Cobros.
 */
class ClienteDeAcciones(
    private val actualizador: Actualizador,
    private val registro: RegistroDiagnostico,
    private val contextoDelTope: CoroutineContext = Dispatchers.IO
) {
    suspend fun <R> ejecutar(
        nombre: String,
        alActualizar: (R) -> Unit = {},
        envios: suspend Envios.() -> R
    ): AccionTerminada<R> {
        try {
            val envio = try {
                Enviador(nombre).envios()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                actualizar(nombre)
                throw e
            }
            alActualizar(envio)
            return AccionTerminada(envio, actualizar(nombre))
        } catch (e: CancellationException) {
            registro.anotar("accion cancelada", ORIGEN, "accion" to nombre)
            throw e
        }
    }

    private suspend fun actualizar(nombre: String): Actualizacion {
        val actualizacion = actualizador.actualizar()
        registro.anotar(
            "actualizacion antes de terminar",
            ORIGEN,
            "accion" to nombre,
            "mesas" to actualizacion.mesas.paraElRegistro(),
            "solicitudes" to actualizacion.solicitudes.paraElRegistro()
        )
        registro.anotar("accion terminada", ORIGEN, "accion" to nombre)
        return actualizacion
    }

    private inner class Enviador(private val nombre: String) : Envios {
        override suspend fun <T> enviar(peticion: suspend () -> T): ResultadoDeAccion<T> {
            registro.anotar("accion enviada", ORIGEN, "accion" to nombre)
            val resultado = try {
                // Solo el tope propio es sin respuesta: el de quien llama sale como cancelación.
                withContext(contextoDelTope) {
                    withTimeoutOrNull(ClienteHttp.ESPERA_ACCION) {
                        ResultadoDeAccion.Hecha(peticion())
                    }
                } ?: ResultadoDeAccion.SinRespuesta
            } catch (e: CancellationException) {
                registro.anotar(
                    "resultado de la accion",
                    ORIGEN,
                    "accion" to nombre,
                    "resultado" to "cancelada"
                )
                throw e
            } catch (e: Exception) {
                resultadoDe(e)
            }
            anotarResultado(resultado)
            return resultado
        }

        private fun anotarResultado(resultado: ResultadoDeAccion<*>) {
            val datos: Array<Pair<String, Any>> = when (resultado) {
                is ResultadoDeAccion.Hecha -> arrayOf("resultado" to "hecha")

                is ResultadoDeAccion.Rechazada -> buildList<Pair<String, Any>> {
                    add("resultado" to "rechazada")
                    add("codigo" to resultado.codigo)
                    if (bloqueado) add("motivo" to "segundo-envio-bloqueado")
                }.toTypedArray()

                ResultadoDeAccion.SinRespuesta -> arrayOf("resultado" to "sin-respuesta")

                is ResultadoDeAccion.Fallida ->
                    arrayOf("resultado" to "fallida", "motivo" to resultado.motivo)
            }
            registro.anotar("resultado de la accion", ORIGEN, "accion" to nombre, *datos)
            bloqueado = false
        }

        private var bloqueado = false

        private fun resultadoDe(e: Exception): ResultadoDeAccion<Nothing> = when (e) {
            is HttpException -> ResultadoDeAccion.Rechazada(e.code())

            is SegundoEnvioBloqueado -> {
                bloqueado = true
                ResultadoDeAccion.Rechazada(e.codigo)
            }

            is InterruptedIOException -> ResultadoDeAccion.SinRespuesta

            is ConnectException, is UnknownHostException ->
                ResultadoDeAccion.Fallida("sin-conexion")

            is UnknownServiceException -> ResultadoDeAccion.Fallida("http-sin-cifrar-bloqueado")

            is IOException -> ResultadoDeAccion.Fallida("conexion-cortada")

            is SerializationException -> ResultadoDeAccion.Fallida("respuesta-invalida")

            else -> ResultadoDeAccion.Fallida("error-inesperado")
        }
    }

    private companion object {
        val ORIGEN = Origen.ACCION.texto
    }
}

/**
 * Con [sesiones], la actualización vigila la sesión: si cambia mientras las consultas están en curso,
 * las cancela antes de que apliquen algo y devuelve SinSesion (R4).
 */
class ActualizacionDeSalonYCobros(
    private val salon: RepositorioDeSalon,
    private val cobros: RepositorioDeCobros,
    private val sesiones: StateFlow<SesionActiva?>? = null
) : Actualizador {
    override suspend fun actualizar(): Actualizacion {
        if (sesiones == null) return consultar()
        val inicial = sesiones.value
        val sinSesion = Actualizacion(ResultadoMesas.SinSesion, ResultadoDeSolicitudes.SinSesion)
        val resultado = coroutineScope {
            val consultas = async(start = CoroutineStart.UNDISPATCHED) { consultar() }
            val vigilante = async(start = CoroutineStart.UNDISPATCHED) {
                sesiones.first { it != inicial }
                consultas.cancel()
            }
            try {
                consultas.await()
            } catch (e: CancellationException) {
                // Si cancelaron a quien llama, sale; si fue el vigilante, es SinSesion.
                currentCoroutineContext().ensureActive()
                sinSesion
            } finally {
                vigilante.cancel()
            }
        }
        return if (sesiones.value != inicial) sinSesion else resultado
    }

    private suspend fun consultar(): Actualizacion = coroutineScope {
        val mesas = async { salon.consultarMesas(Origen.ACCION) }
        val solicitudes = async { cobros.actualizarSolicitudes() }
        Actualizacion(mesas.await(), solicitudes.await())
    }
}

private fun ResultadoMesas.paraElRegistro(): String = when (this) {
    is ResultadoMesas.Mesas -> "ok"
    ResultadoMesas.SinConexion -> "sin-conexion"
    ResultadoMesas.Fallida -> "fallida"
    ResultadoMesas.SinSesion -> "sin-sesion"
}

private fun ResultadoDeSolicitudes.paraElRegistro(): String = when (this) {
    is ResultadoDeSolicitudes.Solicitudes -> "ok"
    ResultadoDeSolicitudes.SinConexion -> "sin-conexion"
    ResultadoDeSolicitudes.Fallida -> "fallida"
    ResultadoDeSolicitudes.SinSesion -> "sin-sesion"
}
