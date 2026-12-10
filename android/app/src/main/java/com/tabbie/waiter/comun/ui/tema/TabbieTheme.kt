package com.tabbie.waiter.comun.ui.tema

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val esquemaDeColores: ColorScheme = lightColorScheme(
    primary = Colores.primario,
    onPrimary = Colores.textoSobreColor,
    primaryContainer = Colores.errorFondo,
    onPrimaryContainer = Colores.textoSobreRojoClaro,
    inversePrimary = Colores.marca,
    secondary = Colores.textoSecundario,
    onSecondary = Colores.textoSobreColor,
    secondaryContainer = Colores.seleccion,
    onSecondaryContainer = Colores.texto,
    tertiary = Colores.textoExito,
    onTertiary = Colores.textoSobreColor,
    tertiaryContainer = Colores.exitoFondo,
    onTertiaryContainer = Colores.textoExito,
    background = Colores.fondo,
    onBackground = Colores.texto,
    surface = Colores.superficie,
    onSurface = Colores.texto,
    surfaceVariant = Colores.superficieAgrupada,
    onSurfaceVariant = Colores.textoSecundario,
    surfaceTint = Colores.primario,
    inverseSurface = Colores.superficieInversa,
    inverseOnSurface = Colores.textoSobreColor,
    error = Colores.textoError,
    onError = Colores.textoSobreColor,
    errorContainer = Colores.errorFondo,
    onErrorContainer = Colores.textoSobreRojoClaro,
    outline = Colores.bordeControl,
    outlineVariant = Colores.divisor,
    scrim = Colores.velo,
    surfaceBright = Colores.superficie,
    surfaceDim = Colores.fondo,
    surfaceContainerLowest = Colores.superficie,
    surfaceContainerLow = Colores.superficie,
    surfaceContainer = Colores.superficie,
    surfaceContainerHigh = Colores.superficie,
    surfaceContainerHighest = Colores.superficieAgrupada
)

private val tipografiaDeMaterial: Typography = Typography(
    displayLarge = Tipografia.montoGrande,
    displayMedium = Tipografia.montoGrande,
    displaySmall = Tipografia.montoGrande,
    headlineLarge = Tipografia.titulo,
    headlineMedium = Tipografia.titulo,
    headlineSmall = Tipografia.titulo,
    titleLarge = Tipografia.titulo,
    titleMedium = Tipografia.cuerpoFuerte,
    titleSmall = Tipografia.chicoFuerte,
    bodyLarge = Tipografia.cuerpo,
    bodyMedium = Tipografia.chico,
    bodySmall = Tipografia.chico,
    labelLarge = Tipografia.boton,
    labelMedium = Tipografia.chicoFuerte,
    labelSmall = Tipografia.insignia
)

private val formasDeMaterial: Shapes = Shapes(
    extraSmall = Formas.casilla,
    small = Formas.control,
    medium = Formas.tarjeta,
    large = Formas.dialogo,
    extraLarge = Formas.dialogo
)

/** El tema de la app (docs/design/sistema-de-diseno.md). Solo claro. */
@Composable
fun TabbieTheme(contenido: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = esquemaDeColores,
        typography = tipografiaDeMaterial,
        shapes = formasDeMaterial,
        content = contenido
    )
}
