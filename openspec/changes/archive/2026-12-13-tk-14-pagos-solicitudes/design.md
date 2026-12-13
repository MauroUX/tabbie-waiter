## Context

- **Lo que ya hay:** `RepositorioDeCobros` (único, DP-109) consulta T06 cada 15 s, la saca en el momento con cada evento de solicitud (DP-110) y al reconectar (DP-118), y quita las de `in-person-payment-request-deleted` (DP-160). `LectorDeSolicitudes` lee la solicitud igual de T06 y del evento, sin `userName`. `RepositorioDeSalon.estado` tiene las mesas activas, con el número y el `sesionDeMesaId`, y `volverACargar()`. La navegación principal (raíz del paquete) muestra `PagosProvisoria` (DP-147). `TarjetaDeMesa`, `ItemDeBarraLateral`, `Boton`, `Etiqueta` y los estados de pantalla están en `comun/ui/componentes/` (DP-146).
- **Restricciones de esta tanda:** TK-12 cambia `salon/` y TK-11 cambia `sesion/` y `MainActivity`, en paralelo. "Pagos" solo lee `RepositorioDeSalon` y no toca esos paquetes. Los componentes nuevos van en su archivo, con sus tests en un archivo nuevo, y los textos en `strings_pagos.xml`.
- **El contrato** no cambia: T05, T06, T17 e `in-person-payment-request-deleted`, ya consultados o escuchados.

## Goals / Non-Goals

**Goals:**

- "Pagos" con una tarjeta por mesa activa, sus solicitudes presenciales y sus cuatro estados, y el indicador sobre "Pagos", que cuentan lo mismo.
- El nombre del comensal en pantalla y nunca en el registro.
- Cada criterio de HU-06 probado en la suite y en el emulador contra la réplica.

**Non-Goals:**

- Las acciones de "Confirmar pago" y "Eliminar", la regla de RF-25 y el reacomodo de DS-30 (TK-15); el pie de la tarjeta (TK-16); "N comensales" (TK-10); MercadoPago y los cobros registrados (HU-13).

## Decisions

### D1 · Cómo se reconoce una solicitud de MercadoPago (DP-185)

Una solicitud es de MercadoPago si su `method` es `Mercadopago` comparado sin mayúsculas (C10), **o** si su `requestId` empieza con `mp-` (contexto, 3.3). Cualquiera de las dos alcanza. No se ve ni se cuenta (DP-38).

- **Por qué las dos:** en Tabbie las de checkout traen las dos señales; en la réplica el `id` lo genera ella, así que solo `method` puede venir distinto de `POS` o `Cash`. Con una sola señal, una solicitud que traiga la otra se colaría en el indicador, que es lo que prohíbe la DoD de TK-14.
- **Cómo se prueba:** con MockWebServer, en T06 y en el evento: `method` `Mercadopago`, `MERCADOPAGO` y `mercadopago` con un id común; `requestId` `mp-12-34-1700000000` con `method` `POS`; y los dos lados: `method` `POS` con id `mpx-1` y con id `1-mp-` sí se ven. El simulador no las crea (DP-38), así que el dispositivo no las prueba.
- **Alternativa descartada:** filtrar en `LectorDeSolicitudes` y no guardarlas. TK-15 puede eliminarlas y HU-13 las muestra: el filtro va en lo que se ve, no en lo que se lee.

### D2 · El comensal (DP-186)

- **Identificado:** el `userId`, como texto (`"12"` o `12`), es un entero en base 10 mayor que cero, sin espacios ni signo `+` (`toLongOrNull() > 0`). Si no (`"guest"`, `"0"`, `"-1"`, `"1.5"`, `" 12"`, `""` o ausente), es "Comensal sin identificar", aunque traiga `userName` (C11, DP-161).
- **El nombre:** `LectorDeSolicitudes` lee `userName` (texto, opcional) en el campo nuevo `nombre` de `SolicitudDeCobro`. Una solicitud sin `userName` no es ilegible.
- **Identificado sin nombre** (`userId` válido y `userName` ausente, en blanco o con `@`, que puede ser un email: decisión del humano tras la revisión adversarial): hueco de la guía. Propuesta: "Comensal sin nombre", con el mismo aspecto que un nombre, como texto nuevo de la guía (6.3). Ni ESC-5 ni el panel actual lo producen, pero el contrato no lo impide.
- **Dato sensible (DP-84, PA-6):** `SolicitudDeCobro.toString()` no incluye el nombre, así un `anotar(…, "solicitud" to it)` o un mensaje de excepción no lo filtra. Las líneas del registro siguen con `solicitud`, `mesa` y `sesion` y nada más.

