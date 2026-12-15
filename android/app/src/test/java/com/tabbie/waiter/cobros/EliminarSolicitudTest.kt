// Change tk-15-confirmar-o-eliminar (TK-15) · La acción "Eliminar" (EliminarSolicitud) con
// MockWebServer, la pila real (PilaDeCobros) y el tiempo virtual (design D1, D2 y D6; DP-159,
// DP-211). Corre sobre Robolectric solo para resolver el texto de cada aviso con los recursos de la
// app.
// Scenarios:
// - HU-07.c3: sin revisión previa, un solo DELETE /payments/in-person-requests/<id>, en curso
//   mientras no responde (el bloqueo con el nombre eliminar-solicitud); después la actualización,
//   la solicitud que deja de verse, el aviso al pie con el comensal, sin comensal ("Solicitud sin
//   comensal eliminada…") y con un comensal sin nombre; una sola línea accion enviada.
// - HU-07.h1: el DELETE con 500 (la solicitud sigue), con 404 (ya no está, o sigue), sin respuesta a
//   los 10 s (9999 y 10000 ms) con la actualización fallida y cortado al empezar la respuesta (se
//   había borrado); una sola petición de la acción, "Actualizando" hasta que responde la T06 de la
//   actualización, ningún toque que salga en ese lapso y el aviso según lo que encontró.
// - HU-07.h5: la solicitud sin comensal se elimina igual.
package com.tabbie.waiter.cobros

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.cobros.ReplicaDeCobros.Companion.t12
import com.tabbie.waiter.cobros.ReplicaDeCobros.Companion.t13
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.carla
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.sinComensal
import com.tabbie.waiter.cobros.TextosDePagos.ELIMINAR_FALLO
import com.tabbie.waiter.cobros.TextosDePagos.SIN_NOMBRE
import com.tabbie.waiter.cobros.TextosDePagos.eliminada
import com.tabbie.waiter.cobros.TextosDePagos.eliminadaSinComensal
import com.tabbie.waiter.cobros.TextosDePagos.resuelto
import com.tabbie.waiter.cobros.TextosDePagos.yaNoEstaRevisa
import com.tabbie.waiter.comun.acciones.ClaveDeAccion
import com.tabbie.waiter.comun.acciones.EstadoDeAccion
import com.tabbie.waiter.comun.acciones.ReglasDeAcciones
import com.tabbie.waiter.comun.red.PETICION_T05
import com.tabbie.waiter.comun.red.PETICION_T06
import com.tabbie.waiter.comun.ui.componentes.TipoDeAviso
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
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
class EliminarSolicitudTest {
    private val pila = PilaDeCobros()
    private val replica get() = pila.replica

    @Before
    fun arrancar() {
        pila.arrancar()
        replica.ocuparMesa(1, 101)
        replica.ocuparMesa(2, 102)
    }

    @After
    fun detener() {
        pila.detener()
    }

    // ---------- Cómo se prueba ----------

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

    private fun enviadas() = pila.lineasDe("accion enviada", EliminarSolicitud.ACCION)

    // ---------- HU-07.c3 ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_c3 · sin revisión previa sale un solo DELETE, en curso mientras corre, y al terminar la solicitud sale y avisa al pie`() =
        runTest {
            enPantalla(carla)
            pila.api.demoraDeT13 = 1_000
            val reglas = reglas()

            assertTrue(reglas.lanzar(pila.eliminarSolicitud.para(carla.leida())))
            runCurrent()

            // La T06 de la pantalla y, sin ninguna otra antes, el DELETE.
            assertEquals(listOf(PETICION_T06, t13(carla.id)), replica.peticiones.toList())
            assertEquals(mapOf(clave(carla) to EstadoDeAccion.EnCurso), reglas.estados.value)
            assertEquals(
                mapOf(clave(carla) to EliminarSolicitud.ACCION),
                reglas.nombresEnCurso.value
            )

            avanzar(1_000)

            assertEquals(
                listOf(PETICION_T05, PETICION_T06).sorted(),
                replica.peticiones.drop(2).sorted()
            )
            assertEquals(1, replica.cuantas(t13(carla.id)))
            assertEquals(0, replica.cuantas(t12(102)))
            assertEquals(emptyList<SolicitudDeCobro>(), pila.solicitudesEnPantalla())
            assertEquals(eliminada("Carla", 2), reglas.alPie())
            assertNull(reglas.enLaSolicitud(carla))
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(emptyMap<ClaveDeAccion, String>(), reglas.nombresEnCurso.value)
            assertEquals(1, enviadas().size)

            avanzar(60_000)
            assertEquals(1, replica.cuantas(t13(carla.id)))
            pila.sinDatosSensibles("Carla")
        }

    @Test
    fun `HU-07_c3 · sin comensal, el aviso al pie dice Solicitud sin comensal eliminada`() =
        runTest {
            val guest = sinComensal("sol-guest", "guest", mesa = 2, sesion = 102)
            enPantalla(guest)
            val reglas = reglas()

            assertTrue(reglas.lanzar(pila.eliminarSolicitud.para(guest.leida())))
            runCurrent()

            assertEquals(1, replica.cuantas(t13(guest.id)))
            assertEquals(eliminadaSinComensal(2), reglas.alPie())
            assertEquals(emptyList<SolicitudDeCobro>(), pila.solicitudesEnPantalla())
            pila.sinDatosSensibles("Nombre Que No Se Ve")
        }

