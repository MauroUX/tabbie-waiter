## ADDED Requirements

### Requirement: Contrato T08 · `PUT /orders/:id/send-to-kitchen`

Fuente: contexto, C5, fila T08, sección 4 (`confirmed` → `in_kitchen`); DP-53; `modelo-de-datos.md`, 2.6. Huecos: DP-125.

La réplica SHALL atender `PUT /orders/:id/send-to-kitchen` con **J + R**, roles `admin`, `backoffice` y `waiter`, y SHALL rechazar un pedido que no es del restaurante del usuario. Al mandar a cocina, SHALL pasar el pedido a `in_kitchen` y fijar `sentToKitchenAt`. No lee body: la Waiter App lo manda sin body (C5).

- **Estados (C5, DP-125):** `confirmed` → `in_kitchen`. También acepta `pending` → `in_kitchen` **sin recalcular `table_session.total`**: se reproduce a propósito el comportamiento del contexto. Un pedido `in_kitchen` o `canceled`, **409**.
- **Respuesta (DP-125):** **200** con el pedido, en la forma de `POST /orders` (DP-75), con `sentToKitchenAt` en UTC y sin fracción.
- **Rechazos (DP-125):** id que no es entero, **400**; sin JWT, **401**; rol fuera de `admin`, `backoffice` y `waiter`, o pedido de otro restaurante, **403**; pedido inexistente, **404**; estado que no lo permite, **409**. Ninguno cambia el pedido.

#### Scenario: El mozo manda a cocina un pedido confirmado

- **GIVEN** un restaurante con un mozo, insertados por la prueba, y un invitado unido a una de sus mesas, con un pedido `confirmed`
- **WHEN** el mozo llama `PUT /orders/<id>/send-to-kitchen` sin body, con su JWT
- **THEN** la réplica responde 200 con el pedido en `in_kitchen` y `sentToKitchenAt` (DP-125)
- **AND** `total` de la sesión no cambia, y T05 muestra el pedido en `in_kitchen`
- **AND** la respuesta valida contra la entrada de T08 en `docs/api/openapi.yaml`

#### Scenario: Un pedido `pending` pasa a cocina sin recalcular el total (C5)

- **GIVEN** un invitado unido a una mesa, con un pedido `confirmed` de 1500 y otro `pending` de 4500; la sesión tiene `total` `"1500.00"`
- **WHEN** el mozo del restaurante manda a cocina el pedido `pending`
- **THEN** la réplica responde 200 con el pedido en `in_kitchen`
- **AND** `total` sigue en `"1500.00"`: se reproduce a propósito que el contexto no recalcula en ese caso (C5, DP-50)

#### Scenario: T08 rechaza un pedido cancelado, ya en cocina, inexistente o de otro restaurante

- **WHEN** el mozo manda a cocina un pedido `canceled`, uno `in_kitchen`, un id que no existe, un id que no es entero, y un pedido `confirmed` de otro restaurante
- **AND** un invitado de la mesa manda a cocina un pedido `confirmed` de su sesión
- **THEN** la réplica responde 409, 409, 404, 400, 403 y 403, y ningún pedido cambia (DP-125)

### Requirement: Contrato T09 · `PUT /orders/:id/cancel`

Fuente: contexto, C6, fila T09, sección 4 (transiciones a `canceled`), "Endpoints del comensal que usa el simulador"; DP-19, DP-53, DP-77; `modelo-de-datos.md`, 2.6 (valores de `cancellationReason`). Huecos: DP-126.

La réplica SHALL atender `PUT /orders/:id/cancel` con **J y sin `@Roles`**: el rol se evalúa en el servicio. La misma ruta cancela como mozo y como comensal (DP-19). El body trae `reason` en la raíz.

- **Rol distinto de `user` (C6, DP-126):** cancela en cualquier estado menos `canceled`. No controla el restaurante, porque la fila T09 no lo pide.
- **Comensal, rol `user` (sección 4, DP-126):** cancela solo un pedido `pending` o `confirmed` de una sesión de la que forma parte.
- **Efecto (C6, DP-77, DP-126):**
  - fija `status = canceled` y `canceledAt` (UTC, sin fracción);
  - guarda `reason`, o, si no viene o viene vacío, "El restaurante ha cancelado el pedido" para un rol distinto de `user` y "Cancelado por el cliente" para `user`;
  - recalcula `table_session.total` sin ese pedido;
  - **no revierte** `isPaid`, `quantityPaid` ni `amountPaid`.
