## Context

La réplica de TK-01 y TK-03 tiene T01, T05, T06, T07, `/sse/waiters` y los endpoints del comensal para ocupar mesas, confirmar pedidos y pedir cobros. El simulador tiene ESC-1, ESC-2 y ESC-5, y cada corrida entra con un invitado nuevo. Este cambio suma los cinco endpoints que el reparto de DP-53 le da a TK-08 y los escenarios que los usan.

**Fuentes:**
- el contexto: C5, C6, C8, C9 y C13, las filas T08, T09, T11 y T14, la sección 3.3 (Redis), la sección 4 (ciclo del pedido) y O1 a O4;
- `modelo-de-datos.md`: secciones 2.4, 2.6 y 2.13, y la tabla de Redis;
- las decisiones DP-14, DP-15, DP-17 a DP-19, DP-36, DP-43, DP-48 a DP-54, DP-72 a DP-87.

El código de Tabbie no se lee (0010).

**Lo que ya existe y se reusa:**
- `recalcularTotalDeSesion` (DP-77);
- la forma del pedido de DP-75 (`PedidoDeRespuesta`);
- el bloqueo de filas en transacción de `/join` y `confirm` (D9 de TK-03);
- `limpiar` del registro;
- `apoyo/comensal.ts`, `apoyo/jwt.ts` y `apoyo/limpieza.ts` de las pruebas.

## Goals / Non-Goals

**Goals:**
- T08, T09, T11, T14 y `request-help`, con O1, O2 y O3 reproducidos a propósito.
- ESC-4, ESC-7, `--invitado` y el cobro de otra tablet en el simulador. ESC-8, con lo que ya existe.
- SEG-c1, SEG-c3 y SEG-c4, corriendo en la CI, con su evidencia.

**Non-Goals:** los del "No-alcance" de `proposal.md`.

## Decisions

### D1. Huecos del contrato: propuestas DP-125 a DP-136

El contexto no fija estos puntos. Son la propuesta del humano, contrastada con el contexto y el modelo de datos; **las correcciones respecto de esa propuesta van marcadas con ⚠**. Al aprobarse, pasan a `docs/backlog/tickets/README.md`, en "Decisiones tomadas en TK-08".

- **DP-125 · T08 `PUT /orders/:id/send-to-kitchen`:**
  - **Guards:** J + R, con los roles `admin`, `backoffice` y `waiter` (fila T08).
  - **Restaurante:** si el pedido no es del restaurante del usuario, **403**. Un usuario sin restaurante también recibe 403.
  - **Estados:**
    - `confirmed` → `in_kitchen`: fija `sentToKitchenAt` (UTC, sin fracción, como `confirmedAt`).
    - `pending` → `in_kitchen`: **no recalcula** `table_session.total` (C5). El pedido no suma al total hasta otro recálculo. Se reproduce a propósito.
    - `in_kitchen` o `canceled`: **409**, sin cambios.
  - **Cuerpo:** no lee body.
  - **Respuesta:** **200** con el pedido, en la forma de DP-75.
  - **Otros rechazos:** id que no es entero, **400**; pedido inexistente, **404**.
  - **Lo que no hace:** no controla si la sesión está cerrada (el contexto no lo dice) y no emite eventos: `table-session-events` (T18) no se construye (DP-54).
