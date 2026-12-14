// Change tk-12-mandar-a-cocina (TK-12) · "Mandar a cocina" en el emulador, contra la réplica con
// Firebase (perfil local.env), en la variante local (design D8, D9 y D10; DP-172, DP-173, DP-174):
// HU-04.h2 (ESC-7 cancela un pedido después de la revisión previa y la réplica lo rechaza) y
// HU-04.h5 (dos toques seguidos), más tres métodos que provocan las capturas O-13, O-14 y O-16.
// Siempre la mesa 4 del restaurante 1. HU-04.c1 en el dispositivo es el E2E del flujo principal,
// que no cambia (DP-107).
// Lo lanza android/scripts/cocina-en-dispositivo.sh, un método por vez, con la base recreada, los
// pedidos de cada método preparados con ESC-2 y los datos de la app borrados. No entra en "todas
// las pruebas" del dispositivo: necesita la máquina al lado.
// La prueba y la máquina se hablan con archivos de /data/local/tmp (base tabbie-cocina):
// - la prueba crea <base>.<paso>.listo y espera <base>.<paso>.hecho (tope 60 s), que la máquina
//   crea cuando hizo lo suyo; en h2, .hecho trae el id del pedido que canceló ESC-7;
// - para cada captura, la prueba crea <base>.captura.<nombre> y espera <base>.capturada.<nombre>
//   (tope 60 s), mientras Compose sigue dibujando;
// - en o14, después de la captura, la prueba crea <base>.o14.volver y espera <base>.o14.reanudada.
// El punto de espera de la variante de depuración (EsperaArmable, en app/src/debug/) se arma por el
// @EntryPoint AccesoAlPuntoDeEspera: frena la acción entre la revisión previa y el primer PUT.
// Toda espera tiene una condición y un tope. La cuenta llega por argumentos de instrumentación y
// nunca va a un mensaje.
package com.tabbie.waiter.ordenes

