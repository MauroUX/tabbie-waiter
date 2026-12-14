// Change tk-12-mandar-a-cocina (TK-12) · Los @Preview de "Mandar a cocina" dentro de la navegación
// principal, uno por estado (design D10, DP-106, DP-174), a 960 × 600 dp y, con el sufijo
// Referencia, a 1280 × 800 dp (DP-148). Los datos son los del salón de ejemplo de
// docs/design/README.md (copiado de OrdenesPreviews.kt, donde es privado), solo con lo que la
// tarjeta tiene hoy: "Mesa N", los pedidos, el botón y el aviso. La cabecera con el cronómetro y
// los comensales, los montos y la ayuda llegan con TK-10.
// Imágenes:
// - O-12: "Pendientes" sin la mesa 4, que mandó todo a cocina, con el aviso al pie;
// - O-12b: "Ingresadas", con los pedidos de la mesa 4 en cocina;
// - O-13: la mesa 4 con el envío en curso ("Mandando…");
// - O-14: la mesa 4 con el envío fallido, "Actualizando…" y el aviso de error;
// - O-15: la mesa 4 a medias, con los Ravioles de ricota todavía confirmados y "1 pedido no se
//   mandó a cocina.";
// - O-16: la mesa 4 con un pedido que llegó durante el envío (1 × Agua sin gas) y el aviso de
//   información.
// En O-13 a O-16 la maqueta tiene la grilla desplazada hasta el pie de la mesa 4; un @Preview no se
// desplaza.
package com.tabbie.waiter.salon

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.tabbie.waiter.NavegacionPrincipal
import com.tabbie.waiter.R
import com.tabbie.waiter.Seccion
import com.tabbie.waiter.comun.acciones.Aviso
import com.tabbie.waiter.comun.acciones.EstadoDeAccion
import com.tabbie.waiter.comun.acciones.Texto
import com.tabbie.waiter.comun.ui.componentes.TipoDeAviso
import com.tabbie.waiter.comun.ui.tema.TabbieTheme

private fun itemDelEnvio(
    id: Int,
    cantidad: Int,
    producto: String,
    categoria: String,
    vararg opciones: String
) = ItemDePedido(id, cantidad, producto, categoria, opciones.toList())

private fun confirmadoDelEnvio(id: Int, vararg items: ItemDePedido) =
    Pedido(id, EstadoDePedido.CONFIRMADO, items.toList())

private fun enCocinaDelEnvio(id: Int, vararg items: ItemDePedido) =
    Pedido(id, EstadoDePedido.EN_COCINA, items.toList())

private fun mesaDelEnvio(numero: Int, vararg pedidos: Pedido) =
    MesaActiva(numero = numero, sesionDeMesaId = 100 + numero, pedidos = pedidos.toList())

private val milanesa = itemDelEnvio(
    4011,
    1,
    "Milanesa napolitana",
    "Principales",
    "Con papas fritas",
    "Sin jamón"
)
private val ravioles = itemDelEnvio(4012, 1, "Ravioles de ricota", "Principales", "Salsa fileto")
private val pollo = itemDelEnvio(4013, 1, "Pollo al verdeo", "Principales")
private val bastones = enCocinaDelEnvio(
    402,
    itemDelEnvio(4021, 2, "Bastones de muzzarella", "Entradas")
)

/** El salón de ejemplo de O-04 y O-05, con [mesa4] en lugar de la mesa 4. */
private fun salonDelEnvio(mesa4: MesaActiva) = EstadoSalon.ConMesas(
    listOf(
        mesaDelEnvio(
            1,
            confirmadoDelEnvio(
                101,
                itemDelEnvio(1011, 2, "Limonada", "Bebidas"),
                itemDelEnvio(1012, 1, "Provoleta", "Entradas", "Con chimichurri")
            )
        ),
        mesaDelEnvio(
            2,
            confirmadoDelEnvio(
                201,
                itemDelEnvio(2011, 1, "Flan casero", "Postres", "Con dulce de leche")
            ),
            enCocinaDelEnvio(
                202,
                itemDelEnvio(2021, 1, "Milanesa napolitana", "Principales", "Con papas fritas")
            )
        ),
        mesaDelEnvio(
            3,
            enCocinaDelEnvio(
                301,
                itemDelEnvio(3011, 3, "Empanada de carne", "Entradas", "Cortada a cuchillo"),
                itemDelEnvio(3012, 2, "Bife de chorizo", "Principales", "A punto", "Con puré"),
                itemDelEnvio(3013, 1, "Ñoquis de papa", "Principales", "Salsa mixta")
            )
        ),
        mesa4,
        mesaDelEnvio(
            5,
            confirmadoDelEnvio(501, itemDelEnvio(5011, 1, "Agua con gas", "Bebidas")),
            enCocinaDelEnvio(
                502,
                itemDelEnvio(5021, 1, "Bife de chorizo", "Principales", "Jugoso")
            )
        ),
        mesaDelEnvio(6),
        mesaDelEnvio(
            7,
            confirmadoDelEnvio(701, itemDelEnvio(7011, 2, "Tiramisú", "Postres")),
            enCocinaDelEnvio(
                702,
                itemDelEnvio(7021, 2, "Ravioles de ricota", "Principales")
            )
        )
    )
)

