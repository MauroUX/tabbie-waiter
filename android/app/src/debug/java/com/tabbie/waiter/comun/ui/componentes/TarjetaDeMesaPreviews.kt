// Change tk-09-ordenes (TK-09) · Las muestras de TarjetaDeMesa, SeccionDePedidos, BloqueDeCategoria y
// FilaDePedido (sistema-de-diseno.md, sección 5.1), como en TK-09: la cabecera del nivel 0 con
// "Mesa N" y los pedidos. Las tarjetas van sobre el fondo de la operación, con el ancho de una columna
// de la grilla a 960 dp (unos 275 dp). Los datos son los de las mesas 1 y 6 del salón de ejemplo.
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Medidas
import com.tabbie.waiter.comun.ui.tema.TabbieTheme

private val anchoDeColumna = Modifier.width(275.dp)

/** Una tarjeta sobre el fondo de la operación, con aire alrededor. */
@Composable
private fun MuestraSobreElFondo(contenido: @Composable () -> Unit) {
    TabbieTheme {
        Box(Modifier.background(Colores.fondo).padding(Medidas.espacio4)) {
            contenido()
        }
    }
}

@Preview
@Composable
fun TarjetaDeMesaConPedidos() {
    MuestraSobreElFondo {
        TarjetaDeMesa(numero = 1, modifier = anchoDeColumna) {
            SeccionDePedidos(sinPedidos = false) {
                BloqueDeCategoria("Bebidas") {
                    FilaDePedido(cantidad = 2, nombre = "Limonada", opciones = null)
                }
                BloqueDeCategoria("Entradas") {
                    FilaDePedido(cantidad = 1, nombre = "Provoleta", opciones = "Con chimichurri")
                }
            }
        }
    }
}

@Preview
@Composable
fun TarjetaDeMesaSinPedidos() {
    MuestraSobreElFondo {
        TarjetaDeMesa(numero = 6, modifier = anchoDeColumna) {
            SeccionDePedidos(sinPedidos = true) {}
        }
    }
}
