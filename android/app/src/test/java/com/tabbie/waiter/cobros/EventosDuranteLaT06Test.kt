// Change tk-15-confirmar-o-eliminar (TK-15) · Los eventos que llegan mientras está en curso la T06
// de la revisión previa de "Confirmar pago" o la de la actualización que cierra una acción
// (design D2 y D6, DP-206, DP-211; revisión adversarial del PR #36, hallazgos 1 y 2). Corre sobre
// Robolectric solo para resolver el texto de cada aviso con los recursos de la app.
//
// En RepositorioDeCobros (ApiTabbie en MockK y el tiempo virtual de runTest, como
// RevisarSolicitudesTest), con un evento durante la T06 la respuesta no se aplica al estado
// (DP-110), y lo que devuelve cada consulta es:
// - actualizarSolicitudes(): lo que trajo la T06, más lo que agregó un SolicitudPedida, sin lo que
//   quitó un SolicitudQuitada (las de la T06 primero, sin repetir id);
// - revisarSolicitudes(): lo que trajo la T06, sin lo que quitó un SolicitudQuitada; un evento que
//   quita otra solicitud no saca la de la acción (control).
//
// Con la pila real (PilaDeCobros, MockWebServer y tiempo virtual), scenarios:
// - HU-07.h1 (el AND del evento de otra solicitud durante la T06 de la actualización): al
//   confirmar, con el T12 cortado pero registrado, y al eliminar, con el T13 con 500 pero borrado,
//   el aviso al pie es el de P-10b, sin aviso de error en la solicitud y con una sola petición
//   de la acción.
// - HU-07.h2 (el evento que quita esa misma solicitud durante la T06 de la revisión, que todavía la
//   trae): ningún T12, aviso al pie de P-11 y motivo=ya-no-esta; y el control, con el evento que
//   quita otra solicitud: sale un solo T12 después de la T06.
package com.tabbie.waiter.cobros

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.cobros.ReplicaDeCobros.Companion.t12
import com.tabbie.waiter.cobros.ReplicaDeCobros.Companion.t13
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.gonzalo
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.ines
import com.tabbie.waiter.cobros.TextosDePagos.CONFIRMAR_FALLO_SIGUE
import com.tabbie.waiter.cobros.TextosDePagos.ELIMINAR_FALLO
import com.tabbie.waiter.cobros.TextosDePagos.confirmado
import com.tabbie.waiter.cobros.TextosDePagos.resuelto
import com.tabbie.waiter.cobros.TextosDePagos.yaNoEstaRevisa
import com.tabbie.waiter.cobros.TextosDePagos.yaNoEstaSinConfirmar
import com.tabbie.waiter.comun.acciones.ClaveDeAccion
import com.tabbie.waiter.comun.acciones.EstadoDeAccion
import com.tabbie.waiter.comun.acciones.ReglasDeAcciones
import com.tabbie.waiter.comun.eventos.EventoDeTabbie
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.PETICION_T05
import com.tabbie.waiter.comun.red.PETICION_T06
import com.tabbie.waiter.comun.ui.componentes.TipoDeAviso
import com.tabbie.waiter.sesion.SesionEnMemoria
import io.mockk.coEvery
import io.mockk.mockk
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalCoroutinesApi::class)
class EventosDuranteLaT06Test {
    private val pila = PilaDeCobros()
    private val replica get() = pila.replica

    /** Para las pruebas del repositorio solo: ApiTabbie en MockK, sin la pila. */
    private val api = mockk<ApiTabbie>()
    private val sesionDelRepositorio = SesionEnMemoria()
    private val registroDelRepositorio = RegistroEnLista()

    /** El instante virtual, en ms, en que salió cada T06 de la API en MockK. */
    private val consultasT06 = mutableListOf<Long>()

    @Before
    fun arrancar() {
        pila.arrancar()
        replica.ocuparMesa(1, 101)
        sesionDelRepositorio.guardar(DatosDePrueba.sesion())
    }

    @After
    fun detener() {
        pila.detener()
    }

    // ---------- Cómo se prueba el repositorio (como RevisarSolicitudesTest) ----------

    private fun t06(vararg solicitudes: SolicitudDeLaReplica): JsonArray = Json.parseToJsonElement(
        solicitudes.joinToString(",", "[", "]") { it.json() }
    ).jsonArray

    /** T06 responde [respuestas] en orden; la última se repite. */
    private fun TestScope.t06Responde(vararg respuestas: suspend () -> JsonArray) {
        coEvery { api.solicitudes() } coAnswers {
            val respuesta = respuestas[minOf(consultasT06.size, respuestas.lastIndex)]
            consultasT06 += currentTime
            respuesta()
        }
    }

