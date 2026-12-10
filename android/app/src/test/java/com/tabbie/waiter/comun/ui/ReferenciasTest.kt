// S-008 · Las referencias de la prueba visual (DP-106): los nombres de los @Preview no se repiten,
// están los 45 de los componentes genéricos y ningún PNG de src/test/capturas/ quedó sin su
// @Preview. Una referencia que falta la detecta CapturasTest.
package com.tabbie.waiter.comun.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class ReferenciasTest {
    private val nombres = previewsDeLaApp().map { it.methodName }

    private val delSistemaDeDiseno = listOf(
        "BotonPrimarioNormal",
        "BotonPrimarioPresionado",
        "BotonPrimarioDeshabilitado",
        "BotonPrimarioEnCurso",
        "BotonPrimarioActualizando",
        "BotonPrimarioConFoco",
        "BotonSecundarioNormal",
        "BotonSecundarioPresionado",
        "BotonSecundarioDeshabilitado",
        "BotonSecundarioEnCurso",
        "BotonSecundarioConFoco",
        "BotonDestructivoConBordeNormal",
        "BotonDestructivoConBordePresionado",
        "BotonDestructivoConBordeDeshabilitado",
        "BotonDestructivoConBordeEnCurso",
        "BotonDestructivoLlenoNormal",
        "BotonDestructivoLlenoPresionado",
        "BotonDestructivoLlenoDeshabilitado",
        "BotonDestructivoLlenoEnCurso",
        "BotonDestructivoDeTextoNormal",
        "BotonDestructivoDeTextoPresionado",
        "BotonDestructivoDeTextoDeshabilitado",
        "BotonDestructivoDeTextoEnCurso",
        "BotonDeIconoMostrar",
        "BotonDeIconoOcultar",
        "BotonDeIconoPresionado",
        "BotonDeIconoDeshabilitado",
        "CampoVacio",
        "CampoConValor",
        "CampoConFoco",
        "CampoDeshabilitado",
        "CampoContrasenaOculta",
        "CampoContrasenaVisible",
        "CampoMontoConAyuda",
        "CampoMontoConError",
        "CampoMontoVacio",
        "DialogoNormal",
        "DialogoEnCurso",
        "DialogoDestructivo",
        "EtiquetaNeutra",
        "EtiquetaExito",
        "AvisoSinConexionVisible",
        "EstadoDeCargaMesas",
        "EstadoDeErrorMesas",
        "EstadoVacioMesas"
    )

    @Test
    fun `Previews · los nombres no se repiten y están los 45 de los componentes`() {
        val repetidos = nombres.groupingBy { it }.eachCount().filterValues { it > 1 }.keys

        assertEquals("@Preview con el mismo nombre", emptySet<String>(), repetidos)
        // La lista de acá también tiene que estar completa.
        assertEquals(45, delSistemaDeDiseno.toSet().size)
        assertEquals(
            "@Preview que faltan",
            emptyList<String>(),
            delSistemaDeDiseno - nombres.toSet()
        )
    }

    @Test
    fun `Capturas · cada referencia es de un preview que existe`() {
        // La carpeta puede no existir todavía: eso no es un fallo.
        val referencias = File(CARPETA_DE_CAPTURAS)
            .listFiles { archivo -> archivo.extension == "png" }
            .orEmpty()
            .map { it.nameWithoutExtension }

        assertEquals(
            "Referencias sin su @Preview en $CARPETA_DE_CAPTURAS",
            emptyList<String>(),
            referencias - nombres.toSet()
        )
    }
}
