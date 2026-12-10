// S-008 · Las muestras de CampoDeTexto y CampoDeContrasena (sistema-de-diseno.md, sección 4.4).
// Los datos son los de componentes.html, todos inventados. En los montos,   es el espacio de
// no separación que va después de "$".
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

private val anchoDeCampo = Modifier.width(300.dp)
private val tecladoDeMonto = KeyboardOptions(keyboardType = KeyboardType.Decimal)

@Preview
@Composable
fun CampoVacio() {
    Muestra {
        CampoDeTexto(valor = "", alCambiar = {}, rotulo = "Email", modifier = anchoDeCampo)
    }
}

@Preview
@Composable
fun CampoConValor() {
    Muestra {
        CampoDeTexto(
            valor = "lucia@example.com",
            alCambiar = {},
            rotulo = "Email",
            modifier = anchoDeCampo
        )
    }
}

@Preview
@Composable
fun CampoConFoco() {
    Muestra {
        CampoDeTexto(
            valor = "lucia@example.com",
            alCambiar = {},
            rotulo = "Email",
            modifier = anchoDeCampo,
            interacciones = remember { interaccionConFoco() }
        )
    }
}

@Preview
@Composable
fun CampoDeshabilitado() {
    Muestra {
        CampoDeTexto(
            valor = "lucia@example.com",
            alCambiar = {},
            rotulo = "Email",
            modifier = anchoDeCampo,
            habilitado = false
        )
    }
}

@Preview
@Composable
fun CampoContrasenaOculta() {
    Muestra {
        // Diez caracteres: los diez puntos de la hoja de componentes.
        CampoDeContrasena(
            valor = "x".repeat(10),
            alCambiar = {},
            rotulo = "Contraseña",
            modifier = anchoDeCampo
        )
    }
}

@Preview
@Composable
fun CampoContrasenaVisible() {
    Muestra {
        CampoDeContrasena(
            valor = "salon-turno-24",
            alCambiar = {},
            rotulo = "Contraseña",
            modifier = anchoDeCampo,
            visibleAlInicio = true
        )
    }
}

@Preview
@Composable
fun CampoMontoConAyuda() {
    Muestra {
        CampoDeTexto(
            valor = "700,00",
            alCambiar = {},
            rotulo = "Monto",
            modifier = anchoDeCampo,
            ayuda = "Saldo pendiente: $ 1.300,00",
            prefijo = "$",
            opcionesDeTeclado = tecladoDeMonto
        )
    }
}

@Preview
@Composable
fun CampoMontoConError() {
    Muestra {
        CampoDeTexto(
            valor = "120,00",
            alCambiar = {},
            rotulo = "Monto",
            modifier = anchoDeCampo,
            error = "El máximo es $ 100,00.",
            prefijo = "$",
            opcionesDeTeclado = tecladoDeMonto
        )
    }
}

@Preview
@Composable
fun CampoMontoVacio() {
    Muestra {
        CampoDeTexto(
            valor = "",
            alCambiar = {},
            rotulo = "Propina (opcional)",
            modifier = anchoDeCampo,
            prefijo = "$",
            opcionesDeTeclado = tecladoDeMonto
        )
    }
}
