// Change tk-15-confirmar-o-eliminar (TK-15) · Los textos de "Confirmar pago" y "Eliminar" tal como
// los dice la guía (sistema-de-diseno.md, sección 6.3) y el design (D2 y D6, con los tres textos
// nuevos que aprobó el humano), y cómo se resuelve un Texto en los tests sobre Robolectric, con los
// recursos de la app. No cubre ningún scenario por sí solo.
//
// Los avisos de las acciones llevan un Texto con el id de un recurso de strings_pagos.xml, cuyo
// nombre no fija el contrato: los tests comparan el texto resuelto, no el id. Para armar un aviso
// en una prueba de pantalla, textoDeLaGuia busca entre los recursos de la app el que tiene el texto
// de la guía.
package com.tabbie.waiter.cobros

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.acciones.Aviso
import com.tabbie.waiter.comun.acciones.Texto

object TextosDePagos {
    const val SIN_NOMBRE = "Comensal sin nombre"
    const val CONFIRMAR = "Confirmar pago"
    const val CONFIRMANDO = "Confirmando…"
    const val ELIMINAR = "Eliminar"
    const val ELIMINANDO = "Eliminando…"
    const val ACTUALIZANDO = "Actualizando…"
    const val VOLVER = "Volver"
    const val LINEA_DEL_DIALOGO = "A lo pagado de la mesa se suma el monto, sin la propina."
    const val EXPLICACION_SIN_COMENSAL = "No se puede confirmar sin comensal. Registra el monto " +
        "como cobro manual y después elimina esta solicitud."

    const val CAMBIO = "La solicitud cambió desde que la abriste, y no se confirmó ningún pago. " +
        "Revísala y vuelve a intentar."
    const val REVISION_FALLIDA = "No se pudo revisar la solicitud, y no se confirmó ningún pago. " +
        "Puedes volver a intentar."
    const val CONFIRMAR_FALLO_SIGUE = "No se pudo confirmar el pago, y la solicitud sigue " +
        "pendiente. Puedes volver a intentar."
    const val CONFIRMAR_FALLO_SIN_REVISAR = "No se pudo confirmar el pago, y no se pudo revisar " +
        "si se registró. Revisa lo pagado de la mesa antes de volver a intentar."
    const val ELIMINAR_FALLO = "No se pudo eliminar la solicitud, y sigue en la mesa. Puedes " +
        "volver a intentar."

    fun titulo(mesa: Int) = "¿Confirmar el pago de la mesa $mesa?"

    fun confirmado(comensal: String, mesa: Int) = "Pago de $comensal confirmado en la mesa $mesa."

    fun eliminada(comensal: String, mesa: Int) =
        "Solicitud de $comensal eliminada en la mesa $mesa."

    fun eliminadaSinComensal(mesa: Int) = "Solicitud sin comensal eliminada en la mesa $mesa."

    fun yaNoEstaSinConfirmar(comensal: String, mesa: Int) =
        "La solicitud de $comensal en la mesa $mesa ya no está. No se confirmó ningún pago."

    fun yaNoEstaRevisa(comensal: String, mesa: Int) =
        "La solicitud de $comensal en la mesa $mesa ya no está. Revisa lo pagado de la mesa."

    private val contexto: Context
        get() = ApplicationProvider.getApplicationContext()

    /** [texto] resuelto con los recursos de la app; un argumento que es un Texto, también. */
    fun resuelto(texto: Texto): String {
        val simple = texto as? Texto.Simple
        val plural = texto as? Texto.Plural
        return when {
            simple != null -> contexto.getString(simple.id, *argumentos(simple.argumentos))

            plural != null -> contexto.resources.getQuantityString(
                plural.id,
                plural.cantidad,
                *argumentos(plural.argumentos)
            )

            else -> throw AssertionError("Texto que la prueba no sabe resolver: $texto")
        }
    }

    private fun argumentos(argumentos: List<Any>): Array<Any> =
        argumentos.map { (it as? Texto)?.let(::resuelto) ?: it }.toTypedArray()

    /** El texto de un aviso, resuelto; null sin aviso. */
    fun resuelto(aviso: Aviso?): String? {
        val alPie = aviso as? Aviso.AlPie
        val enTarjeta = aviso as? Aviso.EnTarjeta
        return when {
            alPie != null -> resuelto(alPie.texto)
            enTarjeta != null -> resuelto(enTarjeta.texto)
            else -> null
        }
    }

    /** Un Texto con el recurso de la app cuyo texto cumple [esElDeLaGuia], con [argumentos]. */
    fun textoDeLaGuia(esElDeLaGuia: (String) -> Boolean, vararg argumentos: Any): Texto {
        val id = R.string::class.java.fields
            .mapNotNull { campo -> runCatching { campo.getInt(null) }.getOrNull() }
            .firstOrNull { esElDeLaGuia(contexto.resources.getText(it).toString()) }
        checkNotNull(id) { "Ningún recurso de la app tiene el texto que se busca" }
        return Texto.Simple(id, argumentos.toList())
    }
}
