// Change tk-10-tarjeta-y-cronometro (TK-10) · Los @Preview de la tarjeta completa de "Órdenes"
// dentro de la navegación principal, uno por estado (design D10, DP-106, DP-148), a 960 × 600 dp y,
// con el sufijo Referencia, a 1280 × 800 dp. Los datos son los del salón de ejemplo
// (SalonDeMuestra), con la hora fija de los @Preview y los umbrales 600, 1200 y 1800 s.
// Imágenes:
// - O-08: "Pendientes" con la tarjeta completa de cada mesa (la mesa 4 con "2 comensales · Ana,
//   Beto", "Pagado $ 2.000,00 de $ 5.000,00", "Ocupada hace 25 min" y "Pide ayuda");
// - O-09: los cuatro niveles, con las tarjetas de las mesas 1 (nivel 0), 4 (nivel 1), 5 (nivel 2) y
//   7 (nivel 3) y otra vez la 7, un segundo después, en la fase alterna, también con "1:05:12"
//   (su hora y su confirmedAt van un segundo más tarde). Como en la maqueta, cada tarjeta muestra un
//   solo pedido y la mesa 4 va sin "Pide ayuda", para que la segunda fila entre. PantallaOrdenes no
//   puede dibujar la misma mesa dos veces con dos horas, así que la grilla se arma acá con
//   TarjetaDeOrdenes, las pestañas (con su import renombrado, porque salon.Pestana es el enum de
//   la pestaña elegida) y "Mandar a cocina";
// - O-10: "Ingresadas" con la mesa 3 saldada ($ 8.400,00 de $ 8.400,00): sin píldora, la cabecera en
//   el nivel 0 y "Ocupada hace 1 h 05 min".
package com.tabbie.waiter.salon

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tabbie.waiter.NavegacionPrincipal
import com.tabbie.waiter.Seccion
import com.tabbie.waiter.comun.ui.componentes.Boton
import com.tabbie.waiter.comun.ui.componentes.FranjaDePestanas
import com.tabbie.waiter.comun.ui.componentes.Pestana as PestanaDeFranja
import com.tabbie.waiter.comun.ui.componentes.VarianteDeBoton
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Medidas
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import com.tabbie.waiter.salon.SalonDeMuestra.confirmado
import com.tabbie.waiter.salon.SalonDeMuestra.enCocina
import com.tabbie.waiter.salon.SalonDeMuestra.item
import java.math.BigDecimal
import java.time.Instant

@Composable
private fun TarjetaDeMuestra(estado: EstadoSalon, pestana: Pestana = Pestana.PENDIENTES) {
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
                ahora = { SalonDeMuestra.HORA }
            )
        }
    }
}

// ---------- O-08 · Tarjeta completa ----------

private val salonCompleto = EstadoSalon.ConMesas(SalonDeMuestra.mesas)

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun OrdenesTarjetaCompleta() {
    TarjetaDeMuestra(salonCompleto)
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun OrdenesTarjetaCompletaReferencia() {
    TarjetaDeMuestra(salonCompleto)
}

// ---------- O-09 · Los cuatro niveles de demora ----------

/** Una tarjeta de O-09: la mesa y la hora con que la dibuja. */
private class TarjetaDeNivel(val mesa: MesaActiva, val ahora: Instant)

private val mesa7DelNivel3 = SalonDeMuestra.mesa(
    7,
    confirmado(701, item(7011, 2, "Tiramisú", "Postres"))
)

private val tarjetasDeNiveles: List<TarjetaDeNivel> = listOf(
    TarjetaDeNivel(
        SalonDeMuestra.mesa(
            1,
            confirmado(101, item(1012, 1, "Provoleta", "Entradas", "Con chimichurri"))
        ),
        SalonDeMuestra.HORA
    ),
    TarjetaDeNivel(
        SalonDeMuestra.mesa(4, confirmado(401, item(4013, 1, "Pollo al verdeo", "Principales")))
            .copy(pideAyuda = false),
        SalonDeMuestra.HORA
    ),
    TarjetaDeNivel(
        SalonDeMuestra.mesa(5, confirmado(501, item(5011, 1, "Agua con gas", "Bebidas"))),
        SalonDeMuestra.HORA
    ),
    TarjetaDeNivel(mesa7DelNivel3, SalonDeMuestra.HORA),
    // La misma mesa un segundo después: segundo impar, la fase alterna, con el mismo tiempo.
    TarjetaDeNivel(
        mesa7DelNivel3.copy(
            pedidos = mesa7DelNivel3.pedidos.map { pedido ->
                pedido.copy(confirmadoEn = pedido.confirmadoEn?.plusSeconds(1))
            },
            ocupadaDesde = mesa7DelNivel3.ocupadaDesde?.plusSeconds(1)
        ),
        SalonDeMuestra.HORA.plusSeconds(1)
    )
)

@Composable
private fun NivelesDeMuestra() {
    TabbieTheme {
        NavegacionPrincipal(
            seccion = Seccion.ORDENES,
            sinConexion = false,
            alElegirSeccion = {}
        ) {
            Column(Modifier.fillMaxSize().background(Colores.fondo)) {
                FranjaDePestanas(Modifier.fillMaxWidth()) {
                    PestanaDeFranja(texto = "Pendientes", activa = true, alTocar = {})
                    PestanaDeFranja(texto = "Ingresadas", activa = false, alTocar = {})
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(264.dp),
                    contentPadding = PaddingValues(Medidas.espacio4),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(tarjetasDeNiveles) { tarjeta ->
                        TarjetaDeOrdenes(
                            mesa = tarjeta.mesa,
                            grupos = tarjeta.mesa.gruposEn(Pestana.PENDIENTES),
                            ahora = { tarjeta.ahora },
                            pie = {
                                Boton(
                                    texto = "Mandar a cocina",
                                    alTocar = {},
                                    variante = VarianteDeBoton.Primario,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun OrdenesNivelesDeDemora() {
    NivelesDeMuestra()
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun OrdenesNivelesDeDemoraReferencia() {
    NivelesDeMuestra()
}

// ---------- O-10 · Mesa saldada ----------

private val conLaMesa3Saldada = EstadoSalon.ConMesas(
    SalonDeMuestra.conLaMesa(
        SalonDeMuestra.mesa(
            3,
            enCocina(
                301,
                item(3011, 3, "Empanada de carne", "Entradas", "Cortada a cuchillo"),
                item(3012, 2, "Bife de chorizo", "Principales", "A punto", "Con puré"),
                item(3013, 1, "Ñoquis de papa", "Principales", "Salsa mixta")
            )
        ).copy(pagado = BigDecimal("8400"))
    )
)

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun OrdenesMesaSaldada() {
    TarjetaDeMuestra(conLaMesa3Saldada, Pestana.INGRESADAS)
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun OrdenesMesaSaldadaReferencia() {
    TarjetaDeMuestra(conLaMesa3Saldada, Pestana.INGRESADAS)
}
