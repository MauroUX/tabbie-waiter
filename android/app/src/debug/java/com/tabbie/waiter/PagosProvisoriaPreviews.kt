// Change tk-09-ordenes (TK-09) · El @Preview de "Pagos" provisoria (design D6, DP-147), dentro de la
// navegación principal con "Pagos" activa, a 960 × 600 dp. No tiene imagen: TK-14 la reemplaza por
// P-01 a P-04.
package com.tabbie.waiter

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.tabbie.waiter.comun.ui.tema.TabbieTheme

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun PagosProvisoriaActiva() {
    TabbieTheme {
        NavegacionPrincipal(seccion = Seccion.PAGOS, sinConexion = false, alElegirSeccion = {}) {
            PagosProvisoria()
        }
    }
}
