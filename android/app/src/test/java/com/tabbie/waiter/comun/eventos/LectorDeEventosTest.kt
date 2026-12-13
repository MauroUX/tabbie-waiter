// Change tk-05-eventos-y-consulta-periodica (TK-05) · Lector de los eventos de /sse/waiters (T16, T17).
// Cubre: el pedido confirmado, que se lee en dos pasos (data y después data.body, DP-78); la
// solicitud de cobro y la quitada; cada forma de no poder leerlos, que da PedidoIlegible o
// SolicitudIlegible; y los eventos que no son de los tres, que dan null.
// Change tk-14-pagos-solicitudes (TK-14): la solicitud esperada lleva el nombre que manda el JSON (userName), que Cobros ahora lee.
package com.tabbie.waiter.comun.eventos

import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.cobros.SolicitudDeCobro
import java.math.BigDecimal
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LectorDeEventosTest {
    private val pedidoLegible = DatosDePrueba.dataDePedido(601, numeroDeMesa = 1, sesionId = 11)
    private val solicitudLegible = DatosDePrueba.solicitud("sol-1", numeroDeMesa = 1, sesionId = 11)

    private fun leerPedido(data: String) = LectorDeEventos.leer(DatosDePrueba.EVENTO_PEDIDO, data)

    private fun leerSolicitud(data: String) =
        LectorDeEventos.leer(DatosDePrueba.EVENTO_SOLICITUD, data)

    private fun leerQuitada(data: String) =
        LectorDeEventos.leer(DatosDePrueba.EVENTO_SOLICITUD_QUITADA, data)

    /** La solicitud que se lee de [data]; falla si no se pudo leer. */
    private fun solicitudDe(data: String): SolicitudDeCobro {
        val evento = leerSolicitud(data) as? EventoDeTabbie.SolicitudPedida
        return checkNotNull(evento) { "La solicitud no se pudo leer" }.solicitud
    }

    private fun assertMonto(esperado: String, monto: BigDecimal?) {
        val leido = checkNotNull(monto) { "El monto no se leyó" }
        assertEquals("Se leyó $leido", 0, BigDecimal(esperado).compareTo(leido))
    }

    @Test
    fun `WS-c2 · un pedido confirmado se lee en dos pasos, data y después body`() {
        assertEquals(
            EventoDeTabbie.PedidoConfirmado(pedidoId = 601, mesa = 1, sesionDeMesaId = 11),
            leerPedido(pedidoLegible)
        )
    }

    @Test
    fun `WS-c2 · un pedido que no es JSON es ilegible`() {
        assertEquals(EventoDeTabbie.PedidoIlegible, leerPedido("esto no es JSON"))
    }

    @Test
    fun `WS-c2 · un pedido sin body es ilegible`() {
        assertEquals(EventoDeTabbie.PedidoIlegible, leerPedido("""{"orderId":601}"""))
    }

    @Test
    fun `WS-c2 · un pedido con un body que no es JSON es ilegible`() {
        assertEquals(EventoDeTabbie.PedidoIlegible, leerPedido("""{"body":"no es JSON"}"""))
    }

    @Test
    fun `WS-c2 · un pedido sin alguno de sus campos obligatorios es ilegible`() {
        val completo = buildJsonObject {
            put("orderId", 601)
            put("tableNumber", 1)
            put("tableSessionId", 11)
        }
        // Control positivo: con los tres campos, el mismo armado se lee.
        assertEquals(
            EventoDeTabbie.PedidoConfirmado(pedidoId = 601, mesa = 1, sesionDeMesaId = 11),
            leerPedido(buildJsonObject { put("body", completo.toString()) }.toString())
        )

        for (campo in completo.keys) {
            val data = buildJsonObject { put("body", JsonObject(completo - campo).toString()) }
            assertEquals(
                "Sin $campo",
                EventoDeTabbie.PedidoIlegible,
                leerPedido(data.toString())
            )
        }
    }

    @Test
    fun `WS-c3 · una solicitud de cobro se lee entera`() {
        assertEquals(
            EventoDeTabbie.SolicitudPedida(
                SolicitudDeCobro(
                    id = "sol-1",
                    mesa = 1,
                    sesionDeMesaId = 11,
                    userId = "101",
                    monto = BigDecimal("1500"),
                    montoSinPropina = BigDecimal("1400"),
                    metodo = "Cash",
                    nombre = DatosDePrueba.nombreDeComensal(1)
                )
            ),
            leerSolicitud(solicitudLegible)
        )
    }

    @Test
    fun `WS-c3 · el userId de una solicitud puede ser un número, un texto o faltar`() {
        assertEquals(
            "7",
            solicitudDe(DatosDePrueba.solicitud("sol-1", 1, 11, userId = "7")).userId
        )
        assertEquals(
            "guest",
            solicitudDe(DatosDePrueba.solicitud("sol-1", 1, 11, userId = "\"guest\"")).userId
        )
        val sinUserId = JsonObject(Json.parseToJsonElement(solicitudLegible).jsonObject - "userId")
        assertNull(solicitudDe(sinUserId.toString()).userId)
    }

    @Test
    fun `WS-c3 · los montos de una solicitud pueden ser números o textos`() {
        val conNumeros = solicitudDe(
            DatosDePrueba.solicitud("sol-1", 1, 11, amount = "1500.5", noTipAmount = "1400")
        )
        assertMonto("1500.5", conNumeros.monto)
        assertMonto("1400", conNumeros.montoSinPropina)

        val conTextos = solicitudDe(
            DatosDePrueba.solicitud(
                "sol-1",
                1,
                11,
                amount = "\"1500.50\"",
                noTipAmount = "\"1400.00\""
            )
        )
        assertMonto("1500.5", conTextos.monto)
        assertMonto("1400", conTextos.montoSinPropina)
    }

    @Test
    fun `WS-c3 · una solicitud sin noTipAmount se lee con el monto sin propina en null`() {
        val data = JsonObject(Json.parseToJsonElement(solicitudLegible).jsonObject - "noTipAmount")

        val solicitud = solicitudDe(data.toString())

        assertNull(solicitud.montoSinPropina)
        assertMonto("1500", solicitud.monto)
    }

    @Test
    fun `WS-c3 · una solicitud sin alguno de sus campos obligatorios es ilegible`() {
        val completa = Json.parseToJsonElement(solicitudLegible).jsonObject

        for (campo in listOf("id", "tableNumber", "tableSessionId", "amount", "method")) {
            assertEquals(
                "Sin $campo",
                EventoDeTabbie.SolicitudIlegible,
                leerSolicitud(JsonObject(completa - campo).toString())
            )
        }
    }

    @Test
    fun `WS-c3 · una solicitud que no es JSON es ilegible`() {
        assertEquals(EventoDeTabbie.SolicitudIlegible, leerSolicitud("esto no es JSON"))
    }

    @Test
    fun `WS-c3 · una solicitud quitada se lee con su id`() {
        assertEquals(
            EventoDeTabbie.SolicitudQuitada("sol-1"),
            leerQuitada(DatosDePrueba.dataDeSolicitudQuitada("sol-1"))
        )
    }

    @Test
    fun `WS-c3 · una solicitud quitada sin requestId o que no es JSON es ilegible`() {
        assertEquals(
            EventoDeTabbie.SolicitudIlegible,
            leerQuitada("""{"restaurantId":"${DatosDePrueba.RESTAURANTE_1}"}""")
        )
        assertEquals(EventoDeTabbie.SolicitudIlegible, leerQuitada("esto no es JSON"))
    }

    @Test
    fun `Lector de eventos · un tipo desconocido o sin tipo da null`() {
        assertNull(LectorDeEventos.leer("otro-evento", pedidoLegible))
        assertNull(LectorDeEventos.leer(null, pedidoLegible))
        // Control positivo: los mismos datos, con su tipo, se leen.
        assertEquals(EventoDeTabbie.PedidoConfirmado(601, 1, 11), leerPedido(pedidoLegible))
    }
}
