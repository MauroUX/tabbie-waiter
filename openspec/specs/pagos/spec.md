# pagos Specification

## Purpose
La pantalla "Pagos" de la app del mozo y el indicador sobre "Pagos" en la navegación principal: por cada mesa activa de su restaurante, las solicitudes de cobro presencial que tiene que ir a cobrar, al día con la consulta periódica, los eventos y el Monitor de conexión, sin las de MercadoPago y sin datos sensibles.

## Requirements

### Requirement: HU-06.c1 · Una tarjeta por mesa activa

"Pagos" SHALL mostrar una tarjeta por cada mesa activa que tiene Salón (T05), con el `testTag` `pagos-mesa-N` y el título "Mesa N", en una grilla con desplazamiento solo vertical, ordenada por número de mesa ascendente (guía, secciones 1.2 y 5.4). Cada solicitud SHALL ir en la tarjeta de la mesa cuya sesión es la de la solicitud (`tableSessionId`). Una tarjeta sin solicitudes que mostrar SHALL decir "Sin solicitudes de cobro". Una solicitud de una sesión que no es una mesa activa de Salón MUST NOT verse ni contarse. "Pagos" SHALL tener sus estados de carga ("Cargando pagos…", hasta que Salón tiene mesas y T06 respondió una vez), de error ("No se pudieron cargar los pagos", con "Volver a cargar", solo sin datos) y vacío ("No hay mesas ocupadas"), con los textos de la guía, sección 6.3 (DoD de Frontend). Sin datos y sin comunicación, SHALL seguir en carga, con el aviso de la navegación arriba (DP-121).

