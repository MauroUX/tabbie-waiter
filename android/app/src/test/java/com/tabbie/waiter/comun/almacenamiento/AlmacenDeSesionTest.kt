// Change tk-11-inicio-de-sesion (TK-11) · El almacén de la sesión (design D2, DP-176), con
// DataStore real sobre un archivo de una carpeta temporal (TemporaryFolder), un Cifrador falso,
// reversible y que deja una marca reconocible (un prefijo fijo y los bytes invertidos), y un
// alcance que se cancela al terminar cada test. Corre con Robolectric.
// Cubre (HU-01.c1 y HU-01.h3, la parte del almacén): guardar y leer devuelve la misma sesión,
// también desde otro almacén sobre el mismo archivo; el archivo tiene exactamente lo que devolvió
// el Cifrador, no el JSON en claro; borrar deja Vacia y el archivo con 0 bytes o sin archivo; sin
// archivo, Vacia; y el borde del descifrado: el Cifrador que descifra (Guardada) frente al que
// lanza GeneralSecurityException (Ilegible, sin lanzar). Y el serializador: null, cero bytes.
package com.tabbie.waiter.comun.almacenamiento

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.sesion.SesionActiva
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.GeneralSecurityException
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/** Un Cifrador de prueba: reversible, con una marca al principio y los bytes invertidos. */
class CifradorFalso : Cifrador {
    /** Lo último que entró en claro y lo último que devolvió [cifrar]. */
    @Volatile var ultimoClaro: ByteArray? = null

    @Volatile var ultimoCifrado: ByteArray? = null

    private val contadorDeDescifrados = AtomicInteger(0)
    val descifrados: Int get() = contadorDeDescifrados.get()

    override fun cifrar(claro: ByteArray): ByteArray {
        val cifrado = MARCA + claro.reversedArray()
        ultimoClaro = claro.copyOf()
        ultimoCifrado = cifrado.copyOf()
        return cifrado
    }

    override fun descifrar(cifrado: ByteArray): ByteArray {
        contadorDeDescifrados.incrementAndGet()
        if (cifrado.size < MARCA.size || !cifrado.copyOfRange(0, MARCA.size).contentEquals(MARCA)) {
            throw GeneralSecurityException("sin la marca del cifrador falso")
        }
        return cifrado.copyOfRange(MARCA.size, cifrado.size).reversedArray()
    }

    companion object {
        val MARCA: ByteArray = "CIFRADO-FALSO:".toByteArray(Charsets.US_ASCII)
    }
}

/** Un Cifrador que cifra como [CifradorFalso] y nunca puede descifrar (la clave se perdió). */
class CifradorQueNoDescifra : Cifrador {
    private val cifrador = CifradorFalso()
    private val contadorDeDescifrados = AtomicInteger(0)
    val descifrados: Int get() = contadorDeDescifrados.get()

    override fun cifrar(claro: ByteArray): ByteArray = cifrador.cifrar(claro)

    override fun descifrar(cifrado: ByteArray): ByteArray {
        contadorDeDescifrados.incrementAndGet()
        throw GeneralSecurityException("la clave de prueba ya no está")
    }
}

@RunWith(AndroidJUnit4::class)
class AlmacenDeSesionTest {
    @get:Rule
    val carpeta = TemporaryFolder()

    private val alcances = mutableListOf<CoroutineScope>()

    private val vence: Instant = Instant.parse("2026-12-13T20:00:00Z")
    private val jwt = "encabezado-sintetico.payload-sintetico.firma-sintetica"
    private val restaurante = "11111111-1111-4111-8111-111111111111"
    private val sesion = SesionActiva(
        jwt = jwt,
        vence = vence,
        restaurantId = restaurante,
        rol = "waiter"
    )

    @After
    fun cancelarAlcances() = runBlocking {
        alcances.forEach { it.coroutineContext[Job]?.cancelAndJoin() }
    }

    private fun archivo(): File = File(carpeta.root, "datastore/$ARCHIVO_DE_SESION")

    private fun almacen(cifrador: Cifrador, archivo: File = archivo()): AlmacenDeSesion {
        val alcance = CoroutineScope(Dispatchers.IO + SupervisorJob())
        alcances.add(alcance)
        return AlmacenDeSesionEnDataStore(archivo, cifrador, alcance)
    }

    /** Cierra el último almacén abierto, como cuando el proceso de la app termina. */
    private suspend fun cerrarElUltimo() {
        alcances.removeAt(alcances.lastIndex).coroutineContext[Job]?.cancelAndJoin()
    }