### D3 · Monto, propina y medio de pago (DP-187)

- **El monto** grande es `noTipAmount` (lo que sube en la mesa, DS-31); si no viene, `amount`. ESC-5 manda `amount` = monto + propina y `noTipAmount` = monto.
- **"Propina $ X"** solo si `noTipAmount` viene y `amount − noTipAmount` > 0. Bordes: 0,00 no la muestra; 0,01 sí.
- **El medio de pago:** `Cash` → "Efectivo", `POS` → "POS", comparados sin mayúsculas (C10). Otro valor, tal cual: no es sensible y no se inventa un nombre.
- **El formato** (guía, 6.1): un solo formateador en `comun/ui/` (`formatearMonto`), `$` + U+00A0 + miles con punto + coma decimal + siempre dos decimales, redondeo `HALF_UP`. Bordes: 0 → `$ 0,00`; 999,99 → `$ 999,99`; 1000 → `$ 1.000,00`; 1234567,5 → `$ 1.234.567,50`.

### D4 · Qué se ve y qué cuenta el indicador (DP-188)

- **Lo que se ve:** una tarjeta por mesa de `EstadoSalon.ConMesas`, por número; en cada una, las solicitudes de T06 cuyo `tableSessionId` es el `sesionDeMesaId` de esa mesa, sin las de MercadoPago, en el orden de Cobros (lo que ya estaba conserva su lugar y lo nuevo va al final, DP-110).
- **El indicador cuenta lo que se ve:** la suma de las solicitudes de esas tarjetas. Una solicitud de una sesión que todavía no está en Salón (el evento llega antes que la T05 de la mesa nueva) no se cuenta hasta que su mesa aparece, y una de una mesa que se cerró deja de contarse cuando la mesa sale de T05, sin esperar a T06. Sin datos de Salón o de T06, 0.
- **Una sola función** en `cobros/` (`lo que se ve en "Pagos"`) arma las tarjetas, y el indicador es su conteo: la pantalla y la insignia no pueden contar distinto.
- **El orden, un hueco del contrato:** T06 llega sin orden y sin fecha, así que "de la más antigua a la más nueva" (HU-06.c2) no se puede garantizar en la primera carga; la app conserva el orden de llegada (decisión del humano tras la revisión adversarial).
- **Por qué por sesión y no por número de mesa:** una solicitud de una sesión anterior de la misma mesa no es de los comensales que están sentados.

### D5 · Los estados de "Pagos" (DP-189)

| Salón | T06 | Estado |
|---|---|---|
| `Cargando` | cualquiera | Carga |
| `Error` | cualquiera | Error |
| `SinMesas` | cualquiera | Vacío |
| `ConMesas` | sin respuesta todavía, o la última falló por un corte | Carga |
| `ConMesas` | falló sin datos, sin ser un corte (HTTP, cuerpo ilegible) | Error |
| `ConMesas` | con datos | Con datos |

- **El error de T06:** `EstadoDeCobros` suma `errorSinDatos: Boolean`, verdadero cuando una T06 falla, no por un corte ni por falta de sesión, y todavía no hay solicitudes; vuelve a falso con la primera T06 que responde o con un corte (la tabla: "la última falló por un corte" da carga). Con datos, una T06 que falla no cambia nada (guía, 4.11).
- **"Volver a cargar"** llama a `RepositorioDeSalon.volverACargar()` (que solo actúa con el Salón en error) y a `RepositorioDeCobros.volverACargar()`, nuevo: si `errorSinDatos`, lo pasa a falso (la pantalla vuelve a Carga) y adelanta la T06. Es una consulta que pide el mozo, no un reintento (guía, 4.3).
- **Sin conexión:** no es un estado de "Pagos": el aviso lo dibuja la navegación (DP-121).

### D6 · "Confirmar pago", "Eliminar" y la solicitud sin comensal hasta TK-15 (DP-190)

