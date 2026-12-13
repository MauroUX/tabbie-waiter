// Change tk-11-inicio-de-sesion (TK-11) · Revisión adversarial del PR #33, hallazgo 3: una sesión
// guardada que no se puede descifrar, por el motivo que sea, es ilegible (design D3, DP-182): se
// lee como Ilegible sin lanzar, y después se puede borrar.
// Con DataStore real sobre un archivo de una carpeta temporal (TemporaryFolder), el Cifrador falso
// de AlmacenDeSesionTest para guardar, y un Cifrador que cifra igual pero cuyo descifrar lanza lo
// que tira el AndroidKeyStore cuando falla su servicio (una RuntimeException, no una
// GeneralSecurityException). Corre con Robolectric.
// Cubre: ProviderException al descifrar (Ilegible, sin lanzar), borrar después de esa lectura
// (no lanza y deja Vacia) e IllegalStateException al descifrar (Ilegible).
package com.tabbie.waiter.comun.almacenamiento

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.sesion.SesionActiva
import java.io.File
import java.security.ProviderException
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/** Un Cifrador que cifra como [CifradorFalso] y, al descifrar, lanza lo que arma [error]. */
private class CifradorConElKeystoreRoto(private val error: () -> RuntimeException) : Cifrador {
    private val cifrador = CifradorFalso()
    private val contadorDeDescifrados = AtomicInteger(0)
    val descifrados: Int get() = contadorDeDescifrados.get()

    override fun cifrar(claro: ByteArray): ByteArray = cifrador.cifrar(claro)

    override fun descifrar(cifrado: ByteArray): ByteArray {
        contadorDeDescifrados.incrementAndGet()
        throw error()
    }
}

@RunWith(AndroidJUnit4::class)
class ErroresDelKeystoreTest {
    @get:Rule
    val carpeta = TemporaryFolder()

    private val alcances = mutableListOf<CoroutineScope>()

    private val sesion = SesionActiva(
        jwt = "encabezado-sintetico.payload-sintetico.firma-sintetica",
        vence = Instant.parse("2026-12-13T20:00:00Z"),
        restaurantId = "11111111-1111-4111-8111-111111111111",
        rol = "waiter"
    )

    @After
    fun cancelarAlcances() = runBlocking {
        alcances.forEach { it.coroutineContext[Job]?.cancelAndJoin() }
    }

    private fun archivo(): File = File(carpeta.root, "datastore/$ARCHIVO_DE_SESION")

    private fun almacen(cifrador: Cifrador): AlmacenDeSesion {
        val alcance = CoroutineScope(Dispatchers.IO + SupervisorJob())
        alcances.add(alcance)
        return AlmacenDeSesionEnDataStore(archivo(), cifrador, alcance)
    }

    /** Cierra el último almacén abierto, como cuando el proceso de la app termina. */
    private suspend fun cerrarElUltimo() {
        alcances.removeAt(alcances.lastIndex).coroutineContext[Job]?.cancelAndJoin()
    }

    /** Guarda la sesión con un Cifrador que funciona y cierra ese almacén. */
    private suspend fun sesionGuardada() {
        almacen(CifradorFalso()).guardar(sesion)
        cerrarElUltimo()
        // Control positivo: el archivo tiene la sesión cifrada.
        assertTrue("No quedó la sesión en el archivo", archivo().length() > 0)
    }

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `DP-182 · el Keystore lanza ProviderException al descifrar · la lectura es Ilegible y no lanza`() =
        runTest {
            sesionGuardada()
            val cifrador =
                CifradorConElKeystoreRoto { ProviderException("keystore-de-prueba-caido") }

            val lectura = almacen(cifrador).leer()

            assertEquals(LecturaDeSesion.Ilegible, lectura)
            // Control positivo: el almacén intentó descifrar el archivo.
            assertTrue(cifrador.descifrados >= 1)
        }

    @Test
    fun `DP-182 · después de una lectura ilegible por el Keystore, borrar deja Vacia`() = runTest {
        sesionGuardada()
        val cifrador = CifradorConElKeystoreRoto { ProviderException("keystore-de-prueba-caido") }
        val almacen = almacen(cifrador)
        assertEquals(LecturaDeSesion.Ilegible, almacen.leer())

        almacen.borrar()

        assertEquals(LecturaDeSesion.Vacia, almacen.leer())
    }

    @Test
    fun `DP-182 · el Keystore lanza IllegalStateException al descifrar · la lectura es Ilegible`() =
        runTest {
            sesionGuardada()
            val cifrador =
                CifradorConElKeystoreRoto { IllegalStateException("keystore-de-prueba-sin-estado") }

            val lectura = almacen(cifrador).leer()

            assertEquals(LecturaDeSesion.Ilegible, lectura)
            // Control positivo: el almacén intentó descifrar el archivo.
            assertTrue(cifrador.descifrados >= 1)
        }
}