- **Respuesta (DP-126):** **200** con el pedido, en la forma de DP-75.
- **Rechazos (DP-126):** id que no es entero o `reason` que no es texto, **400**; sin JWT, **401**; comensal fuera de la sesión del pedido, **403**; pedido inexistente, **404**; pedido ya `canceled`, o comensal con un pedido `in_kitchen`, **409**. Ninguno cambia el pedido ni `total`.

#### Scenario: El invitado de la mesa cancela su pedido confirmado y el total baja

- **GIVEN** un invitado unido a una mesa del restaurante, con dos pedidos `confirmed`, de 4500 y de 1500; la sesión tiene `total` `"6000.00"`
- **WHEN** el invitado llama `PUT /orders/<id del de 1500>/cancel` con su JWT y sin body
- **THEN** la réplica responde 200 con el pedido en `canceled`, `canceledAt` y `cancellationReason` "Cancelado por el cliente" (DP-126)
- **AND** la sesión queda con `total` `"4500.00"` (DP-77), y T05 sigue trayendo el pedido, en `canceled` (C3)
- **AND** la respuesta valida contra la entrada de T09 en `docs/api/openapi.yaml`

#### Scenario: El mozo cancela un pedido en cocina con `reason` en la raíz del body

- **GIVEN** un pedido `in_kitchen` de una mesa del restaurante, y un pedido `confirmed` de otra mesa
- **WHEN** el mozo cancela el primero con `{"reason": "Cancelada por el restaurante"}`, y el segundo sin body
- **THEN** la réplica responde 200 las dos veces, y `cancellationReason` queda "Cancelada por el restaurante" en el primero y "El restaurante ha cancelado el pedido" en el segundo (C6, DP-126)

#### Scenario: Cancelar no revierte lo pagado

- **GIVEN** una mesa saldada por T11, con su pedido `confirmed` marcado `isPaid`
- **WHEN** el mozo cancela ese pedido
- **THEN** la réplica responde 200, `total` baja a `"0.00"`, y el pedido sigue con `isPaid` verdadero y `paidAt`, y `amountPaid` no cambia (C6)

#### Scenario: T09 rechaza lo que el rol o el estado no permiten

- **WHEN** el invitado cancela un pedido `in_kitchen` de su sesión, un pedido de otra sesión y uno ya `canceled`
- **AND** el mozo cancela uno ya `canceled`, un id que no existe y un pedido `confirmed` con `{"reason": 5}`
- **THEN** la réplica responde 409, 403, 409, 409, 404 y 400, y ningún pedido ni `total` cambia (DP-126)

### Requirement: Contrato T11 · `POST /table-sessions/:id/add-payment`

Fuente: contexto, C8, C9, C10, fila T11, sección 3.3 (Redis), sección 4 ("Pago del pedido"), O2; DP-50, DP-53; `modelo-de-datos.md`, 2.4, 2.6 y 2.13. Huecos: DP-127, DP-128, DP-138 y DP-139.

La réplica SHALL atender `POST /table-sessions/:id/add-payment` con **J y `@Roles(admin, waiter, backoffice)` sin `RolesGuard`**, y sin chequeo de restaurante: **reproduce O2 a propósito** (DP-50). No es un fallo de la réplica: la app opera solo su restaurante, y SEG-c2 (TK-13) lo comprueba.

- **Cuerpo (C8, DP-127):** `{amount, noTipAmount}`. `noTipAmount` es opcional y vale `amount` si falta.
- **Efecto (C8, C10, DP-127, DP-139):** en una transacción que bloquea primero los pedidos de la sesión y después la sesión, en el mismo orden que T08 y T09:
  - `amountPaid += noTipAmount` y `tips += amount − noTipAmount`;
  - un `payment` con `amount`, `currency 'UYU'`, `method 'cash'`, `prepaid` falso y sin `userId`.
- **Mesa saldada (C8, C9, sección 4, DP-128):** si queda `amountPaid ≥ total − 0.01`:
  - marca `isPaid` y `paidAt` en los pedidos `confirmed` e `in_kitchen` de la sesión que no estaban pagados;
  - borra de Redis las solicitudes de la sesión, sin emitir ningún evento. Si Redis falla después de guardar el cobro, la réplica lo anota en su registro y responde igual 201: el cobro ya está escrito, y las solicitudes vencen solas (sección 3.3, DP-139).
