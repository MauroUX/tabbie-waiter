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
class MesaDeRed(
    val id: Int,
    val number: Int,
    val activeSession: SesionDeMesaDeRed? = null,
    val restaurant: UmbralesDeRed? = null
)

/** Del restaurante de la mesa, solo los tres umbrales (DP-195). */
@Serializable
class UmbralesDeRed(
    val yellowTicketSeconds: Int? = null,
    val redTicketSeconds: Int? = null,
    val redPulseTicketSeconds: Int? = null
)

@Serializable
class SesionDeMesaDeRed(
    val id: Int,
    val orders: List<PedidoDeRed> = emptyList(),
    @Serializable(with = Monto::class) val total: BigDecimal? = null,
    @Serializable(with = Monto::class) val amountPaid: BigDecimal? = null,
    val createdAt: String? = null,
    val requestingHelp: Boolean? = null,
    val users: List<ComensalDeRed> = emptyList()
)

/** Un usuario de la sesión, solo con su nombre: nunca el email (DP-195). */
@Serializable
class ComensalDeRed(val name: String? = null) {
    /** Sin el nombre: no sale en ningún texto ni registro (DP-84, PA-6). */
    override fun toString(): String = "ComensalDeRed"
}

/** Un pedido de T05: sin `note`, `price` ni el usuario, que no se usan o son de O4. */
@Serializable
class PedidoDeRed(
    val id: Int,
    val status: String,
    val items: List<ItemDeRed> = emptyList(),
    val confirmedAt: String? = null
)

@Serializable
class ItemDeRed(
    val id: Int,
    val quantity: Int,
    val product: ProductoDeRed? = null,
    val selectedOptions: List<OpcionElegidaDeRed> = emptyList()
)

@Serializable
class ProductoDeRed(val name: String, val category: String? = null)

@Serializable
class OpcionElegidaDeRed(val id: Int, val values: List<ValorDeOpcionDeRed> = emptyList())

@Serializable
class ValorDeOpcionDeRed(val id: Int, val description: String)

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
