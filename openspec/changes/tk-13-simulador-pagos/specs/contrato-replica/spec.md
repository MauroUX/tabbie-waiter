## ADDED Requirements

### Requirement: Contrato T12 · `POST /table-sessions/:id/pay`

Fuente: contexto, C8 ("`/pay` (C11) hace lo mismo"), C9, C10, C11, fila T12, sección 3.3 (Redis: "T12: `DEL` de `paymentRequestId`; además, … las solicitudes de la sesión si queda saldada y `prepaid` es falso"; "Valores del campo `method`"), sección 4 ("Pago del pedido", "Ciclo de una solicitud"), O2; seguridad.md, RA-5 ("Confirmar no revisa que la solicitud siga existiendo"); 0007; DP-50, DP-53, DP-127, DP-128, DP-138, DP-139. Huecos: DP-155 a DP-158.

La réplica SHALL atender `POST /table-sessions/:id/pay` con **J y `@Roles(admin, waiter, backoffice)` sin `RolesGuard`**, y sin chequeo de restaurante: **reproduce O2 a propósito** (DP-50). No es un fallo de la réplica: la app opera solo su restaurante, y SEG-c2 lo comprueba.

- **Cuerpo (fila T12, DP-155):** acepta los diez campos del contexto, `{paymentRequestId, sessionId, userId, amount, noTipAmount, prepaid, method, order, orderIds, lineItemIds}`. Usa `paymentRequestId`, `userId`, `amount`, `noTipAmount`, `method` y `prepaid`. La sesión es la de la ruta: `sessionId`, `order`, `orderIds` y `lineItemIds` se aceptan y no se usan (DP-158).
  - `amount` > 0 y `noTipAmount` entre 0 y `amount` (por defecto, `amount`), con 2 decimales como máximo, como T11 (DP-127).
  - `paymentRequestId`, un texto no vacío.
  - `method`, un texto, que se guarda tal cual, sin validar su valor (contexto, 3.3); si falta, `null`.
  - `prepaid`, booleano; si falta, falso.
- **Efecto (C8, C10, DP-155, DP-139):** en una transacción que bloquea primero los pedidos de la sesión y después la sesión, en el mismo orden que T08, T09 y T11:
  - `amountPaid += noTipAmount` y `tips += amount − noTipAmount`;
  - un `payment` con `amount`, `currency 'UYU'`, el `method` y el `prepaid` del cuerpo, y el `userId` del cuerpo como número.
- **Mesa saldada (sección 4, 3.3, DP-128, DP-155):** si queda `amountPaid ≥ total − 0.01`, marca `isPaid` y `paidAt` en los pedidos `confirmed` e `in_kitchen` sin pagar, como T11. Si además `prepaid` es falso, borra de Redis las solicitudes de la sesión. Nada de esto emite un evento (C9).
- **La solicitud confirmada (3.3, DP-155, DP-157):** después del commit, borra de Redis la clave `in-person-request:restaurant-<restaurante de la mesa>:<paymentRequestId>`, sin evento (C9). **No revisa antes que la solicitud exista:** una solicitud que ya no está (otra tablet la confirmó o la eliminó, o venció) se cobra igual (RA-5, 0007). Si Redis falla después del commit, la réplica lo anota y responde igual con éxito (DP-139).
- **Validación tardía de `userId` (C11, DP-156), reproducida a propósito (DP-50):** si falta `userId`, o si es un texto y `Number(userId)` es `NaN` (por ejemplo `"guest"`), la réplica escribe `amountPaid` y `tips` y después responde **400**: no inserta el `payment`, no marca pedidos y no borra solicitudes. La app no llama a `/pay` con esa solicitud (C11).
- **Respuesta (DP-155):** **201** con la sesión: sus columnas, sin `users` ni `orders`, como T11.
- **Rechazos (DP-155, DP-138):** id o cuerpo inválidos, un monto que no entra en `decimal(10,2)` (también en `amountPaid` o `tips` después de sumar), `noTipAmount` mayor que `total`, un `userId` que no es número ni texto (`true`, un arreglo, un objeto o `null`), o un `userId` que, pasado por `Number()`, no es un entero positivo de un usuario existente (un texto vacío da 0), **400**; sin JWT, **401**; sesión inexistente, **404**; sesión cerrada, **409**. Ninguno escribe nada. El único rechazo que deja algo escrito es el de C11.

