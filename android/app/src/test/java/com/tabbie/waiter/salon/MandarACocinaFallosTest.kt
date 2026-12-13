// Change tk-12-mandar-a-cocina (TK-12) · Bugs de la revisión adversarial del PR #32 (HU-04).
// Bug 1: el aviso de la tarjeta es de la mesa tal como estaba al tocar "Mandar a cocina", con su
// sesionDeMesaId. Compose UI test sobre Robolectric, a 960 × 600 dp, de OrdenesConectada con
// SalonViewModel y MandarACocinaViewModel reales; el repositorio, ReglasDeAcciones y MandarACocina
// van en MockK, y el test pone el aviso en avisosEnTarjeta. Un caso a cada lado: con la misma
// sesión el aviso sigue tras la actualización; con otra sesión (un grupo nuevo en la mesa 4) no se
// ve, y el botón sigue.
// Bug 2: un pedido que la T05 de la revisión previa trae dos veces en la mesa sale en un solo PUT
// (C5, RNF-6). Unitario con MockK (la revisión devuelve cada pedido una vez) y por la red, con
// MockWebServer y la pila real: exactamente dos PUT, uno al 401 y otro al 402.
package com.tabbie.waiter.salon

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.R
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.cobros.RepositorioDeCobros
import com.tabbie.waiter.comun.acciones.Accion
import com.tabbie.waiter.comun.acciones.Aviso
import com.tabbie.waiter.comun.acciones.ClaveDeAccion
import com.tabbie.waiter.comun.acciones.EstadoDeAccion
import com.tabbie.waiter.comun.acciones.ReglasDeAcciones
import com.tabbie.waiter.comun.acciones.Revision
import com.tabbie.waiter.comun.acciones.Texto
import com.tabbie.waiter.comun.diagnostico.Origen
import com.tabbie.waiter.comun.red.ActualizacionDeSalonYCobros
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.ClienteDeAcciones
import com.tabbie.waiter.comun.red.ClienteHttp
import com.tabbie.waiter.comun.red.PETICION_T05
import com.tabbie.waiter.comun.red.PETICION_T06
import com.tabbie.waiter.comun.ui.componentes.TipoDeAviso
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import com.tabbie.waiter.salon.MesasDePrueba.confirmado
import com.tabbie.waiter.salon.MesasDePrueba.item
import com.tabbie.waiter.sesion.SesionEnMemoria
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h600dp-land-tvdpi")
class MandarACocinaFallosTest {
    @get:Rule
    val compose = createComposeRule()

    private val esperaMs = 5_000L
    private val textoFallido =
        "No se pudo confirmar el envío. Revisa la mesa antes de volver a intentar."

    // ---------- Bug 1 · El aviso de la tarjeta y el grupo nuevo ----------

    private val salonEnPantalla = MutableStateFlow<EstadoSalon>(EstadoSalon.Cargando)
    private val avisosEnTarjeta =
        MutableStateFlow<Map<ClaveDeAccion, Aviso.EnTarjeta>>(emptyMap())
    private val reglasDeMockK = mockk<ReglasDeAcciones>()
    private val mandarDeMockK = mockk<MandarACocina>()

    /** La mesa 4 del primer grupo (sesión 104), con el pedido 401 confirmado. */
    private val mesa4Grupo104 = MesaActiva(
        numero = 4,
        sesionDeMesaId = 104,
        pedidos = listOf(confirmado(401, item(4011, 1, "Pollo al verdeo", "Principales")))
    )

    /** La misma mesa y la misma sesión, después de una actualización que trae otro pedido. */
    private val mesa4Grupo104Actualizada = MesaActiva(
        numero = 4,
        sesionDeMesaId = 104,
        pedidos = listOf(
            confirmado(401, item(4011, 1, "Pollo al verdeo", "Principales")),
            confirmado(402, item(4021, 1, "Ravioles de ricota", "Principales"))
        )
    )

