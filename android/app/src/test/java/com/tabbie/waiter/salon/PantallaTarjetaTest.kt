// Change tk-10-tarjeta-y-cronometro (TK-10) · La tarjeta de "Órdenes" con su cabecera, la píldora
// del cronómetro, los montos y la ayuda (design D2 a D8), con Compose UI test sobre Robolectric y
// cada estado puesto directo. La hora entra como una lectura diferida (ahora = { hora }), con hora
// en un mutableStateOf que el test mueve; después de cada cambio se deja asentar la transición de
// 300 ms con el reloj de Compose. El color se lee de la imagen del nodo (GraphicsMode NATIVE), que
// sale de una captura de Roborazzi a un PNG bajo build/, sin referencias: la
// cabecera, en un píxel cerca de su esquina inferior derecha, lejos del texto y de la píldora; la
// píldora, en un píxel a la izquierda del icono, a media altura.
// Cubre: HU-02.c4 (la mesa 4 con "2 comensales · Ana, Beto", "Ocupada hace 25 min", los montos y
// "Pide ayuda", en las dos pestañas; sin ayuda no está; "Sin consumo" con total 0,00 y sin total; la
// ocupación avanza a 26 min con el reloj), HU-02.c5 (un caso a cada lado de 60, 120 y 180 s, con el
// tiempo, la descripción y los colores de la cabecera y de la píldora; las dos fases del nivel 3, en
// fase en dos mesas; 59:59 y 1:00:00; el ancho igual en 10:00 y 11:11; un cancelado más antiguo no
// cambia el tiempo; sin pedidos que cuenten no hay píldora), HU-02.h3 (en "Ingresadas", 18:30 y
// 18:31, y lo mismo después de mandar a cocina), HU-02.h4 (al saldar, sin píldora, nivel 0 y la
// ocupación sigue), HU-02.h5 ("4 comensales · Ana" y ningún @ ni token en el árbol) y los bordes:
// la ocupación a cada lado de 60 s y de 3600 s y con la tablet atrasada, los textos de los
// comensales, el total en 0,01, la tarjeta sin hora y el pie que no se recompone con el tic (D6).
package com.tabbie.waiter.salon

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import com.tabbie.waiter.DatosDePrueba
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import com.tabbie.waiter.salon.MesasDePrueba.cancelado
import com.tabbie.waiter.salon.MesasDePrueba.confirmado
import com.tabbie.waiter.salon.MesasDePrueba.enCocina
import com.tabbie.waiter.salon.MesasDePrueba.item
import java.awt.image.BufferedImage
import java.io.File
import java.math.BigDecimal
import java.time.Instant
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h600dp-land-tvdpi")
class PantallaTarjetaTest {
    @get:Rule
    val compose = createComposeRule()

    /** La hora T de los scenarios: un segundo par. */
    private val t: Instant = Instant.parse("2026-12-08T21:00:00Z")

    private var hora by mutableStateOf<Instant?>(t)
    private var estado by mutableStateOf<EstadoSalon>(EstadoSalon.Cargando)
    private var pestana by mutableStateOf(Pestana.PENDIENTES)

    private fun mas(segundos: Long): Instant = t.plusSeconds(segundos)

    private val nbsp = "\u00A0"
    private val umbrales60 = Umbrales(amarillo = 60, rojo = 120, rojoParpadeante = 180)
    private val umbrales600 = Umbrales(amarillo = 600, rojo = 1200, rojoParpadeante = 1800)

    // ---------- Las mesas de los tests ----------

    /** La mesa 4 de HU-02.c4, a la hora T. */
    private val mesa4 = MesaActiva(
        numero = 4,
        sesionDeMesaId = 104,
        pedidos = listOf(
            confirmado(401, item(4011, 1, "Pollo al verdeo", "Principales")).copy(
                confirmadoEn = t.minusSeconds(725)
            ),
            enCocina(402, item(4021, 2, "Bastones de muzzarella", "Entradas")).copy(
                confirmadoEn = t.minusSeconds(700)
            )
        ),
        total = BigDecimal("5000.00"),
        comensales = Comensales(cantidad = 2, nombres = listOf("Ana", "Beto")),
        pagado = BigDecimal("2000.00"),
        ocupadaDesde = t.minusSeconds(25 * 60),
        pideAyuda = true,
        umbrales = umbrales600
    )

