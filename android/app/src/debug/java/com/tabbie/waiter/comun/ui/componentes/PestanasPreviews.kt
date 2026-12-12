// Change tk-09-ordenes (TK-09) · Las muestras de FranjaDePestanas y Pestana (sistema-de-diseno.md,
// sección 4.5), con el ancho del contenido: el lienzo de 960 dp menos los 80 dp de la barra lateral.
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

@Composable
private fun PestanasDeMuestra(pendientesActiva: Boolean) {
    Muestra {
        FranjaDePestanas(Modifier.width(880.dp)) {
            Pestana(texto = "Pendientes", activa = pendientesActiva, alTocar = {})
            Pestana(texto = "Ingresadas", activa = !pendientesActiva, alTocar = {})
        }
    }
}

@Preview
@Composable
fun PestanasPendientesActiva() {
    PestanasDeMuestra(pendientesActiva = true)
}

@Preview
@Composable
fun PestanasIngresadasActiva() {
    PestanasDeMuestra(pendientesActiva = false)
}
