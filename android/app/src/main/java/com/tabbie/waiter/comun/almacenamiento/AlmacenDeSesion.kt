package com.tabbie.waiter.comun.almacenamiento

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import com.tabbie.waiter.sesion.SesionActiva
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException
import java.time.DateTimeException
import java.time.Instant
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** El archivo de la sesión, en files/datastore/. */
const val ARCHIVO_DE_SESION = "sesion.cifrada"

/** Lo que va dentro del archivo, antes de cifrar: la sesión en segundos de época. */
@Serializable
private class SesionEnArchivo(
    val jwt: String,
    val vence: Long,
    val restaurantId: String,
    val rol: String
)

/** La sesión entera pasa por el [Cifrador]; null son cero bytes. */
class SerializadorDeSesion(private val cifrador: Cifrador) : Serializer<SesionActiva?> {
    override val defaultValue: SesionActiva?
        get() = null

    override suspend fun readFrom(input: InputStream): SesionActiva? {
        val bytes = input.readBytes()
        if (bytes.isEmpty()) return null
        try {
            val claro = cifrador.descifrar(bytes)
            val guardada = Json.decodeFromString<SesionEnArchivo>(String(claro, Charsets.UTF_8))
            return SesionActiva(
                jwt = guardada.jwt,
                vence = Instant.ofEpochSecond(guardada.vence),
                restaurantId = guardada.restaurantId,
                rol = guardada.rol
            )
        } catch (e: GeneralSecurityException) {
            throw CorruptionException("La sesión guardada no se pudo descifrar", e)
        } catch (e: SerializationException) {
            throw CorruptionException("La sesión guardada no se pudo leer", e)
        } catch (e: IllegalArgumentException) {
            throw CorruptionException("La sesión guardada no se pudo leer", e)
        } catch (e: DateTimeException) {
            throw CorruptionException("La sesión guardada tiene un vencimiento inválido", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: RuntimeException) {
            // El AndroidKeyStore también falla con RuntimeException (ProviderException,
            // IllegalStateException): la sesión es igual de ilegible (DP-182).
            throw CorruptionException("La sesión guardada no se pudo descifrar", e)
        }
    }

    override suspend fun writeTo(t: SesionActiva?, output: OutputStream) {
        if (t == null) return
        val json = Json.encodeToString(
            SesionEnArchivo(
                jwt = t.jwt,
                vence = t.vence.epochSecond,
                restaurantId = t.restaurantId,
                rol = t.rol
            )
        )
        output.write(cifrador.cifrar(json.toByteArray(Charsets.UTF_8)))
    }
}

sealed interface LecturaDeSesion {
    data object Vacia : LecturaDeSesion

    data object Ilegible : LecturaDeSesion

    data class Guardada(val sesion: SesionActiva) : LecturaDeSesion
}

interface AlmacenDeSesion {
    /** Nunca lanza: un archivo que el Cifrador no descifra es [LecturaDeSesion.Ilegible]. */
    suspend fun leer(): LecturaDeSesion

    /** Puede lanzar IOException. */
    suspend fun guardar(sesion: SesionActiva)

    suspend fun borrar()
}

class AlmacenDeSesionEnDataStore(archivo: File, cifrador: Cifrador, alcance: CoroutineScope) :
    AlmacenDeSesion {
    /** Se levanta cuando DataStore no pudo leer el archivo y lo reemplazó por uno vacío. */
    private val ilegible = AtomicBoolean(false)

    private val datos: DataStore<SesionActiva?> = DataStoreFactory.create(
        serializer = SerializadorDeSesion(cifrador),
        corruptionHandler = ReplaceFileCorruptionHandler {
            ilegible.set(true)
            null
        },
        scope = alcance,
        produceFile = { archivo }
    )

    override suspend fun leer(): LecturaDeSesion = try {
        val sesion = datos.data.first()
        when {
            sesion != null -> LecturaDeSesion.Guardada(sesion)
            ilegible.get() -> LecturaDeSesion.Ilegible
            else -> LecturaDeSesion.Vacia
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Nunca lanza: lo que no se pudo leer se trata como ilegible y se borra (DP-182).
        LecturaDeSesion.Ilegible
    }

    override suspend fun guardar(sesion: SesionActiva) {
        datos.updateData { sesion }
        ilegible.set(false)
    }

    override suspend fun borrar() {
        datos.updateData { null }
        ilegible.set(false)
    }
}