    /**
     * La mesa 1 de HU-02.c5: umbrales 60, 120 y 180 s, un pedido en cocina con confirmedAt en T
     * (el más antiguo) y otro confirmado 30 s después, sin saldar.
     */
    private val mesa1 = MesaActiva(
        numero = 1,
        sesionDeMesaId = 101,
        pedidos = listOf(
            enCocina(101, item(1011, 1, "Provoleta", "Entradas")).copy(confirmadoEn = t),
            confirmado(102, item(1021, 2, "Limonada", "Bebidas")).copy(confirmadoEn = mas(30))
        ),
        total = BigDecimal("3000.00"),
        comensales = Comensales(cantidad = 2, nombres = listOf("Gonzalo", "Inés")),
        pagado = BigDecimal("0.00"),
        ocupadaDesde = t.minusSeconds(15 * 60),
        umbrales = umbrales60
    )

    /** La mesa 3 de HU-02.h3 y HU-02.h4: todo en cocina, desde T y desde T + 300 s. */
    private fun mesa3(pagado: String) = MesaActiva(
        numero = 3,
        sesionDeMesaId = 103,
        pedidos = listOf(
            enCocina(301, item(3011, 3, "Empanada de carne", "Entradas")).copy(
                confirmadoEn = mas(300)
            ),
            enCocina(302, item(3021, 2, "Bife de chorizo", "Principales")).copy(confirmadoEn = t)
        ),
        total = BigDecimal("8400.00"),
        comensales = Comensales(cantidad = 3, nombres = listOf("Diego", "Elena", "Facundo")),
        pagado = BigDecimal(pagado),
        ocupadaDesde = mas(1110).minusSeconds(65 * 60),
        umbrales = umbrales600
    )

    // ---------- Cómo se muestra ----------

    private fun mostrar(vararg mesas: MesaActiva) {
        estado = EstadoSalon.ConMesas(mesas.toList())
        compose.setContent {
            TabbieTheme {
                PantallaOrdenes(
                    estado = estado,
                    pestana = pestana,
                    alElegirPestana = { pestana = it },
                    alVolverACargar = {},
                    ahora = { hora }
                )
            }
        }
        asentar()
    }

    /** Deja terminar la transición de color de 300 ms y lo que haya pendiente. */
    private fun asentar() {
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
    }

    private fun aLaHora(instante: Instant) {
        hora = instante
        asentar()
    }

    private fun conEstado(vararg mesas: MesaActiva) {
        estado = EstadoSalon.ConMesas(mesas.toList())
        asentar()
    }

    private fun enLaPestana(cual: Pestana) {
        pestana = cual
        asentar()
    }

    // ---------- Lo que se mira ----------

    private fun dentroDe(tag: String) = hasAnyAncestor(hasTestTag(tag))

    private fun esODentroDe(tag: String) = hasTestTag(tag) or dentroDe(tag)

    private fun nodo(tag: String): SemanticsNodeInteraction =
        compose.onNode(hasTestTag(tag), useUnmergedTree = true)

