// Change tk-09-ordenes (TK-09) · Las reglas de "Órdenes" en Salón, sin pantalla ni red: qué mesa va en
// cada pestaña (mesasEn, DP-142) y cómo se agrupan y ordenan sus pedidos (gruposEn, DP-140 y DP-141).
// Son funciones puras sobre el dominio.
// Cubre: HU-02.c2 (las mesas en orden, los bloques por categoría en español, "Otros" al final y el
// orden estable con T05 en otro orden), HU-02.c3 (cada estado en su pestaña, los cancelados en
// ninguna), HU-02.h1 (sin pedidos o todos cancelados), HU-02.h2 (la mesa 3 solo en cocina y la 6 sin
// pedidos), y los bordes: un confirmado o ninguno; todos cancelados o uno vivo; la categoría nula,
// vacía o en blanco, o con nombre; y el producto nulo o presente.
package com.tabbie.waiter.salon

import com.tabbie.waiter.salon.MesasDePrueba.cancelado
import com.tabbie.waiter.salon.MesasDePrueba.confirmado
import com.tabbie.waiter.salon.MesasDePrueba.enCocina
import com.tabbie.waiter.salon.MesasDePrueba.item
import com.tabbie.waiter.salon.MesasDePrueba.mesa
import org.junit.Assert.assertEquals
import org.junit.Test

class ReglasDeOrdenesTest {
    private val pendientes = Pestana.PENDIENTES
    private val ingresadas = Pestana.INGRESADAS
    private val sinGrupos = emptyList<GrupoDeCategoria>()
    private val ninguna = emptyList<Int>()

    private fun numerosEn(mesas: List<MesaActiva>, pestana: Pestana) =
        mesas.mesasEn(pestana).map { it.numero }

    private fun fila(
        pedidoId: Int,
        itemId: Int,
        cantidad: Int,
        producto: String?,
        vararg opciones: String
    ) = FilaDeOrden(pedidoId, itemId, cantidad, producto, opciones.toList())

    private fun grupo(categoria: String?, vararg filas: FilaDeOrden) =
        GrupoDeCategoria(categoria, filas.toList())

    // ---------- HU-02.c2 ----------

    @Test
    fun `HU-02_c2 · las mesas con confirmados van en Pendientes por número`() {
        // Las libres (3 y 5) no llegan al Salón: no son MesaActiva. Las ocupadas, en otro orden.
        val mesas = listOf(
            mesa(4, confirmado(401, item(4011, 1, "Pollo al verdeo", "Principales"))),
            mesa(1, confirmado(101, item(1011, 2, "Limonada", "Bebidas"))),
            mesa(2, confirmado(201, item(2011, 1, "Flan casero", "Postres")))
        )

        assertEquals(listOf(1, 2, 4), numerosEn(mesas, pendientes))
    }

    @Test
    fun `HU-02_c2 · la mesa 1 tiene un bloque Bebidas y después uno Entradas`() {
        // El pedido de Entradas llegó primero: el orden es el de la categoría, no el de llegada.
        val mesa1 = mesa(
            1,
            confirmado(601, item(7001, 1, "Provoleta", "Entradas", "Con chimichurri")),
            confirmado(602, item(7002, 2, "Limonada", "Bebidas"))
        )

        assertEquals(
            listOf(
                grupo("Bebidas", fila(602, 7002, 2, "Limonada")),
                grupo("Entradas", fila(601, 7001, 1, "Provoleta", "Con chimichurri"))
            ),
            mesa1.gruposEn(pendientes)
        )
    }

    @Test
    fun `HU-02_c2 · las categorías van en orden del español, sin mayúsculas ni tildes`() {
        // Con el orden de String, o sin distinguir mayúsculas, "árabes" iría al final.
        val mesa1 = mesa(
            1,
            confirmado(
                601,
                item(7001, 1, "Ravioles de ricota", "Principales"),
                item(7002, 1, "Provoleta", "entradas"),
                item(7003, 1, "Limonada", "Bebidas"),
                item(7004, 1, "Falafel", "árabes")
            )
        )

        assertEquals(
            listOf("árabes", "Bebidas", "entradas", "Principales"),
            mesa1.gruposEn(pendientes).map { it.categoria }
        )
    }