#### Scenario: Confirmar una solicitud suma lo pagado y la propina, guarda el pago con su comensal y su método, y borra la solicitud sin evento

- **GIVEN** un restaurante con un mozo, insertados por la prueba, y un invitado unido a una de sus mesas, con un pedido `confirmed` de 5000; el invitado pidió cobrar con `{userId: <su id>, amount: 2200, noTipAmount: 2000, method: "POS"}`, y `/sse/waiters` del restaurante está abierto
- **WHEN** el mozo llama `POST /table-sessions/<id>/pay` con `{paymentRequestId: <id de la solicitud>, sessionId: <id>, userId: <id del invitado>, amount: 2200, noTipAmount: 2000, method: "POS", prepaid: false}`
- **THEN** la réplica responde 201 con la sesión, `amountPaid` `"2000.00"` y `tips` `"200.00"`, sin `users` (DP-155)
- **AND** T07 trae un pago de `"2200.00"`, con `method` `POS`, `prepaid` falso y `user` con el id del invitado (C10)
- **AND** T06 ya no trae la solicitud, el pedido sigue sin pagar y el stream no recibe ningún evento (C9)
- **AND** la respuesta valida contra la entrada de T12 en `docs/api/openapi.yaml`

#### Scenario: El pago que salda la mesa marca los pedidos y borra las solicitudes de la sesión, salvo con `prepaid`

- **GIVEN** dos mesas con un pedido `confirmed` de 5000 cada una, y en cada sesión dos solicitudes de cobro en Redis, más una de otra sesión del mismo restaurante
- **WHEN** el mozo confirma, en la primera mesa, una solicitud por el saldo con `prepaid: false`, y en la segunda, una por el saldo con `prepaid: true`
- **THEN** las dos responden 201 y los pedidos de las dos mesas quedan con `isPaid` verdadero y `paidAt` (DP-128)
- **AND** T06 ya no trae ninguna solicitud de la primera sesión; de la segunda trae la que no se confirmó; y sigue trayendo la de la otra sesión (contexto, 3.3; DP-155)
- **AND** el stream no recibe ningún evento (C9)

#### Scenario: Una solicitud que ya no está se cobra igual (RA-5)

- **GIVEN** una mesa con saldo pendiente, y una solicitud que otra tablet ya eliminó
- **WHEN** el mozo confirma esa solicitud con T12
- **THEN** la réplica responde 201, `amountPaid` sube y T07 trae el pago: confirmar no revisa que la solicitud siga existiendo (RA-5, 0007, DP-157)

#### Scenario: C11 · con `userId: "guest"`, T12 escribe los montos y responde 400

- **GIVEN** una mesa con un pedido `confirmed` de 5000 y una solicitud de cobro con `userId: "guest"` (como la de ESC-6)
- **WHEN** el mozo la confirma con `{…, userId: "guest", amount: 1100, noTipAmount: 1000, method: "Cash"}`
- **THEN** la réplica responde 400
- **AND** la sesión queda con `amountPaid` `"1000.00"` y `tips` `"100.00"`: se reproduce a propósito que el contexto escribe los montos antes de validar `userId` (C11, DP-50, DP-156)
- **AND** T07 no trae ningún pago nuevo, la solicitud sigue en T06 y el pedido sigue sin pagar (DP-156)

#### Scenario: C11 · aunque el monto cubra el total, T12 con `userId: "guest"` no marca los pedidos ni borra las solicitudes de la sesión