    /** Otro grupo en la mesa 4 (sesión 105), con un pedido confirmado nuevo. */
    private val mesa4Grupo105 = MesaActiva(
        numero = 4,
        sesionDeMesaId = 105,
        pedidos = listOf(confirmado(411, item(4111, 1, "Flan casero", "Postres")))
    )

    private val avisoFallidoDeLaMesa4 = mapOf(
        ClaveDeAccion("mandar-a-cocina", "4") to
            Aviso.EnTarjeta(TipoDeAviso.Error, Texto.Simple(R.string.cocina_fallido))
    )

    /** OrdenesConectada con los ViewModels reales, creados fuera de la composición. */
    private fun mostrarOrdenes(inicial: MesaActiva) {
        salonEnPantalla.value = EstadoSalon.ConMesas(listOf(inicial))
        val repositorio = mockk<RepositorioDeSalon>()
        every { repositorio.estado } returns salonEnPantalla
        every { reglasDeMockK.estados } returns
            MutableStateFlow(emptyMap<ClaveDeAccion, EstadoDeAccion>())
        every { reglasDeMockK.avisosEnTarjeta } returns avisosEnTarjeta
        every { reglasDeMockK.avisoAlPie } returns MutableStateFlow<Aviso.AlPie?>(null)
        every {
            reglasDeMockK.lanzar(any<Accion<List<Int>, List<EnvioDePedido>>>())
        } returns true
        every { mandarDeMockK.para(any()) } returns mockk(relaxed = true)
        val salon = SalonViewModel(repositorio)
        val cocina = MandarACocinaViewModel(reglasDeMockK, mandarDeMockK)
        compose.setContent {
            TabbieTheme { OrdenesConectada(viewModel = salon, cocina = cocina) }
        }
    }

    private fun dentroDe(tag: String) = hasAnyAncestor(hasTestTag(tag))

    private fun dice(texto: String) = hasText(texto) or hasAnyDescendant(hasText(texto))

    private fun hayEnLaMesa4(texto: String): Boolean = compose
        .onAllNodes(hasText(texto) and dentroDe("mesa-4"), useUnmergedTree = true)
        .fetchSemanticsNodes()
        .isNotEmpty()

    private fun hayAvisoEnLaMesa4(): Boolean = compose
        .onAllNodes(hasTestTag("aviso-mesa-4"), useUnmergedTree = true)
        .fetchSemanticsNodes()
        .isNotEmpty()

    private fun botonDeLaMesa4() = compose.onNode(
        hasTestTag("mandar-a-cocina-4") and dentroDe("mesa-4"),
        useUnmergedTree = true
    )

    private fun elAvisoDeLaMesa4DiceFallido() {
        compose.onNode(
            hasTestTag("aviso-mesa-4") and dentroDe("mesa-4") and dice(textoFallido),
            useUnmergedTree = true
        ).assertIsDisplayed()
    }