    @Test
    fun `HU-02_c2 · la categoría se agrupa sin los espacios de alrededor`() {
        val mesa1 = mesa(
            1,
            confirmado(601, item(7001, 1, "Flan casero", "  Postres ")),
            confirmado(602, item(7002, 2, "Tiramisú", "Postres"))
        )

        assertEquals(
            listOf(
                grupo("Postres", fila(601, 7001, 1, "Flan casero"), fila(602, 7002, 2, "Tiramisú"))
            ),
            mesa1.gruposEn(pendientes)
        )
    }

    @Test
    fun `HU-02_c2 · sin categoría o sin producto, el ítem va en Otros, al final`() {
        val mesa1 = mesa(
            1,
            confirmado(
                601,
                item(7005, 1, null, null),
                item(7002, 1, "Pan de campo", null),
                item(7001, 1, "Provoleta", "Entradas")
            ),
            confirmado(602, item(7010, 2, "Limonada", "Bebidas"))
        )

        assertEquals(
            listOf(
                grupo("Bebidas", fila(602, 7010, 2, "Limonada")),
                grupo("Entradas", fila(601, 7001, 1, "Provoleta")),
                grupo(null, fila(601, 7002, 1, "Pan de campo"), fila(601, 7005, 1, null))
            ),
            mesa1.gruposEn(pendientes)
        )
    }

    @Test
    fun `HU-02_c2 · con T05 en otro orden, las mesas, los bloques y las filas no cambian`() {
        val provoleta = item(7001, 1, "Provoleta", "Entradas", "Con chimichurri")
        val empanada = item(7002, 2, "Empanada de carne", "Entradas")
        val limonada = item(7003, 2, "Limonada", "Bebidas")
        val agua = item(7004, 1, "Agua mineral", "Bebidas")
        val enOrden = listOf(
            mesa(
                1,
                confirmado(601, provoleta, empanada),
                confirmado(602, limonada),
                confirmado(603, agua)
            ),
            mesa(2, confirmado(604, item(7005, 1, "Flan casero", "Postres"))),
            mesa(4, confirmado(605, item(7006, 1, "Pollo al verdeo", "Principales")))
        )
        val desordenadas = listOf(
            enOrden[2],
            mesa(
                1,
                confirmado(603, agua),
                confirmado(602, limonada),
                confirmado(601, empanada, provoleta)
            ),
            enOrden[1]
        )
        val esperados = listOf(
            grupo("Bebidas", fila(602, 7003, 2, "Limonada"), fila(603, 7004, 1, "Agua mineral")),
            grupo(
                "Entradas",
                fila(601, 7001, 1, "Provoleta", "Con chimichurri"),
                fila(601, 7002, 2, "Empanada de carne")
            )
        )

        assertEquals(listOf(1, 2, 4), numerosEn(enOrden, pendientes))
        assertEquals(listOf(1, 2, 4), numerosEn(desordenadas, pendientes))
        assertEquals(esperados, enOrden[0].gruposEn(pendientes))
        assertEquals(esperados, desordenadas[1].gruposEn(pendientes))
    }

    @Test
    fun `HU-02_c2 · una fila por ítem, sin juntar ítems iguales de pedidos distintos`() {
        val mesa1 = mesa(
            1,
            confirmado(601, item(7001, 1, "Limonada", "Bebidas")),
            confirmado(602, item(7002, 1, "Limonada", "Bebidas"))
        )

        assertEquals(
            listOf(
                grupo("Bebidas", fila(601, 7001, 1, "Limonada"), fila(602, 7002, 1, "Limonada"))
            ),
            mesa1.gruposEn(pendientes)
        )
    }

