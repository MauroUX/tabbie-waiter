// Change tk-12-mandar-a-cocina (TK-12) · "Mandar a cocina" con MockWebServer y el tiempo virtual
// (design D1, D3, D4, D5 y D11; DP-31, DP-32, DP-168, DP-169). Scenarios HU-04.c1, HU-04.h1 (500 y
// sin respuesta), HU-04.h2 (200/409/200, dos rechazados, y la mesa que sale de "Pendientes" con un
// pedido rechazado), HU-04.h4 (PUT demorado con un pedido nuevo en la T05 periódica, y un pedido
// confirmado en la revisión que no se veía) y HU-04.h5 (dos lanzar seguidos, y la mesa 5 que se
// lanza con la 4 en curso). Además, los bordes de la revisión previa (fallida, sin respuesta, nada
// para mandar, otra sesión de la mesa, la mesa que ya no está, lo que se veía y ya no está
// confirmado, el orden por id), trasLosEnvios y el desenlace de MandarACocina sin red, la revisión
// sin sesión, y MandarACocinaViewModel (estados, avisos y aviso al pie por número de mesa).
//
// La pila es la real: ClienteHttp y ApiTabbie (Retrofit) contra MockWebServer, RepositorioDeSalon,
// RepositorioDeCobros, ActualizacionDeSalonYCobros, ClienteDeAcciones, ReglasDeAcciones (en
// backgroundScope) y MandarACocina. Los topes (4 s de las consultas, 10 s de la acción) corren en
// el tiempo virtual (contextoDelTope vacío). Para que el tiempo virtual no salte mientras una
// petición real está en camino, ApiTabbie va envuelta por delegación (ApiSinTiempoReal): cada T05,
// T06 y T08
// sale de verdad hacia MockWebServer, el hilo de la prueba espera a que la réplica la reciba, y la
// respuesta se lee bloqueando ese hilo. Así cada petición dura 0 ms virtuales, salvo:
// - la demora que pide el test (demorasDeT05 por número de llamada, demorasDeT08 por pedido), que
//   corre en el tiempo virtual después de que la réplica recibió la petición;
// - la petición sin respuesta (réplica en SocketEffect.Stall), que se espera sin bloquear: el tope
//   virtual la corta.
// La réplica (ReplicaDeCocina) tiene estado, como la de verdad (DP-125): T08 pasa un pedido
// confirmed a in_kitchen y responde 200, y rechaza con 409 uno in_kitchen o canceled; el test puede
// forzar un código o dejarla sin responder. T05 devuelve las mesas con la forma de openapi.yaml.
// Cada test cuenta las peticiones por ruta (una sola T08 por pedido, también la que no respondió)
// y compara las líneas del registro de diagnóstico, sin cuerpos, URLs, JWT ni nada de PA-6.
package com.tabbie.waiter.salon

