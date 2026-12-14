// Change tk-15-confirmar-o-eliminar (TK-15) · El nombre de una acción, separado de la clave del
// bloqueo (design D1, DP-205). ReglasDeAcciones con acciones de prueba, un ClienteDeAcciones real con
// un Actualizador de prueba y el tiempo virtual de runTest, como ReglasDeAccionesTest. Cubre:
// - sin nombre propio, Accion.nombre es clave.accion, y el registro anota accion=<clave.accion>:
//   "Mandar a cocina" sigue anotando accion=mandar-a-cocina, y nombresEnCurso dice ese nombre;
// - con nombre propio, el registro de ClienteDeAcciones anota ese nombre y no la clave, y
//   nombresEnCurso dice qué nombre tiene tomada cada clave mientras la acción está en curso
//   (también en Actualizando), y la suelta al terminar.
package com.tabbie.waiter.comun.acciones

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.RegistroEnLista
import com.tabbie.waiter.cobros.ResultadoDeSolicitudes
import com.tabbie.waiter.comun.red.AccionTerminada
import com.tabbie.waiter.comun.red.Actualizacion
import com.tabbie.waiter.comun.red.Actualizador
import com.tabbie.waiter.comun.red.ClienteDeAcciones
import com.tabbie.waiter.comun.red.Envios
import com.tabbie.waiter.comun.red.ResultadoDeAccion
import com.tabbie.waiter.salon.MandarACocina
import com.tabbie.waiter.salon.MesaActiva
import com.tabbie.waiter.salon.MesasDePrueba.confirmado
import com.tabbie.waiter.salon.MesasDePrueba.item
import com.tabbie.waiter.salon.MesasDePrueba.mesa
import com.tabbie.waiter.salon.ResultadoMesas
import com.tabbie.waiter.sesion.SesionActiva
import io.mockk.mockk
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NombreDeAccionTest {
    private val registro = RegistroEnLista()
    private val hora = DatosDePrueba.HORA
    private val sesiones = MutableStateFlow<SesionActiva?>(DatosDePrueba.sesion())

    /** Un Actualizador que no responde hasta que el test completa [respuesta]. */
    private class ActualizadorRetenido : Actualizador {
        val respuesta = CompletableDeferred<Actualizacion>()

        override suspend fun actualizar(): Actualizacion = respuesta.await()
    }

    private val actualizacionFija = Actualizacion(
        ResultadoMesas.Mesas(listOf(MesaActiva(1, 11))),
        ResultadoDeSolicitudes.Solicitudes(emptyList())
    )

    /** Una acción de prueba sin nombre propio: el de la interfaz es clave.accion. */
    private class SinNombre(
        override val clave: ClaveDeAccion,
        private val alEnviar: suspend (Envios) -> ResultadoDeAccion<String> = {
            it.enviar { "hecha" }
        },
        private val alTerminar: (ResultadoDeAccion<String>) -> TrasLosEnvios = {
            TrasLosEnvios.SigueEnCurso
        }
    ) : Accion<String, ResultadoDeAccion<String>> {
        override suspend fun revisar(): Revision<String> = Revision.Actuar("datos")

        override suspend fun enviar(envios: Envios, datos: String) = alEnviar(envios)

        override fun trasLosEnvios(envio: ResultadoDeAccion<String>): TrasLosEnvios =
            alTerminar(envio)

        override fun desenlace(
            datos: String,
            terminada: AccionTerminada<ResultadoDeAccion<String>>
        ): Aviso? = null
    }

    /** La misma, con [nombre] propio. */
    private class ConNombre(
        override val clave: ClaveDeAccion,
        override val nombre: String,
        private val alTerminar: (ResultadoDeAccion<String>) -> TrasLosEnvios = {
            TrasLosEnvios.SigueEnCurso
        }
    ) : Accion<String, ResultadoDeAccion<String>> {
        override suspend fun revisar(): Revision<String> = Revision.Actuar("datos")

        override suspend fun enviar(envios: Envios, datos: String) = envios.enviar { "hecha" }

        override fun trasLosEnvios(envio: ResultadoDeAccion<String>): TrasLosEnvios =
            alTerminar(envio)

        override fun desenlace(
            datos: String,
            terminada: AccionTerminada<ResultadoDeAccion<String>>
        ): Aviso? = null
    }

    private fun TestScope.reglas(actualizador: Actualizador): ReglasDeAcciones {
        val cliente = ClienteDeAcciones(
            actualizador,
            registro.registro,
            contextoDelTope = EmptyCoroutineContext
        )
        val reglas = ReglasDeAcciones(cliente, backgroundScope, sesiones, registro.registro, null)
        runCurrent()
        return reglas
    }

    private fun enviada(accion: String) = "$hora accion enviada origen=accion accion=$accion"

    private fun lineasEnviadas() = registro.lineas.filter { it.startsWith("$hora accion enviada ") }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Nombre de acción · sin nombre propio es el de la clave, y el registro anota ese, también mandar-a-cocina`() =
        runTest {
            val actualizador = ActualizadorRetenido()
            val reglas = reglas(actualizador)
            val accion = SinNombre(ClaveDeAccion("prueba", "4"))
            val deCocina = SinNombre(ClaveDeAccion(MandarACocina.ACCION, "4"))
            assertEquals("prueba", accion.nombre)
            assertEquals("mandar-a-cocina", deCocina.nombre)

            assertTrue(reglas.lanzar(accion))
            runCurrent()
            assertTrue(reglas.lanzar(deCocina))
            runCurrent()
            assertEquals(
                mapOf(accion.clave to "prueba", deCocina.clave to "mandar-a-cocina"),
                reglas.nombresEnCurso.value
            )
            actualizador.respuesta.complete(actualizacionFija)
            runCurrent()

            assertEquals(
                listOf(enviada("prueba"), enviada("mandar-a-cocina")),
                lineasEnviadas()
            )
            assertEquals(emptyMap<ClaveDeAccion, String>(), reglas.nombresEnCurso.value)
        }

    @Test
    fun `Nombre de acción · Mandar a cocina sigue llamándose mandar-a-cocina`() {
        val accion = MandarACocina(mockk(), mockk(), registro.registro).para(
            mesa(4, confirmado(401, item(4011, 1, "Pollo al verdeo", "Principales")))
        )

        assertEquals(ClaveDeAccion("mandar-a-cocina", "4"), accion.clave)
        assertEquals("mandar-a-cocina", accion.nombre)
        assertEquals(MandarACocina.ACCION, accion.nombre)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Nombre de acción · con nombre propio, el registro y nombresEnCurso dicen el nombre y no la clave`() =
        runTest {
            val actualizador = ActualizadorRetenido()
            val reglas = reglas(actualizador)
            val clave = ClaveDeAccion("bloqueo-compartido", "sol-1")
            val accion = ConNombre(clave, "otro-nombre")

            assertTrue(reglas.lanzar(accion))
            runCurrent()

            assertEquals(mapOf(clave to EstadoDeAccion.EnCurso), reglas.estados.value)
            assertEquals(mapOf(clave to "otro-nombre"), reglas.nombresEnCurso.value)
            assertEquals(listOf(enviada("otro-nombre")), lineasEnviadas())

            actualizador.respuesta.complete(actualizacionFija)
            runCurrent()
            assertEquals(emptyMap<ClaveDeAccion, String>(), reglas.nombresEnCurso.value)
            assertEquals(emptyMap<ClaveDeAccion, EstadoDeAccion>(), reglas.estados.value)
            assertEquals(
                1,
                registro.lineas.count {
                    it ==
                        "$hora accion terminada origen=accion accion=otro-nombre"
                }
            )
            assertEquals(
                emptyList<String>(),
                registro.lineas.filter { it.contains("accion=bloqueo-compartido") }
            )
        }

    @Test
    fun `Nombre de acción · en Actualizando, nombresEnCurso sigue con el nombre`() = runTest {
        val actualizador = ActualizadorRetenido()
        val reglas = reglas(actualizador)
        val clave = ClaveDeAccion("bloqueo-compartido", "sol-2")
        val accion = ConNombre(
            clave,
            "otro-nombre",
            alTerminar = { TrasLosEnvios.Actualizando(null) }
        )

        reglas.lanzar(accion)
        runCurrent()

        assertEquals(mapOf(clave to EstadoDeAccion.Actualizando), reglas.estados.value)
        assertEquals(mapOf(clave to "otro-nombre"), reglas.nombresEnCurso.value)
        actualizador.respuesta.complete(actualizacionFija)
        runCurrent()
        assertEquals(emptyMap<ClaveDeAccion, String>(), reglas.nombresEnCurso.value)
    }
}