- **Respuesta (DP-127):** **201** con la sesión: sus columnas, sin `users` ni `orders`.
- **Rechazos (C8, DP-127, DP-138):** id o cuerpo inválidos, un monto que no entra en `decimal(10,2)` (más de 99999999.99, también en `amountPaid` o `tips` después de sumar), o `noTipAmount` mayor que `total`, **400**. El cobro se controla contra el total de la mesa, no contra el saldo (0007, RA-5): un cobro que deja `amountPaid` por encima de `total` se acepta; sin JWT, **401**; sesión inexistente, **404**; sesión cerrada, **409**. Ninguno escribe nada.

#### Scenario: Un cobro manual con propina suma lo pagado y la propina por separado

- **GIVEN** un invitado unido a una mesa del restaurante, con un pedido `confirmed` de 5000, y un mozo del restaurante
- **WHEN** el mozo llama `POST /table-sessions/<id>/add-payment` con `{"amount": 2200, "noTipAmount": 2000}`
- **THEN** la réplica responde 201 con la sesión, `amountPaid` `"2000.00"` y `tips` `"200.00"`, sin `users` (DP-127)
- **AND** T07 trae un pago de `"2200.00"`, con `method` `cash` y `user` nulo (C10)
- **AND** el pedido sigue sin pagar, porque la mesa no quedó saldada (C8)
- **AND** la respuesta valida contra la entrada de T11 en `docs/api/openapi.yaml`

#### Scenario: Sin `noTipAmount`, todo el monto suma a lo pagado

- **WHEN** el mozo cobra `{"amount": 1000.5}` en la misma mesa
- **THEN** la sesión queda con `amountPaid` `"3000.50"` y `tips` sin cambios (DP-127)

#### Scenario: El cobro que salda la mesa marca los pedidos y borra las solicitudes sin evento

- **GIVEN** una mesa con un pedido `confirmed` y otro `in_kitchen`, una solicitud de cobro de esa sesión y otra de otra sesión del mismo restaurante en Redis, y `/sse/waiters` del restaurante abierto
- **WHEN** el mozo cobra justo el saldo
- **THEN** la réplica responde 201, y los dos pedidos quedan con `isPaid` verdadero y `paidAt` (C8, DP-128)
- **AND** T06 ya no trae la solicitud de la sesión y sigue trayendo la de la otra (C9, DP-128)
- **AND** el stream no recibe ningún evento (C9)

#### Scenario: Un saldo de $0,02 no deja la mesa saldada; uno de $0,01, sí

- **GIVEN** una mesa con `total` `"5000.00"` y `amountPaid` `"0.00"`
- **WHEN** el mozo cobra 4999.98
- **THEN** los pedidos siguen sin pagar; y con un cobro más de 0.01, quedan pagados (sección 4: saldada si `amountPaid ≥ total − 0.01`)

#### Scenario: T11 reproduce O2: un invitado y un mozo de otro restaurante también cobran

- **WHEN** un invitado, con su JWT, y el mozo de otro restaurante, con el suyo, cobran $1 cada uno en la mesa
- **THEN** la réplica responde 201 las dos veces y `amountPaid` sube $2: `@Roles` sin `RolesGuard` y sin chequeo de restaurante, a propósito (O2, DP-50)

#### Scenario: T11 controla el cobro contra el total, no contra el saldo (0007)

- **GIVEN** una mesa con `total` `"5000.00"` y `amountPaid` `"2000.00"`
- **WHEN** el mozo cobra `{"amount": 4000}`, que no supera el total pero sí el saldo
- **THEN** la réplica responde 201 y la sesión queda con `amountPaid` `"6000.00"`, por encima de `total`, con los pedidos pagados (C8, 0007, RA-5, DP-138)

#### Scenario: T11 rechaza un monto mayor que el total, un cuerpo inválido, un monto fuera de rango y una sesión cerrada o inexistente

- **WHEN** el mozo cobra `{"amount": 5000.01}` en una mesa de `total` `"5000.00"`, `{"amount": -1}`, `{"amount": 10, "noTipAmount": 11}`, `{"amount": "10"}`, `{"amount": 100000000, "noTipAmount": 0}`, un cobro en una sesión cerrada y uno en una sesión que no existe
- **THEN** la réplica responde 400, 400, 400, 400, 400, 409 y 404, nunca 500, y no cambia `amountPaid`, `tips` ni `payment` (C8, DP-127, DP-138)

#### Scenario: Cobros, envíos a cocina y cancelaciones a la vez sobre la misma mesa no terminan en 500

