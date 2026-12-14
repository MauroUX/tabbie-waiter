# ordenes Specification

## Purpose
La navegación principal de la app del mozo y la pantalla "Órdenes": una tarjeta por cada mesa ocupada de su restaurante, con sus comensales, su ocupación, lo pagado, el pedido de ayuda y el cronómetro de demora con el color de cada umbral, y sus pedidos por categoría en las pestañas "Pendientes" e "Ingresadas", siempre al día con la consulta periódica, los eventos y el Monitor de conexión; y "Mandar a cocina" desde la tarjeta de "Pendientes", con las reglas comunes de las acciones: revisión previa, bloqueo, sin reintentos, actualización posterior y aviso de resultado.

## Requirements

### Requirement: HU-02.c1 · Navegación principal

Con la sesión iniciada, la app SHALL mostrar la navegación principal: una barra lateral, a la izquierda y de alto completo, con el logo y los ítems "Órdenes" y "Pagos", con "Órdenes" activa al entrar. El ítem activo SHALL exponer la propiedad `selected` de accesibilidad. La barra SHALL verse en cualquier pantalla de la operación, y el aviso sin conexión SHALL ir arriba del contenido, a la derecha de la barra (guía, secciones 1.2, 4.6 y 4.9). "Pagos" SHALL poder tocarse y mostrar la pantalla "Pagos" (TK-14; reemplaza el estado provisorio de DP-147).

