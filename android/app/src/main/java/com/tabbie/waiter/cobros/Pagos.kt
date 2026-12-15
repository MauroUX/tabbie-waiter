package com.tabbie.waiter.cobros

import com.tabbie.waiter.salon.EstadoSalon
import java.math.BigDecimal

private const val PREFIJO_DE_MERCADOPAGO = "mp-"
private const val METODO_DE_MERCADOPAGO = "Mercadopago"

/** De MercadoPago por su method (sin mayúsculas) o por su requestId (D1): no se ve ni se cuenta. */
fun SolicitudDeCobro.esDeMercadoPago(): Boolean =
    metodo.equals(METODO_DE_MERCADOPAGO, ignoreCase = true) ||
        id.startsWith(PREFIJO_DE_MERCADOPAGO)

sealed interface Comensal {
    data class Identificado(val nombre: String?) : Comensal {
        /** Sin el nombre del comensal (PA-6). */
        override fun toString(): String = "Identificado"
    }

    data object SinIdentificar : Comensal
}

/** Identificado solo con un userId entero mayor que cero escrito con dígitos (D2). */
fun SolicitudDeCobro.comensal(): Comensal {
    val identificado = userId != null && userId.isNotEmpty() && userId.all { it in '0'..'9' } &&
        (userId.toLongOrNull() ?: 0L) > 0L
    if (!identificado) return Comensal.SinIdentificar
    // Un nombre con forma de email no se muestra (HU-06.h6): se trata como un comensal sin nombre.
    return Comensal.Identificado(nombre?.takeUnless { it.contains('@') })
}

/** Lo que sube en la mesa: noTipAmount, o amount si no viene (D3). */
fun SolicitudDeCobro.montoAMostrar(): BigDecimal = montoSinPropina ?: monto

/** La propina, solo si noTipAmount viene y amount lo supera (D3). */
fun SolicitudDeCobro.propina(): BigDecimal? {
    val sinPropina = montoSinPropina ?: return null
    val diferencia = monto - sinPropina
    return if (diferencia.signum() > 0) diferencia else null
}

sealed interface MedioDePago {
    data object Efectivo : MedioDePago

    data object Pos : MedioDePago

    data class Otro(val texto: String) : MedioDePago
}

fun SolicitudDeCobro.medioDePago(): MedioDePago = when {
    metodo.equals("Cash", ignoreCase = true) -> MedioDePago.Efectivo
    metodo.equals("POS", ignoreCase = true) -> MedioDePago.Pos
    else -> MedioDePago.Otro(metodo)
}

data class MesaDePagos(
    val numero: Int,
    val sesionDeMesaId: Int,
    val solicitudes: List<SolicitudDeCobro>,
    val comensales: Int = 0
)

sealed interface EstadoPagos {
    data object Cargando : EstadoPagos

    data object Error : EstadoPagos

    data object SinMesas : EstadoPagos

    data class ConMesas(val mesas: List<MesaDePagos>) : EstadoPagos
}

/**
 * Lo que se ve en "Pagos" (D4, D5): una tarjeta por mesa de Salón, por número, con las solicitudes de
 * su sesión, sin las de MercadoPago. Es la única función que lo arma: el indicador cuenta lo mismo.
 */
fun estadoPagos(salon: EstadoSalon, cobros: EstadoDeCobros): EstadoPagos = when (salon) {
    EstadoSalon.Cargando -> EstadoPagos.Cargando

    EstadoSalon.Error -> EstadoPagos.Error

    EstadoSalon.SinMesas -> EstadoPagos.SinMesas

    is EstadoSalon.ConMesas -> {
        val solicitudes = cobros.solicitudes
        when {
            solicitudes == null && cobros.errorSinDatos -> EstadoPagos.Error

            solicitudes == null -> EstadoPagos.Cargando

            else -> {
                val visibles = solicitudes.filterNot { it.esDeMercadoPago() }
                EstadoPagos.ConMesas(
                    salon.mesas.sortedBy { it.numero }.map { mesa ->
                        MesaDePagos(
                            mesa.numero,
                            mesa.sesionDeMesaId,
                            visibles.filter { it.sesionDeMesaId == mesa.sesionDeMesaId },
                            mesa.comensales.cantidad
                        )
                    }
                )
            }
        }
    }
}

val EstadoPagos.cantidadDeSolicitudes: Int
    get() = if (this is EstadoPagos.ConMesas) mesas.sumOf { it.solicitudes.size } else 0
