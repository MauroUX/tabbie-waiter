// Change tk-10-tarjeta-y-cronometro (TK-10) · La tarjeta de "Órdenes" y el cronómetro en el
// emulador, contra la réplica con Firebase (perfil local.env), en la variante local (design D10,
// DP-204): HU-02.c4, HU-02.c5 con HU-02.h3, HU-02.h4 y HU-02.h5, un método por scenario (c5 y h3
// juntos), con las capturas de O-05, O-08, O-09 (cada nivel, el tercero en sus dos fases) y O-10.
// Siempre la mesa 1 del restaurante 1, cuyos umbrales en los datos iniciales son 60, 120 y 180 s.
// Lo lanza android/scripts/tarjeta-en-dispositivo.sh, un método por vez: antes de cada uno recrea la
// base, borra los datos de la app, prepara los datos con el simulador y deja en $BASE.datos líneas
// clave=valor (escrito con mv, para que la prueba no lo lea a medias). No entra en "todas las
// pruebas" del dispositivo: necesita la máquina al lado.
// Lo que prepara la máquina antes de cada método, y lo que deja en $BASE.datos:
// - c4: ESC-1 con 2 comensales, ESC-2, ESC-4 (el pedido de ayuda) y cobro-otra-tablet
//   --dejar-pagado 2000 en la mesa 1. Deja total=<el total de la sesión en T05, como texto
//   decimal> y createdAt=<el createdAt de la sesión en T05, ISO 8601>.
// - c5h3: ESC-1 y ESC-2 en la mesa 1, justo antes de lanzar el método, para que la prueba vea el
//   nivel 0 (los primeros 60 s). Deja confirmedAt=<el confirmedAt más antiguo de la mesa 1 en T05,
//   ISO 8601>.
// - h4: ESC-1 y ESC-2 en la mesa 1. No deja datos.
// - h5: ESC-1 en la mesa 1. No deja datos.
// La prueba y la máquina se hablan con archivos de /data/local/tmp, desde el shell de la
// instrumentación:
// - captura: la prueba crea $BASE.captura.<nombre>.listo y espera $BASE.captura.<nombre>.hecho
//   (tope 60 s), mientras la máquina saca la captura en la carpeta de las capturas del
//   dispositivo; después la prueba comprueba que su pantalla sigue en el estado capturado. Los
//   nombres son O-05, O-08, O-09-nivel-0, O-09-nivel-1, O-09-nivel-2, O-09-nivel-3,
//   O-09-nivel-3-alterna y O-10. Para las dos fases del nivel 3 la prueba para el reloj de Compose
//   (autoAdvance = false) en la fase pedida, así la pantalla no cambia durante la captura, y lo
//   vuelve a soltar después.
// - paso h4: la prueba crea $BASE.h4.listo, con la píldora a la vista; la máquina corre
//   cobro-otra-tablet --dejar-saldo 0 en la mesa 1 y crea $BASE.h4.hecho con
//   hora=<ms de System.currentTimeMillis() del dispositivo, tomada justo antes del cobro>.
// Toda espera tiene una condición y un tope, y se mide con SystemClock.elapsedRealtime() del
// dispositivo. La hora del reloj del dispositivo (System.currentTimeMillis) se usa solo para
// comparar con las fechas de T05 que deja la máquina, con la tolerancia de cada criterio: 1 min para
// la ocupación y 2 s para el tiempo de la píldora (el reloj de Docker y el del emulador no
// coinciden, design, riesgos). La cuenta llega por argumentos de instrumentación y nunca va a un
// mensaje.
package com.tabbie.waiter.ordenes

