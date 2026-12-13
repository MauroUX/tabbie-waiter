## ADDED Requirements

### Requirement: HU-06.h7 · ESC-6 pide un cobro sin comensal identificado (en parte)

ESC-6 SHALL pedir un cobro presencial igual que ESC-5, con `userId: "guest"`, como lo hace la app del comensal cuando no encuentra a su usuario en la sesión (C11; componentes.md, sección 3; DP-161).

Criterio heredado, copiado tal cual de [HU-06](../../../../../docs/backlog/historias/HU-06-solicitudes-y-cobros.md#huecos) (DP-08). **En parte:** ESC-6, la solicitud que el criterio necesita. Lo que ve el mozo es de TK-14.

> **HU-06.h7 · Solicitud sin comensal identificado**
>
> - **Dado** que una solicitud no identifica al comensal
> - **Cuando** el mozo mira el ítem
> - **Entonces** en lugar del nombre dice "Comensal sin identificar"

#### Scenario: HU-06.h7 (en parte) · ESC-6 deja una solicitud con `userId: "guest"` que T06 trae

- **GIVEN** la mesa 8 del restaurante 1 libre, después del scenario de HU-06.h4 de este cambio
- **WHEN** se corre `simulador esc-6 --mesa 8 --monto 1000 --propina 100 --metodo Cash`
- **THEN** la corrida termina con código 0, y su línea de stdout trae el `requestId` y el `tableSessionId` de la mesa
- **AND** T06 del primer mozo del restaurante 1 trae esa solicitud con `userId` `"guest"`, `tableNumber` 8, ese `tableSessionId`, `amount` 1100, `noTipAmount` 1000 y `method` `Cash` (DP-161)
- **AND** el registro tiene las líneas de `/auth/guest`, `/join` y `POST /payments/in-person-request` de `esc-6`, con la mesa, el comensal y la hora

### Requirement: HU-07.h5 · La solicitud de ESC-6 no identifica al comensal y no cambia lo pagado (en parte)

La solicitud de ESC-6 SHALL llegar por T06 y por T17 con un `userId` que no es un número mayor que cero, que es lo que la app mira para no confirmarla (C11, TK-14), y ESC-6 SHALL no cambiar lo pagado de la mesa.

Criterio heredado, copiado tal cual de [HU-07](../../../../../docs/backlog/historias/HU-07-confirmar-o-eliminar-solicitud.md#criterios-de-aceptación) (DP-08). **En parte:** ESC-6. Que la app no la confirme y explique qué hacer es de TK-15; que T12 con esa solicitud escriba los montos y responda 400 lo prueba el contrato de T12 (C11).

> **HU-07.h5 · Solicitud sin comensal identificado** (RF-25, C11, README)
>
> - **Dado** que una solicitud no identifica al comensal
> - **Cuando** el mozo intenta confirmarla
> - **Entonces** la app no la confirma
> - **Y** le explica que registre el monto como cobro manual y después elimine la solicitud
> - **Y** lo pagado de la mesa no cambia

#### Scenario: HU-07.h5 (en parte) · la solicitud de ESC-6 llega por T17 y T06 con `userId: "guest"`, y lo pagado no cambia

- **GIVEN** la mesa 8 del restaurante 1 ocupada por la corrida de HU-06.h7, con su `amountPaid`, y `/sse/waiters` del restaurante 1 abierto con el JWT del primer mozo
- **WHEN** se corre otra vez `simulador esc-6 --mesa 8 --monto 200`
- **THEN** la corrida termina con código 0, y el stream recibe `in-person-payment-request` con `data.userId` `"guest"` y el `requestId` de la corrida
- **AND** T06 trae las dos solicitudes de ESC-6, cada una con `userId` `"guest"`, y T05 trae la mesa 8 con el mismo `amountPaid` que antes (C11, DP-161)

### Requirement: HU-06.h3 · La eliminación desde otra tablet (en parte)

La eliminación desde otra tablet SHALL eliminar una solicitud de cobro con T13, con la cuenta del segundo mozo del restaurante 1, como otra tablet (DP-132, DP-162).

Criterio heredado, copiado tal cual de [HU-06](../../../../../docs/backlog/historias/HU-06-solicitudes-y-cobros.md#huecos) (DP-08). **En parte:** la eliminación desde otra tablet, con la cuenta del segundo mozo, mientras "Eliminar" no existe en la app (TK-15). El criterio completo es de TK-14.

> **HU-06.h3 · Con dos tablets: eliminación** (RF-22, README)
>
> - **Dado** que las tablets A y B muestran la misma solicitud
> - **Cuando** el mozo de la tablet A la elimina
> - **Entonces** la tablet B deja de mostrarla en 30 segundos o menos
> - **Y** su número de "Pagos" baja en uno

#### Scenario: HU-06.h3 (en parte) · el segundo mozo elimina una solicitud y el primero recibe el evento y deja de verla en T06

- **GIVEN** la mesa 8 del restaurante 1 con las dos solicitudes de ESC-6 de los scenarios anteriores, y `/sse/waiters` del restaurante 1 abierto con el JWT del primer mozo
- **WHEN** se corre `simulador eliminar-otra-tablet --mesa 8 --solicitud <requestId de la primera>`, con `JWT_OTRA_TABLET`
- **THEN** la corrida termina con código 0, y su línea de stdout trae ese `requestId`, el restaurante 1 y el `tableSessionId` de la mesa 8, leído de T06 (DP-162)
- **AND** el stream recibe `in-person-payment-request-deleted` con `data.requestId` igual a ese id (C9)
- **AND** T06 del primer mozo trae una solicitud menos del restaurante: ya no trae esa y sigue trayendo la otra
- **WHEN** se corre `simulador eliminar-otra-tablet --mesa 8`, sin `--solicitud`, con una sola solicitud en la mesa
- **THEN** la corrida termina con código 0, elimina la que quedaba, y T06 ya no trae ninguna solicitud de la mesa 8

### Requirement: HU-06.h4 · El cierre de la mesa desde otra tablet (en parte)

El cierre desde otra tablet SHALL cerrar la sesión activa de una mesa con T14, con la cuenta del segundo mozo del restaurante 1, como otra tablet; T14 borra las solicitudes de la sesión (DP-129, DP-132, DP-162).

Criterio heredado, copiado tal cual de [HU-06](../../../../../docs/backlog/historias/HU-06-solicitudes-y-cobros.md#huecos) (DP-08). **En parte:** el cierre de la mesa desde otra tablet. El cobro que deja la mesa saldada es el de TK-08, y el vencimiento, el del perfil de pruebas de TK-01. El criterio completo es de TK-14.

> **HU-06.h4 · Solicitud resuelta por otra vía** (RF-22, C9, RNF-2)
>
> - **Dado** que una mesa tiene una solicitud pendiente
> - **Cuando** la solicitud se resuelve por otra vía: un cobro que deja la mesa saldada, el cierre de la mesa o el vencimiento de la solicitud
> - **Entonces** deja de verse en 30 segundos o menos
> - **Y** el número de "Pagos" baja

#### Scenario: HU-06.h4 (en parte) · el segundo mozo cierra una mesa con una solicitud pendiente, y T05 y T06 dejan de traerlas

- **GIVEN** la suite del simulador ya corrida hasta `restaurante-2.test.ts`, y `simulador esc-5 --mesa 8 --monto 100`, que deja una solicitud pendiente en la sesión activa de la mesa 8 del restaurante 1
- **WHEN** se corre `simulador cerrar-otra-tablet --mesa 8`, con `JWT_OTRA_TABLET`
- **THEN** la corrida termina con código 0, y su línea de stdout trae el `tableSessionId` cerrado y su `closedAt`
- **AND** T05 del primer mozo del restaurante 1 ya no trae la mesa 8, y T06 ya no trae la solicitud (C9, DP-129)

### Requirement: La eliminación y el cierre desde otra tablet eligen su objetivo sin adivinar

La eliminación desde otra tablet SHALL eliminar la solicitud de `--solicitud`, o, sin ella, la única solicitud de la mesa en T06; con ninguna o con más de una, SHALL terminar con un error explícito sin mandar T13. Con `--solicitud`, SHALL leer T06 antes: si T06 la trae de otra mesa, SHALL terminar con un error explícito sin mandar T13; si T06 no la trae, SHALL mandar T13 igual y dejar que la réplica responda. La eliminación SHALL actuar sobre el restaurante del segundo mozo, sin aceptar `--restaurante`. El cierre desde otra tablet SHALL cerrar la sesión activa de la mesa en T05; si la mesa no está ocupada, SHALL terminar con un error explícito sin mandar T14 (DP-162).

Origen: el alcance del ticket ("Eliminación y cierre desde otra tablet") y la Definition of Done de Backend ("Los errores se manejan … nunca en silencio").

#### Scenario: Sin `--solicitud`, la eliminación no adivina entre varias solicitudes, y el cierre no cierra una mesa libre

- **GIVEN** la mesa 8 del restaurante 1 sin solicitudes, después de HU-06.h3, y dos corridas de `simulador esc-5 --mesa 8 --monto 100`
- **WHEN** se corre `simulador eliminar-otra-tablet --mesa 8`, sin `--solicitud`
- **THEN** termina con código 1, con un mensaje que dice que la mesa 8 tiene 2 solicitudes, con sus ids, y que se elija una con `--solicitud`; esa corrida no deja ninguna línea de `DELETE` en el registro, y T06 sigue trayendo las dos
- **WHEN** se corre `simulador eliminar-otra-tablet --mesa 8 --solicitud <un uuid que no existe>`
- **THEN** termina con código 1, y el registro tiene la línea de `DELETE` con `estado: 404` y `resultado: "rechazada"`
- **WHEN** se corre `simulador esc-5 --mesa 7 --monto 100`, y después `simulador eliminar-otra-tablet --mesa 8 --solicitud <requestId de esa solicitud de la mesa 7>`
- **THEN** la eliminación termina con código 1, con un mensaje que dice que esa solicitud es de la mesa 7 y no de la 8, sin ninguna línea de `DELETE` en el registro, y T06 sigue trayendo esa solicitud de la mesa 7
- **WHEN** se cierra la mesa 8 con `simulador cerrar-otra-tablet --mesa 8`, y después se corren otra vez `simulador eliminar-otra-tablet --mesa 8` y `simulador cerrar-otra-tablet --mesa 8`
- **THEN** el cierre termina con código 0; la eliminación, con código 1 y un mensaje que dice que la mesa 8 no tiene solicitudes, sin mandar T13; y el segundo cierre, con código 1 y un mensaje que dice que la mesa 8 no está ocupada, sin mandar T14

## MODIFIED Requirements

### Requirement: Cada escenario se corre desde la línea de comandos con sus parámetros

Cada escenario SHALL correrse desde la línea de comandos con sus parámetros, sin tocar código: restaurante, mesa, cantidad de comensales y de pedidos, productos, montos, método, el invitado (`--invitado`), el pedido a cancelar, los montos del cobro de otra tablet y la solicitud a eliminar (`--solicitud`). Los argumentos inválidos SHALL terminar con un mensaje de uso, sin mandar ninguna petición.

Origen: Definition of Done propia de TK-03 ("Cada escenario se corre desde la línea de comandos con sus parámetros, sin tocar código") y el alcance de TK-03 ("Línea de comandos"). TK-08 suma ESC-4, ESC-7, el cobro de otra tablet y `--invitado` (DP-133, DP-134). TK-13 suma ESC-6, la eliminación y el cierre desde otra tablet (DP-161, DP-162). La forma de la línea de comandos está en el `design.md` de TK-03 (D2), en el de TK-08 (D3) y en el de TK-13.

#### Scenario: Los parámetros cambian lo que hace el escenario

- **GIVEN** la réplica con sus datos iniciales
- **WHEN** se corre `simulador esc-2 --mesa 5 --pedidos 2 --productos 3x2,6`
- **THEN** la corrida termina con código 0 y el registro tiene dos confirmaciones
- **AND** T05 del primer mozo muestra en la mesa 5 dos pedidos `confirmed`, cada uno con dos unidades del producto 3 y una del producto 6

#### Scenario: Argumentos inválidos

- **WHEN** se corre `simulador esc-5 --mesa 1 --monto 100 --metodo Tarjeta`, y otra vez `simulador esc-9`
- **THEN** las dos corridas terminan con código 2, y la primera línea de stderr, antes del uso, nombra el argumento y su valor (`--metodo` y `Tarjeta`) o el escenario (`esc-9`), sin agregar ninguna línea al registro

#### Scenario: Argumentos inválidos de los escenarios de TK-08

- **WHEN** se corre:
  - `simulador esc-7 --mesa 1 --pedido 3`, sin `--invitado`;
  - `simulador esc-7 --mesa 1 --invitado abc`, sin `--pedido`;
  - `simulador esc-4 --mesa 1 --invitado 'a@b'`;
  - `simulador cobro-otra-tablet --mesa 1`, sin monto;
  - `simulador cobro-otra-tablet --mesa 1 --monto 10 --dejar-saldo 0`;
  - `simulador cobro-otra-tablet --mesa 1 --monto 1.234`
- **THEN** las seis terminan con código 2, y la primera línea de stderr nombra el argumento que falta, sobra o es inválido, sin mandar ninguna petición ni agregar ninguna línea al registro (DP-133, DP-134)

#### Scenario: Argumentos inválidos de los escenarios de TK-13

- **WHEN** se corre:
  - `simulador esc-6 --mesa 1`, sin `--monto`;
  - `simulador esc-6 --mesa 1 --monto 100 --metodo Tarjeta`;
  - `simulador eliminar-otra-tablet --solicitud 3f0c`, sin `--mesa`;
  - `simulador eliminar-otra-tablet --mesa 1 --solicitud 'a b'`;
  - `simulador cerrar-otra-tablet --mesa 1 --monto 10`;
  - `simulador eliminar-otra-tablet --mesa 1 --restaurante 22222222-2222-4222-8222-222222222222`
- **THEN** las seis terminan con código 2, y la primera línea de stderr nombra el argumento que falta, sobra o es inválido, sin mandar ninguna petición ni agregar ninguna línea al registro (DP-161, DP-162)

#### Scenario: `--invitado` vuelve a usar el mismo comensal

- **GIVEN** `simulador esc-1 --mesa 3 --restaurante 22222222-2222-4222-8222-222222222222` corrido, con su `guestId` y su `userId`
- **WHEN** se corre `simulador esc-5 --restaurante 22222222-2222-4222-8222-222222222222 --mesa 3 --monto 100 --invitado <guestId>`
- **THEN** la corrida termina con código 0, su salida trae el mismo `userId`, y T05 del mozo del restaurante 2 trae la mesa 3 con un solo usuario en `users[]` (DP-72, DP-74, DP-133)

### Requirement: El registro del turno

El registro del turno SHALL tener, de cada petición que manda el simulador, la mesa, quién la manda (el comensal o el mozo) y la hora en que la mandó, en el reloj de la máquina, y nunca el JWT, el ID token, la contraseña, la API key ni emails. SHALL guardarse fuera del repo.

Origen: Definition of Done propia de TK-03 ("El registro del turno tiene, de cada petición, la mesa, el comensal y la hora, en el reloj de la máquina") y el alcance de TK-03 ("Registro del turno"). TK-08 suma las líneas del mozo del cobro de otra tablet ("Cada acción nueva, con su entrada en el registro del turno"; DP-132, DP-134), y TK-13, las de ESC-6, la eliminación y el cierre desde otra tablet (DP-161, DP-162). El formato está en el `design.md` de TK-03 (D3).

#### Scenario: Cada petición tiene su línea con la mesa, el comensal y la hora

- **GIVEN** el registro que dejaron los scenarios de WS-c1, WS-c2 y WS-c3
- **WHEN** se lee línea por línea
- **THEN** cada línea es un JSON con `hora` (ISO 8601 en UTC con milisegundos), `escenario`, `peticion`, `restaurantId`, `mesa`, `comensal` (con `userId`, salvo la de `/auth/guest`, y `guestId`) y `resultado`
- **AND** las horas de una corrida van en orden y cada una está entre el momento en que la prueba lanzó la corrida y el momento en que terminó, con un margen de 2 s en las dos cosas: el reloj de la VM de Docker Desktop se reajusta solo y puede retroceder durante una corrida (design.md, Risks)
- **AND** ninguna línea tiene un JWT (`eyJ…`), un encabezado `Authorization` ni un email

#### Scenario: Las líneas del mozo dicen quién cobró, sin JWT

- **GIVEN** el registro que dejaron los scenarios de HU-02.c4 y HU-02.h4
- **WHEN** se leen las líneas de `cobro-otra-tablet`
- **THEN** cada una tiene `comensal: null`, `mozo` con `userId` 2, la mesa, la hora y el resultado, y la de T11 el monto
- **AND** ninguna línea tiene un JWT (`eyJ…`), un encabezado `Authorization` ni un email

#### Scenario: Las líneas de la eliminación y del cierre desde otra tablet dicen quién actuó y sobre qué, sin JWT

- **GIVEN** el registro que dejaron los scenarios de HU-06.h3, HU-06.h4 y "Sin `--solicitud`, la eliminación no adivina entre varias solicitudes, y el cierre no cierra una mesa libre"
- **WHEN** se leen las líneas de `eliminar-otra-tablet` y `cerrar-otra-tablet`
- **THEN** cada una tiene `comensal: null`, `mozo` con `userId` 2, la mesa, la hora y el resultado
- **AND** las de `DELETE /payments/in-person-requests/:requestId` traen el `requestId`, y las de `PATCH /table-sessions/close/:id`, el `tableSessionId`
- **AND** ninguna línea tiene un JWT (`eyJ…`), un encabezado `Authorization` ni un email

#### Scenario: El registro no entra al repo

- **WHEN** se mira `.gitignore` y el árbol versionado
- **THEN** `simulator/registros/` está ignorada y no hay ningún archivo de registro versionado

#### Scenario: La hora es la de antes de mandar la petición

- **GIVEN** un servidor HTTP de la prueba que tarda 3 s en contestar `POST /auth/guest` y responde 500
- **WHEN** se corre `simulador esc-1 --mesa 1 --replica <ese servidor>`
- **THEN** la corrida termina con código 1, y la `hora` de la línea de `/auth/guest` es al menos 2 s anterior al momento en que terminó la corrida (1 s de margen por los reajustes del reloj de la VM de Docker Desktop; una hora tomada después de la respuesta queda a menos de 1 s del fin)

#### Scenario: Una respuesta exitosa con otra forma también deja su línea

- **GIVEN** un servidor HTTP de la prueba que responde 201 a `POST /auth/guest` con un cuerpo sin `access_token` ni `user`
- **WHEN** se corre `simulador esc-1 --mesa 1 --replica <ese servidor>`
- **THEN** la corrida termina con código 1, con un mensaje en stderr que nombra `esc-1`, la petición y lo que le falta a la respuesta
- **AND** el registro tiene la línea de `/auth/guest` con `estado: 201`, `resultado: "rechazada"` y un `mensaje` que dice lo que falta, y ninguna línea después
