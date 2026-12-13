// Change tk-05-eventos-y-consulta-periodica (TK-05) · Las solicitudes de cobro (T06) y los cobros de
// cada mesa (T07) en su repositorio (DP-109), con ApiTabbie en MockK y el tiempo virtual de runTest.
// Cubre: cada 15 s (14999 y 15000 ms); T07 espera las mesas y va de a una (DP-112); el tope de 4 s
// (3999 y 4000 ms); qué se anota y cuándo; las consultas que fallan (DP-111); los elementos de T06
// que no se pueden leer; la sesión de mesa que se va; vaciar(); y WS-c3: la solicitud que entra y
// la que sale por evento, las consultas viejas que no lo pisan (DP-110) y el evento ilegible.
// Por la revisión adversarial: T06 en otro orden, que no es un cambio, y el evento que llega antes
// de la primera T06, que no hace de lista completa (DP-111).
// Change tk-06-aviso-y-reconexion (TK-06): se va EstadoSalon.SinConexion (DP-121), así que "T07
// espera a que haya mesas" ya no pasa por él; lo que afirma no cambia. Se suma reconectar() (DP-118,
// DP-120, WS-c7): corta la T06 y la ronda de T07 colgadas y las saca en el momento, anotadas siempre
// con origen reconexion (también sin mesas, con cantidad=0, y la primera ronda si todavía no había
// empezado); y después T06 y T07 vuelven a los 15000 ms de la reconexión, no a los 14999.
// Change tk-14-pagos-solicitudes (TK-14): la solicitud esperada lleva el nombre que manda el JSON (userName), que Cobros ahora lee.
package com.tabbie.waiter.cobros

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.comun.eventos.EventoDeTabbie
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.CobroDeRed
import com.tabbie.waiter.salon.EstadoSalon
import com.tabbie.waiter.salon.MesaActiva
import com.tabbie.waiter.sesion.SesionEnMemoria
import io.mockk.coEvery
import io.mockk.mockk
import java.io.IOException
import java.math.BigDecimal
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class RepositorioDeCobrosTest {
    private val api = mockk<ApiTabbie>()
    private val sesionEnMemoria = SesionEnMemoria()
    private val registro = RegistroEnLista()
    private val mesas = MutableStateFlow<EstadoSalon>(EstadoSalon.Cargando)

    /** El instante virtual, en ms, en que salió cada T06; y el de cada T07, con su sesión. */
    private val consultasT06 = mutableListOf<Long>()
    private val consultasT07 = mutableListOf<Pair<Int, Long>>()

    private val hora = DatosDePrueba.HORA
    private val dosMesas = EstadoSalon.ConMesas(listOf(MesaActiva(1, 11), MesaActiva(2, 12)))
    private val solA = solicitud("sol-a", mesa = 1, sesion = 11)
    private val solB = solicitud("sol-b", mesa = 2, sesion = 12)
    private val jsonA = DatosDePrueba.solicitud("sol-a", numeroDeMesa = 1, sesionId = 11)
    private val jsonB = DatosDePrueba.solicitud("sol-b", numeroDeMesa = 2, sesionId = 12)

    @Before
    fun iniciarSesion() {
        sesionEnMemoria.guardar(DatosDePrueba.sesion())
    }

    /** La solicitud que se lee de [DatosDePrueba.solicitud] con el mismo id. */
    private fun solicitud(id: String, mesa: Int, sesion: Int) = SolicitudDeCobro(
        id = id,
        mesa = mesa,
        sesionDeMesaId = sesion,
        userId = "101",
        monto = BigDecimal("1500"),
        montoSinPropina = BigDecimal("1400"),
        metodo = "Cash",
        nombre = DatosDePrueba.nombreDeComensal(mesa)
    )

    private fun t06(vararg solicitudes: String): JsonArray =
        Json.parseToJsonElement(solicitudes.joinToString(",", "[", "]")).jsonArray

    private fun cobroDeRed(id: Int) = CobroDeRed(id, BigDecimal("1500.00"), "POS", 101)

    private fun cobro(id: Int) = Cobro(id, BigDecimal("1500.00"), "POS", 101)

    private fun sinRed(): Nothing = throw IOException("sin red")

    private fun errorHttp(): Nothing =
        throw HttpException(Response.error<Any>(500, "{}".toResponseBody()))

    /** T06 responde [respuestas] en orden; la última se repite. */
    private fun TestScope.t06Responde(vararg respuestas: suspend () -> JsonArray) {
        coEvery { api.solicitudes() } coAnswers {
            val respuesta = respuestas[minOf(consultasT06.size, respuestas.lastIndex)]
            consultasT06 += currentTime
            respuesta()
        }
    }

    /** T07 responde [respuesta], que recibe la sesión de mesa. */
    private fun TestScope.t07Responde(respuesta: suspend (Int) -> List<CobroDeRed>) {
        coEvery { api.cobros(any()) } coAnswers {
            val sesion = firstArg<Int>()
            consultasT07 += sesion to currentTime
            respuesta(sesion)
        }
    }

    /** Un repositorio que ya se mantiene al día. */
    private fun TestScope.repositorioAlDia(): RepositorioDeCobros {
        val repositorio = RepositorioDeCobros(
            api,
            sesionEnMemoria,
            registro.registro,
            contextoDelTope = EmptyCoroutineContext
        )
        backgroundScope.launch { repositorio.mantenerAlDia(mesas) }
        runCurrent()
        return repositorio
    }

    private fun TestScope.avanzar(milisegundos: Long) {
        advanceTimeBy(milisegundos)
        runCurrent()
    }

    private fun solicitudes(origen: String, cantidad: Int) =
        "$hora solicitudes actualizadas origen=$origen cantidad=$cantidad"

    private fun agregada(origen: String, solicitud: SolicitudDeCobro) =
        "$hora solicitud agregada origen=$origen solicitud=${solicitud.id} " +
            "mesa=${solicitud.mesa} sesion=${solicitud.sesionDeMesaId}"

    private fun quitada(origen: String, solicitud: SolicitudDeCobro) =
        "$hora solicitud quitada origen=$origen solicitud=${solicitud.id} " +
            "mesa=${solicitud.mesa} sesion=${solicitud.sesionDeMesaId}"

    private fun cobros(sesion: Int, cantidad: Int) =
        "$hora cobros actualizados origen=consulta sesion=$sesion cantidad=$cantidad"

    private fun RepositorioDeCobros.idsDeSolicitudes() =
        estado.value.solicitudes?.map { it.id }?.toSet()

    @Test
    fun `Cobros · T06 sale al arrancar y a los 15000 ms, no a los 14999`() = runTest {
        t06Responde({ t06() })
        val repositorio = repositorioAlDia()
        assertEquals(listOf(0L), consultasT06)

        avanzar(14_999)
        assertEquals(listOf(0L), consultasT06)
        avanzar(1)
        assertEquals(listOf(0L, 15_000L), consultasT06)
        assertEquals(EstadoDeCobros(solicitudes = emptyList()), repositorio.estado.value)
    }

    @Test
    fun `Cobros · T07 espera a que haya mesas y vuelve a los 15000 ms, no a los 14999`() = runTest {
        t06Responde({ t06() })
        t07Responde { emptyList() }
        repositorioAlDia()
        avanzar(5_000)
        mesas.value = EstadoSalon.Error
        avanzar(1_000)
        assertEquals(emptyList<Pair<Int, Long>>(), consultasT07)

        mesas.value = EstadoSalon.ConMesas(listOf(MesaActiva(1, 11)))
        runCurrent()
        assertEquals(listOf(11 to 6_000L), consultasT07)

        avanzar(14_999)
        assertEquals(listOf(11 to 6_000L), consultasT07)
        avanzar(1)
        assertEquals(listOf(11 to 6_000L, 11 to 21_000L), consultasT07)
    }

    @Test
    fun `Cobros · un salón vacío también arranca los 15 s de T07`() = runTest {
        t06Responde({ t06() })
        t07Responde { emptyList() }
        mesas.value = EstadoSalon.SinMesas
        repositorioAlDia()
        avanzar(3_000)

        mesas.value = EstadoSalon.ConMesas(listOf(MesaActiva(1, 11)))
        avanzar(11_999)
        assertEquals(emptyList<Pair<Int, Long>>(), consultasT07)
        avanzar(1)
        assertEquals(listOf(11 to 15_000L), consultasT07)
    }

    @Test
    fun `Cobros · T07 va de a una mesa por vez`() = runTest {
        t06Responde({ t06() })
        t07Responde {
            delay(1_000)
            listOf(cobroDeRed(it))
        }
        mesas.value = dosMesas
        val repositorio = repositorioAlDia()
        assertEquals(listOf(11 to 0L), consultasT07)

        avanzar(999)
        assertEquals(listOf(11 to 0L), consultasT07)
        avanzar(1)
        assertEquals(listOf(11 to 0L, 12 to 1_000L), consultasT07)

        avanzar(1_000)
        assertEquals(
            mapOf(11 to listOf(cobro(11)), 12 to listOf(cobro(12))),
            repositorio.estado.value.cobros
        )
    }

    @Test
    fun `WS-c1 · la primera consulta de solicitudes y de cobros queda en el estado y se anota`() =
        runTest {
            t06Responde({ t06() })
            t07Responde { if (it == 11) listOf(cobroDeRed(1)) else emptyList() }
            mesas.value = dosMesas

            val repositorio = repositorioAlDia()

            assertEquals(
                EstadoDeCobros(
                    solicitudes = emptyList(),
                    cobros = mapOf(11 to listOf(cobro(1)), 12 to emptyList())
                ),
                repositorio.estado.value
            )
            // Entre T06 y T07 no hay un orden fijado.
            assertEquals(
                listOf(solicitudes("consulta", 0), cobros(11, 1), cobros(12, 0)).sorted(),
                registro.lineas.sorted()
            )
        }

    @Test
    fun `Cobros · las consultas que no traen cambios no anotan nada`() = runTest {
        t06Responde({ t06(jsonA) })
        t07Responde { listOf(cobroDeRed(1)) }
        mesas.value = EstadoSalon.ConMesas(listOf(MesaActiva(1, 11)))
        repositorioAlDia()
        val primeras = registro.lineas.toList()
        assertEquals(
            listOf(solicitudes("consulta", 1), agregada("consulta", solA), cobros(11, 1)).sorted(),
            primeras.sorted()
        )

        avanzar(15_000)
        avanzar(15_000)

        assertEquals(3, consultasT06.size)
        assertEquals(3, consultasT07.size)
        assertEquals(primeras, registro.lineas)
    }

    @Test
    fun `Cobros · T06 trae una solicitud nueva y deja de traer otra`() = runTest {
        t06Responde({ t06(jsonA) }, { t06(jsonB) }, { t06() })
        val repositorio = repositorioAlDia()
        assertEquals(listOf(solA), repositorio.estado.value.solicitudes)
        assertEquals(
            listOf(solicitudes("consulta", 1), agregada("consulta", solA)),
            registro.lineas
        )

        avanzar(15_000)
        assertEquals(listOf(solB), repositorio.estado.value.solicitudes)
        val segundas = registro.lineas.drop(2)
        assertEquals(
            listOf(
                solicitudes("consulta", 1),
                agregada("consulta", solB),
                quitada("consulta", solA)
            ).sorted(),
            segundas.sorted()
        )
        assertEquals(
            listOf(solicitudes("consulta", 1), agregada("consulta", solB)),
            segundas - quitada("consulta", solA)
        )

        avanzar(15_000)
        assertEquals(emptyList<SolicitudDeCobro>(), repositorio.estado.value.solicitudes)
        assertEquals(
            listOf(solicitudes("consulta", 0), quitada("consulta", solB)).sorted(),
            registro.lineas.drop(5).sorted()
        )
    }

    @Test
    fun `Cobros · T06 en otro orden no cambia el estado ni anota nada`() = runTest {
        t06Responde({ t06(jsonA, jsonB) }, { t06(jsonB, jsonA) })
        val repositorio = repositorioAlDia()
        assertEquals(listOf(solA, solB), repositorio.estado.value.solicitudes)
        val primeras = registro.lineas.toList()

        avanzar(15_000)

        assertEquals(listOf(0L, 15_000L), consultasT06)
        assertEquals(listOf(solA, solB), repositorio.estado.value.solicitudes)
        assertEquals(primeras, registro.lineas)
    }

    @Test
    fun `WS-c3 · la T06 que sigue a un evento no reordena las solicitudes`() = runTest {
        t06Responde({ t06(jsonA) }, { t06(jsonB, jsonA) })
        val repositorio = repositorioAlDia()
        avanzar(2_000)
        val antes = registro.lineas.size

        repositorio.alLlegar(EventoDeTabbie.SolicitudPedida(solB))
        assertEquals(listOf(solA, solB), repositorio.estado.value.solicitudes)
        runCurrent()

        assertEquals(listOf(0L, 2_000L), consultasT06)
        assertEquals(listOf(solA, solB), repositorio.estado.value.solicitudes)
        assertEquals(listOf(agregada("evento", solB)), registro.lineas.drop(antes))
    }

    @Test
    fun `Cobros · T06 en otro orden y con cambios deja lo visto en su lugar y lo nuevo al final`() =
        runTest {
            val solC = solicitud("sol-c", mesa = 3, sesion = 13)
            val jsonC = DatosDePrueba.solicitud("sol-c", numeroDeMesa = 3, sesionId = 13)
            t06Responde({ t06(jsonA, jsonB) }, { t06(jsonC, jsonB) })
            val repositorio = repositorioAlDia()
            assertEquals(listOf(solA, solB), repositorio.estado.value.solicitudes)
            val antes = registro.lineas.size

            avanzar(15_000)

            assertEquals(listOf(solB, solC), repositorio.estado.value.solicitudes)
            // Entre la agregada y la quitada no hay un orden fijado.
            assertEquals(
                listOf(
                    solicitudes("consulta", 2),
                    agregada("consulta", solC),
                    quitada("consulta", solA)
                ).sorted(),
                registro.lineas.drop(antes).sorted()
            )
        }

    @Test
    fun `Cobros · una solicitud que cambia de monto se actualiza en su lugar`() = runTest {
        val solAConOtroMonto = SolicitudDeCobro(
            id = "sol-a",
            mesa = 1,
            sesionDeMesaId = 11,
            userId = "101",
            monto = BigDecimal("1800"),
            montoSinPropina = BigDecimal("1400"),
            metodo = "Cash",
            nombre = DatosDePrueba.nombreDeComensal(1)
        )
        val jsonAConOtroMonto = DatosDePrueba.solicitud("sol-a", 1, 11, amount = "1800")
        t06Responde({ t06(jsonA, jsonB) }, { t06(jsonB, jsonAConOtroMonto) })
        val repositorio = repositorioAlDia()
        assertEquals(listOf(solA, solB), repositorio.estado.value.solicitudes)
        val antes = registro.lineas.size

        avanzar(15_000)

        assertEquals(listOf(solAConOtroMonto, solB), repositorio.estado.value.solicitudes)
        assertEquals(listOf(solicitudes("consulta", 2)), registro.lineas.drop(antes))
    }

    @Test
    fun `WS-c3 · una solicitud que llega por evento entra en el momento y saca T06`() = runTest {
        t06Responde({ t06() }, { t06(jsonA) })
        val repositorio = repositorioAlDia()
        avanzar(2_000)
        assertEquals(emptyList<SolicitudDeCobro>(), repositorio.estado.value.solicitudes)

        repositorio.alLlegar(EventoDeTabbie.SolicitudPedida(solA))
        assertEquals(listOf(solA), repositorio.estado.value.solicitudes)
        runCurrent()

        assertEquals(listOf(0L, 2_000L), consultasT06)
        assertEquals(listOf(solA), repositorio.estado.value.solicitudes)
        assertEquals(
            listOf(solicitudes("consulta", 0), agregada("evento", solA)),
            registro.lineas
        )
        avanzar(14_999)
        assertEquals(2, consultasT06.size)
        avanzar(1)
        assertEquals(listOf(0L, 2_000L, 17_000L), consultasT06)
    }

    @Test
    fun `WS-c3 · una solicitud que ya estaba no se duplica al llegar su evento`() = runTest {
        t06Responde({ t06(jsonA) })
        val repositorio = repositorioAlDia()
        avanzar(2_000)

        repositorio.alLlegar(EventoDeTabbie.SolicitudPedida(solA))
        runCurrent()

        assertEquals(listOf(solA), repositorio.estado.value.solicitudes)
        assertEquals(listOf(0L, 2_000L), consultasT06)
        assertEquals(
            listOf(solicitudes("consulta", 1), agregada("consulta", solA)),
            registro.lineas
        )
    }

    @Test
    fun `WS-c3 · una solicitud quitada por evento sale en el momento y saca T06`() = runTest {
        t06Responde({ t06(jsonA, jsonB) }, { t06(jsonB) })
        val repositorio = repositorioAlDia()
        avanzar(2_000)
        assertEquals(setOf("sol-a", "sol-b"), repositorio.idsDeSolicitudes())
        val antes = registro.lineas.size

        repositorio.alLlegar(EventoDeTabbie.SolicitudQuitada("sol-a"))
        assertEquals(listOf(solB), repositorio.estado.value.solicitudes)
        runCurrent()

        assertEquals(listOf(0L, 2_000L), consultasT06)
        assertEquals(listOf(solB), repositorio.estado.value.solicitudes)
        assertEquals(listOf(quitada("evento", solA)), registro.lineas.drop(antes))
    }

    @Test
    fun `WS-c3 · una T06 anterior al evento no quita la solicitud que agregó`() = runTest {
        t06Responde(
            { t06() },
            {
                delay(2_000)
                t06()
            },
            {
                delay(300)
                t06(jsonA)
            }
        )
        val repositorio = repositorioAlDia()
        // A los 15000 ms sale la periódica, que tarda 2 s y trae lo de antes del evento.
        avanzar(15_500)
        assertEquals(listOf(0L, 15_000L), consultasT06)

        repositorio.alLlegar(EventoDeTabbie.SolicitudPedida(solA))
        runCurrent()
        assertEquals(listOf(0L, 15_000L, 15_500L), consultasT06)

        avanzar(300)
        assertEquals(listOf(solA), repositorio.estado.value.solicitudes)
        avanzar(2_000)
        assertEquals(listOf(solA), repositorio.estado.value.solicitudes)
        assertEquals(
            listOf(solicitudes("consulta", 0), agregada("evento", solA)),
            registro.lineas
        )
    }

    @Test
    fun `WS-c3 · una T06 anterior al evento no repone la solicitud que quitó`() = runTest {
        t06Responde(
            { t06(jsonA) },
            {
                delay(2_000)
                t06(jsonA)
            },
            {
                delay(300)
                t06()
            }
        )
        val repositorio = repositorioAlDia()
        avanzar(15_500)
        assertEquals(listOf(solA), repositorio.estado.value.solicitudes)

        repositorio.alLlegar(EventoDeTabbie.SolicitudQuitada("sol-a"))
        runCurrent()
        assertEquals(listOf(0L, 15_000L, 15_500L), consultasT06)

        avanzar(300)
        assertEquals(emptyList<SolicitudDeCobro>(), repositorio.estado.value.solicitudes)
        avanzar(2_000)
        assertEquals(emptyList<SolicitudDeCobro>(), repositorio.estado.value.solicitudes)
        assertEquals(
            listOf(
                solicitudes("consulta", 1),
                agregada("consulta", solA),
                quitada("evento", solA)
            ),
            registro.lineas
        )
    }

    @Test
    fun `WS-c3 · una T06 que pidió otro evento no quita la solicitud que llegó después`() =
        runTest {
            t06Responde(
                { t06() },
                {
                    delay(2_000)
                    t06(jsonA)
                },
                {
                    delay(1_000)
                    t06(jsonA, jsonB)
                }
            )
            val repositorio = repositorioAlDia()
            avanzar(1_000)
            repositorio.alLlegar(EventoDeTabbie.SolicitudPedida(solA))
            avanzar(500)
            repositorio.alLlegar(EventoDeTabbie.SolicitudPedida(solB))
            runCurrent()
            assertEquals(setOf("sol-a", "sol-b"), repositorio.idsDeSolicitudes())
            assertEquals(listOf(0L, 1_000L), consultasT06)

            // A los 3000 ms termina la del primer evento, que todavía no veía la segunda.
            avanzar(1_500)
            assertEquals(listOf(0L, 1_000L, 3_000L), consultasT06)
            assertEquals(setOf("sol-a", "sol-b"), repositorio.idsDeSolicitudes())

            avanzar(1_000)
            assertEquals(setOf("sol-a", "sol-b"), repositorio.idsDeSolicitudes())
            assertEquals(
                listOf(
                    solicitudes("consulta", 0),
                    agregada("evento", solA),
                    agregada("evento", solB)
                ),
                registro.lineas
            )
        }

    @Test
    fun `WS-c3 · una T06 que pidió otro evento no repone la solicitud quitada después`() = runTest {
        t06Responde(
            { t06(jsonA) },
            {
                delay(2_000)
                t06(jsonA, jsonB)
            },
            {
                delay(1_000)
                t06(jsonB)
            }
        )
        val repositorio = repositorioAlDia()
        avanzar(1_000)
        repositorio.alLlegar(EventoDeTabbie.SolicitudPedida(solB))
        avanzar(500)
        repositorio.alLlegar(EventoDeTabbie.SolicitudQuitada("sol-a"))
        runCurrent()
        assertEquals(listOf(0L, 1_000L), consultasT06)

        avanzar(1_500)
        assertEquals(listOf(0L, 1_000L, 3_000L), consultasT06)
        assertEquals(listOf(solB), repositorio.estado.value.solicitudes)

        avanzar(1_000)
        assertEquals(listOf(solB), repositorio.estado.value.solicitudes)
        assertEquals(
            listOf(
                solicitudes("consulta", 1),
                agregada("consulta", solA),
                agregada("evento", solB),
                quitada("evento", solA)
            ),
            registro.lineas
        )
    }

    @Test
    fun `WS-c3 · una solicitud ilegible no cambia el estado, se anota y saca T06`() = runTest {
        t06Responde(
            { t06(jsonA) },
            {
                delay(1_000)
                t06(jsonA, jsonB)
            }
        )
        val repositorio = repositorioAlDia()
        avanzar(2_000)
        val antes = registro.lineas.size

        repositorio.alLlegar(EventoDeTabbie.SolicitudIlegible)
        runCurrent()
        assertEquals(listOf(solA), repositorio.estado.value.solicitudes)
        assertEquals(listOf(0L, 2_000L), consultasT06)

        avanzar(1_000)
        assertEquals(setOf("sol-a", "sol-b"), repositorio.idsDeSolicitudes())
        assertEquals(
            listOf(
                "$hora evento de solicitud ilegible origen=evento",
                solicitudes("evento", 2),
                agregada("evento", solB)
            ),
            registro.lineas.drop(antes)
        )
    }

    /** [lineas] son las de la primera lista, A y B: primero la consulta y después las agregadas. */
    private fun comprobarPrimeraLista(origen: String, lineas: List<String>) {
        assertEquals(solicitudes(origen, 2), lineas.firstOrNull())
        // Entre las agregadas no hay un orden fijado.
        assertEquals(
            listOf(agregada(origen, solA), agregada(origen, solB)),
            lineas.drop(1).sorted()
        )
    }

    @Test
    fun `WS-c3 · sin datos todavía, un evento no deja una lista parcial`() = runTest {
        t06Responde({ sinRed() }, { sinRed() }, { t06(jsonA, jsonB) })
        val repositorio = repositorioAlDia()
        avanzar(2_000)

        repositorio.alLlegar(EventoDeTabbie.SolicitudPedida(solA))
        assertNull(repositorio.estado.value.solicitudes)
        runCurrent()

        assertNull(repositorio.estado.value.solicitudes)
        assertEquals(listOf(0L, 2_000L), consultasT06)
        assertEquals(
            listOf("consulta", "evento").map {
                "$hora consulta de solicitudes fallida origen=$it motivo=sin-conexion"
            },
            registro.lineas
        )

        avanzar(15_000)
        assertEquals(listOf(0L, 2_000L, 17_000L), consultasT06)
        assertEquals(listOf(solA, solB), repositorio.estado.value.solicitudes)
        comprobarPrimeraLista("consulta", registro.lineas.drop(2))
    }

    @Test
    fun `WS-c3 · sin datos todavía, la T06 que saca el evento trae la lista entera`() = runTest {
        t06Responde({ sinRed() }, { t06(jsonA, jsonB) })
        val repositorio = repositorioAlDia()
        avanzar(2_000)
        val antes = registro.lineas.size

        repositorio.alLlegar(EventoDeTabbie.SolicitudPedida(solA))
        runCurrent()

        assertEquals(listOf(0L, 2_000L), consultasT06)
        assertEquals(listOf(solA, solB), repositorio.estado.value.solicitudes)
        comprobarPrimeraLista("evento", registro.lineas.drop(antes))
    }

    @Test
    fun `WS-c3 · un evento durante la primera T06 la corta y la siguiente trae la lista entera`() =
        runTest {
            t06Responde(
                {
                    // Si no la cortan, a los 2000 ms deja la lista solo con B.
                    delay(2_000)
                    t06(jsonB)
                },
                {
                    delay(300)
                    t06(jsonA, jsonB)
                }
            )
            val repositorio = repositorioAlDia()
            avanzar(1_000)

            repositorio.alLlegar(EventoDeTabbie.SolicitudPedida(solA))
            assertNull(repositorio.estado.value.solicitudes)
            runCurrent()
            assertEquals(listOf(0L, 1_000L), consultasT06)
            assertNull(repositorio.estado.value.solicitudes)

            avanzar(300)
            assertEquals(listOf(solA, solB), repositorio.estado.value.solicitudes)
            val lineas = registro.lineas.toList()
            comprobarPrimeraLista("evento", lineas)

            avanzar(700)
            assertEquals(listOf(solA, solB), repositorio.estado.value.solicitudes)
            assertEquals(lineas, registro.lineas)
            assertEquals(listOf(0L, 1_000L), consultasT06)
        }

    @Test
    fun `Cobros · los eventos de pedidos no sacan T06 ni se anotan`() = runTest {
        t06Responde({ t06() })
        val repositorio = repositorioAlDia()
        avanzar(1_000)

        repositorio.alLlegar(EventoDeTabbie.PedidoConfirmado(601, 1, 11))
        repositorio.alLlegar(EventoDeTabbie.PedidoIlegible)
        runCurrent()
        assertEquals(listOf(0L), consultasT06)
        assertEquals(listOf(solicitudes("consulta", 0)), registro.lineas)

        // Control positivo: uno de solicitud, en el mismo momento, sí la saca.
        repositorio.alLlegar(EventoDeTabbie.SolicitudIlegible)
        runCurrent()
        assertEquals(listOf(0L, 1_000L), consultasT06)
    }

    @Test
    fun `Cobros · de T06 se descartan las solicitudes incompletas y quedan las demás`() = runTest {
        val completa = Json.parseToJsonElement(jsonA).jsonObject
        val incompletas = listOf("id", "tableNumber", "tableSessionId", "amount", "method")
            .map { JsonObject(completa - it) }
        t06Responde({ JsonArray(incompletas + completa) })

        val repositorio = repositorioAlDia()

        assertEquals(listOf(solA), repositorio.estado.value.solicitudes)
        assertEquals(
            listOf(
                "${solicitudes("consulta", 1)} ilegibles=5",
                agregada("consulta", solA)
            ),
            registro.lineas
        )
    }

    @Test
    fun `Cobros · T06 lee el userId y los montos como número o como texto`() = runTest {
        val sinUsuarioNiPropina =
            JsonObject(Json.parseToJsonElement(jsonB).jsonObject - "userId" - "noTipAmount")
        t06Responde({
            t06(
                DatosDePrueba.solicitud("con-numeros", 1, 11, userId = "7", amount = "1500.5"),
                DatosDePrueba.solicitud(
                    "con-textos",
                    1,
                    11,
                    userId = "\"guest\"",
                    amount = "\"1500.50\"",
                    noTipAmount = "\"1400.00\""
                ),
                sinUsuarioNiPropina.toString()
            )
        })

        val leidas = repositorioAlDia().estado.value.solicitudes.orEmpty()

        assertEquals(listOf("con-numeros", "con-textos", "sol-b"), leidas.map { it.id })
        assertEquals(listOf("7", "guest", null), leidas.map { it.userId })
        listOf("1500.5", "1500.5", "1500").zip(leidas).forEach { (monto, solicitud) ->
            assertEquals(solicitud.id, 0, BigDecimal(monto).compareTo(solicitud.monto))
        }
        listOf("1400", "1400").zip(leidas).forEach { (monto, solicitud) ->
            val leido = checkNotNull(solicitud.montoSinPropina) { "Sin monto: ${solicitud.id}" }
            assertEquals(solicitud.id, 0, BigDecimal(monto).compareTo(leido))
        }
        assertNull(leidas.last().montoSinPropina)
    }

    @Test
    fun `Cobros · si falla T06 conserva lo último, y se recupera en la siguiente`() = runTest {
        t06Responde(
            { sinRed() },
            { t06(jsonA) },
            { errorHttp() },
            { t06(jsonA, jsonB) }
        )
        val repositorio = repositorioAlDia()
        val fallida = "$hora consulta de solicitudes fallida origen=consulta motivo"
        assertEquals(EstadoDeCobros(), repositorio.estado.value)
        assertEquals(listOf("$fallida=sin-conexion"), registro.lineas)

        avanzar(14_999)
        assertEquals(1, consultasT06.size)
        avanzar(1)
        assertEquals(listOf(solA), repositorio.estado.value.solicitudes)

        avanzar(15_000)
        assertEquals(listOf(solA), repositorio.estado.value.solicitudes)
        assertEquals("$fallida=respuesta-http codigo=500", registro.lineas.last())

        avanzar(15_000)
        assertEquals(setOf("sol-a", "sol-b"), repositorio.idsDeSolicitudes())
    }

    @Test
    fun `Cobros · T06 tiene un tope de 4 s, falla a los 4000 ms y a los 3999 responde`() = runTest {
        t06Responde(
            {
                delay(4_000)
                t06(jsonA)
            },
            {
                delay(3_999)
                t06(jsonA)
            }
        )
        val repositorio = repositorioAlDia()

        avanzar(4_000)
        assertNull(repositorio.estado.value.solicitudes)
        assertEquals(
            listOf("$hora consulta de solicitudes fallida origen=consulta motivo=sin-respuesta"),
            registro.lineas
        )

        avanzar(14_999)
        assertEquals(listOf(0L, 15_000L), consultasT06)
        assertEquals(listOf(solA), repositorio.estado.value.solicitudes)
    }

    @Test
    fun `Cobros · T07 tiene un tope de 4 s por mesa, y la siguiente sale igual`() = runTest {
        t06Responde({ t06() })
        t07Responde {
            delay(if (it == 11) 4_000 else 3_999)
            listOf(cobroDeRed(it))
        }
        mesas.value = dosMesas
        val repositorio = repositorioAlDia()

        avanzar(4_000)
        assertEquals(listOf(11 to 0L, 12 to 4_000L), consultasT07)
        assertEquals(
            "$hora consulta de cobros fallida origen=consulta sesion=11 motivo=sin-respuesta",
            registro.lineas.last()
        )

        avanzar(3_999)
        assertEquals(mapOf(12 to listOf(cobro(12))), repositorio.estado.value.cobros)
    }

    @Test
    fun `Cobros · si falla T07 de una mesa conserva lo suyo y siguen las demás`() = runTest {
        var ronda = 1
        t06Responde({ t06() })
        t07Responde {
            if (it == 11 && ronda == 2) sinRed()
            List(ronda) { numero -> cobroDeRed(numero) }
        }
        mesas.value = dosMesas
        val repositorio = repositorioAlDia()
        assertEquals(
            mapOf(11 to listOf(cobro(0)), 12 to listOf(cobro(0))),
            repositorio.estado.value.cobros
        )
        val antes = registro.lineas.size

        ronda = 2
        avanzar(15_000)

        assertEquals(
            mapOf(11 to listOf(cobro(0)), 12 to listOf(cobro(0), cobro(1))),
            repositorio.estado.value.cobros
        )
        assertEquals(
            listOf(
                "$hora consulta de cobros fallida origen=consulta sesion=11 motivo=sin-conexion",
                cobros(12, 2)
            ),
            registro.lineas.drop(antes)
        )
    }

    @Test
    fun `Cobros · los cobros de una mesa que se fue salen en la siguiente ronda de T07`() =
        runTest {
            t06Responde({ t06() })
            t07Responde { listOf(cobroDeRed(it)) }
            mesas.value = dosMesas
            val repositorio = repositorioAlDia()
            assertEquals(setOf(11, 12), repositorio.estado.value.cobros.keys)

            avanzar(5_000)
            mesas.value = EstadoSalon.ConMesas(listOf(MesaActiva(2, 12), MesaActiva(3, 13)))
            avanzar(10_000)

            assertEquals(
                mapOf(12 to listOf(cobro(12)), 13 to listOf(cobro(13))),
                repositorio.estado.value.cobros
            )
            assertEquals(
                listOf(11 to 0L, 12 to 0L, 12 to 15_000L, 13 to 15_000L),
                consultasT07
            )

            mesas.value = EstadoSalon.SinMesas
            avanzar(15_000)
            assertEquals(emptyMap<Int, List<Cobro>>(), repositorio.estado.value.cobros)
        }

    @Test
    fun `Cobros · vaciar deja el estado del principio y olvida lo visto`() = runTest {
        t06Responde({ t06(jsonA) })
        t07Responde { listOf(cobroDeRed(1)) }
        mesas.value = EstadoSalon.ConMesas(listOf(MesaActiva(1, 11)))
        val repositorio = repositorioAlDia()
        val primeras = registro.lineas.toList()
        assertEquals(
            EstadoDeCobros(listOf(solA), mapOf(11 to listOf(cobro(1)))),
            repositorio.estado.value
        )

        repositorio.vaciar()
        assertEquals(EstadoDeCobros(), repositorio.estado.value)

        // Lo mismo, visto otra vez, se anota como la primera.
        avanzar(15_000)
        assertEquals(
            EstadoDeCobros(listOf(solA), mapOf(11 to listOf(cobro(1)))),
            repositorio.estado.value
        )
        assertEquals(primeras.sorted(), registro.lineas.drop(primeras.size).sorted())
    }

    // ---------- reconectar() (TK-06) ----------

    private fun cobrosCon(origen: String, sesion: Int, cantidad: Int) =
        "$hora cobros actualizados origen=$origen sesion=$sesion cantidad=$cantidad"

    private fun lineasDeCobros(desde: Int) =
        registro.lineas.drop(desde).filter { it.contains(" cobros actualizados ") }

    @Test
    fun `WS-c7 · reconectar corta la T06 colgada y saca otra, anotada siempre con reconexion`() =
        runTest {
            val cortadas = mutableListOf<Long>()
            t06Responde(
                { t06(jsonA) },
                {
                    // Si no la cortan, a los 18000 ms trae también la B.
                    try {
                        delay(3_000)
                    } catch (e: CancellationException) {
                        cortadas += currentTime
                        throw e
                    }
                    t06(jsonA, jsonB)
                },
                { t06(jsonA) }
            )
            val repositorio = repositorioAlDia()
            avanzar(16_000)
            assertEquals(listOf(0L, 15_000L), consultasT06)
            val antes = registro.lineas.size

            repositorio.reconectar()
            runCurrent()

            assertEquals(listOf(16_000L), cortadas)
            assertEquals(listOf(0L, 15_000L, 16_000L), consultasT06)
            // Trae lo mismo que había, y se anota igual.
            assertEquals(listOf(solicitudes("reconexion", 1)), registro.lineas.drop(antes))
            assertEquals(listOf(solA), repositorio.estado.value.solicitudes)

            // Pasó la hora en que habría respondido la colgada: no trajo la B ni anotó nada.
            avanzar(3_000)
            assertEquals(listOf(solA), repositorio.estado.value.solicitudes)
            assertEquals(listOf(solicitudes("reconexion", 1)), registro.lineas.drop(antes))
        }

    @Test
    fun `WS-c7 · reconectar corta la ronda de T07 colgada y anota cada mesa con reconexion`() =
        runTest {
            val cortadas = mutableListOf<Pair<Int, Long>>()
            t06Responde({ t06() })
            t07Responde { sesion ->
                // La tercera T07, la de la mesa 1 en la segunda ronda, se cuelga.
                if (consultasT07.size == 3) {
                    try {
                        delay(3_000)
                    } catch (e: CancellationException) {
                        cortadas += sesion to currentTime
                        throw e
                    }
                    listOf(cobroDeRed(1), cobroDeRed(2))
                } else {
                    listOf(cobroDeRed(1))
                }
            }
            mesas.value = dosMesas
            val repositorio = repositorioAlDia()
            avanzar(16_000)
            assertEquals(listOf(11 to 0L, 12 to 0L, 11 to 15_000L), consultasT07)
            val antes = registro.lineas.size

            repositorio.reconectar()
            runCurrent()

            assertEquals(listOf(11 to 16_000L), cortadas)
            assertEquals(
                listOf(11 to 0L, 12 to 0L, 11 to 15_000L, 11 to 16_000L, 12 to 16_000L),
                consultasT07
            )
            val conLaReconexion =
                listOf(cobrosCon("reconexion", 11, 1), cobrosCon("reconexion", 12, 1))
            assertEquals(conLaReconexion, lineasDeCobros(antes))
            val unoPorMesa = mapOf(11 to listOf(cobro(1)), 12 to listOf(cobro(1)))
            assertEquals(unoPorMesa, repositorio.estado.value.cobros)

            // Pasó la hora en que habría respondido la colgada: no trajo el segundo cobro.
            avanzar(3_000)
            assertEquals(unoPorMesa, repositorio.estado.value.cobros)
            assertEquals(conLaReconexion, lineasDeCobros(antes))
        }

    @Test
    fun `WS-c7 · reconectar sin mesas anota los cobros con cantidad 0 y origen reconexion`() =
        runTest {
            t06Responde({ t06() })
            t07Responde { emptyList() }
            mesas.value = EstadoSalon.SinMesas
            val repositorio = repositorioAlDia()
            avanzar(2_000)
            val antes = registro.lineas.size

            repositorio.reconectar()
            runCurrent()

            assertEquals(emptyList<Pair<Int, Long>>(), consultasT07)
            assertEquals(
                listOf(
                    solicitudes("reconexion", 0),
                    "$hora cobros actualizados origen=reconexion cantidad=0"
                ).sorted(),
                registro.lineas.drop(antes).sorted()
            )
        }

    @Test
    fun `WS-c7 · reconectar antes de la primera ronda de T07 la saca con origen reconexion`() =
        runTest {
            t06Responde({ t06() })
            t07Responde { listOf(cobroDeRed(1)) }
            val repositorio = repositorioAlDia()
            avanzar(2_000)

            repositorio.reconectar()
            runCurrent()
            assertEquals(listOf(0L, 2_000L), consultasT06)
            assertEquals(emptyList<Pair<Int, Long>>(), consultasT07)

            avanzar(1_000)
            mesas.value = dosMesas
            runCurrent()

            assertEquals(listOf(11 to 3_000L, 12 to 3_000L), consultasT07)
            assertEquals(
                listOf(cobrosCon("reconexion", 11, 1), cobrosCon("reconexion", 12, 1)),
                lineasDeCobros(0)
            )
        }

    @Test
    fun `Cobros · después de reconectar, T06 y T07 vuelven a los 15000 ms y no a los 14999`() =
        runTest {
            t06Responde({ t06() })
            t07Responde { emptyList() }
            mesas.value = EstadoSalon.ConMesas(listOf(MesaActiva(1, 11)))
            val repositorio = repositorioAlDia()
            avanzar(2_000)

            repositorio.reconectar()
            runCurrent()
            assertEquals(listOf(0L, 2_000L), consultasT06)
            assertEquals(listOf(11 to 0L, 11 to 2_000L), consultasT07)

            // Sin la reconexión, habrían vuelto a los 15000 ms.
            avanzar(14_999)
            assertEquals(listOf(0L, 2_000L), consultasT06)
            assertEquals(listOf(11 to 0L, 11 to 2_000L), consultasT07)

            avanzar(1)
            assertEquals(listOf(0L, 2_000L, 17_000L), consultasT06)
            assertEquals(listOf(11 to 0L, 11 to 2_000L, 11 to 17_000L), consultasT07)
        }
}
