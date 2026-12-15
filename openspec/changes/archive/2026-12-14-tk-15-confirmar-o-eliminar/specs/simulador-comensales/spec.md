## ADDED Requirements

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
