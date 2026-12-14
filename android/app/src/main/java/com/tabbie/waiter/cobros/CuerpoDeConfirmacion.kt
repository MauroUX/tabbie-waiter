package com.tabbie.waiter.cobros

import java.math.BigDecimal
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonUnquotedLiteral
import kotlinx.serialization.json.jsonPrimitive

/**
 * El cuerpo de T12 (D3 de TK-15, DP-155, DP-158): sin `order`, `orderIds`, `lineItemIds` ni `sessionId`.
 * Sin [noTipAmount] el campo no va (el cliente no escribe los valores por defecto).
 */
@Serializable
data class CuerpoDeConfirmacion(
    val paymentRequestId: String,
    val userId: Long,
    @Serializable(with = MontoComoNumero::class) val amount: BigDecimal,
    @Serializable(with = MontoComoNumero::class) val noTipAmount: BigDecimal? = null,
    val method: String,
    val prepaid: Boolean
)

/** Un monto como número JSON, escrito desde el texto del BigDecimal, sin pasar por Double. */
object MontoComoNumero : KSerializer<BigDecimal> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("MontoComoNumero", PrimitiveKind.STRING)

    @OptIn(ExperimentalSerializationApi::class)
    override fun serialize(encoder: Encoder, value: BigDecimal) {
        val json = encoder as? JsonEncoder ?: throw SerializationException("Solo se escribe JSON")
        json.encodeJsonElement(JsonUnquotedLiteral(value.toPlainString()))
    }

    override fun deserialize(decoder: Decoder): BigDecimal {
        val json = decoder as? JsonDecoder ?: throw SerializationException("Solo se lee JSON")
        val primitivo: JsonPrimitive = json.decodeJsonElement().jsonPrimitive
        return try {
            BigDecimal(primitivo.content)
        } catch (e: NumberFormatException) {
            throw SerializationException("Monto ilegible")
        }
    }
}
