// Change tk-10-tarjeta-y-cronometro (TK-10) · El salón de ejemplo de docs/design/README.md para los
// @Preview de "Órdenes", "Mandar a cocina" y la tarjeta (design D10): los pedidos de O-04 y O-05 y,
// desde TK-10, los comensales, lo pagado, la ocupación, la ayuda y la demora de cada mesa, como en
// las imágenes, con una hora fija (un segundo par) y los umbrales 600, 1200 y 1800 s. Antes estaba
// copiado en OrdenesPreviews.kt y en MandarACocinaPreviews.kt.
// La demora de cada mesa sale del confirmedAt de sus pedidos: todos llevan la hora fija menos la
// demora de la imagen ("04:12", "24:10", "18:30", "12:05", "21:40" y "1:05:12"). Todo es sintético.
package com.tabbie.waiter.salon

import java.math.BigDecimal
import java.time.Instant

internal object SalonDeMuestra {
    /** La hora de los @Preview: un segundo par, la fase base del nivel 3. */
    val HORA: Instant = Instant.parse("2026-12-08T21:00:00Z")

    val UMBRALES = Umbrales(amarillo = 600, rojo = 1200, rojoParpadeante = 1800)

    /** Lo que trae cada mesa del salón de ejemplo, además de sus pedidos. */
    private class DatosDeLaMesa(
        val nombres: List<String>,
        val total: String,
        val pagado: String,
        val ocupadaHaceSegundos: Long,
        val demoraSegundos: Long?,
        val pideAyuda: Boolean = false
    )

    private val datos = mapOf(
        1 to DatosDeLaMesa(listOf("Gonzalo", "Inés"), "3000", "0", 15 * 60L, 4 * 60 + 12L),
        2 to DatosDeLaMesa(listOf("Carla"), "4000", "3000", 50 * 60L, 24 * 60 + 10L),
        3 to DatosDeLaMesa(
            listOf("Diego", "Elena", "Facundo"),
            "8400",
            "3000",
            65 * 60L,
            18 * 60 + 30L
        ),
        4 to DatosDeLaMesa(
            listOf("Ana", "Beto"),
            "5000",
            "2000",
            25 * 60L,
            12 * 60 + 5L,
            pideAyuda = true
        ),
        5 to DatosDeLaMesa(
            listOf("Mara", "Nico", "Olga", "Pablo"),
            "7200",
            "0",
            40 * 60L,
            21 * 60 + 40L
        ),
        6 to DatosDeLaMesa(listOf("Tomás"), "0", "0", 30L, null),
        7 to DatosDeLaMesa(listOf("Raúl", "Sofía"), "9800", "0", 80 * 60L, 3600 + 5 * 60 + 12L)
    )

    fun item(id: Int, cantidad: Int, producto: String, categoria: String, vararg opciones: String) =
        ItemDePedido(id, cantidad, producto, categoria, opciones.toList())

    fun confirmado(id: Int, vararg items: ItemDePedido) =
        Pedido(id, EstadoDePedido.CONFIRMADO, items.toList())

    fun enCocina(id: Int, vararg items: ItemDePedido) =
        Pedido(id, EstadoDePedido.EN_COCINA, items.toList())

    /**
     * La mesa [numero] del salón de ejemplo con [pedidos], cada uno con el confirmedAt que da la
     * demora de su imagen.
     */
    fun mesa(numero: Int, vararg pedidos: Pedido): MesaActiva {
        val deLaMesa = datos[numero]
        val confirmadoEn = deLaMesa?.demoraSegundos?.let { HORA.minusSeconds(it) }
        return MesaActiva(
            numero = numero,
            sesionDeMesaId = 100 + numero,
            pedidos = pedidos.map { it.copy(confirmadoEn = confirmadoEn) },
            total = deLaMesa?.let { BigDecimal(it.total) },
            comensales = Comensales(
                cantidad = deLaMesa?.nombres?.size ?: 0,
                nombres = deLaMesa?.nombres.orEmpty()
            ),
            pagado = deLaMesa?.let { BigDecimal(it.pagado) },
            ocupadaDesde = deLaMesa?.let { HORA.minusSeconds(it.ocupadaHaceSegundos) },
            pideAyuda = deLaMesa?.pideAyuda ?: false,
            umbrales = UMBRALES
        )
    }

    /**
     * El salón de ejemplo: cada mesa con sus pedidos confirmados (O-04) y los que están en cocina
     * (O-05). La mesa 3 tiene todo en cocina, así que no va en "Pendientes", y la 6 no tiene
     * pedidos.
     */
    val mesas: List<MesaActiva> = listOf(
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

    /** El salón de ejemplo con [reemplazo] en lugar de la mesa de su mismo número. */
    fun conLaMesa(reemplazo: MesaActiva): List<MesaActiva> =
        mesas.map { if (it.numero == reemplazo.numero) reemplazo else it }
}
