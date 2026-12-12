// Change tk-09-ordenes (TK-09) · "Órdenes" en el emulador, contra la réplica con Firebase (perfil
// local.env), en la variante local (design D11 y D12, DP-145 y DP-149): HU-02.h1, HU-02.h6 (sin red y
// sin respuesta), HU-02.h7 y HU-02.h8, un método por scenario (dos para HU-02.h6).
// Lo lanza android/scripts/ordenes-en-dispositivo.sh, un método por vez, con la base recreada al
// principio, los datos de cada método preparados antes y los datos de la app borrados. No entra en
// "todas las pruebas" del dispositivo: necesita la máquina al lado.
// La prueba y la máquina se hablan con archivos de /data/local/tmp: la prueba crea
// tabbie-ordenes.<paso>.listo desde el shell de la instrumentación, y la máquina responde creando
// tabbie-ordenes.<paso>.<respuesta> cuando hizo lo suyo (mover el simulador, pausar la réplica).
// Toda espera tiene una condición y un tope, y los tiempos se miden con SystemClock.elapsedRealtime()
// del dispositivo. La cuenta llega por argumentos de instrumentación y nunca va a un mensaje.
// El total de una mesa se lee del estado del repositorio único del Salón con AccesoAlSalonDePrueba
// (app/src/debug/): la pantalla lo muestra recién con TK-10 (DP-143).
// Correcciones de la revisión adversarial (PR #29, design D11, DP-145): en HU-02.h6 el aviso va entre
// los 5 y los 8 s del corte; en la forma sin respuesta, el corte y la vuelta se cuentan desde la hora
// del dispositivo que la máquina anota justo antes de docker pause y de docker unpause, no desde que
// la prueba ve el archivo; y las dos formas anotan en Logcat, con la etiqueta TabbiePrueba, lo que
// tardaron el aviso y la vuelta, para que el script lo copie a la evidencia.
package com.tabbie.waiter.ordenes

