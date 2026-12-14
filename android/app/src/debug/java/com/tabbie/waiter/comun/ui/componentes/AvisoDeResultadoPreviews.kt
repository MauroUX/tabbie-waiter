// Change tk-12-mandar-a-cocina (TK-12) · Las muestras del aviso de resultado (design D7 y D10,
// DP-171; guía, sección 4.10), una por estado, con los textos de la hoja de componentes de la guía
// (docs/design/maquetas/componentes.html): en la tarjeta, de error, de éxito y de información, con
// el ancho de una tarjeta; al pie, con el ancho del contenido (960 dp menos los 80 dp de la barra
// lateral), como AvisoSinConexionVisible.
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

private val anchoDeTarjeta = 320.dp
private val anchoDelContenido = 880.dp

@Preview
@Composable
fun AvisoEnTarjetaError() {
    Muestra {
        AvisoEnTarjeta(
            TipoDeAviso.Error,
            "No se pudo cerrar la mesa, y sigue abierta. Puedes volver a intentar.",
            Modifier.width(anchoDeTarjeta)
        )
    }
}

@Preview
@Composable
fun AvisoEnTarjetaExito() {
    Muestra {
        AvisoEnTarjeta(TipoDeAviso.Exito, "Texto del resultado.", Modifier.width(anchoDeTarjeta))
    }
}

@Preview
@Composable
fun AvisoEnTarjetaInformacion() {
    Muestra {
        AvisoEnTarjeta(
            TipoDeAviso.Informacion,
            "Llegó un pedido nuevo durante el envío y quedó en Pendientes.",
            Modifier.width(anchoDeTarjeta)
        )
    }
}

@Preview
@Composable
fun AvisoAlPieVisible() {
    Muestra {
        AvisoAlPie("Pago de Ana confirmado en la mesa 4.", Modifier.width(anchoDelContenido))
    }
}
