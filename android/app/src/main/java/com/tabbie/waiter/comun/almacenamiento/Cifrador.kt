package com.tabbie.waiter.comun.almacenamiento

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject

/** Cifra la sesión guardada (design D2, DP-176). */
interface Cifrador {
    fun cifrar(claro: ByteArray): ByteArray

    /** Lanza java.security.GeneralSecurityException si no se puede descifrar o fue alterado. */
    fun descifrar(cifrado: ByteArray): ByteArray
}

/** AES-256-GCM con una clave del Android Keystore, alias `tabbie-sesion`. */
class CifradorDelKeystore @Inject constructor() : Cifrador {
    override fun cifrar(claro: ByteArray): ByteArray {
        val cifra = Cipher.getInstance(TRANSFORMACION)
        cifra.init(Cipher.ENCRYPT_MODE, clave())
        val iv = cifra.iv
        return byteArrayOf(VERSION) + iv + cifra.doFinal(claro)
    }

    override fun descifrar(cifrado: ByteArray): ByteArray {
        if (cifrado.size <= ENCABEZADO || cifrado[0] != VERSION) {
            throw GeneralSecurityException("Contenido cifrado con un formato desconocido")
        }
        val iv = cifrado.copyOfRange(1, ENCABEZADO)
        val cifra = Cipher.getInstance(TRANSFORMACION)
        cifra.init(Cipher.DECRYPT_MODE, clave(), GCMParameterSpec(BITS_DE_ETIQUETA, iv))
        return cifra.doFinal(cifrado, ENCABEZADO, cifrado.size - ENCABEZADO)
    }

    /** La clave del Keystore; se crea la primera vez, sin autenticación del usuario. */
    @Synchronized
    private fun clave(): SecretKey {
        val almacen = KeyStore.getInstance(PROVEEDOR).apply { load(null) }
        val existente = almacen.getKey(ALIAS, null)
        if (existente is SecretKey) return existente
        val generador = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVEEDOR)
        generador.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(BITS_DE_CLAVE)
                .setUserAuthenticationRequired(false)
                .build()
        )
        return generador.generateKey()
    }

    private companion object {
        const val PROVEEDOR = "AndroidKeyStore"
        const val ALIAS = "tabbie-sesion"
        const val TRANSFORMACION = "AES/GCM/NoPadding"
        const val VERSION: Byte = 1
        const val BYTES_DEL_IV = 12
        const val ENCABEZADO = 1 + BYTES_DEL_IV
        const val BITS_DE_ETIQUETA = 128
        const val BITS_DE_CLAVE = 256
    }
}
