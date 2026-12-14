// Change tk-09-ordenes (TK-09) · Los @Preview de "Órdenes" dentro de la navegación principal, uno por
// estado (DP-106, DP-148): a 960 × 600 dp y, para O-01 a O-07 y O-11, también a 1280 × 800 dp (sufijo
// Referencia). Los datos son los del salón de ejemplo de docs/design/README.md.
// Imágenes: O-01 (carga), O-02 (error), O-03 (vacío), ordenes.png (O-04, Pendientes), O-05
// (Ingresadas), O-06 (mesa sin pedidos: solo las mesas 5, 6 y 7, porque un @Preview no se desplaza),
// O-07 (Ingresadas vacía) y O-11 (sin conexión). "Pendientes" vacía con mesas no tiene imagen (guía,
// sección 4.11).
// Change tk-10-tarjeta-y-cronometro (TK-10): las mesas traen los comensales, lo pagado, la
// ocupación, la ayuda y la demora de cada imagen (SalonDeMuestra, compartido con "Mandar a cocina"
// y la tarjeta), y la pantalla recibe la hora fija de los @Preview, así cada tarjeta tiene su
// cabecera completa, su píldora y sus montos (O-05 entre ellas). Sus referencias se graban de nuevo
// con el OK del humano (design D10). La insignia de "Pagos" sigue sin dibujarse: no es de TK-10.
package com.tabbie.waiter.salon

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.tabbie.waiter.NavegacionPrincipal
import com.tabbie.waiter.Seccion
import com.tabbie.waiter.comun.ui.tema.TabbieTheme

private val salonDeEjemplo = SalonDeMuestra.mesas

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
                alVolverACargar = {},
                ahora = { SalonDeMuestra.HORA }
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
