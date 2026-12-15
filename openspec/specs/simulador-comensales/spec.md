# simulador-comensales Specification

## Purpose
El simulador de comensales: una línea de comandos en TypeScript sobre Node 20, en contenedor (0003), que hace contra la réplica lo que hace el comensal, con los endpoints del comensal (DP-17, DP-18), y anota cada petición en el registro del turno ([componentes.md](../../../docs/architecture/componentes.md), sección 3). TK-03 trajo ESC-1, ESC-2 y ESC-5; TK-08 y TK-13 suman los demás escenarios del lote 1.

**Origen de cada requirement.** Los que llevan un ID (WS-c1, WS-c2, WS-c3) son criterios heredados del ticket "en parte", con su texto copiado tal cual (DP-08); cada uno dice qué parte prueba este cambio. Los demás no son criterios: son la Definition of Done propia de TK-03, el paso 6 del ticket o los criterios extra que pidió el humano para este ticket, y cada uno nombra su origen.

**Cómo se prueba.** Las pruebas viven en `simulator/test/`, no importan el código del simulador y lo corren por su línea de comandos contra la réplica levantada con sus datos iniciales recién cargados. Comprueban el efecto con T05 y T06 y abriendo `/sse/waiters`, con el JWT del primer mozo del restaurante 1 (`userId` 1, rol `waiter`, DP-71) firmado por la prueba con el `JWT_SECRET` del perfil de pruebas (DP-15, DP-57), sin Firebase. Corren en la CI.

## Requirements

### Requirement: WS-c1 · Las dos mesas ocupadas del restaurante 1 (en parte)

El simulador SHALL ocupar mesas libres del restaurante 1 con ESC-1, y la réplica SHALL devolverlas en T05 al primer mozo del restaurante 1.

