// Change tk-09-ordenes (TK-09) · La pantalla "Órdenes" (design D7), con Compose UI test sobre
// Robolectric y cada estado puesto directo. Reemplaza PantallaSalonTest (TK-04 a TK-06), que se borra
// junto con PantallaSalon; lo que ese test probaba del aviso sin conexión pasa a
// NavegacionPrincipalTest, porque el aviso sale de la pantalla y lo muestra la navegación (design D5).
// Cubre los estados: carga, error (con "Volver a cargar"), vacío en las dos pestañas, "Pendientes"
// vacía con mesas y "Ingresadas" vacía con mesas; HU-02.c2 (las tarjetas mesa-N en orden, dentro de la
// grilla, los bloques por categoría con sus filas, "Otros" con "Producto sin nombre" y el orden
// estable), HU-02.c3 (las pestañas con selected), HU-02.h1, HU-02.h2, la DoD de TK-09 (el salón de
// O-04 a 960 × 600 dp con las mesas 5, 6 y 7 a la vista sin desplazar) y el borde de la grilla: 3
// tarjetas por fila a 960 dp de pantalla y 4 a 1280 dp, sin pasar del borde derecho.
// Los textos se buscan en el árbol sin fusionar: ahí siguen los de adentro de una tarjeta aunque la
// tarjeta junte la semántica de sus hijos.
// Correcciones de la revisión adversarial (PR #29, design D1 y D3, DP-140 y DP-142): HU-02.c2 con un
// pedido confirmado sin ítems, que se ve como "Pedido sin detalle" en "Otros" y no como "Sin
// pedidos", y con ítems de la categoría "Otros" y sin categoría, que dan un solo bloque "Otros", al
// final.
// Change tk-10-tarjeta-y-cronometro (TK-10) · Las mesas de estos tests no traen total, así que
// cada tarjeta dice "Sin consumo" debajo de "Mesa N" (DS-24), y las listas exactas de textosDe() lo
// suman en su lugar. Nada más cambia.
package com.tabbie.waiter.salon

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isNotSelected
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.NavegacionPrincipal
import com.tabbie.waiter.Seccion
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import com.tabbie.waiter.salon.MesasDePrueba.cancelado
import com.tabbie.waiter.salon.MesasDePrueba.confirmado
import com.tabbie.waiter.salon.MesasDePrueba.enCocina
import com.tabbie.waiter.salon.MesasDePrueba.item
import com.tabbie.waiter.salon.MesasDePrueba.mesa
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
class PantallaOrdenesTest {
    @get:Rule
    val compose = createComposeRule()

    private val cargando = "Cargando mesas…"
    private val errorTitulo = "No se pudieron cargar las mesas"
    private val errorLinea = "La app vuelve a consultar sola en unos segundos."
    private val sinMesas = "No hay mesas ocupadas"
    private val sinMesasLinea = "Cuando un comensal ocupe una mesa, aparece acá."
    private val pendientesVacia = "No hay pedidos pendientes"
    private val pendientesVaciaLinea = "Los pedidos que confirmen los comensales aparecen acá."
    private val ingresadasVacia = "No hay pedidos en cocina"
    private val ingresadasVaciaLinea = "Los pedidos que mandes a cocina aparecen acá."
    private val volverACargar = "Volver a cargar"
    private val mensajes =
        listOf(cargando, errorTitulo, sinMesas, pendientesVacia, ingresadasVacia, volverACargar)

    private val tagPendientes = "pestana-pendientes"
    private val tagIngresadas = "pestana-ingresadas"
    private val tagGrilla = "grilla-mesas"

    private var estado by mutableStateOf<EstadoSalon>(EstadoSalon.Cargando)
    private var pestana by mutableStateOf(Pestana.PENDIENTES)
    private val elegidas = mutableListOf<Pestana>()
    private var vecesVolverACargar = 0

    // ---------- Las mesas de los tests ----------

    private val mesa1 = mesa(
        1,
        confirmado(601, item(7001, 1, "Provoleta", "Entradas", "Con chimichurri")),
        confirmado(602, item(7002, 2, "Limonada", "Bebidas"))
    )
    private val mesa2 = mesa(2, confirmado(621, item(7021, 1, "Flan casero", "Postres")))
    private val mesa4 = mesa(4, confirmado(641, item(7041, 1, "Pollo al verdeo", "Principales")))
    private val mesa3SoloEnCocina = mesa(
        3,
        enCocina(631, item(7031, 3, "Empanada de carne", "Entradas", "Cortada a cuchillo")),
        enCocina(632, item(7032, 2, "Bife de chorizo", "Principales", "A punto", "Con puré"))
    )

