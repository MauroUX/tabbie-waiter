// Change tk-07-cliente-de-acciones (TK-07) · Las reglas del cliente HTTP único, leídas en las
// fuentes de src/main/java (tasks 1.6; DP-27, DP-150, PA-6). Es evidencia de que ninguna otra parte
// arma su propio cliente ni repite: pasa en verde desde el principio, es control y no rojo.
// Cubre: OkHttpClient.Builder() y Retrofit.Builder() aparecen solo en comun/red/ClienteHttp.kt;
// retryOnConnectionFailure aparece solo con false; ningún .retry( ni retryWhen; ningún
// Level.HEADERS ni Level.BODY. Control positivo: la carpeta de las fuentes existe y tiene más de 10
// archivos .kt. El directorio de trabajo de los tests es android/app.
package com.tabbie.waiter.comun.red

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReglasDelClienteTest {
    private val raiz = File("src/main/java")
    private val clienteHttp = "com/tabbie/waiter/comun/red/ClienteHttp.kt"

    /** Cada fuente .kt de main, con su ruta relativa a [raiz] y su texto. */
    private val fuentes: Map<String, String> by lazy {
        raiz.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .associate { it.relativeTo(raiz).invariantSeparatorsPath to it.readText() }
    }

    private fun conTexto(texto: String): Set<String> =
        fuentes.filterValues { it.contains(texto) }.keys

    @Test
    fun `Reglas del cliente · las fuentes de main están donde se leen`() {
        assertTrue("No existe ${raiz.absolutePath}", raiz.isDirectory)
        assertTrue("Solo hay ${fuentes.size} fuentes .kt", fuentes.size > 10)
        assertTrue(fuentes.containsKey(clienteHttp))
    }

    @Test
    fun `Reglas del cliente · OkHttpClient Builder se arma solo en ClienteHttp`() {
        assertEquals(setOf(clienteHttp), conTexto("OkHttpClient.Builder()"))
    }

    @Test
    fun `Reglas del cliente · Retrofit Builder se arma solo en ClienteHttp`() {
        assertEquals(setOf(clienteHttp), conTexto("Retrofit.Builder()"))
    }

    @Test
    fun `Reglas del cliente · retryOnConnectionFailure aparece solo con false`() {
        val argumentos = fuentes.values.flatMap { texto ->
            Regex("""retryOnConnectionFailure\s*\(\s*([^)]*?)\s*\)""")
                .findAll(texto)
                .map { it.groupValues[1] }
                .toList()
        }

        // Control positivo: el cliente lo apaga en algún lado.
        assertTrue("retryOnConnectionFailure no aparece en main", argumentos.isNotEmpty())
        assertEquals(List(argumentos.size) { "false" }, argumentos)
        assertEquals(
            emptySet<String>(),
            fuentes.filterValues {
                Regex("""retryOnConnectionFailure\s*=\s*true""").containsMatchIn(it)
            }.keys
        )
    }

    @Test
    fun `Reglas del cliente · no hay retry ni retryWhen`() {
        assertEquals(emptySet<String>(), conTexto(".retry("))
        assertEquals(emptySet<String>(), conTexto("retryWhen"))
    }

    @Test
    fun `Reglas del cliente · el registro de OkHttp nunca va en HEADERS ni en BODY`() {
        assertEquals(emptySet<String>(), conTexto("Level.HEADERS"))
        assertEquals(emptySet<String>(), conTexto("Level.BODY"))
    }
}
