// Change tk-15-confirmar-o-eliminar (TK-15), tareas 3.2 y 3.3 · "Confirmar pago" y "Eliminar" en el
// emulador, contra la réplica con Firebase (perfil local.env), en la variante local (design D11,
// DP-214): HU-07.c1 con HU-07.h4, HU-07.c2, HU-07.c3, HU-07.h5, HU-07.h2 y HU-07.h1 con el rechazo
// de T12 (DP-138), un método por paso, con las capturas de P-05 a P-11 (P-08b y P-10b solo como
// @Preview, design D11).
// Lo lanza android/scripts/confirmar-en-dispositivo.sh, un método por vez, con el protocolo de
// DP-149 y DP-193: antes de cada uno recrea la base (down -v con local.env), borra los datos de la
// app (pm clear), prepara los datos con el simulador y deja en $BASE.datos líneas clave=valor
// (escrito con mv, para que la prueba no lo lea a medias). No entra en "todas las pruebas" del
// dispositivo: pruebas-en-dispositivo.sh excluye el paquete com.tabbie.waiter.pagos entero.
//
// Los pasos del script, su método y lo que prepara la máquina antes (todo en el restaurante 1):
// - c1-h4 → HU_07_c1_h4_…: ESC-1 y ESC-5 en la mesa 1 con propina (p. ej. --monto 1500 --propina
//   150 --metodo POS). Deja solicitud=<requestId>, nombre=<userName>, amount=<amount de T06>,
//   noTipAmount=<noTipAmount de T06> y method=<method de T06> (montos como texto decimal).
// - c2 → HU_07_c2_…: ESC-1 y ESC-2 en la mesa 1, con un total de la mesa mayor o igual que el monto
//   sin propina (si no, T12 lo rechaza: es h1-rechazo), y ESC-5 en la mesa 1. Deja solicitud,
//   nombre y noTipAmount.
// - c3 → HU_07_c3_…: ESC-5 y ESC-6 en la mesa 2, y ninguna otra solicitud en el restaurante. Deja
//   solicitud=<la de ESC-5>, nombre=<su userName> y sinComensal=<la de ESC-6>.
// - h5 → HU_07_h5_…: ESC-6 en la mesa 3. Deja solicitud.
// - h2 → HU_07_h2_…: ESC-1 y ESC-2 en la mesa 1 con un total de al menos el doble del monto sin
//   propina, y ESC-5 en la mesa 1. Deja solicitud, nombre y noTipAmount.
// - h1-rechazo → HU_07_h1_rechazo_…: ESC-5 en la mesa 1 con un noTipAmount mayor que el total de la
//   mesa (sin pedidos, el total es 0). Deja solicitud y nombre.
//
// La prueba y la máquina se hablan con archivos de /data/local/tmp (base tabbie-confirmar), desde el
// shell de la instrumentación:
// - captura: la prueba crea $BASE.captura.<nombre>.listo y espera $BASE.captura.<nombre>.hecho
//   (tope 60 s), mientras la máquina saca la captura a 1280×800 y a 1920×1200; después la prueba
//   comprueba que la pantalla sigue en el estado capturado. Las acciones que se capturan en curso
//   (P-06 y P-08) quedan frenadas con EsperaArmable mientras tanto. Nombres: P-05 (h5), P-06 y
//   P-06b (c3), P-07 (c1-h4), P-08 y P-09 (c2), P-10 (h1-rechazo), HU-07.h2-antes y P-11 (h2).
// - paso h2: con el diálogo de la mesa 1 abierto, la prueba crea $BASE.h2.listo; la máquina corre
//   confirmar-otra-tablet --mesa 1 (el segundo mozo confirma la solicitud) y, cuando terminó con
//   código 0, crea $BASE.h2.hecho (con hora=<ms del dispositivo> si quiere; la prueba no la usa).
//   Si confirmar-otra-tablet falla, la máquina no crea .hecho y la prueba falla por tope.
// Una sola petición por acción: cada método cuenta en el registro de diagnóstico (TabbieDiag) las
// líneas "accion enviada" de su acción. Lo pagado se lee del estado del Salón por el @EntryPoint
// AccesoAlSalonDePrueba (DP-143) y, en c2, también en la tarjeta de "Órdenes".
// Los textos de la app se resuelven con sus recursos: como el nombre de cada recurso de
// strings_pagos.xml no lo fija el contrato, se busca entre los de R.string el que tiene el texto de
// la guía (sección 6.3 y design D2/D6), y se resuelve con getString y sus argumentos.
// Toda espera tiene una condición y un tope. La cuenta llega por argumentos de instrumentación y
// nunca va a un mensaje.
package com.tabbie.waiter.pagos