    private fun contiene(bytes: ByteArray, buscado: String): Boolean =
        String(bytes, Charsets.ISO_8859_1).contains(buscado)

    @Test
    fun `HU-01_c1 · guardar y leer devuelve Guardada con la misma sesión`() = runTest {
        val almacen = almacen(CifradorFalso())

        almacen.guardar(sesion)

        assertEquals(LecturaDeSesion.Guardada(sesion), almacen.leer())
    }

    @Test
    fun `HU-01_h3 · otro almacén sobre el mismo archivo lee la sesión guardada`() = runTest {
        almacen(CifradorFalso()).guardar(sesion)
        cerrarElUltimo()
        val cifrador = CifradorFalso()

        val lectura = almacen(cifrador).leer()

        assertEquals(LecturaDeSesion.Guardada(sesion), lectura)
        assertEquals(1, cifrador.descifrados)
    }

    @Test
    fun `PA-3 · el archivo tiene exactamente lo que devolvió el Cifrador y no el JSON en claro`() =
        runTest {
            val cifrador = CifradorFalso()
            val almacen = almacen(cifrador)

            almacen.guardar(sesion)

            val cifrado = checkNotNull(cifrador.ultimoCifrado) { "No se llamó a cifrar" }
            val claro = checkNotNull(cifrador.ultimoClaro)
            // Control positivo: lo que entró al Cifrador es la sesión entera.
            assertTrue("El JSON no tiene el JWT", contiene(claro, jwt))
            assertTrue("El JSON no tiene el restaurante", contiene(claro, restaurante))
            assertTrue("El JSON no tiene el rol", contiene(claro, "waiter"))
            val enDisco = archivo().readBytes()
            assertArrayEquals(cifrado, enDisco)
            assertFalse("El archivo tiene el JWT en claro", contiene(enDisco, jwt))
            assertFalse("El archivo tiene el restaurante en claro", contiene(enDisco, restaurante))
            assertFalse("El archivo tiene el rol en claro", contiene(enDisco, "waiter"))
        }

    @Test
    fun `Almacén · borrar deja Vacia y el archivo con 0 bytes o sin archivo`() = runTest {
        val almacen = almacen(CifradorFalso())
        almacen.guardar(sesion)
        // Control positivo: antes de borrar, el archivo tiene la sesión.
        assertTrue(archivo().length() > 0)

        almacen.borrar()

        assertEquals(LecturaDeSesion.Vacia, almacen.leer())
        assertTrue(
            "El archivo de la sesión quedó con ${archivo().length()} bytes",
            !archivo().exists() || archivo().length() == 0L
        )
    }

    @Test
    fun `Almacén · sin archivo la lectura es Vacia`() = runTest {
        assertFalse(archivo().exists())

        assertEquals(LecturaDeSesion.Vacia, almacen(CifradorFalso()).leer())
    }

    @Test
    fun `HU-01_h3 · borde del descifrado · el Cifrador que descifra da Guardada`() = runTest {
        almacen(CifradorFalso()).guardar(sesion)
        cerrarElUltimo()
        val cifrador = CifradorFalso()

        val lectura = almacen(cifrador).leer()

        assertEquals(LecturaDeSesion.Guardada(sesion), lectura)
        assertTrue(cifrador.descifrados >= 1)
    }

    @Test
    fun `HU-01_h3 · borde del descifrado · el Cifrador que falla da Ilegible`() = runTest {
        almacen(CifradorFalso()).guardar(sesion)
        cerrarElUltimo()
        val cifrador = CifradorQueNoDescifra()

        val lectura = almacen(cifrador).leer()

        assertEquals(LecturaDeSesion.Ilegible, lectura)
        // Control positivo: el almacén intentó descifrar el archivo.
        assertTrue(cifrador.descifrados >= 1)
    }

    @Test
    fun `Serializador · una sesión nula son cero bytes y cero bytes son una sesión nula`() =
        runTest {
            val serializador = SerializadorDeSesion(CifradorFalso())
            val salida = ByteArrayOutputStream()

            serializador.writeTo(null, salida)

            assertEquals(0, salida.size())
            assertNull(serializador.readFrom(ByteArrayInputStream(ByteArray(0))))
            assertNull(serializador.defaultValue)
            // Control positivo: una sesión sí se escribe, y se vuelve a leer igual.
            val conSesion = ByteArrayOutputStream()
            serializador.writeTo(sesion, conSesion)
            assertTrue(conSesion.size() > 0)
            val leida = serializador.readFrom(ByteArrayInputStream(conSesion.toByteArray()))
            assertEquals(sesion, leida)
        }
}
