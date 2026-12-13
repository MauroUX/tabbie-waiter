package com.tabbie.waiter.cobros

import java.math.BigDecimal
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/** Lee una solicitud de cobro, de T06 o del evento, igual en los dos; null si falta algo obligatorio. */
internal object LectorDeSolicitudes {
    fun leer(elemento: JsonElement): SolicitudDeCobro? {
        val solicitud = elemento as? JsonObject ?: return null
        return SolicitudDeCobro(
            id = texto(solicitud["id"]) ?: return null,
            mesa = entero(solicitud["tableNumber"]) ?: return null,
            sesionDeMesaId = entero(solicitud["tableSessionId"]) ?: return null,
            userId = texto(solicitud["userId"]),
            monto = monto(solicitud["amount"]) ?: return null,
            montoSinPropina = monto(solicitud["noTipAmount"]),
            metodo = texto(solicitud["method"]) ?: return null,
            nombre = texto(solicitud["userName"])
        )
    }

    private fun texto(elemento: JsonElement?): String? = (elemento as? JsonPrimitive)?.contentOrNull

    private fun entero(elemento: JsonElement?): Int? = (elemento as? JsonPrimitive)?.intOrNull

    /** El monto sale del texto del JSON, sin pasar por Double. */
    private fun monto(elemento: JsonElement?): BigDecimal? = texto(elemento)?.let {
        try {
            BigDecimal(it)
        } catch (e: NumberFormatException) {
            null
        }
    }
}
