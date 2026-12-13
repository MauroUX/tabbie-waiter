// Change tk-11-inicio-de-sesion (TK-11) · El cifrador de la sesión con una clave del Android
// Keystore (design D2, DP-176), en el dispositivo: Robolectric no tiene el Keystore. No necesita
// cuenta ni réplica, así que corre en la corrida general de pruebas-en-dispositivo.sh.
// Cubre: la ida y vuelta devuelve lo mismo; dos cifrados del mismo texto dan bytes distintos (un IV
// nuevo cada vez); y un byte cambiado hace que descifrar lance GeneralSecurityException.
package com.tabbie.waiter.comun.almacenamiento

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.security.GeneralSecurityException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CifradorDelKeystoreTest {
    private val claro = "texto-de-prueba-del-cifrador-sin-datos-reales".toByteArray(Charsets.UTF_8)

    private fun contiene(bytes: ByteArray, buscado: ByteArray): Boolean =
        String(bytes, Charsets.ISO_8859_1).contains(String(buscado, Charsets.ISO_8859_1))

    @Test
    fun DP_176_laIdaYVueltaDevuelveLoMismo() {
        val cifrador = CifradorDelKeystore()

        val cifrado = cifrador.cifrar(claro)

        assertFalse("El cifrado tiene el texto en claro", contiene(cifrado, claro))
        assertArrayEquals(claro, cifrador.descifrar(cifrado))
    }

    @Test
    fun DP_176_dosCifradosDelMismoTextoSonDistintos() {
        val cifrador = CifradorDelKeystore()

        val primero = cifrador.cifrar(claro)
        val segundo = cifrador.cifrar(claro)

        assertFalse("Los dos cifrados son iguales", primero.contentEquals(segundo))
        // Control positivo: los dos se descifran al mismo texto.
        assertArrayEquals(claro, cifrador.descifrar(primero))
        assertArrayEquals(claro, cifrador.descifrar(segundo))
    }

    @Test
    fun DP_176_unByteCambiadoHaceFallarElDescifrado() {
        val cifrador = CifradorDelKeystore()
        val cifrado = cifrador.cifrar(claro)
        // Control positivo: sin cambios, se descifra.
        assertArrayEquals(claro, cifrador.descifrar(cifrado))

        val alterado = cifrado.copyOf()
        val ultimo = alterado.lastIndex
        alterado[ultimo] = (alterado[ultimo].toInt() xor 0x01).toByte()

        assertThrows(GeneralSecurityException::class.java) { cifrador.descifrar(alterado) }
    }
}
