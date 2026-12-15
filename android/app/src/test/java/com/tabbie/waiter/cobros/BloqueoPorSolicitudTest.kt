// Change tk-15-confirmar-o-eliminar (TK-15) · Un solo bloqueo por solicitud para confirmar y
// eliminar (design D1, DP-205; HU-07.h2: "confirmar y eliminar la misma solicitud se bloquean entre
// sí"), con MockWebServer, la pila real (PilaDeCobros) y el tiempo virtual. Cubre:
// - la clave: ClaveDeAccion("solicitud-de-cobro", <requestId>) para las dos acciones, cada una con
//   su nombre (confirmar-pago, eliminar-solicitud);
// - confirmar y eliminar sobre la misma solicitud lanzados a la vez, en los dos órdenes: el lanzar
//   de la segunda devuelve false, también con la primera ya en camino, y sale una sola petición de
//   acción; nombresEnCurso dice cuál tiene la clave;
// - sobre dos solicitudes distintas, salen las dos.
package com.tabbie.waiter.cobros

import com.tabbie.waiter.cobros.ReplicaDeCobros.Companion.t12
import com.tabbie.waiter.cobros.ReplicaDeCobros.Companion.t13
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.carla
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.gonzalo
import com.tabbie.waiter.comun.acciones.ClaveDeAccion
import com.tabbie.waiter.comun.acciones.EstadoDeAccion
import com.tabbie.waiter.comun.acciones.ReglasDeAcciones
import com.tabbie.waiter.comun.red.PETICION_T06
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BloqueoPorSolicitudTest {
    private val pila = PilaDeCobros()
    private val replica get() = pila.replica

    @Before
    fun arrancar() {
        pila.arrancar()
        replica.ocuparMesa(1, 101)
        replica.ocuparMesa(2, 102)
        replica.ponerSolicitud(gonzalo)
        replica.ponerSolicitud(carla)
    }

    @After
    fun detener() {
        pila.detener()
    }

    private fun TestScope.reglas(): ReglasDeAcciones {
        val reglas = pila.reglas(backgroundScope)
        runCurrent()
        return reglas
    }

    private fun TestScope.avanzar(milisegundos: Long) {
        advanceTimeBy(milisegundos)
        runCurrent()
    }

    private val sinEstados = emptyMap<ClaveDeAccion, EstadoDeAccion>()

    @Test
    fun `HU-07_h2 · confirmar y eliminar usan la misma clave, la de la solicitud, con su nombre`() {
        val leida = gonzalo.leida()

        val confirmar = pila.confirmarPago.para(leida)
        val eliminar = pila.eliminarSolicitud.para(leida)

        assertEquals("solicitud-de-cobro", BLOQUEO_DE_SOLICITUD)
        assertEquals(ClaveDeAccion("solicitud-de-cobro", "sol-gonzalo"), claveDeSolicitud(leida.id))
        assertEquals(claveDeSolicitud(leida.id), confirmar.clave)
        assertEquals(claveDeSolicitud(leida.id), eliminar.clave)
        assertEquals("confirmar-pago", ConfirmarPago.ACCION)
        assertEquals("eliminar-solicitud", EliminarSolicitud.ACCION)
        assertEquals(ConfirmarPago.ACCION, confirmar.nombre)
        assertEquals(EliminarSolicitud.ACCION, eliminar.nombre)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h2 · confirmar primero y eliminar a la vez sobre la misma solicitud, sale solo el T12`() =
        runTest {
            pila.api.demoraDeT12 = 1_000
            val reglas = reglas()

            // Sin que corra nada en el medio.
            assertTrue(reglas.lanzar(pila.confirmarPago.para(gonzalo.leida())))
            assertFalse(reglas.lanzar(pila.eliminarSolicitud.para(gonzalo.leida())))
            runCurrent()
            assertEquals(
                mapOf(claveDeSolicitud(gonzalo.id) to ConfirmarPago.ACCION),
                reglas.nombresEnCurso.value
            )

            // Con el T12 ya en camino, otro "Eliminar" tampoco sale.
            assertEquals(1, replica.cuantas(t12(101)))
            assertFalse(reglas.lanzar(pila.eliminarSolicitud.para(gonzalo.leida())))
            avanzar(1_000)
            avanzar(60_000)

            assertEquals(1, replica.cuantas(t12(101)))
            assertEquals(0, replica.cuantas(t13(gonzalo.id)))
            assertEquals(1, pila.lineasDe("accion enviada", ConfirmarPago.ACCION).size)
            assertEquals(
                emptyList<String>(),
                pila.lineasDe("accion enviada", EliminarSolicitud.ACCION)
            )
            assertEquals(sinEstados, reglas.estados.value)
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h2 · eliminar primero y confirmar a la vez sobre la misma solicitud, sale solo el DELETE y ninguna revisión`() =
        runTest {
            pila.api.demoraDeT13 = 1_000
            val reglas = reglas()

            assertTrue(reglas.lanzar(pila.eliminarSolicitud.para(gonzalo.leida())))
            assertFalse(reglas.lanzar(pila.confirmarPago.para(gonzalo.leida())))
            runCurrent()
            assertEquals(
                mapOf(claveDeSolicitud(gonzalo.id) to EliminarSolicitud.ACCION),
                reglas.nombresEnCurso.value
            )

            // Con el DELETE ya en camino, otro "Confirmar pago" tampoco sale.
            assertEquals(listOf(t13(gonzalo.id)), replica.peticiones.toList())
            assertFalse(reglas.lanzar(pila.confirmarPago.para(gonzalo.leida())))
            avanzar(1_000)
            avanzar(60_000)

            assertEquals(1, replica.cuantas(t13(gonzalo.id)))
            assertEquals(0, replica.cuantas(t12(101)))
            // La única T06 es la de la actualización: ninguna revisión de confirmar.
            assertEquals(1, replica.cuantas(PETICION_T06))
            assertEquals(1, pila.lineasDe("accion enviada", EliminarSolicitud.ACCION).size)
            assertEquals(
                emptyList<String>(),
                pila.lineasDe("accion enviada", ConfirmarPago.ACCION)
            )
            assertEquals(sinEstados, reglas.estados.value)
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h2 · confirmar una solicitud y eliminar otra a la vez, salen las dos`() = runTest {
        pila.api.demoraDeT12 = 1_000
        pila.api.demoraDeT13 = 1_000
        val reglas = reglas()

        assertTrue(reglas.lanzar(pila.confirmarPago.para(gonzalo.leida())))
        assertTrue(reglas.lanzar(pila.eliminarSolicitud.para(carla.leida())))
        runCurrent()
        assertEquals(
            mapOf(
                claveDeSolicitud(gonzalo.id) to ConfirmarPago.ACCION,
                claveDeSolicitud(carla.id) to EliminarSolicitud.ACCION
            ),
            reglas.nombresEnCurso.value
        )
        avanzar(1_000)
        avanzar(60_000)

        assertEquals(1, replica.cuantas(t12(101)))
        assertEquals(1, replica.cuantas(t13(carla.id)))
        assertEquals(0, replica.cuantas(t13(gonzalo.id)))
        assertEquals(sinEstados, reglas.estados.value)
    }
}
