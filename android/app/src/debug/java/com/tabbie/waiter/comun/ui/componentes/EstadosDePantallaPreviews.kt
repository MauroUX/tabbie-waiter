// S-008 · Las muestras de EstadoDeCarga, EstadoDeError y EstadoVacio (sistema-de-diseno.md,
// sección 4.11), en la caja de la hoja de componentes.
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tabbie.waiter.R

private val cajaDeEstado = Modifier.size(300.dp, 260.dp)

@Preview
@Composable
fun EstadoDeCargaMesas() {
    Muestra {
        EstadoDeCarga("Cargando mesas…", cajaDeEstado)
    }
}

@Preview
@Composable
fun EstadoDeErrorMesas() {
    Muestra {
        EstadoDeError(
            titulo = "No se pudieron cargar las mesas",
            linea = "La app vuelve a consultar sola en unos segundos.",
            alVolverACargar = {},
            modifier = cajaDeEstado
        )
    }
}

@Preview
@Composable
fun EstadoVacioMesas() {
    Muestra {
        EstadoVacio(
            icono = R.drawable.ic_receipt_long,
            titulo = "No hay mesas ocupadas",
            linea = "Cuando un comensal ocupe una mesa, aparece acá.",
            modifier = cajaDeEstado
        )
    }
}
