## ADDED Requirements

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