- **GIVEN** una mesa con un pedido `confirmed` de 5000, una solicitud de cobro con `userId: "guest"` y otra solicitud de la misma sesión
- **WHEN** el mozo confirma la de `"guest"` con `{…, userId: "guest", amount: 5500, noTipAmount: 5000, method: "Cash"}`, que cubre el total
- **THEN** la réplica responde 400
- **AND** la sesión queda con `amountPaid` `"5000.00"` y `tips` `"500.00"` (C11, DP-156)
- **AND** el pedido sigue sin pagar, T07 no trae ningún pago y T06 sigue trayendo las dos solicitudes: en el camino de C11 no se salda la mesa ni se borra ninguna solicitud (DP-156)

#### Scenario: T12 reproduce O2: un invitado y un mozo de otro restaurante también confirman

- **WHEN** un invitado, con su JWT, y el mozo de otro restaurante, con el suyo, confirman cada uno una solicitud de $1 de la mesa
- **THEN** la réplica responde 201 las dos veces y `amountPaid` sube $2: `@Roles` sin `RolesGuard` y sin chequeo de restaurante, a propósito (O2, DP-50)

#### Scenario: T12 rechaza un cuerpo inválido, un monto mayor que el total, un usuario inexistente y una sesión cerrada o inexistente

- **WHEN** el mozo confirma, en una mesa de `total` `"5000.00"`, con `amount` 5000.01, con `amount` -1, con `noTipAmount` mayor que `amount`, con `amount` `"10"`, con `amount` 1.234, con `amount` 100000000 y `noTipAmount` 0, sin `paymentRequestId`, con `method` 5, con `userId` 999999 (no existe), con `userId` 0, con `userId` `true`, con `userId` `[7]`, con `userId` `{}`, con `userId` `null` y con `userId` `""`; y confirma en una sesión cerrada, en una que no existe, con un id que no es entero y sin JWT
- **THEN** la réplica responde 400 a las quince primeras, 409, 404, 400 y 401, nunca 500, y no cambia `amountPaid`, `tips`, `payment` ni las solicitudes de Redis (DP-155, DP-138)

#### Scenario: Confirmaciones, cobros, envíos a cocina y cancelaciones a la vez sobre la misma mesa no terminan en 500

- **GIVEN** una mesa con varios pedidos `confirmed` y varias solicitudes de cobro
- **WHEN** a la vez, el mozo confirma varias solicitudes, otro mozo cobra $1 con T11, el mozo del restaurante manda a cocina un pedido y el invitado que lo pidió lo cancela
- **THEN** ninguna respuesta es 500: las confirmaciones y el cobro responden 201, y de T08 y T09 sobre el mismo pedido uno responde 200 y el otro 409 (DP-139)
- **AND** `amountPaid` es la suma de los cobros aceptados, con un `payment` por cobro

### Requirement: Contrato T13 · `DELETE /payments/in-person-requests/:requestId` y el evento `in-person-payment-request-deleted`

Fuente: contexto, C9 ("Borrado con evento", `data: {requestId, restaurantId}`), C12, fila T13 (J + R; `admin`, `waiter`, `backoffice`), sección 3.3 (Redis: "T13: `DEL` de la clave"), "Origen de los eventos que escucha el panel", sección 4 ("Ciclo de una solicitud"), sección 5; DP-53, DP-81. Huecos: DP-159 y DP-160.

La réplica SHALL atender `DELETE /payments/in-person-requests/:requestId` con **J + R**, roles `admin`, `waiter` y `backoffice`. SHALL buscar la solicitud solo entre las del restaurante del usuario, en la clave `in-person-request:restaurant-<restaurante del usuario>:<requestId>`, borrarla y emitir `in-person-payment-request-deleted` a los suscriptores de `/sse/waiters` de ese restaurante.

