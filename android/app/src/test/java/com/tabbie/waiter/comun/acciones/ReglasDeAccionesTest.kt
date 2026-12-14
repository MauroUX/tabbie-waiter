// Change tk-12-mandar-a-cocina (TK-12) · Las reglas comunes de las acciones (design D1, D2, D3,
// D7 y D8; DP-165 a DP-167). ReglasDeAcciones con acciones de prueba que implementan Accion en el
// test, un ClienteDeAcciones real con un Actualizador de prueba que anota cuándo lo llaman, y el
// tiempo virtual de runTest: la regla corre en backgroundScope, así que el tiempo se mueve con
// advanceTimeBy y runCurrent (advanceUntilIdle no corre lo de backgroundScope). Cubre:
// - el bloqueo por clave: el segundo lanzar devuelve false sin otra revisión, otra clave sí se
//   lanza, y la clave queda tomada antes de la primera suspensión (dos lanzar sin avanzar);
// - la revisión que no actúa: deja su aviso (al pie, en la tarjeta o ninguno), libera la clave y
//   no manda nada;
// - el aviso en la tarjeta que se quita al relanzar esa clave (y el de otra clave, no);
// - los tiempos de los avisos: al pie, 5999 ms sí y 6000 no; uno nuevo a los 3 s reemplaza al
//   anterior y se ve hasta los 9 s (8999 sí, 9000 no); éxito en la tarjeta, 3999 sí y 4000 no;
//   error e información siguen a los 60 s;
// - tras los envíos: Actualizando con su aviso cuando llama alActualizar, la clave tomada hasta que
//   termina la actualización (que tarda 2 s), y SigueEnCurso sin cambiar el estado;
// - el desenlace, con lo que devolvió la acción y lo que encontró la actualización;
// - el punto de espera: después de revisar y antes del primer enviar, y no con NoActuar;
// - la excepción inesperada (al revisar o al enviar): la línea "accion con error inesperado" y la
//   clave liberada;
// - el cambio de sesión (a otro restaurante o a ninguna): cancela la acción en curso, sin
//   actualizar, y vacía estados y avisos (PA-2);
// - la acción sigue y actualiza después de ViewModelStore.clear() del MandarACocinaViewModel que
//   la lanzó (D2), con MandarACocina sobre ApiTabbie y RepositorioDeSalon de MockK.
package com.tabbie.waiter.comun.acciones