- **DP-126 · T09 `PUT /orders/:id/cancel`:**
  - **Guards:** J, sin `@Roles`.
  - **Rol distinto de `user`** (`waiter`, `admin`, `backoffice`): cancela en cualquier estado menos `canceled` (C6). **No se controla el restaurante**, porque la fila T09 no lo pide, a diferencia de T05, T08 y T15.
  - **Comensal** (`user`):
    - solo `pending` o `confirmed` (sección 4); `in_kitchen` → **409**;
    - solo en una sesión de la que forma parte; si no, **403**.
  - **Ya cancelado:** **409**, para cualquier rol.
  - **`reason`:** si viene en la raíz del body como texto no vacío, se guarda en `cancellationReason`. Si no viene, o viene vacío, se guarda un texto según el rol:
    - **sin rol `user`:** "El restaurante ha cancelado el pedido" (C6);
    - ⚠ **con rol `user`:** **"Cancelado por el cliente"**, no "El comensal ha cancelado el pedido" como decía la propuesta. Lo fija `modelo-de-datos.md` (valores de `cancellationReason`: `reason || cancelReason || 'Cancelado por el cliente'`, y `cancelReason` solo existe para roles distintos de `user`).

    Un `reason` que no es texto, **400**.
  - **Efecto:** fija `canceledAt` (UTC, sin fracción) y recalcula `total` (DP-77). No revierte `isPaid`, `quantityPaid` ni `amountPaid` (C6). La réplica recalcula con `await`; Tabbie no espera, y esa diferencia no se ve por HTTP.
  - **Respuesta:** **200** con el pedido, en la forma de DP-75.
  - **Otros rechazos:** id que no es entero, **400**; pedido inexistente, **404**.
- **DP-127 · T11 `POST /table-sessions/:id/add-payment`:**
  - **Guards:** J, con `@Roles(admin, waiter, backoffice)` **sin** `RolesGuard` y sin chequeo de restaurante. Reproduce O2 (DP-50).
  - **Cuerpo `{amount, noTipAmount}`:**
    - `amount`: número > 0, con 2 decimales como máximo;
    - `noTipAmount`: número entre 0 y `amount`, con 2 decimales como máximo; si falta, vale `amount`.

    Otro body, **400**.
  - **Efecto:** en una transacción, con la fila de `table_session` bloqueada antes de leer (D9 de TK-03), porque dos tablets pueden cobrar a la vez:
    - `amountPaid += noTipAmount` y `tips += amount − noTipAmount`;
    - un `payment` con `amount` (con propina, C10), `currency = 'UYU'` (modelo de datos, 2.13), `method = 'cash'`, `prepaid = false` y `userId` nulo.
  - **Rechazos de negocio:**
    - **400** si `noTipAmount` supera `total`, en centavos y sin tolerancia (C8). ⚠ **Corregido por DP-138:** la versión aprobada comparaba `amountPaid + noTipAmount` con el total, en contra de 0007 y RA-5, que dicen que el backend controla el cobro contra el total y no contra el saldo. Lo encontró la revisión adversarial;
    - **400** si un monto no entra en `decimal(10,2)`, ni antes ni después de sumarlo a `amountPaid` o `tips` (DP-138);
    - **409** si la sesión está cerrada;
    - **404** si no existe.

    Ninguno escribe nada.
  - **Respuesta:** **201** con la sesión: sus columnas, sin `users` ni `orders`.
  - **Si queda saldada:** aplica DP-128.
- **DP-128 · La mesa saldada (T11 ahora; T12 en TK-13):**
  - **Cuándo:** `amountPaid ≥ total − 0.01` (sección 4).
  - **Pedidos:** marca `isPaid = true` y `paidAt` (UTC, sin fracción) en los pedidos `confirmed` e `in_kitchen` de la sesión que no estaban pagados.
    - **Alternativa:** todos los pedidos de la sesión, incluidos `pending` y `canceled`. El modelo de datos nombra la función de Tabbie `markAllSessionOrdersAsPaid`, sin decir qué estados toma. Propongo los que cuentan en el total, porque marcar pagado un `pending` deja un pedido confirmado después como ya pagado.
  - **Solicitudes de Redis:** borra las de la sesión, sin evento (C9).
    - "De la sesión" quiere decir las claves de `in-person-request:restaurant-<restaurante de la mesa>:*` cuyo JSON trae `tableSessionId` igual al id de la sesión, como número o como texto numérico.
    - El body de la solicitud no se valida (3.3): una solicitud guardada con otro `restaurantId` no se encuentra, y queda hasta su vencimiento.
  - **Dónde vive:** las dos partes, en un solo lugar (`saldarSiCorresponde`, en `TableSessionModule`, y `borrarSolicitudesDeSesion`, en `PaymentModule`). T12 los llama sin repetirlos.
