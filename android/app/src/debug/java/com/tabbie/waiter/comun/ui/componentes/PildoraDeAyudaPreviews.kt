// Change tk-10-tarjeta-y-cronometro (TK-10) · La muestra de PildoraDeAyuda (sistema-de-diseno.md,
// sección 5.3; design D8): "Pide ayuda" sobre la superficie de la tarjeta, como en O-08. En el
// lote 1 solo se muestra, así que tiene un solo estado.
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

@Preview
@Composable
fun PildoraDeAyudaVisible() {
    Muestra {
        PildoraDeAyuda()
    }
}