    private fun repositorio() = RepositorioDeCobros(
        api,
        sesionDelRepositorio,
        registroDelRepositorio.registro,
        contextoDelTope = EmptyCoroutineContext
    )

    /**
     * El estado queda con [antes] (la primera T06); después [consulta] sale con una T06 que tarda
     * 2 s y trae [trae], y a los 1000 ms, con esa T06 en curso, llega [evento]. Devuelve el
     * repositorio y lo que devolvió la consulta.
     */
    private suspend fun TestScope.conEventoDuranteLaT06(
        antes: List<SolicitudDeLaReplica>,
        trae: List<SolicitudDeLaReplica>,
        evento: EventoDeTabbie,
        consulta: suspend (RepositorioDeCobros) -> ResultadoDeSolicitudes
    ): Pair<RepositorioDeCobros, ResultadoDeSolicitudes?> {
        t06Responde(
            { t06(*antes.toTypedArray()) },
            {
                // Salió antes del evento.
                delay(2_000)
                t06(*trae.toTypedArray())
            }
        )
        val repositorio = repositorio()
        repositorio.actualizarSolicitudes()
        assertEquals(antes.map { it.leida() }, repositorio.estado.value.solicitudes)

        var resultado: ResultadoDeSolicitudes? = null
        launch { resultado = consulta(repositorio) }
        advanceTimeBy(1_000)
        runCurrent()
        // La segunda T06 salió a los 0 ms y sigue en curso.
        assertEquals(listOf(0L, 0L), consultasT06)
        assertNull(resultado)

        repositorio.alLlegar(evento)
        advanceUntilIdle()
        return repositorio to resultado
    }

