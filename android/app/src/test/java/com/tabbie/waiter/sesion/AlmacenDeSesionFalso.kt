// Change tk-11-inicio-de-sesion (TK-11) · Un AlmacenDeSesion falso, en memoria, para las
// pruebas de Sesión (design D3 y D4): cuenta las lecturas, las escrituras y los borrados, anota
// en qué estado estaba la sesión en memoria cuando le pidieron guardar, puede fallar al guardar
// con una IOException y puede dejar la lectura sin contestar hasta que la prueba la complete.
// No es la pieza que se prueba: es el borde que nombra el contrato (AlmacenDeSesion).
package com.tabbie.waiter.sesion

import com.tabbie.waiter.comun.almacenamiento.AlmacenDeSesion
import com.tabbie.waiter.comun.almacenamiento.LecturaDeSesion
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred

class AlmacenDeSesionFalso(
    /** Lo que devuelve [leer] mientras no haya una lectura pendiente. */
    @Volatile var lectura: LecturaDeSesion = LecturaDeSesion.Vacia,
    /** La sesión en memoria, para anotar en qué estado estaba al guardar. */
    private val sesionEnMemoria: SesionEnMemoria? = null
) : AlmacenDeSesion {
    val guardadas: MutableList<SesionActiva> = CopyOnWriteArrayList()

    /** El estado de la sesión en memoria en cada llamada a [guardar]. */
    val estadoAlGuardar: MutableList<EstadoDeSesion> = CopyOnWriteArrayList()

    private val contadorDeLecturas = AtomicInteger(0)
    private val contadorDeBorrados = AtomicInteger(0)

    val lecturas: Int get() = contadorDeLecturas.get()
    val borrados: Int get() = contadorDeBorrados.get()

    /** Si no es null, [leer] espera a que la prueba la complete. */
    @Volatile var lecturaPendiente: CompletableDeferred<LecturaDeSesion>? = null

    /** Si no es null, [guardar] la lanza sin guardar nada. */
    @Volatile var falloAlGuardar: IOException? = null

    /**
     * Si es false, [borrar] cuenta pero no vacía [lectura]: así una lectura posterior todavía
     * encontraría una sesión, y la prueba ve si Sesión la aplica o no.
     */
    @Volatile var borrarVacia: Boolean = true

    override suspend fun leer(): LecturaDeSesion {
        contadorDeLecturas.incrementAndGet()
        val pendiente = lecturaPendiente
        return pendiente?.await() ?: lectura
    }

    override suspend fun guardar(sesion: SesionActiva) {
        sesionEnMemoria?.let { estadoAlGuardar.add(it.estado.value) }
        falloAlGuardar?.let { throw it }
        guardadas.add(sesion)
        lectura = LecturaDeSesion.Guardada(sesion)
    }

    override suspend fun borrar() {
        contadorDeBorrados.incrementAndGet()
        if (borrarVacia) lectura = LecturaDeSesion.Vacia
    }
}
