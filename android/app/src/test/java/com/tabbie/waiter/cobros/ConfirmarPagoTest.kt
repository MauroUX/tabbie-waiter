// Change tk-15-confirmar-o-eliminar (TK-15) · La acción "Confirmar pago" (ConfirmarPago) con
// MockWebServer, la pila real (PilaDeCobros) y el tiempo virtual (design D1 a D4 y D6; DP-155,
// DP-158, DP-186, DP-206 a DP-208, DP-211). Corre sobre Robolectric solo para resolver el texto de
// cada aviso con los recursos de la app.
// Scenarios:
// - HU-07.c2: una T06 de revisión y después un solo POST /table-sessions/101/pay con exactamente
//   paymentRequestId, userId (número), amount y noTipAmount (números), method y prepaid falso; la
//   solicitud deja de verse, el aviso al pie y una sola línea accion enviada de confirmar-pago. Los
//   bordes del cuerpo: sin noTipAmount (sin la clave) y con centavos.
// - HU-07.h1: el T12 con 500 (la solicitud sigue), cortado al empezar la respuesta (se había
//   registrado: ya no está) y sin respuesta a los 10 s (9999 y 10000 ms) con la actualización
//   fallida; una sola petición de la acción, "Actualizando" hasta que responde la T05 de la
//   actualización (la T06, en EliminarSolicitudTest), ningún toque que salga en ese lapso, y el
//   aviso según lo que encontró; y sin respuesta con la actualización que la trae.
// - HU-07.h2: la T06 de la revisión sin la solicitud (no manda, aviso al pie, motivo=ya-no-esta);
//   con la solicitud cambiada en cada campo que se compara (userId, amount, noTipAmount con un
//   centavo, method y tableSessionId: motivo=cambio) y, del otro lado del borde, igual (manda); la
//   T06 que falla o no responde a los 4000 ms (motivo=revision-fallida); un evento de otra
//   solicitud durante la T06 (no manda); y sin sesión (NoActuar sin aviso).
// - HU-07.h5: con userId "guest", "0", "-1" y ausente, ninguna petición, ni la T06
//   (motivo=sin-comensal); control positivo con "12".
// Además: "Comensal sin nombre" en el aviso, también con un userName con forma de email (DP-186), y
// nada de lo de PA-6 en el registro.
package com.tabbie.waiter.cobros

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.cobros.ReplicaDeCobros.Companion.t12
import com.tabbie.waiter.cobros.ReplicaDeCobros.Companion.t13
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.gonzalo
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.ines
import com.tabbie.waiter.cobros.SolicitudesDeAcciones.sinComensal
import com.tabbie.waiter.cobros.TextosDePagos.CAMBIO
import com.tabbie.waiter.cobros.TextosDePagos.CONFIRMAR_FALLO_SIGUE
import com.tabbie.waiter.cobros.TextosDePagos.CONFIRMAR_FALLO_SIN_REVISAR
import com.tabbie.waiter.cobros.TextosDePagos.REVISION_FALLIDA
import com.tabbie.waiter.cobros.TextosDePagos.SIN_NOMBRE
import com.tabbie.waiter.cobros.TextosDePagos.confirmado
import com.tabbie.waiter.cobros.TextosDePagos.resuelto
import com.tabbie.waiter.cobros.TextosDePagos.yaNoEstaRevisa
import com.tabbie.waiter.cobros.TextosDePagos.yaNoEstaSinConfirmar
import com.tabbie.waiter.comun.acciones.Aviso
import com.tabbie.waiter.comun.acciones.ClaveDeAccion
import com.tabbie.waiter.comun.acciones.EstadoDeAccion
import com.tabbie.waiter.comun.acciones.ReglasDeAcciones
import com.tabbie.waiter.comun.acciones.Revision
import com.tabbie.waiter.comun.eventos.EventoDeTabbie
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.PETICION_T05
import com.tabbie.waiter.comun.red.PETICION_T06
import com.tabbie.waiter.comun.ui.componentes.TipoDeAviso
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.math.BigDecimal
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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
class ConfirmarPagoTest {
    private val pila = PilaDeCobros()
    private val replica get() = pila.replica

