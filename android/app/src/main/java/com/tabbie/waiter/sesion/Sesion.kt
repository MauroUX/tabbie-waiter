package com.tabbie.waiter.sesion

import com.tabbie.waiter.comun.almacenamiento.AlmacenDeSesion
import com.tabbie.waiter.comun.almacenamiento.LecturaDeSesion
import com.tabbie.waiter.comun.diagnostico.RegistroDiagnostico
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.CuerpoDeCanje
import com.tabbie.waiter.comun.red.ProveedorDeJwt
import java.io.IOException
import java.net.UnknownServiceException
import java.time.Clock
import java.time.Instant
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import retrofit2.HttpException

/** La sesión del mozo, en memoria (TK-04); guardada cifrada en DataStore (TK-11). */
class SesionActiva(val jwt: String, val vence: Instant, val restaurantId: String, val rol: String) {
    override fun equals(other: Any?): Boolean = other is SesionActiva &&
        jwt == other.jwt &&
        vence == other.vence &&
        restaurantId == other.restaurantId &&
        rol == other.rol

    override fun hashCode(): Int {
        var resultado = jwt.hashCode()
        resultado = 31 * resultado + vence.hashCode()
        resultado = 31 * resultado + restaurantId.hashCode()
        resultado = 31 * resultado + rol.hashCode()
        return resultado
    }

    /** Sin el JWT (PA-6). */
    override fun toString(): String =
        "SesionActiva(rol=$rol, restaurantId=$restaurantId, vence=$vence)"
}

/** Leyendo la sesión guardada, sin sesión o con sesión (design D3, DP-178). */
sealed interface EstadoDeSesion {
    data object Leyendo : EstadoDeSesion

    data object SinSesion : EstadoDeSesion

    data class ConSesion(val sesion: SesionActiva) : EstadoDeSesion
}

/** Guarda la sesión activa y da su JWT al Cliente HTTP. */
@Singleton
class SesionEnMemoria @Inject constructor() : ProveedorDeJwt {
    private val actual = MutableStateFlow<SesionActiva?>(null)
    private val estadoActual = MutableStateFlow<EstadoDeSesion>(EstadoDeSesion.Leyendo)

    /** La sesión; null mientras se lee la guardada y sin sesión. */
    val sesion: StateFlow<SesionActiva?> get() = actual.asStateFlow()

    /** Empieza en [EstadoDeSesion.Leyendo]. */
    val estado: StateFlow<EstadoDeSesion> get() = estadoActual.asStateFlow()

    fun guardar(sesion: SesionActiva) {
        actual.value = sesion
        estadoActual.value = EstadoDeSesion.ConSesion(sesion)
    }

    fun quitar() {
        actual.value = null
        estadoActual.value = EstadoDeSesion.SinSesion
    }

    override fun jwtActual(): String? = actual.value?.jwt
}

sealed interface ResultadoInicioDeSesion {
    data object Iniciada : ResultadoInicioDeSesion

    data object Rechazada : ResultadoInicioDeSesion

    data object NoEsMozo : ResultadoInicioDeSesion

    data object SinConexion : ResultadoInicioDeSesion

    data object Fallida : ResultadoInicioDeSesion
}

