// Change tk-14-pagos-solicitudes (TK-14) · Los @Preview de "Pagos" dentro de la navegación
// principal con "Pagos" activa, uno por estado (DP-106, design D13): a 960 × 600 dp y, con el sufijo
// Referencia, a 1280 × 800 dp. La insignia es el conteo de lo que se ve (cantidadDeSolicitudes).
// Imágenes: P-01 (carga), P-02 (error), P-03 (vacío), pagos.png (P-04, con datos), P-05 (sin comensal
// identificado) y P-12 (sin conexión). Los datos son los del salón de ejemplo de
// docs/design/README.md, mesas 1 a 6: Gonzalo en la 1 ($ 1.500,00 por POS, propina $ 150,00), Carla
// en la 2 ($ 1.000,00 en efectivo), Ana en la 4 ($ 1.500,00 en efectivo), y las 3, 5 y 6 sin
// solicitudes; en P-05, la mesa 3 suma una sin comensal de $ 500,00 en efectivo. Con "N comensales"
// de cada mesa como en las maquetas (desde TK-15), y sin el pie de cada mesa (TK-16).
package com.tabbie.waiter.cobros

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.tabbie.waiter.NavegacionPrincipal
import com.tabbie.waiter.Seccion
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import java.math.BigDecimal

private fun solicitudDeMuestra(
    id: String,
    mesa: Int,
    userId: String?,
    nombre: String?,
    monto: String,
    montoSinPropina: String,
    metodo: String
) = SolicitudDeCobro(
    id = id,
    mesa = mesa,
    sesionDeMesaId = 100 + mesa,
    userId = userId,
    monto = BigDecimal(monto),
    montoSinPropina = BigDecimal(montoSinPropina),
    metodo = metodo,
    nombre = nombre
)

private val gonzalo = solicitudDeMuestra("sol-gonzalo", 1, "101", "Gonzalo", "1650", "1500", "POS")
private val carla = solicitudDeMuestra("sol-carla", 2, "103", "Carla", "1000", "1000", "Cash")
private val ana = solicitudDeMuestra("sol-ana", 4, "107", "Ana", "1500", "1500", "Cash")
private val sinComensal = solicitudDeMuestra("sol-mesa-3", 3, null, null, "500", "500", "Cash")

/** Los comensales de cada mesa, como en las maquetas P-04 a P-12 (TK-15, DP-191). */
private val comensalesDeMuestra = mapOf(1 to 2, 2 to 1, 3 to 3, 4 to 2, 5 to 4, 6 to 1)

private fun mesa(numero: Int, vararg solicitudes: SolicitudDeCobro) = MesaDePagos(
    numero = numero,
    sesionDeMesaId = 100 + numero,
    solicitudes = solicitudes.toList(),
    comensales = comensalesDeMuestra[numero] ?: 0
)

/** P-04: las mesas 1 a 6 del salón de ejemplo, con tres solicitudes. */
private val conDatos = EstadoPagos.ConMesas(
    listOf(
        mesa(1, gonzalo),
        mesa(2, carla),
        mesa(3),
        mesa(4, ana),
        mesa(5),
        mesa(6)
    )
)

/** P-05: el mismo salón, con la solicitud sin comensal en la mesa 3. */
private val conSinComensal = EstadoPagos.ConMesas(
    listOf(
        mesa(1, gonzalo),
        mesa(2, carla),
        mesa(3, sinComensal),
        mesa(4, ana),
        mesa(5),
        mesa(6)
    )
)

@Composable
private fun PagosDeMuestra(estado: EstadoPagos, sinConexion: Boolean = false) {
    TabbieTheme {
        NavegacionPrincipal(
            seccion = Seccion.PAGOS,
            sinConexion = sinConexion,
            alElegirSeccion = {},
            solicitudesEnPagos = estado.cantidadDeSolicitudes
        ) {
            PantallaPagos(
                estado = estado,
                alVolverACargar = {},
                alConfirmar = {},
                alEliminar = {}
            )
        }
    }
}

// ---------- P-01 · Carga ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun PagosCarga() {
    PagosDeMuestra(EstadoPagos.Cargando)
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun PagosCargaReferencia() {
    PagosDeMuestra(EstadoPagos.Cargando)
}

// ---------- P-02 · Error ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun PagosError() {
    PagosDeMuestra(EstadoPagos.Error)
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun PagosErrorReferencia() {
    PagosDeMuestra(EstadoPagos.Error)
}

// ---------- P-03 · Vacío ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun PagosVacio() {
    PagosDeMuestra(EstadoPagos.SinMesas)
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun PagosVacioReferencia() {
    PagosDeMuestra(EstadoPagos.SinMesas)
}

// ---------- P-04 · Con datos (insignia en 3) ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun PagosConDatos() {
    PagosDeMuestra(conDatos)
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun PagosConDatosReferencia() {
    PagosDeMuestra(conDatos)
}

// ---------- P-05 · Sin comensal identificado (insignia en 4) ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun PagosSinComensal() {
    PagosDeMuestra(conSinComensal)
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun PagosSinComensalReferencia() {
    PagosDeMuestra(conSinComensal)
}

// ---------- P-12 · Sin conexión (P-04 con el aviso, insignia en 3) ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun PagosSinConexion() {
    PagosDeMuestra(conDatos, sinConexion = true)
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun PagosSinConexionReferencia() {
    PagosDeMuestra(conDatos, sinConexion = true)
}