- **Los dos botones** se ven como en P-04, disponibles, y tocarlos no hace nada: la pantalla recibe `alConfirmar(requestId)` y `alEliminar(requestId)`, y `PagosConectada` les pasa una acción vacía hasta TK-15. No se dibujan deshabilitados porque la guía usa el deshabilitado solo cuando la acción no corresponde, con el porqué al lado (4.1), y HU-06.c2 pide los botones.
- **La solicitud sin comensal se dibuja entera en TK-14,** como P-05: `person_off`, "Comensal sin identificar", la explicación del lote 1 (DS-26) y "Confirmar pago" deshabilitado. P-05 está en el campo "Diseño" de TK-14, y lo que decide la variante es la regla de HU-06.h7, que es de TK-14. **Es de TK-15** la regla de RF-25 como comportamiento: que no se mande T12 sin comensal y su scenario HU-07.h5.
- **Alternativa descartada:** dejar la explicación para TK-15. La captura de P-05 no coincidiría con su imagen, y TK-15 tendría que rehacer la tarjeta.

### D7 · La tarjeta de "Pagos", sin "N comensales" (DP-191)

- **La tarjeta:** `TarjetaDeMesa` con "Mesa N" y, en el cuerpo, los ítems separados 8 dp, o "Sin solicitudes de cobro" (guía, 4.11 y 5.4). Se arma en `TarjetaDePagos`, en `cobros/`, como `TarjetaDeOrdenes` en "Órdenes".
- **"N comensales"** no va: Salón no lee los comensales de T05 (DP-140), cambiar Salón es tocar `salon/`, y la cabecera de comensales es de TK-10. La diferencia con P-04 y P-05 queda declarada en las capturas.
- **El pie** (lo pagado, lo pendiente y "Cerrar mesa") no va: TK-16.

### D8 · Componentes nuevos

| Componente | Archivo | Qué es |
|---|---|---|
| `TarjetaDeSolicitud` | `comun/ui/componentes/TarjetaDeSolicitud.kt` | La tarjeta de la sección 5.5: Gris 100, radio 12, relleno 12 dp; fila 1 el comensal y "Eliminar" (destructivo de texto con papelera); fila 2 el monto en `monto` y la etiqueta del medio; fila 3 la propina; fila 4 "Confirmar pago". Variantes: con comensal y sin comensal identificado (icono `info`, explicación de DS-26, "Confirmar pago" deshabilitado). Recibe textos ya formateados: no sabe de solicitudes. |
| `Insignia` | `comun/ui/componentes/Insignia.kt` | El círculo de la sección 4.6: Rojo 600, 20 dp como mínimo, número en blanco en `insignia`; "99+" desde 100; con 0 no se dibuja. |
| `ItemDeBarraLateral` | `BarraLateral.kt`, parámetro nuevo | `insignia: Int = 0` y `descripcionDeInsignia: String? = null`, arriba a la derecha del icono. Con el valor por defecto, las capturas de TK-09 no cambian. |
| `formatearMonto` | `comun/ui/Montos.kt` | El formateador único de la sección 6.1 (D3). |
| `Boton` | `Boton.kt`, parámetro nuevo | `fondoBase: Color = Colores.superficie`, el fondo del destructivo de texto, que no tiene uno propio: el de la superficie donde va. `TarjetaDeSolicitud` le pasa `superficieAgrupada`. Con el valor por defecto, las capturas existentes no cambian. Lo aprobó el humano al ver las capturas (2026-12-13). |

Iconos nuevos: `ic_person_off.xml` e `ic_info.xml`, de Material Symbols (Apache 2.0), como los de TK-09.

### D9 · La pantalla, sus ViewModels y la navegación

- **`cobros/PantallaPagos.kt`:** `PagosConectada(viewModel)` y `PantallaPagos(estado, alVolverACargar, alConfirmar, alEliminar)`, sin estado, con un `when` exhaustivo sobre `EstadoPagos` (`Cargando`, `Error`, `SinMesas`, `ConMesas(mesas)`), la grilla de columnas de 264 dp como mínimo (guía, 1.2) y los `testTag` del contrato (D11).
- **`cobros/PagosViewModel.kt`:** combina `RepositorioDeSalon.estado` y `RepositorioDeCobros.estado` con la función de D4. Solo lee (DP-109).
- **`IndicadorDePagosViewModel`** (en `cobros/PagosViewModel.kt`, junto al de la pantalla): el conteo de D4, para la navegación. Va aparte de `NavegacionViewModel`, así su constructor y su test (TK-09) no cambian.
- **`NavegacionPrincipal`:** suma `solicitudesEnPagos: Int = 0`, que va a la insignia de "Pagos" en cualquier sección; `NavegacionConectada` recibe `pagos: @Composable () -> Unit = { PagosConectada() }` y lee el indicador. `PagosProvisoria`, su `@Preview`, su referencia y sus textos se van.

