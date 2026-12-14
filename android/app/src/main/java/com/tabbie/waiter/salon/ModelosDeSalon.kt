package com.tabbie.waiter.salon

import java.math.BigDecimal
import java.text.Collator
import java.time.Instant
import java.util.Locale

enum class EstadoDePedido { CONFIRMADO, EN_COCINA, CANCELADO }

data class ItemDePedido(
    val id: Int,
    val cantidad: Int,
    val producto: String?,
    val categoria: String?,
    val opciones: List<String> = emptyList()
)

data class Pedido(
    val id: Int,
    val estado: EstadoDePedido,
    val items: List<ItemDePedido> = emptyList(),
    val confirmadoEn: Instant? = null
)

data class Comensales(val cantidad: Int = 0, val nombres: List<String> = emptyList()) {
    /** Sin los nombres: no salen en ningún texto ni registro (DP-84, PA-6). */
    override fun toString(): String = "Comensales(cantidad=$cantidad)"
}

data class Umbrales(val amarillo: Int = 300, val rojo: Int = 420, val rojoParpadeante: Int = 600)

data class MesaActiva(
    val numero: Int,
    val sesionDeMesaId: Int,
    val pedidos: List<Pedido> = emptyList(),
    val total: BigDecimal? = null,
    val comensales: Comensales = Comensales(),
    val pagado: BigDecimal? = null,
    val ocupadaDesde: Instant? = null,
    val pideAyuda: Boolean = false,
    val umbrales: Umbrales = Umbrales()
)

enum class Pestana { PENDIENTES, INGRESADAS }

data class FilaDeOrden(
    val pedidoId: Int,
    val itemId: Int?,
    val cantidad: Int?,
    val producto: String?,
    val opciones: List<String>
)

data class GrupoDeCategoria(val categoria: String?, val filas: List<FilaDeOrden>)

private const val CATEGORIA_OTROS = "Otros"

private fun Pestana.estado(): EstadoDePedido = when (this) {
    Pestana.PENDIENTES -> EstadoDePedido.CONFIRMADO
    Pestana.INGRESADAS -> EstadoDePedido.EN_COCINA
}

/**
 * Los ítems de los pedidos de [pestana] (DP-141): un bloque por categoría sin los espacios de
 * alrededor, en orden alfabético del español, y al final el de "Otros" (`categoria` nula), con los
 * ítems sin categoría o sin producto. Las filas, por id de pedido y de ítem.
 */
fun MesaActiva.gruposEn(pestana: Pestana): List<GrupoDeCategoria> {
    val estado = pestana.estado()
    val colador = Collator.getInstance(Locale.forLanguageTag("es")).apply {
        strength = Collator.PRIMARY
    }
    val filas = pedidos
        .filter { it.estado == estado }
        .sortedBy { it.id }
        .flatMap { pedido ->
            if (pedido.items.isEmpty()) {
                listOf<Pair<String?, FilaDeOrden>>(
                    null to FilaDeOrden(pedido.id, null, null, null, emptyList())
                )
            } else {
                pedido.items.sortedBy { it.id }.map { item ->
                    val categoria = item.producto?.let { item.categoria?.trim() }
                        ?.takeIf { it.isNotEmpty() && colador.compare(it, CATEGORIA_OTROS) != 0 }
                    categoria to
                        FilaDeOrden(pedido.id, item.id, item.cantidad, item.producto, item.opciones)
                }
            }
        }
    val porCategoria = filas.groupBy({ it.first }, { it.second })
    val conNombre = porCategoria.keys.filterNotNull().sortedWith(colador)
    return (conNombre + listOf<String?>(null))
        .mapNotNull { categoria ->
            porCategoria[categoria]?.let { GrupoDeCategoria(categoria, it) }
        }
}

/**
 * Las mesas de [pestana], por número (DP-142): en "Pendientes", las que tienen algún pedido
 * confirmado y las que no tienen ningún pedido vivo; en "Ingresadas", las que tienen alguno en cocina.
 */
fun List<MesaActiva>.mesasEn(pestana: Pestana): List<MesaActiva> = filter { mesa ->
    val hayConfirmado = mesa.pedidos.any { it.estado == EstadoDePedido.CONFIRMADO }
    val hayEnCocina = mesa.pedidos.any { it.estado == EstadoDePedido.EN_COCINA }
    when (pestana) {
        Pestana.PENDIENTES -> hayConfirmado || !hayEnCocina
        Pestana.INGRESADAS -> hayEnCocina
    }
}.sortedBy { it.numero }

sealed interface ResultadoMesas {
    data class Mesas(val mesas: List<MesaActiva>) : ResultadoMesas

    data object SinConexion : ResultadoMesas

    data object Fallida : ResultadoMesas

    data object SinSesion : ResultadoMesas
}

sealed interface EstadoSalon {
    data object Cargando : EstadoSalon

    data class ConMesas(val mesas: List<MesaActiva>) : EstadoSalon

    data object SinMesas : EstadoSalon

    data object Error : EstadoSalon
}
