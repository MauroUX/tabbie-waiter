// Change tk-05-eventos-y-consulta-periodica (TK-05) · El estado del Salón en su repositorio (DP-109):
// T05 cada 5 s y en el momento ante un evento de pedido (WS-c2, DP-110). ApiTabbie es de MockK y todo
// corre en el tiempo virtual de runTest.
// Cubre: las transiciones desde Cargando (antes, en SalonViewModelTest); una consulta que falla con
// datos y sin datos, y que se recupera sola (DP-111); volverACargar() y vaciar(); qué pedidos se
// anotan y cuántas veces; y WS-c2: el evento, la consulta vieja que no pisa, la consulta que se
// adelantó al evento y el evento ilegible.
package com.tabbie.waiter.salon

import app.cash.turbine.test
import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.cobros.SolicitudDeCobro
import com.tabbie.waiter.comun.eventos.EventoDeTabbie
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.MesaDeRed
import com.tabbie.waiter.comun.red.PedidoDeRed
import com.tabbie.waiter.comun.red.SesionDeMesaDeRed
import com.tabbie.waiter.sesion.SesionEnMemoria
import io.mockk.coEvery
import io.mockk.mockk
import java.io.IOException
import java.math.BigDecimal
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class EstadoDelSalonTest {
    private val api = mockk<ApiTabbie>()
    private val sesionEnMemoria = SesionEnMemoria()
    private val registro = RegistroEnLista()

    /** El instante virtual, en ms, en que salió cada T05. */
    private val consultas = mutableListOf<Long>()

    private val hora = DatosDePrueba.HORA
    private val evento601 = EventoDeTabbie.PedidoConfirmado(601, mesa = 1, sesionDeMesaId = 11)
    private val recibido601 =
        "$hora evento de pedido recibido origen=evento pedido=601 mesa=1 sesion=11"

    private val mesaSinPedidos = listOf(mesaDeRed(1, 11))
    private val mesaCon601 = listOf(mesaDeRed(1, 11, PedidoDeRed(601, "confirmed")))
    private val estadoSinPedidos = EstadoSalon.ConMesas(listOf(MesaActiva(1, 11)))
    private val estadoCon601 = EstadoSalon.ConMesas(
        listOf(MesaActiva(1, 11, listOf(Pedido(601, EstadoDePedido.CONFIRMADO))))
    )

    @Before
    fun iniciarSesion() {
        sesionEnMemoria.guardar(DatosDePrueba.sesion())
    }

    private fun mesaDeRed(numero: Int, sesionId: Int, vararg pedidos: PedidoDeRed) = MesaDeRed(
        id = 20 + numero,
        number = numero,
        activeSession = SesionDeMesaDeRed(id = sesionId, orders = pedidos.toList())
    )

    private fun sinRed(): Nothing = throw IOException("sin red")

    private fun errorHttp(): Nothing =
        throw HttpException(Response.error<Any>(500, "{}".toResponseBody()))

    /** T05 responde [respuestas] en orden; la última se repite. */
    private fun TestScope.t05Responde(vararg respuestas: suspend () -> List<MesaDeRed>) {
        coEvery { api.mesasActivas(DatosDePrueba.RESTAURANTE_1) } coAnswers {
            val respuesta = respuestas[minOf(consultas.size, respuestas.lastIndex)]
            consultas += currentTime
            respuesta()
        }
    }

    private fun repositorio() = RepositorioDeSalon(
        api,
        sesionEnMemoria,
        registro.registro,
        contextoDelTope = EmptyCoroutineContext
    )

    /** Un repositorio que ya se mantiene al día. */
    private fun TestScope.repositorioAlDia(): RepositorioDeSalon {
        val repositorio = repositorio()
        backgroundScope.launch { repositorio.mantenerAlDia() }
        runCurrent()
        return repositorio
    }

    private fun TestScope.avanzar(milisegundos: Long) {
        advanceTimeBy(milisegundos)
        runCurrent()
    }

    private fun mesas(origen: String, cantidad: Int, sesiones: String) =
        "$hora mesas actualizadas origen=$origen cantidad=$cantidad sesiones=[$sesiones]"

    private fun confirmado(origen: String, pedido: Int, mesa: Int = 1, sesion: Int = 11) =
        "$hora pedido confirmado origen=$origen pedido=$pedido mesa=$mesa sesion=$sesion"

    private fun fallida(motivo: String, origen: String = "consulta") =
        "$hora consulta de mesas fallida origen=$origen motivo=$motivo"

    /** Desde Cargando, T05 tarda un segundo y el estado pasa a [esperado]. */
    private fun transicion(esperado: EstadoSalon, t05: suspend () -> List<MesaDeRed>) = runTest {
        t05Responde({
            delay(1_000)
            t05()
        })
        val repositorio = repositorio()

        repositorio.estado.test {
            assertEquals(EstadoSalon.Cargando, awaitItem())
            backgroundScope.launch { repositorio.mantenerAlDia() }
            assertEquals(esperado, awaitItem())
        }
    }

    @Test
    fun `Salón · cargando → con mesas`() = transicion(estadoSinPedidos) { mesaSinPedidos }

    @Test
    fun `Salón · cargando → vacío`() = transicion(EstadoSalon.SinMesas) { emptyList() }

    @Test
    fun `Salón · cargando → sin conexión`() = transicion(EstadoSalon.SinConexion) { sinRed() }

    @Test
    fun `Salón · cargando → sin conexión si vence el tope de 4 s`() =
        transicion(EstadoSalon.SinConexion) {
            delay(3_000)
            mesaSinPedidos
        }

    @Test
    fun `Salón · cargando → error si la consulta falla`() =
        transicion(EstadoSalon.Error) { errorHttp() }

    @Test
    fun `Salón · cargando → error si no hay sesión`() = runTest {
        t05Responde({ mesaSinPedidos })
        val repositorio = RepositorioDeSalon(
            api,
            SesionEnMemoria(),
            registro.registro,
            contextoDelTope = EmptyCoroutineContext
        )

        repositorio.estado.test {
            assertEquals(EstadoSalon.Cargando, awaitItem())
            backgroundScope.launch { repositorio.mantenerAlDia() }
            assertEquals(EstadoSalon.Error, awaitItem())
        }
        assertEquals(emptyList<Long>(), consultas)
        assertEquals(fallida("sin-sesion"), registro.lineas.first())
    }

    @Test
    fun `Salón · T05 sale al arrancar y a los 5000 ms, no a los 4999`() = runTest {
        t05Responde({ mesaSinPedidos })
        val repositorio = repositorioAlDia()
        assertEquals(listOf(0L), consultas)

        avanzar(4_999)
        assertEquals(listOf(0L), consultas)
        avanzar(1)
        assertEquals(listOf(0L, 5_000L), consultas)
        assertEquals(estadoSinPedidos, repositorio.estado.value)
    }

    @Test
    fun `Salón · sin conexión · se recupera solo en la consulta de los 5 s`() = runTest {
        t05Responde({ sinRed() }, { mesaSinPedidos })
        val repositorio = repositorioAlDia()
        assertEquals(EstadoSalon.SinConexion, repositorio.estado.value)

        avanzar(4_999)
        assertEquals(EstadoSalon.SinConexion, repositorio.estado.value)
        assertEquals(listOf(0L), consultas)

        avanzar(1)
        assertEquals(estadoSinPedidos, repositorio.estado.value)
        assertEquals(listOf(0L, 5_000L), consultas)
        assertEquals(
            listOf(fallida("sin-conexion"), mesas("consulta", 1, "11")),
            registro.lineas
        )
    }

    @Test
    fun `Salón · error · se recupera solo en la consulta de los 5 s`() = runTest {
        t05Responde({ errorHttp() }, { emptyList() })
        val repositorio = repositorioAlDia()
        assertEquals(EstadoSalon.Error, repositorio.estado.value)

        avanzar(5_000)
        assertEquals(EstadoSalon.SinMesas, repositorio.estado.value)
        assertEquals(
            listOf(fallida("respuesta-http codigo=500"), mesas("consulta", 0, "")),
            registro.lineas
        )
    }

    @Test
    fun `Salón · con mesas · las consultas que fallan conservan lo que había`() = runTest {
        t05Responde({ mesaCon601 }, { sinRed() }, { errorHttp() }, { mesaCon601 })
        val repositorio = repositorioAlDia()
        assertEquals(estadoCon601, repositorio.estado.value)

        avanzar(5_000)
        assertEquals(estadoCon601, repositorio.estado.value)
        avanzar(5_000)
        assertEquals(estadoCon601, repositorio.estado.value)
        avanzar(5_000)
        assertEquals(estadoCon601, repositorio.estado.value)

        // La última trae lo mismo que había antes de las fallas: no se anota otra vez.
        assertEquals(4, consultas.size)
        assertEquals(
            listOf(
                mesas("consulta", 1, "11"),
                confirmado("consulta", 601),
                fallida("sin-conexion"),
                fallida("respuesta-http codigo=500")
            ),
            registro.lineas
        )
    }

    @Test
    fun `Salón · vacío · las consultas que fallan conservan lo que había`() = runTest {
        t05Responde({ emptyList() }, { sinRed() }, { errorHttp() })
        val repositorio = repositorioAlDia()
        assertEquals(EstadoSalon.SinMesas, repositorio.estado.value)

        avanzar(5_000)
        assertEquals(EstadoSalon.SinMesas, repositorio.estado.value)
        avanzar(5_000)
        assertEquals(EstadoSalon.SinMesas, repositorio.estado.value)
        assertEquals(3, consultas.size)
    }

    @Test
    fun `Salón · error · volver a cargar pasa por cargando y consulta en el momento`() = runTest {
        t05Responde(
            { errorHttp() },
            {
                delay(1_000)
                mesaSinPedidos
            }
        )
        val repositorio = repositorioAlDia()
        assertEquals(EstadoSalon.Error, repositorio.estado.value)
        avanzar(2_000)

        repositorio.volverACargar()
        assertEquals(EstadoSalon.Cargando, repositorio.estado.value)
        runCurrent()
        assertEquals(listOf(0L, 2_000L), consultas)

        avanzar(1_000)
        assertEquals(estadoSinPedidos, repositorio.estado.value)
        avanzar(3_999)
        assertEquals(2, consultas.size)
        avanzar(1)
        assertEquals(listOf(0L, 2_000L, 7_000L), consultas)
    }

    @Test
    fun `Salón · sin conexión · volver a cargar con una consulta en curso no saca otra`() =
        runTest {
            t05Responde(
                { sinRed() },
                {
                    delay(1_000)
                    mesaSinPedidos
                }
            )
            val repositorio = repositorioAlDia()
            avanzar(5_200)
            assertEquals(EstadoSalon.SinConexion, repositorio.estado.value)

            repositorio.volverACargar()
            runCurrent()
            assertEquals(EstadoSalon.Cargando, repositorio.estado.value)

            avanzar(800)
            assertEquals(estadoSinPedidos, repositorio.estado.value)
            assertEquals(listOf(0L, 5_000L), consultas)
        }

    @Test
    fun `Salón · cargando y con datos · volver a cargar no hace nada`() = runTest {
        t05Responde(
            {
                delay(1_000)
                mesaSinPedidos
            },
            { emptyList() }
        )
        val repositorio = repositorioAlDia()
        repositorio.volverACargar()
        runCurrent()
        assertEquals(EstadoSalon.Cargando, repositorio.estado.value)

        avanzar(2_000)
        repositorio.volverACargar()
        runCurrent()
        assertEquals(estadoSinPedidos, repositorio.estado.value)
        assertEquals(listOf(0L), consultas)

        avanzar(4_000)
        repositorio.volverACargar()
        runCurrent()
        assertEquals(EstadoSalon.SinMesas, repositorio.estado.value)
        assertEquals(listOf(0L, 5_000L), consultas)
    }

    @Test
    fun `Salón · vaciar vuelve a cargando y olvida lo visto`() = runTest {
        t05Responde({ mesaCon601 })
        val repositorio = repositorioAlDia()
        assertEquals(estadoCon601, repositorio.estado.value)

        repositorio.vaciar()
        assertEquals(EstadoSalon.Cargando, repositorio.estado.value)

        // Lo mismo, visto otra vez, se anota como la primera.
        avanzar(5_000)
        assertEquals(estadoCon601, repositorio.estado.value)
        val primera = listOf(mesas("consulta", 1, "11"), confirmado("consulta", 601))
        assertEquals(primera + primera, registro.lineas)
    }

    @Test
    fun `Salón · una consulta que no trae cambios no anota nada`() = runTest {
        t05Responde({ mesaCon601 })
        repositorioAlDia()

        avanzar(5_000)
        avanzar(5_000)

        assertEquals(3, consultas.size)
        assertEquals(
            listOf(mesas("consulta", 1, "11"), confirmado("consulta", 601)),
            registro.lineas
        )
    }

    @Test
    fun `Salón · un pedido que pasa a la cocina cambia las mesas, sin otro pedido confirmado`() =
        runTest {
            t05Responde(
                { mesaCon601 },
                { listOf(mesaDeRed(1, 11, PedidoDeRed(601, "in_kitchen"))) }
            )
            val repositorio = repositorioAlDia()

            avanzar(5_000)

            assertEquals(
                EstadoSalon.ConMesas(
                    listOf(MesaActiva(1, 11, listOf(Pedido(601, EstadoDePedido.EN_COCINA))))
                ),
                repositorio.estado.value
            )
            assertEquals(
                listOf(
                    mesas("consulta", 1, "11"),
                    confirmado("consulta", 601),
                    mesas("consulta", 1, "11")
                ),
                registro.lineas
            )
        }

    @Test
    fun `Salón · un pedido nuevo se anota, sin repetir el que ya estaba`() = runTest {
        t05Responde(
            { mesaCon601 },
            {
                listOf(
                    mesaDeRed(
                        1,
                        11,
                        PedidoDeRed(601, "confirmed"),
                        PedidoDeRed(602, "confirmed")
                    )
                )
            }
        )
        repositorioAlDia()

        avanzar(5_000)
        avanzar(5_000)

        assertEquals(
            listOf(
                mesas("consulta", 1, "11"),
                confirmado("consulta", 601),
                mesas("consulta", 1, "11"),
                confirmado("consulta", 602)
            ),
            registro.lineas
        )
    }

    @Test
    fun `Salón · se anotan solo los confirmados, y un estado desconocido se descarta`() = runTest {
        t05Responde({
            listOf(
                mesaDeRed(
                    2,
                    12,
                    PedidoDeRed(605, "confirmed"),
                    PedidoDeRed(601, "in_kitchen"),
                    PedidoDeRed(602, "estado-inventado"),
                    PedidoDeRed(603, "canceled"),
                    PedidoDeRed(604, "confirmed")
                ),
                mesaDeRed(3, 13, PedidoDeRed(600, "confirmed"))
            )
        })
        val repositorio = repositorioAlDia()

        assertEquals(
            EstadoSalon.ConMesas(
                listOf(
                    MesaActiva(
                        2,
                        12,
                        listOf(
                            Pedido(605, EstadoDePedido.CONFIRMADO),
                            Pedido(601, EstadoDePedido.EN_COCINA),
                            Pedido(603, EstadoDePedido.CANCELADO),
                            Pedido(604, EstadoDePedido.CONFIRMADO)
                        )
                    ),
                    MesaActiva(3, 13, listOf(Pedido(600, EstadoDePedido.CONFIRMADO)))
                )
            ),
            repositorio.estado.value
        )
        assertEquals(
            listOf(
                mesas("consulta", 2, "12,13"),
                confirmado("consulta", 605, mesa = 2, sesion = 12),
                confirmado("consulta", 604, mesa = 2, sesion = 12),
                confirmado("consulta", 600, mesa = 3, sesion = 13)
            ),
            registro.lineas
        )
    }

    @Test
    fun `WS-c2 · un evento saca T05 en el momento y el pedido queda con origen evento`() = runTest {
        t05Responde({ mesaSinPedidos }, { mesaCon601 })
        val repositorio = repositorioAlDia()
        avanzar(2_000)
        assertEquals(estadoSinPedidos, repositorio.estado.value)

        repositorio.alLlegar(evento601)
        runCurrent()

        assertEquals(listOf(0L, 2_000L), consultas)
        assertEquals(estadoCon601, repositorio.estado.value)
        assertEquals(
            listOf(
                mesas("consulta", 1, "11"),
                recibido601,
                mesas("evento", 1, "11"),
                confirmado("evento", 601)
            ),
            registro.lineas
        )
        avanzar(4_999)
        assertEquals(2, consultas.size)
        avanzar(1)
        assertEquals(listOf(0L, 2_000L, 7_000L), consultas)
        assertEquals(4, registro.lineas.size)
    }

    @Test
    fun `WS-c2 · un evento con T05 en curso la corta y lo viejo no pisa el pedido`() = runTest {
        t05Responde(
            { mesaSinPedidos },
            {
                delay(2_000)
                mesaSinPedidos
            },
            {
                delay(300)
                mesaCon601
            }
        )
        val repositorio = repositorioAlDia()
        // A los 5000 ms sale la periódica, que tarda 2 s y trae lo de antes del evento.
        avanzar(5_500)
        assertEquals(listOf(0L, 5_000L), consultas)

        repositorio.alLlegar(evento601)
        runCurrent()
        assertEquals(listOf(0L, 5_000L, 5_500L), consultas)
        avanzar(300)
        assertEquals(estadoCon601, repositorio.estado.value)

        // Pasó la hora en que habría respondido la cortada: el pedido sigue, y no hay otra línea.
        avanzar(2_000)
        assertEquals(estadoCon601, repositorio.estado.value)
        assertEquals(
            listOf(
                mesas("consulta", 1, "11"),
                recibido601,
                mesas("evento", 1, "11"),
                confirmado("evento", 601)
            ),
            registro.lineas
        )
    }

    @Test
    fun `WS-c2 · si la consulta trajo antes el pedido, su evento no lo anota otra vez`() = runTest {
        t05Responde({ mesaCon601 })
        val repositorio = repositorioAlDia()
        avanzar(1_000)

        repositorio.alLlegar(evento601)
        runCurrent()

        assertEquals(listOf(0L, 1_000L), consultas)
        assertEquals(estadoCon601, repositorio.estado.value)
        assertEquals(
            listOf(mesas("consulta", 1, "11"), confirmado("consulta", 601), recibido601),
            registro.lineas
        )
    }

    @Test
    fun `WS-c2 · un evento ilegible se anota y saca T05 en el momento`() = runTest {
        t05Responde({ mesaSinPedidos }, { mesaCon601 })
        val repositorio = repositorioAlDia()
        avanzar(1_000)

        repositorio.alLlegar(EventoDeTabbie.PedidoIlegible)
        runCurrent()

        assertEquals(listOf(0L, 1_000L), consultas)
        assertEquals(estadoCon601, repositorio.estado.value)
        assertEquals(
            listOf(
                mesas("consulta", 1, "11"),
                "$hora evento de pedido ilegible origen=evento",
                mesas("evento", 1, "11"),
                confirmado("evento", 601)
            ),
            registro.lineas
        )
    }

    @Test
    fun `WS-c2 · si falla la consulta que pidió el evento, se anota con origen evento`() = runTest {
        t05Responde({ mesaSinPedidos }, { sinRed() }, { mesaCon601 })
        val repositorio = repositorioAlDia()
        avanzar(1_000)

        repositorio.alLlegar(evento601)
        runCurrent()
        assertEquals(estadoSinPedidos, repositorio.estado.value)
        assertEquals(fallida("sin-conexion", origen = "evento"), registro.lineas.last())

        avanzar(5_000)
        assertEquals(estadoCon601, repositorio.estado.value)
        assertEquals(confirmado("consulta", 601), registro.lineas.last())
    }

    @Test
    fun `Salón · los eventos de solicitudes no sacan T05 ni se anotan`() = runTest {
        t05Responde({ mesaSinPedidos })
        val repositorio = repositorioAlDia()
        avanzar(1_000)
        val solicitud = SolicitudDeCobro(
            id = "sol-1",
            mesa = 1,
            sesionDeMesaId = 11,
            userId = "101",
            monto = BigDecimal("1500"),
            montoSinPropina = null,
            metodo = "Cash"
        )

        repositorio.alLlegar(EventoDeTabbie.SolicitudPedida(solicitud))
        repositorio.alLlegar(EventoDeTabbie.SolicitudQuitada("sol-1"))
        repositorio.alLlegar(EventoDeTabbie.SolicitudIlegible)
        runCurrent()
        assertEquals(listOf(0L), consultas)
        assertEquals(listOf(mesas("consulta", 1, "11")), registro.lineas)

        // Control positivo: uno de pedido, en el mismo momento, sí la saca.
        repositorio.alLlegar(evento601)
        runCurrent()
        assertEquals(listOf(0L, 1_000L), consultas)
    }
}