    /** Pasos 1 y 2: se toca "Mandar a cocina" en la mesa 4 (104) y llega el aviso de error. */
    private fun tocarYQueFalle() {
        mostrarOrdenes(mesa4Grupo104)
        compose.waitUntil("se ve el pedido 401 en mesa-4", esperaMs) {
            hayEnLaMesa4("1 × Pollo al verdeo")
        }

        botonDeLaMesa4().performClick()
        compose.waitForIdle()
        verify(exactly = 1) {
            reglasDeMockK.lanzar(any<Accion<List<Int>, List<EnvioDePedido>>>())
        }
        verify(exactly = 1) {
            mandarDeMockK.para(match { it.numero == 4 && it.sesionDeMesaId == 104 })
        }

        avisosEnTarjeta.value = avisoFallidoDeLaMesa4
        compose.waitUntil("se ve el aviso de la mesa 4", esperaMs) { hayAvisoEnLaMesa4() }
        elAvisoDeLaMesa4DiceFallido()
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Bug revisión adversarial 1 · HU-04 · con la misma sesión, el aviso de la mesa 4 sigue tras la actualización`() {
        tocarYQueFalle()

        // La mesa 4 sigue con la sesión 104 y trae otro pedido confirmado.
        salonEnPantalla.value = EstadoSalon.ConMesas(listOf(mesa4Grupo104Actualizada))
        compose.waitUntil("se ve el pedido 402 en mesa-4", esperaMs) {
            hayEnLaMesa4("1 × Ravioles de ricota")
        }

        elAvisoDeLaMesa4DiceFallido()
        botonDeLaMesa4().assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun `Bug revisión adversarial 1 · HU-04 · el aviso de la mesa 4 no pasa al grupo nuevo`() {
        tocarYQueFalle()

        // Control: con la misma sesión y otro pedido, el aviso sigue.
        salonEnPantalla.value = EstadoSalon.ConMesas(listOf(mesa4Grupo104Actualizada))
        compose.waitUntil("se ve el pedido 402 en mesa-4", esperaMs) {
            hayEnLaMesa4("1 × Ravioles de ricota")
        }
        elAvisoDeLaMesa4DiceFallido()

        // El fallo: la mesa 4 vuelve con otro grupo (sesión 105). El aviso sigue en
        // avisosEnTarjeta, porque nadie lo borró, y no tiene que verse en la tarjeta nueva.
        salonEnPantalla.value = EstadoSalon.ConMesas(listOf(mesa4Grupo105))
        compose.waitUntil("se ve el pedido 411 en mesa-4", esperaMs) {
            hayEnLaMesa4("1 × Flan casero")
        }
        assertEquals(avisoFallidoDeLaMesa4, avisosEnTarjeta.value)

        compose.onAllNodes(hasTestTag("aviso-mesa-4"), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .let { assertTrue("El aviso del grupo anterior pasó al nuevo", it.isEmpty()) }
        compose.onAllNodes(hasText(textoFallido), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .let { assertTrue("El texto del aviso sigue en pantalla", it.isEmpty()) }
        botonDeLaMesa4().assertIsDisplayed().assertIsEnabled().assertHasClickAction()
    }

    // ---------- Bug 2 · El pedido repetido en la T05 de la revisión previa ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Bug revisión adversarial 2 · HU-04 · la revisión previa manda una vez el pedido que T05 trae repetido`() =
        runTest {
            val registro = RegistroEnLista()
            val salon = mockk<RepositorioDeSalon>()
            coEvery { salon.consultarMesas(Origen.ACCION) } returns ResultadoMesas.Mesas(
                listOf(
                    MesaActiva(
                        4,
                        104,
                        listOf(
                            Pedido(401, EstadoDePedido.CONFIRMADO),
                            Pedido(401, EstadoDePedido.CONFIRMADO),
                            Pedido(402, EstadoDePedido.CONFIRMADO)
                        )
                    )
                )
            )
            val dibujada = MesaActiva(
                4,
                104,
                listOf(
                    Pedido(401, EstadoDePedido.CONFIRMADO),
                    Pedido(402, EstadoDePedido.CONFIRMADO)
                )
            )
            val accion = MandarACocina(mockk<ApiTabbie>(), salon, registro.registro)
                .para(dibujada)

            val revision = accion.revisar()

            assertEquals(Revision.Actuar(listOf(401, 402)), revision)
            coVerify(exactly = 1) { salon.consultarMesas(Origen.ACCION) }
        }

    /** Réplica con la mesa 4 (sesión 104), cuya T05 trae el pedido 401 dos veces. */
    private class ReplicaConPedidoRepetido : Dispatcher() {
        /** Pedido → su estado en la réplica. */
        val estados = ConcurrentHashMap(mapOf(401 to CONFIRMED, 402 to CONFIRMED))
        val peticiones: MutableList<String> = CopyOnWriteArrayList()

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

        private fun pedido(id: Int): String = DatosDePrueba.pedidoConItemsDeT05(
            id,
            estados.getValue(id),
            4,
            DatosDePrueba.itemDeT05(id * 10 + 1, 1, "Pollo al verdeo", "Principales")
        )

        private fun t05(): String = DatosDePrueba.respuestaDeT05(
            DatosDePrueba.mesaConOrdenesDeT05(
                24,
                4,
                104,
                "\"4500.00\"",
                pedido(401),
                pedido(401),
                pedido(402)
            )
        )

        private fun t08(id: Int): MockResponse {
            val estado = estados[id] ?: return error(404, "Not Found")
            if (estado != CONFIRMED) return error(409, "Conflict")
            estados[id] = IN_KITCHEN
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
            peticiones += peticion
            val id = RUTA_T08.matchEntire(ruta)?.groupValues?.getOrNull(1)?.toIntOrNull()
            return when {
                peticion == PETICION_T05 -> json(200, t05())
                peticion == PETICION_T06 -> json(200, "[]")
                request.method == "PUT" && id != null -> t08(id)
                else -> error(404, "Not Found")
            }
        }
    }

    /**
     * ApiTabbie real, con T05, T06 y T08 bloqueando el hilo de la prueba hasta la respuesta: así el
     * tiempo virtual no corre mientras la petición está en camino y ningún tope la corta.
     */
    private class ApiBloqueante(private val real: ApiTabbie) : ApiTabbie by real {
        override suspend fun mesasActivas(restaurantId: String) =
            runBlocking(Dispatchers.IO) { real.mesasActivas(restaurantId) }

        override suspend fun solicitudes() = runBlocking(Dispatchers.IO) { real.solicitudes() }

        override suspend fun mandarACocina(pedidoId: Int) =
            runBlocking(Dispatchers.IO) { real.mandarACocina(pedidoId) }
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Bug revisión adversarial 2 · HU-04 · por la red, el pedido repetido en T05 sale en un solo PUT`() =
        runTest {
            val replica = ReplicaConPedidoRepetido()
            val servidor = MockWebServer()
            servidor.dispatcher = replica
            servidor.start()
            try {
                val registro = RegistroEnLista()
                val sesion = SesionEnMemoria()
                sesion.guardar(DatosDePrueba.sesion())
                val api = ApiBloqueante(
                    ClienteHttp.crearRetrofit(servidor.url("/").toString(), sesion)
                        .create(ApiTabbie::class.java)
                )
                val salon = RepositorioDeSalon(
                    api,
                    sesion,
                    registro.registro,
                    contextoDelTope = EmptyCoroutineContext
                )
                val cobros = RepositorioDeCobros(
                    api,
                    sesion,
                    registro.registro,
                    contextoDelTope = EmptyCoroutineContext
                )
                val cliente = ClienteDeAcciones(
                    ActualizacionDeSalonYCobros(salon, cobros, sesion.sesion),
                    registro.registro,
                    contextoDelTope = EmptyCoroutineContext
                )
                val reglas = ReglasDeAcciones(
                    cliente,
                    backgroundScope,
                    sesion.sesion,
                    registro.registro,
                    null
                )
                runCurrent()
                val dibujada = MesaActiva(
                    4,
                    104,
                    listOf(
                        confirmado(401, item(4011, 1, "Pollo al verdeo", "Principales")),
                        confirmado(402, item(4021, 1, "Pollo al verdeo", "Principales"))
                    )
                )

                assertTrue(
                    reglas.lanzar(MandarACocina(api, salon, registro.registro).para(dibujada))
                )
                runCurrent()

                // La revisión previa es la primera T05, y después sale un solo PUT por pedido.
                assertEquals(PETICION_T05, replica.peticiones.first())
                assertEquals(
                    listOf(t08(401), t08(402)),
                    replica.peticiones.filter { it.startsWith("PUT ") }
                )
                assertEquals(mapOf(401 to IN_KITCHEN, 402 to IN_KITCHEN), replica.estados.toMap())
                // La acción terminó: la mesa 4 ya no está en curso.
                assertEquals(emptyMap<ClaveDeAccion, EstadoDeAccion>(), reglas.estados.value)
            } finally {
                servidor.close()
            }
        }

    private fun t08(id: Int) = "PUT /orders/$id/send-to-kitchen"

    private companion object {
        const val CONFIRMED = "confirmed"
        const val IN_KITCHEN = "in_kitchen"
        val RUTA_T08 = Regex("""/orders/(\d+)/send-to-kitchen""")
    }
}
