// S-008 · Los colores del tema son los de docs/design/tokens.css, con el mismo nombre y el mismo
// valor, y no hay ninguno de más. Cubre la escala (Escala) y los roles (Colores).
// Las tipografías, las medidas y las sombras de tokens.css no son colores: quedan afuera.
package com.tabbie.waiter.comun.ui.tema

import androidx.compose.ui.graphics.Color
import java.io.File
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColoresDeTokensTest {
    private class Token(val nombre: String, val enElTema: String, val color: Color)

    private val hexadecimal = Regex("""#([0-9A-Fa-f]{6})""")
    private val rgba =
        Regex("""rgba\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*,\s*([0-9.]+)\s*\)""")
    private val referencia = Regex("""var\(\s*--([a-z0-9-]+)\s*\)""")

    /** Cada variable de tokens.css, sin el "--", con su valor sin interpretar. */
    private val variables: Map<String, String> = run {
        // Los tests corren en android/app.
        val css = File("../../docs/design/tokens.css").readText()
        val sinComentarios = css.replace(Regex("""/\*[\s\S]*?\*/"""), "")
        Regex("""--([a-z0-9-]+)\s*:\s*([^;]+);""").findAll(sinComentarios)
            .associate { it.groupValues[1] to it.groupValues[2].trim() }
    }

    /** Solo las variables que son un color, las de la escala y las de los roles por separado. */
    private val tokens = variables.mapNotNull { (nombre, valor) ->
        colorDe(valor)?.let { Token("--$nombre", nombreEnElTema(nombre), it) }
    }
    private val roles = tokens.filter { it.nombre.startsWith("--color-") }
    private val escala = tokens - roles.toSet()

    /** El color de [valor], o null si no es un color entero (una sombra tiene dos adentro). */
    private fun colorDe(valor: String, visitadas: Set<String> = emptySet()): Color? {
        hexadecimal.matchEntire(valor)?.let {
            return Color(0xFF000000L or it.groupValues[1].toLong(16))
        }
        rgba.matchEntire(valor)?.let {
            val (rojo, verde, azul, opacidad) = it.destructured
            return Color(
                red = rojo.toInt(),
                green = verde.toInt(),
                blue = azul.toInt(),
                alpha = (opacidad.toFloat() * 255).roundToInt()
            )
        }
        val otra = referencia.matchEntire(valor)?.let { it.groupValues[1] } ?: return null
        check(otra !in visitadas) { "tokens.css: --$otra se define con ella misma" }
        return variables[otra]?.let { colorDe(it, visitadas + otra) }
    }

    /** rojo-50 → rojo50; color-demora-0-cabecera → demora0Cabecera. */
    private fun nombreEnElTema(token: String): String =
        token.removePrefix("color-").split("-").mapIndexed { posicion, parte ->
            if (posicion == 0) parte else parte.replaceFirstChar { it.uppercase() }
        }.joinToString("")

    /** Cada val de tipo Color de [objeto]: en la JVM, un campo long con el valor del Color. */
    private fun coloresDe(objeto: Any): Map<String, Color> = objeto.javaClass.declaredFields
        .filter { it.type == Long::class.javaPrimitiveType }
        .onEach { it.isAccessible = true }
        .associate { it.name to Color(it.getLong(objeto).toULong()) }

    private fun enHexa(color: Color) = "#%08X".format((color.value shr 32).toLong())

    /** Qué token falta en el tema o tiene otro valor; uno por línea, vacío si coinciden todos. */
    private fun diferencias(
        objeto: String,
        esperados: List<Token>,
        colores: Map<String, Color>
    ): String = esperados.mapNotNull { token ->
        val esperado = enHexa(token.color)
        val actual = colores[token.enElTema]
        val lugar = "${token.nombre} ($objeto.${token.enElTema}): esperaba $esperado"
        when (actual) {
            null -> "$lugar, y no está"
            token.color -> null
            else -> "$lugar, y hay ${enHexa(actual)}"
        }
    }.joinToString("\n")

    @Test
    fun `Escala · tiene cada color de la escala de tokens, con su nombre y su valor`() {
        // Control positivo: tokens.css se leyó de verdad.
        assertTrue("Colores de la escala leídos: ${escala.size}", escala.size >= 16)
        assertEquals(Color(0xFFDE1428), escala.single { it.nombre == "--rojo-600" }.color)

        assertEquals("", diferencias("Escala", escala, coloresDe(Escala)))
    }

    @Test
    fun `Colores · tiene cada rol de tokens, con su nombre y su valor`() {
        // Control positivo: se leyeron, y se resolvieron los que apuntan a otro y el velo.
        assertTrue("Roles leídos: ${roles.size}", roles.size >= 36)
        assertEquals(
            Color(0xFFDE1428),
            roles.single { it.nombre == "--color-primario" }.color
        )
        assertEquals(Color(0x801D1F23), roles.single { it.nombre == "--color-velo" }.color)

        assertEquals("", diferencias("Colores", roles, coloresDe(Colores)))
    }

    @Test
    fun `Tema · no tiene ningún color que no esté en tokens`() {
        val deLaEscala = coloresDe(Escala)
        val deLosRoles = coloresDe(Colores)

        // Control positivo: la reflexión encontró los colores del tema.
        assertTrue("Colores en Escala: ${deLaEscala.size}", deLaEscala.size >= 16)
        assertTrue("Colores en Colores: ${deLosRoles.size}", deLosRoles.size >= 36)
        assertEquals(
            "Colores de Escala que no están en tokens.css",
            emptySet<String>(),
            deLaEscala.keys - escala.map { it.enElTema }.toSet()
        )
        assertEquals(
            "Colores de Colores que no están en tokens.css",
            emptySet<String>(),
            deLosRoles.keys - roles.map { it.enElTema }.toSet()
        )
    }
}
