// Change tk-11-inicio-de-sesion (TK-11) · La muestra de AvisoEnBloque en su variante de error
// (sistema-de-diseno.md, sección 4.10; design D5), con el ancho del contenido de la tarjeta del
// inicio de sesión (400 dp menos los 24 dp de relleno de cada lado) y el texto de I-04.
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

@Preview
@Composable
fun AvisoEnBloqueError() {
    Muestra {
        AvisoEnBloque(
            texto = "El email o la contraseña no son correctos.",
            modifier = Modifier.width(352.dp)
        )
    }
}