    // ---------- HU-02.c3 ----------

    @Test
    fun `HU-02_c3 · confirmed solo en Pendientes, in_kitchen solo en Ingresadas`() {
        val mesa2 = mesa(
            2,
            confirmado(621, item(7021, 1, "Flan casero", "Postres")),
            enCocina(622, item(7022, 1, "Milanesa napolitana", "Principales")),
            cancelado(623, item(7023, 1, "Agua mineral", "Bebidas"))
        )

        // El cancelado (Agua mineral) no está en ninguna de las dos.
        assertEquals(listOf(2), numerosEn(listOf(mesa2), pendientes))
        assertEquals(
            listOf(grupo("Postres", fila(621, 7021, 1, "Flan casero"))),
            mesa2.gruposEn(pendientes)
        )
        assertEquals(listOf(2), numerosEn(listOf(mesa2), ingresadas))
        assertEquals(
            listOf(grupo("Principales", fila(622, 7022, 1, "Milanesa napolitana"))),
            mesa2.gruposEn(ingresadas)
        )
    }

    // ---------- HU-02.h1 ----------

    @Test
    fun `HU-02_h1 · sin pedidos, la mesa va en Pendientes sin bloques y no en Ingresadas`() {
        val mesa6 = mesa(6)

        assertEquals(listOf(6), numerosEn(listOf(mesa6), pendientes))
        assertEquals(sinGrupos, mesa6.gruposEn(pendientes))
        assertEquals(ninguna, numerosEn(listOf(mesa6), ingresadas))
    }

    @Test
    fun `HU-02_h1 · con todos sus pedidos cancelados, la mesa cuenta como sin pedidos`() {
        val mesa7 = mesa(
            7,
            cancelado(771, item(7071, 1, "Agua mineral", "Bebidas")),
            cancelado(772, item(7072, 1, "Provoleta", "Entradas"))
        )

        assertEquals(listOf(7), numerosEn(listOf(mesa7), pendientes))
        assertEquals(sinGrupos, mesa7.gruposEn(pendientes))
        assertEquals(ninguna, numerosEn(listOf(mesa7), ingresadas))
        assertEquals(sinGrupos, mesa7.gruposEn(ingresadas))
    }

    // ---------- HU-02.h2 ----------

    private val mesa3SoloEnCocina = mesa(
        3,
        enCocina(631, item(7031, 3, "Empanada de carne", "Entradas", "Cortada a cuchillo")),
        enCocina(632, item(7032, 2, "Bife de chorizo", "Principales", "A punto", "Con puré"))
    )

    @Test
    fun `HU-02_h2 · la mesa 3, solo en cocina, en Ingresadas, y la 6, en Pendientes`() {
        val mesas = listOf(mesa3SoloEnCocina, mesa(6))

        assertEquals(listOf(6), numerosEn(mesas, pendientes))
        assertEquals(listOf(3), numerosEn(mesas, ingresadas))
        assertEquals(sinGrupos, mesa3SoloEnCocina.gruposEn(pendientes))
        assertEquals(
            listOf(
                grupo("Entradas", fila(631, 7031, 3, "Empanada de carne", "Cortada a cuchillo")),
                grupo("Principales", fila(632, 7032, 2, "Bife de chorizo", "A punto", "Con puré"))
            ),
            mesa3SoloEnCocina.gruposEn(ingresadas)
        )
    }

    @Test
    fun `HU-02_h2 · solo la mesa 3 deja Pendientes sin mesas, y solo la 6, Ingresadas`() {
        assertEquals(ninguna, numerosEn(listOf(mesa3SoloEnCocina), pendientes))
        assertEquals(ninguna, numerosEn(listOf(mesa(6)), ingresadas))
        // Control positivo: cada una sí va en la otra pestaña.
        assertEquals(listOf(3), numerosEn(listOf(mesa3SoloEnCocina), ingresadas))
        assertEquals(listOf(6), numerosEn(listOf(mesa(6)), pendientes))
    }

