// Change tk-14-pagos-solicitudes (TK-14) · "Pagos" en el emulador, contra la réplica con Firebase
// (perfil local.env), en la variante local (design D10 y D12, DP-192 y DP-193): HU-06.c1, HU-06.c2 y
// HU-06.h6 juntos, HU-06.h7, HU-06.h1 (5 repeticiones), HU-06.h3, HU-06.h4 por sus tres vías (cobro,
// cierre y vencimiento), HU-06.h5 (sin red), y los estados P-03 (vacío) y P-01 (carga).
// Lo lanza android/scripts/pagos-en-dispositivo.sh, un método por vez: antes de cada uno recrea la
// base, borra los datos de la app, prepara los datos con el simulador y deja en $BASE.datos líneas
// clave=valor (escrito con mv). No entra en "todas las pruebas" del dispositivo: necesita la máquina.
// La prueba y la máquina se hablan con archivos de /data/local/tmp, desde el shell de la
// instrumentación:
// - captura: la prueba crea $BASE.captura.<nombre>.listo y espera $BASE.captura.<nombre>.hecho
//   (tope 60 s), mientras la máquina saca la captura a 1280×800 y a 1920×1200; después vuelve a
//   comprobar que su pantalla sigue en el estado esperado;
// - paso: la prueba crea $BASE.<paso>.listo y espera $BASE.<paso>.hecho, que la máquina escribe con
//   hora=<ms de System.currentTimeMillis() del dispositivo, tomada justo antes de mandar> y otros
//   datos clave=valor. Sin esa hora, donde se usa, la prueba falla diciendo que no la anotó.
// Toda espera tiene una condición y un tope, y se mide con SystemClock.elapsedRealtime() del
// dispositivo. Los tiempos van a Logcat con la etiqueta TabbiePrueba, para la evidencia; el veredicto
// de los 2 s de HU-06.h1 lo da el script con los relojes comparados (DP-113). La cuenta llega por
// argumentos de instrumentación y nunca va a un mensaje.
package com.tabbie.waiter.pagos

