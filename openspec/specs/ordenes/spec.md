# ordenes Specification

## Purpose
La navegación principal de la app del mozo y la pantalla "Órdenes": una tarjeta por cada mesa ocupada de su restaurante, con sus pedidos por categoría en las pestañas "Pendientes" e "Ingresadas", siempre al día con la consulta periódica, los eventos y el Monitor de conexión.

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
