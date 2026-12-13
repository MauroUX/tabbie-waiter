// Change tk-11-inicio-de-sesion (TK-11) · El inicio de sesión en el emulador, contra la réplica con
// Firebase (perfil local.env), en la variante local (design D1, D4, D8 y D9; DP-179, DP-181,
// DP-184): HU-01.c1 (con la DoD de PA-3), HU-01.c2, HU-01.h1, HU-01.h2, HU-01.h3, HU-01.h5 y
// HU-01.h6, RNF-10 con el teclado abierto (I-07) e I-03 con la réplica pausada.
// Lo lanza android/scripts/sesion-en-dispositivo.sh, un método por vez, sobre la base recién
// cargada con ESC-1 en la mesa 1 del restaurante 1 y ESC-8 en las mesas 3 y 4 del restaurante 2.
// No usa la regla SinSesionGuardada: el script borra los datos de la app (pm clear) antes de los
// métodos que entran por la pantalla, y reinicia el proceso (am force-stop) antes de los que
// reabren la app con lo que dejó el método anterior (HU-01.h3, HU-01.h5 y la reapertura de HU-01.h6).
// No entra en "todas las pruebas" del dispositivo (pruebas-en-dispositivo.sh excluye el paquete).
// La sesión que se recupera al abrir se anota en Application.onCreate, antes de que empiece el
// método: por eso HU-01.h3 y HU-01.h5 no limpian Logcat al empezar y leen solo las líneas del
// registro de este proceso (--pid), que no pueden ser de una corrida anterior.
// Las cuentas llegan por argumentos de instrumentación y nunca van a un mensaje. Toda espera tiene
// una condición y el tope de Dispositivo.ESPERA_MS. Las capturas de I-01 a I-07 se sacan solo con
// el argumento capturas.
package com.tabbie.waiter.sesion

