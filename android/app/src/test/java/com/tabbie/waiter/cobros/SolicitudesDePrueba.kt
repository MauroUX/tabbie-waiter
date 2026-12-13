// Change tk-14-pagos-solicitudes (TK-14) · Constructores de las solicitudes de cobro de los tests de
// "Pagos": el JSON de T06 y del evento in-person-payment-request (esquema EventoSolicitudDeCobro de
// docs/api/openapi.yaml), con userName, y la SolicitudDeCobro que se lee de él, con los ids a la
// vista. A diferencia de DatosDePrueba.solicitud, cada campo se elige, también el nombre y el
// método. Todo es sintético: nombres inventados, correos en example.com y credenciales de mentira.
package com.tabbie.waiter.cobros

import com.tabbie.waiter.DatosDePrueba
import java.math.BigDecimal

object SolicitudesDePrueba {
    /**
     * Una solicitud de T06 o del evento, en una sola línea. [userId], [amount] y [noTipAmount] van
     * como JSON (con comillas si son texto); con null, el campo no va. Con [userName] null, tampoco.
     * Los [extras] son pares "clave":valor ya escritos en JSON, que la app no lee (O4).
     */
    fun json(
        id: String,
        mesa: Int,
        sesion: Int,
        userId: String? = "101",
        userName: String? = null,
        amount: String = "1500",
        noTipAmount: String? = "1500",
        method: String = "Cash",
        extras: List<String> = emptyList()
    ): String = buildList {
        add("\"id\":\"$id\"")
        if (userId != null) add("\"userId\":$userId")
        if (userName != null) add("\"userName\":\"$userName\"")
        add("\"restaurantId\":\"${DatosDePrueba.RESTAURANTE_1}\"")
        add("\"tableNumber\":$mesa")
        add("\"tableSessionId\":$sesion")
        add("\"amount\":$amount")
        if (noTipAmount != null) add("\"noTipAmount\":$noTipAmount")
        add("\"method\":\"$method\"")
        add("\"orderIds\":[501]")
        add("\"prepaid\":false")
        addAll(extras)
    }.joinToString(separator = ",", prefix = "{", postfix = "}")

    /** La SolicitudDeCobro, con los montos y el método elegidos. */
    fun solicitud(
        id: String,
        mesa: Int,
        sesion: Int,
        userId: String? = "101",
        nombre: String? = null,
        monto: String = "1500",
        montoSinPropina: String? = "1500",
        metodo: String = "Cash"
    ): SolicitudDeCobro = SolicitudDeCobro(
        id = id,
        mesa = mesa,
        sesionDeMesaId = sesion,
        userId = userId,
        monto = BigDecimal(monto),
        montoSinPropina = montoSinPropina?.let { BigDecimal(it) },
        metodo = metodo,
        nombre = nombre
    )
}