import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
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
import com.tabbie.waiter.BuildConfig
import com.tabbie.waiter.Dispositivo
import com.tabbie.waiter.MainActivity
import com.tabbie.waiter.SinSesionGuardada
import com.tabbie.waiter.comun.ui.formatearMonto
import com.tabbie.waiter.iniciarSesionPorLaPantalla
import java.math.BigDecimal
import java.time.OffsetDateTime
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TarjetaDispositivoTest {
    @get:Rule(order = 0)
    val sinSesion = SinSesionGuardada()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    // ---------- Archivos con la máquina ----------

    private fun ahora(): Long = SystemClock.elapsedRealtime()

    /** La hora del reloj del dispositivo, en ms desde la época: solo para comparar con T05. */
    private fun horaDelDispositivoMs(): Long = System.currentTimeMillis()

    private fun archivo(paso: String, respuesta: String) = "$BASE.$paso.$respuesta"

    private fun limpiarArchivos(paso: String) {
        listOf(LISTO, HECHO).forEach { Dispositivo.borrarArchivo(archivo(paso, it)) }
    }

    /** Las líneas clave=valor de [ruta]; las que no tienen "=" se ignoran. */
    private fun claves(ruta: String): Map<String, String> = Dispositivo.leerArchivo(ruta)
        .lines()
        .mapNotNull { linea ->
            val corte = linea.indexOf('=')
            if (corte <= 0) {
                null
            } else {
                linea.substring(0, corte).trim() to linea.substring(corte + 1).trim()
            }
        }
        .toMap()

    /** El dato [clave] que la máquina dejó en $BASE.datos para este método. */
    private fun dato(clave: String): String = claves(DATOS)[clave]?.takeIf { it.isNotEmpty() }
        ?: throw AssertionError("La máquina no dejó $clave en $DATOS")

    /** Una fecha ISO 8601 de [clave] en $BASE.datos, en ms desde la época. */
    private fun fechaDe(clave: String): Long {
        val texto = dato(clave)
        return try {
            OffsetDateTime.parse(texto).toInstant().toEpochMilli()
        } catch (ilegible: RuntimeException) {
            throw AssertionError("$clave en $DATOS no es una fecha ISO 8601: \"$texto\"", ilegible)
        }
    }

    /** Espera a que la máquina cree [ruta], hasta [topeMs]. */
    private fun esperarArchivo(ruta: String, topeMs: Long, que: String) {
        val desde = ahora()
        compose.waitUntil("la máquina $que, en $topeMs ms o menos", topeMs) {
            Dispositivo.existeArchivo(ruta)
        }
        assertTrue("La máquina no avisó en $topeMs ms: $que", ahora() - desde <= topeMs + 1_000)
    }

    /** [epochMs], del reloj del dispositivo, pasado a la base de [ahora]. */
    private fun enLaBaseDeAhora(epochMs: Long): Long = ahora() - (horaDelDispositivoMs() - epochMs)

    /** La hora=<ms> que la máquina anotó en [ruta], pasada a la base de [ahora]. */
    private fun horaDeLaMaquina(ruta: String, que: String): Long {
        val texto = claves(ruta)["hora"]
        val marca = texto?.toLongOrNull()
            ?: throw AssertionError(
                "La máquina no anotó la hora de $que en $ruta: el archivo dice \"$texto\""
            )
        return enLaBaseDeAhora(marca)
    }

    /**
     * Le pide a la máquina la captura [nombre] y espera a que la saque. Después, [sigue] tiene que
     * seguir cumpliéndose: la captura muestra el estado que la prueba comprobó.
     */
    private fun capturar(nombre: String, que: String, sigue: () -> Boolean) {
        val paso = "captura.$nombre"
        limpiarArchivos(paso)
        Dispositivo.crearArchivo(archivo(paso, LISTO))
        esperarArchivo(archivo(paso, HECHO), TOPE_CAPTURA_MS, "sacó la captura $nombre")
        assertTrue("Después de la captura $nombre ya no se cumple: $que", sigue())
    }

    private fun anotar(que: String) {
        Log.i(ETIQUETA_DE_TIEMPOS, que)
    }

    /**
     * Espera a que se cumpla [condicion], con [topeMs] contados desde [desde], y devuelve cuántos ms
     * pasaron desde [desde] hasta que la vio cumplida por primera vez.
     */
    private fun esperarDesde(
        desde: Long,
        topeMs: Long,
        que: String,
        condicion: () -> Boolean
    ): Long {
        var cuando = if (condicion()) ahora() else -1L
        if (cuando < 0) {
            val restante = topeMs - (ahora() - desde)
            assertTrue("$que: el tope de $topeMs ms se venció antes de esperar", restante > 0)
            compose.waitUntil("$que, en $topeMs ms o menos", restante) {
                val cumple = condicion()
                if (cumple) cuando = ahora()
                cumple
            }
        }
        val ms = cuando - desde
        assertTrue("$que: tardó $ms ms y el tope es $topeMs ms", ms <= topeMs)
        return ms
    }

    private fun esperar(
        que: String,
        topeMs: Long = Dispositivo.ESPERA_MS,
        condicion: () -> Boolean
    ) {
        esperarDesde(ahora(), topeMs, que, condicion)
    }

    // ---------- Lo que se mira (en el árbol sin fusionar) ----------

    private fun existe(buscado: SemanticsMatcher): Boolean =
        compose.onAllNodes(buscado, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun hayTag(tag: String): Boolean = existe(hasTestTag(tag))

    private fun seVe(tag: String): Boolean = try {
        compose.onNodeWithTag(tag, useUnmergedTree = true).assertIsDisplayed()
        true
    } catch (noSeVe: AssertionError) {
        false
    }

    private fun esODentroDe(tag: String) = hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))

    /**
     * Los textos de [tag] y de lo que tiene adentro, de arriba abajo y de izquierda a derecha,
     * unidos por un espacio y con los espacios repetidos juntados.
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

    /** Las descripciones de [tag] y de lo que tiene adentro. */
    private fun descripcionesDe(tag: String): List<String> = compose
        .onAllNodes(esODentroDe(tag), useUnmergedTree = true)
        .fetchSemanticsNodes()
        .flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }

    /** Todos los textos de la pantalla: los escritos y las descripciones. */
    private fun textosDeLaPantalla(): List<String> = compose
        .onAllNodes(SemanticsMatcher("cualquier nodo") { true }, useUnmergedTree = true)
        .fetchSemanticsNodes()
        .flatMap { nodo ->
            nodo.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                nodo.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        }

    private fun elegida(tag: String): Boolean =
        existe(hasTestTag(tag) and (isSelected() or hasAnyDescendant(isSelected())))

    private fun elegir(tag: String) {
        compose.onNodeWithTag(tag).performClick()
        esperar("la pestaña $tag está elegida") { elegida(tag) }
    }

    // ---------- La píldora ----------

    /** Los segundos que dice la píldora de la mesa 1 ("mm:ss" o "h:mm:ss"), o null si no está. */
    private fun segundosDeLaPildora(): Long? {
        if (!hayTag(CRONOMETRO_1)) return null
        val partes = textoDe(CRONOMETRO_1).split(':').map { it.toLongOrNull() ?: return null }
        return when (partes.size) {
            2 -> partes[0] * 60 + partes[1]
            3 -> partes[0] * 3600 + partes[1] * 60 + partes[2]
            else -> null
        }
    }

    /** La descripción de la píldora de la mesa 1 termina con [nivel]. */
    private fun pildoraEnElNivel(nivel: String): Boolean =
        descripcionesDe(CRONOMETRO_1).any { it.startsWith("Demora de ") && it.endsWith(", $nivel") }

    /**
     * El tiempo de la píldora coincide con el que pasó desde [confirmadoMs] según el reloj del
     * dispositivo, con [TOLERANCIA_PILDORA_S] de tolerancia.
     */
    private fun elTiempoCoincideCon(confirmadoMs: Long) {
        val enLaPildora = segundosDeLaPildora()
            ?: throw AssertionError("La píldora no dice un tiempo: \"${textoDe(CRONOMETRO_1)}\"")
        val esperado = (horaDelDispositivoMs() - confirmadoMs) / 1000
        anotar("pildora segundos=$enLaPildora esperado=$esperado")
        assertTrue(
            "La píldora dice $enLaPildora s y desde el confirmedAt pasaron $esperado s",
            abs(enLaPildora - esperado) <= TOLERANCIA_PILDORA_S
        )
    }

    /**
     * Para el reloj de Compose en la fase pedida del parpadeo (segundo par, la base; impar, la
     * alterna), cuando ya pasó la transición de 300 ms, corre [mientras] y lo vuelve a soltar.
     */
    private fun enLaFase(alterna: Boolean, mientras: () -> Unit) {
        val desde = if (alterna) 1_400L else 400L
        esperar("el reloj llega a la fase ${if (alterna) "alterna" else "base"}", 3_000L) {
            (horaDelDispositivoMs() % 2_000) in desde until desde + 400
        }
        compose.mainClock.autoAdvance = false
        try {
            mientras()
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    // ---------- La ocupación ----------

    /** Los minutos que dice la ocupación de la mesa 1, o null si no se entiende. */
    private fun minutosDeLaOcupacion(): Long? {
        val texto = textoDe(OCUPACION_1).removePrefix("Ocupada hace ").trim()
        if (texto == "menos de 1 min") return 0
        Regex("""^(\d+) min$""").find(texto)?.let { return it.groupValues[1].toLong() }
        val horas = Regex("""^(\d+) h (\d{2}) min$""").find(texto) ?: return null
        return horas.groupValues[1].toLong() * 60 + horas.groupValues[2].toLong()
    }

    // ---------- Pasos comunes ----------

    private fun iniciarSesion() {
        assumeTrue("Solo en la variante local", BuildConfig.FLAVOR == "local")
        Dispositivo.limpiarLogcat()
        compose.iniciarSesionPorLaPantalla(Dispositivo.emailMozo(), Dispositivo.contrasenaMozo())
    }

    private fun esperarLaMesa1() {
        esperar("se ve $MESA_1 en Órdenes") { seVe(MESA_1) }
    }

    // ---------- HU-02.c4 ----------

    @Test
    fun HU_02_c4_laMesa1MuestraDosComensalesLoPagadoLaAyudaYLaOcupacion() {
        val total = BigDecimal(dato("total"))
        val creadaMs = fechaDe("createdAt")
        val montos = "Pagado $${NBSP}2.000,00 de ${formatearMonto(total)}"
        iniciarSesion()
        esperarLaMesa1()

        esperar("$MESA_1 dice \"2 comensales\", \"$montos\" y Pide ayuda") {
            textoDe(COMENSALES_1) == "2 comensales" &&
                textoDe(MONTOS_1) == montos &&
                hayTag(AYUDA_1)
        }
        assertEquals("2 comensales", textoDe(COMENSALES_1))
        assertEquals(montos, textoDe(MONTOS_1))
        assertEquals("Pide ayuda", textoDe(AYUDA_1))
        assertTrue(
            "La ayuda no se describe como Pedido de ayuda: ${descripcionesDe(AYUDA_1)}",
            descripcionesDe(AYUDA_1).contains("Pedido de ayuda")
        )

        val minutos = minutosDeLaOcupacion()
            ?: throw AssertionError("La ocupación no se entiende: \"${textoDe(OCUPACION_1)}\"")
        val esperados = (horaDelDispositivoMs() - creadaMs) / 60_000
        anotar("ocupacion minutos=$minutos esperados=$esperados")
        assertTrue(
            "La ocupación dice $minutos min y desde el createdAt pasaron $esperados min",
            abs(minutos - esperados) <= TOLERANCIA_OCUPACION_MIN
        )

        capturar("O-08", "$MESA_1 con comensales, montos y Pide ayuda") {
            textoDe(COMENSALES_1) == "2 comensales" &&
                textoDe(MONTOS_1) == montos &&
                hayTag(AYUDA_1)
        }
    }

    // ---------- HU-02.c5 y HU-02.h3 ----------

    @Test
    fun HU_02_c5_h3_enIngresadasLaMesa1PasaPorLosCuatroNivelesDesdeSuConfirmedAt() {
        val confirmadoMs = fechaDe("confirmedAt")
        iniciarSesion()
        esperarLaMesa1()

        // Manda a cocina desde la app: después tiene todo en "Ingresadas" (HU-02.h3).
        esperar("$BOTON_1 se puede tocar en Pendientes") {
            elegida(PESTANA_PENDIENTES) && existe(hasTestTag(BOTON_1) and isEnabled())
        }
        compose.onNode(hasTestTag(BOTON_1), useUnmergedTree = true).performScrollTo().performClick()
        esperar("$MESA_1 sale de Pendientes") { elegida(PESTANA_PENDIENTES) && !hayTag(MESA_1) }
        elegir(PESTANA_INGRESADAS)
        esperar("se ve $MESA_1 con su píldora en Ingresadas") {
            seVe(MESA_1) && hayTag(CRONOMETRO_1)
        }
        // Nivel 0: los primeros 60 s, así que va antes que la captura de O-05.
        assertTrue(
            "Ya pasó el nivel 0: la máquina tiene que correr ESC-2 justo antes del método " +
                "(píldora en ${segundosDeLaPildora()} s)",
            pildoraEnElNivel(EN_TIEMPO)
        )
        elTiempoCoincideCon(confirmadoMs)
        capturar("O-09-nivel-0", "$MESA_1 en tiempo") { pildoraEnElNivel(EN_TIEMPO) }

        capturar("O-05", "$MESA_1 con su píldora en Ingresadas") {
            elegida(PESTANA_INGRESADAS) && hayTag(CRONOMETRO_1)
        }

        val inicio = enLaBaseDeAhora(confirmadoMs)
        listOf(
            Triple(PRIMER_UMBRAL, 61L, "O-09-nivel-1"),
            Triple(SEGUNDO_UMBRAL, 121L, "O-09-nivel-2")
        ).forEach { (nivel, segundos, captura) ->
            esperarDesde(inicio, (segundos + MARGEN_NIVEL_S) * 1000, "la píldora dice $nivel") {
                pildoraEnElNivel(nivel)
            }
            elTiempoCoincideCon(confirmadoMs)
            capturar(captura, "$MESA_1 con $nivel") { pildoraEnElNivel(nivel) }
        }

        esperarDesde(inicio, (181L + MARGEN_NIVEL_S) * 1000, "la píldora dice $TERCER_UMBRAL") {
            pildoraEnElNivel(TERCER_UMBRAL)
        }
        elTiempoCoincideCon(confirmadoMs)
        listOf(
            false to "O-09-nivel-3",
            true to "O-09-nivel-3-alterna"
        ).forEach { (alterna, nombre) ->
            enLaFase(alterna) {
                val antes = textoDe(CRONOMETRO_1)
                capturar(nombre, "$MESA_1 con $TERCER_UMBRAL, en la misma fase") {
                    pildoraEnElNivel(TERCER_UMBRAL) && textoDe(CRONOMETRO_1) == antes
                }
            }
        }
        // Sigue contando desde el mismo confirmedAt, con todo en Ingresadas.
        elTiempoCoincideCon(confirmadoMs)
        assertTrue("Ya no está en Ingresadas", elegida(PESTANA_INGRESADAS) && seVe(MESA_1))
    }

    // ---------- HU-02.h4 ----------

    @Test
    fun HU_02_h4_alSaldarDesdeOtraTabletLaPildoraDesapareceEn30sYLaOcupacionSigue() {
        val paso = "h4"
        limpiarArchivos(paso)
        iniciarSesion()
        esperarLaMesa1()
        esperar("se ve $CRONOMETRO_1 y la ocupación de la mesa 1") {
            seVe(CRONOMETRO_1) && hayTag(OCUPACION_1)
        }

        Dispositivo.crearArchivo(archivo(paso, LISTO))
        esperarArchivo(archivo(paso, HECHO), TOPE_MAQUINA_MS, "saldó la mesa 1")
        val cobro = horaDeLaMaquina(archivo(paso, HECHO), "el cobro")

        val ms = esperarDesde(cobro, TOPE_HU_MS, "$CRONOMETRO_1 deja de verse") {
            !hayTag(CRONOMETRO_1)
        }
        anotar("h4 sin-pildora ms=$ms")
        assertTrue(
            "La ocupación ya no está: \"${textoDe(OCUPACION_1)}\"",
            hayTag(OCUPACION_1) && textoDe(OCUPACION_1).startsWith("Ocupada hace ")
        )
        assertTrue("Ya no se ve $MESA_1", seVe(MESA_1))

        capturar("O-10", "$MESA_1 sin píldora y con la ocupación") {
            !hayTag(CRONOMETRO_1) && hayTag(OCUPACION_1)
        }
    }

    // ---------- HU-02.h5 ----------

    /** Ningún texto ni descripción de la pantalla tiene un email, un invitado ni un token. */
    private fun sinDatosSensibles(donde: String) {
        val textos = textosDeLaPantalla()
        listOf("@", "invitado.", "FALSO-NO-ES-MERCADOPAGO").forEach { prohibido ->
            val conProhibido = textos.count { it.contains(prohibido) }
            assertEquals("Hay $conProhibido textos con «$prohibido» en $donde", 0, conProhibido)
        }
    }

    @Test
    fun HU_02_h5_ningunEmailNiTokenEnOrdenesNiEnPagos() {
        iniciarSesion()
        esperarLaMesa1()

        // Control positivo: la tarjeta está dibujada, con los dos invitados contados.
        esperar("$MESA_1 dice Mesa 1 y \"2 comensales\"") {
            textoDe(MESA_1).contains("Mesa 1") && textoDe(COMENSALES_1) == "2 comensales"
        }
        sinDatosSensibles("Órdenes, Pendientes")

        elegir(PESTANA_INGRESADAS)
        sinDatosSensibles("Órdenes, Ingresadas")

        compose.onNodeWithTag(ITEM_PAGOS).performClick()
        esperar("se ve $PAGOS_1 con Mesa 1") {
            seVe(PAGOS_1) && textoDe(PAGOS_1).contains("Mesa 1")
        }
        sinDatosSensibles("Pagos")
    }

    private companion object {
        /** El prefijo de los archivos con que la prueba y la máquina se avisan. */
        const val BASE = "/data/local/tmp/tabbie-tarjeta"
        const val DATOS = "$BASE.datos"
        const val LISTO = "listo"
        const val HECHO = "hecho"

        const val MESA_1 = "mesa-1"
        const val CRONOMETRO_1 = "cronometro-mesa-1"
        const val COMENSALES_1 = "comensales-mesa-1"
        const val OCUPACION_1 = "ocupacion-mesa-1"
        const val MONTOS_1 = "montos-mesa-1"
        const val AYUDA_1 = "ayuda-mesa-1"
        const val BOTON_1 = "mandar-a-cocina-1"
        const val PESTANA_PENDIENTES = "pestana-pendientes"
        const val PESTANA_INGRESADAS = "pestana-ingresadas"
        const val ITEM_PAGOS = "item-pagos"
        const val PAGOS_1 = "pagos-mesa-1"

        /** El espacio sin corte entre $ y el n\u00FAmero (gu\u00EDa, secci\u00F3n 6.1). */
        const val NBSP = "\u00A0"
        const val EN_TIEMPO = "en tiempo"
        const val PRIMER_UMBRAL = "primer umbral superado"
        const val SEGUNDO_UMBRAL = "segundo umbral superado"
        const val TERCER_UMBRAL = "tercer umbral superado"

        /** HU-02.c4: la ocupación, contra el createdAt de T05. */
        const val TOLERANCIA_OCUPACION_MIN = 1L

        /** HU-02.c5: el tiempo de la píldora, contra el confirmedAt de T05. */
        const val TOLERANCIA_PILDORA_S = 2L

        /** HU-02.c5: lo más que se espera cada nivel después de su umbral. */
        const val MARGEN_NIVEL_S = 30L

        /** HU-02.h4: 30 s o menos. */
        const val TOPE_HU_MS = 30_000L

        const val TOPE_MAQUINA_MS = 120_000L
        const val TOPE_CAPTURA_MS = 60_000L

        /** La etiqueta de Logcat con los tiempos, que el script copia a la evidencia. */
        const val ETIQUETA_DE_TIEMPOS = "TabbiePrueba"
    }
}