import androidx.lifecycle.ViewModelStore
import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.R
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.cobros.ResultadoDeSolicitudes
import com.tabbie.waiter.comun.red.AccionTerminada
import com.tabbie.waiter.comun.red.Actualizacion
import com.tabbie.waiter.comun.red.Actualizador
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.ClienteDeAcciones
import com.tabbie.waiter.comun.red.Envios
import com.tabbie.waiter.comun.red.ResultadoDeAccion
import com.tabbie.waiter.comun.ui.componentes.TipoDeAviso
import com.tabbie.waiter.salon.MandarACocina
import com.tabbie.waiter.salon.MandarACocinaViewModel
import com.tabbie.waiter.salon.MesaActiva
import com.tabbie.waiter.salon.MesasDePrueba.confirmado
import com.tabbie.waiter.salon.MesasDePrueba.enCocina
import com.tabbie.waiter.salon.MesasDePrueba.item
import com.tabbie.waiter.salon.MesasDePrueba.mesa
import com.tabbie.waiter.salon.RepositorioDeSalon
import com.tabbie.waiter.salon.ResultadoMesas
import com.tabbie.waiter.sesion.SesionActiva
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReglasDeAccionesTest {
    private val registro = RegistroEnLista()
    private val hora = DatosDePrueba.HORA
    private val sesiones = MutableStateFlow<SesionActiva?>(DatosDePrueba.sesion())

    /** El orden en que pasan las cosas de las acciones de prueba y del punto de espera. */
    private val orden = mutableListOf<String>()

    private val actualizacionFija = Actualizacion(
        ResultadoMesas.Mesas(listOf(MesaActiva(1, 11))),
        ResultadoDeSolicitudes.Solicitudes(emptyList())
    )

    private val avisoDeError =
        Aviso.EnTarjeta(TipoDeAviso.Error, Texto.Simple(R.string.cocina_fallido))
    private val otroAvisoDeError = Aviso.EnTarjeta(
        TipoDeAviso.Error,
        Texto.Plural(R.plurals.cocina_a_medias, 1, listOf(1))
    )
    private val avisoDeInformacion =
        Aviso.EnTarjeta(TipoDeAviso.Informacion, Texto.Simple(R.string.cocina_llego_pedido))
    private val avisoDeExito =
        Aviso.EnTarjeta(TipoDeAviso.Exito, Texto.Simple(R.string.cocina_terminado, listOf(4)))

    private fun alPie(mesa: Int) =
        Aviso.AlPie(Texto.Simple(R.string.cocina_terminado, listOf(mesa)))

    @Before
    fun prepararMain() {
        // Para el ViewModel del último test: su viewModelScope usa Main, en el mismo reloj virtual.
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun restaurarMain() {
        Dispatchers.resetMain()
    }

    // ---------- Las piezas de prueba ----------

    /**
     * Un Actualizador de prueba: anota el instante virtual de cada llamada, tarda [demora] ms y
     * devuelve [respuesta].
     */
    private class ActualizadorDePrueba(
        private val ahora: () -> Long,
        private val respuesta: Actualizacion,
        private val demora: Long
    ) : Actualizador {
        val llamadas = mutableListOf<Long>()

        override suspend fun actualizar(): Actualizacion {
            llamadas += ahora()
            delay(demora)
            return respuesta
        }
    }

    private fun TestScope.actualizador(
        respuesta: Actualizacion = actualizacionFija,
        demora: Long = 0
    ) = ActualizadorDePrueba({ testScheduler.currentTime }, respuesta, demora)

    /**
     * Una acción de prueba con la clave ([accion], [objetivo]). Cada paso hace lo que le dicen, y
     * cuenta y anota en [orden] cuándo la llaman.
     */
    private inner class AccionDePrueba(
        objetivo: String,
        accion: String = "prueba",
        private val alRevisar: suspend () -> Revision<String> = { Revision.Actuar("datos") },
        private val alEnviar: suspend (Envios) -> ResultadoDeAccion<String> = {
            it.enviar { "hecha" }
        },
        private val alTerminarLosEnvios: (ResultadoDeAccion<String>) -> TrasLosEnvios = {
            TrasLosEnvios.SigueEnCurso
        },
        private val alDesenlace: (AccionTerminada<ResultadoDeAccion<String>>) -> Aviso? = { null }
    ) : Accion<String, ResultadoDeAccion<String>> {
        override val clave = ClaveDeAccion(accion, objetivo)
        var revisiones = 0
        var vecesEnviada = 0
        val trasLosEnviosRecibidos = mutableListOf<ResultadoDeAccion<String>>()
        val desenlaces = mutableListOf<Pair<String, AccionTerminada<ResultadoDeAccion<String>>>>()

        override suspend fun revisar(): Revision<String> {
            revisiones++
            orden += "revisar ${clave.objetivo}"
            return alRevisar()
        }

        override suspend fun enviar(envios: Envios, datos: String): ResultadoDeAccion<String> {
            vecesEnviada++
            orden += "enviar ${clave.objetivo}"
            return alEnviar(envios)
        }

        override fun trasLosEnvios(envio: ResultadoDeAccion<String>): TrasLosEnvios {
            trasLosEnviosRecibidos += envio
            return alTerminarLosEnvios(envio)
        }

        override fun desenlace(
            datos: String,
            terminada: AccionTerminada<ResultadoDeAccion<String>>
        ): Aviso? {
            desenlaces += datos to terminada
            return alDesenlace(terminada)
        }
    }

    /** Las reglas sobre backgroundScope, con la sesión de [sesiones], ya suscriptas. */
    private fun TestScope.reglas(
        actualizador: Actualizador = actualizador(),
        puntoDeEspera: PuntoDeEsperaDePrueba? = null
    ): ReglasDeAcciones {
        // Sin el contexto de IO del valor por defecto: el tope de la acción va en tiempo virtual.
        val cliente = ClienteDeAcciones(
            actualizador,
            registro.registro,
            contextoDelTope = EmptyCoroutineContext
        )
        val reglas =
            ReglasDeAcciones(cliente, backgroundScope, sesiones, registro.registro, puntoDeEspera)
        runCurrent()
        return reglas
    }

    private fun TestScope.avanzar(milisegundos: Long) {
        advanceTimeBy(milisegundos)
        runCurrent()
    }

    private val sinEstados = emptyMap<ClaveDeAccion, EstadoDeAccion>()
    private val sinAvisos = emptyMap<ClaveDeAccion, Aviso.EnTarjeta>()

    private fun lineasDe(evento: String) =
        registro.lineas.filter { it.startsWith("$hora $evento ") }

    // ---------- El bloqueo por clave (DP-167, HU-04.h5) ----------

    @Test
    fun `Bloqueo · con la clave en curso, el segundo lanzar devuelve false y no revisa otra vez`() =
        runTest {
            val reglas = reglas()
            val revisionEnCurso = CompletableDeferred<Revision<String>>()
            val primera = AccionDePrueba("4", alRevisar = { revisionEnCurso.await() })
            val segunda = AccionDePrueba("4")

            assertTrue(reglas.lanzar(primera))
            runCurrent()
            assertFalse(reglas.lanzar(segunda))
            runCurrent()

            assertEquals(1, primera.revisiones)
            assertEquals(0, segunda.revisiones)
            assertEquals(
                mapOf(primera.clave to EstadoDeAccion.EnCurso),
                reglas.estados.value
            )

            // Control positivo: al terminar la primera, la misma clave se vuelve a lanzar.
            revisionEnCurso.complete(Revision.NoActuar(null))
            runCurrent()
            assertEquals(sinEstados, reglas.estados.value)
            assertTrue(reglas.lanzar(segunda))
            runCurrent()
            assertEquals(1, segunda.revisiones)
        }

    @Test
    fun `Bloqueo · con una clave en curso, una acción con otra clave sí se lanza`() = runTest {
        val reglas = reglas()
        val mesa4 = AccionDePrueba("4", alRevisar = { awaitCancellation() })
        val mesa5 = AccionDePrueba("5", alRevisar = { awaitCancellation() })
        val otraAccion = AccionDePrueba("4", accion = "otra", alRevisar = { awaitCancellation() })

        assertTrue(reglas.lanzar(mesa4))
        assertTrue(reglas.lanzar(mesa5))
        assertTrue(reglas.lanzar(otraAccion))
        runCurrent()

        assertEquals(1, mesa5.revisiones)
        assertEquals(1, otraAccion.revisiones)
        assertEquals(
            mapOf(
                mesa4.clave to EstadoDeAccion.EnCurso,
                mesa5.clave to EstadoDeAccion.EnCurso,
                otraAccion.clave to EstadoDeAccion.EnCurso
            ),
            reglas.estados.value
        )
    }

    @Test
    fun `Bloqueo · la clave queda tomada antes de suspender, y dos lanzar seguidos lanzan una`() =
        runTest {
            val reglas = reglas()
            val primera = AccionDePrueba("4")
            val segunda = AccionDePrueba("4")

            // Sin avanzar el dispatcher entre los dos: la acción todavía no corrió nada.
            assertTrue(reglas.lanzar(primera))
            assertEquals(
                mapOf(primera.clave to EstadoDeAccion.EnCurso),
                reglas.estados.value
            )
            assertEquals(0, primera.revisiones)
            assertFalse(reglas.lanzar(segunda))
            runCurrent()

            assertEquals(1, primera.revisiones)
            assertEquals(1, primera.vecesEnviada)
            assertEquals(0, segunda.revisiones)
            assertEquals(0, segunda.vecesEnviada)
            assertEquals(1, lineasDe("accion enviada").size)
            assertEquals(1, lineasDe("accion terminada").size)
            assertEquals(sinEstados, reglas.estados.value)
        }

    // ---------- La revisión que no actúa (D1, paso 2) ----------

    @Test
    fun `Revisión · NoActuar con aviso al pie lo deja, libera la clave y no manda nada`() =
        runTest {
            val actualizador = actualizador()
            val reglas = reglas(actualizador)
            val accion =
                AccionDePrueba("4", alRevisar = { Revision.NoActuar(alPie(4)) })

            assertTrue(reglas.lanzar(accion))
            runCurrent()

            assertEquals(alPie(4), reglas.avisoAlPie.value)
            assertEquals(sinAvisos, reglas.avisosEnTarjeta.value)
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(1, accion.revisiones)
            assertEquals(0, accion.vecesEnviada)
            assertEquals(emptyList<Long>(), actualizador.llamadas)
            assertEquals(emptyList<String>(), lineasDe("accion enviada"))
            assertEquals(0, accion.desenlaces.size)
            // Control positivo: la clave quedó libre.
            assertTrue(reglas.lanzar(AccionDePrueba("4")))
        }

    @Test
    fun `Revisión · NoActuar con aviso en la tarjeta lo deja en su clave y libera la clave`() =
        runTest {
            val actualizador = actualizador()
            val reglas = reglas(actualizador)
            val accion = AccionDePrueba("4", alRevisar = { Revision.NoActuar(avisoDeError) })

            assertTrue(reglas.lanzar(accion))
            runCurrent()

            assertEquals(mapOf(accion.clave to avisoDeError), reglas.avisosEnTarjeta.value)
            assertNull(reglas.avisoAlPie.value)
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(0, accion.vecesEnviada)
            assertEquals(emptyList<Long>(), actualizador.llamadas)
        }

    @Test
    fun `Revisión · NoActuar sin aviso no deja ninguno y libera la clave`() = runTest {
        val actualizador = actualizador()
        val reglas = reglas(actualizador)
        val accion = AccionDePrueba("4", alRevisar = { Revision.NoActuar(null) })

        assertTrue(reglas.lanzar(accion))
        // Control positivo: la clave estaba tomada.
        assertEquals(mapOf(accion.clave to EstadoDeAccion.EnCurso), reglas.estados.value)
        runCurrent()

        assertEquals(sinEstados, reglas.estados.value)
        assertEquals(sinAvisos, reglas.avisosEnTarjeta.value)
        assertNull(reglas.avisoAlPie.value)
        assertEquals(0, accion.vecesEnviada)
        assertEquals(emptyList<Long>(), actualizador.llamadas)
    }

    // ---------- El aviso en la tarjeta se quita al relanzar (D3) ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Aviso en la tarjeta · se quita al lanzar otra acción con esa clave, y el de otra clave no`() =
        runTest {
            val reglas = reglas()
            reglas.lanzar(AccionDePrueba("4", alRevisar = { Revision.NoActuar(avisoDeError) }))
            reglas.lanzar(
                AccionDePrueba("5", alRevisar = { Revision.NoActuar(avisoDeInformacion) })
            )
            runCurrent()
            // Control positivo: las dos tarjetas tienen su aviso.
            assertEquals(
                mapOf(
                    ClaveDeAccion("prueba", "4") to avisoDeError,
                    ClaveDeAccion("prueba", "5") to avisoDeInformacion
                ),
                reglas.avisosEnTarjeta.value
            )

            val otraVez = AccionDePrueba("4", alRevisar = { awaitCancellation() })
            assertTrue(reglas.lanzar(otraVez))

            // En el mismo paso, sin avanzar el dispatcher.
            assertEquals(
                mapOf(ClaveDeAccion("prueba", "5") to avisoDeInformacion),
                reglas.avisosEnTarjeta.value
            )
            assertEquals(mapOf(otraVez.clave to EstadoDeAccion.EnCurso), reglas.estados.value)
        }

    // ---------- Los tiempos de los avisos (D7, guía 4.10) ----------

    @Test
    fun `Aviso al pie · se ve a los 5999 ms y no a los 6000`() = runTest {
        val reglas = reglas()
        reglas.lanzar(AccionDePrueba("4", alDesenlace = { alPie(4) }))
        runCurrent()
        assertEquals(alPie(4), reglas.avisoAlPie.value)

        avanzar(5_999)
        assertEquals(alPie(4), reglas.avisoAlPie.value)

        avanzar(1)
        assertNull(reglas.avisoAlPie.value)
    }

    @Test
    fun `Aviso al pie · uno nuevo a los 3 s reemplaza al anterior y se ve hasta los 9 s`() =
        runTest {
            val reglas = reglas()
            reglas.lanzar(AccionDePrueba("4", alRevisar = { Revision.NoActuar(alPie(4)) }))
            runCurrent()
            assertEquals(alPie(4), reglas.avisoAlPie.value)

            avanzar(3_000)
            reglas.lanzar(AccionDePrueba("5", alRevisar = { Revision.NoActuar(alPie(5)) }))
            runCurrent()
            assertEquals(alPie(5), reglas.avisoAlPie.value)

            // A los 6 s vence el anterior, y no se lleva al nuevo.
            avanzar(3_000)
            assertEquals(alPie(5), reglas.avisoAlPie.value)

            avanzar(2_999)
            assertEquals(alPie(5), reglas.avisoAlPie.value)

            avanzar(1)
            assertNull(reglas.avisoAlPie.value)
        }

    @Test
    fun `Aviso en la tarjeta · el de éxito se ve a los 3999 ms y no a los 4000`() = runTest {
        val reglas = reglas()
        val accion = AccionDePrueba("4", alDesenlace = { avisoDeExito })
        reglas.lanzar(accion)
        runCurrent()
        assertEquals(mapOf(accion.clave to avisoDeExito), reglas.avisosEnTarjeta.value)

        avanzar(3_999)
        assertEquals(mapOf(accion.clave to avisoDeExito), reglas.avisosEnTarjeta.value)

        avanzar(1)
        assertEquals(sinAvisos, reglas.avisosEnTarjeta.value)
    }

    @Test
    fun `Aviso en la tarjeta · el de error y el de información siguen a los 60 s`() = runTest {
        val reglas = reglas()
        val conError = AccionDePrueba("4", alRevisar = { Revision.NoActuar(avisoDeError) })
        val conInformacion = AccionDePrueba("5", alDesenlace = { avisoDeInformacion })
        reglas.lanzar(conError)
        reglas.lanzar(conInformacion)
        runCurrent()

        avanzar(60_000)

        assertEquals(
            mapOf(conError.clave to avisoDeError, conInformacion.clave to avisoDeInformacion),
            reglas.avisosEnTarjeta.value
        )
    }

    // ---------- Tras los envíos y el desenlace (D1, pasos 4 y 5) ----------

    @Test
    fun `Tras los envíos · Actualizando pone su aviso y la clave sigue tomada hasta actualizar`() =
        runTest {
            val actualizador = actualizador(demora = 2_000)
            val reglas = reglas(actualizador)
            val accion = AccionDePrueba(
                "4",
                alEnviar = { envios ->
                    envios.enviar<String> {
                        delay(1_000)
                        throw IllegalStateException("rechazo de prueba")
                    }
                },
                alTerminarLosEnvios = { TrasLosEnvios.Actualizando(avisoDeError) },
                alDesenlace = { otroAvisoDeError }
            )

            reglas.lanzar(accion)
            runCurrent()
            avanzar(999)
            assertEquals(mapOf(accion.clave to EstadoDeAccion.EnCurso), reglas.estados.value)
            assertEquals(sinAvisos, reglas.avisosEnTarjeta.value)

            // A los 1000 ms termina el envío: alActualizar, y la actualización empieza.
            avanzar(1)
            assertEquals(listOf(1_000L), actualizador.llamadas)
            assertEquals(
                listOf<ResultadoDeAccion<String>>(ResultadoDeAccion.Fallida("error-inesperado")),
                accion.trasLosEnviosRecibidos
            )
            assertEquals(
                mapOf(accion.clave to EstadoDeAccion.Actualizando),
                reglas.estados.value
            )
            assertEquals(mapOf(accion.clave to avisoDeError), reglas.avisosEnTarjeta.value)

            // Mientras actualiza, otro lanzar no hace nada y no quita el aviso.
            avanzar(1_999)
            assertFalse(reglas.lanzar(AccionDePrueba("4")))
            runCurrent()
            assertEquals(
                mapOf(accion.clave to EstadoDeAccion.Actualizando),
                reglas.estados.value
            )
            assertEquals(mapOf(accion.clave to avisoDeError), reglas.avisosEnTarjeta.value)
            assertEquals(0, accion.desenlaces.size)

            // A los 3000 ms termina la actualización: el desenlace deja su aviso y libera.
            avanzar(1)
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(mapOf(accion.clave to otroAvisoDeError), reglas.avisosEnTarjeta.value)
            assertEquals(1, accion.revisiones)
            assertEquals(1, accion.vecesEnviada)
        }

    @Test
    fun `Tras los envíos · Actualizando sin aviso cambia el estado y no pone ninguno`() = runTest {
        val reglas = reglas(actualizador(demora = 2_000))
        val accion = AccionDePrueba(
            "4",
            alTerminarLosEnvios = { TrasLosEnvios.Actualizando(null) }
        )

        reglas.lanzar(accion)
        runCurrent()

        assertEquals(
            mapOf(accion.clave to EstadoDeAccion.Actualizando),
            reglas.estados.value
        )
        assertEquals(sinAvisos, reglas.avisosEnTarjeta.value)

        avanzar(2_000)
        assertEquals(sinEstados, reglas.estados.value)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Tras los envíos · SigueEnCurso deja la clave en curso hasta que termina la actualización`() =
        runTest {
            val actualizador = actualizador(demora = 2_000)
            val reglas = reglas(actualizador)
            val accion = AccionDePrueba("4", alDesenlace = { alPie(4) })

            reglas.lanzar(accion)
            runCurrent()
            // Control positivo: la actualización empezó.
            assertEquals(listOf(0L), actualizador.llamadas)
            assertEquals(
                listOf<ResultadoDeAccion<String>>(ResultadoDeAccion.Hecha("hecha")),
                accion.trasLosEnviosRecibidos
            )

            avanzar(1_999)
            assertEquals(mapOf(accion.clave to EstadoDeAccion.EnCurso), reglas.estados.value)
            assertNull(reglas.avisoAlPie.value)

            avanzar(1)
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(alPie(4), reglas.avisoAlPie.value)
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Desenlace · recibe los datos de la revisión, lo que devolvió el envío y la actualización`() =
        runTest {
            val reglas = reglas()
            val accion = AccionDePrueba(
                "4",
                alRevisar = { Revision.Actuar("los datos de la revisión") },
                alEnviar = { envios -> envios.enviar { "respuesta" } }
            )

            reglas.lanzar(accion)
            runCurrent()

            assertEquals(1, accion.desenlaces.size)
            val (datos, terminada) = accion.desenlaces.first()
            assertEquals("los datos de la revisión", datos)
            assertEquals(ResultadoDeAccion.Hecha("respuesta"), terminada.envio)
            assertEquals(actualizacionFija, terminada.actualizacion)
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(sinAvisos, reglas.avisosEnTarjeta.value)
            assertNull(reglas.avisoAlPie.value)
            assertEquals(
                listOf("$hora accion terminada origen=accion accion=prueba"),
                lineasDe("accion terminada")
            )
        }

    // ---------- El punto de espera (D8) ----------

    private inner class PuntoQueAnota(private val antesDeSeguir: suspend () -> Unit = {}) :
        PuntoDeEsperaDePrueba {
        val claves = mutableListOf<ClaveDeAccion>()

        override suspend fun trasLaRevision(clave: ClaveDeAccion) {
            claves += clave
            orden += "punto ${clave.objetivo}"
            antesDeSeguir()
        }
    }

    @Test
    fun `Punto de espera · se llama después de revisar y antes del primer envío`() = runTest {
        val soltar = CompletableDeferred<Unit>()
        val punto = PuntoQueAnota { soltar.await() }
        val reglas = reglas(puntoDeEspera = punto)
        val accion = AccionDePrueba("4")

        reglas.lanzar(accion)
        runCurrent()

        assertEquals(listOf(accion.clave), punto.claves)
        assertEquals(listOf("revisar 4", "punto 4"), orden)
        assertEquals(0, accion.vecesEnviada)
        assertEquals(emptyList<String>(), lineasDe("accion enviada"))
        assertEquals(mapOf(accion.clave to EstadoDeAccion.EnCurso), reglas.estados.value)

        soltar.complete(Unit)
        runCurrent()

        assertEquals(listOf("revisar 4", "punto 4", "enviar 4"), orden)
        assertEquals(1, accion.vecesEnviada)
        assertEquals(sinEstados, reglas.estados.value)
    }

    @Test
    fun `Punto de espera · con NoActuar no se llama`() = runTest {
        val punto = PuntoQueAnota()
        val reglas = reglas(puntoDeEspera = punto)

        reglas.lanzar(AccionDePrueba("4", alRevisar = { Revision.NoActuar(null) }))
        runCurrent()

        assertEquals(emptyList<ClaveDeAccion>(), punto.claves)
        assertEquals(listOf("revisar 4"), orden)

        // Control positivo: con Actuar, sí.
        reglas.lanzar(AccionDePrueba("5"))
        runCurrent()
        assertEquals(listOf(ClaveDeAccion("prueba", "5")), punto.claves)
    }

    // ---------- La excepción inesperada (D1) ----------

    @Test
    fun `Excepción inesperada · al revisar, anota accion con error inesperado y libera la clave`() =
        runTest {
            val actualizador = actualizador()
            val reglas = reglas(actualizador)
            val accion = AccionDePrueba(
                "4",
                accion = "rota",
                alRevisar = { throw IllegalStateException("falla de la revisión") }
            )

            assertTrue(reglas.lanzar(accion))
            runCurrent()

            assertEquals(
                listOf("$hora accion con error inesperado origen=accion accion=rota"),
                lineasDe("accion con error inesperado")
            )
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(sinAvisos, reglas.avisosEnTarjeta.value)
            assertEquals(0, accion.vecesEnviada)
            assertEquals(emptyList<Long>(), actualizador.llamadas)
            assertFalse(
                "El registro lleva el mensaje de la excepción: ${registro.lineas}",
                registro.lineas.any { it.contains("falla de la revisión") }
            )
            // Control positivo: las reglas siguen andando.
            assertTrue(reglas.lanzar(AccionDePrueba("4", accion = "rota")))
        }

    @Test
    fun `Excepción inesperada · al enviar, actualiza una vez, anota la línea y libera la clave`() =
        runTest {
            val actualizador = actualizador()
            val reglas = reglas(actualizador)
            val accion = AccionDePrueba(
                "4",
                accion = "rota",
                alEnviar = { throw IllegalStateException("falla del bloque") }
            )

            assertTrue(reglas.lanzar(accion))
            runCurrent()

            assertEquals(listOf(0L), actualizador.llamadas)
            assertEquals(
                listOf("$hora accion con error inesperado origen=accion accion=rota"),
                lineasDe("accion con error inesperado")
            )
            assertEquals(0, accion.desenlaces.size)
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(sinAvisos, reglas.avisosEnTarjeta.value)
        }

    // ---------- El cambio de sesión (D2, PA-2) ----------

    private fun comprobarCambioDeSesion(nueva: SesionActiva?) = runTest {
        val actualizador = actualizador()
        val reglas = reglas(actualizador)
        var cortada = false
        val enCurso = AccionDePrueba(
            "3",
            accion = "larga",
            alEnviar = { envios ->
                envios.enviar<String> {
                    try {
                        awaitCancellation()
                    } finally {
                        cortada = true
                    }
                }
            }
        )
        reglas.lanzar(AccionDePrueba("4", alRevisar = { Revision.NoActuar(avisoDeError) }))
        reglas.lanzar(AccionDePrueba("5", alRevisar = { Revision.NoActuar(alPie(5)) }))
        reglas.lanzar(enCurso)
        avanzar(1_000)
        // Control positivo: hay una acción en curso, un aviso en la tarjeta y uno al pie.
        assertEquals(mapOf(enCurso.clave to EstadoDeAccion.EnCurso), reglas.estados.value)
        assertEquals(1, reglas.avisosEnTarjeta.value.size)
        assertEquals(alPie(5), reglas.avisoAlPie.value)

        sesiones.value = nueva
        runCurrent()

        assertEquals(sinEstados, reglas.estados.value)
        assertEquals(sinAvisos, reglas.avisosEnTarjeta.value)
        assertNull(reglas.avisoAlPie.value)
        assertTrue("El envío en curso no se canceló", cortada)
        assertEquals(emptyList<Long>(), actualizador.llamadas)
        assertEquals(0, enCurso.desenlaces.size)
        assertEquals(
            listOf("$hora accion cancelada origen=accion accion=larga"),
            lineasDe("accion cancelada")
        )
        assertEquals(emptyList<String>(), lineasDe("accion con error inesperado"))

        // Pasados los 10 s del tope, la acción cancelada no vuelve ni actualiza.
        avanzar(20_000)
        assertEquals(emptyList<Long>(), actualizador.llamadas)
        assertEquals(sinEstados, reglas.estados.value)

        // La clave quedó libre y las reglas siguen andando con la sesión nueva.
        val otraVez = AccionDePrueba("3", accion = "larga")
        assertTrue(reglas.lanzar(otraVez))
        runCurrent()
        assertEquals(1, otraVez.revisiones)
    }

    @Test
    fun `Cambio de sesión · a la de otro restaurante, cancela lo que está en curso y vacía todo`() =
        comprobarCambioDeSesion(
            SesionActiva(
                jwt = DatosDePrueba.jwt(exp = DatosDePrueba.VENCE),
                vence = DatosDePrueba.VENCE,
                restaurantId = "22222222-2222-4222-8222-222222222222",
                rol = "waiter"
            )
        )

    @Test
    fun `Cambio de sesión · a ninguna, cancela lo que está en curso y vacía todo`() =
        comprobarCambioDeSesion(null)

    // ---------- La acción no depende del ViewModel que la lanzó (D2, DP-166) ----------

    private val mesa4: MesaActiva =
        mesa(4, confirmado(401, item(4011, 1, "Milanesa napolitana", "Principales")))
    private val mesa4EnCocina: MesaActiva =
        mesa(4, enCocina(401, item(4011, 1, "Milanesa napolitana", "Principales")))

    @Test
    fun `Alcance · la acción sigue y actualiza después de ViewModelStore clear del ViewModel`() =
        runTest {
            val actualizador = actualizador(
                respuesta = Actualizacion(
                    ResultadoMesas.Mesas(listOf(mesa4EnCocina)),
                    ResultadoDeSolicitudes.Solicitudes(emptyList())
                )
            )
            val reglas = reglas(actualizador)
            val api = mockk<ApiTabbie>()
            coEvery { api.mandarACocina(401) } coAnswers { delay(1_000) }
            val salon = mockk<RepositorioDeSalon>()
            coEvery { salon.consultarMesas(any()) } returns ResultadoMesas.Mesas(listOf(mesa4))
            val almacen = ViewModelStore()
            val vista = MandarACocinaViewModel(reglas, MandarACocina(api, salon, registro.registro))
            almacen.put("ordenes", vista)
            val clave = ClaveDeAccion(MandarACocina.ACCION, "4")

            vista.mandar(mesa4)
            runCurrent()
            // Control positivo: la acción salió y el PUT está en curso.
            assertEquals(mapOf(clave to EstadoDeAccion.EnCurso), reglas.estados.value)
            coVerify(exactly = 1) { api.mandarACocina(401) }

            almacen.clear()
            avanzar(1_000)

            assertEquals(listOf(1_000L), actualizador.llamadas)
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(
                Aviso.AlPie(Texto.Simple(R.string.cocina_terminado, listOf(4))),
                reglas.avisoAlPie.value
            )
            coVerify(exactly = 1) { api.mandarACocina(401) }
            assertEquals(
                listOf("$hora accion terminada origen=accion accion=mandar-a-cocina"),
                lineasDe("accion terminada")
            )
            assertEquals(emptyList<String>(), lineasDe("accion cancelada"))
        }
}