Criterio heredado, copiado tal cual de [HU-02](../../../../../docs/backlog/historias/HU-02-mesas-activas.md#criterios-de-aceptación) (DP-08).

> **HU-02.c1 · Navegación principal**
>
> - **Dado** que el mozo inició sesión
> - **Cuando** mira la pantalla de la operación
> - **Entonces** ve la navegación principal con "Órdenes" y "Pagos"

#### Scenario: HU-02.c1 · Con la sesión iniciada, la barra lateral muestra "Órdenes", activa, y "Pagos"

- **GIVEN** que el mozo inició sesión
- **WHEN** mira la pantalla de la operación
- **THEN** ve la barra lateral con "Órdenes" y "Pagos", y "Órdenes" está activa (`selected`) y "Pagos" no
- **AND** al tocar "Pagos", "Pagos" pasa a estar activa, se ve la pantalla "Pagos" y la barra sigue a la vista; al tocar "Órdenes", vuelve "Órdenes" en la pestaña en que estaba
- **AND** con el aviso sin conexión a la vista, la barra sigue a la vista y el aviso queda arriba del contenido, a la derecha de la barra, en "Órdenes" y en "Pagos"
- Se prueba en la suite, con Compose UI test sobre la pantalla con cada estado puesto directo, y en el dispositivo dentro del E2E (paso 2).

### Requirement: HU-02.c2 · Una tarjeta por mesa ocupada

"Órdenes" SHALL mostrar una tarjeta por cada mesa con sesión activa que devuelve T05 para el restaurante de la sesión, con el `testTag` `mesa-N` y el título "Mesa N", en una grilla con desplazamiento solo vertical, ordenada por número de mesa ascendente (guía, sección 1.2). Una mesa sin sesión activa MUST NOT tener tarjeta. Dentro de cada tarjeta, los pedidos SHALL ir agrupados por la `category` de su producto, en un bloque por categoría con el nombre de la categoría y una fila por ítem: "<cantidad> × <producto>" y, debajo, las opciones elegidas separadas por " · " (guía, sección 5.1). El orden de las categorías y de las filas MUST NOT cambiar entre una consulta y la siguiente si T05 no cambió (DP-141). Un ítem sin categoría, sin producto o con la categoría "Otros" (comparada sin mayúsculas ni tildes) SHALL ir en el bloque "Otros", que es uno solo y el último (DP-140, DP-141). Un pedido de la pestaña que llega sin ítems SHALL verse como una fila "Pedido sin detalle" en ese bloque, y no como "Sin pedidos" (DP-142). La tarjeta MUST NOT mostrar ningún email ni credencial de cobro (O4).

Criterio heredado, copiado tal cual de [HU-02](../../../../../docs/backlog/historias/HU-02-mesas-activas.md#criterios-de-aceptación) (DP-08).

> **HU-02.c2 · Una tarjeta por mesa ocupada**
>
> - **Dado** que el restaurante tiene tres mesas ocupadas, cada una con pedidos sin mandar a cocina, y dos libres
> - **Cuando** el mozo abre la pestaña "Pendientes" de "Órdenes"
> - **Entonces** ve tres tarjetas, una por cada mesa ocupada, y ninguna de las mesas libres
> - **Y** en cada tarjeta los pedidos aparecen agrupados por categoría

#### Scenario: HU-02.c2 · Tres mesas ocupadas con pedidos confirmados y dos libres dan tres tarjetas, con los pedidos por categoría

- **GIVEN** que T05 devuelve cinco mesas del restaurante de la sesión: la 1, la 2 y la 4 con sesión activa y pedidos `confirmed`, y la 3 y la 5 sin sesión activa
- **AND** los pedidos de la mesa 1 traen productos de dos categorías ("Entradas" y "Bebidas") y uno con opciones elegidas
- **WHEN** el mozo abre la pestaña "Pendientes" de "Órdenes"
- **THEN** ve tres tarjetas, `mesa-1`, `mesa-2` y `mesa-4`, en ese orden, y ninguna `mesa-3` ni `mesa-5`
- **AND** en la tarjeta de la mesa 1 ve un bloque "Bebidas" y después uno "Entradas", cada uno con sus filas ("2 × Limonada"; "1 × Provoleta" con "Con chimichurri" debajo), y ningún producto de otra categoría dentro de cada bloque
- **AND** con la misma respuesta de T05 repetida, con los pedidos en otro orden, las tarjetas, los bloques y las filas quedan en el mismo orden
- **AND** un ítem sin `category`, y uno sin producto, aparecen en el bloque "Otros", al final de la tarjeta
- **AND** en la pantalla no aparece ningún email ni token de MercadoPago de los que trae la respuesta
- Se prueba en la suite: Salón con MockWebServer y la pantalla con Compose UI test. En el dispositivo, el E2E (paso 2) lo comprueba con las mesas 4 y 5 y sus productos.

### Requirement: HU-02.c3 · Pestañas "Pendientes" e "Ingresadas"

"Órdenes" SHALL tener dos pestañas, "Pendientes" e "Ingresadas", arriba de la grilla, y SHALL abrir en "Pendientes". La pestaña activa SHALL exponer la propiedad `selected` de accesibilidad. "Pendientes" SHALL mostrar solo los pedidos `confirmed`, e "Ingresadas" solo los `in_kitchen`. Los `canceled` MUST NOT verse en ninguna (RF-6). Un estado que la app no conoce MUST NOT verse.

Criterio heredado, copiado tal cual de [HU-02](../../../../../docs/backlog/historias/HU-02-mesas-activas.md#criterios-de-aceptación) (DP-08).

> **HU-02.c3 · Pestañas "Pendientes" e "Ingresadas"**
>
> - **Dado** que una mesa tiene un pedido confirmado que no se mandó a cocina y otro que ya se mandó
> - **Cuando** el mozo mira las dos pestañas de "Órdenes"
> - **Entonces** en "Pendientes" ve solo el primero
> - **Y** en "Ingresadas" ve solo el segundo

#### Scenario: HU-02.c3 · Un pedido `confirmed` se ve solo en "Pendientes" y uno `in_kitchen` solo en "Ingresadas"

- **GIVEN** que T05 devuelve la mesa 2 con tres pedidos: uno `confirmed` (Flan casero), uno `in_kitchen` (Milanesa napolitana) y uno `canceled` (Agua mineral)
- **WHEN** el mozo mira las dos pestañas de "Órdenes"
- **THEN** "Órdenes" abre en "Pendientes", que está `selected`, y en la tarjeta de la mesa 2 se ve "Flan casero" y no "Milanesa napolitana" ni "Agua mineral"
- **AND** al tocar "Ingresadas", esa pestaña queda `selected`, y en la tarjeta de la mesa 2 se ve "Milanesa napolitana" y no "Flan casero" ni "Agua mineral"
- Se prueba en la suite: la separación en Salón y las pestañas en la pantalla.

### Requirement: HU-02.c4 · Datos de la tarjeta

La tarjeta de cada mesa en "Órdenes" (`mesa-N`) SHALL mostrar, en las dos pestañas (guía, sección 5.1; O-08):

- **en la cabecera**, debajo de "Mesa N": los comensales (`comensales-mesa-N`) con el icono `group`, "1 comensal" o "N comensales", seguido de " · " y los nombres que se pueden mostrar, separados por comas (D2); y la ocupación (`ocupacion-mesa-N`) con el icono `schedule`, "Ocupada hace menos de 1 min", "Ocupada hace 25 min" u "Ocupada hace 1 h 05 min", contada desde el `createdAt` de la sesión de mesa (D5);
- **debajo de la cabecera**, la línea de los montos (`montos-mesa-N`): "Pagado $ 2.000,00 de $ 5.000,00", con los montos en el formato de la guía (6.1), leídos del texto decimal de `amountPaid` y `total` sin pasar por punto flotante; con `total` nulo o $ 0,00, "Sin consumo" (DS-27);
- **si la sesión trae `requestingHelp` en `true`**, la píldora "Pide ayuda" (`ayuda-mesa-N`), con la descripción accesible "Pedido de ayuda" (guía, 5.3).

Una mesa sin usuarios en T05 MUST NOT mostrar la fila de los comensales, y una sin `createdAt` legible MUST NOT mostrar la de la ocupación. La ocupación SHALL avanzar sola, con el tic de la pantalla (D6).

Criterio heredado, copiado tal cual de [HU-02](../../../../../docs/backlog/historias/HU-02-mesas-activas.md#criterios-de-aceptación) (DP-08).

> **HU-02.c4 · Datos de la tarjeta**
>
> - **Dado** que una mesa está ocupada hace 25 minutos, tiene dos comensales, un total de $5000, $2000 pagados y un pedido de ayuda
> - **Cuando** el mozo mira su tarjeta
> - **Entonces** ve los dos comensales, el total de $5000, $2000 pagados, 25 minutos de ocupación y el ícono de ayuda

#### Scenario: HU-02.c4 · Una mesa ocupada hace 25 min, con Ana y Beto, $ 5.000,00 de total, $ 2.000,00 pagados y ayuda, muestra todo en su tarjeta

- **GIVEN** que T05 devuelve la mesa 4 con una sesión de `createdAt` 25 minutos antes de la hora del reloj controlado, dos usuarios con `name` "Ana" y "Beto", `total` "5000.00", `amountPaid` "2000.00" y `requestingHelp` `true`
- **WHEN** el mozo mira la tarjeta `mesa-4`
- **THEN** ve "2 comensales · Ana, Beto", "Ocupada hace 25 min", "Pagado $ 2.000,00 de $ 5.000,00" y la píldora "Pide ayuda"
- **AND** con `requestingHelp` en `false` la píldora no está
- **AND** con `total` "0.00", o sin `total`, la línea dice "Sin consumo"
- **AND** la ocupación pasa de "Ocupada hace 25 min" a "Ocupada hace 26 min" cuando el reloj avanza un minuto, sin otra consulta
- Se prueba en la suite (Salón con MockWebServer, las reglas con un reloj fijo y la pantalla con Compose UI test) y en el dispositivo, con ESC-1 de dos comensales, ESC-2, ESC-4 y `cobro-otra-tablet --dejar-pagado 2000` en la mesa 1. En el dispositivo, los invitados de ESC-1 no tienen nombre, así que se ve "2 comensales" (D2), y la ocupación se compara con el `createdAt` de T05, porque no se esperan 25 minutos.

### Requirement: HU-02.c5 · Color según la demora

Una mesa con pedidos `confirmed` o `in_kitchen` que no está saldada SHALL mostrar, a la derecha de "Mesa N", la píldora del cronómetro (`cronometro-mesa-N`) con el tiempo transcurrido desde el `confirmedAt` más antiguo de esos pedidos, en `mm:ss` hasta 59:59 y en `h:mm:ss` desde una hora (guía, 5.2 y 6.1). La cabecera (`cabecera-mesa-N`) y la píldora SHALL tomar el nivel que corresponde a ese tiempo con los umbrales `yellowTicketSeconds`, `redTicketSeconds` y `redPulseTicketSeconds` de la mesa (D3, D4):

| Nivel | Cuándo | Cabecera | Píldora | Icono |
|---|---|---|---|---|
| 0 · En tiempo | No superó ningún umbral | `demora0Cabecera`, texto `texto` | Blanca, texto `texto` | `schedule` |
| 1 · Amarillo | Superó el primero | `demora1Cabecera`, texto `texto` | Blanca, texto `texto` | `hourglass_bottom` |
| 2 · Rojo | Superó el segundo | `demora2Cabecera`, texto `texto` | `demora2Pildora`, texto `textoSobreColor` | `warning` |
| 3 · Rojo parpadeante | Superó el tercero | `demora3Cabecera` en los segundos pares y `demora3CabeceraAlterna` en los impares, texto `textoSobreColor` | Blanca, texto `demora3TextoPildora` | `error` |

"Superó" SHALL ser estrictamente mayor, en segundos enteros. La descripción accesible de la píldora SHALL decir el tiempo y el nivel (D9). El tiempo y el parpadeo SHALL avanzar con un solo tic por pantalla, así todas las tarjetas del tercer nivel alternan en fase (DS-21, D6), y la píldora MUST NOT cambiar de ancho mientras cuenta dentro de un mismo formato.

Criterio heredado, copiado tal cual de [HU-02](../../../../../docs/backlog/historias/HU-02-mesas-activas.md#criterios-de-aceptación) (DP-08).

> **HU-02.c5 · Color según la demora**
>
> - **Dado** que el restaurante configuró sus tres umbrales de demora
> - **Cuando** el pedido confirmado más antiguo de la mesa supera cada umbral
> - **Entonces** la tarjeta pasa a amarillo al superar el primero, a rojo al superar el segundo y a rojo parpadeante al superar el tercero
> - **Y** el cronómetro muestra el tiempo transcurrido desde ese pedido

#### Scenario: HU-02.c5 · Con los umbrales 60, 120 y 180 s, la cabecera pasa a amarillo a los 61 s, a rojo a los 121 s y a rojo parpadeante a los 181 s, y la píldora muestra el tiempo

- **GIVEN** que T05 devuelve la mesa 1 con los umbrales 60, 120 y 180 s, un pedido `confirmed` y otro `in_kitchen`, el más antiguo con `confirmedAt` en la hora T, y la mesa sin saldar
- **WHEN** el reloj controlado marca T + 60 s, T + 61 s, T + 120 s, T + 121 s, T + 180 s y T + 181 s
- **THEN** la píldora dice "01:00", "01:01", "02:00", "02:01", "03:00" y "03:01", y la cabecera está en el nivel 0, 1, 1, 2, 2 y 3, con su color, su icono y su descripción accesible
- **AND** en el nivel 3, la cabecera es `demora3Cabecera` en un segundo par y `demora3CabeceraAlterna` en el siguiente, y dos mesas del nivel 3 tienen el mismo color en el mismo segundo
- **AND** con T + 3599 s dice "59:59" y con T + 3600 s, "1:00:00"; la píldora mide lo mismo en "10:00" que en "11:11"
- **AND** un pedido `canceled` con un `confirmedAt` más antiguo no cambia el tiempo, y una mesa sin pedidos `confirmed` ni `in_kitchen` no tiene píldora y queda en el nivel 0
- Se prueba en la suite: las reglas con cada lado de cada borde (D3, D4) y la pantalla con Compose UI test y el reloj controlado, leyendo el color de la cabecera en su imagen. En el dispositivo, con los umbrales del restaurante 1, con ESC-1 y ESC-2 en la mesa 1, se ve cada nivel y se capturan los cuatro, el tercero en sus dos fases.

### Requirement: HU-02.h1 · Una mesa que se ocupa

Una mesa que pasa a tener sesión activa SHALL aparecer en "Pendientes" con la próxima respuesta de T05, que sale cada 1 s (DP-115), con la línea "Sin pedidos" en su tarjeta. Una mesa ocupada cuyos pedidos están todos cancelados SHALL contar como sin pedidos (DP-142).

Criterio heredado, copiado tal cual de [HU-02](../../../../../docs/backlog/historias/HU-02-mesas-activas.md#criterios-de-aceptación) (DP-08).

> **HU-02.h1 · Una mesa que se ocupa** (RNF-2)
>
> - **Dado** que el mozo está en la pestaña "Pendientes" de "Órdenes"
> - **Cuando** un comensal ocupa una mesa libre
> - **Entonces** la tarjeta de esa mesa aparece en 30 segundos o menos, con el texto "Sin pedidos"

#### Scenario: HU-02.h1 · La mesa 6, que ocupa ESC-1, aparece en "Pendientes" con "Sin pedidos" en 30 s o menos

- **GIVEN** que el mozo inició sesión en el emulador y está en la pestaña "Pendientes" de "Órdenes", con la mesa 6 del restaurante 1 libre
- **WHEN** el simulador ocupa la mesa 6 con `esc-1 --mesa 6`
- **THEN** la tarjeta `mesa-6` aparece en "Pendientes", con "Sin pedidos" adentro, 30 s o menos después de que la prueba le pidió a la máquina ocupar la mesa
- **AND**, en la suite, una mesa que llega en una consulta con sesión activa y sin pedidos, o con todos sus pedidos `canceled`, sale en "Pendientes" con "Sin pedidos" y no sale en "Ingresadas"
- Se prueba en el dispositivo, contra la réplica con `local.env`, y en la suite.

### Requirement: HU-02.h2 · Una mesa sin pedidos en una pestaña

En "Pendientes" SHALL ir cada mesa con algún pedido `confirmed` y cada mesa sin ningún pedido que no esté cancelado, esta con "Sin pedidos". Una mesa con pedidos solo `in_kitchen` MUST NOT ir en "Pendientes". En "Ingresadas" SHALL ir solo cada mesa con algún pedido `in_kitchen` (DP-142). Una pestaña sin ninguna mesa, con mesas ocupadas, SHALL mostrar su estado vacío: "Pendientes", "No hay pedidos pendientes" (DP-142); "Ingresadas", "No hay pedidos en cocina" (O-07). Sin mesas ocupadas, las dos pestañas SHALL mostrar "No hay mesas ocupadas" (O-03).

Criterio heredado, copiado tal cual de [HU-02](../../../../../docs/backlog/historias/HU-02-mesas-activas.md#criterios-de-aceptación) (DP-08).

> **HU-02.h2 · Una mesa sin pedidos en una pestaña** (RF-5, RF-6)
>
> - **Dado** que la mesa 3 está ocupada y tiene pedidos solo en "Ingresadas", y la mesa 6 está ocupada y todavía no tiene ningún pedido
> - **Cuando** el mozo mira las dos pestañas de "Órdenes"
> - **Entonces** en "Pendientes" ve la tarjeta de la mesa 6, con el texto "Sin pedidos", y no ve la de la mesa 3
> - **Y** en "Ingresadas" ve la tarjeta de la mesa 3 y no ve la de la mesa 6

#### Scenario: HU-02.h2 · La mesa 3, con pedidos solo en cocina, y la 6, sin pedidos, van cada una en su pestaña

- **GIVEN** que T05 devuelve la mesa 3 con sesión activa y dos pedidos `in_kitchen`, y la mesa 6 con sesión activa y sin pedidos
- **WHEN** el mozo mira las dos pestañas de "Órdenes"
- **THEN** en "Pendientes" ve `mesa-6`, con "Sin pedidos" adentro, y no ve `mesa-3`
- **AND** en "Ingresadas" ve `mesa-3`, con sus pedidos por categoría, y no ve `mesa-6`
- **AND** con solo la mesa 3 ocupada, "Pendientes" muestra "No hay pedidos pendientes", sin tarjetas; con solo la mesa 6 ocupada, "Ingresadas" muestra "No hay pedidos en cocina"; sin mesas ocupadas, las dos muestran "No hay mesas ocupadas"
- Se prueba en la suite: la separación en Salón y los estados en la pantalla.

### Requirement: HU-02.h3 · El cronómetro sigue con todo en "Ingresadas"

Con todos sus pedidos vivos en `in_kitchen`, una mesa sin saldar SHALL seguir mostrando la píldora en su tarjeta de "Ingresadas", con el tiempo desde el `confirmedAt` más antiguo de esos pedidos y el nivel que le corresponde (guía, 5.2; O-05).

Criterio heredado, copiado tal cual de [HU-02](../../../../../docs/backlog/historias/HU-02-mesas-activas.md#criterios-de-aceptación) (DP-08).

> **HU-02.h3 · El cronómetro sigue con todo en "Ingresadas"** (decisión del README sobre el cronómetro)
>
> - **Dado** que todos los pedidos confirmados de una mesa ya están en "Ingresadas" y la mesa tiene saldo pendiente
> - **Cuando** el mozo mira su tarjeta
> - **Entonces** el cronómetro sigue contando desde el pedido confirmado más antiguo

#### Scenario: HU-02.h3 · Una mesa con sus dos pedidos en cocina y saldo pendiente sigue contando desde el `confirmedAt` más antiguo

- **GIVEN** que T05 devuelve la mesa 3 con dos pedidos `in_kitchen`, con `confirmedAt` en T y en T + 300 s, `total` "8400.00" y `amountPaid` "3000.00"
- **WHEN** el mozo mira su tarjeta en "Ingresadas" con el reloj en T + 1110 s y después en T + 1111 s
- **THEN** la píldora dice "18:30" y después "18:31"
- **AND** después de "Mandar a cocina", la mesa sigue con la píldora en "Ingresadas", contando desde el mismo `confirmedAt`
- Se prueba en la suite y en el dispositivo, con ESC-1 y ESC-2 en la mesa 1 y "Mandar a cocina" desde la app.

### Requirement: HU-02.h4 · El cronómetro desaparece al saldar

Una mesa saldada (`amountPaid >= total - 0.01`, con los dos leídos del texto decimal de T05, y `amountPaid` ausente como 0) MUST NOT mostrar la píldora del cronómetro, y su cabecera SHALL quedar en el nivel 0, con "Ocupada hace …" en su lugar (guía, 5.2; O-10). Con `total` ausente, la mesa no está saldada (D7).

Criterio heredado, copiado tal cual de [HU-02](../../../../../docs/backlog/historias/HU-02-mesas-activas.md#criterios-de-aceptación) (DP-08).

> **HU-02.h4 · El cronómetro desaparece al saldar** (decisión del README sobre el cronómetro)
>
> - **Dado** que una mesa muestra el cronómetro
> - **Cuando** la mesa queda saldada
> - **Entonces** la tarjeta deja de mostrar el cronómetro
> - **Y** sigue mostrando cuánto tiempo lleva ocupada

#### Scenario: HU-02.h4 · Al pagar el total, la píldora desaparece, la cabecera vuelve al nivel 0 y la ocupación sigue

- **GIVEN** que la mesa 3 muestra la píldora en el nivel 1, con `total` "8400.00" y `amountPaid` "3000.00"
- **WHEN** la próxima T05 trae `amountPaid` "8400.00"
- **THEN** la tarjeta no tiene `cronometro-mesa-3`, la cabecera está en el nivel 0 y sigue "Ocupada hace 1 h 05 min"
- **AND** con `amountPaid` "8399.99" la mesa está saldada y con "8399.98" no lo está
- Se prueba en la suite (las reglas con los dos lados de la tolerancia y la pantalla con Compose UI test) y en el dispositivo, con ESC-1 y ESC-2 en la mesa 1 y `cobro-otra-tablet --dejar-saldo 0`: la píldora deja de verse en 30 s o menos.

### Requirement: HU-02.h5 · Sin datos sensibles

Salón SHALL leer de T05 solo lo que la tarjeta usa (D1): el `name` de cada usuario y nunca su `email`, y de `restaurant` solo los tres umbrales, nunca `mercadoPagoToken`, `mercadoPagoRefreshToken` ni el resto de la fila (PA-5, RA-4). Cada comensal con un nombre que se puede mostrar SHALL aparecer por su nombre; un nombre nulo, en blanco o con `@` MUST NOT verse, y ese comensal SHALL contarse sin nombre (D2). Ningún texto ni descripción accesible de ninguna pantalla MUST contener un email ni una credencial de cobro. El registro de diagnóstico MUST NOT llevar nombres ni emails de comensales, y `toString()` de `MesaActiva` y de los modelos de red MUST NOT incluir los nombres (DP-84, PA-6).

Criterio heredado, copiado tal cual de [HU-02](../../../../../docs/backlog/historias/HU-02-mesas-activas.md#criterios-de-aceptación) (DP-08).

> **HU-02.h5 · Sin datos sensibles** (RF-9, O4)
>
> - **Dado** que una mesa tiene comensales registrados
> - **Cuando** el mozo mira su tarjeta
> - **Entonces** cada comensal aparece por su nombre
> - **Y** en ninguna parte se ve un email ni una credencial de cobro del restaurante

#### Scenario: HU-02.h5 · Los comensales aparecen por su nombre y ningún email ni token de MercadoPago llega a la pantalla ni al registro

- **GIVEN** que T05 devuelve la mesa 1 con los usuarios Ana (`email` `ana@example.com`), uno con `name` nulo y `email` `invitado.g-1@example.com`, uno con `name` "  " y uno con `name` `beto@example.com`, y el `restaurant` con `mercadoPagoToken` y `mercadoPagoRefreshToken` de mentira
- **WHEN** el mozo mira su tarjeta, en "Pendientes" y en "Ingresadas"
- **THEN** la fila de los comensales dice "4 comensales · Ana"
- **AND** ningún nodo de la pantalla tiene un texto ni una descripción accesible con `@` ni con los tokens de mentira
- **AND** las líneas del registro de esa consulta no tienen "Ana", `@` ni los tokens, y `MesaActiva.toString()` no tiene "Ana"
- **AND** con ningún nombre que se pueda mostrar, la fila dice "4 comensales"
- Se prueba en la suite (Salón con MockWebServer y el registro real, y la pantalla con Compose UI test) y en el dispositivo, con ESC-1, cuyos invitados llegan en T05 con `name` nulo y el email `invitado.<guestId>@example.com`: ninguno aparece en "Órdenes" ni en "Pagos", y el registro de diagnóstico de la corrida no tiene `@`, `invitado.` ni los tokens de mentira.

### Requirement: HU-02.h6 · Corte de conexión

En "Órdenes", el aviso sin conexión SHALL aparecer como lo maneja el Monitor de conexión (TK-06): a los 6,5 s de la última respuesta del sondeo, entre los 5 y los 7 s del corte (DP-115). Con el aviso a la vista, la pantalla SHALL conservar las tarjetas que tenía. Al volver la comunicación, la primera respuesta de T05 SHALL actualizar las tarjetas y quitar el aviso, sin que el mozo toque nada (DP-118).

Criterio heredado, copiado tal cual de [HU-02](../../../../../docs/backlog/historias/HU-02-mesas-activas.md#criterios-de-aceptación) (DP-08).

> **HU-02.h6 · Corte de conexión** (RNF-4)
>
> - **Dado** que el mozo está en "Órdenes"
> - **Cuando** la tablet pasa más de 5 segundos sin comunicarse
> - **Entonces** la app muestra un aviso de que no hay conexión
> - **Y** al volver la conexión, actualiza las mesas en 5 segundos o menos, sin que el mozo haga nada
> - **Y** el aviso desaparece

#### Scenario: HU-02.h6 · Con la red del emulador cortada o la réplica sin responder, aparece el aviso; al volver, las mesas se actualizan y el aviso se va en 5 s o menos

- **GIVEN** que el mozo inició sesión en el emulador y está en "Órdenes", con la tarjeta de la mesa 1 a la vista
- **WHEN** la comunicación se corta, de dos formas, una por vez: sin red (el modo avión del emulador, que corta `10.0.2.2`) y sin respuesta (`docker pause` de la réplica)
- **AND**, en el corte sin red, el simulador confirma un pedido nuevo en la mesa 1 durante el corte (en el corte sin respuesta no se puede: la réplica en pausa tampoco le responde al simulador)
- **THEN** el aviso "Sin conexión. Lo que ves puede no estar al día." aparece, no antes de 5 s ni después de 8 s del corte, y la tarjeta de la mesa 1 sigue a la vista debajo
- **AND**, al volver la comunicación (sin red: cuando una petición del dispositivo a la réplica vuelve a recibir respuesta; sin respuesta: la hora del dispositivo justo antes del `docker unpause`), las mesas se actualizan y el aviso desaparece, los dos en 5 s o menos, sin tocar la pantalla: sin red, el producto del pedido nuevo aparece en la tarjeta de la mesa 1; sin respuesta, la consulta de la reconexión llega después del aviso y la tarjeta de la mesa 1 sigue a la vista
- **AND** lo que tardaron el aviso y la vuelta, en ms, queda en la evidencia de cada forma
- **AND**, en la suite, la pantalla muestra el aviso sobre las tarjetas, sobre la carga y sobre "Pagos", y no lo muestra con conexión
- Se prueba en el dispositivo, contra la réplica con `local.env`, y en la suite (DP-145).

### Requirement: HU-02.h7 · Aislamiento

"Órdenes" SHALL mostrar solo las mesas que devuelve T05 para el `restaurantId` de la sesión (PA-2). Una mesa de otro restaurante MUST NOT verse, aunque tenga el mismo número que una del restaurante del mozo.

Criterio heredado, copiado tal cual de [HU-02](../../../../../docs/backlog/historias/HU-02-mesas-activas.md#criterios-de-aceptación) (DP-08).

> **HU-02.h7 · Aislamiento** (RNF-7)
>
> - **Dado** que otro restaurante tiene mesas ocupadas
> - **Cuando** el mozo mira "Órdenes"
> - **Entonces** no ve ninguna mesa de ese restaurante

#### Scenario: HU-02.h7 · Con las mesas 3 y 4 del restaurante 2 ocupadas por ESC-8, el mozo del restaurante 1 no las ve

- **GIVEN** que el simulador ocupó las mesas 3 y 4 del restaurante 2 con ESC-8 (`esc-2 --restaurante 22222222-2222-4222-8222-222222222222 --mesa <n> --productos 9`, DP-135), y la mesa 1 del restaurante 1 con un pedido de Provoleta
- **WHEN** el primer mozo del restaurante 1 inicia sesión en el emulador y mira "Órdenes"
- **THEN** ve la tarjeta `mesa-1` con "Provoleta" (control positivo: la pantalla ya cargó)
- **AND** no ve `mesa-3` ni `mesa-4`, y en ninguna parte de la pantalla aparece "Empanadas de carne", el producto del restaurante 2
- **AND** el registro de diagnóstico anota la consulta de mesas con `cantidad=1`
- Se prueba en el dispositivo, contra la réplica con `local.env`.

### Requirement: HU-02.h8 · El comensal cancela un pedido

Un pedido que pasa a `canceled` SHALL dejar de verse con la próxima respuesta de T05, que sale cada 1 s. El Salón SHALL tomar el `total` de la sesión de cada mesa de T05, sin redondear, así el total de la mesa baja cuando la réplica lo recalcula al cancelar (DP-77, DP-126). En TK-09 el total se comprueba en el estado del Salón; la pantalla lo muestra con TK-10 (DP-143).

Criterio heredado, copiado tal cual de [HU-02](../../../../../docs/backlog/historias/HU-02-mesas-activas.md#criterios-de-aceptación) (DP-08).

> **HU-02.h8 · El comensal cancela un pedido** (RF-6, RNF-2, C3)
>
> - **Dado** que una mesa tiene un pedido en "Pendientes"
> - **Cuando** el comensal lo cancela desde su app
> - **Entonces** el pedido deja de verse en 30 segundos o menos
> - **Y** el total de la mesa baja en su importe

#### Scenario: HU-02.h8 · El comensal cancela su Provoleta con ESC-7: deja de verse en 30 s o menos y el total de la mesa baja $ 4.500,00

- **GIVEN** que el mozo inició sesión en el emulador y ve en "Pendientes" la mesa 2 del restaurante 1 con dos pedidos de un mismo comensal (`--invitado`), uno de Provoleta ($ 4.500) y uno de Agua mineral ($ 1.500), y el estado del Salón tiene el total de la mesa 2 en 6000.00
- **WHEN** el comensal cancela el pedido de Provoleta con `esc-7 --mesa 2 --invitado <guestId> --pedido <id>` (DP-133)
- **THEN** "Provoleta" deja de verse en la tarjeta `mesa-2`, y "Agua mineral" sigue, 30 s o menos después de que la prueba le pidió a la máquina cancelarlo
- **AND** el estado del Salón tiene el total de la mesa 2 en 1500.00: bajó en el importe del pedido cancelado
- **AND**, en la suite, la misma mesa con el pedido `canceled` y el total recalculado en T05 deja el pedido fuera de las dos pestañas y el total del Salón en el nuevo valor, leído del texto del JSON y sin pasar por un número de punto flotante
- Se prueba en el dispositivo, contra la réplica con `local.env`, y en la suite.

### Requirement: HU-04.c1 · Mandar a cocina

En "Pendientes", la tarjeta de cada mesa con pedidos `confirmed` SHALL tener al pie el botón primario "Mandar a cocina", de lado a lado, sin pedir confirmación (RNF-9; guía, secciones 4.3 y 5.1). Al tocarlo, la app SHALL hacer la revisión previa con T05 y SHALL mandar, con un `PUT /orders/:id/send-to-kitchen` sin body por pedido, en serie (T08, C5, DP-32), los pedidos que el mozo veía en la tarjeta al tocar y que en la revisión siguen `confirmed` (DP-31). Al terminar, SHALL actualizar mesas y solicitudes (T05 y T06) con `ClienteDeAcciones` (DP-151 a DP-153). Si la mesa ya no tiene pedidos `confirmed`, sale de "Pendientes" (HU-02.h2), y el aviso al pie SHALL decir "Pedidos de la mesa %d mandados a cocina." durante 6 s (guía, sección 4.10, DS-20). El registro de diagnóstico SHALL anotar cada envío y su resultado por pedido, por su ID, sin cuerpos (PA-6).

Criterio heredado, copiado tal cual de [HU-04](../../../../../docs/backlog/historias/HU-04-cocina-y-cancelacion.md#camino-feliz-1) (DP-08).

> **HU-04.c1 · Mandar a cocina**
>
> - **Dado** que la mesa 4 tiene tres pedidos en "Pendientes" y la mesa 5 tiene uno
> - **Cuando** el mozo aprieta "Mandar a cocina" en la tarjeta de la mesa 4
> - **Entonces** los tres pedidos de la mesa 4 dejan de verse en "Pendientes" y aparecen en "Ingresadas"
> - **Y** el pedido de la mesa 5 sigue en "Pendientes"

#### Scenario: HU-04.c1 · La mesa 4 manda sus tres pedidos y la mesa 5 sigue en "Pendientes"

- **GIVEN** que T05 devuelve la mesa 4 con tres pedidos `confirmed` y la mesa 5 con uno, y "Órdenes" está en "Pendientes"
- **WHEN** el mozo toca "Mandar a cocina" en la tarjeta de la mesa 4 (`mesa-4`)
- **THEN** la app hace una T05 de revisión previa y después un `PUT /orders/<id>/send-to-kitchen` sin body por cada uno de los tres pedidos, uno detrás del otro y por orden de id, y ninguno para el pedido de la mesa 5
- **AND**, con la réplica respondiendo 200 a cada `PUT`, la app actualiza T05 y T06 una sola vez, al final
- **AND**, con la T05 de la actualización mostrando los tres pedidos `in_kitchen`, la mesa 4 deja de verse en "Pendientes" y aparece en "Ingresadas" con los tres, la mesa 5 sigue en "Pendientes" con el suyo, y el aviso al pie dice "Pedidos de la mesa 4 mandados a cocina." hasta los 6 s
- **AND** el registro de diagnóstico anota la revisión previa con los tres pedidos y, por cada uno, el envío y su resultado (`hecha`), por su ID y sin cuerpos
- En la app con MockWebServer, que cuenta una sola petición por pedido. En el dispositivo, contra la réplica, es el E2E del flujo principal, `bash android/scripts/e2e.sh`, que no cambia (DP-107).

### Requirement: HU-04.h1 · El envío a cocina falla

Si ninguna de las peticiones del envío sale bien (rechazada, sin respuesta a los 10 s o fallida, DP-151), la app SHALL no repetirlas, SHALL mostrar en la tarjeta el aviso de error "No se pudo confirmar el envío. Revisa la mesa antes de volver a intentar." y el botón en "Actualizando…", sin poder tocarlo, y SHALL dejarlo disponible otra vez recién cuando termina la actualización de mesas y solicitudes (RNF-6; guía, sección 4.1). El aviso SHALL quedar hasta la próxima acción sobre esa tarjeta.

Criterio heredado, copiado tal cual de [HU-04](../../../../../docs/backlog/historias/HU-04-cocina-y-cancelacion.md#huecos) (DP-08).

> **HU-04.h1 · El envío a cocina falla** (RNF-6)
>
> - **Dado** que el mozo apretó "Mandar a cocina"
> - **Cuando** la acción falla o no responde
> - **Entonces** la app avisa que no se pudo confirmar el envío
> - **Y** no lo repite sola
> - **Y** actualiza las mesas antes de dejar intentarlo de nuevo

#### Scenario: HU-04.h1 · El `PUT` falla o no responde, y el botón vuelve recién después de actualizar

- **GIVEN** que la mesa 4 tiene un pedido `confirmed` en "Pendientes"
- **WHEN** el mozo toca "Mandar a cocina", y el `PUT` del pedido recibe un 500, en un caso, o no recibe respuesta, en el otro
- **THEN** la app manda un solo `PUT` para ese pedido: ni ella ni el cliente HTTP lo repiten
- **AND** a los 10 s del `PUT` sin respuesta (y no a los 9,999 s), la tarjeta muestra el aviso de error "No se pudo confirmar el envío. Revisa la mesa antes de volver a intentar." y el botón en "Actualizando…", sin poder tocarlo
- **AND** mientras la T05 de la actualización no respondió, el botón sigue en "Actualizando…", y un toque no manda nada
- **AND** cuando la actualización termina, con el pedido todavía `confirmed`, el botón "Mandar a cocina" vuelve a estar disponible y el aviso sigue en la tarjeta
- **AND** el registro de diagnóstico anota el envío del pedido y su resultado (`rechazada` con el código 500, o `sin-respuesta`), una sola vez
- En la app, con MockWebServer y el tiempo virtual (DP-20).

### Requirement: HU-04.h2 · Envío a medias

Si unas peticiones salen bien y otras no, la app SHALL seguir con las siguientes aunque una falle (DP-32), y al final SHALL avisar cuántos pedidos no se mandaron, según lo que encontró la actualización (DP-169): en la tarjeta, si la mesa sigue en "Pendientes" ("1 pedido no se mandó a cocina." / "%d pedidos no se mandaron a cocina."), y al pie, nombrando la mesa, si salió ("1 pedido de la mesa %d no se mandó a cocina." / "%d pedidos de la mesa %d no se mandaron a cocina.", DP-170).

Criterio heredado, copiado tal cual de [HU-04](../../../../../docs/backlog/historias/HU-04-cocina-y-cancelacion.md#huecos) (DP-08).

> **HU-04.h2 · Envío a medias** (C5, RNF-6)
>
> - **Dado** que una mesa tiene tres pedidos en "Pendientes"
> - **Cuando** el envío a cocina sale bien para dos y falla para uno
> - **Entonces** los dos quedan en "Ingresadas"
> - **Y** el otro sigue en "Pendientes"
> - **Y** la app avisa que un pedido no se mandó

#### Scenario: HU-04.h2 · El segundo de tres pedidos se rechaza y el tercero se manda igual

- **GIVEN** que la mesa 4 tiene tres pedidos `confirmed` en "Pendientes"
- **WHEN** el mozo toca "Mandar a cocina", y la réplica responde 200 al primer `PUT`, 409 al segundo y 200 al tercero
- **THEN** la app manda los tres `PUT`, uno por pedido y en ese orden, sin repetir el rechazado
- **AND**, con la T05 de la actualización mostrando el primero y el tercero `in_kitchen` y el segundo `confirmed`, los dos quedan en "Ingresadas", el otro sigue en "Pendientes" en la tarjeta de la mesa 4, y la tarjeta muestra el aviso de error "1 pedido no se mandó a cocina."
- **AND** con dos rechazados de tres, el aviso dice "2 pedidos no se mandaron a cocina."
- **AND** el registro de diagnóstico anota los tres envíos con su resultado por pedido, el segundo `rechazada` con el código 409
- En la app, con MockWebServer (DP-20).

#### Scenario: HU-04.h2 · En el dispositivo, ESC-7 cancela un pedido después de la revisión previa y la réplica lo rechaza

- **GIVEN** que la réplica corre recién cargada con Firebase (perfil `local.env`), y el simulador confirmó tres pedidos en una mesa del restaurante 1 con ESC-2
- **AND** la variante local de depuración en el emulador, con el mozo en "Pendientes" y el punto de espera armado por la prueba (DP-172)
- **WHEN** el mozo toca "Mandar a cocina", la acción se frena después de la revisión previa, que vio los tres `confirmed`, y la máquina corre ESC-7, que cancela uno de los tres como comensal
- **THEN**, al soltar la acción, la app manda los tres `PUT`; la réplica responde 409 al cancelado y 200 a los otros dos
- **AND** los dos quedan en "Ingresadas"; el cancelado no se ve en ninguna pestaña, porque ya no está `confirmed` (HU-02.h8)
- **AND**, como la mesa salió de "Pendientes", el aviso al pie dice "1 pedido de la mesa <n> no se mandó a cocina." (DP-170)
- **AND** el registro de diagnóstico anota el rechazo de la réplica: el resultado `rechazada` con el código 409 para el ID del pedido cancelado, y `hecha` para los otros dos, una vez cada uno
- Se corre con `bash android/scripts/cocina-en-dispositivo.sh`. Necesita Firebase, así que no corre en la CI (DP-43); la evidencia va en `docs/evidencias/tk-12/`. Que "el otro sigue en Pendientes" no se puede ver en el dispositivo, porque el pedido cancelado no está `confirmed`: lo prueba el scenario de MockWebServer.

### Requirement: HU-04.h4 · Pedido que llega durante el envío

La app SHALL mandar solo los pedidos que el mozo veía en la tarjeta al tocar y que en la revisión previa siguen `confirmed` (DP-31). Un pedido que aparece después del toque SHALL quedar en "Pendientes" sin mandarse y, si no hubo fallas, la tarjeta SHALL mostrar el aviso de información "Llegó un pedido nuevo durante el envío y quedó en Pendientes." (guía, secciones 4.10 y 6.3).

Criterio heredado, copiado tal cual de [HU-04](../../../../../docs/backlog/historias/HU-04-cocina-y-cancelacion.md#huecos) (DP-08).

> **HU-04.h4 · Pedido que llega durante el envío**
>
> - **Dado** que el mozo apretó "Mandar a cocina"
> - **Cuando** un comensal de esa mesa confirma un pedido mientras el envío está en curso
> - **Entonces** ese pedido queda en "Pendientes"
> - **Y** no se manda a cocina sin que el mozo lo haya visto

#### Scenario: HU-04.h4 · Un pedido confirmado durante un `PUT` demorado no se manda y queda con su aviso

- **GIVEN** que la mesa 4 tiene dos pedidos `confirmed` en "Pendientes"
- **WHEN** el mozo toca "Mandar a cocina", el primer `PUT` tarda en responder y, mientras tanto, la T05 periódica trae un tercer pedido `confirmed` en la mesa 4
- **THEN** la app manda solo los dos `PUT` de los pedidos que se veían al tocar, y ninguno para el tercero
- **AND**, con la actualización mostrando los dos `in_kitchen` y el tercero `confirmed`, la tarjeta de la mesa 4 sigue en "Pendientes" con el tercero, y muestra el aviso de información "Llegó un pedido nuevo durante el envío y quedó en Pendientes."
- **AND** un pedido que ya está `confirmed` en la revisión previa pero no se veía en la tarjeta al tocar tampoco se manda
- En la app, con MockWebServer (DP-20).

### Requirement: HU-04.h5 · Doble toque, en el envío a cocina

Desde el toque y hasta que termina la actualización posterior, el botón "Mandar a cocina" de esa mesa SHALL estar en curso ("Mandando…", o "Actualizando…" si algo falló), sin poder tocarlo y con su ancho (guía, sección 4.1). Un segundo toque, aunque llegue antes de que se dibuje el estado en curso, MUST NOT lanzar otra acción (0007). Las demás mesas SHALL seguir disponibles. La parte que nombra la cancelación es de HU-12, en la ampliación.

Criterio heredado, copiado tal cual de [HU-04](../../../../../docs/backlog/historias/HU-04-cocina-y-cancelacion.md#huecos) (DP-08). En parte: el envío a cocina (TK-12).

> **HU-04.h5 · Doble toque**
>
> - **Dado** que un envío a cocina o una cancelación están en curso
> - **Cuando** el mozo vuelve a tocar la misma acción
> - **Entonces** la acción no está disponible hasta que termina la primera

#### Scenario: HU-04.h5 · Un segundo toque durante el envío no manda nada

- **GIVEN** que la mesa 4 tiene dos pedidos `confirmed` y la mesa 5 uno, en "Pendientes"
- **WHEN** el mozo toca "Mandar a cocina" en la mesa 4 y lo vuelve a tocar mientras el envío está en curso
- **THEN** el botón de la mesa 4 muestra "Mandando…" y no se puede tocar hasta que termina la actualización posterior
- **AND** la app manda una sola revisión previa y un solo `PUT` por pedido de la mesa 4
- **AND** dos pedidos de lanzar la misma acción seguidos, sin que se dibuje nada en el medio, lanzan una sola
- **AND** mientras tanto, el botón de la mesa 5 sigue disponible
- En la app, con MockWebServer y Compose UI test.

#### Scenario: HU-04.h5 · En el dispositivo, dos toques seguidos mandan un `PUT` por pedido

- **GIVEN** que la réplica corre recién cargada con Firebase (perfil `local.env`), y el simulador confirmó dos pedidos en una mesa del restaurante 1 con ESC-2
- **AND** la variante local en el emulador, con el mozo en "Pendientes"
- **WHEN** el mozo toca "Mandar a cocina" en esa mesa dos veces seguidas
- **THEN** los dos pedidos quedan en "Ingresadas"
- **AND** el registro de diagnóstico anota una sola revisión previa y un solo envío por pedido, cada uno `hecha`
- Se corre con `bash android/scripts/cocina-en-dispositivo.sh`. Necesita Firebase, así que no corre en la CI (DP-43); la evidencia va en `docs/evidencias/tk-12/`.
