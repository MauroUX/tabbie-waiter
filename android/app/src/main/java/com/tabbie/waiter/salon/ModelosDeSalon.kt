package com.tabbie.waiter.salon

enum class EstadoDePedido { CONFIRMADO, EN_COCINA, CANCELADO }

data class Pedido(val id: Int, val estado: EstadoDePedido)

data class MesaActiva(
    val numero: Int,
    val sesionDeMesaId: Int,
    val pedidos: List<Pedido> = emptyList()
)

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

    data object SinConexion : EstadoSalon
}
