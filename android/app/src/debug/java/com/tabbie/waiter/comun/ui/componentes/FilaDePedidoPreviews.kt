// Change tk-09-ordenes (TK-09) · Las muestras de FilaDePedido (sistema-de-diseno.md, sección 5.1): con
// las opciones elegidas debajo, separadas por " · ", y sin opciones.
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

@Preview
@Composable
fun FilaDePedidoConOpciones() {
    Muestra {
        FilaDePedido(
            cantidad = 1,
            nombre = "Milanesa napolitana",
            opciones = "Con papas fritas · Sin jamón"
        )
    }
}

@Preview
@Composable
fun FilaDePedidoSinOpciones() {
    Muestra {
        FilaDePedido(cantidad = 2, nombre = "Limonada", opciones = null)
    }
}