- **DP-129 · T14 `PATCH /table-sessions/close/:id`:**
  - **Guards:** ninguno. Reproduce O3 (DP-50).
  - **Efecto:** `closedAt` = ahora (UTC, sin fracción), y la mesa de la sesión queda con `isBusy = false` y `activeSessionId = null`.
  - **Sesión ya cerrada (C13):** reescribe `closedAt` y libera la mesa aunque tenga otra sesión activa. Se reproduce a propósito y se prueba.
  - ⚠ **Redis:** borra las solicitudes de la sesión, sin evento, con el mismo criterio de DP-128. La propuesta no lo nombraba, pero lo dicen la fila T14 ("(+ Redis)"), la sección 3.3 ("T14: SCAN/GET/DEL de las solicitudes de la sesión") y C9 ("el cierre de mesa borra solicitudes sin emitir ningún evento").
  - **Respuesta:** **200** con la sesión: sus columnas, sin `users` ni `orders`.
  - **Rechazos:** id que no es entero, **400**; sesión inexistente, **404**.
- **DP-130 · `PUT /table-sessions/:id/request-help`:**
  - **Guards:** J. Tiene que pedirlo un usuario de la sesión (`table_session_users_user`), con cualquier rol; si no, **403**.
  - **Cuerpo:** no lee body.
  - **Efecto:** `requestingHelp = true`. Volver a pedirlo deja la sesión igual. Ningún endpoint lo vuelve a `false` (O1).
  - **Respuesta:** **200** con la sesión: sus columnas, sin `users` ni `orders`.
  - **Rechazos, en este orden:** id que no es entero, **400**; sesión inexistente, **404**; sesión cerrada, **409**; usuario fuera de la sesión, **403**. Es el mismo orden que `POST /orders` (DP-75).
- **DP-131 · SEG-c4 sin cambiar `/join` (ajusta DP-36):**
  - **Mesa del usuario con restaurante 1:**
    - un invitado la ocupa por `/join`, como ESC-1;
    - la prueba inserta en `table_session_users_user` la fila del usuario `waiterapp.usuario.r1@example.com` (id 4, rol `user`, restaurante 1);
    - ese usuario crea y confirma el pedido por `POST /orders` y `confirm`, con un JWT firmado por la prueba (DP-15, DP-57). `confirm` admite el rol `user`.

    ⚠ La propuesta sembraba la fila de la sesión y también el pedido. Así se siembra una sola fila, y el pedido pasa por los endpoints reales.
  - **Mesa del comensal sin restaurante:** `/join` con el id de `waiterapp.comensal@example.com` (id 5), que `/join` acepta (DP-83).
  - **Sin Firebase:** el simulador no inicia sesión con las cuentas de comensal, y la prueba corre en la CI.
- **DP-132 · El segundo mozo, con o sin Firebase:**
  - **Con `JWT_OTRA_TABLET` definida:** el cobro de otra tablet la usa tal cual.
  - **Sin ella:** inicia sesión como `waiterapp.mozo2.r1@example.com` (datos iniciales):
    1. `accounts:signInWithPassword` de Firebase Auth REST, con `FIREBASE_WEB_API_KEY` y `CONTRASENA_MOZO2_R1`;
    2. T01 con el ID token.

    Si falta una variable, termina con código 1 y nombra la variable, sin su valor.
  - **Lo que nunca sale:** el JWT, el ID token, la contraseña, la API key y la URL con `?key=`. No aparecen en stdout, en stderr ni en el registro. Los errores de Firebase nombran solo el método y el código (como `replica/tests/apoyo/firebase.ts`).
  - **Las pruebas:**
    - la suite del simulador le pasa un JWT firmado con `JWT_SECRET` (DP-15);
    - una prueba local (`PRUEBAS_LOCALES=1`, `local.env`, DP-43) cubre el inicio de sesión real y que ninguno de los cuatro secretos aparece en la salida.
