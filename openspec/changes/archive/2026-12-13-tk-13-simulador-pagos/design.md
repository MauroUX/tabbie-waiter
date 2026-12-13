## Context

La réplica de TK-01, TK-03 y TK-08 tiene T01, T05 a T09, T11, T14, `/sse/waiters` con T16 y T17, y los endpoints del comensal. El simulador tiene ESC-1, ESC-2, ESC-4, ESC-5, ESC-7 y el cobro de otra tablet, con el segundo mozo (DP-132). Este cambio suma los dos endpoints que el reparto de DP-53 le da a TK-13 (T12 y T13, con su evento) y los escenarios que piden "Pagos".

**Fuentes:**
- el contexto: C8 a C13, las filas T12 y T13, la sección 3.3 (Redis y los valores de `method`), la sección 4 ("Pago del pedido" y "Ciclo de una solicitud"), la sección 5 y O2;
- `seguridad.md`: RA-2, RA-5 y SEG-c2; 0007;
- `modelo-de-datos.md`: secciones 2.4, 2.6 y 2.13, y la tabla de Redis;
- las decisiones DP-14, DP-15, DP-48 a DP-53, DP-72 a DP-86 y DP-125 a DP-139.

El código de Tabbie no se lee (0010).

**Lo que ya existe y se reusa:**
- de T11: la validación de montos en centavos, el tope de `decimal(10,2)`, el bloqueo pedidos → sesión (DP-139) y la respuesta `SesionSinRelaciones`;
- `saldarSiCorresponde` y `borrarSolicitudesDeSesion` (DP-128), y el registro del fallo de Redis después del commit (DP-139);
- `SseService.emitir` y el patrón de `EventoSolicitudDeCobro` para el OpenAPI de un evento;
- en el simulador: `enviar`, `iniciarSesionDelMozo`, el `Mozo` y las líneas del mozo del registro;
- en las pruebas: `apoyo/comensal.ts`, `apoyo/jwt.ts`, `apoyo/limpieza.ts`, `apoyo/eventos.ts` y `apoyo/evidencia.ts`.

## Goals / Non-Goals

**Goals:**
- T12, con O2 y C11 reproducidos a propósito, y T13 con `in-person-payment-request-deleted`.
- ESC-6, la eliminación y el cierre desde otra tablet en el simulador.
- SEG-c2, corriendo en la CI, con su evidencia y su control de datos sintéticos.

**Non-Goals:** los del "No-alcance" de `proposal.md`.

## Decisions

### D1. Huecos del contrato: propuestas DP-155 a DP-164

El contexto no fija estos puntos. Son la propuesta del humano, contrastada con el contexto, `seguridad.md` y el modelo de datos; **lo que corrige o completa esa propuesta va marcado con ⚠**. Al aprobarse, pasan a `docs/backlog/tickets/README.md`, en "Decisiones tomadas en TK-13".

