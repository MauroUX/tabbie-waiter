# contrato-replica Specification

## Purpose

El contrato HTTP y de eventos que atiende la réplica, tomado del contexto (`docs/context/panel-mozos-actual.md`) sin cambiar rutas, cuerpos ni eventos (DP-49). Cada entrada dice de qué fila sale y qué deja abierto el contexto; la app se apoya en él para pasar al backend real cambiando solo la URL base (0010).

**Huecos.** Lo que el contexto no fija lo decide el humano y queda como DP en `docs/backlog/tickets/README.md`; cada entrada cita la suya. Ningún test se escribe sobre un hueco abierto.

## Requirements

### Requirement: Contrato T01 · `POST /auth/login`

Fuente: contexto, C1, T01, sección 0 ("Convenciones del backend"), 3.3 (`access_token`) y 3.1 (#1); `modelo-de-datos.md`, 2.2 y sección 4; `infraestructura.md`, sección 5 (`USE_FIREBASE`, `JWT_*`); DP-43.

La réplica SHALL atender `POST /auth/login` **sin guards** (público), con el body `{firebaseIdToken}`.

- Con `USE_FIREBASE` activada, SHALL verificar el ID token con Firebase Admin, buscar el `user` por el `email` del token y, si no existe, insertarlo con rol `user` y sin restaurante. SHALL responder con un JWT propio en `access_token`, firmado con `JWT_SECRET`, que vence a los `JWT_EXPIRATION_WAITERS` (16 h por defecto) si el rol es `waiter` y a los `JWT_EXPIRATION` en los demás casos, y con `user.role` y `user.restaurantId`; un usuario sin restaurante recibe `restaurantId: "-1"`.
- No hay endpoint de renovación (C1).
- **Éxito (DP-55):** 201.
- **Cuerpo de la respuesta (DP-56):** `{"access_token": "<jwt>", "user": {"id", "email", "name", "role", "restaurantId"}}`, con `restaurantId` string y `"-1"` sin restaurante.
- **JWT propio (DP-57):** HS256 con `JWT_SECRET`, claims `{userId, role, iat, exp}`.
- **Errores (DP-58):** un body sin `firebaseIdToken`, un ID token inválido o vencido, o un ID token sin `email` responden 401, con un mensaje que nombra el motivo y sin JWT. El caso del ID token sin `email` necesita un ID token válido de una cuenta de Firebase, así que se prueba en TK-02, que crea las cuentas (DP-15).
- **Sin Firebase (DP-59):** con `USE_FIREBASE` desactivada responde 503, con el mensaje "Firebase desactivado (USE_FIREBASE)" y sin JWT.

#### Scenario: T01 es público

- **WHEN** se llama `POST /auth/login` sin encabezado `Authorization`, con un body `{firebaseIdToken}` cualquiera
- **THEN** la respuesta no es 401 por falta de JWT propio: con `USE_FIREBASE` desactivada es 503 (DP-59)

#### Scenario: T01 con `USE_FIREBASE` desactivada

- **GIVEN** la réplica arrancada con `USE_FIREBASE` desactivada y sin ninguna variable `FIREBASE_*`
- **WHEN** se llama `POST /auth/login` con un body `{firebaseIdToken}`
- **THEN** la réplica responde 503 con el mensaje "Firebase desactivado (USE_FIREBASE)", sin emitir ningún JWT (DP-59)
- **AND** la respuesta valida contra la entrada de T01 en `docs/api/openapi.yaml`

#### Scenario: T01 rechaza un ID token inválido (local, con Firebase)

- **GIVEN** la réplica arrancada con `USE_FIREBASE` activada y las credenciales del archivo local de variables
- **WHEN** se llama `POST /auth/login` con un `firebaseIdToken` que no es un ID token de Firebase
- **THEN** la réplica responde 401, sin emitir ningún JWT y sin insertar ninguna fila en `user` (DP-58)
- Esta prueba se marca **local**: no corre en la CI (DP-43), y su evidencia va en el PR.

#### Scenario: T01 rechaza un body sin `firebaseIdToken` (local, con Firebase)

- **GIVEN** la réplica arrancada con `USE_FIREBASE` activada y las credenciales del archivo local de variables
- **WHEN** se llama `POST /auth/login` con un body sin `firebaseIdToken`
- **THEN** la réplica responde 401 con un mensaje que nombra el campo, sin emitir ningún JWT y sin insertar ninguna fila en `user` (DP-58)
- Esta prueba se marca **local**: no corre en la CI (DP-43), y su evidencia va en el PR.

#### Scenario: T01 rechaza un ID token válido sin `email` (local, con Firebase; DP-58)

- **GIVEN** la réplica arrancada con `USE_FIREBASE` activada y las credenciales del archivo local de variables
- **AND** un ID token válido, emitido por el proyecto de Firebase de Tabbie, de una cuenta que no tiene `email`: la prueba firma un custom token con la cuenta de servicio, para el uid fijo `waiterapp-dp58-sin-email`, y lo canjea con REST `accounts:signInWithCustomToken`
- **WHEN** se llama `POST /auth/login` con ese `firebaseIdToken`
- **THEN** la réplica responde 401 con un mensaje que nombra el `email` que falta, sin emitir ningún JWT y sin insertar ninguna fila en `user` (DP-58)
- Lo prueba TK-02 porque necesita un ID token válido de una cuenta de Firebase (DP-15, DP-58). T01 ya lo cumple desde TK-01, así que el test nace en verde: su rojo se comprueba por mutación. El canje crea en Firebase, una sola vez, la cuenta sin email de ese uid. Esta prueba se marca **local**: no corre en la CI (DP-43), y su evidencia va en el PR.

### Requirement: Contrato de los guards (`JwtAuthGuard` y `RolesGuard`)

Fuente: contexto, sección 0 ("Convenciones del backend"), sección 2 (columna "Guards y roles"), sección 5 y C1; DP-15.

- `JwtAuthGuard` SHALL tomar el JWT del encabezado `Authorization: Bearer` y, si no está, del query param `?token=`; SHALL verificar la firma con `JWT_SECRET` y el vencimiento, y cargar `user` con su `restaurant` por el `userId` del token. Sin JWT, con un JWT vencido o con una firma inválida, SHALL responder 401.
- Un JWT bien firmado cuyo `userId` no está en `user` responde 401 (DP-57).
- `RolesGuard` SHALL aplicar `@Roles(...)` solo en las rutas que lo nombran en `@UseGuards`; un `@Roles` sin `RolesGuard` no restringe (O2, a propósito, DP-50). Con un rol que no está en la lista, SHALL rechazar.
- Cuando `RolesGuard` rechaza un rol, responde 403 (DP-61).

#### Scenario: JWT por encabezado o por query param

- **GIVEN** un mozo insertado en MySQL con su restaurante, y un JWT firmado con el `JWT_SECRET` de la réplica para su `userId` (DP-15)
- **WHEN** se llama una ruta con "J" (T05) con el JWT en `Authorization: Bearer`, y otra vez con el JWT solo en `?token=`
- **THEN** las dos llamadas pasan el guard

#### Scenario: Sin JWT, vencido o con otra firma

- **WHEN** se llama una ruta con "J" (T05 y el stream) sin JWT, con un JWT vencido, o con un JWT firmado con otro secreto
- **AND** otra vez con un JWT bien firmado de un `userId` que no está en `user`
- **THEN** la réplica responde 401 en cada caso (DP-57)

### Requirement: Contrato T05 · `GET /restaurants/:id/tables/active`

Fuente: contexto, C3, T05, 3.1 (#4), sección 4 ("Mesa y sesión"), sección 6 y O4; `modelo-de-datos.md`, 2.1 a 2.12 y sección 4.

La réplica SHALL atender `GET /restaurants/:id/tables/active` con **J + R**, roles `admin`, `backoffice` y `waiter`, y el chequeo de restaurante: SHALL rechazar solo si el usuario tiene un restaurante y es distinto de `:id`.

SHALL devolver las mesas ocupadas del restaurante `:id`: las que tienen `isBusy = true` y `activeSessionId` apuntando a una `table_session` con `closedAt` nulo. Cada una SHALL traer:

- el restaurante de la mesa (`table.restaurant`), con los umbrales `yellowTicketSeconds`, `redTicketSeconds` y `redPulseTicketSeconds`;
- la sesión activa, con `createdAt`, `total`, `amountPaid`, `tips` y `requestingHelp`;
- los usuarios de la sesión (`table_session_users_user`), cada uno con su `restaurant` (eager);
- los pedidos de la sesión, **sin** los `pending` y **con** los `canceled`, cada uno con su `user` (con su `restaurant`) y el árbol de ítems: `items` → `product` y `selectedOptions` → `productOption` y `values`.

Los `decimal` SHALL llegar como string (`"1250.00"`) y `mercadoPagoUserId` también; las fechas, en UTC (`modelo-de-datos.md`, sección 4).

**O4, reproducido a propósito (DP-50):** las filas de `restaurant` que llegan dentro de `users[]`, de `orders[].user` y de la mesa SHALL venir completas, con `mercadoPagoToken` y `mercadoPagoRefreshToken`, y los usuarios SHALL venir con su `email`, sin ninguna serialización que los excluya. En `docs/api/openapi.yaml` esos campos SHALL llevar `x-sensitive: true`. La comprobación de O4 como hueco de seguridad (SEG-c4) es de TK-13.

- **Forma del JSON (DP-60):** un arreglo de mesas ocupadas por `number` ascendente. Cada mesa trae sus columnas, `restaurant` y `activeSession` con sus columnas, `users[]` y `orders[]` por `createdAt` ascendente; cada pedido trae `user` e `items[]`, y cada ítem `product` y `selectedOptions[]` con `productOption` y `values[]`. Una mesa sin pedidos trae `orders: []`; sin mesas ocupadas, `[]`.
- **Rechazos (DP-61):** 403 si el restaurante no coincide o si el rol no está en la lista.

#### Scenario: T05 devuelve las mesas ocupadas del restaurante del mozo

- **GIVEN** un restaurante con una mesa ocupada (sesión activa con un comensal y pedidos `pending`, `confirmed`, `in_kitchen` y `canceled`, con producto, opción y valor) y una mesa libre, y un mozo de ese restaurante con su JWT, todo insertado por la prueba
- **WHEN** el mozo llama `GET /restaurants/<su restaurante>/tables/active`
- **THEN** la réplica responde 200 con un arreglo con solo la mesa ocupada (DP-60), con su `restaurant` y sus umbrales, la sesión activa con `createdAt`, `total`, `amountPaid`, `tips` y `requestingHelp`, sus usuarios y sus pedidos `confirmed`, `in_kitchen` y `canceled`, sin el `pending`, cada uno con su árbol de ítems
- **AND** `total`, `amountPaid`, `tips` y los `price` llegan como string
- **AND** la respuesta valida contra la entrada de T05 en `docs/api/openapi.yaml`

#### Scenario: T05 trae los campos de O4 a propósito

- **GIVEN** la mesa ocupada del scenario anterior, con un usuario de la sesión que tiene restaurante
- **WHEN** el mozo llama T05
- **THEN** el `restaurant` de ese usuario y el de la mesa traen `mercadoPagoToken` y `mercadoPagoRefreshToken`, y los usuarios traen `email` (O4, reproducido a propósito, DP-50)
- **AND** en `docs/api/openapi.yaml` esos campos llevan `x-sensitive: true`

#### Scenario: T05 rechaza otro restaurante

- **GIVEN** un mozo del restaurante A con su JWT, y un restaurante B
- **WHEN** el mozo llama `GET /restaurants/<B>/tables/active`
- **THEN** la réplica responde 403, sin datos de B (DP-61)

#### Scenario: T05 rechaza un rol que no está en `@Roles`

- **GIVEN** un usuario con rol `user` y su JWT
- **WHEN** llama `GET /restaurants/:id/tables/active`
- **THEN** la réplica responde 403 (DP-61)

#### Scenario: T05 sin mesas ocupadas

- **GIVEN** un restaurante sin mesas ocupadas y un mozo de ese restaurante con su JWT
- **WHEN** el mozo llama T05
- **THEN** la réplica responde 200 con `[]` (DP-60)

### Requirement: Contrato del stream `GET /sse/waiters`

Fuente: contexto, T16, T17, 3.1 ("Streams y eventos SSE"), 3.3 ("Memoria del proceso"), sección 5, C4 y C9; 0008; DP-53.

La réplica SHALL atender `GET /sse/waiters` con **J**, sin roles, como un stream de eventos (`text/event-stream`) del restaurante del usuario. SHALL alimentarlo con un `Subject` por restaurante en la memoria del proceso: todo evento llega a todos los suscriptores de ese restaurante, sin heartbeat ni replay, y un evento sin suscriptores se pierde. SHALL aceptar el JWT en el encabezado `Authorization: Bearer` (0008) o en `?token=`, y con un JWT vencido SHALL responder 401 **antes** de abrir el stream. Con un JWT válido de un usuario sin restaurante SHALL responder 403, también antes de abrirlo (DP-64); la app no llega a ese caso.

Los eventos que lleva, y su `data` tal como la fija el contexto, los emiten los endpoints de cada ticket (DP-53):

| Evento | `data` | Lo emite | Ticket |
|---|---|---|---|
| `order-confirmed-notification` | `{"body":"<JSON en string>"}` con `{orderId, tableNumber, tableSessionId, restaurantId, confirmedAt}` (C4; tipos y formato en DP-78) | `PUT /orders/:id/confirm` | TK-03 |
| `in-person-payment-request` | la solicitud de cobro guardada en Redis (contexto, 3.3; DP-79) | `POST /payments/in-person-request` | TK-03 |
| `in-person-payment-request-deleted` | `{requestId, restaurantId}` (C9) | `DELETE /payments/in-person-requests/:requestId` (T13) | TK-13 |

Los tres eventos SHALL tener su esquema en `components.schemas` de `docs/api/openapi.yaml`, y la descripción del stream SHALL nombrarlos: los dos de TK-03 y el de TK-13 (`EventoSolicitudEliminada`, DP-160).

#### Scenario: El stream abre con el JWT en el encabezado

- **GIVEN** un mozo insertado con su restaurante y su JWT
- **WHEN** abre `GET /sse/waiters` con `Authorization: Bearer <jwt>`
- **THEN** la réplica responde 200 con `Content-Type: text/event-stream` y deja la conexión abierta hasta que la prueba la corta

#### Scenario: El stream responde 401 con un JWT vencido antes de abrirse

- **GIVEN** un JWT del mismo mozo, firmado con el `JWT_SECRET` de la réplica y ya vencido
- **WHEN** abre `GET /sse/waiters` con ese JWT en el encabezado
- **THEN** la réplica responde 401 y no abre el stream: no llega ningún `Content-Type: text/event-stream`

#### Scenario: El stream responde 403 a un usuario sin restaurante (DP-64)

- **GIVEN** un usuario con rol `user` y sin restaurante, insertado por la prueba, y un JWT vigente para su `userId`
- **WHEN** abre `GET /sse/waiters` con ese JWT en el encabezado
- **THEN** la réplica responde 403 con un mensaje que dice que el usuario no tiene restaurante, y no abre el stream: no llega ningún `Content-Type: text/event-stream`

#### Scenario: Los esquemas de T16 y T17 están en el OpenAPI

- **WHEN** se lee `docs/api/openapi.yaml`
- **THEN** `components.schemas` tiene el esquema de `order-confirmed-notification` (con `body` string y el esquema de su JSON de adentro) y el de `in-person-payment-request`, y la descripción de `GET /sse/waiters` nombra los dos eventos

### Requirement: Contrato `POST /auth/guest` (la ruta de T02)

Fuente: contexto, C2, T02 y su nota, sección 0 ("Roles"), "Endpoints del comensal que usa el simulador"; DP-17, DP-49, DP-53; `modelo-de-datos.md`, 2.2.

La réplica SHALL atender `POST /auth/guest` **sin guards** (público) y sin Firebase, con el body `{guestId}`, y SHALL responder con un JWT propio de invitado con rol `user`, firmado con `JWT_SECRET` y los claims de DP-57, que vence a los `JWT_EXPIRATION`. La app no usa esta ruta: la usa el simulador (C2, DP-49).

- **Fila del invitado (DP-72):** inserta una fila `user` con `isGuest = true`, rol `user`, sin restaurante, `name` nulo y email `invitado.<guestId>@example.com`, o reusa la de ese `guestId`. El JWT lleva su `userId`, así pasa `JwtAuthGuard` (DP-57). Diverge de la nota de T02 ("sin acceder a la base") en una ruta que la app no usa (DP-48).
- **Cuerpo y respuesta (DP-73):** `guestId` es un string de 1 a 64 caracteres `[A-Za-z0-9-]`. Éxito: **201** con `{"access_token": "<jwt>", "user": {"id", "email", "name", "role": "user", "restaurantId": "-1"}}`, la forma de T01 (DP-56). `access_token` lleva `x-sensitive: true`.
- **Rechazos (DP-73):** sin `guestId` o con otro formato, **400** con un mensaje que nombra el campo, sin JWT y sin fila nueva.

#### Scenario: `/auth/guest` devuelve un JWT de invitado sin Firebase

- **GIVEN** la réplica arrancada con `USE_FIREBASE` desactivada
- **WHEN** se llama `POST /auth/guest` sin `Authorization`, con un `guestId` generado por la prueba
- **THEN** la réplica responde 201 con `access_token` y `user` con rol `user` y `restaurantId` `"-1"` (DP-73)
- **AND** en `user` hay una fila con ese `id`, `isGuest` verdadero, rol `user`, sin restaurante y el email `invitado.<guestId>@example.com` (DP-72)
- **AND** el JWT es HS256 con `JWT_SECRET` y claims `{userId, role, iat, exp}` (DP-57), y pasa `JwtAuthGuard` en una ruta con "J"
- **AND** la respuesta valida contra la entrada de `/auth/guest` en `docs/api/openapi.yaml`, con `access_token` marcado `x-sensitive: true`

#### Scenario: El mismo `guestId` vuelve a ser el mismo invitado

- **GIVEN** un `guestId` que ya entró por `/auth/guest`
- **WHEN** se llama `POST /auth/guest` otra vez con ese `guestId`
- **THEN** la réplica responde 201 con el mismo `user.id`, y en `user` sigue habiendo una sola fila con ese email (DP-72)

#### Scenario: `/auth/guest` rechaza un `guestId` ausente o inválido

- **WHEN** se llama `POST /auth/guest` con un body sin `guestId`, y otra vez con un `guestId` que tiene `@`
- **THEN** la réplica responde 400 las dos veces, con un mensaje que nombra `guestId`, sin `access_token` y sin insertar ninguna fila en `user` (DP-73)

### Requirement: Contrato `POST /table-sessions/join/restaurant/:restaurantId/table/:tableNumber`

Fuente: contexto, "Endpoints del comensal que usa el simulador", sección 4 ("Mesa y sesión"); DP-18, DP-53; `modelo-de-datos.md`, 2.3 a 2.5; walking-skeleton.md, 6.1 ("Unirse a la mesa y autenticar al comensal").

La réplica SHALL atender `POST /table-sessions/join/restaurant/:restaurantId/table/:tableNumber` **sin guard**, con el comensal en el body. El comensal SHALL quedar en la sesión activa de la mesa `tableNumber` del restaurante `restaurantId`, y la mesa SHALL quedar activa: `isBusy = true` y `activeSessionId` apuntando a una `table_session` con `closedAt` nulo.

- **Cuerpo (DP-74):** `{userId}`, el `user.id` que devolvió `/auth/guest`.
- **Mesa libre o ocupada (DP-74):** si la mesa está libre, crea la `table_session` y la activa; si está ocupada, suma al comensal a la sesión activa, sin duplicarlo. Dos comensales a la vez no abren dos sesiones, y el mismo comensal dos veces a la vez queda una sola vez.
- **Solo comensales (DP-83):** el `userId` tiene que ser de rol `user` y sin restaurante; con otro usuario, **403**, sin tocar la mesa.
- **Respuesta (DP-74):** **201** con la sesión: sus columnas y `users[]`, cada uno con sus columnas y su `restaurant`, como `activeSession` en T05.
- **Rechazos (DP-74):** body sin `userId` entero, **400**; restaurante, mesa o usuario inexistente, **404**. Ninguno abre una sesión.

#### Scenario: Riesgo técnico · un invitado se une a una mesa libre y la mesa aparece en T05

- **GIVEN** un restaurante con una mesa libre y un mozo de ese restaurante con su JWT, insertados por la prueba
- **AND** un invitado que entró con `POST /auth/guest`
- **WHEN** el invitado llama `POST /table-sessions/join/restaurant/<restaurante>/table/<número>` **sin `Authorization`**, con `{userId}` en el body
- **THEN** la réplica responde 201 con la sesión, sus columnas y `users[]` con el invitado (DP-74)
- **AND** la mesa queda con `isBusy` verdadero y `activeSessionId` apuntando a esa sesión, con `closedAt` nulo
- **AND** el mozo llama T05 y la mesa aparece con esa sesión activa y el invitado en `users[]`
- **AND** la respuesta valida contra la entrada de `/join` en `docs/api/openapi.yaml`

#### Scenario: Un segundo comensal se suma a la misma sesión

- **GIVEN** la mesa ocupada del scenario anterior y otro invitado
- **WHEN** el segundo invitado se une a la misma mesa, y el primero vuelve a unirse
- **THEN** la réplica responde 201 las dos veces con la misma sesión, sin abrir otra, y `users[]` trae a los dos invitados una sola vez cada uno (DP-74)

#### Scenario: `/join` rechaza una mesa, un restaurante o un comensal que no existen

- **WHEN** se llama `/join` con un número de mesa que no existe en el restaurante, con un `restaurantId` que no existe, con un `userId` que no está en `user`, y con un body sin `userId`
- **THEN** la réplica responde 404, 404, 404 y 400, con un mensaje que nombra lo que falta, y no crea ninguna `table_session` ni cambia la mesa (DP-74)

#### Scenario: Dos comensales que se unen a la vez quedan en una sola sesión

- **GIVEN** un restaurante con una mesa libre y dos invitados, insertados o creados por la prueba
- **WHEN** los dos invitados llaman `/join` a la misma mesa al mismo tiempo, y en otra mesa libre el mismo invitado llama `/join` dos veces al mismo tiempo; cada caso se repite 10 veces sobre una mesa libre nueva
- **THEN** en cada repetición todas las llamadas responden 201, la mesa queda con una sola `table_session` abierta, su `activeSessionId` apunta a ella y `users[]` trae a cada invitado una sola vez (DP-74)

#### Scenario: `/join` rechaza a quien no es un comensal

- **GIVEN** un restaurante con una mesa libre, un mozo de ese restaurante y un usuario con rol `user` y ese restaurante, insertados por la prueba
- **WHEN** se llama `/join` sin `Authorization` con el `userId` del mozo, y otra vez con el del usuario con restaurante
- **THEN** la réplica responde 403 las dos veces, con un mensaje que dice que solo se unen comensales, sin email ni restaurante en la respuesta, y no crea ninguna `table_session` ni cambia la mesa (DP-83)

### Requirement: Contrato `POST /orders`

Fuente: contexto, sección 4 (tabla de transiciones: "→ `pending`") y C3; DP-53; `modelo-de-datos.md`, 2.6 a 2.12.

La réplica SHALL atender `POST /orders` y crear el pedido en estado `pending`, con su árbol de ítems. Un pedido `pending` no SHALL aparecer en T05 ni contar en `table_session.total` (contexto, sección 4).

- **Guards y cuerpo (DP-75):** **J**, sin roles. Body `{tableSessionId, items: [{productId, quantity, note?, selectedOptions?: [{productOptionId, valueIds: []}]}]}`. El `userId` sale del JWT; el `restaurantId`, de la mesa de la sesión.
- **Respuesta (DP-75):** **201** con el pedido: sus columnas e `items[]` con `product` y `selectedOptions[]` con `productOption` y `values[]`, sin `user`.
- **Rechazos (DP-75, DP-87):** **400** si no hay ítems, si una cantidad no es un entero entre 1 y 2147483647, si un producto no existe o es de otro restaurante, si una opción no es del producto o un valor no es de la opción; **404** si la sesión no existe; **409** si está cerrada; **403** si el comensal no está en la sesión; **401** sin JWT. Ninguno crea el pedido.

#### Scenario: `POST /orders` crea un pedido `pending` con su árbol de ítems

- **GIVEN** un invitado unido a una mesa de un restaurante con un producto que tiene una opción y sus valores, insertados por la prueba
- **WHEN** el invitado llama `POST /orders` con su JWT, la sesión y dos ítems, uno con la opción y un valor elegidos
- **THEN** la réplica responde 201 con el pedido en `pending`, su `userId`, el `restaurantId` de la mesa y el árbol de ítems con el producto, la opción y el valor (DP-75)
- **AND** el pedido, sus líneas y la opción elegida están en `order`, `order_product_details`, `order_product_option` y la intermedia de valores
- **AND** el mozo del restaurante llama T05 y la mesa no muestra el pedido, y `total` sigue en `"0.00"`
- **AND** la respuesta valida contra la entrada de `POST /orders` en `docs/api/openapi.yaml`

#### Scenario: `POST /orders` rechaza a quien no está en la sesión

- **GIVEN** una sesión activa y un invitado que no se unió a ella
- **WHEN** ese invitado llama `POST /orders` con su JWT y esa sesión, y otra vez sin JWT
- **THEN** la réplica responde 403 y 401, y no crea ningún pedido (DP-75)

#### Scenario: `POST /orders` rechaza un cuerpo inválido o una sesión que no sirve

- **GIVEN** un invitado unido a una mesa
- **WHEN** llama `POST /orders` sin ítems, con una cantidad 0, con un producto de otro restaurante, con un valor que no es de la opción, con una sesión que no existe y con una sesión cerrada por la prueba
- **THEN** la réplica responde 400, 400, 400, 400, 404 y 409, con un mensaje que nombra el motivo, y no crea ningún pedido (DP-75)

#### Scenario: `POST /orders` rechaza una cantidad fuera del rango de la columna

- **GIVEN** un invitado unido a una mesa
- **WHEN** llama `POST /orders` con una cantidad de 2147483648, y otra vez con 2147483647
- **THEN** la réplica responde 400 con un mensaje que nombra la cantidad a la primera, sin crear ningún pedido, y 201 a la segunda (DP-87)

### Requirement: Contrato `PUT /orders/:id/confirm` y el evento T16

Fuente: contexto, C4, sección 4 (`pending` → `confirmed`), "Origen de los eventos que escucha el panel" (`order-confirmed-notification`), sección 5; DP-53; `modelo-de-datos.md`, 2.4 y 2.6.

La réplica SHALL atender `PUT /orders/:id/confirm` con **J + R**, roles `admin` y `user`: el mozo no confirma pedidos. Al confirmar, SHALL pasar el pedido de `pending` a `confirmed`, fijar `confirmedAt` (la base del cronómetro, C3), recalcular `table_session.total` y emitir `order-confirmed-notification` (T16) a los suscriptores de `/sse/waiters` del restaurante del pedido.

- **Cuerpo y respuesta (DP-76):** sin body; **200** con el pedido, en la forma de `POST /orders`.
- **Total (DP-77):** suma, en los pedidos `confirmed` e `in_kitchen` de la sesión, de `(product.price + suma de los price de los valores elegidos) × quantity`, con dos decimales.
- **Evento (DP-78):** `data` = `{"body": "<JSON en string>"}`, y el JSON de adentro es `{"orderId": number, "tableNumber": number, "tableSessionId": number, "restaurantId": "<uuid>", "confirmedAt": "<ISO 8601 en UTC con milisegundos>"}`. Solo al restaurante del pedido.
- **Rechazos (DP-76):** **403** si el rol no es `admin` ni `user`, o si un `user` no está en la sesión del pedido; **404** si el pedido no existe; **409** si no está `pending`. Ninguno cambia el pedido ni emite el evento.

#### Scenario: `confirm` confirma el pedido, recalcula el total y emite T16

- **GIVEN** un mozo del restaurante con `/sse/waiters` abierto con su JWT en el encabezado, y un mozo de otro restaurante con su stream abierto
- **AND** un invitado unido a una mesa del restaurante, con un pedido `pending` de dos unidades de un producto de precio 4500 y un valor de opción de precio 500
- **WHEN** el invitado llama `PUT /orders/<id>/confirm` con su JWT
- **THEN** la réplica responde 200 con el pedido en `confirmed` y `confirmedAt` (DP-76)
- **AND** la sesión queda con `total` `"10000.00"` (DP-77, DP-85), y T05 muestra el pedido en la mesa
- **AND** el stream del restaurante recibe `order-confirmed-notification` con `data.body` igual al JSON de `{orderId, tableNumber, tableSessionId, restaurantId, confirmedAt}` del pedido (DP-78), que valida contra su esquema en `docs/api/openapi.yaml`
- **AND** el stream del otro restaurante no recibe ningún evento

#### Scenario: El mozo no confirma pedidos

- **GIVEN** un pedido `pending` y un mozo de su restaurante con su JWT
- **WHEN** el mozo llama `PUT /orders/<id>/confirm`
- **THEN** la réplica responde 403, el pedido sigue `pending` y no se emite T16 (contexto, sección 4; DP-76)

#### Scenario: `confirm` rechaza un pedido que no está `pending`, que no existe o que es de otra sesión

- **WHEN** el invitado confirma un pedido ya `confirmed`, un id que no existe, y un pedido de una sesión a la que no se unió
- **THEN** la réplica responde 409, 404 y 403, no cambia ningún pedido ni `total`, y no emite T16 (DP-76)

#### Scenario: El total suma cada valor elegido de cada opción

- **GIVEN** un invitado unido a una mesa, y un producto de precio 3000 con dos opciones, cada una con un valor de precio 200 y otro de precio 300, insertados por la prueba
- **WHEN** el invitado crea un pedido de tres unidades de ese producto con el valor de 200 de la primera opción y el de 300 de la segunda, y lo confirma
- **THEN** la sesión queda con `total` `"10500.00"`, o sea `(3000 + 200 + 300) × 3` (DP-77, DP-85)

#### Scenario: Dos confirmaciones a la vez dejan el total completo

- **GIVEN** un invitado unido a una mesa, con dos pedidos `pending` de la misma sesión, de 4500 y de 1500
- **WHEN** el invitado confirma los dos al mismo tiempo; el caso se repite 10 veces con dos pedidos nuevos en una sesión nueva
- **THEN** en cada repetición las dos llamadas responden 200 y la sesión queda con `total` `"6000.00"` (DP-77)

### Requirement: Contrato `POST /payments/in-person-request` y el evento T17

Fuente: contexto, 3.3 (Redis), "Origen de los eventos que escucha el panel" (`in-person-payment-request`), sección 4 ("Ciclo de una solicitud de pago presencial"), sección 0 ("Validación"); `modelo-de-datos.md`, 3.1; DP-53.

La réplica SHALL atender `POST /payments/in-person-request` con **J**, guardar la solicitud en Redis bajo la clave `in-person-request:restaurant-<restaurantId>:<requestId>`, con el vencimiento `REDIS_EXPIRATION_TIME` (3600 s si está vacía), y emitir `in-person-payment-request` (T17) a los suscriptores de `/sse/waiters` del restaurante.

- **Sin validar (contexto, 3.3):** guarda el body tal como llega, con los campos de `InPersonPaymentRequestDto`, aunque `userId` sea `"guest"` o traiga campos de más; si el body es `{body: "<JSON>"}` y `body` es el JSON de un objeto, guarda el JSON de adentro; si `body` es otro texto, guarda el body tal como llegó, con `body` incluido (DP-86).
- **`id`, respuesta y evento (DP-79):** el `id` lo genera la réplica (uuid v4) y reemplaza al del body. **201** con la solicitud guardada; el evento lleva esa misma solicitud en `data` y va al restaurante de `restaurantId` del body.
- **Cuerpo de entrada en el OpenAPI (DP-86):** un esquema aparte de la solicitud guardada, sin `id` y con `restaurantId` como único campo obligatorio.
- **Nombres sensibles (DP-84):** `userName` lleva `x-sensitive: true`, como `user.name`.
- **Rechazos (DP-79):** **400** si falta `restaurantId` (un string no vacío), porque sin él no hay clave; **401** sin JWT. Ninguno guarda ni emite.
- **Vencimiento inválido (DP-80):** si `REDIS_EXPIRATION_TIME` no es un entero positivo, la réplica no arranca y lo dice nombrando la variable.

#### Scenario: La solicitud se guarda en Redis con su vencimiento y emite T17

- **GIVEN** un mozo del restaurante con `/sse/waiters` abierto, y un invitado unido a una mesa del restaurante
- **WHEN** el invitado llama `POST /payments/in-person-request` con su JWT y `{userId, userName, restaurantId, tableNumber, tableSessionId, amount: 2200, noTipAmount: 2000, method: "Cash"}`
- **THEN** la réplica responde 201 con la solicitud y un `id` uuid (DP-79)
- **AND** en Redis está la clave `in-person-request:restaurant-<restaurantId>:<id>` con ese JSON, y su TTL está entre `REDIS_EXPIRATION_TIME` − 5 y `REDIS_EXPIRATION_TIME` segundos (3600 si la variable está vacía)
- **AND** el stream del mozo recibe `in-person-payment-request` con la misma solicitud en `data`, que valida contra su esquema en `docs/api/openapi.yaml`
- **AND** el mozo llama T06 y la solicitud está en la respuesta

#### Scenario: La solicitud se guarda sin validar, también envuelta en `body`

- **GIVEN** un invitado con su JWT
- **WHEN** llama `POST /payments/in-person-request` con `userId: "guest"` y un campo que la interfaz no declara, y otra vez con `{body: "<el JSON de una solicitud>"}`
- **THEN** la réplica responde 201 las dos veces y guarda en Redis cada solicitud tal como llegó, la segunda sin el envoltorio `body` (contexto, 3.3)

#### Scenario: La solicitud sin `restaurantId` o sin JWT se rechaza

- **WHEN** un invitado llama `POST /payments/in-person-request` con su JWT y sin `restaurantId`, y otra vez sin JWT
- **THEN** la réplica responde 400 y 401, no escribe ninguna clave en Redis y no emite T17 (DP-79)

#### Scenario: Una solicitud con un campo `body` que no es JSON se guarda tal cual

- **GIVEN** un invitado con su JWT
- **WHEN** llama `POST /payments/in-person-request` con una solicitud completa que trae además `body: "nota"`
- **THEN** la réplica responde 201 y guarda en Redis la solicitud tal como llegó, con `body: "nota"` y el `id` que generó (DP-86)

#### Scenario: El OpenAPI declara el cuerpo de entrada y marca los nombres

- **WHEN** se lee `docs/api/openapi.yaml`
- **THEN** el cuerpo de `POST /payments/in-person-request` tiene un esquema propio sin `id`, con `restaurantId` como único campo obligatorio (DP-86)
- **AND** `userName` y el `name` del usuario llevan `x-sensitive: true` en todos los esquemas donde aparecen (DP-84)

#### Scenario: La réplica no arranca con un `REDIS_EXPIRATION_TIME` inválido

- **WHEN** se arranca la réplica con el perfil de pruebas y `REDIS_EXPIRATION_TIME=abc`
- **THEN** el proceso termina con código distinto de 0 y su registro dice que `REDIS_EXPIRATION_TIME` tiene un valor inválido, sin mostrar el valor (DP-80)
- Es una prueba de la máquina, en un script de `replica/tests/arranque/`, porque necesita arrancar la réplica con otro entorno; corre en la CI.

### Requirement: Contrato T06 · `GET /payments/in-person-requests`

Fuente: contexto, C9, T06, 3.3 (Redis: `SCAN` + `GET`); DP-53.

La réplica SHALL atender `GET /payments/in-person-requests` con **J** y sin `RolesGuard`, y SHALL devolver las solicitudes de cobro guardadas en Redis para el restaurante del usuario (`in-person-request:restaurant-<restaurante del usuario>:*`), incluidas las de MercadoPago (`mp-…`), y ninguna de otro restaurante.

- **Forma (DP-81):** **200** con un arreglo de solicitudes, cada una el JSON guardado, sin orden garantizado. Sin solicitudes, `[]`. Un valor que no es JSON se omite y se anota en el registro de la réplica.
- **Sin restaurante (DP-81):** **403**, como el stream (DP-64).

#### Scenario: T06 devuelve las solicitudes del restaurante del mozo

- **GIVEN** dos restaurantes con un mozo cada uno, y en Redis, escritas por la prueba, una solicitud de cada restaurante y una de MercadoPago (`mp-<userId>-<sessionId>-<timestamp>`, `method: "Mercadopago"`) del primero
- **WHEN** el mozo del primer restaurante llama `GET /payments/in-person-requests`
- **THEN** la réplica responde 200 con las dos solicitudes de su restaurante, en cualquier orden, y ninguna del otro (DP-81)
- **AND** la respuesta valida contra la entrada de T06 en `docs/api/openapi.yaml`

#### Scenario: T06 sin solicitudes y sin restaurante

- **WHEN** un mozo de un restaurante sin solicitudes llama T06, y un usuario sin restaurante llama T06
- **THEN** la réplica responde 200 con `[]` al mozo y 403 al usuario sin restaurante (DP-81)

#### Scenario: T06 omite un valor que no es JSON

- **GIVEN** un restaurante con un mozo, y en Redis, escritas por la prueba, una solicitud válida y una clave del mismo restaurante con un valor que no es JSON
- **WHEN** el mozo llama T06
- **THEN** la réplica responde 200 solo con la solicitud válida (DP-81)

### Requirement: Contrato T07 · `GET /table-sessions/:id/payments`

Fuente: contexto, C10, T07, O2; `modelo-de-datos.md`, 2.13; DP-50, DP-53.

La réplica SHALL atender `GET /table-sessions/:id/payments` con **J** y `@Roles(admin, waiter, backoffice)` **sin** `RolesGuard`, y SHALL devolver los pagos de la sesión `:id`.

**O2, reproducido a propósito (DP-50):** como en el contexto, el `@Roles` no restringe y no se verifica que la sesión sea del restaurante del usuario: cualquier JWT válido, incluido el de un invitado, lee los pagos de cualquier sesión. No es un fallo de la réplica: la app lo rodea (C10) y SEG-c2 lo comprueba en TK-13.

- **Forma (DP-82):** **200** con un arreglo de `payment` por `createdAt` y `id` ascendente, cada uno con sus columnas (`amount` string, como todo `decimal`) y `user` con su `restaurant`; `user` es `null` en los pagos manuales (C10). Sin pagos o con una sesión que no existe, `[]`.

#### Scenario: T07 devuelve los pagos de la sesión

- **GIVEN** una sesión con un pago manual (`method: "cash"`, sin `userId`) y un pago de un comensal (`method: "POS"`), insertados por la prueba, y un mozo de su restaurante con su JWT
- **WHEN** el mozo llama `GET /table-sessions/<id>/payments`
- **THEN** la réplica responde 200 con los dos pagos por `createdAt`, `amount` como string, `user: null` en el manual y el comensal en el otro (DP-82)
- **AND** la respuesta valida contra la entrada de T07 en `docs/api/openapi.yaml`

#### Scenario: T07 reproduce O2 a propósito

- **GIVEN** la sesión del scenario anterior, un invitado de `/auth/guest` y un mozo de otro restaurante, cada uno con su JWT
- **WHEN** cada uno llama `GET /table-sessions/<id>/payments`
- **THEN** la réplica responde 200 con los mismos dos pagos a los dos: `@Roles` sin `RolesGuard` y sin chequeo de restaurante (O2, reproducido a propósito, DP-50)

#### Scenario: T07 sin JWT o de una sesión sin pagos

- **WHEN** se llama T07 sin JWT, y con el JWT del mozo para una sesión que no existe
- **THEN** la réplica responde 401 y 200 con `[]` (DP-82)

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

Las pruebas de SEG-c1, SEG-c2, SEG-c3 y SEG-c4 SHALL guardar, con `EVIDENCIA_DIR` definida, las peticiones y respuestas de su corrida, y la evidencia SHALL tener solo datos sintéticos (PR-2), sin JWT ni contraseñas.

Origen: Definition of Done propia de TK-08 ("La evidencia de SEG-c1, SEG-c3 y SEG-c4 queda guardada, con solo datos sintéticos (PR-2)"), la de TK-13 ("La evidencia de SEG-c2 queda guardada, con solo datos sintéticos (PR-2)") y seguridad.md, sección 4.2 ("Evidencia"). El nombre del requirement se conserva; TK-13 le suma SEG-c2 (DP-163).

#### Scenario: La evidencia guardada no tiene JWT, contraseñas ni datos de fuera de los datos iniciales

- **GIVEN** los archivos de evidencia versionados en el repo, que dejó una corrida de la suite con `EVIDENCIA_DIR` definida
- **WHEN** la prueba lee `docs/evidencias/tk-08/seg-c1.md`, `seg-c3.md`, `seg-c4.md` y `docs/evidencias/tk-13/seg-c2.md` del repo montado (corre también en la CI, sin depender del orden de la suite)
- **THEN** cada uno tiene cada petición (método, ruta y cuerpo) y su respuesta (código y cuerpo), y donde iba un JWT dice `[jwt]`
- **AND** no tienen ningún `eyJ…`, todos los emails son de `example.com` y los tokens de MercadoPago empiezan con `FALSO-NO-ES-MERCADOPAGO-`
- **AND** la de SEG-c2 trae al menos una respuesta 201 de `POST /table-sessions/<id>/pay` hecha después de la nota del JWT del otro invitado y antes de cualquier otra nota, y una respuesta 201 de `POST /table-sessions/<id>/add-payment` después de la nota del JWT del mozo del restaurante 2 (control positivo: es la evidencia de O2, y dice quién cobró)
