// Change tk-12-mandar-a-cocina (TK-12) · "Mandar a cocina" en la pantalla "Órdenes" (design D7 y
// D11), con Compose UI test sobre Robolectric y PantallaOrdenes sin estado, cada estado puesto
// directo. Cubre: el botón solo en "Pendientes" y solo en las mesas con pedidos confirmados (no en
// "Sin pedidos", ni en las que solo tienen cancelados, ni en "Ingresadas"); disponible, llama una
// vez con la MesaActiva tal como se dibujó (HU-04.c1); en curso, "Mandando…" sin poder tocarlo, y
// la mesa 5 disponible mientras tanto (HU-04.h5); "Actualizando…" sin poder tocarlo, con el aviso
// de error arriba, y el botón que vuelve a llamar cuando deja de estar en curso (HU-04.h1); el
// aviso de la mesa (aviso-mesa-N, dentro de mesa-N y arriba del botón) con el texto resuelto de
// cada tipo y de cada plural; el aviso de la mesa que no se ve en "Ingresadas"; y el aviso al pie
// (aviso-al-pie) con cada texto, debajo de la grilla, y también con "Pendientes" vacía.
// Los textos y los testTag se buscan en el árbol sin fusionar, como en PantallaOrdenesTest.
package com.tabbie.waiter.salon

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpRect
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.acciones.Aviso
import com.tabbie.waiter.comun.acciones.EstadoDeAccion
import com.tabbie.waiter.comun.acciones.Texto
import com.tabbie.waiter.comun.ui.componentes.TipoDeAviso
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
class PantallaOrdenesCocinaTest {
    @get:Rule
    val compose = createComposeRule()

    private val mandar = "Mandar a cocina"
    private val mandando = "Mandando…"
    private val actualizando = "Actualizando…"
    private val textoFallido =
        "No se pudo confirmar el envío. Revisa la mesa antes de volver a intentar."

    private var estado by mutableStateOf<EstadoSalon>(EstadoSalon.Cargando)
    private var pestana by mutableStateOf(Pestana.PENDIENTES)
    private var envios by mutableStateOf<Map<Int, EstadoDeAccion>>(emptyMap())
    private var avisos by mutableStateOf<Map<Int, Aviso.EnTarjeta>>(emptyMap())
    private var avisoAlPie by mutableStateOf<Aviso.AlPie?>(null)
    private val tocadas = mutableListOf<MesaActiva>()

    // ---------- Las mesas de los tests ----------

    private val mesa2 = mesa(
        2,
        confirmado(201, item(2011, 1, "Flan casero", "Postres")),
        enCocina(202, item(2021, 1, "Milanesa napolitana", "Principales"))
    )
    private val mesa3 = mesa(3, enCocina(301, item(3011, 2, "Bife de chorizo", "Principales")))
    private val mesa4 = mesa(4, confirmado(401, item(4011, 1, "Pollo al verdeo", "Principales")))
    private val mesa5 = mesa(5, confirmado(501, item(5011, 1, "Agua con gas", "Bebidas")))
    private val mesa6 = mesa(6)
    private val mesa7 = mesa(7, cancelado(701, item(7011, 1, "Tiramisú", "Postres")))

    // ---------- Cómo se muestra ----------

    private fun mostrar(inicial: EstadoSalon) {
        estado = inicial
        compose.setContent { TabbieTheme { Pantalla() } }
    }

    @Composable
    private fun Pantalla() {
        PantallaOrdenes(
            estado = estado,
            pestana = pestana,
            alElegirPestana = { pestana = it },
            alVolverACargar = {},
            envios = envios,
            avisos = avisos,
            avisoAlPie = avisoAlPie,
            alMandarACocina = { tocadas += it }
        )
    }

    // ---------- Lo que se mira ----------

    private fun boton(numero: Int) = "mandar-a-cocina-$numero"

    private fun avisoDe(numero: Int) = "aviso-mesa-$numero"

    private fun dentroDe(tag: String) = hasAnyAncestor(hasTestTag(tag))

    private fun dice(texto: String) = hasText(texto) or hasAnyDescendant(hasText(texto))

    /** El botón de la mesa [numero], dentro de su tarjeta. */
    private fun botonDe(numero: Int) = compose.onNode(
        hasTestTag(boton(numero)) and dentroDe("mesa-$numero"),
        useUnmergedTree = true
    )

    private fun noHay(buscado: SemanticsMatcher) {
        compose.onAllNodes(buscado, useUnmergedTree = true).assertCountEquals(0)
    }

    private fun limites(tag: String): DpRect = compose
        .onNode(hasTestTag(tag), useUnmergedTree = true)
        .getUnclippedBoundsInRoot()

    /** El botón de la mesa [numero] dice [rotulo], y no los otros dos. */
    private fun elBotonDice(numero: Int, rotulo: String) {
        compose.onNode(hasTestTag(boton(numero)) and dice(rotulo), useUnmergedTree = true)
            .assertIsDisplayed()
        listOf(mandar, mandando, actualizando).filter { it != rotulo }.forEach {
            noHay(hasText(it) and dentroDe("mesa-$numero"))
        }
    }

