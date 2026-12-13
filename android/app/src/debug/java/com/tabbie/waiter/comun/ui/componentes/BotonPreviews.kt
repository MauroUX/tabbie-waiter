// S-008 · Las muestras de Boton (sistema-de-diseno.md, sección 4.1): las cinco variantes en sus
// cuatro estados, "Actualizando…" y el foco de teclado. Los rótulos son los de componentes.html.
// Change tk-14-pagos-solicitudes (TK-14): el destructivo de texto sobre la superficie agrupada de
// una tarjeta de solicitud (guía, sección 5.5), con fondoBase = Colores.superficieAgrupada.
package com.tabbie.waiter.comun.ui.componentes

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Medidas
import com.tabbie.waiter.comun.ui.tema.TabbieTheme

@Composable
private fun MuestraDeBoton(
    texto: String,
    variante: VarianteDeBoton,
    habilitado: Boolean = true,
    enCurso: String? = null,
    @DrawableRes icono: Int? = null,
    interacciones: MutableInteractionSource = remember { MutableInteractionSource() }
) {
    Muestra {
        Boton(
            texto = texto,
            alTocar = {},
            variante = variante,
            habilitado = habilitado,
            enCurso = enCurso,
            icono = icono,
            interacciones = interacciones
        )
    }
}

// Primario

@Preview
@Composable
fun BotonPrimarioNormal() {
    MuestraDeBoton("Mandar a cocina", VarianteDeBoton.Primario)
}

@Preview
@Composable
fun BotonPrimarioPresionado() {
    MuestraDeBoton(
        "Mandar a cocina",
        VarianteDeBoton.Primario,
        interacciones = remember { interaccionPresionado() }
    )
}

@Preview
@Composable
fun BotonPrimarioDeshabilitado() {
    MuestraDeBoton("Mandar a cocina", VarianteDeBoton.Primario, habilitado = false)
}

@Preview
@Composable
fun BotonPrimarioEnCurso() {
    MuestraDeBoton("Mandar a cocina", VarianteDeBoton.Primario, enCurso = "Mandando…")
}

@Preview
@Composable
fun BotonPrimarioActualizando() {
    MuestraDeBoton("Mandar a cocina", VarianteDeBoton.Primario, enCurso = "Actualizando…")
}

@Preview
@Composable
fun BotonPrimarioConFoco() {
    MuestraDeBoton(
        "Mandar a cocina",
        VarianteDeBoton.Primario,
        interacciones = remember { interaccionConFoco() }
    )
}

// Secundario

@Preview
@Composable
fun BotonSecundarioNormal() {
    MuestraDeBoton("Registrar cobro", VarianteDeBoton.Secundario)
}

@Preview
@Composable
fun BotonSecundarioPresionado() {
    MuestraDeBoton(
        "Registrar cobro",
        VarianteDeBoton.Secundario,
        interacciones = remember { interaccionPresionado() }
    )
}

@Preview
@Composable
fun BotonSecundarioDeshabilitado() {
    MuestraDeBoton("Registrar cobro", VarianteDeBoton.Secundario, habilitado = false)
}

@Preview
@Composable
fun BotonSecundarioEnCurso() {
    MuestraDeBoton("Registrar cobro", VarianteDeBoton.Secundario, enCurso = "Registrando…")
}

@Preview
@Composable
fun BotonSecundarioConFoco() {
    MuestraDeBoton(
        "Registrar cobro",
        VarianteDeBoton.Secundario,
        interacciones = remember { interaccionConFoco() }
    )
}

// Destructivo con borde

@Preview
@Composable
fun BotonDestructivoConBordeNormal() {
    MuestraDeBoton("Cerrar mesa", VarianteDeBoton.DestructivoConBorde)
}

@Preview
@Composable
fun BotonDestructivoConBordePresionado() {
    MuestraDeBoton(
        "Cerrar mesa",
        VarianteDeBoton.DestructivoConBorde,
        interacciones = remember { interaccionPresionado() }
    )
}

@Preview
@Composable
fun BotonDestructivoConBordeDeshabilitado() {
    MuestraDeBoton("Cerrar mesa", VarianteDeBoton.DestructivoConBorde, habilitado = false)
}

@Preview
@Composable
fun BotonDestructivoConBordeEnCurso() {
    MuestraDeBoton("Cerrar mesa", VarianteDeBoton.DestructivoConBorde, enCurso = "Cerrando…")
}

// Destructivo lleno

@Preview
@Composable
fun BotonDestructivoLlenoNormal() {
    MuestraDeBoton("Cerrar con saldo", VarianteDeBoton.DestructivoLleno)
}

@Preview
@Composable
fun BotonDestructivoLlenoPresionado() {
    MuestraDeBoton(
        "Cerrar con saldo",
        VarianteDeBoton.DestructivoLleno,
        interacciones = remember { interaccionPresionado() }
    )
}

@Preview
@Composable
fun BotonDestructivoLlenoDeshabilitado() {
    MuestraDeBoton("Cerrar con saldo", VarianteDeBoton.DestructivoLleno, habilitado = false)
}

@Preview
@Composable
fun BotonDestructivoLlenoEnCurso() {
    MuestraDeBoton("Cerrar con saldo", VarianteDeBoton.DestructivoLleno, enCurso = "Cerrando…")
}

// Destructivo de texto

@Preview
@Composable
fun BotonDestructivoDeTextoNormal() {
    MuestraDeBoton(
        "Eliminar",
        VarianteDeBoton.DestructivoDeTexto,
        icono = R.drawable.ic_delete
    )
}

@Preview
@Composable
fun BotonDestructivoDeTextoPresionado() {
    MuestraDeBoton(
        "Eliminar",
        VarianteDeBoton.DestructivoDeTexto,
        icono = R.drawable.ic_delete,
        interacciones = remember { interaccionPresionado() }
    )
}

@Preview
@Composable
fun BotonDestructivoDeTextoDeshabilitado() {
    MuestraDeBoton(
        "Eliminar",
        VarianteDeBoton.DestructivoDeTexto,
        habilitado = false,
        icono = R.drawable.ic_delete
    )
}

@Preview
@Composable
fun BotonDestructivoDeTextoSobreSuperficieAgrupada() {
    TabbieTheme {
        Box(Modifier.background(Colores.superficieAgrupada).padding(Medidas.espacio4)) {
            Boton(
                texto = "Eliminar",
                alTocar = {},
                variante = VarianteDeBoton.DestructivoDeTexto,
                icono = R.drawable.ic_delete,
                fondoBase = Colores.superficieAgrupada
            )
        }
    }
}

@Preview
@Composable
fun BotonDestructivoDeTextoEnCurso() {
    MuestraDeBoton(
        "Eliminar",
        VarianteDeBoton.DestructivoDeTexto,
        enCurso = "Eliminando…",
        icono = R.drawable.ic_delete
    )
}
