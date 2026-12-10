// S-008 · Las muestras de BotonDeIcono (sistema-de-diseno.md, sección 4.2).
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import com.tabbie.waiter.R

@Preview
@Composable
fun BotonDeIconoMostrar() {
    Muestra {
        BotonDeIcono(
            icono = R.drawable.ic_visibility,
            descripcion = "Mostrar contraseña",
            alTocar = {}
        )
    }
}

@Preview
@Composable
fun BotonDeIconoOcultar() {
    Muestra {
        BotonDeIcono(
            icono = R.drawable.ic_visibility_off,
            descripcion = "Ocultar contraseña",
            alTocar = {}
        )
    }
}

@Preview
@Composable
fun BotonDeIconoPresionado() {
    Muestra {
        BotonDeIcono(
            icono = R.drawable.ic_visibility,
            descripcion = "Mostrar contraseña",
            alTocar = {},
            interacciones = remember { interaccionPresionado() }
        )
    }
}

@Preview
@Composable
fun BotonDeIconoDeshabilitado() {
    Muestra {
        BotonDeIcono(
            icono = R.drawable.ic_visibility,
            descripcion = "Mostrar contraseña",
            alTocar = {},
            habilitado = false
        )
    }
}