- **DP-133 · `--invitado <guestId>`:**
  - **Dónde:** en ESC-2, ESC-4, ESC-5 y ESC-7.
  - **Qué hace:** el comensal entra por `/auth/guest` con ese `guestId`, que reusa la fila (DP-72). Si se une, `/join` no lo duplica (DP-74).
  - **Sin la opción:** cada corrida es un invitado nuevo, como hoy.
  - **El formato:** el de DP-73; si no lo cumple, código 2.
  - **ESC-7:**
    - **lo exige**, junto con `--pedido <id>`: solo cancela un comensal de la sesión del pedido;
    - **no llama a `/join`**: con la mesa cerrada, abriría una sesión nueva;
    - toma la sesión de la respuesta de T09.
- **DP-134 · El cobro de otra tablet (`cobro-otra-tablet`):**
  - **Montos:** `--monto X`, `--dejar-pagado X` o `--dejar-saldo X`, uno solo y obligatorio, con hasta 2 decimales (`2000`, `0.01`, `4999.99`).
  - **El cálculo**, sobre la mesa de `--mesa` en T05 del restaurante de `--restaurante` (por defecto, el 1), con el JWT del segundo mozo:
    - `--dejar-pagado X` cobra `X − amountPaid`;
    - `--dejar-saldo X` cobra `total − X − amountPaid`; `--dejar-saldo 0` salda la mesa.

    Se calcula en centavos.
  - **El cobro:** `amount` = `noTipAmount` = el monto, sin propina.
  - **Errores explícitos, sin mandar T11:**
    - la mesa no está en T05;
    - el monto calculado da 0 o menos.
  - **El registro:** anota cada petición (Firebase, T01, T05 y T11) con `comensal: null` y `mozo: {userId}`. Las líneas de los comensales no cambian.
  - **La salida en stdout:** `{escenario, restaurantId, mesa, tableSessionId, cobro: {amount, amountPaidAntes, amountPaidDespues, total}}`.
- **DP-135 · ESC-8 con lo que ya existe:**
  - **Comando:** `esc-2 --restaurante 22222222-2222-4222-8222-222222222222 --mesa <n> --productos 9`. ESC-2 ya entra como invitado y se une a la mesa, así que hace ESC-1 y ESC-2.
  - **Lo que faltaba:** el producto por defecto (1) es del restaurante 1, y `POST /orders` lo rechaza con 400 en el 2. La réplica no tiene un endpoint de menú, así que el simulador no puede elegir solo. Se documenta el comando, sin escenario nuevo.
- **DP-138 · T11 contra el total, y montos en rango (decisión del humano en la revisión adversarial):** T11 rechaza con 400 un `noTipAmount` mayor que `total`, no un cobro que supera el saldo (0007, RA-5, C8). Un cobro que deja `amountPaid` por encima de `total` se acepta, y la mesa queda saldada. Los montos que no entran en `decimal(10,2)`, también después de sumarlos, dan 400 y no 500.
- **DP-139 · Orden de bloqueos y fallo de Redis (decisión del humano en la revisión adversarial):**
  - **Bloqueos:** T08, T09 y T11 bloquean en el mismo orden, primero los pedidos y después la sesión, para que un envío o una cancelación y un cobro que salda la mesa no terminen en un deadlock (500).
  - **Redis después del commit:** si borrar las solicitudes falla después de guardar el cobro (T11) o el cierre (T14), la réplica lo anota en su registro y responde igual con éxito. Un 500 con el cobro ya escrito invitaría a repetirlo (RNF-6, 0007), y las solicitudes vencen solas (sección 3.3). No se prueba por HTTP, porque las pruebas no pueden apagar Redis en medio de una petición.
- **DP-136 · Dónde corren SEG-c1, SEG-c3 y SEG-c4, y su evidencia:**
  - **Dónde:** en `replica/tests/seguridad/` (DP-14), en la CI.
  - **Lo del comensal:** esa suite no corre la línea de comandos del simulador, así que hace por HTTP lo que hace el comensal, con las mismas peticiones y cuerpos que ESC-1, ESC-2 y ESC-4. ESC-4 por su línea de comandos se prueba en `simulator/test/`, con HU-02.c4.
  - **Datos:** usan el restaurante 1 de los datos iniciales y el JWT de su primer mozo (DP-15). Al terminar, borran lo que crearon y dejan las mesas libres (`apoyo/limpieza.ts`), porque `datos/contenido.test.ts` y la suite del simulador suponen la base recién cargada.
  - **La evidencia:** con `EVIDENCIA_DIR` definida, cada prueba escribe sus peticiones y respuestas en `docs/evidencias/tk-08/seg-cN.md`.
    - Cada JWT se reemplaza por `[jwt]`, y el archivo no tiene contraseñas.
    - Los emails y los tokens de mentira de SEG-c4 quedan: son la evidencia del hueco, y son sintéticos (PR-2, PR-3).
    - `compose.yaml` monta `docs/evidencias/` con escritura en `pruebas`. Sin la variable no se escribe nada, como en la CI.

