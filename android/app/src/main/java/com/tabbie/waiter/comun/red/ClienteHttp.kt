package com.tabbie.waiter.comun.red

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.json.Json
import okhttp3.ConnectionPool
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import retrofit2.Invocation
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** El único cliente HTTP de la app (DP-27): sin reintentos, 4 s para las consultas y 10 s para las acciones (DP-26). */
object ClienteHttp {
    val ESPERA_CONSULTA: Duration = 4.seconds
    val ESPERA_ACCION: Duration = 10.seconds

    /**
     * Menos de los 5 s en que el servidor cierra una conexión sin uso (DP-114): una consulta no reusa
     * una recién cerrada, que fallaría como un corte.
     */
    private val CONEXION_SIN_USO: Duration = 4.seconds
    private const val CONEXIONES_SIN_USO = 5

    /** El cliente base, único: de él salen Retrofit y la conexión de eventos. */
    fun crear(proveedorDeJwt: ProveedorDeJwt): OkHttpClient = OkHttpClient.Builder()
        .retryOnConnectionFailure(false)
        .cache(null)
        .connectionPool(
            ConnectionPool(
                CONEXIONES_SIN_USO,
                CONEXION_SIN_USO.inWholeMilliseconds,
                TimeUnit.MILLISECONDS
            )
        )
        .callTimeout(ESPERA_ACCION.inWholeMilliseconds, TimeUnit.MILLISECONDS)
        .connectTimeout(ESPERA_ACCION.inWholeMilliseconds, TimeUnit.MILLISECONDS)
        .readTimeout(ESPERA_ACCION.inWholeMilliseconds, TimeUnit.MILLISECONDS)
        .writeTimeout(ESPERA_ACCION.inWholeMilliseconds, TimeUnit.MILLISECONDS)
        .addInterceptor(EsperaPorLlamada)
        .addInterceptor(Autorizacion(proveedorDeJwt))
        .addInterceptor(MarcaDeEnvio)
        .addNetworkInterceptor(GuardiaDeEnvio)
        .build()

    /**
     * La conexión de eventos queda abierta horas: sin tope total ni de lectura (DP-108). Todo lo demás
     * es del cliente base: despachador, pool, interceptores y la regla de no reintentar.
     */
    fun paraEventos(base: OkHttpClient): OkHttpClient = base.newBuilder()
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    fun crearRetrofit(urlBase: String, proveedorDeJwt: ProveedorDeJwt): Retrofit =
        crearRetrofit(urlBase, crear(proveedorDeJwt))

    /** Solo lo usan ModuloRed (con el cliente de [crear]) y las pruebas: la app tiene un único cliente. */
    fun crearRetrofit(urlBase: String, cliente: OkHttpClient): Retrofit {
        val json = Json { ignoreUnknownKeys = true }
        return Retrofit.Builder()
            .baseUrl(urlBase)
            .client(cliente)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    }
}

/** Las llamadas marcadas con [Consulta] esperan 4 s; las demás, los 10 s del cliente. */
private object EsperaPorLlamada : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val metodo = chain.request().tag(Invocation::class.java)?.method()
        if (metodo?.isAnnotationPresent(Consulta::class.java) !=
            true
        ) {
            return chain.proceed(chain.request())
        }
        val milis = ClienteHttp.ESPERA_CONSULTA.inWholeMilliseconds.toInt()
        return chain
            .withConnectTimeout(milis, TimeUnit.MILLISECONDS)
            .withReadTimeout(milis, TimeUnit.MILLISECONDS)
            .withWriteTimeout(milis, TimeUnit.MILLISECONDS)
            .proceed(chain.request())
    }
}

/** Agrega el Bearer con el JWT de la sesión, salvo en el canje (T01) o sin sesión. */
private class Autorizacion(private val proveedor: ProveedorDeJwt) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val peticion = chain.request()
        val jwt = proveedor.jwtActual()
        if (peticion.esCanje() || jwt == null) return chain.proceed(peticion)
        return chain.proceed(peticion.newBuilder().header("Authorization", "Bearer $jwt").build())
    }
}

/** Cuenta los envíos de una llamada y guarda el código de la primera respuesta. */
private class EnviosDeLlamada {
    var intentos = 0
    var codigo = 0
}

private fun Request.esDeAccion(): Boolean = method != "GET" && method != "HEAD"

/** El canje del ID token por el JWT (T01): no cambia datos y no lleva Bearer ni guardia. */
private fun Request.esCanje(): Boolean = method == "POST" && url.encodedPath.endsWith("/auth/login")

/** Le pone a cada petición que no es GET ni HEAD la marca que cuenta sus envíos (DP-150). */
private object MarcaDeEnvio : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val peticion = chain.request()
        if (!peticion.esDeAccion() || peticion.esCanje()) return chain.proceed(peticion)
        return chain.proceed(
            peticion.newBuilder().tag(EnviosDeLlamada::class.java, EnviosDeLlamada()).build()
        )
    }
}

/** Deja salir un solo envío a la red por llamada marcada: el segundo lo bloquea (DP-150). */
private object GuardiaDeEnvio : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val marca = chain.request().tag(EnviosDeLlamada::class.java)
            ?: return chain.proceed(chain.request())
        if (marca.intentos > 0) throw SegundoEnvioBloqueado(marca.codigo)
        marca.intentos++
        val respuesta = chain.proceed(chain.request())
        marca.codigo = respuesta.code
        return respuesta
    }
}

/** OkHttp intentó un segundo envío de una acción, y la guardia no lo dejó salir (DP-150). */
class SegundoEnvioBloqueado(val codigo: Int) : IOException("segundo envío bloqueado")

/** Da el JWT vigente para el encabezado Authorization, o null si no hay sesión. */
fun interface ProveedorDeJwt {
    fun jwtActual(): String?
}

/** Marca una llamada de Retrofit como consulta: usa los 4 s de espera de DP-26. */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class Consulta