import android.os.SystemClock
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tabbie.waiter.BuildConfig
import com.tabbie.waiter.Dispositivo
import com.tabbie.waiter.MainActivity
import com.tabbie.waiter.comun.acciones.AccesoAlPuntoDeEspera
import com.tabbie.waiter.comun.acciones.EsperaArmable
import com.tabbie.waiter.iniciarSesionPorLaPantalla
import dagger.hilt.android.EntryPointAccessors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MandarACocinaDispositivoTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val espera: EsperaArmable by lazy {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        EntryPointAccessors.fromApplication(contexto, AccesoAlPuntoDeEspera::class.java)
            .esperaArmable()
    }

    // ---------- Ayudas: archivos y esperas ----------

    private fun ahora(): Long = SystemClock.elapsedRealtime()

    private fun archivo(vararg partes: String) = (listOf(BASE) + partes).joinToString(".")

    /** Borra los archivos de [paso] y de [capturas] que pudieron quedar de una corrida anterior. */
    private fun limpiarArchivos(paso: String, vararg capturas: String) {
        listOf(LISTO, HECHO, VOLVER, REANUDADA).forEach {
            Dispositivo.borrarArchivo(archivo(paso, it))
        }
        capturas.forEach {
            Dispositivo.borrarArchivo(archivo(CAPTURA, it))
            Dispositivo.borrarArchivo(archivo(CAPTURADA, it))
        }
    }

    /**
     * Espera hasta [topeMs] a que se cumpla [condicion], con Compose dibujando. Si se vence, el
     * mensaje dice qué faltaba y cuánto se esperó, medido con el reloj del dispositivo.
     */
    private fun esperar(
        que: String,
        topeMs: Long = Dispositivo.ESPERA_MS,
        condicion: () -> Boolean
    ) {
        val desde = ahora()
        try {
            compose.waitUntil(que, topeMs, condicion)
        } catch (vencida: Throwable) {
            throw AssertionError(
                "$que: no pasó en ${ahora() - desde} ms (tope $topeMs ms)",
                vencida
            )
        }
    }

    /** Espera a que la máquina cree [ruta], hasta [TOPE_MAQUINA_MS]. */
    private fun esperarALaMaquina(ruta: String, que: String) {
        esperar("la máquina $que", TOPE_MAQUINA_MS) { Dispositivo.existeArchivo(ruta) }
    }

    /** Le pide a la máquina la captura [nombre] y espera a que la saque. */
    private fun capturar(nombre: String) {
        Dispositivo.crearArchivo(archivo(CAPTURA, nombre))
        esperarALaMaquina(archivo(CAPTURADA, nombre), "sacó la captura $nombre")
    }

    private fun esperarQueLlegueAlPunto() {
        esperar("la acción llega al punto de espera", TOPE_PUNTO_MS) { espera.llego() }
    }

    // ---------- Ayudas: la pantalla ----------

    // Se busca en el árbol sin fusionar: ahí siguen los textos y los testTag de adentro de una
    // tarjeta aunque la tarjeta junte la semántica de sus hijos.

    private fun existe(buscado: SemanticsMatcher): Boolean =
        compose.onAllNodes(buscado, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun hayTag(tag: String): Boolean = existe(hasTestTag(tag))

    private fun dice(texto: String) =
        hasText(texto, substring = true) or hasAnyDescendant(hasText(texto, substring = true))

    /** [texto] está adentro de la tarjeta con el testTag [tarjeta]. */
    private fun estaEn(tarjeta: String, texto: String): Boolean =
        existe(hasText(texto, substring = true) and hasAnyAncestor(hasTestTag(tarjeta)))

    private fun elBotonDice(texto: String): Boolean =
        existe(hasTestTag(BOTON_4) and hasAnyAncestor(hasTestTag(MESA_4)) and dice(texto))

    private fun elBotonSePuedeTocar(): Boolean = existe(hasTestTag(BOTON_4) and isEnabled())

    private fun elAvisoDeLaMesaDice(texto: String): Boolean =
        existe(hasTestTag(AVISO_4) and hasAnyAncestor(hasTestTag(MESA_4)) and dice(texto))

    private fun elAvisoAlPieDice(texto: String): Boolean =
        existe(hasTestTag(AVISO_AL_PIE) and dice(texto))

    private fun elegida(tag: String): Boolean =
        existe(hasTestTag(tag) and (isSelected() or hasAnyDescendant(isSelected())))

    private fun botonDeLaMesa4() = compose.onNode(
        hasTestTag(BOTON_4) and hasAnyAncestor(hasTestTag(MESA_4)),
        useUnmergedTree = true
    )

    private fun elegir(tag: String) {
        compose.onNodeWithTag(tag).performClick()
        esperar("la pestaña $tag está elegida") { elegida(tag) }
    }

    private fun iniciarSesion() {
        assumeTrue("Solo en la variante local", BuildConfig.FLAVOR == "local")
        Dispositivo.limpiarLogcat()
        compose.iniciarSesionPorLaPantalla(Dispositivo.emailMozo(), Dispositivo.contrasenaMozo())
    }

    /** Espera la mesa 4 en "Pendientes", con [productos] y "Mandar a cocina" disponible. */
    private fun esperarLaMesa4Con(vararg productos: String) {
        esperar("se ve $MESA_4 en Pendientes con ${productos.joinToString()}") {
            elegida(PESTANA_PENDIENTES) &&
                hayTag(MESA_4) &&
                productos.all { estaEn(MESA_4, it) } &&
                elBotonDice(MANDAR) &&
                elBotonSePuedeTocar()
        }
    }

    private fun tocarMandarACocina() {
        botonDeLaMesa4().performScrollTo().performClick()
    }

    // ---------- Ayudas: el registro de diagnóstico ----------

    /** Una línea del registro: qué pasó y sus datos (clave=valor), sin la hora. */
    private data class Linea(val evento: String, val datos: Map<String, String>)

    private fun leer(linea: String): Linea? {
        val partes = linea.split(' ').drop(1)
        val primerDato = partes.indexOfFirst { '=' in it }
        if (primerDato <= 0) return null
        val datos = partes.drop(primerDato).mapNotNull { parte ->
            val igual = parte.indexOf('=')
            if (igual > 0) parte.substring(0, igual) to parte.substring(igual + 1) else null
        }.toMap()
        return Linea(partes.take(primerDato).joinToString(" "), datos)
    }

    /** "[1,2,3]" como lista de ids. */
    private fun ids(valor: String?): List<Int> =
        valor?.removePrefix("[")?.removeSuffix("]")?.split(',')?.mapNotNull { it.toIntOrNull() }
            .orEmpty()

    /** Espera a que la acción de la mesa 4 termine en el registro, y devuelve sus líneas. */
    private fun lineasDeLaAccion(): List<Linea> {
        esperar("el registro anota accion terminada de mandar-a-cocina") {
            Dispositivo.lineasDelRegistro().mapNotNull { leer(it) }.any {
                it.evento == "accion terminada" && it.datos["accion"] == "mandar-a-cocina"
            }
        }
        return Dispositivo.lineasDelRegistro().mapNotNull { leer(it) }
    }

    private fun List<Linea>.de(evento: String) = filter {
        it.evento == evento && (it.datos["mesa"] == "4" || it.datos["accion"] == "mandar-a-cocina")
    }

    // ---------- HU-04.h2 ----------

    @Test
    fun HU_04_h2_ESC7CancelaUnPedidoTrasLaRevisionPreviaYLaReplicaLoRechaza() {
        val paso = "h2"
        limpiarArchivos(paso, "O-15-al-pie")
        iniciarSesion()
        esperarLaMesa4Con(MILANESA, PASTA, PROVOLETA)

        try {
            espera.armar()
            tocarMandarACocina()
            esperarQueLlegueAlPunto()

            Dispositivo.crearArchivo(archivo(paso, LISTO))
            esperarALaMaquina(archivo(paso, HECHO), "canceló un pedido con ESC-7")
            val textoDelCancelado = Dispositivo.leerArchivo(archivo(paso, HECHO)).trim()
            val cancelado = textoDelCancelado.toIntOrNull()
                ?: throw AssertionError(
                    "La máquina no anotó el id del pedido cancelado: \"$textoDelCancelado\""
                )
            espera.soltar()

            esperar("el aviso al pie dice \"$AL_PIE_A_MEDIAS\"") {
                elAvisoAlPieDice(AL_PIE_A_MEDIAS)
            }
            capturar("O-15-al-pie")
            esperar("$MESA_4 sale de Pendientes") {
                elegida(PESTANA_PENDIENTES) && !hayTag(MESA_4)
            }
            assertFalse("Se ve $PASTA en Pendientes", existe(hasText(PASTA, substring = true)))

            elegir(PESTANA_INGRESADAS)
            esperar("$MESA_4 en Ingresadas con $MILANESA y $PROVOLETA") {
                estaEn(MESA_4, MILANESA) && estaEn(MESA_4, PROVOLETA)
            }
            assertFalse("$PASTA está en $MESA_4 en Ingresadas", estaEn(MESA_4, PASTA))
            assertFalse("Se ve $PASTA en Ingresadas", existe(hasText(PASTA, substring = true)))

            val lineas = lineasDeLaAccion()
            val revisiones = lineas.de("revision previa")
            assertEquals("Revisiones previas: $revisiones", 1, revisiones.size)
            val aMandar = ids(revisiones[0].datos["a-mandar"])
            assertEquals(3, ids(revisiones[0].datos["vistos"]).size)
            assertEquals(3, aMandar.size)
            assertTrue("El cancelado $cancelado no estaba en a-mandar", cancelado in aMandar)

            val envios = lineas.de("envio a cocina")
            assertEquals(aMandar.sorted(), envios.mapNotNull { it.datos["pedido"]?.toIntOrNull() })
            val resultados = lineas.de("resultado del envio a cocina")
            assertEquals("Resultados: $resultados", 3, resultados.size)
            val rechazados = resultados.filter { it.datos["resultado"] == "rechazada" }
            assertEquals(listOf("$cancelado"), rechazados.map { it.datos["pedido"] })
            assertEquals(listOf("409"), rechazados.map { it.datos["codigo"] })
            val hechas = resultados.filter { it.datos["resultado"] == "hecha" }
            assertEquals(
                (aMandar - cancelado).sorted(),
                hechas.mapNotNull { it.datos["pedido"]?.toIntOrNull() }.sorted()
            )
        } finally {
            espera.soltar()
        }
    }

    // ---------- HU-04.h5 ----------

    @Test
    fun HU_04_h5_dosToquesSeguidosMandanUnPutPorPedido() {
        val paso = "h5"
        limpiarArchivos(paso, "O-12", "O-12b")
        iniciarSesion()
        esperarLaMesa4Con(MILANESA, PROVOLETA)

        // Los dos toques, sin que se dibuje nada en el medio: con el reloj de Compose parado, el
        // segundo encuentra el botón como estaba antes del primero.
        val boton = botonDeLaMesa4()
        boton.performScrollTo()
        compose.mainClock.autoAdvance = false
        try {
            boton.performClick()
            boton.performClick()
        } finally {
            compose.mainClock.autoAdvance = true
        }

        esperar("el aviso al pie dice \"$AL_PIE_TERMINADO\" y $MESA_4 salió de Pendientes") {
            elAvisoAlPieDice(AL_PIE_TERMINADO) && elegida(PESTANA_PENDIENTES) && !hayTag(MESA_4)
        }
        capturar("O-12")

        elegir(PESTANA_INGRESADAS)
        esperar("$MESA_4 en Ingresadas con $MILANESA y $PROVOLETA") {
            estaEn(MESA_4, MILANESA) && estaEn(MESA_4, PROVOLETA)
        }
        capturar("O-12b")

        val lineas = lineasDeLaAccion()
        assertEquals(1, lineas.de("revision previa").size)
        val envios = lineas.de("envio a cocina").mapNotNull { it.datos["pedido"] }
        assertEquals("Envíos: $envios", 2, envios.size)
        assertEquals(2, envios.toSet().size)
        val resultados = lineas.de("resultado del envio a cocina")
        assertEquals(2, resultados.size)
        assertTrue(
            "No todos los envíos salieron hechos: $resultados",
            resultados.all { it.datos["resultado"] == "hecha" }
        )
        assertEquals(envios.toSet(), resultados.mapNotNull { it.datos["pedido"] }.toSet())
        assertEquals(2, lineas.de("accion enviada").size)
        assertEquals(1, lineas.de("accion terminada").size)
    }

    // ---------- Capturas ----------

    @Test
    fun capturaO13_elEnvioEnCursoDiceMandandoYNoSePuedeTocar() {
        val paso = "o13"
        limpiarArchivos(paso, "O-13")
        iniciarSesion()
        esperarLaMesa4Con(MILANESA, PASTA, PROVOLETA)

        try {
            espera.armar()
            tocarMandarACocina()
            esperarQueLlegueAlPunto()

            esperar("el botón de $MESA_4 dice \"$MANDANDO\"") { elBotonDice(MANDANDO) }
            botonDeLaMesa4().assertIsDisplayed().assertIsNotEnabled()
            capturar("O-13")

            espera.soltar()
            esperar("$MESA_4 sale de Pendientes") {
                elegida(PESTANA_PENDIENTES) && !hayTag(MESA_4)
            }
        } finally {
            espera.soltar()
        }
    }

    @Test
    fun capturaO14_elEnvioSinRespuestaAvisaYQuedaActualizando() {
        val paso = "o14"
        limpiarArchivos(paso, "O-14")
        iniciarSesion()
        esperarLaMesa4Con(MILANESA, PASTA, PROVOLETA)

        var pidioVolver = false
        try {
            espera.armar()
            tocarMandarACocina()
            esperarQueLlegueAlPunto()

            Dispositivo.crearArchivo(archivo(paso, LISTO))
            esperarALaMaquina(archivo(paso, HECHO), "pausó la réplica")
            espera.soltar()

            esperar(
                "el aviso de $MESA_4 dice el envío fallido y el botón \"$ACTUALIZANDO\"",
                TOPE_FALLIDO_MS
            ) {
                elAvisoDeLaMesaDice(FALLIDO) && elBotonDice(ACTUALIZANDO)
            }
            capturar("O-14")

            Dispositivo.crearArchivo(archivo(paso, VOLVER))
            pidioVolver = true
            esperarALaMaquina(archivo(paso, REANUDADA), "reanudó la réplica")
            esperar("el botón vuelve a \"$MANDAR\", o $MESA_4 sale de Pendientes") {
                (elBotonDice(MANDAR) && elBotonSePuedeTocar()) || !hayTag(MESA_4)
            }

            val lineas = lineasDeLaAccion()
            val envios = lineas.de("envio a cocina")
            assertEquals("Envíos: $envios", 1, envios.size)
            val resultados = lineas.de("resultado del envio a cocina")
            assertEquals(1, resultados.size)
            assertEquals("sin-respuesta", resultados[0].datos["resultado"])
            assertEquals(envios[0].datos["pedido"], resultados[0].datos["pedido"])
        } finally {
            espera.soltar()
            // Si la prueba falló en el medio, la máquina igual reanuda la réplica.
            if (!pidioVolver) Dispositivo.crearArchivo(archivo(paso, VOLVER))
        }
    }

    @Test
    fun capturaO16_elPedidoQueLlegaDuranteElEnvioQuedaConSuAviso() {
        val paso = "o16"
        limpiarArchivos(paso, "O-16")
        iniciarSesion()
        esperarLaMesa4Con(MILANESA)

        try {
            espera.armar()
            tocarMandarACocina()
            esperarQueLlegueAlPunto()

            Dispositivo.crearArchivo(archivo(paso, LISTO))
            esperarALaMaquina(archivo(paso, HECHO), "confirmó $AGUA con ESC-2")
            esperar("$AGUA se ve en $MESA_4") { estaEn(MESA_4, AGUA) }
            espera.soltar()

            esperar("$MESA_4 queda con $AGUA y el aviso de información") {
                elegida(PESTANA_PENDIENTES) &&
                    elAvisoDeLaMesaDice(LLEGO_UN_PEDIDO) &&
                    estaEn(MESA_4, AGUA) &&
                    !estaEn(MESA_4, MILANESA)
            }
            capturar("O-16")

            elegir(PESTANA_INGRESADAS)
            esperar("$MESA_4 en Ingresadas con $MILANESA") { estaEn(MESA_4, MILANESA) }
            assertFalse("$AGUA está en $MESA_4 en Ingresadas", estaEn(MESA_4, AGUA))

            val lineas = lineasDeLaAccion()
            val revisiones = lineas.de("revision previa")
            assertEquals(1, revisiones.size)
            val aMandar = ids(revisiones[0].datos["a-mandar"])
            assertEquals(1, ids(revisiones[0].datos["vistos"]).size)
            assertEquals(1, aMandar.size)
            val envios = lineas.de("envio a cocina")
            assertEquals("Envíos: $envios", 1, envios.size)
            assertEquals(aMandar.map { "$it" }, envios.mapNotNull { it.datos["pedido"] })
        } finally {
            espera.soltar()
        }
    }

    private companion object {
        /** El prefijo de los archivos con que la prueba y la máquina se avisan. */
        const val BASE = "/data/local/tmp/tabbie-cocina"
        const val LISTO = "listo"
        const val HECHO = "hecho"
        const val VOLVER = "volver"
        const val REANUDADA = "reanudada"
        const val CAPTURA = "captura"
        const val CAPTURADA = "capturada"

        const val MESA_4 = "mesa-4"
        const val BOTON_4 = "mandar-a-cocina-4"
        const val AVISO_4 = "aviso-mesa-4"
        const val AVISO_AL_PIE = "aviso-al-pie"
        const val PESTANA_PENDIENTES = "pestana-pendientes"
        const val PESTANA_INGRESADAS = "pestana-ingresadas"

        const val MILANESA = "Milanesa napolitana"
        const val PASTA = "Pasta con salsa"
        const val PROVOLETA = "Provoleta"
        const val AGUA = "Agua mineral"

        const val MANDAR = "Mandar a cocina"
        const val MANDANDO = "Mandando…"
        const val ACTUALIZANDO = "Actualizando…"
        const val FALLIDO =
            "No se pudo confirmar el envío. Revisa la mesa antes de volver a intentar."
        const val LLEGO_UN_PEDIDO = "Llegó un pedido nuevo durante el envío y quedó en Pendientes."
        const val AL_PIE_TERMINADO = "Pedidos de la mesa 4 mandados a cocina."
        const val AL_PIE_A_MEDIAS = "1 pedido de la mesa 4 no se mandó a cocina."

        /** Lo más que se espera a la máquina. */
        const val TOPE_MAQUINA_MS = 60_000L

        /** Lo más que se espera a que la acción llegue al punto de espera. */
        const val TOPE_PUNTO_MS = 30_000L

        /** O-14: el PUT sin respuesta (10 s) y la actualización sin respuesta, con margen. */
        const val TOPE_FALLIDO_MS = 45_000L
    }
}
