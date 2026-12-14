// Change tk-10-tarjeta-y-cronometro (TK-10) · Comportamiento de los componentes nuevos de la tarjeta
// (design D8), con Compose UI test sobre Robolectric: PildoraDeDemora, PildoraDeAyuda, DatoConIcono,
// LineaDePagado y los parámetros nuevos de TarjetaDeMesa (fondoDeCabecera y
// modificadorDeCabecera). Cómo se ven lo comprueba CapturasTest con sus @Preview. El color se lee
// de la imagen del nodo (GraphicsMode NATIVE), que sale de una captura de Roborazzi a un PNG bajo
// build/, sin referencias.
// Cubre: la píldora del cronómetro en cada nivel (su texto, su descripción, 32 dp de alto, el fondo
// y el color del texto de la guía, sección 5.2); la de ayuda ("Pide ayuda", "Pedido de ayuda",
// superficie inversa y texto blanco); el dato con icono, que pasa a otra línea sin cortarse y usa el
// color que recibe; la línea de lo pagado; y la tarjeta con fondoDeCabecera (que se lee al dibujar y
// reemplaza a colorCabecera) y sin él (control: el color por defecto sigue siendo demora0Cabecera).
package com.tabbie.waiter.comun.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.ui.formatearMonto
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import java.awt.image.BufferedImage
import java.io.File
import java.math.BigDecimal
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h600dp-land-tvdpi")
class ComponentesDeLaTarjetaTest {
    @get:Rule
    val compose = createComposeRule()

    private val nbsp = "\u00A0"

    // ---------- Ayudas ----------

    /** [contenido] sobre [fondo], con aire alrededor. */
    private fun mostrarSobre(fondo: Color, contenido: @Composable () -> Unit) {
        compose.setContent {
            TabbieTheme {
                Box(Modifier.background(fondo).padding(16.dp)) { contenido() }
            }
        }
        compose.waitForIdle()
    }

    private fun nodo(tag: String): SemanticsNodeInteraction =
        compose.onNode(hasTestTag(tag), useUnmergedTree = true)