Criterio heredado, copiado tal cual de [HU-06](../../../../../docs/backlog/historias/HU-06-solicitudes-y-cobros.md#camino-feliz-1) (DP-08).

> **HU-06.c1 · Una tarjeta por mesa activa**
>
> - **Dado** que hay dos mesas activas y una de ellas no tiene solicitudes ni cobros
> - **Cuando** el mozo abre "Pagos"
> - **Entonces** ve una tarjeta por cada mesa activa
> - **Y** la tarjeta de la mesa sin solicitudes ni cobros aparece vacía

#### Scenario: HU-06.c1 · Dos mesas activas, una sin solicitudes, dan dos tarjetas y la vacía dice "Sin solicitudes de cobro"

- **GIVEN** que T05 devuelve las mesas 1 y 2 con sesión activa, y T06 devuelve una solicitud presencial de la sesión de la mesa 1 y ninguna de la mesa 2
- **WHEN** el mozo abre "Pagos"
- **THEN** ve dos tarjetas, `pagos-mesa-1` y `pagos-mesa-2`, en ese orden
- **AND** la tarjeta de la mesa 2 dice "Sin solicitudes de cobro" y no tiene ningún ítem
- **AND** una solicitud de T06 de una sesión que no está en T05 no aparece en ninguna tarjeta ni en el indicador
- Se prueba en la suite (Cobros y "Pagos" con MockWebServer, y la pantalla con Compose UI test) y en el dispositivo, con ESC-1 en las mesas 1 y 2 y ESC-5 en la mesa 1.

### Requirement: HU-06.c2 · Ítem de una solicitud presencial

Cada solicitud presencial SHALL verse como un ítem dentro de la tarjeta de su mesa, con el `testTag` `solicitud-<requestId>`, de la más antigua a la más nueva (guía, sección 5.5): el nombre del comensal (`userName`); el monto sin propina (`noTipAmount`, o `amount` si no viene), con el formato `$ 1.500,00` (guía, sección 6.1); "Propina $ 150,00" solo si `amount − noTipAmount` es mayor que cero; la etiqueta del medio de pago ("Efectivo" para `Cash`, "POS" para `POS`, comparados sin mayúsculas, y el valor tal cual para otro); y los botones "Confirmar pago" y "Eliminar". Hasta TK-15, tocar esos botones MUST NOT mandar ninguna petición ni cambiar la pantalla. Una solicitud de MercadoPago (`method` `Mercadopago`, sin distinguir mayúsculas, o `requestId` que empieza con `mp-`) MUST NOT verse (DP-38).

Criterio heredado, copiado tal cual de [HU-06](../../../../../docs/backlog/historias/HU-06-solicitudes-y-cobros.md#camino-feliz-1) (DP-08).

> **HU-06.c2 · Ítem de una solicitud presencial**
>
> - **Dado** que el mozo está en "Pagos"
> - **Cuando** un comensal pide pagar en persona $1500
> - **Entonces** en la tarjeta de su mesa aparece un ítem con el nombre del comensal, $1500 y el tipo de pago que eligió
> - **Y** el ítem tiene los botones "Confirmar pago" y "Eliminar"

#### Scenario: HU-06.c2 · Una solicitud de $1500 por POS aparece en su mesa con el nombre, el monto, el tipo de pago y los dos botones

- **GIVEN** que el mozo está en "Pagos" con la mesa 1 activa
- **WHEN** un comensal de la mesa 1 pide pagar en persona $1500 por POS, con $150 de propina (`amount` 1650, `noTipAmount` 1500)
- **THEN** en `pagos-mesa-1` aparece un ítem con el nombre del comensal, "$ 1.500,00", "Propina $ 150,00" y "POS"
- **AND** el ítem tiene los botones "Confirmar pago" y "Eliminar", y tocarlos no manda ninguna petición
- **AND** una solicitud con `method` `Mercadopago`, y otra con `requestId` `mp-…` y `method` `POS`, no aparecen en la tarjeta
- **AND** una solicitud sin propina (`amount` = `noTipAmount`) no muestra la línea de la propina
- Se prueba en la suite y en el dispositivo, con ESC-5 en la mesa 1 (`--monto 1500 --propina 150 --metodo POS`). Las de MercadoPago, solo en la suite: el simulador no las crea (DP-38).

### Requirement: HU-06.h1 · Tiempo de una solicitud

Con conexión, una solicitud que llega por `in-person-payment-request` SHALL aparecer en la tarjeta de su mesa en 2 s o menos desde que el comensal la pide (RNF-1), y el indicador sobre "Pagos" SHALL subir en uno. El indicador SHALL contar las solicitudes que se ven en "Pagos" y nada más: las presenciales de las mesas activas de Salón. MUST NOT contar las de MercadoPago. Con 0 MUST NOT verse; desde 100 SHALL decir "99+"; su descripción accesible SHALL decir "1 solicitud de cobro" o "N solicitudes de cobro" (guía, secciones 4.6 y 6.3). SHALL verse en cualquier sección.

Criterio heredado, copiado tal cual de [HU-06](../../../../../docs/backlog/historias/HU-06-solicitudes-y-cobros.md#huecos) (DP-08).

> **HU-06.h1 · Tiempo de una solicitud** (RNF-1)
>
> - **Dado** que hay conexión
> - **Cuando** un comensal pide pagar en persona
> - **Entonces** el ítem aparece en la tarjeta de su mesa en 2 segundos o menos
> - **Y** el número de "Pagos" sube en uno

#### Scenario: HU-06.h1 · Con conexión, la solicitud aparece en 2 s o menos y el indicador sube en uno

- **GIVEN** que hay conexión y el indicador sobre "Pagos" muestra N
- **WHEN** un comensal de una mesa activa pide pagar en persona
- **THEN** el ítem aparece en la tarjeta de su mesa en 2 s o menos desde que el simulador mandó la petición
- **AND** el indicador muestra N + 1, también con "Órdenes" a la vista
- **AND** una solicitud de MercadoPago que llega por el mismo evento no aparece ni cambia el indicador
- Se prueba en la suite (el evento cambia la pantalla y el indicador sin esperar a T06; los bordes 0/1 y 99/100 de la insignia) y en el dispositivo, con 5 repeticiones de ESC-5 medidas con los relojes comparados (DP-113).

### Requirement: HU-06.h3 · Con dos tablets: eliminación

Una solicitud eliminada en otra tablet SHALL dejar de verse en "Pagos" en 30 s o menos, por `in-person-payment-request-deleted` o, si el evento no llega, por la consulta siguiente de T06, y el indicador SHALL bajar en uno (RF-22).

Criterio heredado, copiado tal cual de [HU-06](../../../../../docs/backlog/historias/HU-06-solicitudes-y-cobros.md#huecos) (DP-08).

> **HU-06.h3 · Con dos tablets: eliminación** (RF-22, README)
>
> - **Dado** que las tablets A y B muestran la misma solicitud
> - **Cuando** el mozo de la tablet A la elimina
> - **Entonces** la tablet B deja de mostrarla en 30 segundos o menos
> - **Y** su número de "Pagos" baja en uno

#### Scenario: HU-06.h3 · La solicitud eliminada en la tablet A deja de verse en la B en 30 s o menos y su indicador baja en uno

- **GIVEN** que la tablet B (el emulador, con el primer mozo) muestra en "Pagos" una solicitud de la mesa 1, con el indicador en N
- **WHEN** el mozo de la tablet A (el simulador, con el segundo mozo, `eliminar-otra-tablet`) la elimina
- **THEN** la tablet B deja de mostrarla en 30 s o menos
- **AND** su indicador muestra N − 1
- Se prueba en la suite (el evento y, sin evento, la T06 siguiente) y en el dispositivo, con la captura de la tablet B antes y después y la línea del simulador como la tablet A. Mientras "Eliminar" no exista en la app, la tablet A es el simulador (TK-14, requisitos de prueba).

### Requirement: HU-06.h4 · Solicitud resuelta por otra vía

Una solicitud que desaparece de T06 sin evento (un cobro que salda la mesa, el cierre de la mesa o el vencimiento, C9) SHALL dejar de verse en 30 s o menos, y el indicador SHALL bajar. Una mesa que deja de estar activa SHALL salir de "Pagos" con sus solicitudes, aunque T06 todavía las traiga.

Criterio heredado, copiado tal cual de [HU-06](../../../../../docs/backlog/historias/HU-06-solicitudes-y-cobros.md#huecos) (DP-08).

> **HU-06.h4 · Solicitud resuelta por otra vía** (RF-22, C9, RNF-2)
>
> - **Dado** que una mesa tiene una solicitud pendiente
> - **Cuando** la solicitud se resuelve por otra vía: un cobro que deja la mesa saldada, el cierre de la mesa o el vencimiento de la solicitud
> - **Entonces** deja de verse en 30 segundos o menos
> - **Y** el número de "Pagos" baja

#### Scenario: HU-06.h4 · Saldada, cerrada o vencida, la solicitud deja de verse en 30 s o menos y el indicador baja

- **GIVEN** que la mesa 1 tiene una solicitud pendiente a la vista en "Pagos"
- **WHEN** la solicitud se resuelve por otra vía: un cobro de otra tablet que deja la mesa saldada (`cobro-otra-tablet --dejar-saldo 0`), el cierre de la mesa desde otra tablet (`cerrar-otra-tablet`) o su vencimiento
- **THEN** deja de verse en 30 s o menos desde el cobro, el cierre o el vencimiento
- **AND** el indicador baja
- Se prueba en la suite (T06 que ya no la trae; la mesa que sale de T05 con T06 que todavía la trae) y en el dispositivo, una vez por cada vía, con la réplica recreada con un vencimiento corto para la tercera.

### Requirement: HU-06.h5 · Solicitud creada durante un corte

Al volver la comunicación, la solicitud que se creó durante el corte SHALL aparecer en 5 s o menos (RNF-4), porque Cobros consulta T06 en el momento de la vuelta (DP-118), y el indicador SHALL contarla. Durante el corte, "Pagos" SHALL conservar lo que tenía, con el aviso de la navegación arriba (P-12).

Criterio heredado, copiado tal cual de [HU-06](../../../../../docs/backlog/historias/HU-06-solicitudes-y-cobros.md#huecos) (DP-08).

> **HU-06.h5 · Solicitud creada durante un corte** (RNF-4)
>
> - **Dado** que un comensal pidió pagar en persona mientras la tablet estaba sin conexión
> - **Cuando** vuelve la conexión
> - **Entonces** el ítem aparece en 5 segundos o menos
> - **Y** el número de "Pagos" lo cuenta

#### Scenario: HU-06.h5 · La solicitud pedida sin red aparece en 5 s o menos al volver la red y el indicador la cuenta

- **GIVEN** que la tablet está sin red (modo avión), con el aviso sin conexión arriba de "Pagos" y las tarjetas que tenía
- **AND** un comensal de la mesa 1 pidió pagar en persona durante el corte
- **WHEN** vuelve la red
- **THEN** el ítem aparece en la tarjeta de la mesa 1 en 5 s o menos desde que la réplica vuelve a responder
- **AND** el indicador lo cuenta
- Se prueba en la suite (la T06 de la reconexión trae la solicitud nueva) y en el dispositivo, con la red del emulador cortada (DP-145, "sin red"; "sin respuesta" no aplica: la réplica en pausa tampoco le responde al simulador).

### Requirement: HU-06.h6 · Sin datos sensibles

"Pagos" SHALL mostrar a cada comensal identificado por su nombre y MUST NOT mostrar ningún email, ni ningún dato de O4 que traigan T05, T06 o los eventos (RF-9). El nombre del comensal es un dato sensible (DP-84): MUST NOT llegar al registro de diagnóstico, a Logcat ni al registro de OkHttp (PA-6), tampoco por la representación en texto de una solicitud.

Criterio heredado, copiado tal cual de [HU-06](../../../../../docs/backlog/historias/HU-06-solicitudes-y-cobros.md#huecos) (DP-08).

> **HU-06.h6 · Sin datos sensibles** (RF-9, O4)
>
> - **Dado** que hay solicitudes y cobros en una mesa
> - **Cuando** el mozo mira su tarjeta
> - **Entonces** cada comensal aparece por su nombre
> - **Y** no se ve ningún email

#### Scenario: HU-06.h6 · Con solicitudes y cobros en la mesa, la tarjeta muestra los nombres y ningún email, y el registro tampoco tiene los nombres

- **GIVEN** que la mesa 1 tiene solicitudes y cobros, y T05, T06, T07 y los eventos traen nombres y emails de comensales y las credenciales de cobro del restaurante
- **WHEN** el mozo mira su tarjeta en "Pagos"
- **THEN** cada comensal de una solicitud aparece por su nombre
- **AND** no se ve ningún email ni ningún texto con "@" en la pantalla
- **AND** el registro de diagnóstico no tiene ningún nombre ni email de comensal, ni con solicitudes que llegan por T06, por el evento o por un evento ilegible
- Se prueba en la suite (pantalla y registro, con MockWebServer) y en el dispositivo, con ESC-5 y un cobro de otra tablet en la mesa 1.

### Requirement: HU-06.h7 · Solicitud sin comensal identificado

Una solicitud cuyo `userId` no es un entero mayor que cero (falta, `"guest"`, `"0"`, negativo, con decimales o texto vacío) SHALL mostrar "Comensal sin identificar" con el icono `person_off` en lugar del nombre, aunque traiga `userName` (C11, DP-161), y SHALL contarse en el indicador. Su ítem SHALL verse como la variante "Sin comensal identificado" de la guía (sección 5.5, P-05): la explicación de RF-25 del lote 1 (DS-26) y "Confirmar pago" deshabilitado, con "Eliminar" disponible.

Criterio heredado, copiado tal cual de [HU-06](../../../../../docs/backlog/historias/HU-06-solicitudes-y-cobros.md#huecos) (DP-08).

> **HU-06.h7 · Solicitud sin comensal identificado**
>
> - **Dado** que una solicitud no identifica al comensal
> - **Cuando** el mozo mira el ítem
> - **Entonces** en lugar del nombre dice "Comensal sin identificar"

#### Scenario: HU-06.h7 · La solicitud con `userId` "guest" dice "Comensal sin identificar" aunque traiga nombre

- **GIVEN** que una solicitud de la mesa 3 trae `userId` `"guest"` y un `userName`
- **WHEN** el mozo mira el ítem
- **THEN** en lugar del nombre dice "Comensal sin identificar", y el nombre no aparece
- **AND** con `userId` `"1"` el ítem muestra el nombre, y con `userId` `"0"`, ausente o vacío dice "Comensal sin identificar"
- Se prueba en la suite (los dos lados del borde) y en el dispositivo, con ESC-6 (DP-161).
