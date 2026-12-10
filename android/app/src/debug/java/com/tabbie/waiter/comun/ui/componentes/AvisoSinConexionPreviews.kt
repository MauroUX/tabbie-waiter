// S-008 · La muestra de AvisoSinConexion (sistema-de-diseno.md, sección 4.9), con el ancho del
// contenido: el lienzo de 960 dp menos los 80 dp de la barra lateral.
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

@Preview
@Composable
fun AvisoSinConexionVisible() {
    Muestra {
        AvisoSinConexion(Modifier.width(880.dp))
    }
}