import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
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
import java.math.BigDecimal
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OrdenesDispositivoTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    // ---------- Ayudas ----------

    private fun ahora(): Long = SystemClock.elapsedRealtime()

    private fun archivo(paso: String, respuesta: String) = "$BASE.$paso.$respuesta"

    /** Borra los archivos de [paso] que pudieron quedar de una corrida anterior. */
    private fun limpiarArchivos(paso: String, vararg respuestas: String) {
        (listOf(LISTO) + respuestas).forEach { Dispositivo.borrarArchivo(archivo(paso, it)) }
    }

    // Se busca en el árbol sin fusionar: ahí siguen los textos y los testTag de adentro de una
    // tarjeta aunque la tarjeta junte la semántica de sus hijos.

    private fun existe(buscado: SemanticsMatcher): Boolean =
        compose.onAllNodes(buscado, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun hayTag(tag: String): Boolean = existe(hasTestTag(tag))

    /** [texto] está adentro de la tarjeta con el testTag [tarjeta]. */
    private fun estaEn(tarjeta: String, texto: String): Boolean =
        existe(hasText(texto, substring = true) and hasAnyAncestor(hasTestTag(tarjeta)))

    /** Está desplegado en la pantalla; que exista no alcanza. */
    private fun seVe(tag: String): Boolean = try {
        compose.onNodeWithTag(tag, useUnmergedTree = true).assertIsDisplayed()
        true
    } catch (noSeVe: AssertionError) {
        false
    }

    private fun pendientesElegida(): Boolean =
        existe(hasTestTag(PESTANA_PENDIENTES) and (isSelected() or hasAnyDescendant(isSelected())))

    private fun iniciarSesion() {
        assumeTrue("Solo en la variante local", BuildConfig.FLAVOR == "local")
        Dispositivo.limpiarLogcat()
        compose.iniciarSesionPorLaPantalla(Dispositivo.emailMozo(), Dispositivo.contrasenaMozo())
    }

    private fun esperarLaMesa1() {
        compose.esperarHasta("se ve la tarjeta $MESA_1 en Órdenes") { seVe(MESA_1) }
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

    /** Espera a que la máquina cree [ruta], hasta [topeMs], y devuelve el momento en que la vio. */
    private fun esperarArchivo(ruta: String, topeMs: Long, que: String): Long {
        val desde = ahora()
        while (!Dispositivo.existeArchivo(ruta)) {
            assertTrue("La máquina no avisó en $topeMs ms: $que", ahora() - desde < topeMs)
            SystemClock.sleep(SONDEO_DE_ARCHIVOS_MS)
        }
        return ahora()
    }

    /**
     * La hora que la máquina anotó en [ruta] (ms desde la época, del reloj del dispositivo, en una
     * sola línea), pasada a la base de [ahora]. [que] dice de qué es la hora, para el mensaje si la
     * máquina no la anotó.
     */
    private fun horaDeLaMaquina(ruta: String, que: String): Long {
        val texto = Dispositivo.leerArchivo(ruta).trim()
        val marca = texto.toLongOrNull()
            ?: throw AssertionError(
                "La máquina no anotó la hora de $que en $ruta: el archivo dice \"$texto\""
            )
        val enAhora = ahora()
        val enLaEpoca = System.currentTimeMillis()
        return enAhora - (enLaEpoca - marca)
    }

    /** Anota en Logcat, para la evidencia, cuántos ms tardó [que] en el [paso]. */
    private fun anotarTiempo(paso: String, que: String, ms: Long) {
        Log.i(ETIQUETA_DE_TIEMPOS, "tiempo paso=$paso que=$que ms=$ms")
    }

    /** Corre [espera] y, si falla, dice si la máquina llegó a crear [hecho]. */
    private fun <T> conAvisoDeLaMaquina(hecho: String, espera: () -> T): T = try {
        espera()
    } catch (error: Throwable) {
        val aviso = if (Dispositivo.existeArchivo(hecho)) "avisó" else "no avisó"
        throw AssertionError("${error.message} (la máquina $aviso que terminó)", error)
    }

    /** El total de la mesa [numero] en el estado del repositorio del Salón, o null si no está. */
    private fun totalDeLaMesa(numero: Int): BigDecimal? {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val estado = EntryPointAccessors
            .fromApplication(contexto, AccesoAlSalonDePrueba::class.java)
            .repositorioDeSalon()
            .estado
            .value
        return (estado as? EstadoSalon.ConMesas)?.mesas?.firstOrNull { it.numero == numero }?.total
    }

    private fun BigDecimal?.vale(texto: String): Boolean =
        this != null && compareTo(BigDecimal(texto)) == 0

    /** El registro anota las mesas con origen reconexion después del último aviso mostrado. */
    private fun laReconexionSeAnotaDespuesDelAviso() {
        compose.esperarHasta("el registro anota las mesas con origen reconexion tras el aviso") {
            val lineas = Dispositivo.lineasDelRegistro()
            val aviso = lineas.indexOfLast { it.contains(AVISO_MOSTRADO) }
            aviso >= 0 && lineas.drop(aviso + 1).any { it.contains(MESAS_POR_RECONEXION) }
        }
    }

    /**
     * Sondea la réplica desde el shell de la instrumentación, cada [SONDEO_DE_LA_REPLICA_MS], con
     * una petición HTTP por nc al host y al puerto de la URL base, hasta que la respuesta empieza por
     * "HTTP/" (tope [topeMs]). Devuelve ese momento.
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

    // ---------- HU-02.h7 ----------

    @Test
    fun HU_02_h7_elMozoDelRestaurante1NoVeLasMesasOcupadasDelRestaurante2() {
        iniciarSesion()

        // Control positivo: la pantalla ya cargó las mesas del restaurante 1.
        compose.esperarHasta("se ve $MESA_1 con Provoleta") {
            seVe(MESA_1) && estaEn(MESA_1, "Provoleta")
        }
        compose.onNodeWithTag("mesa-3", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("mesa-4", useUnmergedTree = true).assertDoesNotExist()
        assertFalse(
            "Se ve \"Empanadas de carne\", el producto del restaurante 2",
            existe(hasText("Empanadas de carne", substring = true))
        )

        compose.esperarHasta("el registro anota la consulta de mesas con cantidad=1") {
            Dispositivo.lineasDelRegistro().any {
                it.contains(MESAS_ACTUALIZADAS) && it.contains("cantidad=1 ")
            }
        }
        val consultas = Dispositivo.lineasDelRegistro().filter { it.contains(MESAS_ACTUALIZADAS) }
        assertTrue(
            "Alguna consulta de mesas anota otra cantidad que 1: $consultas",
            consultas.all { it.contains("cantidad=1 ") }
        )
    }

    // ---------- HU-02.h1 ----------

    @Test
    fun HU_02_h1_laMesa6QueOcupaESC1ApareceEnPendientesConSinPedidosEn30sOMenos() {
        val paso = "h1"
        limpiarArchivos(paso, HECHO)
        iniciarSesion()
        esperarLaMesa1()
        compose.esperarHasta("la pestaña Pendientes está elegida") { pendientesElegida() }
        // Al empezar, la mesa 6 está libre.
        compose.onNodeWithTag("mesa-6", useUnmergedTree = true).assertDoesNotExist()

        Dispositivo.crearArchivo(archivo(paso, LISTO))
        val t0 = ahora()

        conAvisoDeLaMaquina(archivo(paso, HECHO)) {
            esperarDesde(t0, TOPE_HU_MS, "aparece mesa-6 con Sin pedidos en Pendientes") {
                estaEn("mesa-6", "Sin pedidos") && pendientesElegida()
            }
        }
        compose.onNodeWithTag("mesa-6", useUnmergedTree = true).assertIsDisplayed()
    }

    // ---------- HU-02.h8 ----------

    @Test
    fun HU_02_h8_laProvoletaCanceladaDejaDeVerseYElTotalBajaA1500En30sOMenos() {
        val paso = "h8"
        limpiarArchivos(paso, HECHO)
        iniciarSesion()
        compose.esperarHasta("se ve $MESA_2 con Provoleta y Agua mineral") {
            seVe(MESA_2) && estaEn(MESA_2, "Provoleta") && estaEn(MESA_2, "Agua mineral")
        }
        compose.esperarHasta("el total de la mesa 2 en el Salón es 6000.00") {
            totalDeLaMesa(2).vale("6000.00")
        }

        Dispositivo.crearArchivo(archivo(paso, LISTO))
        val t0 = ahora()

        conAvisoDeLaMaquina(archivo(paso, HECHO)) {
            esperarDesde(t0, TOPE_HU_MS, "Provoleta sale de mesa-2 y el total baja a 1500.00") {
                !estaEn(MESA_2, "Provoleta") &&
                    estaEn(MESA_2, "Agua mineral") &&
                    totalDeLaMesa(2).vale("1500.00")
            }
        }
    }

    // ---------- HU-02.h6 ----------

    @Test
    fun HU_02_h6_sinRed_apareceElAvisoYAlVolverLaMesaSeActualizaEn5sOMenos() {
        assumeTrue(
            "Necesita la API 31 o más para sondear la réplica con nc",
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        )
        val paso = "h6-sin-red"
        limpiarArchivos(paso, HECHO)
        iniciarSesion()
        esperarLaMesa1()

        try {
            Dispositivo.correrEnShell("cmd connectivity airplane-mode enable")
            val tCorte = ahora()

            val msAviso = esperarDesde(tCorte, TOPE_AVISO_MS, "aparece el aviso sin conexión") {
                hayTag(AVISO)
            }
            anotarTiempo(paso, "aviso", msAviso)
            assertTrue(
                "El aviso apareció a los $msAviso ms del corte, antes de $MINIMO_AVISO_MS",
                msAviso >= MINIMO_AVISO_MS
            )
            compose.onNodeWithTag(AVISO).assertIsDisplayed()
            compose.onNodeWithTag(MESA_1, useUnmergedTree = true).assertIsDisplayed()

            Dispositivo.crearArchivo(archivo(paso, LISTO))
            esperarArchivo(
                archivo(paso, HECHO),
                TOPE_MAQUINA_MS,
                "confirmó el pedido de Cerveza artesanal en la mesa 1"
            )
            // Durante el corte, la app no puede ver el pedido nuevo.
            assertFalse(
                "La Cerveza artesanal se ve antes de que vuelva la red",
                estaEn(MESA_1, "Cerveza artesanal")
            )

            Dispositivo.correrEnShell("cmd connectivity airplane-mode disable")
            val tVuelta = esperarQueLaReplicaResponda(TOPE_MAQUINA_MS)

            val msVuelta = esperarDesde(
                tVuelta,
                TOPE_VUELTA_MS,
                "Cerveza artesanal en mesa-1 y el aviso se va"
            ) {
                estaEn(MESA_1, "Cerveza artesanal") && !hayTag(AVISO)
            }
            anotarTiempo(paso, "vuelta", msVuelta)
            laReconexionSeAnotaDespuesDelAviso()
        } finally {
            Dispositivo.correrEnShell("cmd connectivity airplane-mode disable")
        }
    }

    @Test
    fun HU_02_h6_sinRespuesta_apareceElAvisoYAlVolverSeVaEn5sOMenos() {
        val paso = "h6-sin-respuesta"
        limpiarArchivos(paso, PAUSADA, VOLVER, REANUDADA)
        iniciarSesion()
        esperarLaMesa1()

        // En esta forma no hay pedido nuevo durante el corte: la réplica en pausa tampoco le responde
        // al simulador (scenario de HU-02.h6). Que las mesas se actualizan lo dice la consulta de la
        // reconexión, anotada en el registro después del aviso.
        var pidioVolver = false
        try {
            Dispositivo.crearArchivo(archivo(paso, LISTO))
            esperarArchivo(archivo(paso, PAUSADA), TOPE_MAQUINA_MS, "pausó la réplica")
            // El corte es la hora que la máquina anotó justo antes de docker pause, no el momento en
            // que la prueba vio el archivo.
            val tCorte = horaDeLaMaquina(archivo(paso, PAUSADA), "la pausa")

            val msAviso = esperarDesde(tCorte, TOPE_AVISO_MS, "aparece el aviso sin conexión") {
                hayTag(AVISO)
            }
            anotarTiempo(paso, "aviso", msAviso)
            assertTrue(
                "El aviso apareció a los $msAviso ms del corte, antes de $MINIMO_AVISO_MS",
                msAviso >= MINIMO_AVISO_MS
            )
            compose.onNodeWithTag(AVISO).assertIsDisplayed()
            compose.onNodeWithTag(MESA_1, useUnmergedTree = true).assertIsDisplayed()

            Dispositivo.crearArchivo(archivo(paso, VOLVER))
            pidioVolver = true
            esperarArchivo(archivo(paso, REANUDADA), TOPE_MAQUINA_MS, "reanudó la réplica")
            // La vuelta es la hora que la máquina anotó justo antes de docker unpause.
            val tVuelta = horaDeLaMaquina(archivo(paso, REANUDADA), "la reanudación")

            val msVuelta = esperarDesde(tVuelta, TOPE_VUELTA_MS, "el aviso sin conexión se va") {
                !hayTag(AVISO)
            }
            anotarTiempo(paso, "vuelta", msVuelta)
            // Control positivo: lo que se ve sigue siendo Órdenes con sus mesas.
            compose.onNodeWithTag(MESA_1, useUnmergedTree = true).assertIsDisplayed()
            laReconexionSeAnotaDespuesDelAviso()
        } finally {
            // Si la prueba falló en el medio, la máquina igual reanuda la réplica.
            if (!pidioVolver) Dispositivo.crearArchivo(archivo(paso, VOLVER))
        }
    }

    private companion object {
        /** El prefijo de los archivos con que la prueba y la máquina se avisan. */
        const val BASE = "/data/local/tmp/tabbie-ordenes"
        const val LISTO = "listo"
        const val HECHO = "hecho"
        const val PAUSADA = "pausada"
        const val VOLVER = "volver"
        const val REANUDADA = "reanudada"

        const val MESA_1 = "mesa-1"
        const val MESA_2 = "mesa-2"
        const val AVISO = "aviso-sin-conexion"
        const val PESTANA_PENDIENTES = "pestana-pendientes"

        const val MESAS_ACTUALIZADAS = "mesas actualizadas"
        const val MESAS_POR_RECONEXION = "mesas actualizadas origen=reconexion"
        const val AVISO_MOSTRADO = "aviso de sin conexion mostrado"

        /** HU-02.h1 y HU-02.h8: 30 s o menos. */
        const val TOPE_HU_MS = 30_000L

        /**
         * HU-02.h6: el aviso, no antes de 5 s ni después de 8 s del corte: el Monitor lo marca a los
         * 6,5 s, y el resto es el margen del sondeo y del dibujo (DP-145).
         */
        const val MINIMO_AVISO_MS = 5_000L
        const val TOPE_AVISO_MS = 8_000L

        /** La etiqueta de Logcat con los tiempos de HU-02.h6, que el script copia a la evidencia. */
        const val ETIQUETA_DE_TIEMPOS = "TabbiePrueba"

        /** HU-02.h6: al volver la comunicación, 5 s o menos. */
        const val TOPE_VUELTA_MS = 5_000L

        /** Lo más que se espera a la máquina, o a que la réplica vuelva a responder. */
        const val TOPE_MAQUINA_MS = 60_000L

        const val SONDEO_DE_ARCHIVOS_MS = 100L
        const val SONDEO_DE_LA_REPLICA_MS = 200L
        const val PUERTO_HTTP = 80
        const val PETICION_HTTP = "GET / HTTP/1.0\r\n\r\n"
    }
}