### D2. Las piezas en la réplica

- **`orders.service.ts`:** suma `mandarACocina` y `cancelar`. Los dos usan una transacción con la fila del pedido bloqueada y después la de su sesión, como `confirm`, así una cancelación y un envío del mismo pedido se ordenan.
- **`table-sessions.service.ts`:** suma `cobroManual`, `cerrar`, `pedirAyuda` y `saldarSiCorresponde` (DP-128).
- **`payments.service.ts`:** suma `borrarSolicitudesDeSesion(restauranteId, sesionId)`.
- **Los DTO:** la sesión sin relaciones, como clase de respuesta del OpenAPI.

### D3. Las piezas en el simulador

- **`argumentos.ts`:** los escenarios `esc-4`, `esc-7` y `cobro-otra-tablet`, `--invitado`, `--pedido`, `--motivo` y los tres montos, que se excluyen entre sí. Los argumentos inválidos terminan con código 2, como hoy.
- **`cliente.ts`:**
  - las peticiones nuevas: `PUT /table-sessions/:id/request-help`, `PUT /orders/:id/cancel`, el inicio de sesión de Firebase, T01, T05 y T11;
  - el `Comensal` con un `guestId` dado;
  - un `Mozo`.
- **`escenarios.ts`:** ESC-4, ESC-7 y el cobro.
- **`registro.ts`:** el campo `mozo`, solo en las líneas del mozo.

## Risks / Trade-offs

- **[T09 no controla el restaurante]:** un mozo del restaurante 2 puede cancelar un pedido del 1. El contexto no lo nombra como hueco (O1 a O4), pero la fila T09 no pide el chequeo. → Se reproduce tal cual, porque cambiarlo rompe "pasar al backend real cambiando la URL" (DP-48). La app opera solo su restaurante (PA-2), y SEG-c8 lo comprueba en la ampliación. Queda anotado en `seguridad.md`, junto a O2.
- **[T08 con un pedido `pending` deja el total sin ese pedido]:** se reproduce (C5). La app no manda pedidos `pending`.
- **[Las solicitudes con otro `restaurantId` no se borran al saldar ni al cerrar]:** consecuencia de guardar el body sin validar (3.3). Vencen solas (`REDIS_EXPIRATION_TIME`).
- **[Las pruebas de seguridad tocan el restaurante 1 de los datos iniciales]:** si una prueba se corta antes de limpiar, la base queda sucia, como ya pasa con las otras (infraestructura.md, "La suite supone una base recién cargada"). → `carga-desde-cero.sh` antes de la suite.
- **[Mesas para la suite del simulador]:** las pruebas de TK-03 usan las mesas 1 a 5 del restaurante 1. Las nuevas usan la 6, la 7 y la 8 del restaurante 1 y las del restaurante 2. No hay endpoint que libere una mesa salvo T14, y la suite supone la base recién cargada.

## Paradas del humano

1. **El OK sobre este change y el plan,** antes de los tests (un solo gate, pedido por el humano).
2. **La prueba local del segundo mozo** (`PRUEBAS_LOCALES=1`) necesita `local.env` con `FIREBASE_WEB_API_KEY` y `cuentas.env` con `CONTRASENA_MOZO2_R1` en este clon (`tabbie-waiter-c`). Este clon es nuevo y todavía no tiene archivos locales de variables: los copia el humano.
3. **Cada commit, el push y el PR,** con su OK. El merge, nunca.