    // ---------- Cómo se muestra ----------

    /** La pantalla sola, con el estado y la pestaña del test; elegir una pestaña la cambia. */
    private fun mostrar(inicial: EstadoSalon) {
        estado = inicial
        compose.setContent {
            TabbieTheme { Pantalla() }
        }
    }

    /** La pantalla dentro de la navegación principal, como en la app. */
    private fun mostrarEnLaNavegacion(inicial: EstadoSalon) {
        estado = inicial
        compose.setContent {
            TabbieTheme {
                NavegacionPrincipal(
                    seccion = Seccion.ORDENES,
                    sinConexion = false,
                    alElegirSeccion = {}
                ) { Pantalla() }
            }
        }
    }

    @Composable
    private fun Pantalla() {
        PantallaOrdenes(
            estado = estado,
            pestana = pestana,
            alElegirPestana = {
                elegidas += it
                pestana = it
            },
            alVolverACargar = { vecesVolverACargar++ }
        )
    }

    // ---------- Lo que se mira ----------

    private fun dentroDe(tag: String) = hasAnyAncestor(hasTestTag(tag))

    private fun tarjeta(numero: Int) = "mesa-$numero"

    private fun nodoEn(numero: Int, texto: String) =
        compose.onNode(hasText(texto) and dentroDe(tarjeta(numero)), useUnmergedTree = true)

    private fun laTarjetaDice(numero: Int, vararg textos: String) {
        textos.forEach { nodoEn(numero, it).assertIsDisplayed() }
    }

    private fun laTarjetaNoDice(numero: Int, vararg textos: String) {
        textos.forEach {
            compose.onAllNodes(
                hasText(it, substring = true) and dentroDe(tarjeta(numero)),
                useUnmergedTree = true
            ).assertCountEquals(0)
        }
    }

    /** La tarjeta de la mesa [numero], con su tag y dentro de la grilla. */
    private fun hayTarjeta(numero: Int) {
        compose.onNode(hasTestTag(tarjeta(numero)) and dentroDe(tagGrilla), useUnmergedTree = true)
            .assertIsDisplayed()
        laTarjetaDice(numero, "Mesa $numero")
    }

    private fun noHayTarjeta(numero: Int) {
        compose.onNodeWithTag(tarjeta(numero), useUnmergedTree = true).assertDoesNotExist()
    }

    private fun limites(tag: String): DpRect =
        compose.onNodeWithTag(tag, useUnmergedTree = true).getUnclippedBoundsInRoot()

    /** Los números de [numeros] en el orden en que se ven: de arriba abajo y de izquierda a derecha. */
    private fun ordenEnPantalla(numeros: List<Int>): List<Int> =
        numeros.sortedWith(compareBy({ limites(tarjeta(it)).top }, { limites(tarjeta(it)).left }))