import androidx.lifecycle.ViewModelStore
import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.R
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.cobros.RepositorioDeCobros
import com.tabbie.waiter.cobros.ResultadoDeSolicitudes
import com.tabbie.waiter.comun.acciones.Accion
import com.tabbie.waiter.comun.acciones.Aviso
import com.tabbie.waiter.comun.acciones.ClaveDeAccion
import com.tabbie.waiter.comun.acciones.EstadoDeAccion
import com.tabbie.waiter.comun.acciones.PuntoDeEsperaDePrueba
import com.tabbie.waiter.comun.acciones.ReglasDeAcciones
import com.tabbie.waiter.comun.acciones.Revision
import com.tabbie.waiter.comun.acciones.Texto
import com.tabbie.waiter.comun.acciones.TrasLosEnvios
import com.tabbie.waiter.comun.diagnostico.Origen
import com.tabbie.waiter.comun.red.AccionTerminada
import com.tabbie.waiter.comun.red.Actualizacion
import com.tabbie.waiter.comun.red.ActualizacionDeSalonYCobros
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.ClienteDeAcciones
import com.tabbie.waiter.comun.red.ClienteHttp
import com.tabbie.waiter.comun.red.Envios
import com.tabbie.waiter.comun.red.PETICION_T05
import com.tabbie.waiter.comun.red.PETICION_T06
import com.tabbie.waiter.comun.red.ResultadoDeAccion
import com.tabbie.waiter.comun.ui.componentes.TipoDeAviso
import com.tabbie.waiter.salon.MesasDePrueba.confirmado
import com.tabbie.waiter.salon.MesasDePrueba.enCocina
import com.tabbie.waiter.salon.MesasDePrueba.item
import com.tabbie.waiter.salon.MesasDePrueba.mesa
import com.tabbie.waiter.sesion.SesionEnMemoria
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import mockwebserver3.SocketEffect
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MandarACocinaTest {
    private val registro = RegistroEnLista()
    private val hora = DatosDePrueba.HORA
    private val replica = ReplicaDeCocina()
    private val servidor = MockWebServer()
    private val sesionEnMemoria = SesionEnMemoria()

    /** Donde corren las peticiones reales, fuera del tiempo virtual. */
    private val red = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Cuánto tarda la app en ver la respuesta de la n-ésima T05 (desde 1), en ms virtuales. */
    private val demorasDeT05 = mutableMapOf<Int, Long>()

    /** Cuánto tarda la app en ver la respuesta de la T08 de cada pedido, en ms virtuales. */
    private val demorasDeT08 = mutableMapOf<Int, Long>()
    private var llamadasDeT05 = 0

    @Before
    fun arrancar() {
        // Para MandarACocinaViewModel: su viewModelScope usa Main, en el mismo reloj virtual.
        Dispatchers.setMain(UnconfinedTestDispatcher())
        servidor.dispatcher = replica
        servidor.start()
        sesionEnMemoria.guardar(DatosDePrueba.sesion())
    }

    @After
    fun detener() {
        red.cancel()
        servidor.close()
        Dispatchers.resetMain()
    }

    // ---------- La réplica ----------

    /** Un pedido de la réplica, con un solo ítem de [producto]. */
    private class PedidoDeLaReplica(
        val id: Int,
        val mesa: Int,
        val producto: String,
        @Volatile var estado: String
    )

    /**
     * Las mesas ocupadas del restaurante 1 y sus pedidos. T05 los devuelve como están; T08 los
     * cambia como la réplica (DP-125). Anota cada petición ("MÉTODO /ruta") y el largo del cuerpo
     * de cada T08.
     */
    private class ReplicaDeCocina : Dispatcher() {
        /** Número de mesa → id de su sesión. */
        val sesiones = ConcurrentHashMap<Int, Int>()
        val pedidos: MutableList<PedidoDeLaReplica> = CopyOnWriteArrayList()

        /** Pedido → código HTTP que responde su T08, sin cambiar el pedido. */
        val codigosDeT08 = ConcurrentHashMap<Int, Int>()

        /** Pedidos cuya T08 la réplica recibe y no responde. */
        val t08SinRespuesta: MutableSet<Int> = ConcurrentHashMap.newKeySet()

        @Volatile
        var t05Falla = false

        @Volatile
        var t05SinRespuesta = false

        val peticiones: MutableList<String> = CopyOnWriteArrayList()
        val cuerposDeT08: MutableList<Long> = CopyOnWriteArrayList()

        private val candado = ReentrantLock()
        private val llegoOtra = candado.newCondition()

        fun ocuparMesa(numero: Int, sesion: Int = 100 + numero) {
            sesiones[numero] = sesion
        }

        fun pedido(id: Int, mesa: Int, producto: String, estado: String = CONFIRMED) {
            pedidos += PedidoDeLaReplica(id, mesa, producto, estado)
        }

        fun cambiar(id: Int, estado: String) {
            pedidos.first { it.id == id }.estado = estado
        }

        /** Espera, bloqueando el hilo hasta 5 s, a que la réplica haya recibido [cantidad]. */
        fun esperarQueLleguen(cantidad: Int): Boolean = candado.withLock {
            var restante = TimeUnit.SECONDS.toNanos(5)
            while (peticiones.size < cantidad) {
                if (restante <= 0) return false
                restante = llegoOtra.awaitNanos(restante)
            }
            true
        }

        private fun json(codigo: Int, cuerpo: String): MockResponse = MockResponse.Builder()
            .code(codigo)
            .addHeader("Content-Type", "application/json")
            .body(cuerpo)
            .build()

        private fun error(codigo: Int, nombre: String) = json(
            codigo,
            """{"statusCode":$codigo,"message":"Rechazo de la réplica de prueba",""" +
                """"error":"$nombre"}"""
        )

        private val sinResponder: MockResponse
            get() = MockResponse.Builder().onResponseStart(SocketEffect.Stall).build()

        private fun t05(): String {
            val mesas = sesiones.keys.sorted().map { numero ->
                val deLaMesa = pedidos.filter { it.mesa == numero }.map {
                    DatosDePrueba.pedidoConItemsDeT05(
                        it.id,
                        it.estado,
                        numero,
                        DatosDePrueba.itemDeT05(it.id * 10 + 1, 1, it.producto, "Principales")
                    )
                }
                DatosDePrueba.mesaConOrdenesDeT05(
                    20 + numero,
                    numero,
                    sesiones.getValue(numero),
                    "\"4500.00\"",
                    *deLaMesa.toTypedArray()
                )
            }
            return DatosDePrueba.respuestaDeT05(*mesas.toTypedArray())
        }

        private fun t08(id: Int): MockResponse {
            val pedido = pedidos.firstOrNull { it.id == id } ?: return error(404, "Not Found")
            if (id in t08SinRespuesta) return sinResponder
            codigosDeT08[id]?.let { return error(it, if (it == 409) "Conflict" else "Error") }
            if (pedido.estado != CONFIRMED) return error(409, "Conflict")
            pedido.estado = IN_KITCHEN
            return json(
                200,
                """{"id":$id,"status":"in_kitchen",""" +
                    """"restaurantId":"${DatosDePrueba.RESTAURANTE_1}","items":[],""" +
                    """"isPaid":false,"sentToKitchenAt":"2026-11-19T22:00:00.000Z"}"""
            )
        }

        override fun dispatch(request: RecordedRequest): MockResponse {
            val ruta = request.url.encodedPath
            val peticion = "${request.method} $ruta"
            val id = RUTA_T08.matchEntire(ruta)?.groupValues?.getOrNull(1)?.toIntOrNull()
            val respuesta = when {
                peticion == PETICION_T05 && t05SinRespuesta -> sinResponder

                peticion == PETICION_T05 && t05Falla -> error(500, "Internal Server Error")

                peticion == PETICION_T05 -> json(200, t05())

                peticion == PETICION_T06 -> json(200, "[]")

                request.method == "PUT" && id != null -> {
                    cuerposDeT08 += request.bodySize
                    t08(id)
                }

                else -> error(404, "Not Found")
            }
            candado.withLock {
                peticiones.add(peticion)
                llegoOtra.signalAll()
            }
            return respuesta
        }
    }

    // ---------- La app ----------

    /**
     * ApiTabbie real, con T05, T06 y T08 hechas de modo que no corra el tiempo virtual mientras
     * están en camino (ver la cabecera). Lo demás, tal cual.
     */
    private inner class ApiSinTiempoReal(private val real: ApiTabbie) : ApiTabbie by real {
        override suspend fun mesasActivas(restaurantId: String) =
            pedir(demorasDeT05[++llamadasDeT05] ?: 0, replica.t05SinRespuesta) {
                real.mesasActivas(restaurantId)
            }

        override suspend fun solicitudes() = pedir(0, false) { real.solicitudes() }

        override suspend fun mandarACocina(pedidoId: Int) =
            pedir(demorasDeT08[pedidoId] ?: 0, pedidoId in replica.t08SinRespuesta) {
                real.mandarACocina(pedidoId)
            }
    }

    private suspend fun <T> pedir(
        demoraMs: Long,
        sinRespuesta: Boolean,
        peticion: suspend () -> T
    ): T {
        val recibidas = replica.peticiones.size
        val enCamino = red.async { peticion() }
        try {
            check(replica.esperarQueLleguen(recibidas + 1)) {
                "La petición no llegó a la réplica en 5 s"
            }
            // Sin respuesta: se espera sin bloquear, y el tope virtual la corta.
            if (sinRespuesta) return enCamino.await()
            if (demoraMs > 0) delay(demoraMs)
            return runBlocking { enCamino.await() }
        } finally {
            enCamino.cancel()
        }
    }

    private val apiReal: ApiTabbie by lazy {
        ClienteHttp.crearRetrofit(servidor.url("/").toString(), sesionEnMemoria)
            .create(ApiTabbie::class.java)
    }
    private val api: ApiTabbie by lazy { ApiSinTiempoReal(apiReal) }
    private val salon by lazy {
        RepositorioDeSalon(
            api,
            sesionEnMemoria,
            registro.registro,
            contextoDelTope = EmptyCoroutineContext
        )
    }
    private val cobros by lazy {
        RepositorioDeCobros(
            api,
            sesionEnMemoria,
            registro.registro,
            contextoDelTope = EmptyCoroutineContext
        )
    }
    private val mandarACocina by lazy { MandarACocina(api, salon, registro.registro) }

    /** Las reglas sobre backgroundScope, con la sesión del mozo, ya suscriptas. */
    private fun TestScope.reglas(puntoDeEspera: PuntoDeEsperaDePrueba? = null): ReglasDeAcciones {
        val cliente = ClienteDeAcciones(
            ActualizacionDeSalonYCobros(salon, cobros, sesionEnMemoria.sesion),
            registro.registro,
            contextoDelTope = EmptyCoroutineContext
        )
        val reglas = ReglasDeAcciones(
            cliente,
            backgroundScope,
            sesionEnMemoria.sesion,
            registro.registro,
            puntoDeEspera
        )
        runCurrent()
        return reglas
    }

    private fun TestScope.avanzar(milisegundos: Long) {
        advanceTimeBy(milisegundos)
        runCurrent()
    }

    // ---------- Lo que se mira ----------

    private fun clave(mesa: Int) = ClaveDeAccion(MandarACocina.ACCION, "$mesa")

    private fun t08(id: Int) = "PUT /orders/$id/send-to-kitchen"

    private fun cuantas(peticion: String) = replica.peticiones.count { it == peticion }

    private val sinEstados = emptyMap<ClaveDeAccion, EstadoDeAccion>()
    private val sinAvisos = emptyMap<ClaveDeAccion, Aviso.EnTarjeta>()

    private val fallido =
        Aviso.EnTarjeta(TipoDeAviso.Error, Texto.Simple(R.string.cocina_fallido))

    private fun aMedias(cantidad: Int) = Aviso.EnTarjeta(
        TipoDeAviso.Error,
        Texto.Plural(R.plurals.cocina_a_medias, cantidad, listOf(cantidad))
    )

    private val llegoUnPedido =
        Aviso.EnTarjeta(TipoDeAviso.Informacion, Texto.Simple(R.string.cocina_llego_pedido))

    private fun terminado(mesa: Int) =
        Aviso.AlPie(Texto.Simple(R.string.cocina_terminado, listOf(mesa)))

    private fun aMediasAlPie(cantidad: Int, mesa: Int) = Aviso.AlPie(
        Texto.Plural(R.plurals.cocina_a_medias_al_pie, cantidad, listOf(cantidad, mesa))
    )

    private fun nadaParaMandar(mesa: Int) =
        Aviso.AlPie(Texto.Simple(R.string.cocina_nada_para_mandar, listOf(mesa)))

    /** El estado de cada pedido de la mesa [numero] en el Salón, lo que dibuja la pantalla. */
    private fun enElSalon(numero: Int): Map<Int, EstadoDePedido> =
        (salon.estado.value as? EstadoSalon.ConMesas)?.mesas
            ?.firstOrNull { it.numero == numero }
            ?.pedidos
            ?.associate { it.id to it.estado }
            .orEmpty()

    private fun revision(vistos: String, aMandar: String, mesa: Int = 4) =
        "$hora revision previa origen=accion accion=mandar-a-cocina mesa=$mesa vistos=$vistos " +
            "a-mandar=$aMandar"

    private fun sinActuar(motivo: String, mesa: Int = 4) =
        "$hora accion sin actuar origen=accion accion=mandar-a-cocina mesa=$mesa motivo=$motivo"

    private fun envio(pedido: Int, mesa: Int = 4) =
        "$hora envio a cocina origen=accion mesa=$mesa pedido=$pedido"

    private fun resultado(pedido: Int, datos: String, mesa: Int = 4) =
        "$hora resultado del envio a cocina origen=accion mesa=$mesa pedido=$pedido " +
            "resultado=$datos"

    /** Las líneas que anota MandarACocina, en orden. */
    private fun lineasDeCocina() = registro.lineas.filter { linea ->
        EVENTOS_DE_COCINA.any { linea.startsWith("$hora $it ") }
    }

    /** Las líneas de ClienteDeAcciones de [evento] para mandar-a-cocina. */
    private fun lineasDelCliente(evento: String) = registro.lineas.filter {
        it.startsWith("$hora $evento origen=accion accion=mandar-a-cocina")
    }

    /** Nada de cuerpos, URLs, JWT ni lo de PA-6 en el registro. */
    private fun sinDatosSensibles() {
        listOf(
            "send-to-kitchen",
            "/orders",
            "http://",
            servidor.url("/").toString(),
            DatosDePrueba.jwt(exp = DatosDePrueba.VENCE),
            "@",
            DatosDePrueba.emailDeComensal(4),
            DatosDePrueba.nombreDeComensal(4),
            DatosDePrueba.MP_TOKEN_FALSO,
            DatosDePrueba.MP_REFRESH_FALSO,
            "in_kitchen",
            "statusCode",
            "Conflict",
            "Rechazo de la réplica"
        ).forEach { prohibido ->
            assertFalse(
                "El registro contiene «$prohibido»: ${registro.lineas}",
                registro.lineas.any { it.contains(prohibido) }
            )
        }
    }

    // ---------- Las mesas de los tests ----------

    private fun milanesa(id: Int) = item(id * 10 + 1, 1, "Milanesa napolitana", "Principales")

    private fun pasta(id: Int) = item(id * 10 + 1, 1, "Pasta con salsa", "Principales")

    private fun provoleta(id: Int) = item(id * 10 + 1, 1, "Provoleta", "Principales")

    /** La réplica y la tarjeta con la mesa 4 y sus tres pedidos confirmados, y la 5 con uno. */
    private fun mesa4ConTresYMesa5(): MesaActiva {
        replica.ocuparMesa(4)
        replica.pedido(401, 4, "Milanesa napolitana")
        replica.pedido(402, 4, "Pasta con salsa")
        replica.pedido(403, 4, "Provoleta")
        replica.ocuparMesa(5)
        replica.pedido(501, 5, "Agua mineral")
        return mesa(
            4,
            confirmado(401, milanesa(401)),
            confirmado(402, pasta(402)),
            confirmado(403, provoleta(403))
        )
    }

    /** La réplica y la tarjeta con la mesa 4 con un solo pedido confirmado, el 401. */
    private fun mesa4ConUno(): MesaActiva {
        replica.ocuparMesa(4)
        replica.pedido(401, 4, "Milanesa napolitana")
        return mesa(4, confirmado(401, milanesa(401)))
    }

    /** La réplica y la tarjeta con la mesa 4 con dos (401 y 402), y la 5 con uno (501). */
    private fun mesa4ConDosYMesa5(): MesaActiva {
        replica.ocuparMesa(4)
        replica.pedido(401, 4, "Milanesa napolitana")
        replica.pedido(402, 4, "Provoleta")
        replica.ocuparMesa(5)
        replica.pedido(501, 5, "Agua mineral")
        return mesa(4, confirmado(401, milanesa(401)), confirmado(402, provoleta(402)))
    }

    private val mesa5 = mesa(5, confirmado(501, item(5011, 1, "Agua mineral", "Principales")))

    // ---------- HU-04.c1 ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-04_c1 · la mesa 4 manda sus tres pedidos en serie, la 5 sigue en Pendientes y el aviso al pie dura 6 s`() =
        runTest {
            val mesa4 = mesa4ConTresYMesa5()
            val reglas = reglas()

            assertTrue(reglas.lanzar(mandarACocina.para(mesa4)))
            runCurrent()

            // Una T05 de revisión, una T08 por pedido en orden de id, y al final T05 y T06.
            assertEquals(
                listOf(PETICION_T05, t08(401), t08(402), t08(403)),
                replica.peticiones.take(4)
            )
            assertEquals(
                listOf(PETICION_T05, PETICION_T06).sorted(),
                replica.peticiones.drop(4).sorted()
            )
            assertEquals(0, cuantas(t08(501)))
            assertEquals(listOf(0L, 0L, 0L), replica.cuerposDeT08)
            // La mesa 4 queda toda en cocina (Ingresadas) y la 5, con su pedido confirmado.
            assertEquals(
                mapOf(
                    401 to EstadoDePedido.EN_COCINA,
                    402 to EstadoDePedido.EN_COCINA,
                    403 to EstadoDePedido.EN_COCINA
                ),
                enElSalon(4)
            )
            assertEquals(mapOf(501 to EstadoDePedido.CONFIRMADO), enElSalon(5))
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(sinAvisos, reglas.avisosEnTarjeta.value)
            assertEquals(terminado(4), reglas.avisoAlPie.value)

            avanzar(5_999)
            assertEquals(terminado(4), reglas.avisoAlPie.value)
            avanzar(1)
            assertNull(reglas.avisoAlPie.value)

            assertEquals(
                listOf(
                    revision("[401,402,403]", "[401,402,403]"),
                    envio(401),
                    resultado(401, "hecha"),
                    envio(402),
                    resultado(402, "hecha"),
                    envio(403),
                    resultado(403, "hecha")
                ),
                lineasDeCocina()
            )
            assertEquals(3, lineasDelCliente("accion enviada").size)
            assertEquals(1, lineasDelCliente("actualizacion antes de terminar").size)
            assertEquals(1, lineasDelCliente("accion terminada").size)
            assertEquals(6, servidor.requestCount)
            sinDatosSensibles()
        }

    // ---------- HU-04.h1 ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-04_h1 · con un 500, un solo PUT, Actualizando hasta que responde la T05 y el aviso queda`() =
        runTest {
            val mesa4 = mesa4ConUno()
            replica.codigosDeT08[401] = 500
            demorasDeT05[2] = 2_000
            val reglas = reglas()

            reglas.lanzar(mandarACocina.para(mesa4))
            runCurrent()

            // El PUT se rechazó: aviso de error y Actualizando mientras la T05 no respondió.
            assertEquals(mapOf(clave(4) to EstadoDeAccion.Actualizando), reglas.estados.value)
            assertEquals(mapOf(clave(4) to fallido), reglas.avisosEnTarjeta.value)
            assertEquals(1, cuantas(t08(401)))
            val antesDelToque = replica.peticiones.toList()

            // Un toque en ese lapso no manda nada.
            assertFalse(reglas.lanzar(mandarACocina.para(mesa4)))
            runCurrent()
            assertEquals(antesDelToque, replica.peticiones.toList())

            avanzar(1_999)
            assertEquals(mapOf(clave(4) to EstadoDeAccion.Actualizando), reglas.estados.value)

            avanzar(1)
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(mapOf(clave(4) to fallido), reglas.avisosEnTarjeta.value)
            assertNull(reglas.avisoAlPie.value)
            assertEquals(mapOf(401 to EstadoDePedido.CONFIRMADO), enElSalon(4))

            // Ni la app ni el cliente HTTP lo repiten, tampoco después.
            avanzar(60_000)
            assertEquals(1, cuantas(t08(401)))
            assertEquals(2, cuantas(PETICION_T05))
            assertEquals(1, cuantas(PETICION_T06))
            assertEquals(
                listOf(
                    revision("[401]", "[401]"),
                    envio(401),
                    resultado(401, "rechazada codigo=500")
                ),
                lineasDeCocina()
            )
            assertEquals(1, lineasDelCliente("accion enviada").size)
            sinDatosSensibles()
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-04_h1 · sin respuesta, a los 9999 ms sigue Mandando y a los 10000 avisa y queda Actualizando hasta la T05`() =
        runTest {
            val mesa4 = mesa4ConUno()
            replica.t08SinRespuesta += 401
            demorasDeT05[2] = 2_000
            val reglas = reglas()

            reglas.lanzar(mandarACocina.para(mesa4))
            runCurrent()
            // Control positivo: el PUT llegó a la réplica.
            assertEquals(1, cuantas(t08(401)))

            avanzar(9_999)
            assertEquals(mapOf(clave(4) to EstadoDeAccion.EnCurso), reglas.estados.value)
            assertEquals(sinAvisos, reglas.avisosEnTarjeta.value)
            assertEquals(1, cuantas(PETICION_T05))

            avanzar(1)
            assertEquals(mapOf(clave(4) to EstadoDeAccion.Actualizando), reglas.estados.value)
            assertEquals(mapOf(clave(4) to fallido), reglas.avisosEnTarjeta.value)
            val antesDelToque = replica.peticiones.toList()

            assertFalse(reglas.lanzar(mandarACocina.para(mesa4)))
            runCurrent()
            assertEquals(antesDelToque, replica.peticiones.toList())

            avanzar(1_999)
            assertEquals(mapOf(clave(4) to EstadoDeAccion.Actualizando), reglas.estados.value)

            avanzar(1)
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(mapOf(clave(4) to fallido), reglas.avisosEnTarjeta.value)

            avanzar(60_000)
            assertEquals(1, cuantas(t08(401)))
            assertEquals(
                listOf(
                    revision("[401]", "[401]"),
                    envio(401),
                    resultado(401, "sin-respuesta")
                ),
                lineasDeCocina()
            )
            assertEquals(1, lineasDelCliente("accion enviada").size)
            sinDatosSensibles()
        }

    // ---------- HU-04.h2 ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-04_h2 · 200, 409 y 200, el tercero sale igual, el segundo sigue en Pendientes y el aviso dice 1 pedido`() =
        runTest {
            val mesa4 = mesa4ConTresYMesa5()
            replica.codigosDeT08[402] = 409
            demorasDeT05[2] = 1_000
            val reglas = reglas()

            reglas.lanzar(mandarACocina.para(mesa4))
            runCurrent()

            assertEquals(
                listOf(PETICION_T05, t08(401), t08(402), t08(403)),
                replica.peticiones.take(4)
            )
            // Alguno falló: Actualizando, sin aviso todavía.
            assertEquals(mapOf(clave(4) to EstadoDeAccion.Actualizando), reglas.estados.value)
            assertEquals(sinAvisos, reglas.avisosEnTarjeta.value)

            avanzar(1_000)

            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(mapOf(clave(4) to aMedias(1)), reglas.avisosEnTarjeta.value)
            assertNull(reglas.avisoAlPie.value)
            assertEquals(
                mapOf(
                    401 to EstadoDePedido.EN_COCINA,
                    402 to EstadoDePedido.CONFIRMADO,
                    403 to EstadoDePedido.EN_COCINA
                ),
                enElSalon(4)
            )
            listOf(401, 402, 403).forEach { assertEquals(1, cuantas(t08(it))) }
            assertEquals(
                listOf(
                    revision("[401,402,403]", "[401,402,403]"),
                    envio(401),
                    resultado(401, "hecha"),
                    envio(402),
                    resultado(402, "rechazada codigo=409"),
                    envio(403),
                    resultado(403, "hecha")
                ),
                lineasDeCocina()
            )
            sinDatosSensibles()
        }

    @Test
    fun `HU-04_h2 · con dos rechazados de tres, el aviso dice 2 pedidos`() = runTest {
        val mesa4 = mesa4ConTresYMesa5()
        replica.codigosDeT08[402] = 409
        replica.codigosDeT08[403] = 409
        val reglas = reglas()

        reglas.lanzar(mandarACocina.para(mesa4))
        runCurrent()

        assertEquals(sinEstados, reglas.estados.value)
        assertEquals(mapOf(clave(4) to aMedias(2)), reglas.avisosEnTarjeta.value)
        assertEquals(
            mapOf(
                401 to EstadoDePedido.EN_COCINA,
                402 to EstadoDePedido.CONFIRMADO,
                403 to EstadoDePedido.CONFIRMADO
            ),
            enElSalon(4)
        )
        listOf(401, 402, 403).forEach { assertEquals(1, cuantas(t08(it))) }
        assertEquals(
            listOf(
                resultado(401, "hecha"),
                resultado(402, "rechazada codigo=409"),
                resultado(403, "rechazada codigo=409")
            ),
            lineasDeCocina().filter { it.startsWith("$hora resultado del envio a cocina ") }
        )
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-04_h2 · cancelado después de la revisión, la réplica lo rechaza, la mesa sale y el aviso al pie lo cuenta`() =
        runTest {
            val mesa4 = mesa4ConTresYMesa5()
            // Como ESC-7: el comensal cancela el 402 entre la revisión y los PUT.
            val cancelaElSegundo = object : PuntoDeEsperaDePrueba {
                override suspend fun trasLaRevision(clave: ClaveDeAccion) {
                    replica.cambiar(402, CANCELED)
                }
            }
            val reglas = reglas(cancelaElSegundo)

            reglas.lanzar(mandarACocina.para(mesa4))
            runCurrent()

            listOf(401, 402, 403).forEach { assertEquals(1, cuantas(t08(it))) }
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(sinAvisos, reglas.avisosEnTarjeta.value)
            assertEquals(aMediasAlPie(1, 4), reglas.avisoAlPie.value)
            assertEquals(
                mapOf(
                    401 to EstadoDePedido.EN_COCINA,
                    402 to EstadoDePedido.CANCELADO,
                    403 to EstadoDePedido.EN_COCINA
                ),
                enElSalon(4)
            )
            assertEquals(
                listOf(
                    revision("[401,402,403]", "[401,402,403]"),
                    envio(401),
                    resultado(401, "hecha"),
                    envio(402),
                    resultado(402, "rechazada codigo=409"),
                    envio(403),
                    resultado(403, "hecha")
                ),
                lineasDeCocina()
            )
        }

    // ---------- HU-04.h4 ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-04_h4 · un pedido confirmado durante un PUT demorado no se manda y queda con el aviso de información`() =
        runTest {
            val mesa4 = mesa4ConDosYMesa5()
            demorasDeT08[401] = 3_000
            val reglas = reglas()

            reglas.lanzar(mandarACocina.para(mesa4))
            runCurrent()
            avanzar(1_000)
            assertEquals(mapOf(clave(4) to EstadoDeAccion.EnCurso), reglas.estados.value)

            // Un comensal confirma el 403, y la T05 periódica lo trae a la pantalla.
            replica.pedido(403, 4, "Agua sin gas")
            salon.consultarMesas(Origen.CONSULTA)
            assertEquals(EstadoDePedido.CONFIRMADO, enElSalon(4)[403])
            assertEquals(mapOf(clave(4) to EstadoDeAccion.EnCurso), reglas.estados.value)

            avanzar(2_000)

            assertEquals(listOf(1, 1, 0), listOf(401, 402, 403).map { cuantas(t08(it)) })
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(mapOf(clave(4) to llegoUnPedido), reglas.avisosEnTarjeta.value)
            assertNull(reglas.avisoAlPie.value)
            assertEquals(
                mapOf(
                    401 to EstadoDePedido.EN_COCINA,
                    402 to EstadoDePedido.EN_COCINA,
                    403 to EstadoDePedido.CONFIRMADO
                ),
                enElSalon(4)
            )
            assertEquals(
                listOf(
                    revision("[401,402]", "[401,402]"),
                    envio(401),
                    resultado(401, "hecha"),
                    envio(402),
                    resultado(402, "hecha")
                ),
                lineasDeCocina()
            )
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-04_h4 · un pedido confirmado en la revisión previa que no se veía al tocar tampoco se manda`() =
        runTest {
            val mesa4 = mesa4ConDosYMesa5()
            // Ya está en la réplica, pero la tarjeta que se tocó no lo tenía.
            replica.pedido(403, 4, "Agua sin gas")
            val reglas = reglas()

            reglas.lanzar(mandarACocina.para(mesa4))
            runCurrent()

            assertEquals(listOf(1, 1, 0), listOf(401, 402, 403).map { cuantas(t08(it)) })
            assertEquals(mapOf(clave(4) to llegoUnPedido), reglas.avisosEnTarjeta.value)
            assertEquals(EstadoDePedido.CONFIRMADO, enElSalon(4)[403])
            assertEquals(revision("[401,402]", "[401,402]"), lineasDeCocina().firstOrNull())
        }

    // ---------- HU-04.h5 ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-04_h5 · dos lanzar seguidos lanzan una sola, Mandando hasta que termina la actualización, una revisión y un PUT por pedido`() =
        runTest {
            val mesa4 = mesa4ConDosYMesa5()
            demorasDeT08[401] = 500
            demorasDeT05[2] = 1_000
            val reglas = reglas()

            // Sin que se dibuje nada en el medio.
            assertTrue(reglas.lanzar(mandarACocina.para(mesa4)))
            assertFalse(reglas.lanzar(mandarACocina.para(mesa4)))
            assertEquals(mapOf(clave(4) to EstadoDeAccion.EnCurso), reglas.estados.value)
            runCurrent()

            // Otro toque durante el envío.
            assertFalse(reglas.lanzar(mandarACocina.para(mesa4)))
            avanzar(500)
            // Envíos terminados, todos bien: sigue en curso mientras actualiza.
            assertEquals(mapOf(clave(4) to EstadoDeAccion.EnCurso), reglas.estados.value)
            assertFalse(reglas.lanzar(mandarACocina.para(mesa4)))
            avanzar(999)
            assertEquals(mapOf(clave(4) to EstadoDeAccion.EnCurso), reglas.estados.value)

            avanzar(1)
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(terminado(4), reglas.avisoAlPie.value)
            assertEquals(2, cuantas(PETICION_T05))
            assertEquals(1, cuantas(PETICION_T06))
            assertEquals(listOf(1, 1, 0), listOf(401, 402, 501).map { cuantas(t08(it)) })
            assertEquals(
                listOf(
                    revision("[401,402]", "[401,402]"),
                    envio(401),
                    resultado(401, "hecha"),
                    envio(402),
                    resultado(402, "hecha")
                ),
                lineasDeCocina()
            )
            assertEquals(1, lineasDelCliente("accion terminada").size)
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-04_h5 · con la mesa 4 en curso, la mesa 5 sigue disponible, se lanza y termina por su lado`() =
        runTest {
            val mesa4 = mesa4ConDosYMesa5()
            demorasDeT08[401] = 2_000
            val reglas = reglas()

            assertTrue(reglas.lanzar(mandarACocina.para(mesa4)))
            runCurrent()
            assertEquals(mapOf(clave(4) to EstadoDeAccion.EnCurso), reglas.estados.value)

            assertTrue(reglas.lanzar(mandarACocina.para(mesa5)))
            runCurrent()
            assertEquals(mapOf(clave(4) to EstadoDeAccion.EnCurso), reglas.estados.value)
            assertEquals(terminado(5), reglas.avisoAlPie.value)
            assertEquals(EstadoDePedido.EN_COCINA, enElSalon(5)[501])

            avanzar(2_000)
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(terminado(4), reglas.avisoAlPie.value)
            assertEquals(listOf(1, 1, 1), listOf(401, 402, 501).map { cuantas(t08(it)) })
            assertEquals(
                listOf(revision("[401,402]", "[401,402]"), revision("[501]", "[501]", mesa = 5)),
                lineasDeCocina().filter { it.startsWith("$hora revision previa ") }
            )
        }

    // ---------- La revisión previa (D4) ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Revisión previa · fallida, no manda nada, avisa el error en la tarjeta y libera sin otra actualización`() =
        runTest {
            val mesa4 = mesa4ConUno()
            replica.t05Falla = true
            val reglas = reglas()

            assertTrue(reglas.lanzar(mandarACocina.para(mesa4)))
            runCurrent()

            assertEquals(listOf(PETICION_T05), replica.peticiones.toList())
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(mapOf(clave(4) to fallido), reglas.avisosEnTarjeta.value)
            assertNull(reglas.avisoAlPie.value)
            assertEquals(listOf(sinActuar("revision-fallida")), lineasDeCocina())
            assertEquals(emptyList<String>(), lineasDelCliente("accion enviada"))
            sinDatosSensibles()
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Revisión previa · sin respuesta, a los 3999 ms sigue en curso y a los 4000 avisa y libera sin mandar nada`() =
        runTest {
            val mesa4 = mesa4ConUno()
            replica.t05SinRespuesta = true
            val reglas = reglas()

            reglas.lanzar(mandarACocina.para(mesa4))
            runCurrent()
            avanzar(3_999)
            assertEquals(mapOf(clave(4) to EstadoDeAccion.EnCurso), reglas.estados.value)
            assertEquals(sinAvisos, reglas.avisosEnTarjeta.value)

            avanzar(1)
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(mapOf(clave(4) to fallido), reglas.avisosEnTarjeta.value)
            assertEquals(listOf(PETICION_T05), replica.peticiones.toList())
            assertEquals(listOf(sinActuar("revision-fallida")), lineasDeCocina())
        }

    /** La revisión no encuentra nada para mandar: aviso al pie, sin PUT ni actualización. */
    private fun TestScope.comprobarNadaParaMandar(mesa4: MesaActiva) {
        val reglas = reglas()

        assertTrue(reglas.lanzar(mandarACocina.para(mesa4)))
        runCurrent()

        assertEquals(listOf(PETICION_T05), replica.peticiones.toList())
        assertEquals(sinEstados, reglas.estados.value)
        assertEquals(sinAvisos, reglas.avisosEnTarjeta.value)
        assertEquals(nadaParaMandar(4), reglas.avisoAlPie.value)
        assertEquals(listOf(sinActuar("nada-para-mandar")), lineasDeCocina())
        assertEquals(emptyList<String>(), lineasDelCliente("accion enviada"))
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Revisión previa · lo que se veía ya no está confirmado, no manda nada y avisa al pie`() =
        runTest {
            val mesa4 = mesa4ConUno()
            replica.cambiar(401, IN_KITCHEN)
            comprobarNadaParaMandar(mesa4)
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Revisión previa · la mesa 4 tiene otra sesión, no manda nada aunque los ids sigan confirmados`() =
        runTest {
            val mesa4 = mesa4ConUno()
            replica.ocuparMesa(4, sesion = 204)
            comprobarNadaParaMandar(mesa4)
        }

    @Test
    fun `Revisión previa · la mesa 4 ya no está ocupada, no manda nada y avisa al pie`() = runTest {
        val mesa4 = mesa4ConUno()
        replica.sesiones.remove(4)
        replica.ocuparMesa(5)
        comprobarNadaParaMandar(mesa4)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Revisión previa · de lo que se veía, manda solo lo que sigue confirmado`() = runTest {
        val mesa4 = mesa4ConDosYMesa5()
        // Otra tablet ya mandó el 401.
        replica.cambiar(401, IN_KITCHEN)
        val reglas = reglas()

        reglas.lanzar(mandarACocina.para(mesa4))
        runCurrent()

        assertEquals(listOf(0, 1), listOf(401, 402).map { cuantas(t08(it)) })
        assertEquals(
            listOf(revision("[401,402]", "[402]"), envio(402), resultado(402, "hecha")),
            lineasDeCocina()
        )
        assertEquals(terminado(4), reglas.avisoAlPie.value)
    }

    @Test
    fun `Revisión previa · manda por orden de id aunque la tarjeta los tenga en otro orden`() =
        runTest {
            mesa4ConTresYMesa5()
            val desordenada = mesa(
                4,
                confirmado(403, provoleta(403)),
                confirmado(401, milanesa(401)),
                confirmado(402, pasta(402))
            )
            val reglas = reglas()

            reglas.lanzar(mandarACocina.para(desordenada))
            runCurrent()

            assertEquals(
                listOf(t08(401), t08(402), t08(403)),
                replica.peticiones.filter { it.startsWith("PUT ") }
            )
            assertTrue(
                "La revisión no anota a-mandar en orden: ${registro.lineas}",
                lineasDeCocina().first().endsWith(" a-mandar=[401,402,403]")
            )
        }

    @Test
    fun `Revisión previa · sin sesión, no manda nada, no avisa y anota sin-sesion`() = runTest {
        val apiDeMockK = mockk<ApiTabbie>()
        val salonDeMockK = mockk<RepositorioDeSalon>()
        coEvery { salonDeMockK.consultarMesas(any()) } returns ResultadoMesas.SinSesion
        val accion = MandarACocina(apiDeMockK, salonDeMockK, registro.registro)
            .para(mesa(4, confirmado(401, milanesa(401))))

        val revision = accion.revisar()

        assertEquals(Revision.NoActuar(null), revision)
        assertEquals(listOf(sinActuar("sin-sesion")), lineasDeCocina())
        coVerify(exactly = 0) { apiDeMockK.mandarACocina(any()) }
        coVerify(exactly = 1) { salonDeMockK.consultarMesas(Origen.ACCION) }
    }

    // ---------- trasLosEnvios y el desenlace, sin red (D5) ----------

    private fun accionDeLaMesa4(): Accion<List<Int>, List<EnvioDePedido>> =
        MandarACocina(mockk(), mockk(), registro.registro).para(
            mesa(4, confirmado(401, milanesa(401)), confirmado(402, provoleta(402)))
        )

    private val hecha = ResultadoDeAccion.Hecha(Unit)

    @Test
    fun `Tras los envíos · todos hechos sigue en curso`() {
        assertEquals(
            TrasLosEnvios.SigueEnCurso,
            accionDeLaMesa4().trasLosEnvios(
                listOf(EnvioDePedido(401, hecha), EnvioDePedido(402, hecha))
            )
        )
    }

    @Test
    fun `Tras los envíos · alguno sin hacer pasa a Actualizando sin aviso`() {
        assertEquals(
            TrasLosEnvios.Actualizando(null),
            accionDeLaMesa4().trasLosEnvios(
                listOf(
                    EnvioDePedido(401, hecha),
                    EnvioDePedido(402, ResultadoDeAccion.Rechazada(409))
                )
            )
        )
    }

    @Test
    fun `Tras los envíos · ninguno hecho pasa a Actualizando con el aviso del envío fallido`() {
        assertEquals(
            TrasLosEnvios.Actualizando(fallido),
            accionDeLaMesa4().trasLosEnvios(
                listOf(
                    EnvioDePedido(401, ResultadoDeAccion.SinRespuesta),
                    EnvioDePedido(402, ResultadoDeAccion.Fallida("sin-conexion"))
                )
            )
        )
    }

    private val sinMesas = Actualizacion(
        ResultadoMesas.SinConexion,
        ResultadoDeSolicitudes.SinConexion
    )

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Desenlace · sin mesas en la actualización, cuenta los que no salieron hechos y la tarjeta sigue`() {
        val accion = accionDeLaMesa4()

        val uno = accion.desenlace(
            listOf(401, 402),
            AccionTerminada(
                envio = listOf(
                    EnvioDePedido(401, hecha),
                    EnvioDePedido(402, ResultadoDeAccion.SinRespuesta)
                ),
                actualizacion = sinMesas
            )
        )
        val ninguno = accion.desenlace(
            listOf(401, 402),
            AccionTerminada(
                envio = listOf(
                    EnvioDePedido(401, ResultadoDeAccion.Rechazada(500)),
                    EnvioDePedido(402, ResultadoDeAccion.SinRespuesta)
                ),
                actualizacion = sinMesas
            )
        )
        val todos = accion.desenlace(
            listOf(401, 402),
            AccionTerminada(
                envio = listOf(EnvioDePedido(401, hecha), EnvioDePedido(402, hecha)),
                actualizacion = sinMesas
            )
        )

        assertEquals(aMedias(1), uno)
        assertEquals(fallido, ninguno)
        assertNull(todos)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Desenlace · la mesa ya no está en la actualización, avisa al pie con los que no salieron hechos`() {
        val accion = accionDeLaMesa4()
        val sinLaMesa = Actualizacion(
            ResultadoMesas.Mesas(listOf(mesa(5))),
            ResultadoDeSolicitudes.Solicitudes(emptyList())
        )

        val aMediasYFuera = accion.desenlace(
            listOf(401, 402),
            AccionTerminada(
                envio = listOf(
                    EnvioDePedido(401, hecha),
                    EnvioDePedido(402, ResultadoDeAccion.Rechazada(409))
                ),
                actualizacion = sinLaMesa
            )
        )
        val todasYFuera = accion.desenlace(
            listOf(401, 402),
            AccionTerminada(
                envio = listOf(EnvioDePedido(401, hecha), EnvioDePedido(402, hecha)),
                actualizacion = sinLaMesa
            )
        )

        assertEquals(aMediasAlPie(1, 4), aMediasYFuera)
        assertEquals(terminado(4), todasYFuera)
    }

    // ---------- MandarACocinaViewModel (D11) ----------

    /** Una acción de otra funcionalidad sobre la mesa 4, que queda en curso para siempre. */
    private class AccionAjena(objetivo: String) : Accion<Unit, Unit> {
        override val clave = ClaveDeAccion("otra-accion", objetivo)

        override suspend fun revisar(): Revision<Unit> = awaitCancellation()

        override suspend fun enviar(envios: Envios, datos: Unit) = Unit

        override fun trasLosEnvios(envio: Unit): TrasLosEnvios = TrasLosEnvios.SigueEnCurso

        override fun desenlace(datos: Unit, terminada: AccionTerminada<Unit>): Aviso? = null
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `ViewModel · estados, avisos y aviso al pie por número de mesa, solo de mandar-a-cocina`() =
        runTest {
            val mesa4 = mesa4ConDosYMesa5()
            demorasDeT08[401] = 1_000
            replica.codigosDeT08[501] = 500
            val reglas = reglas()
            val almacen = ViewModelStore()
            val vista = MandarACocinaViewModel(reglas, mandarACocina)
            almacen.put("ordenes", vista)
            try {
                backgroundScope.launch { vista.estados.collect {} }
                backgroundScope.launch { vista.avisos.collect {} }
                backgroundScope.launch { vista.avisoAlPie.collect {} }
                reglas.lanzar(AccionAjena("4"))
                runCurrent()

                vista.mandar(mesa4)
                runCurrent()
                assertEquals(mapOf(4 to EstadoDeAccion.EnCurso), vista.estados.value)

                vista.mandar(mesa5)
                runCurrent()
                assertEquals(mapOf(4 to EstadoDeAccion.EnCurso), vista.estados.value)
                assertEquals(mapOf(5 to fallido), vista.avisos.value)
                assertNull(vista.avisoAlPie.value)

                avanzar(1_000)
                assertEquals(emptyMap<Int, EstadoDeAccion>(), vista.estados.value)
                assertEquals(mapOf(5 to fallido), vista.avisos.value)
                assertEquals(terminado(4), vista.avisoAlPie.value)
                // La acción ajena sigue en las reglas, pero no en el ViewModel.
                assertEquals(
                    mapOf(ClaveDeAccion("otra-accion", "4") to EstadoDeAccion.EnCurso),
                    reglas.estados.value
                )
            } finally {
                almacen.clear()
            }
        }

    private companion object {
        const val CONFIRMED = "confirmed"
        const val IN_KITCHEN = "in_kitchen"
        const val CANCELED = "canceled"
        val RUTA_T08 = Regex("""/orders/(\d+)/send-to-kitchen""")
        val EVENTOS_DE_COCINA = listOf(
            "revision previa",
            "accion sin actuar",
            "envio a cocina",
            "resultado del envio a cocina"
        )
    }
}
