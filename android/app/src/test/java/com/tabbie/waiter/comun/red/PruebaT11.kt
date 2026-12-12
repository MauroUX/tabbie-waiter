// Change tk-07-cliente-de-acciones (TK-07) · Apoyo de las pruebas de WS-c11 (design D8, DP-154): no
// es un test.
// - PruebaT11: T11 (`POST /table-sessions/:id/add-payment`) declarada solo acá, en una interfaz de
//   Retrofit de la prueba. ApiTabbie no cambia. Se crea con ClienteHttp.crearRetrofit sobre el
//   mismo OkHttpClient de ClienteHttp.crear que usa ApiTabbie.
// - ReplicaDeT11: el Dispatcher de MockWebServer que hace de réplica. Anota cada petición en orden
//   ("MÉTODO /ruta"), responde T05 con la mesa 1 (sesión 11, con los campos sensibles de O4) y T06
//   con una solicitud de la mesa 1, y a T11 la retiene o se desconecta, según la forma.
// - AppDeT11: la app real alrededor de la acción: la sesión del mozo en memoria, el cliente HTTP,
//   ApiTabbie y PruebaT11 del mismo Retrofit, el Salón (con un Monitor espiado), Cobros, la
//   actualización de los dos y el cliente de las acciones.
// La usan WsC11Test (en la suite) y WsC11EnTiempoRealTest (paquete tiemporeal).
package com.tabbie.waiter.comun.red

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.cobros.RepositorioDeCobros
import com.tabbie.waiter.comun.diagnostico.RegistroDiagnostico
import com.tabbie.waiter.salon.RepositorioDeSalon
import com.tabbie.waiter.sesion.SesionEnMemoria
import io.mockk.spyk
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import kotlin.coroutines.CoroutineContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.RecordedRequest
import mockwebserver3.SocketEffect
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Path

/** T11, solo en la prueba (DP-154). */
interface PruebaT11 {
    @POST("table-sessions/{id}/add-payment")
    suspend fun registrarCobro(
        @Path("id") sesionDeMesaId: Int,
        @Body cuerpo: JsonObject
    ): JsonObject
}

/** Las dos formas de WS-c11, después de que la réplica recibió la T11. */
enum class FormaDeT11(val texto: String) {
    /** Retiene la respuesta: no devuelve nada. */
    RETIENE("retiene"),

    /** Se desconecta: cierra la conexión sin devolver la respuesta. */
    SE_DESCONECTA("se-desconecta")
}

/** El cobro manual de $100 de WS-c11. */
val CUERPO_DE_T11: JsonObject = buildJsonObject {
    put("amount", 100)
    put("noTipAmount", 100)
}

const val SESION_DE_LA_MESA_1 = 11
const val PETICION_T05 = "GET /restaurants/${DatosDePrueba.RESTAURANTE_1}/tables/active"
const val PETICION_T06 = "GET /payments/in-person-requests"
const val PETICION_T11 = "POST /table-sessions/11/add-payment"

class ReplicaDeT11(private val forma: FormaDeT11) : Dispatcher() {
    /** Cada petición recibida, como "MÉTODO /ruta", en orden, también la que no se contesta. */
    val peticiones: MutableList<String> = CopyOnWriteArrayList()

    /** El cuerpo de cada T11 recibida. */
    val cuerposDeT11: MutableList<String> = CopyOnWriteArrayList()

    /** Se libera apenas la réplica recibió la T11 entera, antes de retenerla o desconectarse. */
    val t11Recibida = CountDownLatch(1)

    private fun json(codigo: Int, cuerpo: String): MockResponse = MockResponse.Builder()
        .code(codigo)
        .addHeader("Content-Type", "application/json")
        .body(cuerpo)
        .build()

    override fun dispatch(request: RecordedRequest): MockResponse {
        val peticion = "${request.method} ${request.url.encodedPath}"
        peticiones.add(peticion)
        return when (peticion) {
            PETICION_T05 -> json(
                200,
                DatosDePrueba.respuestaDeT05(
                    DatosDePrueba.mesaDeT05(id = 21, numero = 1, sesionId = SESION_DE_LA_MESA_1)
                )
            )

            PETICION_T06 -> json(
                200,
                "[${DatosDePrueba.solicitud("sol-1", numeroDeMesa = 1, sesionId = 11)}]"
            )

            PETICION_T11 -> {
                cuerposDeT11.add(request.body?.utf8().orEmpty())
                t11Recibida.countDown()
                val efecto = when (forma) {
                    FormaDeT11.RETIENE -> SocketEffect.Stall
                    FormaDeT11.SE_DESCONECTA -> SocketEffect.CloseSocket()
                }
                MockResponse.Builder().onResponseStart(efecto).build()
            }

            else -> json(404, "{}")
        }
    }
}

/**
 * La app real alrededor de la acción, contra la réplica de [urlBase]. Con [contextoDelTope] nulo,
 * el cliente de las acciones usa su contexto por defecto (IO, tiempo real); con
 * EmptyCoroutineContext, su tope corre en el tiempo virtual de runTest. El Salón y Cobros usan
 * siempre el suyo (IO).
 */
class AppDeT11(
    urlBase: String,
    registro: RegistroDiagnostico,
    contextoDelTope: CoroutineContext? = null
) {
    val sesionEnMemoria = SesionEnMemoria().apply { guardar(DatosDePrueba.sesion()) }
    private val cliente = ClienteHttp.crear(sesionEnMemoria)
    private val retrofit = ClienteHttp.crearRetrofit(urlBase, cliente)
    val api: ApiTabbie = retrofit.create(ApiTabbie::class.java)
    val pruebaT11: PruebaT11 = retrofit.create(PruebaT11::class.java)
    val monitor: MonitorDeConexion = spyk(MonitorDeConexion(registro))
    val salon = RepositorioDeSalon(api, sesionEnMemoria, registro, monitor = monitor)
    val cobros = RepositorioDeCobros(api, sesionEnMemoria, registro)
    private val actualizacion = ActualizacionDeSalonYCobros(salon, cobros)
    val acciones: ClienteDeAcciones = if (contextoDelTope == null) {
        ClienteDeAcciones(actualizacion, registro)
    } else {
        ClienteDeAcciones(actualizacion, registro, contextoDelTope = contextoDelTope)
    }
}
