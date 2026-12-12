// Change tk-09-ordenes (TK-09) · Constructores de las mesas de "Órdenes" para los tests locales: ítems,
// pedidos en cada estado y mesas, con los ids a la vista, y el salón de ejemplo de O-04 y O-05
// (docs/design/README.md), el mismo de los @Preview. Todo es sintético.
package com.tabbie.waiter.salon

object MesasDePrueba {
    fun item(
        id: Int,
        cantidad: Int,
        producto: String?,
        categoria: String?,
        vararg opciones: String
    ): ItemDePedido = ItemDePedido(id, cantidad, producto, categoria, opciones.toList())

    fun confirmado(id: Int, vararg items: ItemDePedido): Pedido =
        Pedido(id, EstadoDePedido.CONFIRMADO, items.toList())

    fun enCocina(id: Int, vararg items: ItemDePedido): Pedido =
        Pedido(id, EstadoDePedido.EN_COCINA, items.toList())

    fun cancelado(id: Int, vararg items: ItemDePedido): Pedido =
        Pedido(id, EstadoDePedido.CANCELADO, items.toList())

    /** Una mesa ocupada, con la sesión 100 + [numero]. */
    fun mesa(numero: Int, vararg pedidos: Pedido): MesaActiva =
        MesaActiva(numero = numero, sesionDeMesaId = 100 + numero, pedidos = pedidos.toList())

    /**
     * El salón de ejemplo de O-04 ("Pendientes") y O-05 ("Ingresadas") en una sola lista: cada mesa
     * trae sus pedidos confirmados y los que están en cocina. La mesa 3 tiene todo en cocina y la 6
     * no tiene pedidos.
     */
    val salonDeEjemplo: List<MesaActiva> = listOf(
        mesa(
            1,
            confirmado(
                101,
                item(1011, 2, "Limonada", "Bebidas"),
                item(1012, 1, "Provoleta", "Entradas", "Con chimichurri")
            )
        ),
        mesa(
            2,
            confirmado(201, item(2011, 1, "Flan casero", "Postres", "Con dulce de leche")),
            enCocina(202, item(2021, 1, "Milanesa napolitana", "Principales", "Con papas fritas"))
        ),
        mesa(
            3,
            enCocina(
                301,
                item(3011, 3, "Empanada de carne", "Entradas", "Cortada a cuchillo"),
                item(3012, 2, "Bife de chorizo", "Principales", "A punto", "Con puré"),
                item(3013, 1, "Ñoquis de papa", "Principales", "Salsa mixta")
            )
        ),
        mesa(
            4,
            confirmado(
                401,
                item(
                    4011,
                    1,
                    "Milanesa napolitana",
                    "Principales",
                    "Con papas fritas",
                    "Sin jamón"
                ),
                item(4012, 1, "Ravioles de ricota", "Principales", "Salsa fileto"),
                item(4013, 1, "Pollo al verdeo", "Principales")
            ),
            enCocina(402, item(4021, 2, "Bastones de muzzarella", "Entradas"))
        ),
        mesa(
            5,
            confirmado(501, item(5011, 1, "Agua con gas", "Bebidas")),
            enCocina(502, item(5021, 1, "Bife de chorizo", "Principales", "Jugoso"))
        ),
        mesa(6),
        mesa(
            7,
            confirmado(701, item(7011, 2, "Tiramisú", "Postres")),
            enCocina(702, item(7021, 2, "Ravioles de ricota", "Principales"))
        )
    )
}