    // ---------- Bordes ----------

    @Test
    fun `Borde de Pendientes · con un confirmed, la mesa va en Pendientes`() {
        val mesa1 = mesa(1, confirmado(601, item(7001, 1, "Provoleta", "Entradas")))

        assertEquals(listOf(1), numerosEn(listOf(mesa1), pendientes))
        assertEquals(
            listOf(grupo("Entradas", fila(601, 7001, 1, "Provoleta"))),
            mesa1.gruposEn(pendientes)
        )
    }

    @Test
    fun `Borde de Pendientes · sin confirmed y con uno en cocina, la mesa no va`() {
        val mesa1 = mesa(1, enCocina(601, item(7001, 1, "Provoleta", "Entradas")))

        assertEquals(ninguna, numerosEn(listOf(mesa1), pendientes))
        // Control positivo: va en Ingresadas.
        assertEquals(listOf(1), numerosEn(listOf(mesa1), ingresadas))
    }

    @Test
    fun `Borde de pedidos vivos · todos cancelados, en Pendientes sin bloques`() {
        val mesa1 = mesa(1, cancelado(601, item(7001, 1, "Provoleta", "Entradas")))

        assertEquals(listOf(1), numerosEn(listOf(mesa1), pendientes))
        assertEquals(sinGrupos, mesa1.gruposEn(pendientes))
        assertEquals(ninguna, numerosEn(listOf(mesa1), ingresadas))
    }

    @Test
    fun `Borde de pedidos vivos · uno en cocina entre cancelados, no va en Pendientes`() {
        val mesa1 = mesa(
            1,
            cancelado(601, item(7001, 1, "Provoleta", "Entradas")),
            enCocina(602, item(7002, 1, "Milanesa napolitana", "Principales"))
        )

        assertEquals(ninguna, numerosEn(listOf(mesa1), pendientes))
        assertEquals(listOf(1), numerosEn(listOf(mesa1), ingresadas))
        assertEquals(
            listOf(grupo("Principales", fila(602, 7002, 1, "Milanesa napolitana"))),
            mesa1.gruposEn(ingresadas)
        )
    }

    @Test
    fun `Borde de categoría · nula, vacía o en blanco, el ítem va en Otros`() {
        val mesa1 = mesa(
            1,
            confirmado(
                601,
                item(7001, 1, "Pan de campo", null),
                item(7002, 1, "Soda", ""),
                item(7003, 1, "Hielo", "   ")
            )
        )

        assertEquals(
            listOf(
                grupo(
                    null,
                    fila(601, 7001, 1, "Pan de campo"),
                    fila(601, 7002, 1, "Soda"),
                    fila(601, 7003, 1, "Hielo")
                )
            ),
            mesa1.gruposEn(pendientes)
        )
    }

    @Test
    fun `Borde de categoría · con nombre, el ítem va en su bloque`() {
        val mesa1 = mesa(1, confirmado(601, item(7001, 1, "Provoleta", "Entradas")))

        assertEquals(
            listOf(grupo("Entradas", fila(601, 7001, 1, "Provoleta"))),
            mesa1.gruposEn(pendientes)
        )
    }

    @Test
    fun `Borde de producto · sin producto, la fila va en Otros sin nombre`() {
        val mesa1 = mesa(1, confirmado(601, item(7001, 2, null, null)))

        assertEquals(listOf(grupo(null, fila(601, 7001, 2, null))), mesa1.gruposEn(pendientes))
    }

    @Test
    fun `Borde de producto · con producto, la fila lleva su nombre en su bloque`() {
        val mesa1 = mesa(1, confirmado(601, item(7001, 2, "Limonada", "Bebidas")))

        assertEquals(
            listOf(grupo("Bebidas", fila(601, 7001, 2, "Limonada"))),
            mesa1.gruposEn(pendientes)
        )
    }
}
