// Change tk-11-inicio-de-sesion (TK-11) · Los @Preview del inicio de sesión, uno por estado
// (DP-106, design D7), a 960 × 600 dp, con los datos de su imagen de docs/design/: el email
// "lucia@example.com" y una contraseña de 10 caracteres, que se ve como puntos.
// Imágenes: I-01 (inicial: campos vacíos y el porqué de "Entrar"), inicio-de-sesion.png (I-02,
// completo), I-03 (en curso), I-04 (datos incorrectos), I-05 (sin conexión) e I-06 (no es mozo,
// con los campos vacíos). El error genérico no tiene imagen: es I-04 con su texto. I-07 (el
// teclado) no tiene @Preview: el teclado es del sistema y se ve solo en el emulador (D9).
package com.tabbie.waiter.sesion

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.tabbie.waiter.comun.ui.tema.TabbieTheme

private const val EMAIL_DE_MUESTRA = "lucia@example.com"

/** Diez caracteres: los diez puntos de las imágenes. */
private val contrasenaDeMuestra = "x".repeat(10)

private fun completo(aviso: AvisoDeInicio? = null, enviando: Boolean = false) = FormularioDeInicio(
    email = EMAIL_DE_MUESTRA,
    contrasena = contrasenaDeMuestra,
    enviando = enviando,
    aviso = aviso
)

@Composable
private fun InicioDeSesionDeMuestra(formulario: FormularioDeInicio) {
    TabbieTheme {
        PantallaInicioDeSesion(
            formulario = formulario,
            alCambiarEmail = {},
            alCambiarContrasena = {},
            alEntrar = {}
        )
    }
}

// ---------- I-01 · Inicial ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun InicioDeSesionInicial() {
    InicioDeSesionDeMuestra(FormularioDeInicio())
}

// ---------- I-02 · Completo ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun InicioDeSesionCompleto() {
    InicioDeSesionDeMuestra(completo())
}

// ---------- I-03 · En curso ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun InicioDeSesionEnCurso() {
    InicioDeSesionDeMuestra(completo(enviando = true))
}

// ---------- I-04 · Datos incorrectos ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun InicioDeSesionDatosIncorrectos() {
    InicioDeSesionDeMuestra(completo(AvisoDeInicio.DATOS_INCORRECTOS))
}

// ---------- I-05 · Sin conexión ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun InicioDeSesionSinConexion() {
    InicioDeSesionDeMuestra(completo(AvisoDeInicio.SIN_CONEXION))
}

// ---------- I-06 · No es mozo ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun InicioDeSesionNoEsMozo() {
    InicioDeSesionDeMuestra(FormularioDeInicio(aviso = AvisoDeInicio.NO_ES_MOZO))
}

// ---------- Error genérico, sin imagen ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun InicioDeSesionError() {
    InicioDeSesionDeMuestra(completo(AvisoDeInicio.ERROR))
}
