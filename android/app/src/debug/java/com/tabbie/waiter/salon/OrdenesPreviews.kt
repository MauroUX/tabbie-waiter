// Change tk-09-ordenes (TK-09) · Los @Preview de "Órdenes" dentro de la navegación principal, uno por
// estado (DP-106, DP-148): a 960 × 600 dp y, para O-01 a O-07 y O-11, también a 1280 × 800 dp (sufijo
// Referencia). Los datos son los del salón de ejemplo de docs/design/README.md, solo con lo que lleva
// la tarjeta en TK-09: "Mesa N" y los pedidos. Los comensales, los montos, la ayuda, el cronómetro,
// "Mandar a cocina" y la insignia de "Pagos" llegan con TK-10, TK-12 y TK-14.
// Imágenes: O-01 (carga), O-02 (error), O-03 (vacío), ordenes.png (O-04, Pendientes), O-05
// (Ingresadas), O-06 (mesa sin pedidos: solo las mesas 5, 6 y 7, porque un @Preview no se desplaza),
// O-07 (Ingresadas vacía) y O-11 (sin conexión). "Pendientes" vacía con mesas no tiene imagen (guía,
// sección 4.11).
package com.tabbie.waiter.salon

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.tabbie.waiter.NavegacionPrincipal
import com.tabbie.waiter.Seccion
import com.tabbie.waiter.comun.ui.tema.TabbieTheme

private fun item(
    id: Int,
    cantidad: Int,
    producto: String,
    categoria: String,
    vararg opciones: String
) = ItemDePedido(id, cantidad, producto, categoria, opciones.toList())

private fun confirmado(id: Int, vararg items: ItemDePedido) =
    Pedido(id, EstadoDePedido.CONFIRMADO, items.toList())

private fun enCocina(id: Int, vararg items: ItemDePedido) =
    Pedido(id, EstadoDePedido.EN_COCINA, items.toList())

private fun mesa(numero: Int, vararg pedidos: Pedido) =
    MesaActiva(numero = numero, sesionDeMesaId = 100 + numero, pedidos = pedidos.toList())

/**
 * El salón de ejemplo: cada mesa con sus pedidos confirmados (O-04) y los que están en cocina (O-05).
 * La mesa 3 tiene todo en cocina, así que no va en "Pendientes", y la 6 no tiene pedidos.
 */
private val salonDeEjemplo = listOf(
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
            item(4011, 1, "Milanesa napolitana", "Principales", "Con papas fritas", "Sin jamón"),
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

private val conMesas = EstadoSalon.ConMesas(salonDeEjemplo)

/** O-06: solo la segunda fila de "Pendientes", las mesas 5, 6 y 7. */
private val mesasCincoASiete = EstadoSalon.ConMesas(salonDeEjemplo.filter { it.numero in 5..7 })

/** O-07: mesas ocupadas, ninguna con pedidos en cocina (los del salón, sin los de la cocina). */
private val sinPedidosEnCocina = EstadoSalon.ConMesas(
    salonDeEjemplo.map { mesa ->
        mesa.copy(pedidos = mesa.pedidos.filter { it.estado != EstadoDePedido.EN_COCINA })
    }
)

/** "Pendientes" vacía con mesas: solo la mesa 3, con todo en cocina. */
private val soloEnCocina = EstadoSalon.ConMesas(salonDeEjemplo.filter { it.numero == 3 })

@Composable
private fun OrdenesDeMuestra(
    estado: EstadoSalon,
    pestana: Pestana = Pestana.PENDIENTES,
    sinConexion: Boolean = false
) {
    TabbieTheme {
        NavegacionPrincipal(
            seccion = Seccion.ORDENES,
            sinConexion = sinConexion,
            alElegirSeccion = {}
        ) {
            PantallaOrdenes(
                estado = estado,
                pestana = pestana,
                alElegirPestana = {},
                alVolverACargar = {}
            )
        }
    }
}

// ---------- O-01 · Carga ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun OrdenesCarga() {
    OrdenesDeMuestra(EstadoSalon.Cargando)
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun OrdenesCargaReferencia() {
    OrdenesDeMuestra(EstadoSalon.Cargando)
}

// ---------- O-02 · Error ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun OrdenesError() {
    OrdenesDeMuestra(EstadoSalon.Error)
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun OrdenesErrorReferencia() {
    OrdenesDeMuestra(EstadoSalon.Error)
}

// ---------- O-03 · Vacío ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun OrdenesVacio() {
    OrdenesDeMuestra(EstadoSalon.SinMesas)
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun OrdenesVacioReferencia() {
    OrdenesDeMuestra(EstadoSalon.SinMesas)
}

// ---------- O-04 · "Pendientes" con datos ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun OrdenesPendientes() {
    OrdenesDeMuestra(conMesas)
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun OrdenesPendientesReferencia() {
    OrdenesDeMuestra(conMesas)
}

// ---------- O-05 · "Ingresadas" con datos ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun OrdenesIngresadas() {
    OrdenesDeMuestra(conMesas, Pestana.INGRESADAS)
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun OrdenesIngresadasReferencia() {
    OrdenesDeMuestra(conMesas, Pestana.INGRESADAS)
}

// ---------- O-06 · Mesa sin pedidos ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun OrdenesMesaSinPedidos() {
    OrdenesDeMuestra(mesasCincoASiete)
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun OrdenesMesaSinPedidosReferencia() {
    OrdenesDeMuestra(mesasCincoASiete)
}

// ---------- O-07 · "Ingresadas" vacía ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun OrdenesIngresadasVacia() {
    OrdenesDeMuestra(sinPedidosEnCocina, Pestana.INGRESADAS)
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun OrdenesIngresadasVaciaReferencia() {
    OrdenesDeMuestra(sinPedidosEnCocina, Pestana.INGRESADAS)
}

// ---------- O-11 · Sin conexión ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun OrdenesSinConexion() {
    OrdenesDeMuestra(conMesas, sinConexion = true)
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun OrdenesSinConexionReferencia() {
    OrdenesDeMuestra(conMesas, sinConexion = true)
}

// ---------- "Pendientes" vacía con mesas (sin imagen) ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun OrdenesPendientesVacia() {
    OrdenesDeMuestra(soloEnCocina)
}