### D10 · El vencimiento corto de HU-06.h4 (DP-192)

- **El problema:** el vencimiento corto está en el perfil de pruebas (infraestructura, 2.1), que apaga Firebase (DP-43), y sin Firebase la app no inicia sesión.
- **La propuesta:** el script recrea solo la réplica con la variable del shell por encima de `local.env`, sin tocar el archivo: `REDIS_EXPIRATION_TIME=60 docker compose --env-file replica/entornos/local.env up -d --no-deps --wait replica` (el valor sale de `VENCIMIENTO_S`, 60 por defecto). En la interpolación de Compose, el entorno del shell gana a `--env-file`. Al terminar, la vuelve a recrear sin la variable. La base, Redis y la sesión de la app (el JWT sigue firmado con el mismo secreto) no cambian; la conexión de eventos se reabre sola (DP-119).
- **Cómo se comprueba que tomó el valor** sin leer el entorno (prohibido `docker compose config` e `inspect`): la prueba misma, porque con 3600 s la solicitud no vencería en el tope del método.
- **La medida:** la solicitud se crea en t₀, vence en t₀ + 60 s y tiene que dejar de verse antes de t₀ + 60 s + 30 s. Con T06 cada 15 s, el peor caso es unos 15 s después del vencimiento.
- **Por qué 60 s y no 20 s** (decisión del humano, 2026-12-13): `PagosDispositivoTest` lee la solicitud y su vencimiento antes de instalar la app e iniciar sesión, y eso tarda más de 20 s; con 20 s la solicitud vencería antes de que la prueba la mire.

### D11 · El contrato de la pieza

- **Paquetes y clases:** `com.tabbie.waiter.cobros`: `SolicitudDeCobro` (+ `nombre: String?`), `EstadoDeCobros` (+ `errorSinDatos`), `RepositorioDeCobros.volverACargar()`, `SolicitudDeCobro.esDeMercadoPago()`, `SolicitudDeCobro.comensal()` (`Comensal.Identificado(nombre: String?)` / `Comensal.SinIdentificar`), `montoAMostrar()`, `propina()`, `medioDePago()` (`MedioDePago.Efectivo`, `Pos`, `Otro(texto)`), `EstadoPagos`, `MesaDePagos(numero, sesionDeMesaId, solicitudes: List<SolicitudDeCobro>)`, `estadoPagos(salon, cobros): EstadoPagos`, `EstadoPagos.cantidadDeSolicitudes`, `PagosViewModel`, `IndicadorDePagosViewModel`, `PantallaPagos`, `PagosConectada`, `TarjetaDePagos`. `com.tabbie.waiter.comun.ui`: `formatearMonto(BigDecimal): String`. `com.tabbie.waiter.comun.ui.componentes`: `TarjetaDeSolicitud`, `Insignia`.
- **`testTag`:** `pantalla-pagos`, `grilla-pagos`, `pagos-mesa-N`, `solicitud-<requestId>`, `confirmar-<requestId>`, `eliminar-<requestId>`, `sin-solicitudes`, `insignia` (dentro de `item-pagos`), y los de la navegación que ya existen (`item-pagos`, `aviso-sin-conexion`).
- **Textos** (`strings_pagos.xml`): los de la guía, 6.3 ("Pagos"), más el plural de la descripción de la insignia y, si se aprueba, "Comensal sin nombre".

### D12 · Las pruebas de "Pagos" en el dispositivo (DP-193)