/** Inicio de sesión: Firebase (T19) y canje del ID token por el JWT (T01). */
@Singleton
class RepositorioDeSesion @Inject constructor(
    private val api: ApiTabbie,
    private val firebase: AutenticacionFirebase,
    private val sesionEnMemoria: SesionEnMemoria,
    private val almacen: AlmacenDeSesion,
    private val reloj: Clock,
    private val registro: RegistroDiagnostico
) {
    private val candado = Mutex()

    /** Lee la sesión guardada al abrir la app (design D3). No hace nada si ya no se está leyendo. */
    suspend fun recuperar() {
        candado.withLock {
            if (sesionEnMemoria.estado.value != EstadoDeSesion.Leyendo) return
            val lectura = almacen.leer()
            // Si mientras tanto se decidió otra cosa, esa decisión manda.
            if (sesionEnMemoria.estado.value != EstadoDeSesion.Leyendo) return
            when (lectura) {
                LecturaDeSesion.Vacia -> {
                    // Una sesión de Firebase sin sesión de la app nunca vale (DP-179).
                    firebase.cerrarSesion()
                    sesionEnMemoria.quitar()
                }

                LecturaDeSesion.Ilegible -> {
                    limpiar()
                    registro.anotar("sesion guardada ilegible", ORIGEN_GUARDADA)
                }

                is LecturaDeSesion.Guardada -> recuperarGuardada(lectura.sesion)
            }
        }
    }

    private suspend fun recuperarGuardada(sesion: SesionActiva) {
        if (sesion.vence.isAfter(reloj.instant())) {
            sesionEnMemoria.guardar(sesion)
            registro.anotar(
                "sesion recuperada",
                ORIGEN_GUARDADA,
                "rol" to sesion.rol,
                "restaurante" to sesion.restaurantId,
                "vence" to sesion.vence
            )
        } else {
            limpiar()
            registro.anotar("sesion vencida", ORIGEN_GUARDADA, "vence" to sesion.vence)
        }
    }

    /** Borra la sesión guardada, cierra Firebase y deja la app sin sesión (design D3, D4). */
    suspend fun descartar() {
        candado.withLock {
            limpiar()
            registro.anotar("sesion descartada", ORIGEN_GUARDADA)
        }
    }

    /** Sin la sesión guardada, sin la de Firebase y sin la de memoria. */
    private suspend fun limpiar() {
        try {
            almacen.borrar()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            registro.anotar("sesion no borrada", ORIGEN_GUARDADA)
        }
        firebase.cerrarSesion()
        sesionEnMemoria.quitar()
    }

    // Firebase pudo haber iniciado sesión antes de fallar (por ejemplo, al pedir el ID token): todo
    // fallo de Firebase también lo cierra (design D4, DP-179).
    suspend fun iniciarSesion(email: String, contrasena: String): ResultadoInicioDeSesion =
        when (val resultado = firebase.iniciarSesion(email, contrasena)) {
            ResultadoFirebase.CredencialesRechazadas ->
                falloDelCanje(ResultadoInicioDeSesion.Rechazada, "credenciales-rechazadas")

            ResultadoFirebase.SinConexion ->
                falloDelCanje(ResultadoInicioDeSesion.SinConexion, "sin-conexion")

            ResultadoFirebase.SinConfiguracion ->
                fallo(ResultadoInicioDeSesion.Fallida, "sin-configuracion-de-firebase")

            ResultadoFirebase.Fallida ->
                falloDelCanje(ResultadoInicioDeSesion.Fallida, "firebase-fallido")

            is ResultadoFirebase.IdToken -> canjear(resultado.valor)
        }

    private suspend fun canjear(idToken: String): ResultadoInicioDeSesion {
        val respuesta = try {
            api.canjear(CuerpoDeCanje(idToken))
        } catch (e: CancellationException) {
            // Cancelado mientras espera el canje (DP-179): Firebase se cierra antes de propagarlo.
            withContext(NonCancellable) { firebase.cerrarSesion() }
            throw e
        } catch (e: UnknownServiceException) {
            return falloDelCanje(ResultadoInicioDeSesion.SinConexion, "http-sin-cifrar-bloqueado")
        } catch (e: IOException) {
            return falloDelCanje(ResultadoInicioDeSesion.SinConexion, "sin-conexion")
        } catch (e: HttpException) {
            val codigo = "codigo" to e.code()
            return if (e.code() == CODIGO_NO_AUTORIZADO) {
                falloDelCanje(ResultadoInicioDeSesion.Rechazada, "canje-rechazado", codigo)
            } else {
                falloDelCanje(ResultadoInicioDeSesion.Fallida, "canje-fallido", codigo)
            }
        } catch (e: SerializationException) {
            return falloDelCanje(ResultadoInicioDeSesion.Fallida, "respuesta-invalida")
        } catch (e: Exception) {
            return falloDelCanje(ResultadoInicioDeSesion.Fallida, "error-inesperado")
        }
        if (respuesta.user.role != ROL_DEL_MOZO) {
            // Solo `waiter` entra (PA-1): sin rastros, ni en el almacén ni en memoria (design D4).
            firebase.cerrarSesion()
            registro.anotar(
                "sesion rechazada",
                ORIGEN,
                "motivo" to "no-es-mozo",
                "rol" to respuesta.user.role
            )
            return ResultadoInicioDeSesion.NoEsMozo
        }
        val vence = vencimientoDe(respuesta.accessToken)
            ?: return falloDelCanje(ResultadoInicioDeSesion.Fallida, "respuesta-invalida")
        val sesion = SesionActiva(
            jwt = respuesta.accessToken,
            vence = vence,
            restaurantId = respuesta.user.restaurantId,
            rol = respuesta.user.role
        )
        try {
            almacen.guardar(sesion)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // El mozo entra igual: al reabrir, vuelve a pedir los datos (design D3).
            registro.anotar("sesion no guardada", ORIGEN)
        }
        sesionEnMemoria.guardar(sesion)
        registro.anotar(
            "sesion iniciada",
            ORIGEN,
            "rol" to sesion.rol,
            "restaurante" to sesion.restaurantId,
            "vence" to sesion.vence
        )
        return ResultadoInicioDeSesion.Iniciada
    }

    /** Un fallo después de que Firebase inició sesión: la tablet no queda con una sesión a medias. */
    private fun falloDelCanje(
        resultado: ResultadoInicioDeSesion,
        motivo: String,
        vararg extra: Pair<String, Any>
    ): ResultadoInicioDeSesion {
        firebase.cerrarSesion()
        return fallo(resultado, motivo, *extra)
    }

    /** El `exp` está en el payload del JWT; la firma la valida la réplica, no la app. */
    private fun vencimientoDe(jwt: String): Instant? = try {
        val payload = jwt.split('.').getOrNull(PARTE_DEL_PAYLOAD)
        val texto = payload?.let { String(Base64.getUrlDecoder().decode(it), Charsets.UTF_8) }
        val exp = texto?.let {
            Json.parseToJsonElement(it).jsonObject["exp"]?.jsonPrimitive?.longOrNull
        }
        exp?.let { Instant.ofEpochSecond(it) }
    } catch (e: IllegalArgumentException) {
        null
    } catch (e: SerializationException) {
        null
    } catch (e: java.time.DateTimeException) {
        null
    }

    private fun fallo(
        resultado: ResultadoInicioDeSesion,
        motivo: String,
        vararg extra: Pair<String, Any>
    ): ResultadoInicioDeSesion {
        registro.anotar("sesion fallida", ORIGEN, "motivo" to motivo, *extra)
        return resultado
    }

    private companion object {
        const val ORIGEN = "inicio-de-sesion"
        const val ORIGEN_GUARDADA = "sesion-guardada"
        const val ROL_DEL_MOZO = "waiter"
        const val CODIGO_NO_AUTORIZADO = 401
        const val PARTE_DEL_PAYLOAD = 1
    }
}