- **GIVEN** una mesa con varios pedidos `confirmed`
- **WHEN** a la vez, varios mozos cobran $1 cada uno, el mozo del restaurante manda a cocina un pedido, el invitado que lo pidió lo cancela y otro mozo cobra el saldo
- **THEN** ninguna respuesta es 500: los cobros responden 201, y de T08 y T09 sobre el mismo pedido uno responde 200 y el otro 409 (DP-139)
- **AND** `amountPaid` es la suma de los cobros aceptados, con un `payment` por cobro

### Requirement: Contrato T14 · `PATCH /table-sessions/close/:id`

Fuente: contexto, C9, C13, fila T14, sección 3.3 (Redis), sección 4 ("Mesa y sesión"), O3; DP-50, DP-53, DP-54; `modelo-de-datos.md`, 2.3 y 2.4. Huecos: DP-128 y DP-129.

La réplica SHALL atender `PATCH /table-sessions/close/:id` **sin guard**: **reproduce O3 a propósito** (DP-50). Cualquiera cierra cualquier sesión, sin JWT.

- **Efecto (C13, DP-129):**
  - `closedAt` = ahora;
  - la mesa de la sesión queda con `isBusy = false` y `activeSessionId = null`;
  - se borran de Redis las solicitudes de la sesión, sin evento (C9, 3.3, DP-128).
- **Sesión ya cerrada (C13):** reescribe `closedAt` y libera la mesa **aunque tenga otra sesión activa**. Se reproduce a propósito.
- **Respuesta (DP-129):** **200** con la sesión: sus columnas, sin `users` ni `orders`.
- **Rechazos (DP-129):** id que no es entero, **400**; sesión inexistente, **404**.

#### Scenario: T14 cierra la sesión, libera la mesa y borra sus solicitudes

- **GIVEN** un invitado unido a una mesa del restaurante, con una solicitud de cobro de esa sesión en Redis
- **WHEN** se llama `PATCH /table-sessions/close/<id>` **sin `Authorization`**
- **THEN** la réplica responde 200 con la sesión y `closedAt` (DP-129)
- **AND** la mesa queda con `isBusy` falso y `activeSessionId` nulo, T05 ya no la trae, y T06 ya no trae la solicitud (C9)
- **AND** la respuesta valida contra la entrada de T14 en `docs/api/openapi.yaml`

#### Scenario: Volver a cerrar una sesión cerrada libera la mesa aunque tenga otra sesión activa (C13)

- **GIVEN** la sesión cerrada del scenario anterior, y un invitado que vuelve a ocupar la misma mesa, con una sesión nueva
- **WHEN** se cierra otra vez la sesión vieja
- **THEN** la réplica responde 200 y reescribe su `closedAt`
- **AND** la mesa queda con `isBusy` falso y `activeSessionId` nulo, aunque la sesión nueva sigue con `closedAt` nulo: se reproduce a propósito (C13, DP-50)

#### Scenario: T14 rechaza un id inválido o inexistente

- **WHEN** se cierra un id que no es entero y uno que no existe
- **THEN** la réplica responde 400 y 404, sin cambiar ninguna mesa (DP-129)

### Requirement: Contrato `PUT /table-sessions/:id/request-help`

Fuente: contexto, sección 4 ("Mesa y sesión": "El comensal pone `table_session.requestingHelp` en `true`… El flag no se puede volver a `false` (O1)"), O1; DP-50, DP-53, DP-54; componentes.md, sección 3 (ESC-4). Huecos: DP-130.

La réplica SHALL atender `PUT /table-sessions/:id/request-help` con **J**, para un usuario de la sesión, y SHALL poner `requestingHelp` en `true`. Ningún endpoint lo vuelve a `false`: **reproduce O1 a propósito** en la parte que la réplica construye (DP-50, DP-54). La réplica no tiene `/attend`.

- **Cuerpo (DP-130):** no lee body.
- **Respuesta (DP-130):** **200** con la sesión: sus columnas, sin `users` ni `orders`. Volver a pedir ayuda deja la sesión igual.
- **Rechazos (DP-130), en este orden:** id que no es entero, **400**; sin JWT, **401**; sesión inexistente, **404**; sesión cerrada, **409**; usuario que no está en la sesión, con cualquier rol, **403**. Ninguno cambia la sesión.

#### Scenario: El invitado unido a la mesa pide ayuda y T05 lo muestra