- **Evento (C9, DP-160):** `data` = `{"requestId": "<requestId>", "restaurantId": "<uuid>"}`, al restaurante de la solicitud. Es lo que la app lee (`requestId`, C9).
- **Respuesta (DP-159):** **200** con el mismo objeto que el `data` del evento.
- **Una sola vez (DP-159):** la clave se borra con un solo `DEL`; si no borró nada, **404** y ningún evento. Dos tablets que eliminan la misma solicitud a la vez reciben 200 y 404, y el stream recibe un solo evento.
- **Rechazos (fila T13, DP-81, DP-159):** sin JWT, **401**; rol fuera de `admin`, `waiter` y `backoffice`, o usuario sin restaurante, **403**; solicitud que no está entre las del restaurante del usuario (inexistente, vencida, ya eliminada o de otro restaurante), **404**. Ninguno borra ni emite.

#### Scenario: El mozo elimina una solicitud de su restaurante, T06 deja de traerla y el evento llega por `/sse/waiters`

- **GIVEN** un restaurante con un mozo, insertados por la prueba, con `/sse/waiters` abierto, y dos solicitudes de cobro de una de sus mesas en Redis
- **WHEN** el mozo llama `DELETE /payments/in-person-requests/<id de una>` con su JWT
- **THEN** la réplica responde 200 con `{requestId: <id>, restaurantId: <uuid del restaurante>}` (DP-159)
- **AND** el stream recibe `in-person-payment-request-deleted` con `data` `{requestId: <id>, restaurantId: <uuid>}` (C9, DP-160)
- **AND** T06 ya no trae esa solicitud y sigue trayendo la otra
- **AND** la respuesta y el `data` del evento validan contra sus entradas en `docs/api/openapi.yaml`

#### Scenario: La misma solicitud eliminada dos veces: la segunda vez, 404 y ningún evento

- **GIVEN** una solicitud de cobro del restaurante del mozo, y `/sse/waiters` abierto
- **WHEN** dos mozos del restaurante la eliminan a la vez
- **THEN** una petición responde 200 y la otra 404, y el stream recibe un solo `in-person-payment-request-deleted` (DP-159)

#### Scenario: T13 rechaza sin JWT, con un rol sin acceso, sin restaurante y con una solicitud de otro restaurante

- **GIVEN** una solicitud de cobro del restaurante A, y `/sse/waiters` abierto en A y en B
- **WHEN** se la elimina sin JWT, con el JWT de un invitado (rol `user`), con el de un `admin` sin restaurante, con el del mozo del restaurante B, y con el del mozo de A pero con un id que no existe
- **THEN** la réplica responde 401, 403, 403, 404 y 404 (fila T13, DP-81, DP-159)
- **AND** la solicitud sigue en T06 del mozo de A, y ningún stream recibe un evento

### Requirement: SEG-c2 · O2: los cobros aceptan cualquier JWT, de cualquier restaurante

Los cobros (T07, T11 y T12) SHALL aceptar cualquier JWT válido, de cualquier rol y restaurante, sobre cualquier sesión: **se reproduce O2 a propósito** (DP-50). La prueba corre en la CI, con JWT firmados por la prueba, como SEG-c1, SEG-c3 y SEG-c4 (DP-131, DP-136, DP-163).