    // ---------- Repositorio · actualizarSolicitudes ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h1 · actualizar · la T06 ya no trae la solicitud y un evento agrega otra, devuelve solo la del evento`() =
        runTest {
            val (repositorio, resultado) = conEventoDuranteLaT06(
                antes = listOf(gonzalo),
                trae = emptyList(),
                evento = EventoDeTabbie.SolicitudPedida(ines.leida())
            ) { it.actualizarSolicitudes() }

            // Lo que trajo la T06 (sin Gonzalo) más lo que agregó el evento.
            assertEquals(ResultadoDeSolicitudes.Solicitudes(listOf(ines.leida())), resultado)
            // El estado no lo pisa la T06 vieja (DP-110): sigue con Gonzalo y con Inés.
            assertEquals(
                listOf(gonzalo.leida(), ines.leida()),
                repositorio.estado.value.solicitudes
            )
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h1 · actualizar · la T06 todavía trae la solicitud y un evento la quita, devuelve sin ella`() =
        runTest {
            // La T06 trae, además, a Inés, que el estado no tenía: lo que devuelve sale de la T06,
            // no del estado.
            val (repositorio, resultado) = conEventoDuranteLaT06(
                antes = listOf(gonzalo),
                trae = listOf(gonzalo, ines),
                evento = EventoDeTabbie.SolicitudQuitada(gonzalo.id)
            ) { it.actualizarSolicitudes() }

            assertEquals(ResultadoDeSolicitudes.Solicitudes(listOf(ines.leida())), resultado)
            // El estado no lo pisa la T06 vieja: sin Gonzalo, que quitó el evento, y sin Inés, que
            // solo trajo esa T06.
            assertEquals(emptyList<SolicitudDeCobro>(), repositorio.estado.value.solicitudes)
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h1 · actualizar · borde · la que trae la T06 y agrega el evento sale una sola vez, en el orden de la T06`() =
        runTest {
            val (_, resultado) = conEventoDuranteLaT06(
                antes = listOf(gonzalo),
                trae = listOf(ines, gonzalo),
                evento = EventoDeTabbie.SolicitudPedida(ines.leida())
            ) { it.actualizarSolicitudes() }

            assertEquals(
                ResultadoDeSolicitudes.Solicitudes(listOf(ines.leida(), gonzalo.leida())),
                resultado
            )
        }

    // ---------- Repositorio · revisarSolicitudes ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h2 · revisar · la T06 todavía trae la solicitud y un evento la quita, devuelve sin ella`() =
        runTest {
            val (repositorio, resultado) = conEventoDuranteLaT06(
                antes = listOf(gonzalo),
                trae = listOf(gonzalo, ines),
                evento = EventoDeTabbie.SolicitudQuitada(gonzalo.id)
            ) { it.revisarSolicitudes() }

            // Lo que trajo la T06, sin la que quitó el evento (ni el estado, que no tiene a Inés).
            assertEquals(ResultadoDeSolicitudes.Solicitudes(listOf(ines.leida())), resultado)
            assertEquals(emptyList<SolicitudDeCobro>(), repositorio.estado.value.solicitudes)
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h2 · revisar · control · un evento que quita otra solicitud no saca la que trae la T06`() =
        runTest {
            val (repositorio, resultado) = conEventoDuranteLaT06(
                antes = listOf(gonzalo, ines),
                trae = listOf(gonzalo, ines),
                evento = EventoDeTabbie.SolicitudQuitada(ines.id)
            ) { it.revisarSolicitudes() }

            assertEquals(ResultadoDeSolicitudes.Solicitudes(listOf(gonzalo.leida())), resultado)
            assertEquals(listOf(gonzalo.leida()), repositorio.estado.value.solicitudes)
        }

    // ---------- Cómo se prueba con la pila (como ConfirmarPagoTest) ----------

    private fun TestScope.reglas(): ReglasDeAcciones {
        val reglas = pila.reglas(backgroundScope)
        runCurrent()
        return reglas
    }

    private fun TestScope.avanzar(milisegundos: Long) {
        advanceTimeBy(milisegundos)
        runCurrent()
    }

    /** Las solicitudes están en la réplica y en la pantalla (la primera T06). */
    private suspend fun enPantalla(vararg solicitudes: SolicitudDeLaReplica) {
        solicitudes.forEach { replica.ponerSolicitud(it) }
        pila.cobros.actualizarSolicitudes()
        assertEquals(solicitudes.map { it.leida() }, pila.solicitudesEnPantalla())
    }

    private fun clave(solicitud: SolicitudDeLaReplica) = claveDeSolicitud(solicitud.id)

    private val sinEstados = emptyMap<ClaveDeAccion, EstadoDeAccion>()

    private fun ReglasDeAcciones.alPie(): String? = resuelto(avisoAlPie.value)

    private fun ReglasDeAcciones.enLaSolicitud(
        solicitud: SolicitudDeLaReplica
    ): Pair<TipoDeAviso, String?>? =
        avisosEnTarjeta.value[clave(solicitud)]?.let { it.tipo to resuelto(it) }

    /** Ningún aviso en ninguna solicitud tiene [texto]. */
    private fun ReglasDeAcciones.ningunAvisoEnTarjetaDice(texto: String) {
        assertFalse(
            "Hay un aviso en una solicitud que dice «$texto»",
            avisosEnTarjeta.value.values.any { resuelto(it) == texto }
        )
    }

    private fun enviadas(accion: String) = pila.lineasDe("accion enviada", accion)

    /** Otra solicitud de la mesa 1 aparece en la réplica y llega su evento. */
    private fun llegaLaDeInes() {
        replica.ponerSolicitud(ines)
        pila.cobros.alLlegar(EventoDeTabbie.SolicitudPedida(ines.leida()))
    }

    // ---------- HU-07.h1 ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h1 · confirmar · cortado pero registrado, con el evento de otra solicitud durante la T06 de la actualización, avisa al pie que ya no está`() =
        runTest {
            enPantalla(gonzalo)
            replica.t12SeCorta = true
            replica.t12RegistraAunqueFalle = true
            // La T06 de la actualización (la tercera: la de la pantalla, la de la revisión y ella)
            // tarda 2 s.
            pila.api.demorasDeT06[3] = 2_000
            val reglas = reglas()

            assertTrue(reglas.lanzar(pila.confirmarPago.para(gonzalo.leida())))
            runCurrent()

            assertEquals(1, replica.cuantas(t12(101)))
            // La réplica cobró y borró la solicitud: la T06 de la actualización ya no la trae.
            assertFalse(replica.tieneSolicitud(gonzalo.id))
            avanzar(1_000)
            assertEquals(3, replica.cuantas(PETICION_T06))
            assertEquals(mapOf(clave(gonzalo) to EstadoDeAccion.Actualizando), reglas.estados.value)
            assertNull(reglas.enLaSolicitud(gonzalo))

            // Con la T06 de la actualización en curso, llega el evento de otra solicitud.
            llegaLaDeInes()
            avanzar(1_000)

            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(emptyMap<ClaveDeAccion, String>(), reglas.nombresEnCurso.value)
            assertEquals(yaNoEstaRevisa("Gonzalo", 1), reglas.alPie())
            assertNull(reglas.enLaSolicitud(gonzalo))
            reglas.ningunAvisoEnTarjetaDice(CONFIRMAR_FALLO_SIGUE)

            // Ni la app ni el cliente HTTP lo repiten.
            avanzar(60_000)
            assertEquals(1, replica.cuantas(t12(101)))
            assertEquals(1, replica.cuerposDeT12.size)
            assertEquals(1, enviadas(ConfirmarPago.ACCION).size)

            // La clave quedó libre: otra acción sobre la solicitud sale.
            assertTrue(reglas.lanzar(pila.eliminarSolicitud.para(gonzalo.leida())))
            runCurrent()
            assertEquals(1, replica.cuantas(t13(gonzalo.id)))
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h1 · eliminar · con 500 pero borrada, con el evento de otra solicitud durante la T06 de la actualización, avisa al pie que ya no está`() =
        runTest {
            enPantalla(gonzalo)
            replica.codigoDeT13 = 500
            replica.t13BorraAunqueFalle = true
            // La T06 de la actualización (la segunda: eliminar no revisa antes) tarda 2 s.
            pila.api.demorasDeT06[2] = 2_000
            val reglas = reglas()

            assertTrue(reglas.lanzar(pila.eliminarSolicitud.para(gonzalo.leida())))
            runCurrent()

            assertEquals(1, replica.cuantas(t13(gonzalo.id)))
            assertFalse(replica.tieneSolicitud(gonzalo.id))
            avanzar(1_000)
            assertEquals(2, replica.cuantas(PETICION_T06))
            assertEquals(1, replica.cuantas(PETICION_T05))
            assertEquals(mapOf(clave(gonzalo) to EstadoDeAccion.Actualizando), reglas.estados.value)

            llegaLaDeInes()
            avanzar(1_000)

            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(emptyMap<ClaveDeAccion, String>(), reglas.nombresEnCurso.value)
            assertEquals(yaNoEstaRevisa("Gonzalo", 1), reglas.alPie())
            assertNull(reglas.enLaSolicitud(gonzalo))
            reglas.ningunAvisoEnTarjetaDice(ELIMINAR_FALLO)

            avanzar(60_000)
            assertEquals(1, replica.cuantas(t13(gonzalo.id)))
            assertEquals(0, replica.cuantas(t12(101)))
            assertEquals(1, enviadas(EliminarSolicitud.ACCION).size)
        }

    // ---------- HU-07.h2 ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h2 · el evento que quita esa misma solicitud durante la T06 de la revisión, que todavía la trae, no deja mandar el T12`() =
        runTest {
            enPantalla(gonzalo)
            // La T06 de la revisión (la segunda) sale con la solicitud todavía en la réplica, y
            // tarda 2 s en volver.
            pila.api.demorasDeT06[2] = 2_000
            val reglas = reglas()

            assertTrue(reglas.lanzar(pila.confirmarPago.para(gonzalo.leida())))
            runCurrent()
            avanzar(1_000)
            assertEquals(listOf(PETICION_T06, PETICION_T06), replica.peticiones.toList())
            assertEquals(mapOf(clave(gonzalo) to EstadoDeAccion.EnCurso), reglas.estados.value)

            // La otra tablet la registró como cobro manual y la eliminó: la réplica la borra y
            // llega su evento, con la T06 de la revisión en curso.
            replica.quitarSolicitud(gonzalo.id)
            pila.cobros.alLlegar(EventoDeTabbie.SolicitudQuitada(gonzalo.id))
            avanzar(1_000)

            assertEquals(0, replica.cuantas(t12(101)))
            assertEquals(emptyList<String>(), replica.cuerposDeT12)
            assertEquals(yaNoEstaSinConfirmar("Gonzalo", 1), reglas.alPie())
            assertNull(reglas.enLaSolicitud(gonzalo))
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(emptyList<SolicitudDeCobro>(), pila.solicitudesEnPantalla())
            assertEquals(1, pila.sinActuar(ConfirmarPago.ACCION, "ya-no-esta").size)
            assertEquals(emptyList<String>(), enviadas(ConfirmarPago.ACCION))

            // Tampoco sale después.
            avanzar(60_000)
            assertEquals(0, replica.cuantas(t12(101)))
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h2 · control · el evento que quita otra solicitud durante la T06 de la revisión no frena el T12, que sale una sola vez`() =
        runTest {
            enPantalla(gonzalo, ines)
            pila.api.demorasDeT06[2] = 2_000
            val reglas = reglas()

            assertTrue(reglas.lanzar(pila.confirmarPago.para(gonzalo.leida())))
            runCurrent()
            avanzar(1_000)
            assertEquals(listOf(PETICION_T06, PETICION_T06), replica.peticiones.toList())
            assertEquals(0, replica.cuantas(t12(101)))

            replica.quitarSolicitud(ines.id)
            pila.cobros.alLlegar(EventoDeTabbie.SolicitudQuitada(ines.id))
            avanzar(1_000)

            // Después de la T06 de la revisión, un solo T12.
            assertEquals(1, replica.cuantas(t12(101)))
            assertEquals(listOf(PETICION_T06, PETICION_T06), replica.peticiones.take(2))
            assertEquals(confirmado("Gonzalo", 1), reglas.alPie())
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(emptyList<String>(), pila.sinActuar(ConfirmarPago.ACCION, "ya-no-esta"))
            assertEquals(1, enviadas(ConfirmarPago.ACCION).size)

            avanzar(60_000)
            assertEquals(1, replica.cuantas(t12(101)))
        }
}