    private fun esODentroDe(tag: String) = hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))

    /** Los textos de [tag] y de lo que tiene adentro, unidos por un espacio y sin repetidos. */
    private fun textoDe(tag: String): String = compose
        .onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Text) and esODentroDe(tag),
            useUnmergedTree = true
        )
        .fetchSemanticsNodes()
        .sortedWith(compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left }))
        .joinToString(" ") { nodo ->
            nodo.config[SemanticsProperties.Text].joinToString("") { it.text }
        }
        .replace(Regex(" +"), " ")
        .trim()

    private fun tieneDescripcion(tag: String, descripcion: String) {
        compose.onAllNodes(
            hasContentDescription(descripcion) and esODentroDe(tag),
            useUnmergedTree = true
        ).assertCountEquals(1)
    }

    // La imagen de un nodo sale de una captura de Roborazzi, como en CapturasTest, porque la captura
    // propia de Compose no funciona en el Robolectric del proyecto. Se graba sin comparar contra
    // ninguna referencia (taskType = Record), a escala 1, en un PNG bajo build/, y se lee con ImageIO.
    @OptIn(ExperimentalRoborazziApi::class)
    private val soloLaImagen = RoborazziOptions(
        taskType = RoborazziTaskType.Record,
        recordOptions = RoborazziOptions.RecordOptions(resizeScale = 1.0)
    )
    private var capturas = 0

    /** La imagen de [nodo], capturada con Roborazzi a un PNG nuevo bajo build/ (TK-10). */
    private fun imagenDe(nodo: SemanticsNodeInteraction): BufferedImage {
        val archivo =
            File(
                "build/outputs/roborazzi/tk10-colores/ComponentesDeLaTarjetaTest-${capturas++}.png"
            )
        archivo.delete()
        nodo.captureRoboImage(archivo.path, soloLaImagen)
        return ImageIO.read(archivo)
            ?: throw AssertionError("No se pudo leer la captura ${archivo.path}")
    }

    private fun BufferedImage.colorEn(x: Int, y: Int): Color = Color(getRGB(x, y))

    private fun hexa(color: Color) = "#%08X".format(color.toArgb())

    private fun mismoColor(que: String, esperado: Color, actual: Color) {
        assertEquals(
            "$que: esperaba ${hexa(esperado)} y es ${hexa(actual)}",
            esperado.toArgb(),
            actual.toArgb()
        )
    }

    /** El fondo de una píldora: a 6 px de su borde izquierdo, a media altura, antes del icono. */
    private fun fondoDePildora(tag: String): Color {
        val imagen = imagenDe(nodo(tag))
        return imagen.colorEn(6, imagen.height / 2)
    }

    private fun tienePixel(nodo: SemanticsNodeInteraction, color: Color): Boolean {
        val imagen = imagenDe(nodo)
        val buscado = color.toArgb()
        return (0 until imagen.width).any { x ->
            (0 until imagen.height).any { y -> imagen.getRGB(x, y) == buscado }
        }
    }

    // ---------- PildoraDeDemora (guía, sección 5.2) ----------

    /**
     * La píldora de [nivel] sobre Amarillo 200 (distinto del blanco y del Rojo 700 de las
     * píldoras), con su texto, su descripción, su alto, su fondo y el color de su texto.
     */
    private fun laPildora(
        nivel: NivelDeDemora,
        tiempo: String,
        descripcion: String,
        fondo: Color,
        texto: Color
    ) {
        mostrarSobre(Colores.demora1Cabecera) {
            PildoraDeDemora(
                tiempo = tiempo,
                nivel = nivel,
                descripcion = descripcion,
                modifier = Modifier.testTag("pildora")
            )
        }

        assertEquals(tiempo, textoDe("pildora"))
        tieneDescripcion("pildora", descripcion)
        nodo("pildora").assertHeightIsEqualTo(32.dp)
        mismoColor("El fondo de la píldora", fondo, fondoDePildora("pildora"))
        assertTrue(
            "La píldora no tiene el color de texto ${hexa(texto)}",
            tienePixel(nodo("pildora"), texto)
        )
    }

    @Test
    fun `Píldora de demora · en tiempo es blanca con el texto Negro Nocturno`() {
        laPildora(
            NivelDeDemora.EN_TIEMPO,
            "04:12",
            "Demora de 4 minutos 12 segundos, en tiempo",
            Colores.superficie,
            Colores.texto
        )
    }

    @Test
    fun `Píldora de demora · en el primer umbral es blanca con el texto Negro Nocturno`() {
        laPildora(
            NivelDeDemora.AMARILLO,
            "12:05",
            "Demora de 12 minutos 5 segundos, primer umbral superado",
            Colores.superficie,
            Colores.texto
        )
    }

    @Test
    fun `Píldora de demora · en el segundo umbral es Rojo 700 con el texto blanco`() {
        laPildora(
            NivelDeDemora.ROJO,
            "24:10",
            "Demora de 24 minutos 10 segundos, segundo umbral superado",
            Colores.demora2Pildora,
            Colores.textoSobreColor
        )
    }

    @Test
    fun `Píldora de demora · en el tercer umbral es blanca con el texto Rojo 800`() {
        laPildora(
            NivelDeDemora.ROJO_PARPADEANTE,
            "1:05:12",
            "Demora de 1 hora 5 minutos 12 segundos, tercer umbral superado",
            Colores.superficie,
            Colores.demora3TextoPildora
        )
    }

    // ---------- PildoraDeAyuda (guía, sección 5.3) ----------

    @Test
    fun `Píldora de ayuda · dice Pide ayuda, se describe como Pedido de ayuda, y es inversa`() {
        mostrarSobre(Colores.superficie) {
            PildoraDeAyuda(modifier = Modifier.testTag("ayuda"))
        }

        assertEquals("Pide ayuda", textoDe("ayuda"))
        tieneDescripcion("ayuda", "Pedido de ayuda")
        nodo("ayuda").assertHeightIsEqualTo(32.dp)
        mismoColor("El fondo de la píldora", Colores.superficieInversa, fondoDePildora("ayuda"))
        assertTrue(
            "La píldora no tiene texto blanco",
            tienePixel(nodo("ayuda"), Colores.textoSobreColor)
        )
    }

    // ---------- DatoConIcono (guía, sección 3.1) ----------

    private val comensalesLargos =
        "7 comensales · Mara, Nico, Olga, Pablo, Quintín, Rocío, Santiago"

    @Test
    fun `Dato con icono · un texto largo pasa a otra línea completo, sin cortarse con …`() {
        mostrarSobre(Colores.demora0Cabecera) {
            DatoConIcono(
                icono = R.drawable.ic_group,
                texto = comensalesLargos,
                color = Colores.texto,
                modifier = Modifier.testTag("dato").width(200.dp)
            )
        }

        assertEquals(comensalesLargos, textoDe("dato"))
        compose.onAllNodes(hasText("…", substring = true), useUnmergedTree = true)
            .assertCountEquals(0)
        val texto = compose.onNode(
            hasText(comensalesLargos) and esODentroDe("dato"),
            useUnmergedTree = true
        )
        val disenos = mutableListOf<TextLayoutResult>()
        texto.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action
            ?.invoke(disenos)
        val diseno = disenos.firstOrNull()
            ?: throw AssertionError("El texto no expone su diseño")
        assertTrue("No pasó a otra línea: ${diseno.lineCount}", diseno.lineCount >= 2)
        assertFalse("El texto se desborda", diseno.hasVisualOverflow)
        assertFalse(
            "La última línea está cortada",
            diseno.isLineEllipsized(diseno.lineCount - 1)
        )
    }

    @Test
    fun `Dato con icono · usa el color que recibe, blanco sobre la cabecera del nivel 3`() {
        mostrarSobre(Colores.demora3Cabecera) {
            DatoConIcono(
                icono = R.drawable.ic_schedule,
                texto = "Ocupada hace 1 h 20 min",
                color = Colores.textoSobreColor,
                modifier = Modifier.testTag("dato")
            )
        }

        assertEquals("Ocupada hace 1 h 20 min", textoDe("dato"))
        assertTrue(
            "El dato no tiene píxeles blancos",
            tienePixel(nodo("dato"), Colores.textoSobreColor)
        )
        assertFalse(
            "El dato tiene píxeles Negro Nocturno",
            tienePixel(nodo("dato"), Colores.texto)
        )
    }

    // ---------- LineaDePagado (DS-24) ----------

    @Test
    fun `Línea de pagado · dice Pagado $ 2_000,00 de $ 5_000,00`() {
        mostrarSobre(Colores.superficie) {
            LineaDePagado(
                pagado = formatearMonto(BigDecimal("2000")),
                total = formatearMonto(BigDecimal("5000")),
                modifier = Modifier.testTag("pagado")
            )
        }

        assertEquals("Pagado $${nbsp}2.000,00 de $${nbsp}5.000,00", textoDe("pagado"))
    }

    // ---------- TarjetaDeMesa con fondoDeCabecera y modificadorDeCabecera ----------

    /** El color de [tag] cerca de su esquina inferior derecha. */
    private fun colorAbajoALaDerecha(tag: String): Color {
        val imagen = imagenDe(nodo(tag))
        return imagen.colorEn(imagen.width - 6, imagen.height - 6)
    }

    @Test
    fun `Tarjeta de mesa · fondoDeCabecera reemplaza a colorCabecera y se lee al dibujar`() {
        var fondo by mutableStateOf(Colores.demora3Cabecera)
        mostrarSobre(Colores.fondo) {
            TarjetaDeMesa(
                numero = 7,
                modifier = Modifier.width(275.dp),
                colorCabecera = Colores.demora1Cabecera,
                colorTextoCabecera = Colores.textoSobreColor,
                fondoDeCabecera = { fondo },
                modificadorDeCabecera = Modifier.testTag("cabecera")
            ) {
                SeccionDePedidos(sinPedidos = true) {}
            }
        }

        mismoColor("La cabecera", Colores.demora3Cabecera, colorAbajoALaDerecha("cabecera"))
        compose.onAllNodes(hasText("Mesa 7") and esODentroDe("cabecera"), useUnmergedTree = true)
            .assertCountEquals(1)

        fondo = Colores.demora3CabeceraAlterna
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()

        mismoColor(
            "La cabecera, con el otro fondo",
            Colores.demora3CabeceraAlterna,
            colorAbajoALaDerecha("cabecera")
        )
    }

    @Test
    fun `Tarjeta de mesa · sin fondoDeCabecera usa colorCabecera`() {
        mostrarSobre(Colores.fondo) {
            TarjetaDeMesa(
                numero = 2,
                modifier = Modifier.width(275.dp),
                colorCabecera = Colores.demora2Cabecera,
                modificadorDeCabecera = Modifier.testTag("cabecera")
            ) {
                SeccionDePedidos(sinPedidos = true) {}
            }
        }

        mismoColor("La cabecera", Colores.demora2Cabecera, colorAbajoALaDerecha("cabecera"))
    }

    @Test
    fun `Tarjeta de mesa · sin los parámetros nuevos, la cabecera sigue en demora0Cabecera`() {
        mostrarSobre(Colores.superficie) {
            TarjetaDeMesa(numero = 1, modifier = Modifier.testTag("tarjeta").width(275.dp)) {
                SeccionDePedidos(sinPedidos = true) {}
            }
        }

        // Arriba a la derecha de la tarjeta, adentro de la cabecera y lejos del radio de 12 dp.
        val imagen = imagenDe(nodo("tarjeta"))
        mismoColor(
            "La cabecera por defecto",
            Colores.demora0Cabecera,
            imagen.colorEn(imagen.width - 24, 24)
        )
        compose.onAllNodes(hasText("Mesa 1") and esODentroDe("tarjeta"), useUnmergedTree = true)
            .assertCountEquals(1)
    }
}