/** La mesa 4 del salón de ejemplo, con sus tres platos confirmados. */
private val conLaMesa4Confirmada = salonDelEnvio(
    mesaDelEnvio(4, confirmadoDelEnvio(401, milanesa, ravioles, pollo), bastones)
)

/** O-12 y O-12b: la mesa 4 mandó todo a cocina. */
private val conLaMesa4EnCocina = salonDelEnvio(
    mesaDelEnvio(4, enCocinaDelEnvio(401, milanesa, ravioles, pollo), bastones)
)

/** O-15: de la mesa 4, los Ravioles siguen confirmados y lo demás está en cocina. */
private val conLosRavioles = salonDelEnvio(
    mesaDelEnvio(
        4,
        enCocinaDelEnvio(411, milanesa),
        confirmadoDelEnvio(412, ravioles),
        enCocinaDelEnvio(413, pollo),
        bastones
    )
)

/** O-16: la mesa 4 mandó todo, y llegó 1 × Agua sin gas durante el envío. */
private val conElAgua = salonDelEnvio(
    mesaDelEnvio(
        4,
        enCocinaDelEnvio(401, milanesa, ravioles, pollo),
        bastones,
        confirmadoDelEnvio(403, itemDelEnvio(4031, 1, "Agua sin gas", "Bebidas"))
    )
)

private val terminado = Aviso.AlPie(Texto.Simple(R.string.cocina_terminado, listOf(4)))
private val fallido = Aviso.EnTarjeta(TipoDeAviso.Error, Texto.Simple(R.string.cocina_fallido))
private val aMedias = Aviso.EnTarjeta(
    TipoDeAviso.Error,
    Texto.Plural(R.plurals.cocina_a_medias, 1, listOf(1))
)
private val llegoUnPedido =
    Aviso.EnTarjeta(TipoDeAviso.Informacion, Texto.Simple(R.string.cocina_llego_pedido))

@Composable
private fun EnvioDeMuestra(
    estado: EstadoSalon,
    pestana: Pestana = Pestana.PENDIENTES,
    envios: Map<Int, EstadoDeAccion> = emptyMap(),
    avisos: Map<Int, Aviso.EnTarjeta> = emptyMap(),
    avisoAlPie: Aviso.AlPie? = null
) {
    TabbieTheme {
        NavegacionPrincipal(
            seccion = Seccion.ORDENES,
            sinConexion = false,
            alElegirSeccion = {}
        ) {
            PantallaOrdenes(
                estado = estado,
                pestana = pestana,
                alElegirPestana = {},
                alVolverACargar = {},
                envios = envios,
                avisos = avisos,
                avisoAlPie = avisoAlPie,
                alMandarACocina = {}
            )
        }
    }
}

// ---------- O-12 · Terminado, en "Pendientes" ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun OrdenesEnvioTerminado() {
    EnvioDeMuestra(conLaMesa4EnCocina, avisoAlPie = terminado)
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun OrdenesEnvioTerminadoReferencia() {
    EnvioDeMuestra(conLaMesa4EnCocina, avisoAlPie = terminado)
}

// ---------- O-12b · Terminado, en "Ingresadas" ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun OrdenesEnvioTerminadoIngresadas() {
    EnvioDeMuestra(conLaMesa4EnCocina, Pestana.INGRESADAS)
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun OrdenesEnvioTerminadoIngresadasReferencia() {
    EnvioDeMuestra(conLaMesa4EnCocina, Pestana.INGRESADAS)
}

// ---------- O-13 · En curso ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun OrdenesEnvioEnCurso() {
    EnvioDeMuestra(conLaMesa4Confirmada, envios = mapOf(4 to EstadoDeAccion.EnCurso))
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun OrdenesEnvioEnCursoReferencia() {
    EnvioDeMuestra(conLaMesa4Confirmada, envios = mapOf(4 to EstadoDeAccion.EnCurso))
}

// ---------- O-14 · Fallido ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun OrdenesEnvioFallido() {
    EnvioDeMuestra(
        conLaMesa4Confirmada,
        envios = mapOf(4 to EstadoDeAccion.Actualizando),
        avisos = mapOf(4 to fallido)
    )
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun OrdenesEnvioFallidoReferencia() {
    EnvioDeMuestra(
        conLaMesa4Confirmada,
        envios = mapOf(4 to EstadoDeAccion.Actualizando),
        avisos = mapOf(4 to fallido)
    )
}

// ---------- O-15 · A medias ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun OrdenesEnvioAMedias() {
    EnvioDeMuestra(conLosRavioles, avisos = mapOf(4 to aMedias))
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun OrdenesEnvioAMediasReferencia() {
    EnvioDeMuestra(conLosRavioles, avisos = mapOf(4 to aMedias))
}

// ---------- O-16 · Pedido que llegó durante el envío ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun OrdenesPedidoDuranteElEnvio() {
    EnvioDeMuestra(conElAgua, avisos = mapOf(4 to llegoUnPedido))
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun OrdenesPedidoDuranteElEnvioReferencia() {
    EnvioDeMuestra(conElAgua, avisos = mapOf(4 to llegoUnPedido))
}
