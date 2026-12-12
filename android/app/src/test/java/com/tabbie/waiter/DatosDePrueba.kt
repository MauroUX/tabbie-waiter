// Datos de prueba comunes del change tk-04-app-base (TK-04): la hora de referencia, el JWT armado en tiempo de
// ejecución, las respuestas de T01 y T05 con la forma de docs/api/openapi.yaml y un registro de diagnóstico que
// junta sus líneas en una lista. Todo es sintético: correos en example.com, nombres inventados y credenciales de
// cobro que se reconocen como de mentira (PR-2, PR-3).
// Change tk-05-eventos-y-consulta-periodica (TK-05): se le suman la sesión de prueba, las mesas de T05 con pedidos
// elegidos, las respuestas de T06 y T07, y los eventos de /sse/waiters (con su formato en el stream).
// Change tk-09-ordenes (TK-09): se le suman los ítems de T05 con su producto, su categoría y sus opciones
// elegidas, los pedidos con ítems y las mesas con el total de la sesión (DP-140), con los campos de O4.
package com.tabbie.waiter

import com.tabbie.waiter.comun.diagnostico.RegistroEnLogcat
import com.tabbie.waiter.sesion.SesionActiva
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object DatosDePrueba {
    val HORA_DE_REFERENCIA: Instant = Instant.parse("2026-11-19T22:00:00Z")
    val RELOJ: Clock = Clock.fixed(HORA_DE_REFERENCIA, ZoneOffset.UTC)

    /** Vencimiento del JWT de prueba: ocho horas después de la hora de referencia. */
    val VENCE: Instant = Instant.parse("2026-11-20T06:00:00Z")

    const val RESTAURANTE_1 = "11111111-1111-4111-8111-111111111111"
    const val EMAIL_MOZO = "waiterapp.mozo1.r1@example.com"
    const val NOMBRE_MOZO = "Mozo Uno Inventado"
    const val CONTRASENA_SINTETICA = "solo-para-pruebas-no-es-real"
    const val ID_TOKEN_SINTETICO = "id-token-sintetico-no-es-de-firebase"
    const val MP_TOKEN_FALSO = "FALSO-NO-ES-MERCADOPAGO-TOKEN-DE-PRUEBA"
    const val MP_REFRESH_FALSO = "FALSO-NO-ES-MERCADOPAGO-REFRESH-DE-PRUEBA"

    fun base64Url(texto: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(texto.toByteArray(Charsets.UTF_8))

    /** El payload de [jwt], sin codificar, para poder buscarlo en los registros. */
    fun payloadDelJwt(exp: Instant?, rol: String = "waiter"): String {
        val claims = buildList {
            add("\"userId\":7")
            add("\"role\":\"$rol\"")
            add("\"iat\":${HORA_DE_REFERENCIA.epochSecond}")
            if (exp != null) add("\"exp\":${exp.epochSecond}")
        }
        return claims.joinToString(separator = ",", prefix = "{", postfix = "}")
    }

    /** Un JWT con la forma del de T01 (HS256, con userId, role, iat y exp), sin una firma válida. */
    fun jwt(exp: Instant?, rol: String = "waiter"): String {
        val encabezado = base64Url("{\"alg\":\"HS256\",\"typ\":\"JWT\"}")
        val payload = base64Url(payloadDelJwt(exp, rol))
        val firma = base64Url("firma-sintetica-sin-valor")
        return "$encabezado.$payload.$firma"
    }

    /** Respuesta 201 de T01 (RespuestaDeLogin), con el email y el nombre del mozo que la app no tiene que anotar. */
    fun respuestaDeCanje(
        jwt: String,
        restaurantId: String = RESTAURANTE_1,
        rol: String = "waiter"
    ): String =
        """
        {
          "access_token": "$jwt",
          "user": {
            "id": 7,
            "email": "$EMAIL_MOZO",
            "name": "$NOMBRE_MOZO",
            "role": "$rol",
            "restaurantId": "$restaurantId"
          }
        }
        """.trimIndent()

    fun emailDeComensal(numeroDeMesa: Int) = "comensal.mesa$numeroDeMesa@example.com"

    fun nombreDeComensal(numeroDeMesa: Int) = "Comensal Inventado Mesa $numeroDeMesa"

    /**
     * Una mesa de T05 (esquema Table) con todo lo que trae la réplica por O4: el restaurante con sus credenciales de
     * cobro, y la sesión con sus usuarios y sus pedidos. Con [sesionId] nulo, la mesa llega sin sesión activa.
     */
    fun mesaDeT05(
        id: Int,
        numero: Int,
        sesionId: Int?,
        restaurantId: String = RESTAURANTE_1
    ): String {
        val restaurante =
            """
            {
              "id": "$restaurantId",
              "name": "Restaurante Inventado Uno",
              "address": null,
              "phone": null,
              "mercadoPagoToken": "$MP_TOKEN_FALSO",
              "mercadoPagoRefreshToken": "$MP_REFRESH_FALSO",
              "mercadoPagoUserId": "1000000001",
              "isActive": true,
              "specialtySubtitle": null,
              "imageUrl": null,
              "logoUrl": null,
              "paymentStyle": "after-order",
              "yellowTicketSeconds": 300,
              "redTicketSeconds": 600,
              "redPulseTicketSeconds": 900
            }
            """.trimIndent()
        val usuario =
            """
            {
              "id": ${100 + numero},
              "email": "${emailDeComensal(numero)}",
              "role": "user",
              "isGuest": false,
              "name": "${nombreDeComensal(numero)}",
              "restaurant": null
            }
            """.trimIndent()
        val sesion =
            if (sesionId == null) {
                "null"
            } else {
                """
                {
                  "id": $sesionId,
                  "tableId": $id,
                  "amountPaid": "0.00",
                  "tips": "0.00",
                  "total": "4500.00",
                  "requestingHelp": false,
                  "createdAt": "2026-11-19T21:30:00.000Z",
                  "closedAt": null,
                  "users": [$usuario],
                  "orders": [
                    {
                      "id": ${500 + numero},
                      "user": $usuario,
                      "items": [],
                      "type": "main_course",
                      "status": "confirmed",
                      "createdAt": "2026-11-19T21:35:00.000Z",
                      "confirmedAt": "2026-11-19T21:36:00.000Z",
                      "sentToKitchenAt": null,
                      "canceledAt": null,
                      "cancellationReason": null,
                      "isPaid": false,
                      "paidAt": null
                    }
                  ]
                }
                """.trimIndent()
            }
        return """
            {
              "id": $id,
              "number": $numero,
              "seats": 4,
              "qrCode": "qr-sintetico-mesa-$numero",
              "restaurant": $restaurante,
              "activeSessionId": ${sesionId ?: "null"},
              "activeSession": $sesion,
              "isBusy": ${sesionId != null}
            }
        """.trimIndent()
    }

    fun respuestaDeT05(vararg mesas: String): String =
        mesas.joinToString(separator = ",", prefix = "[", postfix = "]")

    /** [HORA_DE_REFERENCIA] como la escribe el registro al principio de cada línea. */
    const val HORA = "2026-11-19T22:00:00Z"

    const val EVENTO_PEDIDO = "order-confirmed-notification"
    const val EVENTO_SOLICITUD = "in-person-payment-request"
    const val EVENTO_SOLICITUD_QUITADA = "in-person-payment-request-deleted"

    /** La sesión del mozo del restaurante 1, con el JWT de prueba. */
    fun sesion() = SesionActiva(
        jwt = jwt(exp = VENCE),
        vence = VENCE,
        restaurantId = RESTAURANTE_1,
        rol = "waiter"
    )

    /** Un pedido de T05, con el comensal que lo hizo. */
    fun pedidoDeT05(id: Int, estado: String, numeroDeMesa: Int): String =
        """
        {
          "id": $id,
          "user": {
            "id": ${100 + numeroDeMesa},
            "email": "${emailDeComensal(numeroDeMesa)}",
            "name": "${nombreDeComensal(numeroDeMesa)}"
          },
          "items": [],
          "status": "$estado",
          "confirmedAt": "2026-11-19T21:36:00.000Z",
          "canceledAt": null
        }
        """.trimIndent()

    /** Una mesa ocupada de T05 con exactamente [pedidos] (cada uno, de [pedidoDeT05]). */
    fun mesaConPedidos(id: Int, numero: Int, sesionId: Int, vararg pedidos: String): String =
        """
        {
          "id": $id,
          "number": $numero,
          "activeSessionId": $sesionId,
          "activeSession": {
            "id": $sesionId,
            "tableId": $id,
            "orders": ${pedidos.joinToString(",", "[", "]")}
          },
          "isBusy": true
        }
        """.trimIndent()

    /**
     * Una solicitud de cobro (esquema EventoSolicitudDeCobro), en una sola línea: es un elemento de T06 y también el
     * data de su evento. [userId], [amount] y [noTipAmount] van como JSON (con comillas si son texto).
     */
    fun solicitud(
        id: String,
        numeroDeMesa: Int,
        sesionId: Int,
        userId: String = "101",
        amount: String = "1500",
        noTipAmount: String = "1400"
    ): String = listOf(
        "\"id\":\"$id\"",
        "\"userId\":$userId",
        "\"userName\":\"${nombreDeComensal(numeroDeMesa)}\"",
        "\"restaurantId\":\"$RESTAURANTE_1\"",
        "\"tableNumber\":$numeroDeMesa",
        "\"tableSessionId\":$sesionId",
        "\"amount\":$amount",
        "\"noTipAmount\":$noTipAmount",
        "\"method\":\"Cash\"",
        "\"orderIds\":[501]",
        "\"prepaid\":false"
    ).joinToString(separator = ",", prefix = "{", postfix = "}")

    /** El data de [EVENTO_SOLICITUD_QUITADA]. */
    fun dataDeSolicitudQuitada(id: String): String =
        "{\"requestId\":\"$id\",\"restaurantId\":\"$RESTAURANTE_1\"}"

    /** El data de [EVENTO_PEDIDO]: un objeto con `body`, que es otro JSON en un string. */
    fun dataDePedido(pedidoId: Int, numeroDeMesa: Int, sesionId: Int): String {
        val body = buildJsonObject {
            put("orderId", pedidoId)
            put("tableNumber", numeroDeMesa)
            put("tableSessionId", sesionId)
            put("restaurantId", RESTAURANTE_1)
            put("confirmedAt", HORA)
        }
        return buildJsonObject { put("body", body.toString()) }.toString()
    }

    /** Un cobro de T07 (esquema PagoDeSesion), con su comensal y el restaurante. [amount] va como JSON. */
    fun cobroDeT07(id: Int, sesionId: Int, amount: String = "\"1500.00\""): String =
        """
        {
          "id": $id,
          "sessionId": $sesionId,
          "amount": $amount,
          "currency": "ARS",
          "method": "POS",
          "createdAt": "2026-11-19T21:50:00.000Z",
          "prepaid": false,
          "userId": 101,
          "user": {
            "id": 101,
            "email": "${emailDeComensal(1)}",
            "name": "${nombreDeComensal(1)}",
            "restaurant": {
              "id": "$RESTAURANTE_1",
              "mercadoPagoToken": "$MP_TOKEN_FALSO",
              "mercadoPagoRefreshToken": "$MP_REFRESH_FALSO"
            }
          }
        }
        """.trimIndent()

    /** Un evento con el formato del stream. [data] va en una sola línea. */
    fun eventoSse(tipo: String, data: String): String = "event: $tipo\ndata: $data\n\n"

    // ---------- Change tk-09-ordenes (TK-09): ítems, opciones y total de T05 ----------

    /** Un valor elegido de una opción de un ítem (esquema ProductOptionValue). */
    data class ValorDeT05(val id: Int, val descripcion: String)

    /** Una opción elegida de un ítem (esquema OrderProductOption), con sus valores. */
    data class OpcionDeT05(val id: Int, val valores: List<ValorDeT05>)

    private fun textoJson(texto: String?): String = if (texto == null) "null" else "\"$texto\""

    /**
     * Un ítem de un pedido de T05 (esquema OrderProductDetails). Con [producto] nulo, el ítem llega sin
     * producto; [categoria] es la `category` del producto, tal cual (nula, vacía o con espacios).
     */
    fun itemDeT05(
        id: Int,
        cantidad: Int,
        producto: String?,
        categoria: String? = null,
        opciones: List<OpcionDeT05> = emptyList(),
        precio: String = "1000"
    ): String {
        val productoJson = if (producto == null) {
            "null"
        } else {
            listOf(
                "\"id\":${8000 + id}",
                "\"name\":\"$producto\"",
                "\"description\":null",
                "\"deletedSince\":null",
                "\"imageUrl\":null",
                "\"hide\":false",
                "\"price\":\"$precio\"",
                "\"acceptsNotes\":true",
                "\"isVegan\":false",
                "\"glutenFree\":false",
                "\"category\":${textoJson(categoria)}"
            ).joinToString(separator = ",", prefix = "{", postfix = "}")
        }
        val opcionesJson = opciones.joinToString(
            separator = ",",
            prefix = "[",
            postfix = "]"
        ) { elegida ->
            val valores = elegida.valores.joinToString(
                separator = ",",
                prefix = "[",
                postfix = "]"
            ) { valor ->
                "{\"id\":${valor.id},\"description\":\"${valor.descripcion}\",\"limit\":1,\"price\":\"0\"}"
            }
            val opcion =
                "{\"id\":${elegida.id + 5000},\"name\":\"Opción inventada ${elegida.id}\"," +
                    "\"description\":null,\"type\":\"single-choice\",\"limit\":1}"
            "{\"id\":${elegida.id},\"productOption\":$opcion,\"values\":$valores}"
        }
        return listOf(
            "\"id\":$id",
            "\"note\":null",
            "\"product\":$productoJson",
            "\"quantity\":$cantidad",
            "\"quantityPaid\":0",
            "\"selectedOptions\":$opcionesJson"
        ).joinToString(separator = ",", prefix = "{", postfix = "}")
    }

    /** Un pedido de T05 (esquema Order) con sus [items] (cada uno, de [itemDeT05]) y el comensal que lo hizo. */
    fun pedidoConItemsDeT05(
        id: Int,
        estado: String,
        numeroDeMesa: Int,
        vararg items: String
    ): String =
        """
        {
          "id": $id,
          "user": {
            "id": ${100 + numeroDeMesa},
            "email": "${emailDeComensal(numeroDeMesa)}",
            "role": "user",
            "isGuest": false,
            "name": "${nombreDeComensal(numeroDeMesa)}"
          },
          "items": ${items.joinToString(separator = ",", prefix = "[", postfix = "]")},
          "type": "main_course",
          "status": "$estado",
          "createdAt": "2026-11-19T21:35:00.000Z",
          "confirmedAt": "2026-11-19T21:36:00.000Z",
          "sentToKitchenAt": null,
          "canceledAt": null,
          "cancellationReason": null,
          "isPaid": false,
          "paidAt": null
        }
        """.trimIndent()

    /**
     * Una mesa ocupada de T05 (esquema Table) con exactamente [pedidos] (cada uno, de [pedidoConItemsDeT05]) y todo lo
     * que trae la réplica por O4: el restaurante con sus credenciales de cobro y la sesión con sus comensales.
     * [totalJson] va tal cual en el JSON (`"\"6000.00\""` como texto, `"1500"` como número); con null, la sesión
     * llega sin el campo `total`.
     */
    fun mesaConOrdenesDeT05(
        id: Int,
        numero: Int,
        sesionId: Int,
        totalJson: String?,
        vararg pedidos: String
    ): String {
        val restaurante = listOf(
            "\"id\":\"$RESTAURANTE_1\"",
            "\"name\":\"Restaurante Inventado Uno\"",
            "\"mercadoPagoToken\":\"$MP_TOKEN_FALSO\"",
            "\"mercadoPagoRefreshToken\":\"$MP_REFRESH_FALSO\"",
            "\"mercadoPagoUserId\":\"1000000001\"",
            "\"isActive\":true",
            "\"paymentStyle\":\"after-order\"",
            "\"yellowTicketSeconds\":300,\"redTicketSeconds\":600,\"redPulseTicketSeconds\":900"
        ).joinToString(separator = ",", prefix = "{", postfix = "}")
        val email = emailDeComensal(numero)
        val nombre = nombreDeComensal(numero)
        val usuario = "{\"id\":${100 + numero},\"email\":\"$email\",\"role\":\"user\"," +
            "\"isGuest\":false,\"name\":\"$nombre\",\"restaurant\":null}"
        val total = if (totalJson == null) "" else "\"total\": $totalJson,"
        return """
            {
              "id": $id,
              "number": $numero,
              "seats": 4,
              "qrCode": "qr-sintetico-mesa-$numero",
              "restaurant": $restaurante,
              "activeSessionId": $sesionId,
              "activeSession": {
                "id": $sesionId,
                "tableId": $id,
                "amountPaid": "0.00",
                "tips": "0.00",
                $total
                "requestingHelp": false,
                "createdAt": "2026-11-19T21:30:00.000Z",
                "closedAt": null,
                "users": [$usuario],
                "orders": ${pedidos.joinToString(separator = ",", prefix = "[", postfix = "]")}
              },
              "isBusy": true
            }
        """.trimIndent()
    }
}

/** Un registro de diagnóstico real, con el reloj fijo de la hora de referencia, que junta sus líneas en una lista. */
class RegistroEnLista {
    val lineas: MutableList<String> = CopyOnWriteArrayList()
    val registro = RegistroEnLogcat(DatosDePrueba.RELOJ) { lineas.add(it) }
}