- **GIVEN** un invitado unido a una mesa del restaurante y un mozo del restaurante
- **WHEN** el invitado llama `PUT /table-sessions/<id>/request-help` con su JWT y sin body
- **THEN** la réplica responde 200 con la sesión y `requestingHelp` verdadero, sin `users` (DP-130)
- **AND** T05 del mozo trae esa sesión con `requestingHelp` en `true`
- **AND** la respuesta valida contra la entrada de `request-help` en `docs/api/openapi.yaml`

#### Scenario: `request-help` rechaza a quien no está en la sesión, una sesión cerrada o inexistente

- **WHEN** otro invitado que no se unió a la mesa pide ayuda en esa sesión, el mozo del restaurante también, se pide ayuda en una sesión cerrada por T14 y en un id que no existe
- **THEN** la réplica responde 403, 403, 409 y 404, y `requestingHelp` no cambia en ninguna sesión (DP-130)

### Requirement: SEG-c1 · O1: la ayuda no se apaga

La réplica SHALL dejar `requestingHelp` en `true` después de un pedido de ayuda, y un segundo pedido SHALL dejar la sesión igual que el primero: **se reproduce O1 a propósito** (DP-50), en la parte que la réplica construye (DP-54): T05 y `request-help`, sin `/attend`.

Criterio heredado, copiado tal cual de [seguridad.md](../../../../../docs/architecture/seguridad.md#43-criterios-nuevos) (DP-08).

> **SEG-c1 · O1: la ayuda no se apaga** (O1; RA-1)
>
> - **Dado** que el simulador pidió ayuda en una mesa del restaurante 1 (ESC-4)
> - **Cuando**, desde la máquina, se consultan las mesas activas (T05) con el JWT del primer mozo del restaurante 1
> - **Entonces** esa sesión trae `requestingHelp` en `true`
> - **Y** si el simulador vuelve a pedir ayuda en la misma sesión, T05 devuelve esa sesión igual que antes: nada distingue el segundo pedido del primero

#### Scenario: SEG-c1 · O1: la ayuda no se apaga, y el segundo pedido no se distingue del primero

- **GIVEN** la réplica con sus datos iniciales, y un invitado que ocupó una mesa libre del restaurante 1 y pidió ayuda, con las mismas peticiones que ESC-1 y ESC-4 (`/auth/guest`, `/join`, `PUT /table-sessions/:id/request-help`; DP-136)
- **WHEN** se llama T05 del restaurante 1 con el JWT del primer mozo del restaurante 1 (`userId` 1), firmado por la prueba (DP-15)
- **THEN** la sesión de esa mesa trae `requestingHelp` en `true`
- **AND** después de que el mismo invitado vuelve a pedir ayuda en la misma sesión, T05 devuelve esa `activeSession` igual, campo por campo, que antes del segundo pedido
- **AND** la prueba deja la mesa libre y borra lo que creó (DP-136), y, con `EVIDENCIA_DIR` definida, guarda sus peticiones y respuestas en `docs/evidencias/tk-08/seg-c1.md`, sin JWT

### Requirement: SEG-c3 · O3: cerrar una sesión sin JWT

La réplica SHALL cerrar una sesión con `PATCH /table-sessions/close/:id` sin JWT: **se reproduce O3 a propósito** (DP-50), en la parte que la app usa (DP-54).

Criterio heredado, copiado tal cual de [seguridad.md](../../../../../docs/architecture/seguridad.md#43-criterios-nuevos) (DP-08).

> **SEG-c3 · O3: cerrar una sesión sin JWT** (O3; RA-3)
>
> - **Dado** que el simulador ocupó una mesa del restaurante 1 (ESC-1)
> - **Cuando**, desde la máquina y sin JWT, se llama a `PATCH /table-sessions/close/:id` de esa sesión
> - **Entonces** la réplica cierra la sesión: T05, consultado con el JWT del primer mozo del restaurante 1, deja de traer esa mesa

#### Scenario: SEG-c3 · O3: una sesión se cierra sin JWT

- **GIVEN** la réplica con sus datos iniciales, y un invitado que ocupó una mesa libre del restaurante 1 con las mismas peticiones que ESC-1 (DP-136); T05 del primer mozo del restaurante 1 trae esa mesa
- **WHEN** se llama `PATCH /table-sessions/close/<id de la sesión>` sin `Authorization`
- **THEN** la réplica responde con éxito, y T05 del restaurante 1, con el JWT del primer mozo, deja de traer esa mesa
- **AND** la prueba borra lo que creó, y, con `EVIDENCIA_DIR` definida, guarda sus peticiones y respuestas en `docs/evidencias/tk-08/seg-c3.md`, sin JWT

### Requirement: SEG-c4 · O4: emails y credenciales del restaurante en las mesas activas

T05 SHALL devolver la fila completa del restaurante 1, con sus tokens de MercadoPago, en `users[].restaurant` y en `orders[].user.restaurant` de una mesa con un usuario que tiene ese restaurante, y los emails de los comensales: **se reproduce O4 a propósito** (DP-50).

Criterio heredado, copiado tal cual de [seguridad.md](../../../../../docs/architecture/seguridad.md#43-criterios-nuevos) (DP-08).

> **SEG-c4 · O4: emails y credenciales del restaurante en las mesas activas** (O4; RA-4)
>
> - **Dado** que los datos iniciales le dan al restaurante 1 valores de mentira de `mercadoPagoToken` y `mercadoPagoRefreshToken` (PR-2)
> - **Y** el simulador ocupa una mesa del restaurante 1 y confirma un pedido con un usuario que tiene asignado el restaurante 1, y otra mesa con un comensal sin restaurante
> - **Cuando**, desde la máquina, se llama a T05 con el JWT del primer mozo del restaurante 1
> - **Entonces** la respuesta trae, en `users[].restaurant` y en `orders[].user.restaurant` de la primera mesa, la fila del restaurante 1 con los dos tokens
> - **Y** trae los emails de los comensales de las dos mesas

#### Scenario: SEG-c4 · O4: T05 trae los tokens del restaurante 1 y los emails de los comensales

- **GIVEN** la réplica con sus datos iniciales, con los tokens `FALSO-NO-ES-MERCADOPAGO-` del restaurante 1
- **AND** una mesa libre del restaurante 1 ocupada por un invitado con `/join`; la prueba inserta en `table_session_users_user` la fila de `waiterapp.usuario.r1@example.com` (id 4, rol `user`, restaurante 1), porque `/join` lo rechaza (DP-83, DP-131)
- **AND** ese usuario crea y confirma un pedido con `POST /orders` y `confirm`, con un JWT firmado por la prueba (DP-15)
- **AND** otra mesa libre del restaurante 1 ocupada por `waiterapp.comensal@example.com` (id 5, sin restaurante) con `/join`
- **WHEN** se llama T05 del restaurante 1 con el JWT del primer mozo del restaurante 1
- **THEN** en la primera mesa, `users[]` del usuario 4 y `orders[].user` de su pedido traen `restaurant` con `mercadoPagoToken` y `mercadoPagoRefreshToken` del restaurante 1
- **AND** la respuesta trae los emails de los comensales de las dos mesas: el del invitado, `waiterapp.usuario.r1@example.com` y `waiterapp.comensal@example.com`
- **AND** la prueba deja las mesas libres y borra lo que creó y lo que sembró, y, con `EVIDENCIA_DIR` definida, guarda sus peticiones y respuestas en `docs/evidencias/tk-08/seg-c4.md`, sin JWT

### Requirement: La evidencia de SEG-c1, SEG-c3 y SEG-c4 solo tiene datos sintéticos

Las pruebas de SEG-c1, SEG-c3 y SEG-c4 SHALL guardar, con `EVIDENCIA_DIR` definida, las peticiones y respuestas de su corrida, y la evidencia SHALL tener solo datos sintéticos (PR-2), sin JWT ni contraseñas.

Origen: Definition of Done propia de TK-08 ("La evidencia de SEG-c1, SEG-c3 y SEG-c4 queda guardada, con solo datos sintéticos (PR-2)") y seguridad.md, sección 4.2 ("Evidencia").

#### Scenario: La evidencia guardada no tiene JWT, contraseñas ni datos de fuera de los datos iniciales

- **GIVEN** los archivos de evidencia versionados en el repo, que dejó una corrida de la suite con `EVIDENCIA_DIR` definida
- **WHEN** la prueba lee `docs/evidencias/tk-08/seg-c1.md`, `seg-c3.md` y `seg-c4.md` del repo montado (corre también en la CI, sin depender del orden de la suite)
- **THEN** cada uno tiene cada petición (método, ruta y cuerpo) y su respuesta (código y cuerpo), y donde iba un JWT dice `[jwt]`
- **AND** no tienen ningún `eyJ…`, todos los emails son de `example.com` y los tokens de MercadoPago empiezan con `FALSO-NO-ES-MERCADOPAGO-`