- **DP-155 · T12 `POST /table-sessions/:id/pay`:**
  - **Guards:** J y `@Roles(admin, waiter, backoffice)` sin `RolesGuard` ni chequeo de restaurante: reproduce O2 (DP-50).
  - **Cuerpo:** acepta los diez campos de la fila T12. Usa `paymentRequestId` (texto no vacío), `userId`, `amount` y `noTipAmount` (como T11: `amount` > 0, `noTipAmount` entre 0 y `amount`, por defecto `amount`, 2 decimales como máximo), `method` (texto, guardado tal cual, sin validar el valor, contexto 3.3; si falta, `null`; si no es texto, 400) y `prepaid` (booleano; si falta, falso; si no es booleano, 400).
  - **Efecto:** en una transacción, con los pedidos y después la sesión bloqueados (DP-139): `amountPaid += noTipAmount`, `tips += amount − noTipAmount` y un `payment` con `amount`, `'UYU'`, `method`, `prepaid` y `userId`. Si queda saldada, `saldarSiCorresponde` marca los pedidos (DP-128).
  - ⚠ **`prepaid` decide si se borran las otras solicitudes:** la tabla de Redis del contexto dice que T12 borra las solicitudes de la sesión "si queda saldada y `prepaid` es falso". Con `prepaid` verdadero, solo se borra la confirmada. La propuesta decía "como T11", que siempre las borra.
  - **La solicitud confirmada:** después del commit, `DEL` de `in-person-request:restaurant-<restaurante de la mesa>:<paymentRequestId>`, sin evento (C9). El restaurante es el de la mesa de la sesión, como en DP-128.
  - **Respuesta:** **201** con `SesionSinRelaciones`, como T11.
  - ⚠ **Tope contra el total y rango de `decimal(10,2)`:** el contexto lo dice solo de T11 (C8: "rechaza montos que superan el total"); para T12 se propone lo mismo (DP-138), por analogía, para que un cuerpo malformado dé 400 y no 500. El tope es contra el total, no contra el saldo (0007, RA-5).
  - ⚠ **`userId` numérico inválido:** un `userId` con `Number(userId)` que no es `NaN` pero no es un entero positivo de un usuario existente (`0`, `-3`, `1.5`, `999999`) da **400 sin escribir nada**, validado antes de la transacción. El contexto no lo fija: la FK de `payment.userId` haría fallar el insert, y un 500 con los montos escritos no lo describe nadie.
  - **`userId` que no es número ni texto** (revisión adversarial del PR #31, hallazgo 4): `true`, un arreglo, un objeto o `null` dan **400 sin escribir nada**, antes de pasar por `Number()`. Sin esto, `true` daba `Number` = 1 y cobraba a nombre del primer mozo, `[7]` cobraba a nombre del usuario 7 y `{}` iba por C11. Un texto pasa por `Number()` como en el contexto: `""` da 0 (400 sin escribir), `"7"` da 7 y `"guest"` da `NaN` (C11).
  - **Rechazos:** 400 (id, cuerpo, montos, total, `userId` numérico inválido), 401 sin JWT, 404 sesión inexistente, 409 sesión cerrada. Ninguno escribe nada.
- **DP-156 · C11 a propósito:** si falta `userId` (`Number(undefined)` es `NaN`) o si es un texto con `Number(userId)` `NaN` (`"guest"`, `"abc"`), la transacción hace las validaciones de DP-155, escribe `amountPaid` y `tips`, **hace commit** y después responde **400**.
  - ⚠ **El `payment` no queda escrito** (pregunta de la propuesta): el contexto dice que responde 400 "con los montos ya escritos", y el `payment` necesita el `userId` que falló. Tampoco marca pedidos ni borra solicitudes (la confirmada sigue en T06): todo eso viene después de la validación que falla.
  - La prueba lo comprueba: `amountPaid` y `tips` suben, T07 no cambia, la solicitud sigue en T06 y los pedidos siguen sin pagar.
- **DP-157 · T12 con una solicitud que ya no está: cobra igual.** ⚠ No es un hueco abierto: `seguridad.md`, RA-5, y 0007 dicen que "confirmar no revisa que la solicitud siga existiendo", y la tabla de Redis solo describe un `DEL` de `paymentRequestId`. Rechazarla arreglaría la carrera que la app rodea (HU-07.h2). El `DEL` de una clave que no existe no es un error.
- **DP-158 · Lo que T12 no construye:**
  - `order`, `orderIds` y `lineItemIds` se aceptan sin validar y no se usan. **Recomendación: no vale la pena hacerlos.** La app no los manda (TK-15), ningún criterio los pide, y el contexto no fija cómo se calcula `quantityPaid` ni qué pedidos cubre cada uno: habría que inventarlo.
  - ⚠ **"Por usuario":** la sección 4 dice que T12 marca pedidos pagados "por `lineItemIds`, por `orderIds`, por usuario o por saldo total". La propuesta cubre solo el saldo total (DP-128). "Por usuario" tampoco tiene regla en el contexto (¿todos los pedidos del comensal? ¿si el monto los cubre?). Se propone no construirlo y anotarlo como diferencia conocida con Tabbie (DP-48). Efecto en la app: un pedido que en Tabbie quedaría `isPaid` por el pago de su comensal, en la réplica queda sin pagar hasta saldar la mesa. C6 no lo rodea (revisión adversarial del PR #31, hallazgo 5): la app decide si un pedido tiene algo cobrado por `isPaid` y `quantityPaid`, no por los pagos de T07, así que contra la réplica un pedido con un cobro parcial de su comensal se puede cancelar, y en Tabbie no. Los casos con un cobro parcial de HU-12.c2 y HU-12.h3 (ampliación) no se pueden probar contra la réplica hasta que se construya "por usuario".
  - `sessionId` del cuerpo no se usa: la sesión es la de la ruta.
- **DP-159 · T13 `DELETE /payments/in-person-requests/:requestId`:**
  - **Guards:** J + R, roles `admin`, `waiter` y `backoffice` (fila T13). Un usuario sin restaurante, **403**, como T06 (DP-81).
  - **Búsqueda:** solo en `in-person-request:restaurant-<restaurante del usuario>:<requestId>`, con un solo `DEL`, sin `SCAN`. Si `DEL` borró 0 claves, **404** y ningún evento: una solicitud de otro restaurante, inexistente, vencida o ya eliminada.
  - ⚠ **Una sola vez:** el `DEL` es la comprobación, así dos tablets que eliminan a la vez reciben 200 y 404 y el stream recibe un solo evento. Un `GET` y después un `DEL` emitiría dos.
  - **Respuesta (pregunta de la propuesta): 200, no 204,** con `{requestId, restaurantId}`, el mismo objeto que el `data` del evento (esquema `EventoSolicitudEliminada`). Así la respuesta se valida contra el OpenAPI y deja evidencia. El contexto no fija la respuesta: TK-15 trata cualquier 2xx como éxito y no lee el cuerpo.
  - **`requestId`:** cualquier texto de la ruta; no se valida su forma (las de MercadoPago son `mp-…`).
- **DP-160 · El evento `in-person-payment-request-deleted`:** `data` = `{"requestId": "<id>", "restaurantId": "<uuid>"}`, al restaurante de la solicitud, que es el del usuario. Es lo que lee la app (`android/…/comun/eventos/Eventos.kt`: `data.requestId`). T12, T11 y T14 no lo emiten (C9).
- **DP-161 · ESC-6, un escenario aparte:** `esc-6`, con las opciones de ESC-5 (`--monto`, `--propina`, `--metodo`, `--pedidos-cubiertos`, `--lineas-cubiertas`, `--invitado`, `--restaurante`). Hace lo mismo que ESC-5 (`/auth/guest`, `/join` y `POST /payments/in-person-request`), con `userId: "guest"` en la solicitud.
  - **Por qué aparte y no una opción de ESC-5:** `componentes.md` (sección 3) lo nombra como escenario propio, y los comandos de TK-14 a TK-16 lo llaman por su nombre. El código es el mismo que el de ESC-5, con un parámetro.
  - ⚠ **`userName`:** el contexto no dice qué nombre manda la app del comensal en ese caso. Se propone el mismo de ESC-5 (`Invitado <8 primeros del guestId>`): la app identifica la solicitud por `userId` (TK-14: "Comensal sin identificar" si `userId` no es un número mayor que cero), y con un nombre presente la prueba de TK-14 comprueba que no lo muestra.
- **DP-162 · Eliminar y cerrar desde otra tablet:** `eliminar-otra-tablet` y `cerrar-otra-tablet`, con el segundo mozo de `cobro-otra-tablet` (`JWT_OTRA_TABLET`, o Firebase y T01; DP-132).
  - **`eliminar-otra-tablet --mesa <n> [--solicitud <id>]`:** actúa sobre el restaurante del segundo mozo, que es el de T06 y T13, así que no acepta `--restaurante` (código 2); el `restaurantId` de la salida es el de la respuesta de T13. Con `--solicitud`, lee T06 antes: si la trae con otro `tableNumber`, termina con código 1 y un mensaje con su mesa, sin mandar T13; si la trae de la mesa, manda T13 y la salida lleva su `tableSessionId`; si no la trae (vencida, de otro restaurante o inexistente), manda T13 igual y la réplica responde, con `tableSessionId` `null` (revisión adversarial del PR #31, hallazgo 3). Sin ella, lee T06 y toma las solicitudes con `tableNumber` igual a la mesa: con una, la elimina; con ninguna o con más de una, termina con código 1 y un mensaje con la cantidad y los ids, sin mandar T13. `--solicitud` acepta de 1 a 128 letras, números o guiones (uuid y `mp-…`); otra cosa, código 2.
    - **Por qué las dos formas** (pregunta de la propuesta): `--mesa` sola cubre el caso de una solicitud, que es el de las pruebas de TK-14 y TK-15; `--solicitud` cubre la mesa con varias, sin que el simulador adivine.
  - **`cerrar-otra-tablet --mesa <n> [--restaurante <uuid>]`:** lee T05 y cierra con T14 la sesión activa de la mesa. Si la mesa no está en T05, termina con código 1 sin mandar T14. Manda el JWT aunque T14 no lo pida (O3), como la app.
  - **`Envio`** admite hoy `GET`, `POST` y `PUT`: ⚠ suma `DELETE` y `PATCH` (`fetch` los manda igual), y un `requestId` conocido antes de mandar, para la línea de T13.
  - **Salida:** una línea JSON. La eliminación: `{escenario, restaurantId, mesa, tableSessionId, requestId}`, con `tableSessionId` de la solicitud si se leyó de T06, o `null`. El cierre: `{escenario, restaurantId, mesa, tableSessionId, closedAt}`.
  - **Registro:** las líneas del mozo, como las del cobro de otra tablet (DP-134): `comensal: null`, `mozo: {userId}`, el `requestId` en la de T13 y el `tableSessionId` en la de T14.
- **DP-163 · SEG-c2 (como SEG-c1, SEG-c3 y SEG-c4, DP-136):**
  - En `replica/tests/seguridad/seg-c2.test.ts`, en la CI, con JWT firmados por la prueba (DP-15, DP-131): el primer mozo del restaurante 1 (`userId` 1) y el mozo del restaurante 2 (`userId` 3).
  - **Datos:** la mesa 5 del restaurante 1, que no usa ninguna otra prueba de seguridad. Un invitado la ocupa y confirma un pedido del producto 1 (4500) por HTTP, con las peticiones de ESC-1 y ESC-2, y pide cobrar con las de ESC-5 (`userId` numérico, `amount` 1000, `noTipAmount` 1000, `POS`). El JWT de invitado es el de otro invitado, que no está en la mesa.
  - **Al terminar:** deja la base y Redis como los encontró (`apoyo/limpieza.ts` y las claves de solicitudes que creó).
  - **Evidencia:** con `EVIDENCIA_DIR`, `docs/evidencias/tk-13/seg-c2.md`, con el formato de `apoyo/evidencia.ts`. ⚠ `Evidencia` escribe hoy siempre en `tk-08/` y no admite `DELETE`: suma la carpeta y el change como parámetros, con `tk-08` y `tk-08-simulador-ordenes` por defecto, y `DELETE`. Las pruebas de TK-08 no cambian.
  - **El control de la evidencia:** `seguridad/evidencia-tk08.test.ts` suma `tk-13/seg-c2.md` a su lista, con un control positivo propio (una respuesta 201 de `/pay`). Conserva el nombre del archivo, como pidió el humano.
- **DP-164 · Dónde corren los escenarios nuevos en la suite del simulador:** en `simulator/test/pagos.test.ts`, que va al final de `apoyo/orden-de-archivos.js`, después de `restaurante-2.test.ts` y antes de `cobro-local.test.ts`. Para entonces, las ocho mesas del restaurante 1 están ocupadas: el archivo empieza por HU-06.h4, que cierra la mesa 8 con `cerrar-otra-tablet`, y sigue en esa mesa, ya libre. Así no cambia lo que suponen los archivos anteriores (WS-c1 exige T05 vacío al empezar; HU-01.h6, mesas ocupadas del restaurante 1).

### D2. Dónde va cada pieza

- **T12:** `TableSessionsController.pagar` y `TableSessionsService.confirmarSolicitud`. La validación de montos y el bloqueo se comparten con `cobroManual` (T11) en un solo método privado, para que el orden de bloqueos y el tope no diverjan. C11 hace commit antes de lanzar el 400: la transacción devuelve un resultado y el 400 se lanza fuera de ella.
- **T13:** `PaymentsController.eliminar` y `PaymentsService.eliminarSolicitud(restauranteId, requestId)`, que hace el `DEL` y emite el evento. `PaymentsService.borrarSolicitud(restauranteId, requestId)` (sin evento) es el `DEL` que usa T12.
- **Evento:** `EVENTO_SOLICITUD_ELIMINADA` y la clase `EventoSolicitudEliminada` en `sse/eventos.ts`, sumada a `@ApiExtraModels` y a la descripción de `/sse/waiters`.
- **DTO:** `ConfirmacionDePagoDto` en `table-sessions/dto.ts`, con los diez campos; los cuatro que no se usan, descritos como "se acepta y no se usa (DP-158)".
- **Simulador:** `argumentos.ts` (los tres escenarios y `--solicitud`), `cliente.ts` (`DELETE`, `PATCH`, `requestId` en `Envio` y las tres peticiones nuevas), `escenarios.ts` (ESC-6 sobre el código de ESC-5, y las dos acciones del mozo). `registro.ts` no cambia: la línea ya tiene `requestId` y `mozo`.

### D3. Las pruebas

- **Contrato:** `replica/tests/contrato/t12-pay.test.ts` (siete scenarios, con O2 y C11), `t12-concurrencia.test.ts` (el de la concurrencia, separado como en T11) y `t13-delete-request.test.ts` (tres scenarios, con el evento). Restaurantes y mozos insertados por la prueba, como las de T11. Las solicitudes se crean por `POST /payments/in-person-request`; las respuestas y los eventos se validan contra `docs/api/openapi.yaml`.
- **Seguridad:** `seg-c2.test.ts` y el cambio de `evidencia-tk08.test.ts` (DP-163).
- **Simulador:** `simulator/test/pagos.test.ts` (HU-06.h4, HU-06.h7, HU-07.h5, HU-06.h3, la elección del objetivo y las líneas del registro, en ese orden y sobre un mismo registro) y `linea-de-comandos-tk13.test.ts` (los argumentos inválidos de TK-13, sin réplica).
- **Rojo esperado:** T12 y T13 responden 404 (la ruta no existe); `esc-6`, `eliminar-otra-tablet` y `cerrar-otra-tablet` terminan con código 2 ("el escenario no existe"); `evidencia-tk08` falla porque no existe `tk-13/seg-c2.md`.

### D4. La corrida de punta a punta

Como la de TK-08, contra la réplica con `local.env` recién cargada: ESC-5 y ESC-6 en una mesa del restaurante 1, T06 las muestra, `eliminar-otra-tablet` elimina la de ESC-6 (iniciando sesión de verdad como el segundo mozo), `cerrar-otra-tablet` cierra la mesa, y T05 y T06 lo reflejan. Queda en `docs/evidencias/tk-13/punta-a-punta.md`, sin JWT.

## Risks / Trade-offs

- **C11 hace commit y responde 400:** un cliente que reintenta un 400 duplicaría los montos. Es el comportamiento del contexto, a propósito (DP-50); la app no llama a `/pay` con esa solicitud (C11) y no reintenta (0007).
- **"Por usuario" no se construye (DP-158):** contra el backend real, un pedido puede llegar `isPaid` antes de saldar la mesa; contra la réplica, no. La app bloquea la cancelación por `isPaid` y `quantityPaid` (C6), así que contra la réplica no se puede provocar el bloqueo por un cobro parcial: los casos con un cobro parcial de HU-12.c2 y HU-12.h3 quedan sin banco de pruebas hasta que se construya "por usuario".
- **La suite del simulador depende del orden de archivos:** `pagos.test.ts` supone que corre al final; si alguien lo corre solo, HU-06.h4 encuentra la mesa 8 libre, `esc-5` la abre y el resto sigue igual.
- **La evidencia de SEG-c2 se regenera con la suite:** correr con `EVIDENCIA_DIR` reescribe también la de TK-08 con ids nuevos; esos cambios se descartan y solo se versiona `tk-13/seg-c2.md`.

## Migration Plan

Sin migraciones ni datos iniciales nuevos: T12 y T13 usan columnas y claves que ya existen. Se deshace revirtiendo el PR; la base no cambia de forma.

## Open Questions

Ninguna fuera de D1: cada punto marcado con ⚠ espera el OK del humano.
