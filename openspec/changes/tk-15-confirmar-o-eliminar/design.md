## Context

- **Lo que ya hay:** `ReglasDeAcciones` (`comun/acciones/`, DP-165 a DP-171) bloquea por `ClaveDeAccion(accion, objetivo)`, hace la revisión previa que le da la `Accion`, manda con `ClienteDeAcciones.ejecutar(clave.accion, …)` y deja el aviso en la tarjeta (por clave) o al pie (uno solo, global, 6 s). `RepositorioDeCobros` consulta T06, aplica eventos y expone `actualizarSolicitudes()` para la actualización de las acciones (DP-153), que devuelve **el estado**, no la respuesta de T06. "Pagos" (TK-14) dibuja `TarjetaDeSolicitud` con "Confirmar pago" y "Eliminar" sin acción (DP-190). `DialogoDeConfirmacion` y `ParDeDialogo` existen en `comun/ui/componentes/` (guía 4.8). `EsperaArmable` (DP-172) frena la primera acción entre su revisión previa y su primer envío.
- **La réplica (TK-13):** T12 cobra aunque la solicitud no exista (DP-157) y la borra sin evento (C9); con `userId` no numérico escribe lo pagado y responde 400 (C11, DP-156); rechaza con 400 sin escribir un `noTipAmount` mayor que el total (DP-138). T13 responde 404 si no borró nada (DP-159).
- **Restricciones de la ola:** TK-10 cambia `salon/` (lo pagado y los comensales) y TK-11 `sesion/` y `MainActivity`; no se tocan. `ClienteDeAcciones` no cambia. Componentes nuevos en su archivo, con tests en archivo nuevo; textos en `strings_pagos.xml`. El emulador y la réplica del 3000 se comparten: el dispositivo va después del merge de TK-10, con turno.

## Goals / Non-Goals

**Goals:**

- Que una solicitud no se cobre dos veces por la app: ni por dos acciones sobre la misma solicitud, ni por una revisión previa que decide con un estado viejo, ni por un reintento.
- Que cada resultado se diga con lo que encontró la actualización, con los textos de la guía.
- HU-07.h2 probado en el emulador con el simulador como la tablet A, de forma que la prueba falle si se quita la revisión previa.

**Non-Goals:**

- Cerrar el margen de RA-5 entre la T06 de la revisión y el T12: la app lo acota, no lo cierra (0007).
- El pie de la tarjeta de "Pagos" (TK-16).

## Decisions

### D1 · Un solo bloqueo por solicitud (DP-205)

Confirmar y eliminar usan la misma clave, `ClaveDeAccion("solicitud-de-cobro", <requestId>)`, así una no sale mientras la otra está en curso (DP-157, DP-167). El nombre de cada acción para el registro y para `ClienteDeAcciones` (`confirmar-pago`, `eliminar-solicitud`) pasa a ser una propiedad propia de `Accion`, `nombre`, que por defecto es `clave.accion`: "Mandar a cocina" no cambia. `ReglasDeAcciones` llama a `ejecutar(accion.nombre, …)` y expone, junto con `estados`, qué acción tiene tomada cada clave (`nombresEnCurso`), para que la tarjeta sepa si dibujar "Eliminando…" o "Confirmar pago" en curso.

- **Alternativa descartada:** dos claves (`confirmar-pago` y `eliminar-solicitud`) con un chequeo cruzado en el ViewModel. El bloqueo quedaría fuera de `ReglasDeAcciones`, y una acción lanzada desde otro lugar (o con el ViewModel recreado) lo saltearía.
- **Alternativa descartada:** cambiar `EstadoDeAccion.EnCurso` a una clase con el nombre: rompe "Mandar a cocina" y sus tests congelados.
- **El ticket** decía "la clave `confirmar-pago`": queda como nombre de la acción en el registro, y el bloqueo es por solicitud. Se corrige el texto del ticket.

### D2 · La revisión previa de confirmar (DP-206)