- **`PagosDispositivoTest`** (paquete `com.tabbie.waiter.pagos` en `androidTest/`, excluido de "todas las pruebas" como `ordenes`), corrido por `android/scripts/pagos-en-dispositivo.sh` con el mismo protocolo que DP-149: recrea la base con `local.env` antes de cada método, borra los datos de la app, prepara con el simulador y se avisa con la prueba por archivos en `/data/local/tmp/tabbie-pagos.*`.
- **Los pasos:** `c1-c2-h6` (ESC-1 en las mesas 1 y 2, ESC-5 en la 1 por $ 1.500 + $ 150 por POS, y un cobro de otra tablet de $ 500 en la 1); `h7` (ESC-6 en la mesa 3); `h1` (5 repeticiones); `h3`; `h4-cobro`; `h4-cierre`; `h4-vencimiento` (D10); `h5` (modo avión, DP-145); `vacio` (P-03); `carga` (P-01).
- **HU-06.h1, los 2 s:** con el método de DP-113. Antes y después de cada repetición se comparan los relojes del emulador, de la máquina y del contenedor; la hora de la petición sale del registro del simulador; la prueba anota con la etiqueta `TabbiePrueba` la hora del dispositivo en que el ítem aparece en el árbol de la pantalla (consultado cada 50 ms, que cuenta en contra). La demora corregida más el margen tiene que dar ≤ 2000 ms en las 5; ninguna se descarta. Se espera a la corrección del reloj de Docker Desktop antes de cada repetición.
- **HU-06.h3, las dos pantallas:** la tablet A es el simulador (`eliminar-otra-tablet`, segundo mozo) mientras "Eliminar" no exista en la app. La evidencia son las capturas de la tablet B antes (con la solicitud y la insignia en N) y después (sin ella y con N − 1), y la línea del simulador con `mozo` y `requestId`.
- **HU-06.h5:** el corte es "sin red" (modo avión); "sin respuesta" (`docker pause`) no sirve, porque la réplica en pausa tampoco recibe la solicitud del simulador. La vuelta se cuenta desde que `nc` a la réplica vuelve a responder (DP-145), y el tope es 5 s.
- **P-01 en el dispositivo:** con Redis en pausa (`docker pause` del contenedor de Redis) antes de entrar a "Pagos" con la sesión recién iniciada, T06 no responde y T05 sí: "Pagos" queda en carga sin el aviso. Si al probarlo la réplica también deja de responder T05, P-01 queda solo como `@Preview`, como O-01 en DP-148.
- **Las esperas:** 30 s en h3 y h4, 5 s en h5; con el reloj del dispositivo.
- **Evidencia** en `docs/evidencias/tk-14/`: la salida de cada método, los tiempos, las capturas y el registro de diagnóstico, con el filtro de emails y JWT del script de TK-09. Nunca Logcat entero (DP-96).

### D13 · Capturas (DP-194)

- **`@Preview`** de cada estado a 960 × 600 dp y, con el sufijo `Referencia`, a 1280 × 800 dp (DP-148): `PagosCarga`, `PagosError`, `PagosVacio`, `PagosConDatos` (P-04, con las mesas 1 a 6 del salón de ejemplo y la insignia en 3), `PagosSinComensal` (P-05, insignia en 4), `PagosSinConexion` (P-12), y los de los componentes nuevos (`TarjetaDeSolicitudConComensal`, `…ConPropina`, `…SinComensal`, `InsigniaUna`, `InsigniaNoventaYNueve`, `InsigniaCien`, `BarraLateralPagosConInsignia`).
- **En el emulador,** a 1280×800 y a 1920×1200 (con `wm size` y `wm density`, como DP-148), sacadas mientras la prueba espera algo en pantalla: P-01, P-03, P-04, P-05, P-12 y las dos de HU-06.h3. **P-02 solo como `@Preview`:** un error que no sea un corte no se provoca sin tocar la réplica (como O-02, DP-148).
- Van en `docs/evidencias/tk-14/capturas/`, al lado de su maqueta, con las diferencias declaradas: sin "N comensales" (D7) y sin el pie (TK-16).

## Risks / Trade-offs

- **[Choque con TK-11 o TK-12 en `NavegacionPrincipal.kt`]** → El cambio ahí es chico y aditivo (un parámetro con valor por defecto y el contenido de "Pagos"). Si otra sesión lo toca, se resuelve al traer `final-project-mc`.
- **[Botones que no hacen nada hasta TK-15]** → No sale a producción entre TK-14 y TK-15; la alternativa (deshabilitados sin porqué) contradice la guía.
- **[El shell gana a `--env-file`]** → Si la réplica no toma el valor corto, el método `h4-vencimiento` falla por su tope y no da un verde falso.
- **[HU-06.h1 con los relojes]** → El reloj de Docker Desktop se corrige de golpe; el script espera la corrección antes de cada repetición (DP-113), y una repetición que no cumple hace fallar la tanda.
- **[Una solicitud que llega antes que su mesa]** → No se cuenta hasta que la mesa aparece en T05, a lo sumo 1 s después (sondeo): el indicador puede ir 1 s detrás del evento, dentro de los 2 s de HU-06.h1.