    private fun hay(tag: String) {
        compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).assertCountEquals(1)
    }

    private fun noHay(tag: String) {
        compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).assertCountEquals(0)
    }

    /**
     * Los textos de [tag] y de lo que tiene adentro, de arriba abajo y de izquierda a derecha,
     * separados por un espacio y con los espacios repetidos juntados: así da lo mismo si la línea
     * es un solo texto o varios.
     */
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

    /** Todos los textos y las descripciones de la pantalla. */
    private fun textosDeLaPantalla(): List<String> = compose
        .onAllNodes(SemanticsMatcher("cualquier nodo") { true }, useUnmergedTree = true)
        .fetchSemanticsNodes()
        .flatMap { nodo ->
            nodo.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                nodo.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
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
            File("build/outputs/roborazzi/tk10-colores/PantallaTarjetaTest-${capturas++}.png")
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

    /** El color de la cabecera de la mesa [numero], cerca de su esquina inferior derecha. */
    private fun colorDeLaCabecera(numero: Int): Color {
        val imagen = imagenDe(nodo("cabecera-mesa-$numero"))
        return imagen.colorEn(imagen.width - 6, imagen.height - 6)
    }

    /** El fondo de la píldora de la mesa [numero], a la izquierda del icono y a media altura. */
    private fun fondoDeLaPildora(numero: Int): Color {
        val imagen = imagenDe(nodo("cronometro-mesa-$numero"))
        return imagen.colorEn(6, imagen.height / 2)
    }

    /** Si algún píxel de la imagen de [nodo] es exactamente [color]. */
    private fun tienePixel(nodo: SemanticsNodeInteraction, color: Color): Boolean {
        val imagen = imagenDe(nodo)
        val buscado = color.toArgb()
        return (0 until imagen.width).any { x ->
            (0 until imagen.height).any { y -> imagen.getRGB(x, y) == buscado }
        }
    }

    private fun tituloDe(numero: Int) = compose.onNode(
        hasText("Mesa $numero") and dentroDe("cabecera-mesa-$numero"),
        useUnmergedTree = true
    )

    /** Los colores de un nivel (guía, sección 5.2). */
    private data class ColoresDelNivel(
        val cabecera: Color,
        val textoDeCabecera: Color,
        val fondoDePildora: Color,
        val textoDePildora: Color
    )

    private fun coloresDelNivel(nivel: Int, alterna: Boolean = false) = when (nivel) {
        0 -> ColoresDelNivel(
            Colores.demora0Cabecera,
            Colores.texto,
            Colores.superficie,
            Colores.texto
        )

        1 -> ColoresDelNivel(
            Colores.demora1Cabecera,
            Colores.texto,
            Colores.superficie,
            Colores.texto
        )

        2 -> ColoresDelNivel(
            Colores.demora2Cabecera,
            Colores.texto,
            Colores.demora2Pildora,
            Colores.textoSobreColor
        )

        else -> ColoresDelNivel(
            if (alterna) Colores.demora3CabeceraAlterna else Colores.demora3Cabecera,
            Colores.textoSobreColor,
            Colores.superficie,
            Colores.demora3TextoPildora
        )
    }

    /**
     * La mesa [numero] tiene la píldora con [tiempo] y [descripcion], y la cabecera y la píldora
     * con los colores de [nivel]. El texto de la píldora se busca solo fuera de la fase alterna del
     * nivel 3, cuando el fondo de la cabecera no tiene el mismo color que ese texto.
     */
    private fun enElNivel(
        numero: Int,
        nivel: Int,
        tiempo: String,
        descripcion: String,
        alterna: Boolean = false
    ) {
        val pildora = "cronometro-mesa-$numero"
        hay(pildora)
        nodo(pildora).assertIsDisplayed()
        assertEquals(tiempo, textoDe(pildora))
        tieneDescripcion(pildora, descripcion)

        val colores = coloresDelNivel(nivel, alterna)
        mismoColor("La cabecera de la mesa $numero", colores.cabecera, colorDeLaCabecera(numero))
        val otroTexto = if (nivel == 3) Colores.texto else Colores.textoSobreColor
        assertTrue(
            "\"Mesa $numero\" no tiene el color de texto del nivel $nivel",
            tienePixel(tituloDe(numero), colores.textoDeCabecera)
        )
        assertTrue(
            "\"Mesa $numero\" tiene el color de texto de otro nivel",
            !tienePixel(tituloDe(numero), otroTexto)
        )
        mismoColor("El fondo de la píldora", colores.fondoDePildora, fondoDeLaPildora(numero))
        if (!(nivel == 3 && alterna)) {
            assertTrue(
                "La píldora no tiene el color de texto del nivel $nivel",
                tienePixel(nodo(pildora), colores.textoDePildora)
            )
        }
    }

    // ---------- HU-02.c4 ----------

    private fun laMesa4MuestraSusDatos() {
        hay("mesa-4")
        assertEquals("2 comensales · Ana, Beto", textoDe("comensales-mesa-4"))
        assertEquals("Ocupada hace 25 min", textoDe("ocupacion-mesa-4"))
        assertEquals(
            "Pagado $${nbsp}2.000,00 de $${nbsp}5.000,00",
            textoDe("montos-mesa-4")
        )
        hay("ayuda-mesa-4")
        assertEquals("Pide ayuda", textoDe("ayuda-mesa-4"))
        tieneDescripcion("ayuda-mesa-4", "Pedido de ayuda")
    }

    @Test
    fun `HU-02_c4 · la mesa 4 muestra comensales, ocupación, montos y ayuda en las dos pestañas`() {
        mostrar(mesa4)

        laMesa4MuestraSusDatos()

        enLaPestana(Pestana.INGRESADAS)

        // Control positivo: la pestaña cambió, con el pedido en cocina.
        assertTrue(textoDe("mesa-4").contains("2 × Bastones de muzzarella"))
        laMesa4MuestraSusDatos()
    }

    @Test
    fun `HU-02_c4 · con requestingHelp en false la píldora de ayuda no está`() {
        val mesa2 = mesa4.copy(numero = 2, sesionDeMesaId = 102, pideAyuda = false)
        mostrar(mesa2, mesa4)

        noHay("ayuda-mesa-2")
        assertTrue(!textoDe("mesa-2").contains("Pide ayuda"))
        // Control positivo: la mesa 4, que la pidió, la muestra.
        hay("ayuda-mesa-4")
        assertEquals("Pide ayuda", textoDe("ayuda-mesa-4"))
    }

    @Test
    fun `HU-02_c4 · con total 0,00 la línea dice Sin consumo`() {
        val sinConsumo = mesa4.copy(
            numero = 6,
            sesionDeMesaId = 106,
            total = BigDecimal("0.00"),
            pagado = BigDecimal("0.00")
        )
        mostrar(sinConsumo, mesa4)

        assertEquals("Sin consumo", textoDe("montos-mesa-6"))
        assertTrue(!textoDe("mesa-6").contains("Pagado"))
        // Control positivo: la otra mesa muestra lo pagado.
        assertEquals(
            "Pagado $${nbsp}2.000,00 de $${nbsp}5.000,00",
            textoDe("montos-mesa-4")
        )
    }

    @Test
    fun `HU-02_c4 · sin total la línea dice Sin consumo`() {
        val sinTotal = mesa4.copy(numero = 6, sesionDeMesaId = 106, total = null)
        mostrar(sinTotal, mesa4)

        assertEquals("Sin consumo", textoDe("montos-mesa-6"))
        assertTrue(!textoDe("mesa-6").contains("Pagado"))
        assertEquals(
            "Pagado $${nbsp}2.000,00 de $${nbsp}5.000,00",
            textoDe("montos-mesa-4")
        )
    }

    @Test
    fun `HU-02_c4 · la ocupación pasa de 25 a 26 min cuando el reloj avanza un minuto`() {
        mostrar(mesa4)
        assertEquals("Ocupada hace 25 min", textoDe("ocupacion-mesa-4"))

        aLaHora(mas(60))

        assertEquals("Ocupada hace 26 min", textoDe("ocupacion-mesa-4"))
    }

    // ---------- Bordes de la tarjeta (D2, D5, D7) ----------

    @Test
    fun `Borde de Sin consumo · con total 0,01 la línea dice lo pagado`() {
        mostrar(mesa4.copy(total = BigDecimal("0.01"), pagado = BigDecimal("0.00")))

        assertEquals("Pagado $${nbsp}0,00 de $${nbsp}0,01", textoDe("montos-mesa-4"))
    }

    @Test
    fun `Comensales · uno, varios, con nombres para algunos y sin ninguno`() {
        mostrar(
            mesa4.copy(numero = 1, comensales = Comensales(1, listOf("Ana"))),
            mesa4.copy(numero = 2, comensales = Comensales(1, emptyList())),
            mesa4.copy(numero = 3, comensales = Comensales(3, listOf("Ana")))
        )

        assertEquals("1 comensal · Ana", textoDe("comensales-mesa-1"))
        assertEquals("1 comensal", textoDe("comensales-mesa-2"))
        assertEquals("3 comensales · Ana", textoDe("comensales-mesa-3"))
    }

    @Test
    fun `Comensales · con cero usuarios la fila no va`() {
        mostrar(
            mesa4.copy(numero = 1, comensales = Comensales(0, emptyList())),
            mesa4.copy(numero = 2)
        )

        noHay("comensales-mesa-1")
        // Control positivo: la otra mesa tiene la fila.
        assertEquals("2 comensales · Ana, Beto", textoDe("comensales-mesa-2"))
    }

    private fun laOcupacionDice(segundos: Long, texto: String) {
        mostrar(mesa4.copy(ocupadaDesde = t.minusSeconds(segundos)))

        assertEquals(texto, textoDe("ocupacion-mesa-4"))
    }

    @Test
    fun `Borde de ocupación · a los 59 s dice menos de 1 min`() {
        laOcupacionDice(59, "Ocupada hace menos de 1 min")
    }

    @Test
    fun `Borde de ocupación · a los 60 s dice 1 min`() {
        laOcupacionDice(60, "Ocupada hace 1 min")
    }

    @Test
    fun `Borde de ocupación · a los 3599 s dice 59 min`() {
        laOcupacionDice(3599, "Ocupada hace 59 min")
    }

    @Test
    fun `Borde de ocupación · a los 3600 s dice 1 h 00 min`() {
        laOcupacionDice(3600, "Ocupada hace 1 h 00 min")
    }

    @Test
    fun `Borde de ocupación · con la tablet atrasada 30 s dice menos de 1 min`() {
        laOcupacionDice(-30, "Ocupada hace menos de 1 min")
    }

    @Test
    fun `Borde de ocupación · con la tablet atrasada 5 min dice menos de 1 min`() {
        laOcupacionDice(-300, "Ocupada hace menos de 1 min")
    }

    @Test
    fun `Ocupación · 1 h 05 min`() {
        laOcupacionDice(65 * 60, "Ocupada hace 1 h 05 min")
    }

    @Test
    fun `Ocupación · sin createdAt la fila no va`() {
        mostrar(mesa4.copy(numero = 1, ocupadaDesde = null), mesa4.copy(numero = 2))

        noHay("ocupacion-mesa-1")
        assertEquals("Ocupada hace 25 min", textoDe("ocupacion-mesa-2"))
    }

    @Test
    fun `Tarjeta sin hora · no tiene píldora ni ocupación, y con hora sí`() {
        hora = null
        mostrar(mesa4)

        noHay("cronometro-mesa-4")
        noHay("ocupacion-mesa-4")
        // Lo que no depende de la hora está.
        assertEquals("2 comensales · Ana, Beto", textoDe("comensales-mesa-4"))
        assertEquals(
            "Pagado $${nbsp}2.000,00 de $${nbsp}5.000,00",
            textoDe("montos-mesa-4")
        )

        // Control positivo: con la hora, aparecen.
        aLaHora(t)
        assertEquals("12:05", textoDe("cronometro-mesa-4"))
        assertEquals("Ocupada hace 25 min", textoDe("ocupacion-mesa-4"))
    }

    // ---------- HU-02.c5 ----------

    @Test
    fun `HU-02_c5 · a T + 60 s la píldora dice 01_00 y la cabecera está en el nivel 0`() {
        hora = mas(60)
        mostrar(mesa1)

        enElNivel(1, 0, "01:00", "Demora de 1 minuto 0 segundos, en tiempo")
    }

    @Test
    fun `HU-02_c5 · a T + 61 s la píldora dice 01_01 y la cabecera está en el nivel 1`() {
        hora = mas(61)
        mostrar(mesa1)

        enElNivel(1, 1, "01:01", "Demora de 1 minuto 1 segundo, primer umbral superado")
    }

    @Test
    fun `HU-02_c5 · a T + 120 s la píldora dice 02_00 y la cabecera está en el nivel 1`() {
        hora = mas(120)
        mostrar(mesa1)

        enElNivel(1, 1, "02:00", "Demora de 2 minutos 0 segundos, primer umbral superado")
    }

    @Test
    fun `HU-02_c5 · a T + 121 s la píldora dice 02_01 y la cabecera está en el nivel 2`() {
        hora = mas(121)
        mostrar(mesa1)

        enElNivel(1, 2, "02:01", "Demora de 2 minutos 1 segundo, segundo umbral superado")
    }

    @Test
    fun `HU-02_c5 · a T + 180 s la píldora dice 03_00 y la cabecera está en el nivel 2`() {
        hora = mas(180)
        mostrar(mesa1)

        enElNivel(1, 2, "03:00", "Demora de 3 minutos 0 segundos, segundo umbral superado")
    }

    @Test
    fun `HU-02_c5 · a T + 181 s la píldora dice 03_01 y la cabecera está en el nivel 3`() {
        hora = mas(181)
        mostrar(mesa1)

        // T + 181 s es un segundo impar: la fase alterna.
        enElNivel(
            1,
            3,
            "03:01",
            "Demora de 3 minutos 1 segundo, tercer umbral superado",
            alterna = true
        )
    }

    @Test
    fun `HU-02_c5 · el nivel 3 alterna de fase cada segundo, en fase en dos mesas`() {
        val mesa7 = mesa1.copy(
            numero = 7,
            sesionDeMesaId = 107,
            pedidos = mesa1.pedidos.map { it.copy(confirmadoEn = t.minusSeconds(500)) }
        )
        hora = mas(182)
        mostrar(mesa1, mesa7)

        // Segundo par: la fase base, en las dos.
        enElNivel(1, 3, "03:02", "Demora de 3 minutos 2 segundos, tercer umbral superado")
        enElNivel(7, 3, "11:22", "Demora de 11 minutos 22 segundos, tercer umbral superado")
        mismoColor("Las dos cabeceras", colorDeLaCabecera(1), colorDeLaCabecera(7))

        aLaHora(mas(183))

        // Segundo impar: la fase alterna, en las dos.
        mismoColor("La mesa 1", Colores.demora3CabeceraAlterna, colorDeLaCabecera(1))
        mismoColor("La mesa 7", Colores.demora3CabeceraAlterna, colorDeLaCabecera(7))
        assertEquals("03:03", textoDe("cronometro-mesa-1"))

        aLaHora(mas(184))

        mismoColor("La mesa 1 otra vez", Colores.demora3Cabecera, colorDeLaCabecera(1))
        mismoColor("La mesa 7 otra vez", Colores.demora3Cabecera, colorDeLaCabecera(7))
    }

    @Test
    fun `HU-02_c5 · a T + 3599 s la píldora dice 59_59`() {
        hora = mas(3599)
        mostrar(mesa1)

        assertEquals("59:59", textoDe("cronometro-mesa-1"))
        tieneDescripcion(
            "cronometro-mesa-1",
            "Demora de 59 minutos 59 segundos, tercer umbral superado"
        )
    }

    @Test
    fun `HU-02_c5 · a T + 3600 s la píldora dice 1_00_00`() {
        hora = mas(3600)
        mostrar(mesa1)

        assertEquals("1:00:00", textoDe("cronometro-mesa-1"))
        tieneDescripcion(
            "cronometro-mesa-1",
            "Demora de 1 hora 0 minutos 0 segundos, tercer umbral superado"
        )
    }

    @Test
    fun `HU-02_c5 · con horas, la descripción dice 1 hora 5 minutos 12 segundos`() {
        hora = mas(3912)
        mostrar(mesa1)

        assertEquals("1:05:12", textoDe("cronometro-mesa-1"))
        tieneDescripcion(
            "cronometro-mesa-1",
            "Demora de 1 hora 5 minutos 12 segundos, tercer umbral superado"
        )
    }

    @Test
    fun `HU-02_c5 · la píldora mide lo mismo en 10_00 que en 11_11`() {
        hora = mas(600)
        mostrar(mesa1)
        assertEquals("10:00", textoDe("cronometro-mesa-1"))
        val antes = nodo("cronometro-mesa-1").getUnclippedBoundsInRoot()

        aLaHora(mas(671))

        assertEquals("11:11", textoDe("cronometro-mesa-1"))
        val despues = nodo("cronometro-mesa-1").getUnclippedBoundsInRoot()
        assertEquals(antes.width.value, despues.width.value, 0.01f)
        assertEquals(antes.height.value, despues.height.value, 0.01f)
    }

    @Test
    fun `HU-02_c5 · un cancelado con un confirmedAt más antiguo no cambia el tiempo`() {
        val conCancelado = mesa1.copy(
            pedidos = mesa1.pedidos +
                cancelado(103, item(1031, 1, "Flan casero", "Postres")).copy(
                    confirmadoEn = t.minusSeconds(600)
                )
        )
        hora = mas(61)
        mostrar(conCancelado)

        enElNivel(1, 1, "01:01", "Demora de 1 minuto 1 segundo, primer umbral superado")
    }

    @Test
    fun `HU-02_c5 · sin pedidos confirmados ni en cocina no hay píldora y queda en el nivel 0`() {
        val soloCancelados = mesa1.copy(
            numero = 2,
            sesionDeMesaId = 102,
            pedidos = listOf(
                cancelado(201, item(2011, 1, "Flan casero", "Postres")).copy(confirmadoEn = t)
            )
        )
        val sinPedidos = mesa1.copy(numero = 6, sesionDeMesaId = 106, pedidos = emptyList())
        hora = mas(600)
        mostrar(mesa1, soloCancelados, sinPedidos)

        listOf(2, 6).forEach { numero ->
            hay("mesa-$numero")
            noHay("cronometro-mesa-$numero")
            mismoColor(
                "La cabecera de la mesa $numero",
                Colores.demora0Cabecera,
                colorDeLaCabecera(numero)
            )
            // La ocupación sigue.
            assertEquals("Ocupada hace 25 min", textoDe("ocupacion-mesa-$numero"))
        }
        // Control positivo: la mesa 1, a la misma hora, tiene píldora.
        hay("cronometro-mesa-1")
        assertEquals("10:00", textoDe("cronometro-mesa-1"))
    }

    // ---------- HU-02.h3 ----------

    @Test
    fun `HU-02_h3 · en Ingresadas, con todo en cocina, la píldora dice 18_30 y después 18_31`() {
        pestana = Pestana.INGRESADAS
        hora = mas(1110)
        mostrar(mesa3("3000.00"))

        enElNivel(3, 1, "18:30", "Demora de 18 minutos 30 segundos, primer umbral superado")

        aLaHora(mas(1111))

        assertEquals("18:31", textoDe("cronometro-mesa-3"))
        tieneDescripcion(
            "cronometro-mesa-3",
            "Demora de 18 minutos 31 segundos, primer umbral superado"
        )
    }

    @Test
    fun `HU-02_h3 · después de mandar a cocina, sigue en Ingresadas desde el mismo confirmedAt`() {
        val antes = mesa3("3000.00").copy(
            pedidos = listOf(
                enCocina(301, item(3011, 3, "Empanada de carne", "Entradas")).copy(
                    confirmadoEn = mas(300)
                ),
                confirmado(302, item(3021, 2, "Bife de chorizo", "Principales")).copy(
                    confirmadoEn = t
                )
            )
        )
        pestana = Pestana.INGRESADAS
        hora = mas(1110)
        mostrar(antes)
        assertEquals("18:30", textoDe("cronometro-mesa-3"))

        conEstado(mesa3("3000.00"))

        assertTrue(textoDe("mesa-3").contains("2 × Bife de chorizo"))
        enElNivel(3, 1, "18:30", "Demora de 18 minutos 30 segundos, primer umbral superado")
    }

    // ---------- HU-02.h4 ----------

    @Test
    fun `HU-02_h4 · al pagar el total la píldora desaparece, nivel 0, y la ocupación sigue`() {
        pestana = Pestana.INGRESADAS
        hora = mas(1110)
        mostrar(mesa3("3000.00"))
        // Control positivo: antes de saldar, la píldora en el nivel 1.
        enElNivel(3, 1, "18:30", "Demora de 18 minutos 30 segundos, primer umbral superado")
        assertEquals("Ocupada hace 1 h 05 min", textoDe("ocupacion-mesa-3"))

        conEstado(mesa3("8400.00"))

        noHay("cronometro-mesa-3")
        mismoColor("La cabecera saldada", Colores.demora0Cabecera, colorDeLaCabecera(3))
        assertTrue(tienePixel(tituloDe(3), Colores.texto))
        assertEquals("Ocupada hace 1 h 05 min", textoDe("ocupacion-mesa-3"))
        assertEquals(
            "Pagado $${nbsp}8.400,00 de $${nbsp}8.400,00",
            textoDe("montos-mesa-3")
        )
    }

    // ---------- HU-02.h5 ----------

    @Test
    fun `HU-02_h5 · la fila dice 4 comensales · Ana y ningún nodo tiene @ ni tokens`() {
        mostrar(mesa4.copy(numero = 1, comensales = Comensales(4, listOf("Ana"))))

        assertEquals("4 comensales · Ana", textoDe("comensales-mesa-1"))
        val prohibidos = listOf(
            "@",
            "invitado.",
            "FALSO-NO-ES-MERCADOPAGO",
            DatosDePrueba.MP_TOKEN_FALSO,
            DatosDePrueba.MP_REFRESH_FALSO
        )
        val textos = textosDeLaPantalla()
        // Control positivo: el árbol tiene los textos de la tarjeta.
        assertTrue(textos.contains("Mesa 1"))
        prohibidos.forEach { valor ->
            val conValor = textos.filter { it.contains(valor) }
            assertTrue("Hay textos con «$valor»: $conValor", conValor.isEmpty())
        }
    }

    @Test
    fun `HU-02_h5 · sin ningún nombre que se pueda mostrar, la fila dice 4 comensales`() {
        mostrar(mesa4.copy(numero = 1, comensales = Comensales(4, emptyList())))

        assertEquals("4 comensales", textoDe("comensales-mesa-1"))
    }

    // ---------- Un solo tic (D6) ----------

    @Test
    fun `Un solo tic · el pie se compone una vez mientras la píldora cambia cinco veces`() {
        val mesa = mesa1.copy(umbrales = Umbrales())
        val grupos = mesa.gruposEn(Pestana.PENDIENTES)
        var composiciones = 0
        hora = mas(120)
        compose.setContent {
            TabbieTheme {
                Box(Modifier.width(275.dp)) {
                    TarjetaDeOrdenes(
                        mesa = mesa,
                        grupos = grupos,
                        ahora = { hora },
                        pie = { SideEffect { composiciones++ } }
                    )
                }
            }
        }
        asentar()
        assertEquals("02:00", textoDe("cronometro-mesa-1"))
        assertEquals(1, composiciones)

        val vistos = (121L..125L).map { segundos ->
            aLaHora(mas(segundos))
            textoDe("cronometro-mesa-1")
        }

        assertEquals(listOf("02:01", "02:02", "02:03", "02:04", "02:05"), vistos)
        assertEquals("El pie se volvió a componer con el tic", 1, composiciones)
    }
}
