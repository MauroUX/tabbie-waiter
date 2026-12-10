// S-008 · Las muestras de Etiqueta (sistema-de-diseno.md, sección 4.7).
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.tabbie.waiter.R

@Preview
@Composable
fun EtiquetaNeutra() {
    Muestra {
        Etiqueta("POS")
    }
}

@Preview
@Composable
fun EtiquetaExito() {
    Muestra {
        Etiqueta("Pagado", tipo = TipoDeEtiqueta.Exito, icono = R.drawable.ic_check)
    }
}
