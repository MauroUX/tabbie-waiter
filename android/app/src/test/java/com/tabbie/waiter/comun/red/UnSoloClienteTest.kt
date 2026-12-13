// Change tk-07-cliente-de-acciones (TK-07) · Revisión adversarial del PR #30, hallazgo R2: un solo
// cliente HTTP (DP-27, DP-150), leído en las fuentes de src/main/java, como ReglasDelClienteTest. El
// directorio de trabajo de los tests es android/app. Cubre:
// - ningún archivo de main llama al constructor OkHttpClient(;
// - solo comun/red/ClienteHttp.kt, comun/red/ModuloRed.kt y comun/eventos/Eventos.kt usan
//   okhttp3.OkHttpClient;
// - solo ClienteHttp.kt y ModuloRed.kt llaman a crearRetrofit(;
// - ningún archivo de main toca networkInterceptors() ni interceptors();
// - fuera de ClienteHttp.kt, en los archivos que usan okhttp3.OkHttpClient, ninguna línea con
//   .newBuilder(), salvo las de toHttpUrl().
// Cada prueba, al fallar, nombra el archivo y la línea que rompen la regla. Contra el main de hoy
// pasan: la sesión principal comprueba que fallan plantando una violación de prueba.
package com.tabbie.waiter.comun.red

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class UnSoloClienteTest {
    private val raiz = File("src/main/java")
    private val red = "com/tabbie/waiter/comun/red"
    private val clienteHttp = "$red/ClienteHttp.kt"
    private val moduloRed = "$red/ModuloRed.kt"
    private val eventos = "com/tabbie/waiter/comun/eventos/Eventos.kt"

    /** Cada fuente .kt de main, con su ruta relativa a [raiz] y su texto. */
    private val fuentes: Map<String, String> by lazy {
        raiz.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .associate { it.relativeTo(raiz).invariantSeparatorsPath to it.readText() }
    }

    /** Cada línea de main que cumple [regla], como "ruta:número: línea". */
    private fun lineasQue(
        archivos: Map<String, String> = fuentes,
        regla: (String) -> Boolean
    ): List<String> = archivos.flatMap { (ruta, texto) ->
        texto.lines().mapIndexedNotNull { indice, linea ->
            if (regla(linea)) "$ruta:${indice + 1}: ${linea.trim()}" else null
        }
    }

    private fun ruta(lineaEncontrada: String) = lineaEncontrada.substringBefore(":")

    private val usaOkHttpClient = Regex("""okhttp3\.(OkHttpClient\b|\*)""")

    /** Los archivos que importan o nombran okhttp3.OkHttpClient (o importan todo okhttp3). */
    private val conOkHttpClient: Map<String, String> by lazy {
        fuentes.filterValues { usaOkHttpClient.containsMatchIn(it) }
    }

    private fun comprobarNinguna(regla: String, encontradas: List<String>) {
        assertTrue(
            "$regla. La rompen:\n${encontradas.joinToString("\n")}",
            encontradas.isEmpty()
        )
    }

    @Test
    fun `R2 · las fuentes de main están donde se leen`() {
        assertTrue("No existe ${raiz.absolutePath}", raiz.isDirectory)
        assertTrue("Solo hay ${fuentes.size} fuentes .kt", fuentes.size > 10)
        assertTrue("No está $clienteHttp", fuentes.containsKey(clienteHttp))
    }

    @Test
    fun `R2 · ningún archivo de main llama al constructor de OkHttpClient`() {
        val constructor = Regex("""(?<![\w.])OkHttpClient\s*\(""")

        comprobarNinguna(
            "Nadie arma un OkHttpClient() propio",
            lineasQue { constructor.containsMatchIn(it) }
        )
    }

    @Test
    fun `R2 · solo ClienteHttp, ModuloRed y Eventos usan OkHttpClient`() {
        val permitidos = setOf(clienteHttp, moduloRed, eventos)
        // Control positivo: el cliente único lo usa.
        assertTrue(
            "$clienteHttp no usa okhttp3.OkHttpClient",
            conOkHttpClient.containsKey(clienteHttp)
        )

        comprobarNinguna(
            "Solo $permitidos usan okhttp3.OkHttpClient",
            lineasQue { usaOkHttpClient.containsMatchIn(it) }
                .filter { ruta(it) !in permitidos }
        )
    }

    @Test
    fun `R2 · solo ClienteHttp y ModuloRed llaman a crearRetrofit`() {
        val permitidos = setOf(clienteHttp, moduloRed)
        val llamada = Regex("""\bcrearRetrofit\s*\(""")
        // Control positivo: crearRetrofit está en las fuentes.
        assertTrue(
            "crearRetrofit( no aparece en main",
            lineasQue { llamada.containsMatchIn(it) }.isNotEmpty()
        )

        comprobarNinguna(
            "Solo $permitidos llaman a crearRetrofit(",
            lineasQue { llamada.containsMatchIn(it) }.filter { ruta(it) !in permitidos }
        )
    }

    @Test
    fun `R2 · ningún archivo de main toca networkInterceptors ni interceptors`() {
        val lista = Regex("""\b(networkInterceptors|interceptors)\s*\(\s*\)""")

        comprobarNinguna(
            "Nadie cambia la lista de interceptores del cliente",
            lineasQue { lista.containsMatchIn(it) }
        )
    }

    @Test
    fun `R2 · fuera de ClienteHttp, quien usa OkHttpClient no llama a newBuilder`() {
        // Control positivo: además de ClienteHttp hay otros archivos que se revisan.
        assertTrue(
            "Solo $clienteHttp usa okhttp3.OkHttpClient: ${conOkHttpClient.keys}",
            (conOkHttpClient.keys - clienteHttp).isNotEmpty()
        )

        comprobarNinguna(
            "Fuera de $clienteHttp no se deriva otro cliente con .newBuilder()",
            lineasQue(conOkHttpClient - clienteHttp) {
                it.contains(".newBuilder()") && !it.contains("toHttpUrl()")
            }
        )
    }
}
