package com.tabbie.waiter.comun.red

import java.math.BigDecimal
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.jsonPrimitive

/** Cuerpo de T01. */
@Serializable
class CuerpoDeCanje(val firebaseIdToken: String)

/** Respuesta de T01, solo con lo que usa la app. */
@Serializable
class RespuestaDeCanje(
    @SerialName("access_token") val accessToken: String,
    val user: UsuarioDeCanje
)

@Serializable
class UsuarioDeCanje(val role: String, val restaurantId: String)

/** Una mesa de T05, solo con lo que usa la app: los campos de O4 no se declaran. */
@Serializable
class MesaDeRed(val id: Int, val number: Int, val activeSession: SesionDeMesaDeRed? = null)

@Serializable
class SesionDeMesaDeRed(val id: Int, val orders: List<PedidoDeRed> = emptyList())

@Serializable
class PedidoDeRed(val id: Int, val status: String)

@Serializable
class CobroDeRed(
    val id: Int,
    @Serializable(with = Monto::class) val amount: BigDecimal,
    val method: String? = null,
    val userId: Int? = null
)

object Monto : KSerializer<BigDecimal> {
    override val descriptor = PrimitiveSerialDescriptor("Monto", PrimitiveKind.STRING)

    /** El monto sale del texto del JSON, nunca de un Double: `1500` y `"1500.00"` dan el mismo valor. */
    override fun deserialize(decoder: Decoder): BigDecimal {
        val texto = if (decoder is JsonDecoder) {
            decoder.decodeJsonElement().jsonPrimitive.content
        } else {
            decoder.decodeString()
        }
        return try {
            BigDecimal(texto)
        } catch (e: NumberFormatException) {
            throw SerializationException("monto ilegible")
        }
    }

    override fun serialize(encoder: Encoder, value: BigDecimal) =
        encoder.encodeString(value.toPlainString())
}