    @Test
    fun `HU-07_c3 · un comensal identificado sin nombre se dice Comensal sin nombre al pie`() =
        runTest {
            val sinNombre = carla.copy(nombre = null)
            enPantalla(sinNombre)
            val reglas = reglas()

            reglas.lanzar(pila.eliminarSolicitud.para(sinNombre.leida()))
            runCurrent()

            assertEquals(1, replica.cuantas(t13(carla.id)))
            assertEquals(eliminada(SIN_NOMBRE, 2), reglas.alPie())
        }

    // ---------- HU-07.h1 ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h1 · con un 500, un solo DELETE, Actualizando hasta que responde la T06 de la actualización, y el aviso en la solicitud`() =
        runTest {
            enPantalla(carla)
            replica.codigoDeT13 = 500
            // La T06 de la actualización (la segunda) tarda 2 s.
            pila.api.demorasDeT06[2] = 2_000
            val reglas = reglas()

            reglas.lanzar(pila.eliminarSolicitud.para(carla.leida()))
            runCurrent()

            assertEquals(1, replica.cuantas(t13(carla.id)))
            assertEquals(mapOf(clave(carla) to EstadoDeAccion.Actualizando), reglas.estados.value)
            assertEquals(
                mapOf(clave(carla) to EliminarSolicitud.ACCION),
                reglas.nombresEnCurso.value
            )
            val antesDelToque = replica.peticiones.toList()

            assertFalse(reglas.lanzar(pila.eliminarSolicitud.para(carla.leida())))
            assertFalse(reglas.lanzar(pila.confirmarPago.para(carla.leida())))
            runCurrent()
            assertEquals(antesDelToque, replica.peticiones.toList())

            avanzar(1_999)
            assertEquals(mapOf(clave(carla) to EstadoDeAccion.Actualizando), reglas.estados.value)

            avanzar(1)
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(TipoDeAviso.Error to ELIMINAR_FALLO, reglas.enLaSolicitud(carla))
            assertNull(reglas.avisoAlPie.value)
            assertEquals(listOf(carla.leida()), pila.solicitudesEnPantalla())

            avanzar(60_000)
            assertEquals(1, replica.cuantas(t13(carla.id)))
            assertEquals(1, replica.cuantas(PETICION_T05))
            assertEquals(2, replica.cuantas(PETICION_T06))
            assertEquals(1, enviadas().size)
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h1 · un 404 con la solicitud que ya no está se dice con lo que encontró la actualización, al pie`() =
        runTest {
            enPantalla(carla)
            // Otra tablet la eliminó: la réplica responde 404 (DP-159).
            replica.quitarSolicitud(carla.id)
            val reglas = reglas()

            reglas.lanzar(pila.eliminarSolicitud.para(carla.leida()))
            runCurrent()

            assertEquals(1, replica.cuantas(t13(carla.id)))
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(yaNoEstaRevisa("Carla", 2), reglas.alPie())
            assertNull(reglas.enLaSolicitud(carla))
            assertEquals(emptyList<SolicitudDeCobro>(), pila.solicitudesEnPantalla())
            avanzar(60_000)
            assertEquals(1, replica.cuantas(t13(carla.id)))
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h1 · un 404 con la solicitud que sigue después de actualizar avisa en la solicitud`() =
        runTest {
            enPantalla(carla)
            replica.codigoDeT13 = 404
            val reglas = reglas()

            reglas.lanzar(pila.eliminarSolicitud.para(carla.leida()))
            runCurrent()

            assertEquals(1, replica.cuantas(t13(carla.id)))
            assertEquals(TipoDeAviso.Error to ELIMINAR_FALLO, reglas.enLaSolicitud(carla))
            assertNull(reglas.avisoAlPie.value)
            assertEquals(listOf(carla.leida()), pila.solicitudesEnPantalla())
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h1 · sin respuesta, a los 9999 ms sigue Eliminando, a los 10000 actualiza y, sin la T06, avisa que sigue`() =
        runTest {
            enPantalla(carla)
            replica.t13SinRespuesta = true
            // La T06 de la actualización (la segunda) falla, y su T05 tarda 1 s.
            replica.t06QueFallan += 2
            pila.api.demorasDeT05[1] = 1_000
            val reglas = reglas()

            reglas.lanzar(pila.eliminarSolicitud.para(carla.leida()))
            runCurrent()
            // Control positivo: el DELETE llegó a la réplica.
            assertEquals(1, replica.cuantas(t13(carla.id)))

            avanzar(9_999)
            assertEquals(mapOf(clave(carla) to EstadoDeAccion.EnCurso), reglas.estados.value)

            avanzar(1)
            assertEquals(mapOf(clave(carla) to EstadoDeAccion.Actualizando), reglas.estados.value)

            avanzar(1_000)
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(TipoDeAviso.Error to ELIMINAR_FALLO, reglas.enLaSolicitud(carla))
            assertNull(reglas.avisoAlPie.value)

            avanzar(60_000)
            assertEquals(1, replica.cuantas(t13(carla.id)))
            assertEquals(1, enviadas().size)
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h1 · cortado pero borrado, un solo DELETE y el aviso al pie dice que ya no está`() =
        runTest {
            enPantalla(carla)
            replica.t13SeCorta = true
            replica.t13BorraAunqueFalle = true
            val reglas = reglas()

            reglas.lanzar(pila.eliminarSolicitud.para(carla.leida()))
            runCurrent()

            assertEquals(1, replica.cuantas(t13(carla.id)))
            assertEquals(yaNoEstaRevisa("Carla", 2), reglas.alPie())
            assertEquals(emptyList<SolicitudDeCobro>(), pila.solicitudesEnPantalla())
            avanzar(60_000)
            assertEquals(1, replica.cuantas(t13(carla.id)))
            assertEquals(1, enviadas().size)
        }
}