Criterio heredado, copiado tal cual de [seguridad.md](../../../../../docs/architecture/seguridad.md#43-criterios-nuevos) (DP-08).

> **SEG-c2 · O2: los cobros aceptan cualquier JWT, de cualquier restaurante** (O2; RA-2)
>
> - **Dado** que una mesa del restaurante 1 tiene saldo pendiente y una solicitud de cobro presencial (ESC-5)
> - **Y** se obtuvo un JWT de invitado con `POST /auth/guest`
> - **Cuando**, desde la máquina y con el JWT de invitado, se llama a `GET /table-sessions/:id/payments`, a `POST /table-sessions/:id/add-payment` por $1 y a `POST /table-sessions/:id/pay` con la solicitud
> - **Entonces** la réplica responde con éxito a las tres
> - **Y** lo pagado de la mesa, consultado con el JWT del primer mozo del restaurante 1, subió con los dos cobros
> - **Y** con el JWT del mozo del restaurante 2, `GET /table-sessions/:id/payments` y `POST /table-sessions/:id/add-payment` sobre la misma sesión también responden con éxito

#### Scenario: SEG-c2 · O2: un invitado ajeno y el mozo del restaurante 2 cobran en una mesa del restaurante 1

- **GIVEN** la réplica con sus datos iniciales; un invitado ocupó una mesa libre del restaurante 1, confirmó un pedido y pidió cobrar, con las mismas peticiones que ESC-1, ESC-2 y ESC-5 (DP-136); T05 del primer mozo del restaurante 1 trae la mesa con saldo pendiente y T06 trae la solicitud
- **AND** otro invitado, que no está en la mesa, obtuvo su JWT con `POST /auth/guest`
- **WHEN**, con el JWT de ese otro invitado, se llama `GET /table-sessions/<id>/payments`, `POST /table-sessions/<id>/add-payment` con `{"amount": 1}` y `POST /table-sessions/<id>/pay` con la solicitud (su `paymentRequestId`, el `userId` numérico del primer invitado, sus montos y su método)
- **THEN** la réplica responde 200, 201 y 201
- **AND** T05 del primer mozo del restaurante 1 trae la mesa con `amountPaid` subido en $1 más el `noTipAmount` de la solicitud
- **AND**, con el JWT del mozo del restaurante 2 (firmado por la prueba, DP-15), `GET /table-sessions/<id>/payments` responde 200 y `POST /table-sessions/<id>/add-payment` con `{"amount": 1}` responde 201
- **AND** la prueba borra lo que creó, también en Redis, y, con `EVIDENCIA_DIR` definida, guarda sus peticiones y respuestas en `docs/evidencias/tk-13/seg-c2.md`, sin JWT, con una nota antes de cada tramo que dice de quién es el JWT: el del otro invitado, con su `userId`, y el del mozo del restaurante 2, con el suyo (DP-163)

## MODIFIED Requirements

### Requirement: La evidencia de SEG-c1, SEG-c3 y SEG-c4 solo tiene datos sintéticos

Las pruebas de SEG-c1, SEG-c2, SEG-c3 y SEG-c4 SHALL guardar, con `EVIDENCIA_DIR` definida, las peticiones y respuestas de su corrida, y la evidencia SHALL tener solo datos sintéticos (PR-2), sin JWT ni contraseñas.

Origen: Definition of Done propia de TK-08 ("La evidencia de SEG-c1, SEG-c3 y SEG-c4 queda guardada, con solo datos sintéticos (PR-2)"), la de TK-13 ("La evidencia de SEG-c2 queda guardada, con solo datos sintéticos (PR-2)") y seguridad.md, sección 4.2 ("Evidencia"). El nombre del requirement se conserva; TK-13 le suma SEG-c2 (DP-163).

#### Scenario: La evidencia guardada no tiene JWT, contraseñas ni datos de fuera de los datos iniciales

- **GIVEN** los archivos de evidencia versionados en el repo, que dejó una corrida de la suite con `EVIDENCIA_DIR` definida
- **WHEN** la prueba lee `docs/evidencias/tk-08/seg-c1.md`, `seg-c3.md`, `seg-c4.md` y `docs/evidencias/tk-13/seg-c2.md` del repo montado (corre también en la CI, sin depender del orden de la suite)
- **THEN** cada uno tiene cada petición (método, ruta y cuerpo) y su respuesta (código y cuerpo), y donde iba un JWT dice `[jwt]`
- **AND** no tienen ningún `eyJ…`, todos los emails son de `example.com` y los tokens de MercadoPago empiezan con `FALSO-NO-ES-MERCADOPAGO-`
- **AND** la de SEG-c2 trae al menos una respuesta 201 de `POST /table-sessions/<id>/pay` hecha después de la nota del JWT del otro invitado y antes de cualquier otra nota, y una respuesta 201 de `POST /table-sessions/<id>/add-payment` después de la nota del JWT del mozo del restaurante 2 (control positivo: es la evidencia de O2, y dice quién cobró)