import android.content.Context
import android.net.ConnectivityManager
import android.os.Process
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.auth.FirebaseAuth
import com.tabbie.waiter.BuildConfig
import com.tabbie.waiter.Dispositivo
import com.tabbie.waiter.MainActivity
import com.tabbie.waiter.comun.almacenamiento.ARCHIVO_DE_SESION
import com.tabbie.waiter.esperarHasta
import com.tabbie.waiter.hayNodoConTag
import com.tabbie.waiter.hayNodoQueDice
import dagger.hilt.android.EntryPointAccessors
import java.io.File
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SesionDispositivoTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    // ---------- Ayudas ----------

    private fun contexto(): Context =
        InstrumentationRegistry.getInstrumentation().targetContext.applicationContext

    private fun acceso(): AccesoALaSesionDePrueba =
        EntryPointAccessors.fromApplication(contexto(), AccesoALaSesionDePrueba::class.java)

    private fun archivoDeSesion(): File = File(contexto().filesDir, "datastore/$ARCHIVO_DE_SESION")

    private fun archivoSinContenido(): Boolean =
        !archivoDeSesion().exists() || archivoDeSesion().length() == 0L

    private fun soloLocal() {
        assumeTrue("Solo en la variante local", BuildConfig.FLAVOR == "local")
    }

    private fun hayTag(tag: String): Boolean = compose.hayNodoConTag(tag)

    /** Las líneas del registro de diagnóstico de este proceso, sin las de otra corrida. */
    private fun lineasDeEsteProceso(): List<String> = Dispositivo
        .correrEnShell(
            "logcat -d -v raw --pid=${Process.myPid()} -s ${Dispositivo.ETIQUETA_DEL_REGISTRO}:I"
        )
        .lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("---------") }

    /** Lo escrito en el campo editable con el testTag [tag] (en la contraseña, los puntos). */
    private fun textoDelCampo(tag: String): String = compose.onNodeWithTag(tag)
        .fetchSemanticsNode()
        .config
        .getOrNull(SemanticsProperties.EditableText)
        ?.text
        .orEmpty()

    private fun escribirLaCuenta(email: String, contrasena: String) {
        compose.esperarHasta("aparece el inicio de sesión") { hayTag(CAMPO_EMAIL) }
        compose.onNodeWithTag(CAMPO_EMAIL).performTextInput(email)
        compose.onNodeWithTag(CAMPO_CONTRASENA).performTextInput(contrasena)
    }

    private fun tocarEntrar() {
        compose.onNodeWithTag(BOTON_ENTRAR).performClick()
    }

    /** Espera "Órdenes" con la mesa 1; si en alguna vuelta aparece [prohibido], falla. */
    private fun esperarOrdenesConLaMesa1(prohibido: String? = null) {
        compose.esperarHasta("se ve Órdenes con la mesa 1") {
            if (prohibido != null && hayTag(prohibido)) {
                throw AssertionError("Apareció $prohibido antes de Órdenes")
            }
            hayTag(NAVEGACION) && hayTag(MESA_1)
        }
    }

    private fun soloLaMesa1() {
        compose.onNodeWithTag(MESA_1).assertExists()
        compose.onNodeWithTag("mesa-3", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("mesa-4", useUnmergedTree = true).assertDoesNotExist()
    }

    /** El campo del email tiene [email]; el mensaje no lo repite. */
    private fun elEmailSigueEscrito(email: String) {
        assertTrue("El campo del email no conserva lo escrito", textoDelCampo(CAMPO_EMAIL) == email)
    }

    private fun losCamposEstanVacios() {
        assertTrue("El campo del email no está vacío", textoDelCampo(CAMPO_EMAIL).isEmpty())
        assertTrue(
            "El campo de la contraseña no está vacío",
            textoDelCampo(CAMPO_CONTRASENA).isEmpty()
        )
    }

    /** Las formas en que [valor] podría estar en un archivo: tal cual y en Base64. */
    private fun formas(valor: String): Map<String, String> {
        val bytes = valor.toByteArray(Charsets.UTF_8)
        return mapOf(
            "UTF-8" to valor,
            "Base64" to Base64.getEncoder().encodeToString(bytes),
            "Base64 sin relleno" to Base64.getEncoder().withoutPadding().encodeToString(bytes),
            "Base64 URL" to Base64.getUrlEncoder().encodeToString(bytes),
            "Base64 URL sin relleno" to
                Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        )
    }

    // ---------- HU-01.c1 ----------

    @Test
    fun HU_01_c1_elMozoEntraPorLaPantallaYVeOrdenes() {
        soloLocal()
        Dispositivo.limpiarLogcat()

        escribirLaCuenta(Dispositivo.emailMozo(), Dispositivo.contrasenaMozo())
        // I-02 es el estado completo: sin teclado, con la contraseña escrita y "Entrar" habilitado.
        Espresso.closeSoftKeyboard()
        // "Entrar" habilitado prueba que la contraseña ya llegó al estado de la pantalla.
        compose.esperarHasta("se cierra el teclado y boton-entrar queda habilitado") {
            val entrar = compose.onNodeWithTag(BOTON_ENTRAR).fetchSemanticsNode().config
            !tecladoAbierto() && SemanticsProperties.Disabled !in entrar
        }
        compose.waitForIdle()
        Dispositivo.capturar("I-02")
        tocarEntrar()

        esperarOrdenesConLaMesa1()
        val iniciada = "sesion iniciada origen=inicio-de-sesion rol=waiter " +
            "restaurante=${Dispositivo.RESTAURANTE_1} "
        compose.esperarHasta("el registro anota la sesión iniciada del restaurante 1") {
            Dispositivo.lineasDelRegistro().any { it.contains(iniciada) }
        }

        // PA-3: el archivo de la sesión existe y no tiene nada de la sesión en claro ni en Base64.
        val sesion = acceso().sesionEnMemoria().sesion.value
            ?: throw AssertionError("No hay sesión en memoria después de entrar")
        assertEquals(Dispositivo.RESTAURANTE_1, sesion.restaurantId)
        assertEquals("waiter", sesion.rol)
        val archivo = archivoDeSesion()
        assertTrue("El archivo de la sesión no existe", archivo.exists())
        assertTrue("El archivo de la sesión está vacío", archivo.length() > 0)
        // ISO-8859-1 deja cada byte como un carácter: lo que se busca es ASCII, igual que en UTF-8.
        val contenido = String(archivo.readBytes(), Charsets.ISO_8859_1)
        val partes = sesion.jwt.split('.')
        val prohibidos = mapOf(
            "el JWT" to sesion.jwt,
            "el encabezado del JWT" to partes.getOrElse(0) { sesion.jwt },
            "el payload del JWT" to partes.getOrElse(1) { sesion.jwt },
            "la firma del JWT" to partes.getOrElse(2) { sesion.jwt },
            "el restaurante" to sesion.restaurantId,
            "el rol" to "waiter"
        )
        assertEquals("El JWT no tiene tres partes", 3, partes.size)
        for ((que, valor) in prohibidos) {
            for ((forma, buscado) in formas(valor)) {
                assertFalse(
                    "El archivo de la sesión tiene $que en $forma",
                    contenido.contains(buscado)
                )
            }
        }
    }

    // ---------- HU-01.h6 ----------

    @Test
    fun HU_01_h6_elMozoDelRestaurante1VeSoloSusMesas() {
        soloLocal()
        Dispositivo.limpiarLogcat()

        escribirLaCuenta(Dispositivo.emailMozo(), Dispositivo.contrasenaMozo())
        tocarEntrar()

        esperarOrdenesConLaMesa1()
        soloLaMesa1()
        compose.esperarHasta("el registro anota la consulta de mesas con cantidad=1") {
            Dispositivo.lineasDelRegistro().any { it.contains(CONSULTA_CON_UNA_MESA) }
        }
    }

    // ---------- HU-01.h3 ----------

    @Test
    fun HU_01_h3_alReabrirSeVeOrdenesSinElInicioDeSesion() {
        soloLocal()
        // Sin limpiar Logcat: sesion recuperada se anotó al crear la app, antes de este método.

        esperarOrdenesConLaMesa1(prohibido = CAMPO_EMAIL)

        compose.onNodeWithTag(CAMPO_EMAIL).assertDoesNotExist()
        compose.esperarHasta("el registro de este proceso anota la sesión recuperada") {
            lineasDeEsteProceso().any { it.contains(RECUPERADA) }
        }
    }

    @Test
    fun HU_01_h6_alReabrirSigueViendoSoloSusMesas() {
        soloLocal()
        Dispositivo.limpiarLogcat()

        esperarOrdenesConLaMesa1(prohibido = CAMPO_EMAIL)

        soloLaMesa1()
    }

    // ---------- HU-01.c2 ----------

    @Test
    fun HU_01_c2_laCuentaQueNoEsDeMozoVeElMensajeYNuncaLaOperacion() {
        soloLocal()
        Dispositivo.limpiarLogcat()

        escribirLaCuenta(Dispositivo.emailUsuario(), Dispositivo.contrasenaUsuario())
        tocarEntrar()

        compose.esperarHasta("la app muestra el mensaje de RF-2") {
            if (hayTag(NAVEGACION)) {
                throw AssertionError("Apareció una pantalla de la operación durante el intento")
            }
            compose.hayNodoQueDice(NO_ES_MOZO)
        }
        Dispositivo.capturar("I-06")
        compose.onNodeWithTag(NAVEGACION).assertDoesNotExist()
        losCamposEstanVacios()
        assertTrue(
            "Firebase sigue con un usuario después del rechazo",
            FirebaseAuth.getInstance().currentUser == null
        )
        assertEquals(EstadoDeSesion.SinSesion, acceso().sesionEnMemoria().estado.value)
        assertTrue("El archivo de la sesión tiene contenido", archivoSinContenido())
        val lineas = Dispositivo.lineasDelRegistro()
        assertTrue(
            "El registro no anota el rechazo con motivo=no-es-mozo",
            lineas.any { it.contains("sesion rechazada") && it.contains("motivo=no-es-mozo") }
        )
        assertFalse(
            "El registro anota una sesión iniciada",
            lineas.any { it.contains("sesion iniciada") }
        )

        // "Atrás" cierra la app sin mostrar la operación.
        Espresso.pressBackUnconditionally()
        compose.esperarHasta("Atrás cierra la actividad") {
            if (compose.activityRule.scenario.state == Lifecycle.State.DESTROYED) {
                true
            } else {
                if (runCatching { hayTag(NAVEGACION) }.getOrDefault(false)) {
                    throw AssertionError("Con Atrás apareció una pantalla de la operación")
                }
                false
            }
        }
    }

    // ---------- HU-01.h5 ----------

    @Test
    fun HU_01_h5_alReabrirDespuesDelRechazoSeVeElInicioDeSesion() {
        soloLocal()
        // Sin limpiar Logcat: lo que se anotó al crear la app es lo que importa.

        compose.esperarHasta("aparece el inicio de sesión") {
            if (hayTag(NAVEGACION)) {
                throw AssertionError("Al reabrir apareció una pantalla de la operación")
            }
            hayTag(CAMPO_EMAIL)
        }

        compose.onNodeWithTag(NAVEGACION).assertDoesNotExist()
        losCamposEstanVacios()
        compose.onNodeWithTag(BOTON_ENTRAR).assertIsNotEnabled()
        compose.onNodeWithTag(PORQUE_ENTRAR).assertIsDisplayed()
        Dispositivo.capturar("I-01")
        assertTrue(
            "Firebase tiene un usuario al reabrir después del rechazo",
            FirebaseAuth.getInstance().currentUser == null
        )
        assertFalse(
            "El registro de este proceso anota una sesión recuperada",
            lineasDeEsteProceso().any { it.contains(RECUPERADA) }
        )
    }

    // ---------- HU-01.h1 ----------

    @Test
    fun HU_01_h1_conUnaContrasenaIncorrectaSigueEnElInicioDeSesion() {
        soloLocal()
        Dispositivo.limpiarLogcat()
        val email = Dispositivo.emailMozo()
        // La contraseña del mozo con un sufijo: incorrecta, y sin una contraseña escrita acá.
        val incorrecta = Dispositivo.contrasenaMozo() + SUFIJO_INCORRECTO

        escribirLaCuenta(email, incorrecta)
        tocarEntrar()

        compose.esperarHasta("la app avisa que los datos no son correctos") {
            compose.hayNodoQueDice(DATOS_INCORRECTOS)
        }
        Dispositivo.capturar("I-04")
        elEmailSigueEscrito(email)
        assertTrue(
            "El campo de la contraseña quedó vacío",
            textoDelCampo(CAMPO_CONTRASENA).isNotEmpty()
        )
        compose.onNodeWithTag(NAVEGACION).assertDoesNotExist()
        assertTrue("El archivo de la sesión tiene contenido", archivoSinContenido())
    }

    // ---------- HU-01.h2 ----------

    @Test
    fun HU_01_h2_sinRedAvisaQueNoHayConexion() {
        soloLocal()
        Dispositivo.limpiarLogcat()
        val email = Dispositivo.emailMozo()
        escribirLaCuenta(email, Dispositivo.contrasenaMozo())
        val conectividad = contexto().getSystemService(ConnectivityManager::class.java)

        try {
            Dispositivo.correrEnShell("cmd connectivity airplane-mode enable")
            compose.esperarHasta("la red del emulador se cortó") {
                conectividad.activeNetwork == null
            }
            tocarEntrar()

            compose.esperarHasta("la app avisa que no hay conexión") {
                compose.hayNodoQueDice(SIN_CONEXION)
            }
            Dispositivo.capturar("I-05")
            elEmailSigueEscrito(email)
            assertTrue(
                "El campo de la contraseña quedó vacío",
                textoDelCampo(CAMPO_CONTRASENA).isNotEmpty()
            )
            compose.onNodeWithTag(NAVEGACION).assertDoesNotExist()
            compose.esperarHasta("el registro anota la sesión fallida sin conexión") {
                Dispositivo.lineasDelRegistro().any {
                    it.contains("sesion fallida") && it.contains("motivo=sin-conexion")
                }
            }
        } finally {
            Dispositivo.correrEnShell("cmd connectivity airplane-mode disable")
        }
    }

    // ---------- RNF-10 · I-07 ----------

    private fun tecladoAbierto(): Boolean = compose.runOnUiThread {
        val decor = compose.activity.window.decorView
        ViewCompat.getRootWindowInsets(decor)?.isVisible(WindowInsetsCompat.Type.ime()) == true
    }

    /** La altura de la ventana donde empieza el teclado, en px. */
    private fun arribaDelTeclado(): Float = compose.runOnUiThread {
        val decor = compose.activity.window.decorView
        val teclado = ViewCompat.getRootWindowInsets(decor)
            ?.getInsets(WindowInsetsCompat.Type.ime())
            ?.bottom
            ?: 0
        (decor.height - teclado).toFloat()
    }

    private fun bordeDeAbajo(tag: String): Float =
        compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInWindow.bottom

    @Test
    fun RNF_10_conElTecladoAbiertoSeVenElCampoYEntrar() {
        soloLocal()
        Dispositivo.limpiarLogcat()

        compose.esperarHasta("aparece el inicio de sesión") { hayTag(CAMPO_EMAIL) }
        compose.onNodeWithTag(CAMPO_EMAIL).performTextInput(EMAIL_DE_MUESTRA)
        compose.onNodeWithTag(CAMPO_CONTRASENA).performClick()
        compose.onNodeWithTag(CAMPO_CONTRASENA).performTextInput(CONTRASENA_DE_MUESTRA)

        compose.esperarHasta("el teclado en pantalla no apareció") { tecladoAbierto() }
        compose.esperarHasta("campo-contrasena y boton-entrar quedan arriba del teclado") {
            val limite = arribaDelTeclado()
            bordeDeAbajo(CAMPO_CONTRASENA) <= limite && bordeDeAbajo(BOTON_ENTRAR) <= limite
        }
        assertTrue("El teclado se cerró", tecladoAbierto())
        Dispositivo.capturar("I-07")
    }

    // ---------- I-03 · Con la réplica pausada ----------

    @Test
    fun I_03_entrandoConLaReplicaPausada() {
        soloLocal()
        assumeTrue(
            "Solo con el argumento capturas",
            !InstrumentationRegistry.getArguments().getString("capturas").isNullOrEmpty()
        )
        Dispositivo.limpiarLogcat()
        listOf(I03_LISTO, I03_HECHO, I03_VOLVER).forEach { Dispositivo.borrarArchivo(it) }

        escribirLaCuenta(Dispositivo.emailMozo(), Dispositivo.contrasenaMozo())
        var pidioVolver = false
        try {
            Dispositivo.crearArchivo(I03_LISTO)
            compose.esperarHasta("la máquina pausó la réplica") {
                Dispositivo.existeArchivo(I03_HECHO)
            }
            tocarEntrar()
            compose.esperarHasta("se ve Entrando…") { compose.hayNodoQueDice(ENTRANDO) }
            Dispositivo.capturar("I-03")
            Dispositivo.crearArchivo(I03_VOLVER)
            pidioVolver = true
            compose.esperarHasta("termina el intento de entrar") {
                hayTag(NAVEGACION) || hayTag(AVISO_INICIO)
            }
        } finally {
            // Si la prueba falló en el medio, la máquina igual reanuda la réplica.
            if (!pidioVolver) Dispositivo.crearArchivo(I03_VOLVER)
        }
    }

    private companion object {
        const val CAMPO_EMAIL = "campo-email"
        const val CAMPO_CONTRASENA = "campo-contrasena"
        const val BOTON_ENTRAR = "boton-entrar"
        const val PORQUE_ENTRAR = "porque-entrar"
        const val AVISO_INICIO = "aviso-inicio"
        const val NAVEGACION = "navegacion-principal"
        const val MESA_1 = "mesa-1"

        const val ENTRANDO = "Entrando…"
        const val DATOS_INCORRECTOS = "El email o la contraseña no son correctos."
        const val SIN_CONEXION = "No hay conexión. Revisa la red y vuelve a intentar."
        const val NO_ES_MOZO = "Esta cuenta no tiene acceso. La app es solo para mozos."

        const val RECUPERADA = "sesion recuperada"
        const val CONSULTA_CON_UNA_MESA = "mesas actualizadas origen=consulta cantidad=1"

        /** Lo que se le suma a la contraseña del mozo para que sea incorrecta. */
        const val SUFIJO_INCORRECTO = "-sufijo-que-la-vuelve-incorrecta"

        /** Los datos de I-07: el teclado se abre sin tocar "Entrar". */
        const val EMAIL_DE_MUESTRA = "lucia@example.com"
        const val CONTRASENA_DE_MUESTRA = "xxxxxxxxxx"

        /** Los archivos con que la prueba y la máquina se avisan en I-03 (DP-184). */
        const val I03_LISTO = "/data/local/tmp/tabbie-sesion.i03.listo"
        const val I03_HECHO = "/data/local/tmp/tabbie-sesion.i03.hecho"
        const val I03_VOLVER = "/data/local/tmp/tabbie-sesion.i03.volver"
    }
}