import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tabbie.waiter.BuildConfig
import com.tabbie.waiter.Dispositivo
import com.tabbie.waiter.MainActivity
import com.tabbie.waiter.esperarHasta
import com.tabbie.waiter.iniciarSesionPorLaPantalla
import com.tabbie.waiter.salon.AccesoAlSalonDePrueba
import com.tabbie.waiter.salon.EstadoSalon
import dagger.hilt.android.EntryPointAccessors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PagosDispositivoTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    // ---------- Archivos con la máquina ----------

    private fun ahora(): Long = SystemClock.elapsedRealtime()

    private fun archivo(paso: String, respuesta: String) = "$BASE.$paso.$respuesta"

    private fun limpiarArchivos(paso: String) {
        listOf(LISTO, HECHO).forEach { Dispositivo.borrarArchivo(archivo(paso, it)) }
    }

    /** Las líneas clave=valor de [ruta]; las que no tienen "=" se ignoran. */
    private fun claves(ruta: String): Map<String, String> = Dispositivo.leerArchivo(ruta)
        .lines()
        .mapNotNull { linea ->
            val corte = linea.indexOf('=')
            if (corte <=
                0
            ) {
                null
            } else {
                linea.substring(0, corte).trim() to linea.substring(corte + 1).trim()
            }
        }
        .toMap()

    /** El dato [clave] que la máquina dejó en $BASE.datos para este método. */
    private fun dato(clave: String): String = claves(DATOS)[clave]?.takeIf { it.isNotEmpty() }
        ?: throw AssertionError("La máquina no dejó $clave en $DATOS")

    /** Espera a que la máquina cree [ruta], hasta [topeMs], y devuelve el momento en que la vio. */
    private fun esperarArchivo(ruta: String, topeMs: Long, que: String): Long {
        val desde = ahora()
        while (!Dispositivo.existeArchivo(ruta)) {
            assertTrue("La máquina no avisó en $topeMs ms: $que", ahora() - desde < topeMs)
            SystemClock.sleep(SONDEO_DE_ARCHIVOS_MS)
        }
        return ahora()
    }

    /** [epochMs], del reloj del dispositivo, pasado a la base de [ahora]. */
    private fun enLaBaseDeAhora(epochMs: Long): Long {
        val enAhora = ahora()
        val enLaEpoca = System.currentTimeMillis()
        return enAhora - (enLaEpoca - epochMs)
    }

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
     * La prueba le pide a la máquina el [paso] y espera a que termine (tope [TOPE_MAQUINA_MS]).
     * Devuelve los datos clave=valor del aviso de la máquina.
     */
    private fun pedirPaso(paso: String, que: String): Map<String, String> {
        Dispositivo.crearArchivo(archivo(paso, LISTO))
        esperarArchivo(archivo(paso, HECHO), TOPE_MAQUINA_MS, que)
        return claves(archivo(paso, HECHO))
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

    private fun anotarTiempo(paso: String, que: String, ms: Long) {
        Log.i(ETIQUETA_DE_TIEMPOS, "tiempo paso=$paso que=$que ms=$ms")
    }

    // ---------- Lo que se mira (en el árbol sin fusionar) ----------

    private fun existe(buscado: SemanticsMatcher): Boolean =
        compose.onAllNodes(buscado, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun hayTag(tag: String): Boolean = existe(hasTestTag(tag))

    private fun estaEn(tag: String, texto: String): Boolean =
        existe(hasText(texto, substring = true) and hasAnyAncestor(hasTestTag(tag)))

    private fun hayTexto(texto: String): Boolean = existe(hasText(texto, substring = true))

    private fun seVe(tag: String): Boolean = try {
        compose.onNodeWithTag(tag, useUnmergedTree = true).assertIsDisplayed()
        true
    } catch (noSeVe: AssertionError) {
        false
    }

    private fun item(id: String) = "solicitud-$id"

    private fun tarjeta(numero: Int) = "pagos-mesa-$numero"

    private val esItem = SemanticsMatcher("testTag que empieza por solicitud-") {
        it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(PREFIJO_ITEM) == true
    }

    /** Los requestId de los ítems que hay en la pantalla. */
    private fun idsALaVista(): Set<String> = compose
        .onAllNodes(esItem, useUnmergedTree = true)
        .fetchSemanticsNodes()
        .mapNotNull { it.config.getOrNull(SemanticsProperties.TestTag)?.removePrefix(PREFIJO_ITEM) }
        .toSet()

    private val enLaInsignia =
        hasTestTag(INSIGNIA) and hasAnyAncestor(hasTestTag(ITEM_PAGOS))

    /** El número de la insignia de "Pagos", leído de su descripción; sin insignia, 0. */
    private fun insignia(): Int {
        val nodos = compose.onAllNodes(enLaInsignia, useUnmergedTree = true).fetchSemanticsNodes()
        val descripcion = nodos.firstOrNull()
            ?.config?.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull()
            ?: return 0
        return Regex("""^(\d+) solicitud""").find(descripcion)?.groupValues?.getOrNull(1)
            ?.toIntOrNull()
            ?: throw AssertionError("La insignia dice \"$descripcion\", que no es un conteo")
    }

    /** Lo que se lee dentro de la insignia de "Pagos". */
    private fun textoDeLaInsignia(): String = compose
        .onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Text) and
                (enLaInsignia or hasAnyAncestor(enLaInsignia)),
            useUnmergedTree = true
        )
        .fetchSemanticsNodes()
        .joinToString("") { nodo ->
            nodo.config[SemanticsProperties.Text].joinToString("") { it.text }
        }

    /** Todos los textos de la pantalla: los escritos y las descripciones. */
    private fun textosDeLaPantalla(): List<String> = compose
        .onAllNodes(SemanticsMatcher("cualquiera") { true }, useUnmergedTree = true)
        .fetchSemanticsNodes()
        .flatMap { nodo ->
            nodo.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                nodo.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        }

    private fun boton(id: String, rotulo: String) = compose.onNode(
        hasClickAction() and
            (hasText(rotulo) or hasAnyDescendant(hasText(rotulo))) and
            hasAnyAncestor(hasTestTag(item(id))),
        useUnmergedTree = true
    )

    // ---------- Pasos comunes ----------

    private fun iniciarSesion() {
        assumeTrue("Solo en la variante local", BuildConfig.FLAVOR == "local")
        Dispositivo.limpiarLogcat()
        compose.iniciarSesionPorLaPantalla(Dispositivo.emailMozo(), Dispositivo.contrasenaMozo())
    }

    private fun abrirPagos() {
        compose.esperarHasta("aparece $ITEM_PAGOS en la barra") { hayTag(ITEM_PAGOS) }
        compose.onNodeWithTag(ITEM_PAGOS).performClick()
        compose.esperarHasta("se ve $PANTALLA") { seVe(PANTALLA) }
    }

    private fun esperarLaSolicitud(id: String) {
        compose.esperarHasta("se ve ${item(id)}") { seVe(item(id)) }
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

    /**
     * Sondea la réplica desde el shell de la instrumentación con una petición HTTP por nc, hasta que
     * la respuesta empieza por "HTTP/" (tope [topeMs]), como HU-02.h6 sin red. Devuelve ese momento.
     */
    private fun esperarQueLaReplicaResponda(topeMs: Long): Long {
        val url = Uri.parse(BuildConfig.URL_BASE)
        val host = checkNotNull(url.host) { "La URL base de la variante no tiene host" }
        val puerto = if (url.port > 0) url.port else PUERTO_HTTP
        val desde = ahora()
        while (true) {
            val respuesta = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Dispositivo.correrEnShellConEntrada("nc -w 1 -q 1 $host $puerto", PETICION_HTTP)
            } else {
                ""
            }
            if (respuesta.startsWith("HTTP/")) return ahora()
            assertTrue(
                "La réplica no volvió a responder al dispositivo en $topeMs ms",
                ahora() - desde < topeMs
            )
            SystemClock.sleep(SONDEO_DE_LA_REPLICA_MS)
        }
    }

    // ---------- HU-06.c1, HU-06.c2 y HU-06.h6 ----------

    @Test
    fun HU_06_c1_c2_h6_dosMesasLaSolicitudDe1500PorPosConSuNombreYNingunEmail() {
        val id = dato("solicitud")
        val nombre = dato("nombre")
        iniciarSesion()
        abrirPagos()
        esperarLaSolicitud(id)

        // HU-06.c1: las dos tarjetas, en orden, y la de la mesa 2 sin solicitudes.
        compose.esperarHasta("se ven ${tarjeta(1)} y ${tarjeta(2)}") {
            seVe(tarjeta(1)) && seVe(tarjeta(2))
        }
        val uno = compose.onNodeWithTag(tarjeta(1), useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val dos = compose.onNodeWithTag(tarjeta(2), useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        assertTrue(
            "${tarjeta(1)} no va antes que ${tarjeta(2)}",
            uno.top < dos.top || (uno.top == dos.top && uno.left < dos.left)
        )
        assertTrue(
            "La solicitud no está en ${tarjeta(1)}",
            existe(
                hasTestTag(item(id)) and hasAnyAncestor(hasTestTag(tarjeta(1)))
            )
        )
        assertTrue(
            "${tarjeta(2)} no dice $SIN_SOLICITUDES",
            estaEn(tarjeta(2), SIN_SOLICITUDES)
        )
        assertFalse(
            "${tarjeta(2)} tiene un ítem",
            existe(esItem and hasAnyAncestor(hasTestTag(tarjeta(2))))
        )

        // HU-06.c2: el ítem.
        listOf(nombre, "$${NBSP}1.500,00", "Propina $${NBSP}150,00", "POS").forEach {
            assertTrue("${item(id)} no dice \"$it\"", estaEn(item(id), it))
        }
        boton(id, CONFIRMAR).assertIsDisplayed()
        boton(id, ELIMINAR).assertIsDisplayed()
        compose.esperarHasta("la insignia de Pagos dice 1") { insignia() == 1 }
        assertEquals("1", textoDeLaInsignia())

        // HU-06.h6: ningún email ni texto con @.
        val conArroba = textosDeLaPantalla().filter { it.contains("@") }
        assertTrue("Hay textos con @ en la pantalla: ${conArroba.size}", conArroba.isEmpty())

        capturar("P-04", "la solicitud en ${tarjeta(1)} y la insignia en 1") {
            seVe(item(id)) && estaEn(item(id), nombre) && insignia() == 1
        }
    }

    // ---------- HU-06.h7 ----------

    @Test
    fun HU_06_h7_laSolicitudDeEsc6DiceComensalSinIdentificar() {
        val id = dato("solicitud")
        val nombre = claves(DATOS)["nombre"].orEmpty()
        iniciarSesion()
        abrirPagos()
        esperarLaSolicitud(id)

        assertTrue(
            "La solicitud no está en ${tarjeta(3)}",
            existe(hasTestTag(item(id)) and hasAnyAncestor(hasTestTag(tarjeta(3))))
        )
        assertTrue("${item(id)} no dice $SIN_IDENTIFICAR", estaEn(item(id), SIN_IDENTIFICAR))
        if (nombre.isNotBlank()) {
            assertFalse("Se ve el nombre del comensal sin identificar", hayTexto(nombre))
        }
        boton(id, CONFIRMAR).assertIsNotEnabled()

        capturar("P-05", "${item(id)} con $SIN_IDENTIFICAR") {
            seVe(item(id)) && estaEn(item(id), SIN_IDENTIFICAR)
        }
    }

    // ---------- HU-06.h1 ----------

    @Test
    fun HU_06_h1_laSolicitudApareceEn2sOMenosYElIndicadorSube() {
        iniciarSesion()
        abrirPagos()
        compose.esperarHasta("se ve ${tarjeta(1)}") { seVe(tarjeta(1)) }

        for (repeticion in 1..REPETICIONES_H1) {
            val paso = "h1-$repeticion"
            limpiarArchivos(paso)
            val antes = insignia()
            val vistos = idsALaVista()

            Dispositivo.crearArchivo(archivo(paso, LISTO))
            val desde = ahora()
            var nuevo: String? = null
            while (nuevo == null) {
                nuevo = (idsALaVista() - vistos).firstOrNull()
                if (nuevo == null) {
                    val aviso = if (Dispositivo.existeArchivo(archivo(paso, HECHO))) {
                        "avisó"
                    } else {
                        "no avisó"
                    }
                    assertTrue(
                        "Repetición $repeticion: no apareció ninguna solicitud nueva en " +
                            "$TOPE_H1_MS ms (la máquina $aviso que terminó)",
                        ahora() - desde < TOPE_H1_MS
                    )
                    SystemClock.sleep(SONDEO_DEL_ARBOL_MS)
                }
            }
            Log.i(
                ETIQUETA_DE_TIEMPOS,
                "HU-06.h1 repeticion=$repeticion solicitud=$nuevo " +
                    "visible=${System.currentTimeMillis()}"
            )
            assertTrue(
                "La solicitud nueva no está en ${tarjeta(1)}",
                existe(
                    hasTestTag(item(nuevo)) and hasAnyAncestor(hasTestTag(tarjeta(1)))
                )
            )
            compose.waitUntil("la insignia sube de $antes a ${antes + 1}", TOPE_INSIGNIA_MS) {
                insignia() == antes + 1
            }
            esperarArchivo(archivo(paso, HECHO), TOPE_MAQUINA_MS, "terminó la repetición $paso")
        }
    }

    // ---------- HU-06.h3 (la tablet A es el simulador) ----------

    @Test
    fun HU_06_h3_laSolicitudEliminadaEnOtraTabletDejaDeVerseEn30sOMenosYElIndicadorBaja() {
        val paso = "h3"
        limpiarArchivos(paso)
        val id = dato("solicitud")
        iniciarSesion()
        abrirPagos()
        esperarLaSolicitud(id)
        compose.esperarHasta("la insignia cuenta la solicitud") { insignia() >= 1 }
        val antes = insignia()
        capturar("HU-06.h3-antes", "${item(id)} a la vista con la insignia en $antes") {
            seVe(item(id)) && insignia() == antes
        }

        pedirPaso(paso, "eliminó la solicitud desde la otra tablet")
        val hora = horaDeLaMaquina(archivo(paso, HECHO), "la eliminación")

        val ms = esperarDesde(hora, TOPE_HU_MS, "${item(id)} deja de verse y la insignia baja") {
            !hayTag(item(id)) && insignia() == antes - 1
        }
        anotarTiempo(paso, "dejo-de-verse", ms)
        capturar("HU-06.h3-despues", "sin ${item(id)} y con la insignia en ${antes - 1}") {
            !hayTag(item(id)) && insignia() == antes - 1
        }
    }

    // ---------- HU-06.h4 ----------

    /** La solicitud de la máquina deja de verse en 30 s desde la hora del [paso], y la insignia baja. */
    private fun laSolicitudSeVaConElPaso(
        paso: String,
        que: String,
        ademas: () -> Boolean = { true }
    ) {
        limpiarArchivos(paso)
        val id = dato("solicitud")
        iniciarSesion()
        abrirPagos()
        esperarLaSolicitud(id)
        compose.esperarHasta("la insignia cuenta la solicitud") { insignia() >= 1 }
        val antes = insignia()

        pedirPaso(paso, que)
        val hora = horaDeLaMaquina(archivo(paso, HECHO), que)

        val ms = esperarDesde(hora, TOPE_HU_MS, "${item(id)} deja de verse y la insignia baja") {
            !hayTag(item(id)) && insignia() == antes - 1 && ademas()
        }
        anotarTiempo(paso, "dejo-de-verse", ms)
    }

    @Test
    fun HU_06_h4_cobro_laSolicitudDeLaMesaSaldadaDejaDeVerseEn30sOMenos() {
        laSolicitudSeVaConElPaso("h4-cobro", "cobró desde otra tablet y saldó la mesa 1")
    }

    @Test
    fun HU_06_h4_cierre_laSolicitudDeLaMesaCerradaDejaDeVerseEn30sOMenos() {
        laSolicitudSeVaConElPaso("h4-cierre", "cerró la mesa 1 desde otra tablet") {
            !hayTag(tarjeta(1))
        }
        compose.onNodeWithTag(tarjeta(2), useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun HU_06_h4_vencimiento_laSolicitudVencidaDejaDeVerseEn30sOMenos() {
        val id = dato("solicitud")
        val creada = dato("creada").toLongOrNull()
            ?: throw AssertionError(
                "La máquina no anotó en $DATOS la hora en que creó la solicitud"
            )
        val vencimientoMs = (
            dato("vencimiento").toLongOrNull()
                ?: throw AssertionError("La máquina no anotó en $DATOS el vencimiento")
            ) * 1_000
        val desde = enLaBaseDeAhora(creada)
        iniciarSesion()
        abrirPagos()

        // Hay que verla antes de que venza; si no, no se puede medir que deja de verse.
        try {
            esperarDesde(desde, vencimientoMs, "se ve ${item(id)}") { seVe(item(id)) }
        } catch (tarde: AssertionError) {
            throw AssertionError(
                "El vencimiento llegó antes de mirarla: ${tarde.message}",
                tarde
            )
        }
        val antes = insignia()
        assertTrue("La insignia no cuenta la solicitud", antes >= 1)

        val ms = esperarDesde(
            desde,
            vencimientoMs + TOPE_HU_MS,
            "${item(id)} vencida deja de verse y la insignia baja"
        ) {
            !hayTag(item(id)) && insignia() == antes - 1
        }
        anotarTiempo("h4-vencimiento", "dejo-de-verse-despues-del-vencimiento", ms - vencimientoMs)
    }

    // ---------- HU-06.h5 ----------

    @Test
    fun HU_06_h5_laSolicitudPedidaSinRedApareceEn5sOMenosAlVolver() {
        assumeTrue(
            "Necesita la API 31 o más para sondear la réplica con nc",
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        )
        val paso = "h5"
        limpiarArchivos(paso)
        iniciarSesion()
        abrirPagos()
        compose.esperarHasta("se ven ${tarjeta(1)} con su solicitud y ${tarjeta(2)}") {
            seVe(tarjeta(1)) && seVe(tarjeta(2)) &&
                existe(esItem and hasAnyAncestor(hasTestTag(tarjeta(1))))
        }
        compose.esperarHasta("la insignia cuenta la solicitud de la mesa 1") { insignia() >= 1 }
        val antes = insignia()

        try {
            Dispositivo.correrEnShell("cmd connectivity airplane-mode enable")
            compose.esperarHasta("aparece el aviso sin conexión") { hayTag(AVISO) }
            compose.onNodeWithTag(AVISO).assertIsDisplayed()
            // Durante el corte, "Pagos" conserva lo que tenía.
            compose.onNodeWithTag(tarjeta(1), useUnmergedTree = true).assertIsDisplayed()
            capturar("P-12", "el aviso sobre las tarjetas de Pagos") {
                hayTag(AVISO) && seVe(tarjeta(1)) && insignia() == antes
            }

            val hecho = pedirPaso(paso, "pidió el cobro en la mesa 2 durante el corte")
            val id = hecho["solicitud"]?.takeIf { it.isNotEmpty() }
                ?: throw AssertionError(
                    "La máquina no anotó la solicitud en ${archivo(paso, HECHO)}"
                )
            assertFalse("${item(id)} se ve antes de que vuelva la red", hayTag(item(id)))

            Dispositivo.correrEnShell("cmd connectivity airplane-mode disable")
            val vuelta = esperarQueLaReplicaResponda(TOPE_MAQUINA_MS)

            val ms = esperarDesde(vuelta, TOPE_VUELTA_MS, "${item(id)} aparece en ${tarjeta(2)}") {
                existe(hasTestTag(item(id)) and hasAnyAncestor(hasTestTag(tarjeta(2)))) &&
                    insignia() == antes + 1
            }
            anotarTiempo(paso, "vuelta", ms)
        } finally {
            Dispositivo.correrEnShell("cmd connectivity airplane-mode disable")
        }
    }

    // ---------- P-03 · Vacío ----------

    @Test
    fun pagosVacio_P03_sinMesasOcupadasDiceNoHayMesasOcupadas() {
        iniciarSesion()
        abrirPagos()

        compose.esperarHasta("se ve $SIN_MESAS") { hayTexto(SIN_MESAS) }
        assertTrue("No se ve $SIN_MESAS_LINEA", hayTexto(SIN_MESAS_LINEA))
        assertFalse("Hay una grilla con mesas", hayTag(GRILLA))
        assertEquals(0, insignia())
        capturar("P-03", "$SIN_MESAS") { hayTexto(SIN_MESAS) && !hayTag(GRILLA) }
    }

    // ---------- P-01 · Carga ----------

    private fun salonConMesas(): Boolean {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val estado = EntryPointAccessors
            .fromApplication(contexto, AccesoAlSalonDePrueba::class.java)
            .repositorioDeSalon()
            .estado
            .value
        return estado is EstadoSalon.ConMesas
    }

    @Test
    fun pagosCarga_P01_sinRespuestaDeT06QuedaEnCargaSinAviso() {
        val paso = "carga"
        limpiarArchivos(paso)
        try {
            iniciarSesion()
            abrirPagos()

            // Con Redis en pausa, T05 responde (Salón tiene mesas) y T06 no.
            compose.esperarHasta("Salón tiene mesas y Pagos sigue en carga, o aparece el aviso") {
                hayTag(AVISO) || (salonConMesas() && hayTexto(CARGANDO))
            }
            if (hayTag(AVISO)) {
                throw AssertionError("T05 tampoco respondió con Redis en pausa")
            }
            assertTrue(
                "Salón no tiene mesas: Pagos no puede estar en carga por T06",
                salonConMesas()
            )
            assertTrue("No se ve $CARGANDO", hayTexto(CARGANDO))
            assertFalse("Hay una grilla", hayTag(GRILLA))
            capturar("P-01", "$CARGANDO sin el aviso") {
                hayTexto(CARGANDO) && !hayTag(AVISO)
            }
        } finally {
            // Siempre, para que la máquina reanude Redis.
            Dispositivo.crearArchivo(archivo(paso, LISTO))
        }
    }

    private companion object {
        /** El prefijo de los archivos con que la prueba y la máquina se avisan. */
        const val BASE = "/data/local/tmp/tabbie-pagos"
        const val DATOS = "$BASE.datos"
        const val LISTO = "listo"
        const val HECHO = "hecho"

        const val PANTALLA = "pantalla-pagos"
        const val GRILLA = "grilla-pagos"
        const val ITEM_PAGOS = "item-pagos"
        const val INSIGNIA = "insignia"
        const val AVISO = "aviso-sin-conexion"
        const val PREFIJO_ITEM = "solicitud-"

        const val NBSP = " "
        const val CARGANDO = "Cargando pagos…"
        const val SIN_MESAS = "No hay mesas ocupadas"
        const val SIN_MESAS_LINEA = "Cuando un comensal ocupe una mesa, aparece acá."
        const val SIN_SOLICITUDES = "Sin solicitudes de cobro"
        const val SIN_IDENTIFICAR = "Comensal sin identificar"
        const val CONFIRMAR = "Confirmar pago"
        const val ELIMINAR = "Eliminar"

        /** HU-06.h1: las repeticiones de ESC-5 y el tope de cada una para ver el ítem. */
        const val REPETICIONES_H1 = 5
        const val TOPE_H1_MS = 15_000L
        const val SONDEO_DEL_ARBOL_MS = 50L

        /** HU-06.h1: lo más que se espera a la insignia después de ver el ítem. */
        const val TOPE_INSIGNIA_MS = 2_000L

        /** HU-06.h3 y HU-06.h4: 30 s o menos. */
        const val TOPE_HU_MS = 30_000L

        /** HU-06.h5: al volver la comunicación, 5 s o menos. */
        const val TOPE_VUELTA_MS = 5_000L

        /** Lo más que se espera a la máquina, o a que la réplica vuelva a responder. */
        const val TOPE_MAQUINA_MS = 60_000L
        const val TOPE_CAPTURA_MS = 60_000L

        /** La etiqueta de Logcat con los tiempos, que el script copia a la evidencia. */
        const val ETIQUETA_DE_TIEMPOS = "TabbiePrueba"

        const val SONDEO_DE_ARCHIVOS_MS = 100L
        const val SONDEO_DE_LA_REPLICA_MS = 200L
        const val PUERTO_HTTP = 80
        const val PETICION_HTTP = "GET / HTTP/1.0\r\n\r\n"
    }
}