    /** El aviso de la mesa [numero] está en su tarjeta, dice [texto] y va arriba del botón. */
    private fun elAvisoDeLaMesaDice(numero: Int, texto: String) {
        compose.onNode(
            hasTestTag(avisoDe(numero)) and dentroDe("mesa-$numero") and dice(texto),
            useUnmergedTree = true
        ).assertIsDisplayed()
        assertTrue(
            "El aviso de la mesa $numero no va arriba del botón",
            limites(avisoDe(numero)).bottom <= limites(boton(numero)).top
        )
    }

    private fun elAvisoAlPieDice(texto: String) {
        compose.onNode(hasTestTag(AVISO_AL_PIE) and dice(texto), useUnmergedTree = true)
            .assertIsDisplayed()
    }

    // ---------- Dónde está el botón ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `Órdenes · Pendientes · las mesas con pedidos confirmados tienen Mandar a cocina, y las demás no`() {
        mostrar(EstadoSalon.ConMesas(listOf(mesa2, mesa4, mesa6, mesa7)))

        listOf(2, 4).forEach {
            botonDe(it).assertIsDisplayed().assertIsEnabled()
            elBotonDice(it, mandar)
        }
        // Control positivo: las tarjetas 6 y 7 están, sin el botón.
        compose.onNode(hasTestTag("mesa-6"), useUnmergedTree = true).assertIsDisplayed()
        compose.onNode(hasTestTag("mesa-7"), useUnmergedTree = true).assertIsDisplayed()
        noHay(hasTestTag(boton(6)))
        noHay(hasTestTag(boton(7)))
        noHay(hasText(mandar) and dentroDe("mesa-6"))
        noHay(hasText(mandar) and dentroDe("mesa-7"))
        assertEquals(emptyList<MesaActiva>(), tocadas)
    }

    @Test
    fun `Órdenes · Ingresadas · ninguna tarjeta tiene Mandar a cocina`() {
        mostrar(EstadoSalon.ConMesas(listOf(mesa2, mesa3)))

        // Control positivo: con el mismo estado, en Pendientes la mesa 2 sí tiene el botón.
        botonDe(2).assertIsDisplayed().assertIsEnabled()
        elBotonDice(2, mandar)

        compose.onNodeWithText("Ingresadas").performClick()
        compose.waitForIdle()
        assertEquals(Pestana.INGRESADAS, pestana)

        // Las dos tarjetas están en Ingresadas, y ninguna tiene el botón.
        compose.onNode(hasTestTag("mesa-2"), useUnmergedTree = true).assertIsDisplayed()
        compose.onNode(hasTestTag("mesa-3"), useUnmergedTree = true).assertIsDisplayed()
        noHay(hasTestTag(boton(2)))
        noHay(hasTestTag(boton(3)))
        noHay(hasText(mandar))
    }

    // ---------- Los estados del botón ----------

    @Test
    fun `HU-04_c1 · tocar Mandar a cocina llama una vez con la mesa tal como se dibujó`() {
        mostrar(EstadoSalon.ConMesas(listOf(mesa4, mesa5)))

        botonDe(4).assertIsEnabled().performClick()

        assertEquals(listOf(mesa4), tocadas)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-04_h5 · en curso, el botón de la mesa 4 dice Mandando y no se puede tocar, y el de la 5 sigue disponible`() {
        envios = mapOf(4 to EstadoDeAccion.EnCurso)
        mostrar(EstadoSalon.ConMesas(listOf(mesa4, mesa5)))

        elBotonDice(4, mandando)
        botonDe(4).assertIsNotEnabled().performClick()
        botonDe(4).performClick()
        assertEquals(emptyList<MesaActiva>(), tocadas)

        elBotonDice(5, mandar)
        botonDe(5).assertIsEnabled().performClick()
        assertEquals(listOf(mesa5), tocadas)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-04_h1 · actualizando, el botón dice Actualizando, no se puede tocar y el aviso de error va arriba`() {
        envios = mapOf(4 to EstadoDeAccion.Actualizando)
        avisos = mapOf(
            4 to Aviso.EnTarjeta(TipoDeAviso.Error, Texto.Simple(R.string.cocina_fallido))
        )
        mostrar(EstadoSalon.ConMesas(listOf(mesa4)))

        elBotonDice(4, actualizando)
        elAvisoDeLaMesaDice(4, textoFallido)
        botonDe(4).assertIsNotEnabled().performClick()
        assertEquals(emptyList<MesaActiva>(), tocadas)

        // Cuando termina la actualización, el botón vuelve y el aviso queda.
        compose.runOnIdle { envios = emptyMap() }
        elBotonDice(4, mandar)
        elAvisoDeLaMesaDice(4, textoFallido)
        botonDe(4).assertIsEnabled().performClick()
        assertEquals(listOf(mesa4), tocadas)
    }

    // ---------- El aviso en la tarjeta ----------

    @Test
    fun `Órdenes · aviso en la tarjeta · cada tipo y cada plural muestra su texto resuelto`() {
        mostrar(EstadoSalon.ConMesas(listOf(mesa4, mesa5)))
        // Control positivo: sin avisos, no hay ninguno.
        noHay(hasTestTag(avisoDe(4)))

        val casos = listOf(
            Aviso.EnTarjeta(TipoDeAviso.Error, Texto.Simple(R.string.cocina_fallido)) to
                textoFallido,
            Aviso.EnTarjeta(
                TipoDeAviso.Error,
                Texto.Plural(R.plurals.cocina_a_medias, 1, listOf(1))
            ) to "1 pedido no se mandó a cocina.",
            Aviso.EnTarjeta(
                TipoDeAviso.Error,
                Texto.Plural(R.plurals.cocina_a_medias, 2, listOf(2))
            ) to "2 pedidos no se mandaron a cocina.",
            Aviso.EnTarjeta(TipoDeAviso.Informacion, Texto.Simple(R.string.cocina_llego_pedido)) to
                "Llegó un pedido nuevo durante el envío y quedó en Pendientes.",
            Aviso.EnTarjeta(
                TipoDeAviso.Exito,
                Texto.Simple(R.string.cocina_terminado, listOf(4))
            ) to "Pedidos de la mesa 4 mandados a cocina."
        )

        casos.forEach { (aviso, texto) ->
            compose.runOnIdle { avisos = mapOf(4 to aviso) }
            elAvisoDeLaMesaDice(4, texto)
            noHay(hasTestTag(avisoDe(5)))
        }
    }

    @Test
    fun `Órdenes · aviso en la tarjeta · no se ve en Ingresadas`() {
        val mesa4ConLasDos = mesa(
            4,
            confirmado(401, item(4011, 1, "Pollo al verdeo", "Principales")),
            enCocina(402, item(4021, 2, "Bastones de muzzarella", "Entradas"))
        )
        avisos = mapOf(
            4 to Aviso.EnTarjeta(TipoDeAviso.Error, Texto.Simple(R.string.cocina_fallido))
        )
        mostrar(EstadoSalon.ConMesas(listOf(mesa4ConLasDos)))
        // Control positivo: en Pendientes se ve.
        elAvisoDeLaMesaDice(4, textoFallido)

        compose.onNodeWithText("Ingresadas").performClick()
        compose.waitForIdle()

        compose.onNode(hasTestTag("mesa-4"), useUnmergedTree = true).assertIsDisplayed()
        noHay(hasTestTag(avisoDe(4)))
        noHay(hasText(textoFallido))
    }

    // ---------- El aviso al pie ----------

    @Test
    fun `Órdenes · aviso al pie · muestra cada texto, debajo de la grilla`() {
        mostrar(EstadoSalon.ConMesas(listOf(mesa4, mesa5)))
        // Control positivo: sin aviso, no hay franja.
        noHay(hasTestTag(AVISO_AL_PIE))

        val casos = listOf(
            Texto.Simple(R.string.cocina_terminado, listOf(4)) to
                "Pedidos de la mesa 4 mandados a cocina.",
            Texto.Plural(R.plurals.cocina_a_medias_al_pie, 1, listOf(1, 4)) to
                "1 pedido de la mesa 4 no se mandó a cocina.",
            Texto.Plural(R.plurals.cocina_a_medias_al_pie, 2, listOf(2, 4)) to
                "2 pedidos de la mesa 4 no se mandaron a cocina.",
            Texto.Simple(R.string.cocina_nada_para_mandar, listOf(4)) to
                "La mesa 4 ya no tiene pedidos para mandar a cocina."
        )

        casos.forEach { (texto, esperado) ->
            compose.runOnIdle { avisoAlPie = Aviso.AlPie(texto) }
            elAvisoAlPieDice(esperado)
            assertTrue(
                "El aviso al pie no va debajo de la grilla",
                limites(GRILLA).bottom <= limites(AVISO_AL_PIE).top
            )
        }

        compose.runOnIdle { avisoAlPie = null }
        noHay(hasTestTag(AVISO_AL_PIE))
    }

    @Test
    fun `Órdenes · aviso al pie · se ve también con Pendientes vacía`() {
        avisoAlPie = Aviso.AlPie(Texto.Simple(R.string.cocina_terminado, listOf(4)))
        mostrar(EstadoSalon.ConMesas(listOf(mesa3)))

        compose.onNodeWithText("No hay pedidos pendientes").assertIsDisplayed()
        elAvisoAlPieDice("Pedidos de la mesa 4 mandados a cocina.")
    }

    private companion object {
        const val AVISO_AL_PIE = "aviso-al-pie"
        const val GRILLA = "grilla-mesas"
    }
}