    /** Los textos de la tarjeta de la mesa [numero], de arriba abajo. */
    private fun textosDe(numero: Int): List<String> = compose
        .onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Text) and dentroDe(tarjeta(numero)),
            useUnmergedTree = true
        )
        .fetchSemanticsNodes()
        .sortedWith(compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left }))
        .map { nodo -> nodo.config[SemanticsProperties.Text].joinToString("") { it.text } }

    /** La pestaña con [tag] está elegida: lo está su nodo o lo que tiene adentro. */
    private fun estaElegida(tag: String) {
        compose.onNode(
            hasTestTag(tag) and (isSelected() or hasAnyDescendant(isSelected())),
            useUnmergedTree = true
        ).assertExists()
    }

    private fun noEstaElegida(tag: String) {
        compose.onNode(
            hasTestTag(tag) and (isNotSelected() or hasAnyDescendant(isNotSelected())),
            useUnmergedTree = true
        ).assertExists()
    }

    private fun lasPestanasSeVen() {
        compose.onNodeWithTag(tagPendientes).assertIsDisplayed()
        compose.onNodeWithTag(tagIngresadas).assertIsDisplayed()
        compose.onNodeWithText("Pendientes").assertIsDisplayed()
        compose.onNodeWithText("Ingresadas").assertIsDisplayed()
    }

    /** Muestra [mensaje] y ninguno de los otros de [mensajes]; con null, ninguno. */
    private fun muestraSolo(mensaje: String?) {
        mensajes.forEach {
            if (it == mensaje) {
                compose.onNodeWithText(it).assertIsDisplayed()
            } else {
                compose.onNodeWithText(it).assertDoesNotExist()
            }
        }
    }

    private fun tocarIngresadas() {
        compose.onNodeWithText("Ingresadas").performClick()
        compose.waitForIdle()
    }

    // ---------- Estados ----------

    @Test
    fun `Órdenes · carga · muestra las pestañas y que las mesas están llegando`() {
        mostrar(EstadoSalon.Cargando)

        lasPestanasSeVen()
        estaElegida(tagPendientes)
        muestraSolo(cargando)
        compose.onNodeWithTag(tagGrilla).assertDoesNotExist()
    }

    @Test
    fun `Órdenes · error · dice qué falló y cómo sigue, y Volver a cargar va una vez`() {
        mostrar(EstadoSalon.Error)

        lasPestanasSeVen()
        compose.onNodeWithText(errorTitulo).assertIsDisplayed()
        compose.onNodeWithText(errorLinea).assertIsDisplayed()
        compose.onNodeWithText(cargando).assertDoesNotExist()
        compose.onNodeWithText(sinMesas).assertDoesNotExist()
        compose.onNodeWithTag(tagGrilla).assertDoesNotExist()
        compose.onNodeWithText(volverACargar).assertIsDisplayed().performClick()

        assertEquals(1, vecesVolverACargar)
        assertEquals(emptyList<Pestana>(), elegidas)
    }

    @Test
    fun `HU-02_h2 · sin mesas ocupadas, las dos pestañas dicen No hay mesas ocupadas`() {
        mostrar(EstadoSalon.SinMesas)

        lasPestanasSeVen()
        muestraSolo(sinMesas)
        compose.onNodeWithText(sinMesasLinea).assertIsDisplayed()
        compose.onNodeWithTag(tagGrilla).assertDoesNotExist()

        tocarIngresadas()

        assertEquals(listOf(Pestana.INGRESADAS), elegidas)
        estaElegida(tagIngresadas)
        muestraSolo(sinMesas)
        compose.onNodeWithText(sinMesasLinea).assertIsDisplayed()
        compose.onNodeWithTag(tagGrilla).assertDoesNotExist()
    }

    @Test
    fun `HU-02_h2 · con solo la mesa 3, Pendientes dice No hay pedidos pendientes`() {
        mostrar(EstadoSalon.ConMesas(listOf(mesa3SoloEnCocina)))

        lasPestanasSeVen()
        muestraSolo(pendientesVacia)
        compose.onNodeWithText(pendientesVaciaLinea).assertIsDisplayed()
        noHayTarjeta(3)

        // Control positivo: la mesa 3 está en Ingresadas.
        tocarIngresadas()
        hayTarjeta(3)
    }

    @Test
    fun `HU-02_h2 · con solo la mesa 6, Ingresadas dice No hay pedidos en cocina`() {
        pestana = Pestana.INGRESADAS
        mostrar(EstadoSalon.ConMesas(listOf(mesa(6))))

        lasPestanasSeVen()
        estaElegida(tagIngresadas)
        muestraSolo(ingresadasVacia)
        compose.onNodeWithText(ingresadasVaciaLinea).assertIsDisplayed()
        noHayTarjeta(6)

        // Control positivo: la mesa 6 está en Pendientes.
        compose.onNodeWithText("Pendientes").performClick()
        compose.waitForIdle()
        hayTarjeta(6)
    }

    // ---------- HU-02.c2 ----------

    @Test
    fun `HU-02_c2 · tres tarjetas en la grilla, mesa-1, mesa-2 y mesa-4, en ese orden`() {
        // Llegan en otro orden: la pantalla las ordena por número.
        mostrar(EstadoSalon.ConMesas(listOf(mesa4, mesa1, mesa2)))

        lasPestanasSeVen()
        estaElegida(tagPendientes)
        compose.onNodeWithTag(tagGrilla).assertIsDisplayed()
        listOf(1, 2, 4).forEach { hayTarjeta(it) }
        noHayTarjeta(3)
        noHayTarjeta(5)
        assertEquals(listOf(1, 2, 4), ordenEnPantalla(listOf(4, 2, 1)))
        muestraSolo(null)
    }

    @Test
    fun `HU-02_c2 · en la mesa 1, el bloque Bebidas va antes que Entradas, con sus filas`() {
        mostrar(EstadoSalon.ConMesas(listOf(mesa1)))

        hayTarjeta(1)
        // De arriba abajo, y nada más: sin línea de opciones debajo de la Limonada.
        assertEquals(
            listOf(
                "Mesa 1",
                "Sin consumo",
                "Pedidos",
                "Bebidas",
                "2 × Limonada",
                "Entradas",
                "1 × Provoleta",
                "Con chimichurri",
                "Mandar a cocina"
            ),
            textosDe(1)
        )
    }

    @Test
    fun `HU-02_c2 · sin categoría o sin producto, el ítem va en Otros, al final`() {
        val mesa = mesa(
            1,
            confirmado(
                601,
                item(7003, 2, null, null),
                item(7002, 1, "Pan de campo", null),
                item(7001, 1, "Provoleta", "Entradas")
            )
        )
        mostrar(EstadoSalon.ConMesas(listOf(mesa)))

        assertEquals(
            listOf(
                "Mesa 1",
                "Sin consumo",
                "Pedidos",
                "Entradas",
                "1 × Provoleta",
                "Otros",
                "1 × Pan de campo",
                "2 × Producto sin nombre",
                "Mandar a cocina"
            ),
            textosDe(1)
        )
    }

    @Test
    fun `HU-02_c2 · un confirmado sin ítems muestra Pedido sin detalle y no Sin pedidos`() {
        mostrar(EstadoSalon.ConMesas(listOf(mesa(2, confirmado(621)))))

        hayTarjeta(2)
        // La fila va en el bloque "Otros", sin cantidad.
        assertEquals(
            listOf(
                "Mesa 2",
                "Sin consumo",
                "Pedidos",
                "Otros",
                "Pedido sin detalle",
                "Mandar a cocina"
            ),
            textosDe(2)
        )
        laTarjetaNoDice(2, "Sin pedidos", "×")
    }

    @Test
    fun `HU-02_c2 · Otros y sin categoría dan un solo bloque Otros, al final de la tarjeta`() {
        val mesa = mesa(
            1,
            confirmado(
                601,
                item(7001, 1, "Pan de campo", "Otros"),
                item(7002, 1, "Soda", null),
                item(7003, 1, "Provoleta", "Entradas")
            )
        )
        mostrar(EstadoSalon.ConMesas(listOf(mesa)))

        assertEquals(
            listOf(
                "Mesa 1",
                "Sin consumo",
                "Pedidos",
                "Entradas",
                "1 × Provoleta",
                "Otros",
                "1 × Pan de campo",
                "1 × Soda",
                "Mandar a cocina"
            ),
            textosDe(1)
        )
    }

    @Test
    fun `HU-02_c2 · con T05 en otro orden, las tarjetas, los bloques y las filas no cambian`() {
        val limonada = item(7002, 2, "Limonada", "Bebidas")
        val agua = item(7003, 1, "Agua mineral", "Bebidas")
        val provoleta = item(7001, 1, "Provoleta", "Entradas", "Con chimichurri")
        val enOrden = EstadoSalon.ConMesas(
            listOf(
                mesa(1, confirmado(601, provoleta), confirmado(602, limonada, agua)),
                mesa2,
                mesa4
            )
        )
        val desordenado = EstadoSalon.ConMesas(
            listOf(
                mesa4,
                mesa(1, confirmado(602, agua, limonada), confirmado(601, provoleta)),
                mesa2
            )
        )
        mostrar(enOrden)
        val antes = listOf(1, 2, 4).map { textosDe(it) }
        // Control positivo: la pantalla dibujó los pedidos.
        assertEquals(
            listOf(
                "Mesa 1",
                "Sin consumo",
                "Pedidos",
                "Bebidas",
                "2 × Limonada",
                "1 × Agua mineral",
                "Entradas",
                "1 × Provoleta",
                "Con chimichurri",
                "Mandar a cocina"
            ),
            antes[0]
        )

        estado = desordenado
        compose.waitForIdle()

        assertEquals(antes, listOf(1, 2, 4).map { textosDe(it) })
        assertEquals(listOf(1, 2, 4), ordenEnPantalla(listOf(4, 2, 1)))
    }

    // ---------- HU-02.c3 ----------

    @Test
    fun `HU-02_c3 · abre en Pendientes con el Flan, y en Ingresadas se ve la Milanesa`() {
        val mesa2ConTres = mesa(
            2,
            confirmado(621, item(7021, 1, "Flan casero", "Postres")),
            enCocina(622, item(7022, 1, "Milanesa napolitana", "Principales")),
            cancelado(623, item(7023, 1, "Agua mineral", "Bebidas"))
        )
        mostrar(EstadoSalon.ConMesas(listOf(mesa2ConTres)))

        estaElegida(tagPendientes)
        noEstaElegida(tagIngresadas)
        laTarjetaDice(2, "1 × Flan casero")
        laTarjetaNoDice(2, "Milanesa napolitana", "Agua mineral")

        tocarIngresadas()

        assertEquals(listOf(Pestana.INGRESADAS), elegidas)
        estaElegida(tagIngresadas)
        noEstaElegida(tagPendientes)
        laTarjetaDice(2, "1 × Milanesa napolitana")
        laTarjetaNoDice(2, "Flan casero", "Agua mineral")
    }

    // ---------- HU-02.h1 y HU-02.h2 ----------

    @Test
    fun `HU-02_h1 · sin pedidos o todos cancelados, Sin pedidos en Pendientes y no en la otra`() {
        val mesa7 = mesa(7, cancelado(771, item(7071, 1, "Agua mineral", "Bebidas")))
        mostrar(EstadoSalon.ConMesas(listOf(mesa1, mesa(6), mesa7)))

        hayTarjeta(6)
        laTarjetaDice(6, "Sin pedidos")
        hayTarjeta(7)
        laTarjetaDice(7, "Sin pedidos")
        laTarjetaNoDice(7, "Agua mineral")
        // Control positivo: una mesa con pedidos no dice "Sin pedidos".
        laTarjetaNoDice(1, "Sin pedidos")

        tocarIngresadas()

        noHayTarjeta(6)
        noHayTarjeta(7)
    }

    @Test
    fun `HU-02_h2 · la mesa 6 va en Pendientes con Sin pedidos y la 3, en Ingresadas`() {
        mostrar(EstadoSalon.ConMesas(listOf(mesa3SoloEnCocina, mesa(6))))

        hayTarjeta(6)
        laTarjetaDice(6, "Sin pedidos")
        noHayTarjeta(3)

        tocarIngresadas()

        hayTarjeta(3)
        assertEquals(
            listOf(
                "Mesa 3",
                "Sin consumo",
                "Pedidos",
                "Entradas",
                "3 × Empanada de carne",
                "Cortada a cuchillo",
                "Principales",
                "2 × Bife de chorizo",
                "A punto · Con puré"
            ),
            textosDe(3)
        )
        noHayTarjeta(6)
    }

    // ---------- DoD de TK-09 y la grilla ----------

    @Test
    fun `DoD de TK-09 · con el salón de O-04 a 960 × 600 dp, se ven las mesas 5, 6 y 7`() {
        mostrarEnLaNavegacion(EstadoSalon.ConMesas(MesasDePrueba.salonDeEjemplo))
        val raiz = compose.onRoot().getUnclippedBoundsInRoot()

        listOf(1, 2, 4, 5, 6, 7).forEach { numero ->
            val titulo = nodoEn(numero, "Mesa $numero").assertIsDisplayed()
            assertTrue(
                "\"Mesa $numero\" queda debajo del borde de la pantalla",
                titulo.getUnclippedBoundsInRoot().bottom <= raiz.bottom
            )
        }
        noHayTarjeta(3)
    }

    private val cincoMesas = EstadoSalon.ConMesas(
        (1..5).map { mesa(it, confirmado(600 + it, item(7000 + it, 1, "Limonada", "Bebidas"))) }
    )

    /** Entran [columnas] tarjetas en la primera fila, la siguiente baja, y ninguna se sale. */
    private fun laPrimeraFilaTiene(columnas: Int) {
        val raiz = compose.onRoot().getUnclippedBoundsInRoot()
        val tarjetas = (1..columnas + 1).map { limites(tarjeta(it)) }
        val primera = tarjetas.take(columnas)

        primera.forEach {
            assertEquals("Una tarjeta de la primera fila", primera[0].top.value, it.top.value, 0.5f)
        }
        primera.zipWithNext().forEach { (izquierda, derecha) ->
            assertTrue("Dos tarjetas encimadas", derecha.left > izquierda.right)
        }
        assertTrue("No bajó de fila la siguiente", tarjetas[columnas].top > primera[0].top)
        tarjetas.forEach {
            assertTrue("Una tarjeta pasa del borde derecho", it.right <= raiz.right + 0.5.dp)
        }
    }

    @Test
    fun `Borde de la grilla · a 960 dp de pantalla, entran 3 tarjetas por fila`() {
        mostrarEnLaNavegacion(cincoMesas)

        laPrimeraFilaTiene(3)
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-tvdpi")
    fun `Borde de la grilla · a 1280 dp de pantalla, entran 4 tarjetas por fila`() {
        mostrarEnLaNavegacion(cincoMesas)

        laPrimeraFilaTiene(4)
    }
}