- **Una T06 propia,** que sale después del toque, con `RepositorioDeCobros.revisarSolicitudes()`: devuelve **lo que trajo esa T06** (o su falla), además de aplicarla al estado con las reglas de siempre (eventos, orden de salida). La revisión no decide con el estado: si un evento de otra solicitud llega mientras la T06 está en curso, `consultarSolicitudes` descarta la respuesta y devuelve el estado anterior, que todavía tiene la solicitud, y la app cobraría dos veces.
- **El evento que quita esa misma solicitud** (`in-person-payment-request-deleted`, por ejemplo la otra tablet que la eliminó después de registrarla como cobro manual) frena la acción aunque la T06 la traiga: la T06 se armó antes del borrado, y la réplica cobra aunque la solicitud no exista (DP-157). `RepositorioDeCobros` anota los ids quitados por evento mientras la T06 de la revisión está en curso, y `revisarSolicitudes()` los saca de lo que trajo esa T06. Los eventos que agregan o quitan otra solicitud no cambian la decisión (revisión adversarial del PR #36, hallazgo 2).
- **Lo que compara** con lo que mostró el diálogo: el `requestId`, el `userId`, `amount`, `noTipAmount`, `method` y el `tableSessionId` (como "lo que el mozo veía" de DP-168).
  - no está → `NoActuar`, aviso al pie de P-11; registro `motivo=ya-no-esta`;
  - está distinta → `NoActuar`, aviso de error en la solicitud, que sigue en pantalla: "La solicitud cambió desde que la abriste, y no se confirmó ningún pago. Revísala y vuelve a intentar." (texto nuevo); registro `motivo=cambio`;
  - la T06 falla (sin conexión o error) → `NoActuar`, aviso de error en la solicitud: "No se pudo revisar la solicitud, y no se confirmó ningún pago. Puedes volver a intentar." (texto nuevo); registro `motivo=revision-fallida`;
  - los dos textos nuevos entran en la guía (6.3) como DP-210.
  - sin sesión → `NoActuar` sin aviso.
- **T12 sale con los datos del diálogo,** que son iguales a los de T06 porque la comparación pasó.
- **Eliminar no tiene revisión previa:** T13 no cobra, y un 404 ya dice que no estaba (D6).

### D3 · El cuerpo de T12 (DP-207)

`CuerpoDeConfirmacion` en `cobros/CuerpoDeConfirmacion.kt` (no en `ModelosDeRed.kt`, que es de TK-10): `paymentRequestId` (texto), `userId` (número: el `userId` de la solicitud ya pasó DP-186, así que es un entero positivo), `amount` y `noTipAmount` (números JSON escritos desde el `BigDecimal` con `JsonUnquotedLiteral(toPlainString())`, sin pasar por `Double`), `method` (texto) y `prepaid` (`false`). Sin `order`, `orderIds`, `lineItemIds` ni `sessionId` (DP-158). Sin `noTipAmount` en la solicitud, el campo no va (la réplica usa `amount`). En `ApiTabbie`:

```kotlin
@POST("table-sessions/{id}/pay")
suspend fun confirmarPago(@Path("id") sesionDeMesaId: Int, @Body cuerpo: CuerpoDeConfirmacion)
@DELETE("payments/in-person-requests/{requestId}")
suspend fun eliminarSolicitud(@Path("requestId") requestId: String)
```

Las dos devuelven `Unit`: la respuesta no se lee (la sesión de T12 trae campos que la app no declara; O4).

### D4 · Sin comensal, en la acción (DP-208)

`ConfirmarPago.revisar()` mira primero `comensal()` (DP-186): si no está identificado, `NoActuar` sin aviso (la explicación de DS-26 ya está en el ítem) y sin ninguna petición, ni la T06. El ViewModel tampoco abre el diálogo. La regla está en la acción, no solo en el botón deshabilitado (HU-07.h5).

### D5 · El diálogo (DP-209)

- **Vive en `AccionesDePagosViewModel`** (`cobros/`), como la solicitud y el número de mesa **al tocar**. No se cierra si la solicitud desaparece de la pantalla (evento o T06): decide la revisión previa. Así HU-07.h2 se prueba sin carreras con la consulta periódica.
- **Mientras la acción está `EnCurso`** con `confirmar-pago`, el diálogo muestra "Confirmando…" y no se cierra (guía 4.8). Cuando pasa a `Actualizando` o termina, se cierra: si falló, la tarjeta sigue con "Actualizando…" (P-08b).
- **La propina sin propina:** el par "Propina" muestra `$ 0,00` y "Total con propina" el `amount` (HU-07.c1 pide la propina; la guía no dice qué mostrar sin ella).
- **`DialogoConfirmarPago`** en `cobros/DialogoConfirmarPago.kt`, armado con `DialogoDeConfirmacion` y `ParDeDialogo`.

### D6 · El resultado (DP-211)

Con lo que encontró la actualización (como DP-169), por la solicitud de la acción. "Lo que encontró" es lo que trajo la T06 de la actualización, aunque un evento de otra solicitud haga que no se aplique al estado: con el estado, un T12 sin respuesta que se registró se diría "sigue pendiente" (revisión adversarial del PR #36, hallazgo 1). `actualizarSolicitudes()` devuelve lo que trajo, como `revisarSolicitudes()`, y lo que lee de esa respuesta es solo de las acciones de `cobros/`:

| Acción | Envío | Después de actualizar | Aviso |
|---|---|---|---|
| Confirmar | Hecha | (cualquiera) | Al pie: "Pago de %s confirmado en la mesa %d." |
| Confirmar | No hecha | No está | Al pie: "La solicitud de %s en la mesa %d ya no está. Revisa lo pagado de la mesa." (P-10b) |
| Confirmar | No hecha | Sigue | En la solicitud: "No se pudo confirmar el pago, y la solicitud sigue pendiente. Puedes volver a intentar." (P-10) |
| Confirmar | No hecha | La actualización falló | En la solicitud: "No se pudo confirmar el pago, y no se pudo revisar si se registró. Revisa lo pagado de la mesa antes de volver a intentar." (texto nuevo) |
| Eliminar | Hecha | (cualquiera) | Al pie: "Solicitud de %s eliminada en la mesa %d." / "Solicitud sin comensal eliminada en la mesa %d." |
| Eliminar | No hecha (404 incluido) | No está | Al pie: el de P-10b |
| Eliminar | No hecha | Sigue o la actualización falló | En la solicitud: "No se pudo eliminar la solicitud, y sigue en la mesa. Puedes volver a intentar." |

- **Confirmar hecha siempre es éxito:** decir que falló invitaría a cobrar otra vez (M-2).
- **Confirmar sin respuesta y sin actualización** no dice "sigue pendiente": no se sabe si se cobró.
- **Eliminar con la actualización fallida** reusa su texto: repetir un `DELETE` no cobra.
- **Sin comensal** en los avisos al pie: la variante "sin comensal" de la guía; con comensal sin nombre, "Comensal sin nombre".
- **`trasLosEnvios`:** si el envío no salió `Hecha`, `Actualizando` sin aviso (el aviso final es el del desenlace); si salió, `SigueEnCurso`.

### D7 · Los estados de la tarjeta de solicitud (DP-212, parte 1)

`TarjetaDeSolicitud` suma parámetros con valores por defecto que no cambian lo que ya dibuja (las referencias de TK-14 no cambian): `confirmarEnCurso: String?`, `eliminarEnCurso: String?`, `confirmarHabilitado`, `eliminarHabilitado` y `aviso: (@Composable () -> Unit)?`, arriba de "Confirmar pago" (guía 5.5). "Pagos" los arma así:

| Clave de la solicitud | "Confirmar pago" | "Eliminar" |
|---|---|---|
| Libre | habilitado (si hay comensal) | habilitado |
| `confirmar-pago`, `EnCurso` | en curso, "Confirmando…" (guía 4.1: el gerundio) | deshabilitado |
| `confirmar-pago`, `Actualizando` | "Actualizando…" | deshabilitado |
| `eliminar-solicitud`, `EnCurso` | deshabilitado | "Eliminando…" |
| `eliminar-solicitud`, `Actualizando` | deshabilitado | "Actualizando…" |

### D8 · El reacomodo de DS-30 (DP-212, parte 2)

La grilla anima la salida de una solicitud o una mesa en `--transicion` (200 ms) y no acepta toques durante ese tiempo ni durante `--pausa-toques` (300 ms) después: 500 ms desde que se ve una solicitud o una mesa menos. Lo maneja `PantallaPagos` con una capa que consume los toques mientras dura la pausa, reiniciada si sale otra. Bordes: un toque a los 499 ms no llega; a los 500 ms, sí. Una solicitud que **llega** no pausa (no corre lo de arriba).

### D9 · El aviso al pie en "Pagos"

`PantallaPagos` dibuja `AvisoAlPie` con `ReglasDeAcciones.avisoAlPie`, como "Órdenes": la grilla se achica por arriba (DS-29). El aviso es uno solo para la app; si el mozo pasa a "Órdenes" en esos 6 s, lo ve ahí, y nombra la mesa.

### D10 · `confirmar-otra-tablet` (DP-213)

En `simulator/src/escenarios.ts`, como `eliminar-otra-tablet` (DP-162), con el segundo mozo (DP-132): lee T06, elige la solicitud sin adivinar, no confirma una sin comensal, y manda T12 con el mismo cuerpo que la app (D3) a la sesión de la solicitud. Sigue el ciclo de `replica-feature` dentro de este ticket: el test lo escribe `test-writer` en `simulator/test/confirmar-otra-tablet.test.ts` (corre al final de la suite, después de `pagos.test.ts`, en la mesa 8 libre de DP-164), se ve fallar, se congela y lo implementa `implementer`.

### D11 · Las pruebas en el dispositivo y las capturas (DP-214)

- **`ConfirmarOEliminarDispositivoTest`** (paquete `com.tabbie.waiter.pagos` de `androidTest/`, excluido de "todas las pruebas"), con `scripts/confirmar-en-dispositivo.sh` y el protocolo de DP-149 y DP-193 (`down -v` con `local.env` por método, archivos `tabbie-confirmar.*` en `/data/local/tmp/`, `pm clear`):
  - `c1-h4`: ESC-5 en la mesa 1; el diálogo (c1) y "Volver" (h4), con lo pagado igual;
  - `c2`: ESC-5 en la mesa 1; confirmar, la solicitud sale, lo pagado sube en `noTipAmount` (en el estado del Salón por el `@EntryPoint` de DP-143 y en la tarjeta de "Órdenes") y el aviso;
  - `c3`: ESC-5 y ESC-6 en la mesa 2; eliminar las dos, el indicador baja de a uno, los dos avisos;
  - `h5`: ESC-6 en la mesa 3; "Confirmar pago" deshabilitado, la explicación, lo pagado igual;
  - `h2`: ESC-1 y ESC-2 en la mesa 1 con un total de al menos el doble del monto, ESC-5; la prueba abre el diálogo, la máquina corre `confirmar-otra-tablet --mesa 1`, la prueba confirma; P-11, ningún `/pay` de la app en el registro y lo pagado sube una sola vez. Con el total del doble, un segundo T12 no lo rechaza el tope (DP-138): sin la revisión previa, lo pagado sube dos veces y la prueba falla.
  - `h1-rechazo`: ESC-5 con `noTipAmount` mayor que el total; T12 responde 400 sin escribir (DP-138) y la solicitud sigue: P-10 en el emulador.
- **Una sola petición por acción:** cada método cuenta en el registro de diagnóstico las líneas `accion enviada` de su acción.
- **Capturas:** un `@Preview` por estado de P-05 a P-11 (P-05, P-06, P-06b, P-07, P-08, P-08b, P-09, P-10, P-10b, P-11) a 960 × 600 dp y con `Referencia` a 1280 × 800 dp (DP-148, DP-194). En el emulador, a 1280×800 y a 1920×1200: P-05, P-06 y P-08 (frenadas con `EsperaArmable`), P-06b, P-07, P-09, P-10, P-11 y las dos pantallas de HU-07.h2 (el diálogo abierto antes de que confirme la tablet A, y P-11 después). P-08b y P-10b, solo como `@Preview`: un T12 sin respuesta que se registra no se provoca sin tocar la réplica.
- **Las diferencias declaradas:** P-09 y P-10b muestran el pie de la tarjeta, que es de TK-16.

## Risks / Trade-offs

- [RA-5: la tablet A confirma entre la T06 de la revisión y el T12 de la B] → La app lo acota a ese margen (D2) y no lo cierra; queda en el riesgo aceptado (0007).
- [Un T12 sin respuesta que sí se registró, con la actualización también fallida] → El aviso no dice "sigue pendiente" sino que revise lo pagado (D6).
- [El aviso al pie es único para la app] → Uno nuevo de "Órdenes" reemplaza al de "Pagos" (guía 4.10); los dos nombran la mesa.
- [El dispositivo depende de TK-10] → Primer tiempo: código y pruebas locales; segundo tiempo, después del rebase sobre TK-10 mergeado y con turno del emulador.
- [Tests de TK-14 que comparan textos o botones exactos de `TarjetaDeSolicitud` o de "Pagos"] → Los parámetros nuevos tienen valores por defecto; si alguno se rompe igual, va como disputa prevista.

## Migration Plan

Sin migraciones ni datos: la app empieza a usar T12 y T13, que ya existen. Se deshace revirtiendo el PR.