    @Before
    fun arrancar() {
        pila.arrancar()
        replica.ocuparMesa(1, 101)
        replica.ocuparMesa(2, 102)
        replica.ocuparMesa(3, 103)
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

    /** La solicitud está en la réplica y en la pantalla, como al tocar "Confirmar pago". */
    private suspend fun enPantalla(vararg solicitudes: SolicitudDeLaReplica) {
        solicitudes.forEach { replica.ponerSolicitud(it) }
        pila.cobros.actualizarSolicitudes()
        assertEquals(solicitudes.map { it.leida() }, pila.solicitudesEnPantalla())
    }

    private fun clave(solicitud: SolicitudDeLaReplica) = claveDeSolicitud(solicitud.id)

    private val sinEstados = emptyMap<ClaveDeAccion, EstadoDeAccion>()

    private fun ReglasDeAcciones.alPie(): String? = resuelto(avisoAlPie.value)

    /** El aviso en la solicitud: su tipo y su texto; null si no hay. */
    private fun ReglasDeAcciones.enLaSolicitud(
        solicitud: SolicitudDeLaReplica
    ): Pair<TipoDeAviso, String?>? =
        avisosEnTarjeta.value[clave(solicitud)]?.let { it.tipo to resuelto(it) }

    private fun enviadas() = pila.lineasDe("accion enviada", ConfirmarPago.ACCION)

    private fun sinActuar(motivo: String) = pila.sinActuar(ConfirmarPago.ACCION, motivo)

    /** El cuerpo del único T12 tiene exactamente los campos de DP-155 de [solicitud]. */
    private fun elCuerpoEsElDeDp155(solicitud: SolicitudDeLaReplica) {
        assertEquals(1, replica.cuerposDeT12.size)
        val cuerpo: JsonObject = Json.parseToJsonElement(replica.cuerposDeT12.single()).jsonObject
        val claves = buildSet {
            addAll(listOf("paymentRequestId", "userId", "amount", "method", "prepaid"))
            if (solicitud.noTipAmount != null) add("noTipAmount")
        }
        // Ni order, ni orderIds, ni lineItemIds, ni sessionId (DP-158).
        assertEquals(claves, cuerpo.keys)

        texto(cuerpo, "paymentRequestId", solicitud.id)
        texto(cuerpo, "method", solicitud.method)
        val userId = numero(cuerpo, "userId")
        assertEquals(solicitud.userId?.toLong(), userId.content.toLong())
        monto(cuerpo, "amount", solicitud.amount)
        solicitud.noTipAmount?.let { monto(cuerpo, "noTipAmount", it) }
        val prepaid = cuerpo.getValue("prepaid").jsonPrimitive
        assertFalse("prepaid va como booleano", prepaid.isString)
        assertEquals("false", prepaid.content)
    }

    private fun texto(cuerpo: JsonObject, campo: String, esperado: String) {
        val valor = cuerpo.getValue(campo).jsonPrimitive
        assertTrue("$campo va como texto", valor.isString)
        assertEquals(esperado, valor.content)
    }

    private fun numero(cuerpo: JsonObject, campo: String): JsonPrimitive {
        val valor = cuerpo.getValue(campo)
        assertFalse("$campo no puede ser null", valor is JsonNull)
        val primitivo = valor.jsonPrimitive
        assertFalse("$campo va como número, no como texto", primitivo.isString)
        return primitivo
    }

    private fun monto(cuerpo: JsonObject, campo: String, esperado: String) {
        val valor = numero(cuerpo, campo)
        assertEquals(
            "$campo es $esperado (llegó ${valor.content})",
            0,
            BigDecimal(valor.content).compareTo(BigDecimal(esperado))
        )
    }

    // ---------- HU-07.c2 ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_c2 · revisa con una T06, manda un solo POST con los campos de DP-155, la solicitud sale y avisa al pie`() =
        runTest {
            enPantalla(gonzalo)
            val reglas = reglas()

            assertTrue(reglas.lanzar(pila.confirmarPago.para(gonzalo.leida())))
            runCurrent()

            // La T06 de la pantalla, la de la revisión, el T12, y al final T05 y T06.
            assertEquals(
                listOf(PETICION_T06, PETICION_T06, t12(101)),
                replica.peticiones.take(3)
            )
            assertEquals(
                listOf(PETICION_T05, PETICION_T06).sorted(),
                replica.peticiones.drop(3).sorted()
            )
            elCuerpoEsElDeDp155(gonzalo)
            assertEquals(emptyList<SolicitudDeCobro>(), pila.solicitudesEnPantalla())
            assertEquals(confirmado("Gonzalo", 1), reglas.alPie())
            assertEquals(emptyMap<ClaveDeAccion, Aviso.EnTarjeta>(), reglas.avisosEnTarjeta.value)
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(1, enviadas().size)

            // Nada lo repite después.
            avanzar(60_000)
            assertEquals(1, replica.cuantas(t12(101)))
            pila.sinDatosSensibles("Gonzalo")
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_c2 · borde · sin noTipAmount, el cuerpo no lleva la clave y amount va como número`() =
        runTest {
            val sinPropina = gonzalo.copy(noTipAmount = null)
            enPantalla(sinPropina)
            val reglas = reglas()

            reglas.lanzar(pila.confirmarPago.para(sinPropina.leida()))
            runCurrent()

            assertEquals(1, replica.cuantas(t12(101)))
            elCuerpoEsElDeDp155(sinPropina)
            assertEquals(confirmado("Gonzalo", 1), reglas.alPie())
        }

    @Test
    fun `HU-07_c2 · borde · con centavos, amount y noTipAmount salen como números exactos`() =
        runTest {
            val conCentavos = gonzalo.copy(amount = "1650.55", noTipAmount = "1500.05")
            enPantalla(conCentavos)
            val reglas = reglas()

            reglas.lanzar(pila.confirmarPago.para(conCentavos.leida()))
            runCurrent()

            assertEquals(1, replica.cuantas(t12(101)))
            elCuerpoEsElDeDp155(conCentavos)
        }

    @Test
    fun `HU-07_c2 · un comensal identificado sin nombre se dice Comensal sin nombre al pie`() =
        runTest {
            val sinNombre = gonzalo.copy(nombre = null)
            enPantalla(sinNombre)
            val reglas = reglas()

            reglas.lanzar(pila.confirmarPago.para(sinNombre.leida()))
            runCurrent()

            assertEquals(1, replica.cuantas(t12(101)))
            assertEquals(confirmado(SIN_NOMBRE, 1), reglas.alPie())
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_c2 · un userName con forma de email se dice Comensal sin nombre, sin el email`() =
        runTest {
            val conEmail = gonzalo.copy(nombre = "gonzalo@example.com")
            enPantalla(conEmail)
            val reglas = reglas()

            reglas.lanzar(pila.confirmarPago.para(conEmail.leida()))
            runCurrent()

            assertEquals(1, replica.cuantas(t12(101)))
            assertEquals(confirmado(SIN_NOMBRE, 1), reglas.alPie())
            pila.sinDatosSensibles("gonzalo@example.com")
        }

    // ---------- HU-07.h1 ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h1 · con un 500, un solo POST, Actualizando hasta que responde la T05 de la actualización, y el aviso en la solicitud`() =
        runTest {
            enPantalla(gonzalo)
            replica.codigoDeT12 = 500
            // La T05 de la actualización tarda 2 s (en EliminarSolicitudTest tarda la T06).
            pila.api.demorasDeT05[1] = 2_000
            val reglas = reglas()

            reglas.lanzar(pila.confirmarPago.para(gonzalo.leida()))
            runCurrent()

            assertEquals(1, replica.cuantas(t12(101)))
            assertEquals(mapOf(clave(gonzalo) to EstadoDeAccion.Actualizando), reglas.estados.value)
            assertEquals(mapOf(clave(gonzalo) to ConfirmarPago.ACCION), reglas.nombresEnCurso.value)
            // El aviso es el del desenlace: mientras actualiza, ninguno (D6, trasLosEnvios).
            assertNull(reglas.enLaSolicitud(gonzalo))
            val antesDelToque = replica.peticiones.toList()

            // Un toque en ese lapso, de confirmar o de eliminar, no manda nada.
            assertFalse(reglas.lanzar(pila.confirmarPago.para(gonzalo.leida())))
            assertFalse(reglas.lanzar(pila.eliminarSolicitud.para(gonzalo.leida())))
            runCurrent()
            assertEquals(antesDelToque, replica.peticiones.toList())

            avanzar(1_999)
            assertEquals(mapOf(clave(gonzalo) to EstadoDeAccion.Actualizando), reglas.estados.value)

            avanzar(1)
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(TipoDeAviso.Error to CONFIRMAR_FALLO_SIGUE, reglas.enLaSolicitud(gonzalo))
            assertNull(reglas.avisoAlPie.value)
            assertEquals(listOf(gonzalo.leida()), pila.solicitudesEnPantalla())

            // Ni la app ni el cliente HTTP lo repiten, tampoco después.
            avanzar(60_000)
            assertEquals(1, replica.cuantas(t12(101)))
            assertEquals(0, replica.cuantas(t13(gonzalo.id)))
            assertEquals(1, replica.cuantas(PETICION_T05))
            assertEquals(3, replica.cuantas(PETICION_T06))
            assertEquals(1, enviadas().size)
            pila.sinDatosSensibles("Gonzalo")
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h1 · cortado pero registrado, un solo POST, la solicitud ya no está y el aviso al pie lo dice`() =
        runTest {
            enPantalla(gonzalo)
            replica.t12SeCorta = true
            replica.t12RegistraAunqueFalle = true
            val reglas = reglas()

            reglas.lanzar(pila.confirmarPago.para(gonzalo.leida()))
            runCurrent()

            assertEquals(1, replica.cuantas(t12(101)))
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(yaNoEstaRevisa("Gonzalo", 1), reglas.alPie())
            assertNull(reglas.enLaSolicitud(gonzalo))
            // La solicitud ya no se ve, y con ella "Confirmar pago" (P-10b).
            assertEquals(emptyList<SolicitudDeCobro>(), pila.solicitudesEnPantalla())

            avanzar(60_000)
            assertEquals(1, replica.cuantas(t12(101)))
            assertEquals(1, enviadas().size)
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h1 · sin respuesta, a los 9999 ms sigue en curso, a los 10000 actualiza y, sin la T06, avisa que no pudo revisar`() =
        runTest {
            enPantalla(gonzalo)
            replica.t12SinRespuesta = true
            // La T06 de la actualización (la tercera) falla, y su T05 tarda 1 s.
            replica.t06QueFallan += 3
            pila.api.demorasDeT05[1] = 1_000
            val reglas = reglas()

            reglas.lanzar(pila.confirmarPago.para(gonzalo.leida()))
            runCurrent()
            // Control positivo: el POST llegó a la réplica.
            assertEquals(1, replica.cuantas(t12(101)))

            avanzar(9_999)
            assertEquals(mapOf(clave(gonzalo) to EstadoDeAccion.EnCurso), reglas.estados.value)
            assertEquals(0, replica.cuantas(PETICION_T05))

            avanzar(1)
            assertEquals(mapOf(clave(gonzalo) to EstadoDeAccion.Actualizando), reglas.estados.value)
            assertFalse(reglas.lanzar(pila.confirmarPago.para(gonzalo.leida())))

            avanzar(1_000)
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(
                TipoDeAviso.Error to CONFIRMAR_FALLO_SIN_REVISAR,
                reglas.enLaSolicitud(gonzalo)
            )
            assertNull(reglas.avisoAlPie.value)

            avanzar(60_000)
            assertEquals(1, replica.cuantas(t12(101)))
            assertEquals(1, enviadas().size)
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h1 · sin respuesta y con la actualización que la trae, el aviso dice que sigue pendiente`() =
        runTest {
            enPantalla(gonzalo)
            replica.t12SinRespuesta = true
            val reglas = reglas()

            reglas.lanzar(pila.confirmarPago.para(gonzalo.leida()))
            runCurrent()
            avanzar(10_000)

            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(TipoDeAviso.Error to CONFIRMAR_FALLO_SIGUE, reglas.enLaSolicitud(gonzalo))
            assertEquals(listOf(gonzalo.leida()), pila.solicitudesEnPantalla())
            avanzar(60_000)
            assertEquals(1, replica.cuantas(t12(101)))
        }

    // ---------- HU-07.h2 ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h2 · confirmada en otra tablet, la revisión no la encuentra, no manda T12 y avisa al pie que ya no está`() =
        runTest {
            enPantalla(gonzalo)
            // La tablet A la confirmó: la réplica la borró sin evento (C9).
            replica.quitarSolicitud(gonzalo.id)
            val reglas = reglas()

            assertTrue(reglas.lanzar(pila.confirmarPago.para(gonzalo.leida())))
            runCurrent()

            // La T06 de la pantalla y la de la revisión, y nada más: ni POST ni actualización.
            assertEquals(listOf(PETICION_T06, PETICION_T06), replica.peticiones.toList())
            assertEquals(yaNoEstaSinConfirmar("Gonzalo", 1), reglas.alPie())
            assertNull(reglas.enLaSolicitud(gonzalo))
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(emptyList<SolicitudDeCobro>(), pila.solicitudesEnPantalla())
            assertEquals(1, sinActuar("ya-no-esta").size)
            assertEquals(emptyList<String>(), enviadas())
            assertEquals(emptyList<String>(), replica.cuerposDeT12)
            pila.sinDatosSensibles("Gonzalo")
        }

    /** La revisión trae [cambiada] en lugar de la de Gonzalo que mostró el diálogo: no manda. */
    private fun TestScope.comprobarQueNoConfirmaPorCambio(cambiada: SolicitudDeLaReplica) {
        replica.ponerSolicitud(cambiada)
        val reglas = reglas()

        assertTrue(reglas.lanzar(pila.confirmarPago.para(gonzalo.leida())))
        runCurrent()

        assertEquals(listOf(PETICION_T06), replica.peticiones.toList())
        assertEquals(TipoDeAviso.Error to CAMBIO, reglas.enLaSolicitud(cambiada))
        assertNull(reglas.avisoAlPie.value)
        assertEquals(sinEstados, reglas.estados.value)
        // La solicitud sigue en pantalla, como la trajo la revisión.
        assertEquals(listOf(cambiada.leida()), pila.solicitudesEnPantalla())
        assertEquals(1, sinActuar("cambio").size)
        assertEquals(emptyList<String>(), enviadas())
        assertEquals(emptyList<String>(), replica.cuerposDeT12)
    }

    @Test
    fun `HU-07_h2 · la revisión la trae con otro comensal, no manda T12 y avisa en la solicitud`() =
        runTest { comprobarQueNoConfirmaPorCambio(gonzalo.copy(userId = "13")) }

    @Test
    fun `HU-07_h2 · la revisión la trae con otro amount, no manda T12 y avisa en la solicitud`() =
        runTest { comprobarQueNoConfirmaPorCambio(gonzalo.copy(amount = "1651")) }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h2 · borde · la revisión la trae con noTipAmount un centavo distinto, no manda T12`() =
        runTest { comprobarQueNoConfirmaPorCambio(gonzalo.copy(noTipAmount = "1500.01")) }

    @Test
    fun `HU-07_h2 · la revisión la trae con otro tipo de pago, no manda T12 y avisa`() =
        runTest { comprobarQueNoConfirmaPorCambio(gonzalo.copy(method = "Cash")) }

    @Test
    fun `HU-07_h2 · la revisión la trae en otra sesión de mesa, no manda T12 y avisa`() =
        runTest { comprobarQueNoConfirmaPorCambio(gonzalo.copy(sesion = 111)) }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h2 · borde · la revisión la trae igual a lo del diálogo, y manda un solo T12 después de la T06`() =
        runTest {
            replica.ponerSolicitud(gonzalo)
            val reglas = reglas()

            reglas.lanzar(pila.confirmarPago.para(gonzalo.leida()))
            runCurrent()

            assertEquals(listOf(PETICION_T06, t12(101)), replica.peticiones.take(2))
            assertEquals(1, replica.cuantas(t12(101)))
            assertEquals(emptyList<String>(), sinActuar("cambio"))
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h2 · la T06 de la revisión falla, no manda T12 y avisa en la solicitud que no pudo revisar`() =
        runTest {
            replica.ponerSolicitud(gonzalo)
            replica.t06QueFallan += 1
            val reglas = reglas()

            assertTrue(reglas.lanzar(pila.confirmarPago.para(gonzalo.leida())))
            runCurrent()

            assertEquals(listOf(PETICION_T06), replica.peticiones.toList())
            assertEquals(TipoDeAviso.Error to REVISION_FALLIDA, reglas.enLaSolicitud(gonzalo))
            assertNull(reglas.avisoAlPie.value)
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(1, sinActuar("revision-fallida").size)
            assertEquals(emptyList<String>(), enviadas())
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h2 · la T06 de la revisión no responde, a los 3999 ms sigue en curso y a los 4000 avisa sin mandar T12`() =
        runTest {
            replica.ponerSolicitud(gonzalo)
            replica.t06SinRespuesta += 1
            val reglas = reglas()

            reglas.lanzar(pila.confirmarPago.para(gonzalo.leida()))
            runCurrent()
            avanzar(3_999)
            assertEquals(mapOf(clave(gonzalo) to EstadoDeAccion.EnCurso), reglas.estados.value)
            assertNull(reglas.enLaSolicitud(gonzalo))

            avanzar(1)
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(TipoDeAviso.Error to REVISION_FALLIDA, reglas.enLaSolicitud(gonzalo))
            assertEquals(listOf(PETICION_T06), replica.peticiones.toList())
            assertEquals(1, sinActuar("revision-fallida").size)
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h2 · borde · un evento de otra solicitud durante la T06 de la revisión no hace mandar el T12`() =
        runTest {
            enPantalla(gonzalo)
            // La tablet A la confirmó, y la T06 de la revisión (la segunda) tarda 2 s en volver.
            replica.quitarSolicitud(gonzalo.id)
            pila.api.demorasDeT06[2] = 2_000
            val reglas = reglas()

            reglas.lanzar(pila.confirmarPago.para(gonzalo.leida()))
            runCurrent()
            avanzar(1_000)
            assertEquals(listOf(PETICION_T06, PETICION_T06), replica.peticiones.toList())
            assertEquals(mapOf(clave(gonzalo) to EstadoDeAccion.EnCurso), reglas.estados.value)

            // Llega el evento de otra solicitud de la mesa 1 mientras la T06 está en curso.
            pila.cobros.alLlegar(EventoDeTabbie.SolicitudPedida(ines.leida()))
            assertEquals(
                true,
                pila.solicitudesEnPantalla()?.any { it.id == ines.id }
            )

            avanzar(1_000)
            assertEquals(0, replica.cuantas(t12(101)))
            assertEquals(emptyList<String>(), replica.cuerposDeT12)
            assertEquals(yaNoEstaSinConfirmar("Gonzalo", 1), reglas.alPie())
            assertEquals(sinEstados, reglas.estados.value)
            assertEquals(1, sinActuar("ya-no-esta").size)
            assertEquals(emptyList<String>(), enviadas())
        }

    @Test
    fun `HU-07_h2 · sin sesión, la revisión no actúa, no avisa y no manda el T12`() = runTest {
        val api = mockk<ApiTabbie>()
        val cobros = mockk<RepositorioDeCobros>()
        coEvery { cobros.revisarSolicitudes() } returns ResultadoDeSolicitudes.SinSesion
        val accion = ConfirmarPago(api, cobros, pila.registro.registro).para(gonzalo.leida())

        val revision = accion.revisar()

        assertEquals(Revision.NoActuar(null), revision)
        coVerify(exactly = 1) { cobros.revisarSolicitudes() }
        coVerify(exactly = 0) { api.confirmarPago(any(), any()) }
    }

    // ---------- HU-07.h5 ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h5 · con userId guest, 0, -1 o ausente, la acción no manda ninguna petición, ni la T06`() =
        runTest {
            val sinIdentificar = listOf("guest", "0", "-1", null).mapIndexed { indice, userId ->
                sinComensal("sol-sin-$indice", userId)
            }
            sinIdentificar.forEach { replica.ponerSolicitud(it) }

            sinIdentificar.forEach {
                val revision = pila.confirmarPago.para(it.leida()).revisar()
                assertEquals("userId ${it.userId}", Revision.NoActuar(null), revision)
            }

            assertEquals(0, pila.servidor.requestCount)
            assertEquals(emptyList<String>(), replica.peticiones)
            assertEquals(4, sinActuar("sin-comensal").size)
            assertEquals(emptyList<String>(), enviadas())
        }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-07_h5 · lanzada directo sobre la de userId guest, no manda nada, no avisa y libera la solicitud`() =
        runTest {
            val guest = sinComensal("sol-guest", "guest")
            replica.ponerSolicitud(guest)
            val reglas = reglas()

            assertTrue(reglas.lanzar(pila.confirmarPago.para(guest.leida())))
            runCurrent()
            avanzar(60_000)

            assertEquals(0, pila.servidor.requestCount)
            assertEquals(sinEstados, reglas.estados.value)
            assertNull(reglas.enLaSolicitud(guest))
            assertNull(reglas.avisoAlPie.value)
            assertEquals(1, sinActuar("sin-comensal").size)
            // "Eliminar" sigue disponible: la solicitud quedó libre.
            assertTrue(reglas.lanzar(pila.eliminarSolicitud.para(guest.leida())))
            runCurrent()
            assertEquals(1, replica.cuantas(t13(guest.id)))
        }

    @Test
    fun `HU-07_h5 · control · con userId 12, la revisión sí consulta T06 y actúa`() = runTest {
        replica.ponerSolicitud(gonzalo)

        val revision = pila.confirmarPago.para(gonzalo.leida()).revisar()

        assertTrue("La revisión no actuó: $revision", revision is Revision.Actuar)
        assertEquals(listOf(PETICION_T06), replica.peticiones.toList())
        assertEquals(emptyList<String>(), sinActuar("sin-comensal"))
    }
}