import android.content.Context
import android.util.Log
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tabbie.waiter.BuildConfig
import com.tabbie.waiter.Dispositivo
import com.tabbie.waiter.MainActivity
import com.tabbie.waiter.R
import com.tabbie.waiter.SinSesionGuardada
import com.tabbie.waiter.comun.acciones.AccesoAlPuntoDeEspera
import com.tabbie.waiter.comun.acciones.EsperaArmable
import com.tabbie.waiter.comun.ui.formatearMonto
import com.tabbie.waiter.iniciarSesionPorLaPantalla
import com.tabbie.waiter.salon.AccesoAlSalonDePrueba
import com.tabbie.waiter.salon.EstadoSalon
import dagger.hilt.android.EntryPointAccessors
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ConfirmarOEliminarDispositivoTest {
    @get:Rule(order = 0)
    val sinSesion = SinSesionGuardada()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private val contexto: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext

    private val espera: EsperaArmable by lazy {
        EntryPointAccessors.fromApplication(contexto, AccesoAlPuntoDeEspera::class.java)
            .esperaArmable()
    }

    // ---------- Archivos con la máquina ----------

    private fun archivo(vararg partes: String) = (listOf(BASE) + partes).joinToString(".")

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

    /** Un monto de $BASE.datos, como texto decimal. */
    private fun montoDe(clave: String): BigDecimal {
        val texto = dato(clave)
        return texto.toBigDecimalOrNull()
            ?: throw AssertionError("$clave en $DATOS no es un monto: \"$texto\"")
    }

    /**
     * Espera hasta [topeMs] a que se cumpla [condicion], con Compose dibujando. Si se vence, el
     * mensaje dice qué faltaba.
     */
    private fun esperar(
        que: String,
        topeMs: Long = Dispositivo.ESPERA_MS,
        condicion: () -> Boolean
    ) {
        try {
            compose.waitUntil(que, topeMs, condicion)
        } catch (vencida: Throwable) {
            throw AssertionError("$que: no pasó en $topeMs ms", vencida)
        }
    }

    /** La prueba crea $BASE.[paso].listo y espera $BASE.[paso].hecho de la máquina. */
    private fun pedirPaso(paso: String, que: String) {
        Dispositivo.crearArchivo(archivo(paso, LISTO))
        esperar("la máquina $que", TOPE_MAQUINA_MS) {
            Dispositivo.existeArchivo(archivo(paso, HECHO))
        }
    }

    /**
     * Le pide a la máquina la captura [nombre] y espera a que la saque. Después, [sigue] tiene que
     * seguir cumpliéndose: la captura muestra el estado que la prueba comprobó.
     */
    private fun capturar(nombre: String, que: String, sigue: () -> Boolean) {
        val paso = "captura.$nombre"
        limpiarArchivos(paso)
        Dispositivo.crearArchivo(archivo(paso, LISTO))
        esperar("la máquina sacó la captura $nombre", TOPE_CAPTURA_MS) {
            Dispositivo.existeArchivo(archivo(paso, HECHO))
        }
        assertTrue("Después de la captura $nombre ya no se cumple: $que", sigue())
    }

    private fun anotar(que: String) {
        Log.i(ETIQUETA_DE_TIEMPOS, que)
    }

    // ---------- Los textos de la app ----------

    /**
     * El texto del recurso de R.string cuyo texto sin resolver cumple [esElDeLaGuia], resuelto con
     * [argumentos].
     */
    private fun textoDeLaApp(esElDeLaGuia: (String) -> Boolean, vararg argumentos: Any): String {
        val recursos = contexto.resources
        val id = R.string::class.java.fields
            .mapNotNull { campo -> runCatching { campo.getInt(null) }.getOrNull() }
            .firstOrNull { esElDeLaGuia(recursos.getText(it).toString()) }
        checkNotNull(id) { "Ningún recurso de la app tiene el texto que se busca" }
        return contexto.getString(id, *argumentos)
    }

    private fun texto(exacto: String): String = textoDeLaApp({ it == exacto })

    private val confirmar by lazy { texto("Confirmar pago") }
    private val confirmando by lazy { texto("Confirmando…") }
    private val eliminar by lazy { texto("Eliminar") }
    private val eliminando by lazy { texto("Eliminando…") }
    private val volver by lazy { texto("Volver") }
    private val sinIdentificar by lazy { texto("Comensal sin identificar") }
    private val lineaDelDialogo by lazy {
        texto("A lo pagado de la mesa se suma el monto, sin la propina.")
    }
    private val explicacionSinComensal by lazy {
        textoDeLaApp({ it.startsWith("No se puede confirmar sin comensal.") })
    }
    private val falloQueSigue by lazy {
        texto(
            "No se pudo confirmar el pago, y la solicitud sigue pendiente. Puedes volver a " +
                "intentar."
        )
    }

    private fun titulo(mesa: Int) =
        textoDeLaApp({ it.startsWith("¿Confirmar el pago de la mesa ") }, mesa)

    private fun confirmado(comensal: String, mesa: Int) = textoDeLaApp(
        { it.startsWith("Pago de ") && it.contains("confirmado en la mesa") },
        comensal,
        mesa
    )

    private fun eliminada(comensal: String, mesa: Int) = textoDeLaApp(
        { it.startsWith("Solicitud de ") && it.contains("eliminada en la mesa") },
        comensal,
        mesa
    )

    private fun eliminadaSinComensal(mesa: Int) =
        textoDeLaApp({ it.startsWith("Solicitud sin comensal eliminada en la mesa") }, mesa)

    private fun yaNoEstaSinConfirmar(comensal: String, mesa: Int) = textoDeLaApp(
        { it.endsWith("ya no está. No se confirmó ningún pago.") },
        comensal,
        mesa
    )

    /** "Efectivo" para Cash, como dice la tarjeta; otro método, tal cual. */
    private fun tipoDePago(metodo: String): String = if (metodo ==
        "Cash"
    ) {
        texto("Efectivo")
    } else {
        metodo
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

    private fun dice(texto: String) =
        hasText(texto, substring = true) or hasAnyDescendant(hasText(texto, substring = true))

    private fun estaEn(tag: String, texto: String): Boolean =
        existe(hasText(texto, substring = true) and hasAnyAncestor(hasTestTag(tag)))

    private fun item(id: String) = "solicitud-$id"

    private fun tarjeta(numero: Int) = "pagos-mesa-$numero"

    private fun enElTag(tag: String) = hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))

    /** El nodo que se toca del botón con el testTag [tag]. */
    private fun boton(tag: String) =
        compose.onNode(hasClickAction() and enElTag(tag), useUnmergedTree = true)

    private fun botonDice(tag: String, rotulo: String): Boolean =
        existe(enElTag(tag) and hasText(rotulo, substring = true))

    private fun botonHabilitado(tag: String): Boolean =
        existe(hasClickAction() and enElTag(tag) and isEnabled())

    private fun confirmarDe(id: String) = "confirmar-$id"

    private fun eliminarDe(id: String) = "eliminar-$id"

    private fun hayDialogo(): Boolean = hayTag(DIALOGO)

    private fun enElDialogo(texto: String): Boolean =
        existe(hasText(texto, substring = true) and hasAnyAncestor(hasTestTag(DIALOGO)))

    private fun botonDelDialogo(rotulo: String) = compose.onNode(
        hasClickAction() and
            (hasText(rotulo) or hasAnyDescendant(hasText(rotulo))) and
            hasAnyAncestor(hasTestTag(DIALOGO)),
        useUnmergedTree = true
    )

    private fun elAvisoAlPieDice(texto: String): Boolean =
        existe(hasTestTag(AVISO_AL_PIE) and dice(texto))

    private val enLaInsignia = hasTestTag(INSIGNIA) and hasAnyAncestor(hasTestTag(ITEM_PAGOS))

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

    /**
     * Los textos de [tag] y de lo que tiene adentro, de arriba abajo y de izquierda a derecha,
     * unidos por un espacio y con los espacios repetidos juntados.
     */
    private fun textoDe(tag: String): String = compose
        .onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Text) and enElTag(tag),
            useUnmergedTree = true
        )
        .fetchSemanticsNodes()
        .sortedWith(compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left }))
        .joinToString(" ") { nodo ->
            nodo.config[SemanticsProperties.Text].joinToString("") { it.text }
        }
        .replace(Regex(" +"), " ")
        .trim()

    // ---------- Lo pagado (el Salón por el @EntryPoint de DP-143) ----------

    private fun estadoDelSalon(): EstadoSalon =
        EntryPointAccessors.fromApplication(contexto, AccesoAlSalonDePrueba::class.java)
            .repositorioDeSalon()
            .estado
            .value

    /** Lo pagado de la mesa [numero] en el Salón; sin la mesa, null; sin pagado, 0. */
    private fun pagadoDeLaMesa(numero: Int): BigDecimal? {
        val mesa = (estadoDelSalon() as? EstadoSalon.ConMesas)?.mesas
            ?.firstOrNull { it.numero == numero }
            ?: return null
        return mesa.pagado ?: BigDecimal.ZERO
    }

    /** Espera a que el Salón tenga la mesa [numero] y devuelve lo pagado. */
    private fun pagadoAlEmpezar(numero: Int): BigDecimal {
        esperar("el Salón tiene la mesa $numero") { pagadoDeLaMesa(numero) != null }
        return pagadoDeLaMesa(numero) ?: throw AssertionError("El Salón perdió la mesa $numero")
    }

    private fun mismoMonto(a: BigDecimal?, b: BigDecimal): Boolean =
        a != null && a.compareTo(b) == 0

    private fun loPagadoSigueIgual(numero: Int, antes: BigDecimal) {
        val ahora = pagadoDeLaMesa(numero)
        assertTrue("Lo pagado de la mesa $numero era $antes y es $ahora", mismoMonto(ahora, antes))
    }

    // ---------- El registro de diagnóstico ----------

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

    private fun lineas(): List<Linea> = Dispositivo.lineasDelRegistro().mapNotNull { leer(it) }

    private fun lineasDe(evento: String, accion: String): List<Linea> =
        lineas().filter { it.evento == evento && it.datos["accion"] == accion }

    /** Espera a que el registro anote [cuantas] "accion terminada" de [accion]. */
    private fun esperarQueTermine(accion: String, cuantas: Int = 1) {
        esperar("el registro anota $cuantas accion terminada de $accion") {
            lineasDe("accion terminada", accion).size >= cuantas
        }
    }

    /** Ninguna línea del registro nombra a confirmar-pago ni a eliminar-solicitud. */
    private fun ningunaAccionEnElRegistro() {
        val deLasAcciones = lineas().filter {
            it.datos["accion"] == CONFIRMAR_PAGO || it.datos["accion"] == ELIMINAR_SOLICITUD
        }
        assertEquals("Líneas de las acciones: $deLasAcciones", emptyList<Linea>(), deLasAcciones)
    }

    // ---------- Pasos comunes ----------

    private fun iniciarSesion() {
        assumeTrue("Solo en la variante local", BuildConfig.FLAVOR == "local")
        Dispositivo.limpiarLogcat()
        compose.iniciarSesionPorLaPantalla(Dispositivo.emailMozo(), Dispositivo.contrasenaMozo())
    }

    private fun abrirPagos() {
        esperar("aparece $ITEM_PAGOS en la barra") { hayTag(ITEM_PAGOS) }
        compose.onNodeWithTag(ITEM_PAGOS).performClick()
        esperar("se ve $PANTALLA") { seVe(PANTALLA) }
    }

    /** Espera la solicitud [id] en la tarjeta de la mesa [mesa], con sus botones. */
    private fun esperarLaSolicitud(id: String, mesa: Int) {
        esperar("se ve ${item(id)} en ${tarjeta(mesa)}") {
            existe(hasTestTag(item(id)) and hasAnyAncestor(hasTestTag(tarjeta(mesa)))) &&
                hayTag(confirmarDe(id)) &&
                hayTag(eliminarDe(id))
        }
    }

    /** Toca "Confirmar pago" de la solicitud [id] y espera el diálogo de la mesa [mesa]. */
    private fun abrirElDialogo(id: String, mesa: Int) {
        boton(confirmarDe(id)).performScrollTo().assertIsEnabled().performClick()
        esperar("se abre el diálogo de la mesa $mesa") {
            hayDialogo() && enElDialogo(titulo(mesa))
        }
    }

    private fun esperarQueLlegueAlPunto() {
        esperar("la acción llega al punto de espera", TOPE_PUNTO_MS) { espera.llego() }
    }

    // ---------- HU-07.c1 y HU-07.h4 ----------

    @Test
    fun HU_07_c1_h4_elDialogoMuestraLaSolicitudYVolverLoCierraSinMandarNada() {
        val id = dato("solicitud")
        val nombre = dato("nombre")
        val amount = montoDe("amount")
        val sinPropina = montoDe("noTipAmount")
        val metodo = dato("method")
        iniciarSesion()
        val pagadoAntes = pagadoAlEmpezar(1)
        abrirPagos()
        esperarLaSolicitud(id, 1)

        abrirElDialogo(id, 1)

        // HU-07.c1: los pares, la línea y los dos botones.
        val pares = listOf(
            texto("Comensal") to nombre,
            texto("Monto") to formatearMonto(sinPropina),
            texto("Propina") to formatearMonto(amount - sinPropina),
            texto("Total con propina") to formatearMonto(amount),
            texto("Tipo de pago") to tipoDePago(metodo)
        )
        pares.forEach { (rotulo, valor) ->
            assertTrue("El diálogo no dice \"$rotulo\"", enElDialogo(rotulo))
            assertTrue("El diálogo no dice \"$valor\" para $rotulo", enElDialogo(valor))
        }
        assertTrue("El diálogo no dice la línea de DS-31", enElDialogo(lineaDelDialogo))
        botonDelDialogo(volver).assertIsDisplayed().assertIsEnabled()
        botonDelDialogo(confirmar).assertIsDisplayed().assertIsEnabled()
        capturar("P-07", "el diálogo de la mesa 1 con la solicitud de $nombre") {
            hayDialogo() && enElDialogo(titulo(1)) && enElDialogo(nombre)
        }

        // HU-07.h4: "Volver" lo cierra, y la solicitud sigue como estaba.
        botonDelDialogo(volver).performClick()
        esperar("se cierra el diálogo") { !hayDialogo() }
        esperarLaSolicitud(id, 1)
        assertTrue("${item(id)} ya no dice $nombre", estaEn(item(id), nombre))
        assertTrue("${item(id)} ya no dice el monto", estaEn(item(id), formatearMonto(sinPropina)))
        assertTrue("Confirmar pago no está disponible", botonHabilitado(confirmarDe(id)))
        assertTrue("Confirmar pago no dice $confirmar", botonDice(confirmarDe(id), confirmar))
        ningunaAccionEnElRegistro()
        loPagadoSigueIgual(1, pagadoAntes)
    }

    // ---------- HU-07.c2 ----------

    @Test
    fun HU_07_c2_confirmarSacaLaSolicitudAvisaYSubeLoPagadoEnElMontoSinPropina() {
        val id = dato("solicitud")
        val nombre = dato("nombre")
        val sinPropina = montoDe("noTipAmount")
        iniciarSesion()
        val pagadoAntes = pagadoAlEmpezar(1)
        val esperado = pagadoAntes + sinPropina
        abrirPagos()
        esperarLaSolicitud(id, 1)
        esperar("la insignia cuenta la solicitud") { insignia() >= 1 }
        val insigniaAntes = insignia()
        abrirElDialogo(id, 1)

        try {
            espera.armar()
            botonDelDialogo(confirmar).performClick()
            esperarQueLlegueAlPunto()

            // P-08: el diálogo dice "Confirmando…" y no se puede volver.
            esperar("el diálogo dice $confirmando") { enElDialogo(confirmando) }
            botonDelDialogo(volver).assertIsNotEnabled()
            capturar("P-08", "el diálogo confirmando") {
                hayDialogo() && enElDialogo(confirmando)
            }
            espera.soltar()

            esperar("la solicitud sale, se cierra el diálogo y el aviso al pie lo dice") {
                !hayTag(item(id)) && !hayDialogo() && elAvisoAlPieDice(confirmado(nombre, 1))
            }
            assertEquals(insigniaAntes - 1, insignia())
            capturar("P-09", "la mesa 1 sin la solicitud y el aviso al pie") {
                !hayTag(item(id)) && elAvisoAlPieDice(confirmado(nombre, 1))
            }
        } finally {
            espera.soltar()
        }

        // Una sola petición de la acción.
        esperarQueTermine(CONFIRMAR_PAGO)
        assertEquals(
            "Líneas accion enviada de $CONFIRMAR_PAGO",
            1,
            lineasDe("accion enviada", CONFIRMAR_PAGO).size
        )

        // Lo pagado sube en el monto sin propina: en el Salón y en la tarjeta de "Órdenes".
        esperar("lo pagado de la mesa 1 en el Salón es $esperado") {
            mismoMonto(pagadoDeLaMesa(1), esperado)
        }
        anotar("c2 pagado antes=$pagadoAntes despues=${pagadoDeLaMesa(1)} noTipAmount=$sinPropina")
        compose.onNodeWithTag(ITEM_ORDENES).performClick()
        val pagadoEnLaTarjeta = "Pagado ${formatearMonto(esperado)} de "
        esperar("$MONTOS_1 dice \"$pagadoEnLaTarjeta…\"") {
            textoDe(MONTOS_1).startsWith(pagadoEnLaTarjeta)
        }
    }

    // ---------- HU-07.c3 ----------

    @Test
    fun HU_07_c3_eliminarLasDosSolicitudesBajaElIndicadorDeAUnoYAvisaCadaUna() {
        val id = dato("solicitud")
        val nombre = dato("nombre")
        val sinComensal = dato("sinComensal")
        iniciarSesion()
        abrirPagos()
        esperarLaSolicitud(id, 2)
        esperarLaSolicitud(sinComensal, 2)
        esperar("la insignia dice 2") { insignia() == 2 }

        // La primera, frenada para P-06.
        try {
            espera.armar()
            boton(eliminarDe(id)).performScrollTo().performClick()
            esperarQueLlegueAlPunto()
            esperar("Eliminar dice $eliminando") { botonDice(eliminarDe(id), eliminando) }
            assertFalse("Confirmar pago sigue disponible", botonHabilitado(confirmarDe(id)))
            assertFalse("Se abrió un diálogo", hayDialogo())
            capturar("P-06", "${item(id)} eliminando") {
                botonDice(eliminarDe(id), eliminando) && !hayDialogo()
            }
            espera.soltar()

            esperar("${item(id)} sale, la insignia baja a 1 y el aviso al pie lo dice") {
                !hayTag(item(id)) && insignia() == 1 && elAvisoAlPieDice(eliminada(nombre, 2))
            }
            assertTrue("${item(sinComensal)} ya no está", hayTag(item(sinComensal)))
            capturar("P-06b", "la mesa 2 sin ${item(id)} y el aviso al pie") {
                !hayTag(item(id)) && insignia() == 1 && elAvisoAlPieDice(eliminada(nombre, 2))
            }
        } finally {
            espera.soltar()
        }

        // La segunda, sin comensal.
        boton(eliminarDe(sinComensal)).performScrollTo().performClick()
        esperar("${item(sinComensal)} sale, la insignia baja a 0 y el aviso al pie lo dice") {
            !hayTag(item(sinComensal)) &&
                insignia() == 0 &&
                elAvisoAlPieDice(eliminadaSinComensal(2))
        }
        assertFalse("Se abrió un diálogo", hayDialogo())

        // Una sola petición por cada una, y ninguna de confirmar.
        esperarQueTermine(ELIMINAR_SOLICITUD, 2)
        assertEquals(
            "Líneas accion enviada de $ELIMINAR_SOLICITUD",
            2,
            lineasDe("accion enviada", ELIMINAR_SOLICITUD).size
        )
        assertEquals(0, lineasDe("accion enviada", CONFIRMAR_PAGO).size)
    }

    // ---------- HU-07.h5 ----------

    @Test
    fun HU_07_h5_sinComensalConfirmarPagoEstaDeshabilitadoYNoSaleNada() {
        val id = dato("solicitud")
        iniciarSesion()
        val pagadoAntes = pagadoAlEmpezar(3)
        abrirPagos()
        esperarLaSolicitud(id, 3)

        assertTrue("${item(id)} no dice $sinIdentificar", estaEn(item(id), sinIdentificar))
        assertTrue(
            "${item(id)} no dice la explicación de DS-26",
            estaEn(item(id), explicacionSinComensal)
        )
        boton(confirmarDe(id)).performScrollTo().assertIsNotEnabled()
        // Control: "Eliminar" de la misma solicitud sí está disponible.
        boton(eliminarDe(id)).assertIsEnabled()

        boton(confirmarDe(id)).performClick()
        compose.waitForIdle()
        assertFalse("Se abrió el diálogo", hayDialogo())
        ningunaAccionEnElRegistro()
        loPagadoSigueIgual(3, pagadoAntes)
        capturar("P-05", "${item(id)} sin comensal, con Confirmar pago deshabilitado") {
            estaEn(item(id), sinIdentificar) && !botonHabilitado(confirmarDe(id))
        }
    }

    // ---------- HU-07.h2 (la tablet A es confirmar-otra-tablet) ----------

    @Test
    fun HU_07_h2_confirmadaEnOtraTabletNoSeConfirmaDosVecesYAvisaQueYaNoEsta() {
        val paso = "h2"
        limpiarArchivos(paso)
        val id = dato("solicitud")
        val nombre = dato("nombre")
        val sinPropina = montoDe("noTipAmount")
        iniciarSesion()
        val pagadoAntes = pagadoAlEmpezar(1)
        val unaVez = pagadoAntes + sinPropina
        abrirPagos()
        esperarLaSolicitud(id, 1)
        abrirElDialogo(id, 1)
        capturar("HU-07.h2-antes", "el diálogo de la mesa 1 abierto") {
            hayDialogo() && enElDialogo(titulo(1)) && enElDialogo(nombre)
        }

        pedirPaso(paso, "confirmó la solicitud de la mesa 1 desde la otra tablet")
        // El diálogo sigue abierto aunque la solicitud deje de verse.
        assertTrue("Se cerró el diálogo", hayDialogo() && enElDialogo(nombre))
        botonDelDialogo(confirmar).performClick()

        val yaNoEsta = yaNoEstaSinConfirmar(nombre, 1)
        esperar("el aviso al pie dice que ya no está y se cierra el diálogo") {
            elAvisoAlPieDice(yaNoEsta) && !hayDialogo()
        }
        capturar("P-11", "el aviso al pie de la que ya no está") {
            elAvisoAlPieDice(yaNoEsta) && !hayTag(item(id))
        }

        // La app no mandó T12: ninguna accion enviada, y la acción sí corrió (sin actuar).
        esperar("el registro anota accion sin actuar de $CONFIRMAR_PAGO") {
            lineasDe("accion sin actuar", CONFIRMAR_PAGO).isNotEmpty()
        }
        assertEquals(0, lineasDe("accion enviada", CONFIRMAR_PAGO).size)

        // Lo pagado subió una sola vez, en el monto sin propina.
        esperar("lo pagado de la mesa 1 en el Salón es $unaVez") {
            mismoMonto(pagadoDeLaMesa(1), unaVez)
        }
        anotar("h2 pagado antes=$pagadoAntes despues=${pagadoDeLaMesa(1)} noTipAmount=$sinPropina")
        assertEquals(0, lineasDe("accion enviada", CONFIRMAR_PAGO).size)
        assertTrue("Lo pagado subió más de una vez", mismoMonto(pagadoDeLaMesa(1), unaVez))
    }

    // ---------- HU-07.h1 con el rechazo de T12 (DP-138) ----------

    @Test
    fun HU_07_h1_rechazo_elT12RechazadoDejaLaSolicitudConSuAvisoYLoPagadoIgual() {
        val id = dato("solicitud")
        val nombre = dato("nombre")
        iniciarSesion()
        val pagadoAntes = pagadoAlEmpezar(1)
        abrirPagos()
        esperarLaSolicitud(id, 1)
        abrirElDialogo(id, 1)

        botonDelDialogo(confirmar).performClick()

        esperar("el aviso de la solicitud dice que falló y sigue pendiente", TOPE_ACCION_MS) {
            existe(hasTestTag(AVISO_PREFIJO + id) and dice(falloQueSigue)) && !hayDialogo()
        }
        assertTrue("${item(id)} ya no está", hayTag(item(id)))
        assertTrue("${item(id)} ya no dice $nombre", estaEn(item(id), nombre))
        assertTrue("El aviso no está en ${item(id)}", estaEn(item(id), falloQueSigue))
        esperar("Confirmar pago vuelve a estar disponible") { botonHabilitado(confirmarDe(id)) }
        capturar("P-10", "el aviso de error en ${item(id)}") {
            estaEn(item(id), falloQueSigue) && botonHabilitado(confirmarDe(id))
        }

        esperarQueTermine(CONFIRMAR_PAGO)
        assertEquals(
            "Líneas accion enviada de $CONFIRMAR_PAGO",
            1,
            lineasDe("accion enviada", CONFIRMAR_PAGO).size
        )
        loPagadoSigueIgual(1, pagadoAntes)
    }

    private companion object {
        /** El prefijo de los archivos con que la prueba y la máquina se avisan. */
        const val BASE = "/data/local/tmp/tabbie-confirmar"
        const val DATOS = "$BASE.datos"
        const val LISTO = "listo"
        const val HECHO = "hecho"

        const val PANTALLA = "pantalla-pagos"
        const val ITEM_PAGOS = "item-pagos"
        const val ITEM_ORDENES = "item-ordenes"
        const val INSIGNIA = "insignia"
        const val DIALOGO = "dialogo"
        const val AVISO_AL_PIE = "aviso-al-pie"
        const val AVISO_PREFIJO = "aviso-"
        const val MONTOS_1 = "montos-mesa-1"

        const val CONFIRMAR_PAGO = "confirmar-pago"
        const val ELIMINAR_SOLICITUD = "eliminar-solicitud"

        /** Lo más que se espera a la máquina. */
        const val TOPE_MAQUINA_MS = 120_000L
        const val TOPE_CAPTURA_MS = 60_000L

        /** Lo más que se espera a que la acción llegue al punto de espera. */
        const val TOPE_PUNTO_MS = 30_000L

        /** Una acción con su T12 (10 s) y la actualización, con margen. */
        const val TOPE_ACCION_MS = 45_000L

        /** La etiqueta de Logcat con los datos de la evidencia. */
        const val ETIQUETA_DE_TIEMPOS = "TabbiePrueba"
    }
}