Criterio heredado, copiado tal cual de [walking-skeleton.md](../../../docs/architecture/walking-skeleton.md#5-criterios-de-aceptación) (DP-08). **En parte:** este cambio prueba solo "el restaurante 1 tiene dos mesas ocupadas", generadas con ESC-1 desde la línea de comandos, y que la réplica las devuelve en T05 (ticket TK-03). El criterio completo, con la app, es de TK-05.

> **WS-c1 · La app arranca contra la réplica** (0002, 0004, 0006; HU-01 y HU-02, lo mínimo)
>
> - **Dado** que la réplica corre con sus datos iniciales, y el restaurante 1 tiene dos mesas ocupadas
> - **Cuando** la app arranca e inicia sesión con la cuenta de prueba del primer mozo del restaurante 1
> - **Entonces** la app muestra en su lista sin diseño las dos mesas que devuelve la réplica para el restaurante 1
> - **Y** el registro anota la conexión de eventos abierta y la primera consulta de mesas, solicitudes y cobros

#### Scenario: WS-c1 (en parte) · ESC-1 deja dos mesas ocupadas en el restaurante 1

- **GIVEN** la réplica con sus datos iniciales recién cargados, y T05 del primer mozo del restaurante 1 devuelve `[]`
- **WHEN** se corre `simulador esc-1 --mesa 1 --comensales 2` y después `simulador esc-1 --mesa 2`, con un archivo de registro de la prueba
- **THEN** las dos corridas terminan con código 0
- **AND** T05 del primer mozo del restaurante 1 devuelve exactamente las mesas 1 y 2, la 1 con dos invitados en `users[]` y la 2 con uno
- **AND** el registro tiene una línea por cada `POST /auth/guest` y cada `/join`, con la mesa, el comensal (`userId` y `guestId`) y la hora

### Requirement: WS-c2 · ESC-2 confirma un pedido y deja su hora en el registro (en parte)

El simulador SHALL crear y confirmar un pedido con ESC-2, la réplica SHALL emitir `order-confirmed-notification` (T16) por `/sse/waiters`, y el registro del turno SHALL anotar la hora en que el simulador mandó la confirmación.

Criterio heredado, copiado tal cual de [walking-skeleton.md](../../../docs/architecture/walking-skeleton.md#5-criterios-de-aceptación) (DP-08). **En parte:** este cambio prueba ESC-2, el evento que emite la réplica y la hora de la confirmación en el registro del turno, que es el "desde cuándo" de la medición (walking-skeleton.md, sección 4) (ticket TK-03). La medición de los 2 s, las 20 repeticiones y el estado de la app son de TK-05.

> **WS-c2 · Un pedido confirmado llega por evento** (RNF-1, 0006)
>
> - **Dado** que la app inició sesión y hay comunicación
> - **Cuando** el simulador confirma un pedido en una mesa del restaurante 1 (ESC-2)
> - **Entonces** el pedido está en el estado de la app en 2 s o menos desde que el simulador mandó la confirmación
> - **Y** el registro indica que llegó por un evento, no por la consulta periódica
> - Se repite 20 veces.

#### Scenario: WS-c2 (en parte) · ESC-2 confirma un pedido, T16 llega por `/sse/waiters` y la hora queda en el registro

- **GIVEN** la réplica con sus datos iniciales y `/sse/waiters` abierto con el JWT del primer mozo del restaurante 1 en el encabezado
- **WHEN** se corre `simulador esc-2 --mesa 3`
- **THEN** la corrida termina con código 0
- **AND** el registro tiene la línea de `PUT /orders/:id/confirm` con la mesa 3, el comensal, el `orderId`, `resultado: "ok"` y la `hora` en UTC con milisegundos
- **AND** el stream recibe `order-confirmed-notification` cuyo `data.body` trae ese `orderId`, `tableNumber` 3, el `tableSessionId` de la mesa, el restaurante 1 y `confirmedAt`
- **AND** T05 del primer mozo muestra ese pedido `confirmed` en la mesa 3

### Requirement: WS-c3 · ESC-5 pide un cobro presencial y deja su hora en el registro (en parte)

El simulador SHALL pedir un cobro presencial con ESC-5, la réplica SHALL emitir `in-person-payment-request` (T17) por `/sse/waiters`, y el registro del turno SHALL anotar la hora en que el simulador lo pidió.

Criterio heredado, copiado tal cual de [walking-skeleton.md](../../../docs/architecture/walking-skeleton.md#5-criterios-de-aceptación) (DP-08). **En parte:** este cambio prueba ESC-5, el evento que emite la réplica y la hora de la solicitud en el registro del turno (ticket TK-03). La medición de los 2 s, las 20 repeticiones y el estado de la app son de TK-05.

> **WS-c3 · Una solicitud de cobro presencial llega por evento** (RNF-1, 0006)
>
> - **Dado** que la app inició sesión y hay comunicación
> - **Cuando** el simulador pide un cobro presencial en una mesa del restaurante 1 (ESC-5)
> - **Entonces** la solicitud está en el estado de la app en 2 s o menos desde que el simulador la pidió
> - **Y** el registro indica que llegó por un evento
> - Se repite 20 veces.

#### Scenario: WS-c3 (en parte) · ESC-5 pide un cobro, T17 llega por `/sse/waiters` y la hora queda en el registro

- **GIVEN** la réplica con sus datos iniciales y `/sse/waiters` abierto con el JWT del primer mozo del restaurante 1 en el encabezado
- **WHEN** se corre `simulador esc-5 --mesa 4 --monto 2000 --propina 200 --metodo Cash`
- **THEN** la corrida termina con código 0
- **AND** el registro tiene la línea de `POST /payments/in-person-request` con la mesa 4, el comensal, el `requestId`, el monto, `resultado: "ok"` y la `hora`
- **AND** el stream recibe `in-person-payment-request` con ese `id`, `amount` 2200, `noTipAmount` 2000, `method` `Cash`, `tableNumber` 4, el restaurante 1 y el `userId` del comensal
- **AND** T06 del primer mozo devuelve esa solicitud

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

### Requirement: Una petición rechazada termina el escenario con un error explícito

Una petición que la réplica rechaza, o que no responde, SHALL terminar el escenario en ese punto, con un error explícito y su línea en el registro. El simulador no SHALL reintentarla (RNF-6).

Origen: paso 6 del ticket ("Hacer que una petición rechazada termine el escenario con un error explícito y quede en el registro") y la Definition of Done de Backend ("Los errores se manejan … nunca en silencio").

#### Scenario: Una mesa que no existe

- **WHEN** se corre `simulador esc-1 --mesa 99`
- **THEN** la corrida termina con código 1 y un mensaje en stderr que nombra `esc-1`, la petición `/join`, el código 404 y el mensaje de la réplica
- **AND** el registro tiene la línea de `/auth/guest` con `resultado: "ok"` y la de `/join` con `estado: 404` y `resultado: "rechazada"`, una sola vez, y ninguna línea después

### Requirement: Criterios extra del humano para TK-03

Origen: los criterios extra que el humano pidió para este ticket, además de la DoD.

- El riesgo técnico del skeleton SHALL probarse primero: un invitado de `POST /auth/guest` se une a una mesa libre y la mesa aparece en T05. Lo cubre el scenario "Riesgo técnico" de la entrada de `/join` en la spec `contrato-replica`, que es la primera tarea de `tasks.md`.
- Con la réplica cargada desde cero, ESC-1, ESC-2 y ESC-5 SHALL correrse desde la línea de comandos, y T16 y T17 SHALL llegar por `/sse/waiters`.

#### Scenario: Con la réplica cargada desde cero, los tres escenarios corren y T16 y T17 llegan por `/sse/waiters`

- **GIVEN** la réplica recién cargada (`carga-desde-cero.sh`) y la comprobación inicial de la suite: T05 del primer mozo del restaurante 1 devuelve `[]`
- **WHEN** corren, en orden, los scenarios de WS-c1, WS-c2 y WS-c3
- **THEN** los tres pasan: ESC-1, ESC-2 y ESC-5 se corrieron por su línea de comandos, y T16 y T17 llegaron por `/sse/waiters`
- **AND** si la base no estaba recién cargada, la suite falla antes de correr ningún escenario, con el mensaje "la suite del simulador supone una base recién cargada: corré carga-desde-cero.sh"

### Requirement: HU-02.c4 · Dos comensales, $2000 pagados con un cobro de otra tablet y el pedido de ayuda (en parte)

El simulador SHALL dejar una mesa con dos comensales, un total de $5000, $2000 pagados con un cobro de otra tablet y el pedido de ayuda (ESC-4), y T05 SHALL devolverlos.

Criterio heredado, copiado tal cual de [HU-02](../../../../../docs/backlog/historias/HU-02-mesas-activas.md#criterios-de-aceptación) (DP-08). **En parte:** dos comensales, $2000 pagados con un cobro de otra tablet y el pedido de ayuda (ESC-4), en T05 (ticket TK-08). Los 25 minutos de ocupación y la tarjeta son de TK-10.

> **HU-02.c4 · Datos de la tarjeta**
>
> - **Dado** que una mesa está ocupada hace 25 minutos, tiene dos comensales, un total de $5000, $2000 pagados y un pedido de ayuda
> - **Cuando** el mozo mira su tarjeta
> - **Entonces** ve los dos comensales, el total de $5000, $2000 pagados, 25 minutos de ocupación y el ícono de ayuda

#### Scenario: HU-02.c4 (en parte) · ESC-1, ESC-2 y ESC-4 con el mismo invitado, y un cobro de otra tablet que deja $2000 pagados

- **GIVEN** la réplica con sus datos iniciales y la mesa 6 del restaurante 1 libre
- **WHEN** se corre `simulador esc-1 --mesa 6 --comensales 2`, y con el `guestId` del primer comensal de su salida:
  - `simulador esc-2 --mesa 6 --invitado <guestId> --productos 6,8`;
  - `simulador esc-4 --mesa 6 --invitado <guestId>`;
  - `simulador cobro-otra-tablet --mesa 6 --dejar-pagado 2000`, con `JWT_OTRA_TABLET`
- **THEN** las cuatro corridas terminan con código 0
- **AND** T05 del primer mozo trae la mesa 6 con exactamente dos usuarios en `users[]`, `total` `"5000.00"`, `amountPaid` `"2000.00"` y `requestingHelp` en `true`
- **AND** T07 de la sesión trae un pago manual de `"2000.00"`, con `user` nulo

### Requirement: HU-02.h4 · El cobro de otra tablet salda la mesa (en parte)

El cobro de otra tablet SHALL poder saldar la mesa, y T05 SHALL devolverla saldada, con sus pedidos pagados.

Criterio heredado, copiado tal cual de [HU-02](../../../../../docs/backlog/historias/HU-02-mesas-activas.md#criterios-de-aceptación) (DP-08). **En parte:** el cobro de otra tablet que salda la mesa (ticket TK-08). El cronómetro de la tarjeta es de TK-10.

> **HU-02.h4 · El cronómetro desaparece al saldar** (decisión del README sobre el cronómetro)
>
> - **Dado** que una mesa muestra el cronómetro
> - **Cuando** la mesa queda saldada
> - **Entonces** la tarjeta deja de mostrar el cronómetro
> - **Y** sigue mostrando cuánto tiempo lleva ocupada

#### Scenario: HU-02.h4 (en parte) · `--dejar-saldo 0.01` ya salda la mesa, y `--dejar-saldo 0` cobra el último centavo

- **GIVEN** la mesa 6 de HU-02.c4, con `total` `"5000.00"` y `amountPaid` `"2000.00"`
- **WHEN** se corre `simulador cobro-otra-tablet --mesa 6 --dejar-saldo 0.01`
- **THEN** T05 trae `amountPaid` `"4999.99"` y todos sus pedidos con `isPaid` verdadero y `paidAt`: la mesa queda saldada, porque `amountPaid ≥ total − 0.01` (DP-128)
- **WHEN** se corre `simulador cobro-otra-tablet --mesa 6 --dejar-saldo 0`
- **THEN** T05 trae `amountPaid` `"5000.00"`, igual a `total`, y todos sus pedidos siguen con `isPaid` verdadero y `paidAt`
- **AND** la mesa sigue en T05, ocupada: saldar no la cierra

### Requirement: HU-02.h8 · ESC-7 cancela un pedido como comensal, y T05 lo muestra (en parte)

ESC-7 SHALL cancelar, como el comensal, un pedido `pending` o `confirmed` dado, en el momento en que la prueba lo pide, y T05 SHALL devolver el pedido cancelado y el total bajado en su importe.

Criterio heredado, copiado tal cual de [HU-02](../../../../../docs/backlog/historias/HU-02-mesas-activas.md#criterios-de-aceptación) (DP-08). **En parte:** ESC-7 y su efecto en T05 (ticket TK-08). Que el pedido deje de verse en la app en 30 segundos o menos es de TK-09.

> **HU-02.h8 · El comensal cancela un pedido** (RF-6, RNF-2, C3)
>
> - **Dado** que una mesa tiene un pedido en "Pendientes"
> - **Cuando** el comensal lo cancela desde su app
> - **Entonces** el pedido deja de verse en 30 segundos o menos
> - **Y** el total de la mesa baja en su importe

#### Scenario: HU-02.h8 (en parte) · ESC-7 cancela un pedido confirmado y el total baja en su importe

- **GIVEN** `simulador esc-2 --mesa 7 --pedidos 2 --productos 6` corrido, con el `guestId` y los dos `orderIds` de su salida; T05 trae la mesa 7 con `total` `"3000.00"`
- **WHEN** se corre `simulador esc-7 --mesa 7 --invitado <guestId> --pedido <primer orderId>`
- **THEN** la corrida termina con código 0, y el registro tiene la línea de `PUT /orders/:id/cancel` con ese `orderId` y `resultado: "ok"`
- **AND** T05 trae ese pedido en `canceled`, con `cancellationReason` "Cancelado por el cliente", y la mesa con `total` `"1500.00"`: bajó en su importe

### Requirement: HU-04.h2 · Envío a medias: la réplica rechaza el pedido que el comensal canceló y acepta los demás (en parte)

Con un pedido cancelado por ESC-7 justo antes del envío, la réplica SHALL rechazar T08 de ese pedido y aceptar los demás, cada uno en su petición.

Criterio heredado, copiado tal cual de [HU-04](../../../../../docs/backlog/historias/HU-04-cocina-y-cancelacion.md#huecos) (DP-08). **En parte:** el fallo de negocio en el dispositivo: ESC-7 cancela uno de los pedidos justo antes del envío, y la réplica rechaza ese y acepta los demás (ticket TK-08; infraestructura.md, sección 4). Lo que muestra y avisa la app es de TK-12.

> **HU-04.h2 · Envío a medias** (C5, RNF-6)
>
> - **Dado** que una mesa tiene tres pedidos en "Pendientes"
> - **Cuando** el envío a cocina sale bien para dos y falla para uno
> - **Entonces** los dos quedan en "Ingresadas"
> - **Y** el otro sigue en "Pendientes"
> - **Y** la app avisa que un pedido no se mandó

#### Scenario: HU-04.h2 (en parte) · ESC-7 cancela uno de tres pedidos justo antes del envío, y T08 rechaza ese y acepta los otros dos

- **GIVEN** `simulador esc-2 --mesa 8 --pedidos 3 --productos 7` corrido; T05 trae la mesa 8 con tres pedidos `confirmed`
- **WHEN** se corre `simulador esc-7 --mesa 8 --invitado <guestId> --pedido <segundo orderId>`, e inmediatamente el primer mozo llama T08 para cada uno de los tres pedidos, uno por petición
- **THEN** T08 responde 200, 409 y 200: el cancelado se rechaza y los otros dos se aceptan
- **AND** T05 trae los dos aceptados en `in_kitchen` y el cancelado en `canceled`

### Requirement: HU-02.h7 · Mesas ocupadas en el restaurante 2 (ESC-8), que el restaurante 1 no ve (en parte)

ESC-8 SHALL ocupar una mesa y confirmar un pedido en el restaurante 2, y T05 del restaurante 1 no SHALL traerla.

Criterio heredado, copiado tal cual de [HU-02](../../../../../docs/backlog/historias/HU-02-mesas-activas.md#criterios-de-aceptación) (DP-08). **En parte:** mesas ocupadas en el restaurante 2 (ESC-8) (ticket TK-08). Lo que muestra "Órdenes" es de TK-09.

> **HU-02.h7 · Aislamiento** (RNF-7)
>
> - **Dado** que otro restaurante tiene mesas ocupadas
> - **Cuando** el mozo mira "Órdenes"
> - **Entonces** no ve ninguna mesa de ese restaurante

#### Scenario: HU-02.h7 (en parte) · ESC-8 deja una mesa ocupada en el restaurante 2, y T05 del restaurante 1 no la trae

- **WHEN** se corre `simulador esc-2 --restaurante 22222222-2222-4222-8222-222222222222 --mesa 1 --productos 9`, que es ESC-8 (DP-135)
- **THEN** la corrida termina con código 0
- **AND** T05 del restaurante 2, con el JWT de su mozo (`userId` 3), trae la mesa 1 con el pedido `confirmed`
- **AND** T05 del restaurante 1, con el JWT de su primer mozo, no trae ninguna mesa del restaurante 2

### Requirement: HU-01.h6 · Con mesas ocupadas en los dos restaurantes, el mozo del 1 recibe solo las suyas (en parte)

Con mesas ocupadas en los dos restaurantes, T05 SHALL devolverle al primer mozo del restaurante 1 solo las mesas del restaurante 1.

Criterio heredado, copiado tal cual de [HU-01](../../../../../docs/backlog/historias/HU-01-iniciar-sesion.md#criterios-de-aceptación) (DP-08). **En parte:** mesas ocupadas en el restaurante 2 (ESC-8) (ticket TK-08). El inicio de sesión y "Órdenes" son de TK-11.

> **HU-01.h6 · Solo su restaurante** (RNF-7)
>
> - **Dado** que hay mesas ocupadas en dos restaurantes
> - **Cuando** entra un mozo del restaurante A
> - **Entonces** en "Órdenes" ve solo las mesas del restaurante A

#### Scenario: HU-01.h6 (en parte) · con mesas en los dos restaurantes, T05 del primer mozo del restaurante 1 trae solo las del 1

- **GIVEN** la mesa del restaurante 2 de HU-02.h7, ocupada con ESC-8, y otra con `simulador esc-1 --restaurante 22222222-2222-4222-8222-222222222222 --mesa 2`
- **AND** las mesas del restaurante 1 que ocupan los scenarios de HU-02.c4 y HU-02.h8
- **WHEN** el primer mozo del restaurante 1 llama T05 del restaurante 1, y también T05 del restaurante 2
- **THEN** la primera trae solo mesas cuyo `restaurantId` es el del restaurante 1, con las del 1 que están ocupadas
- **AND** la segunda responde 403 (DP-61)

### Requirement: ESC-4 · Pedir ayuda

ESC-4 SHALL pedir ayuda en la mesa del comensal, con `PUT /table-sessions/:id/request-help`, y anotar la petición en el registro.

Origen: alcance del ticket ("ESC-4 · Pedir ayuda en la mesa del comensal") y "Cada acción nueva, con su entrada en el registro del turno". Lo prueba también el scenario de HU-02.c4.

#### Scenario: ESC-4 sin `--invitado` suma un comensal nuevo que pide ayuda

- **GIVEN** la mesa 6 de HU-02.c4, con dos comensales
- **WHEN** se corre `simulador esc-4 --mesa 6` sin `--invitado`
- **THEN** la corrida termina con código 0, el registro tiene la línea de `PUT /table-sessions/:id/request-help` con `resultado: "ok"` y la sesión
- **AND** T05 trae la mesa 6 con tres usuarios y `requestingHelp` en `true`

### Requirement: Una cancelación que la réplica rechaza termina el escenario con un error explícito

Una cancelación de ESC-7 que la réplica rechaza SHALL terminar el escenario con un error explícito, con su línea en el registro, sin reintentar.

Origen: Definition of Done propia de TK-08 ("Una cancelación que la réplica rechaza, por ejemplo de un pedido `in_kitchen`, termina el escenario con un error explícito").

#### Scenario: ESC-7 sobre un pedido en cocina

- **GIVEN** uno de los pedidos de la mesa 8 que HU-04.h2 dejó en `in_kitchen`
- **WHEN** se corre `simulador esc-7 --mesa 8 --invitado <guestId> --pedido <ese orderId>`
- **THEN** la corrida termina con código 1 y un mensaje en stderr que nombra `esc-7`, la petición `PUT /orders/:id/cancel`, el código 409 y el mensaje de la réplica
- **AND** el registro tiene esa línea con `estado: 409` y `resultado: "rechazada"`, una sola vez, y T05 trae el pedido todavía en `in_kitchen`

### Requirement: El cobro de otra tablet deja en T05 lo pagado que se pidió

El cobro de otra tablet SHALL registrar, con la cuenta del segundo mozo del restaurante 1, un cobro manual (T11) que deja lo pagado de la mesa en el valor pedido: un monto, "dejá lo pagado en X" o "dejá el saldo en X", con centavos (DP-134).

Origen: Definition of Done propia de TK-08 ("El cobro de otra tablet deja en T05 lo pagado que se pidió") y el alcance del ticket ("Cobros de otra tablet").

#### Scenario: Un monto fijo con centavos, y un pedido que no se puede cumplir

- **GIVEN** `simulador esc-2 --mesa 7` corrido después de HU-02.h8 (un pedido más, del producto 1, de 4500), con la mesa 7 en `total` `"6000.00"` y `amountPaid` `"0.00"`
- **WHEN** se corre `simulador cobro-otra-tablet --mesa 7 --monto 1234.56`, con `JWT_OTRA_TABLET`
- **THEN** la corrida termina con código 0, su línea de stdout trae `cobro` con `amount` 1234.56 y `amountPaidDespues` `"1234.56"`, y T05 trae la mesa 7 con `amountPaid` `"1234.56"`
- **AND** el registro tiene las líneas de T05 y de `POST /table-sessions/:id/add-payment`, con `comensal: null`, `mozo: {userId: 2}` y el monto
- **WHEN** se corre `simulador cobro-otra-tablet --mesa 7 --dejar-pagado 1000`, que pediría bajar lo pagado
- **THEN** termina con código 1, con un mensaje que dice que lo pagado ya es 1234.56, sin mandar T11, y `amountPaid` no cambia
- **WHEN** se corre `simulador cobro-otra-tablet --mesa 99 --monto 10`, con una mesa que no está en T05 del restaurante 1
- **THEN** termina con código 1, con un mensaje que dice que la mesa no está ocupada, sin mandar T11

### Requirement: El segundo mozo inicia sesión con su cuenta de Firebase, sin dejar secretos en la salida

Sin `JWT_OTRA_TABLET`, el cobro de otra tablet SHALL iniciar sesión como el segundo mozo del restaurante 1 con Firebase y T01, y ni el JWT, ni el ID token, ni la contraseña, ni la API key SHALL aparecer en stdout, en stderr ni en el registro (DP-132).

Origen: el alcance del ticket ("Para los cobros de otra tablet, el simulador inicia sesión con la cuenta del segundo mozo") y DP-132. La prueba es local (DP-43): necesita Firebase y no corre en la CI.

#### Scenario: Local · el cobro de otra tablet con la cuenta real del segundo mozo

- **GIVEN** la réplica con `local.env` (`USE_FIREBASE` activada) y sus datos iniciales recién cargados, y `PRUEBAS_LOCALES=1`, con `FIREBASE_WEB_API_KEY` y `CONTRASENA_MOZO2_R1`; esta prueba se corre sola, porque las demás de la suite ocupan todas las mesas del restaurante 1
- **AND** la mesa 1 del restaurante 1 ocupada con `simulador esc-2 --mesa 1`
- **WHEN** se corre `simulador cobro-otra-tablet --mesa 1 --monto 100` sin `JWT_OTRA_TABLET`
- **THEN** la corrida termina con código 0, y T05 trae `amountPaid` `"100.00"`
- **AND** el registro tiene las líneas de Firebase, T01, T05 y T11 con `mozo: {userId: 2}`
- **AND** stdout, stderr y el registro no tienen ningún `eyJ…`, la contraseña ni la API key
- **WHEN** se corre otra vez con una contraseña equivocada en `CONTRASENA_MOZO2_R1`
- **THEN** termina con código 1 y un mensaje que nombra el método de Firebase y su código, sin la contraseña, la API key ni `?key=`, y sin mandar T01 ni T11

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

### Requirement: HU-07.h2 · La confirmación desde otra tablet (en parte)

`simulador confirmar-otra-tablet --mesa <n> [--solicitud <id>]` SHALL confirmar una solicitud de cobro con T12, con la cuenta del segundo mozo del restaurante 1, como la tablet A (DP-132, DP-213). SHALL leer T06 siempre y elegir la solicitud como `eliminar-otra-tablet` (DP-162): la de `--solicitud`, o la única de la mesa; con ninguna o con varias, o si `--solicitud` es de otra mesa o no está en T06, SHALL terminar con código 1 y un error explícito, sin mandar T12. Si la solicitud no identifica al comensal (DP-186), SHALL terminar con código 1 sin mandar T12: C11 escribiría lo pagado (DP-156). El cuerpo de T12 SHALL ser el de la app: `paymentRequestId`, `userId` (número), `amount`, `noTipAmount`, `method` y `prepaid` falso, leídos de T06, a `POST /table-sessions/<tableSessionId de la solicitud>/pay`. SHALL dejar en stdout una línea JSON con el escenario, el restaurante, la mesa, el `tableSessionId`, el `requestId` y el `amountPaid` que devolvió T12; su línea del registro, `comensal: null`, `mozo` con su `userId`, el `requestId` y el `tableSessionId`, sin JWT, encabezado `Authorization` ni emails. No acepta `--restaurante`.

Criterio heredado, copiado tal cual de [HU-07](../../../../../docs/backlog/historias/HU-07-confirmar-o-eliminar-solicitud.md#huecos) (DP-08). **En parte:** la tablet A, que confirma con la cuenta del segundo mozo, para probar HU-07.h2 con un solo emulador. El criterio completo es de la app (capacidad `confirmar-o-eliminar`).

> **HU-07.h2 · Con dos tablets: la misma solicitud se confirma en las dos** (M-2, RNF-2, README: comportamientos entre tablets y riesgos aceptados)
>
> - **Dado** que las tablets A y B muestran la misma solicitud
> - **Cuando** la tablet A la confirma y, antes de que la tablet B se actualice, el mozo de la tablet B también la confirma
> - **Entonces** la tablet B actualiza las solicitudes antes de confirmar
> - **Y** como la solicitud ya no está, no la confirma
> - **Y** avisa que la solicitud ya no está
> - **Y** queda un solo cobro registrado

#### Scenario: HU-07.h2 (en parte) · el segundo mozo confirma una solicitud, lo pagado sube en su `noTipAmount` y la solicitud deja de estar en T06

- **GIVEN** una mesa del restaurante 1 ocupada con ESC-1, con pedidos de ESC-2, y una solicitud de ESC-5 (`--monto 100 --propina 10 --metodo POS`), con `JWT_OTRA_TABLET`
- **WHEN** se corre `simulador confirmar-otra-tablet --mesa <n>`
- **THEN** la corrida termina con código 0, y su línea de stdout trae el `requestId` de la solicitud, el restaurante 1, el `tableSessionId` de la mesa y el `amountPaid` de T12
- **AND** T05 del primer mozo trae lo pagado de la mesa 100 más alto que antes, y T06 ya no trae la solicitud
- **AND** la línea de `POST /table-sessions/:id/pay` del registro tiene `comensal: null`, `mozo` con `userId` 2, el `requestId` y el `tableSessionId`, y ningún JWT, `Authorization` ni email

#### Scenario: La confirmación desde otra tablet no adivina la solicitud ni confirma una sin comensal

- **GIVEN** la mesa del scenario anterior
- **WHEN** se corre `simulador confirmar-otra-tablet --mesa <n>` sin solicitudes en la mesa; después, con dos solicitudes de ESC-5; después, con `--solicitud` de una solicitud de otra mesa; y después, con `--solicitud` de una solicitud de ESC-6 (`userId` "guest") de la mesa
- **THEN** las cuatro terminan con código 1, con un mensaje que nombra el motivo (sin solicitudes; cuántas hay, con sus ids; de qué mesa es; sin comensal identificado), sin ninguna línea de `POST …/pay` en el registro, y lo pagado de la mesa en T05 no cambia
- **WHEN** se corre `simulador confirmar-otra-tablet --solicitud 3f0c`, sin `--mesa`, o con `--restaurante`
- **THEN** termina con código 2, sin mandar ninguna petición
