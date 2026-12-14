## Context

- **Lo que ya hay:** `RepositorioDeSalon` (único, DP-109) consulta T05 cada 1 s con el sondeo del Monitor de conexión y arma `MesaActiva` con el número, la sesión, los pedidos (estado e ítems) y el `total` (DP-140). `PantallaOrdenes` es sin estado y dibuja una `TarjetaDeOrdenes` por mesa con `TarjetaDeMesa` (`comun/ui/componentes/`), que ya acepta color de cabecera, color de texto, un accesorio a la derecha de "Mesa N" y datos debajo. El tema ya tiene los roles de la demora, `Tipografia.cronometro` con cifras tabulares y `formatearMonto` (TK-14). `ModuloComun` da un único `Clock`.
- **Restricciones de esta tanda:** TK-15 cambia `cobros/` en paralelo y TK-11 ya está mergeado; `cobros/`, `sesion/` y `MainActivity` no se tocan. En `comun/red/`, solo `ModelosDeRed.kt`. Los componentes nuevos van en su archivo, con sus tests en un archivo nuevo, y los textos en `strings_ordenes.xml`.
- **El contrato** no cambia: T05, ya consultado. Los umbrales llegan en `table.restaurant`, no en la sesión (contexto, sección 4). Las fechas llegan en UTC con milisegundos, `2026-01-01T12:00:00.000Z` (suite de contrato de T05 y de `orders/:id/confirm`).

## Goals / Non-Goals

**Goals:**

- La cabecera completa de la tarjeta de "Órdenes", los montos y la ayuda, con lo que trae T05 y sin datos sensibles.
- El cronómetro con sus cuatro niveles, un solo tic por pantalla y cada borde probado a cada lado con el reloj controlado.

**Non-Goals:**

- "Atendido" (HU-10), "Registrar cobro" (HU-05), "N comensales" en "Pagos" (TK-15), el pie de "Pagos" (TK-16) y la franja de atención (DS-25).

## Decisions

### D1 · Qué lee la app de T05 (DP-195)

Amplía DP-140, con el mismo criterio: solo lo que se usa y todo con valores por defecto, así una respuesta sin esos campos no tira la consulta.

- **De la mesa:** `restaurant`, nulo por defecto, con solo `yellowTicketSeconds`, `redTicketSeconds` y `redPulseTicketSeconds` (`Int?`). Nada más de la fila: ni `mercadoPagoToken`, ni `mercadoPagoRefreshToken`, ni el nombre o la dirección (PA-5, RA-4).
- **De la sesión:** `amountPaid` (texto decimal con el serializador `Monto`, nulo por defecto, como `total`), `createdAt` (`String?`), `requestingHelp` (`Boolean?`: un `null` explícito no tira la consulta, y cuenta como `false`) y `users`, con solo `name` (`String?`) de cada uno. Nunca `email`, `id`, `isGuest` ni el `restaurant` del usuario.
- **De cada pedido:** `confirmedAt` (`String?`).
- **Las fechas** se leen como texto y se convierten en `Instant` con `OffsetDateTime.parse` (ISO 8601 con desfasaje; acepta `Z`, con o sin milisegundos). Una fecha ilegible queda nula y no tira la consulta: el pedido no cuenta para el cronómetro, y la mesa sin `createdAt` no muestra la ocupación.
- **Un monto ilegible** en `amountPaid` sigue la regla que ya tiene `total` (DP-140): el serializador falla y la consulta cuenta como fallida.
- **Datos sensibles:** la clase de red del usuario y `Comensales` tienen un `toString()` sin los nombres (DP-84). Las líneas del registro de Salón no cambian: cantidad de mesas, ids de sesión, de pedido y número de mesa.

### D2 · Los comensales (DP-196)

- **Cuántos:** todos los usuarios de la sesión en T05, con nombre o sin él.
- **Qué nombres se muestran:** los que, sin los espacios de alrededor, no quedan vacíos y no contienen `@`, la misma regla de DP-186 para un nombre que puede ser un email. En el orden de T05, separados por ", ". Dos comensales con el mismo nombre se muestran los dos.
- **El texto** (guía, 6.3): "1 comensal · Ana", "N comensales · Ana, Beto"; sin ningún nombre que se pueda mostrar, solo "1 comensal" o "N comensales"; con nombres para algunos, la cantidad es la de todos ("3 comensales · Ana"). Con cero usuarios, la fila no va.
- **Dónde se filtra:** en Salón. `MesaActiva.comensales` trae la cantidad y solo los nombres que se pueden mostrar, así ningún email ni nombre con `@` llega a la pantalla.
- **En el dispositivo:** los invitados del simulador llegan con `name` nulo y el email `invitado.<guestId>@example.com`, así que ESC-1 se ve como "2 comensales". El nombre se prueba en la suite.

### D3 · Desde cuándo cuenta el cronómetro, y los dos relojes (DP-197)

- **Desde:** el `confirmedAt` más antiguo de los pedidos `confirmed` e `in_kitchen` de la mesa (HU-02.h3). Nunca uno `canceled` ni uno de un estado que la app no conoce, que Salón ya descarta. Sin ninguno con `confirmedAt` legible, no hay píldora y la cabecera queda en el nivel 0.
- **Ahora:** el `Clock` de `ModuloComun`, por medio del tic de la pantalla (D6). Las pruebas lo controlan.
- **El tiempo:** segundos enteros, truncados, entre `confirmedAt` y ahora. Si da negativo, porque la tablet va atrasada respecto de la réplica, se muestra "00:00" en el nivel 0, hasta que el reloj lo alcance.
- **El formato:** `mm:ss` hasta 59:59 y `h:mm:ss` desde una hora ("1:05:12"); las horas no tienen tope.

### D4 · Los umbrales (DP-198)

- **El borde:** "superó" es estrictamente mayor (guía, 5.2), sobre los segundos enteros de D3. Con 60 s, 60 s es el nivel 0 y 61 s el nivel 1, así el color cambia en el mismo tic que la píldora pasa a "01:01".
- **Desordenados** (la base no tiene el `@Check`, modelo de datos, sección 4): cada umbral se evalúa por separado y el nivel es el más alto de los superados. Con amarillo 180 y rojo 120, a los 121 s la cabecera pasa a rojo y no vuelve al amarillo.
- **Faltan** (`restaurant` nulo o sin el campo): se usa el valor por defecto de la columna, 300, 420 y 600 s (contexto, sección 4), que es lo que tiene un restaurante que nunca los configuró.
- **En 0 o negativos:** ese umbral no cuenta. Tabbie los valida con `@Min(10)`, así que un 0 en la base es un dato inválido, y con él la mesa estaría en rojo desde el primer segundo sin decir nada.
- **Cómo se prueba:** un caso a cada lado de cada borde, con los umbrales del restaurante 1 (60, 120 y 180): 60 y 61, 120 y 121, 180 y 181. Más desordenados, en 0, negativos, ausentes y el `restaurant` nulo.

### D5 · El tiempo de ocupación (DP-199)

- **Desde:** el `createdAt` de la sesión de mesa (RF-7), con el mismo ahora que el cronómetro.
- **El formato** (guía, 6.1): minutos enteros, truncados. Menos de 60 s, "menos de 1 min"; de 1 a 59 min, "N min"; desde una hora, "H h MM min" ("1 h 05 min"). Negativo, "menos de 1 min".
- **Bordes:** 59 s y 60 s; 3599 s ("59 min") y 3600 s ("1 h 00 min").
- **Saldada o sin cronómetro:** la ocupación sigue en su fila (HU-02.h4).

### D6 · Un solo tic por pantalla (DP-200)

- **El tic:** `SalonViewModel.ahora: StateFlow<Instant>` emite la hora del `Clock` al suscribirse y después en cada cambio de segundo del reloj (espera `1000 − millis % 1000` ms), mientras la pantalla lo mira (`WhileSubscribed`). Uno por pantalla: todas las tarjetas leen el mismo valor.
- **El parpadeo:** el segundo par de la hora es la fase base (`demora3Cabecera`) y el impar la alterna (`demora3CabeceraAlterna`), con una transición de 300 ms (guía, 5.2). Como todas leen la misma hora, alternan en fase (DS-21).
- **Sin redibujar la grilla:** la pantalla recibe la hora como una lectura diferida, `ahora: () -> Instant?`, y solo la cabecera de cada tarjeta la lee. El color de la cabecera se aplica al dibujar. Los pedidos, los montos y el pie no se recomponen con el tic.
- **Cómo se prueba:** el tic, con `runTest` y un `Clock` que sigue al reloj virtual; la recomposición, con un test de Compose que cuenta cuántas veces se compone el pie de la tarjeta mientras el reloj avanza cinco segundos (una sola vez, mientras la píldora cambia cinco); en la tablet mínima, con `dumpsys gfxinfo` durante 10 s con seis mesas, como evidencia.
- **El ancho de la píldora:** el tiempo va en `Tipografia.cronometro`, con cifras tabulares, así no cambia de ancho dentro de un mismo formato. Un test lo mide en "10:00" y en "11:11".
- **El `Clock` en `SalonViewModel`:** entra por el constructor de Hilt. El parámetro tiene por defecto `Clock.systemUTC()` solo para que compilen sin cambios los tests de TK-09 y TK-12 que construyen `SalonViewModel(repositorio)`; Hilt siempre pasa el de `ModuloComun`.

### D7 · La mesa saldada y los montos (DP-201)

- **Saldada:** `amountPaid >= total − 0,01`, con `BigDecimal` desde el texto. `amountPaid` ausente cuenta como 0. Con `total` ausente la mesa **no** está saldada: no se esconde la demora por un dato que no llegó. Con `total` $ 0,00 está saldada, por la regla, y no tiene píldora.
- **Bordes:** con total 8400,00, pagado 8399,99 está saldada y 8399,98 no.
- **La línea de los montos:** "Pagado %s de %s" con `formatearMonto`. Con `total` nulo o $ 0,00, "Sin consumo" en Gris 600 (DS-27). Lo pagado mayor que el total se muestra tal cual.
- **Total $ 0,00 con algo pagado** (revisión adversarial del PR #35, hallazgo 1): un pedido pagado y después cancelado deja `total` en "0.00" y `amountPaid` sin revertir (contexto, C6). La línea dice "Pagado $ 2.000,00 de $ 0,00" y no "Sin consumo", así el mozo ve el cobro sin consumo. Con `total` nulo no cambia: "Sin consumo". La mesa sigue saldada y sin píldora.

### D8 · La tarjeta y los componentes nuevos (DP-202)

- **`TarjetaDeMesa`** suma parámetros opcionales, con valores por defecto que dejan "Pagos" y sus capturas como están: `fondoDeCabecera: (() -> Color)?`, leído al dibujar, que reemplaza a `colorCabecera` cuando viene, y `modificadorDeCabecera: Modifier`, para el `testTag` de la cabecera.
- **Componentes nuevos** en `comun/ui/componentes/`, cada uno en su archivo, con su `@Preview` y su test en un archivo nuevo:
  - `PildoraDeDemora(tiempo, nivel, descripcion, modifier)`, con el enum `NivelDeDemora` (`EN_TIEMPO`, `AMARILLO`, `ROJO`, `ROJO_PARPADEANTE`) en el mismo archivo: 32 dp de alto, radio de píldora, relleno horizontal de 12 dp, icono de 20 dp y los colores de la tabla de la guía (5.2);
  - `PildoraDeAyuda(modifier)`: superficie inversa, `support_agent` y "Pide ayuda", con la descripción "Pedido de ayuda" (5.3);
  - `DatoConIcono(icono, texto, color, modifier)`: un icono de 20 dp y el texto en `Tipografia.chico`, que pasa a otra línea sin cortarse (3.1);
  - `LineaDePagado(pagado, total, modifier)`: "Pagado" en `chico` y los montos en `chicoFuerte` (DS-24), para que TK-16 la use en "Pagos".
- **Iconos:** `group`, `schedule`, `hourglass_bottom`, `warning` y `support_agent`, con el dibujo de `maquetas.css`; `error` ya está.

### D9 · Los textos nuevos (DP-203)

En `strings_ordenes.xml`, con `plurals` donde cambia el número, y en la guía (6.3) los que no estaban:

- "1 comensal" / "%d comensales" solos, sin nombres;
- la descripción accesible de la píldora: "Demora de %s, en tiempo", "…, primer umbral superado", "…, segundo umbral superado" y "…, tercer umbral superado", con el tiempo como "12 minutos 5 segundos" o "1 hora 5 minutos 12 segundos" (las horas solo desde una hora; "1 minuto", "1 segundo" en singular);
- "Ocupada hace menos de 1 min" (6.1 ya tenía "menos de 1 min").

### D10 · Pruebas en el dispositivo y capturas (DP-204)

- **`TarjetaDispositivoTest`**, en el paquete `ordenes` de `androidTest/` (fuera de "todas las pruebas", como DP-149), con un script nuevo, `android/scripts/tarjeta-en-dispositivo.sh`, con el protocolo de DP-149: recrea la base con `local.env`, prepara los datos de cada método con el simulador, borra los datos de la app y corre un método por vez.
  - **c4:** ESC-1 con 2 comensales, ESC-2, ESC-4 y `cobro-otra-tablet --dejar-pagado 2000` en la mesa 1 (DP-134).
  - **c5-h3:** ESC-1 y ESC-2 en la mesa 1, con los umbrales del restaurante 1; la prueba manda a cocina desde la app y mira la tarjeta en "Ingresadas" mientras pasa por los cuatro niveles (unos 3 min 10 s); las capturas de O-05 y O-09 se sacan ahí.
  - **h4:** ESC-1 y ESC-2, y con la píldora a la vista, `cobro-otra-tablet --dejar-saldo 0`; la píldora deja de verse en 30 s o menos, y se captura O-10.
  - **h5:** ESC-1; ningún texto de "Órdenes" ni de "Pagos" tiene `@`, `invitado.` ni los tokens de mentira, y el script busca lo mismo en el registro de diagnóstico de la corrida, sin copiarlo (DP-96).
  - **O-08:** dentro de c4, con la tarjeta completa.
- **Las capturas:** un `@Preview` por estado a 960 × 600 dp y otro con el sufijo `Referencia` a 1280 × 800 dp (DP-148): `OrdenesIngresadas` (O-05, ya existe, con los datos nuevos), `OrdenesTarjetaCompleta` (O-08), `OrdenesNivelesDeDemora` (O-09: cinco tarjetas, la del tercer nivel dos veces con un segundo de diferencia, porque en una pantalla real las dos fases no conviven, DS-21) y `OrdenesMesaSaldada` (O-10). En el emulador, las cuatro a 1280×800 y 1920×1200, en `docs/evidencias/tk-10/capturas/`.
- **Las capturas que ya existían:** las de "Órdenes" y "Mandar a cocina" que dibujan tarjetas cambian, porque la tarjeta suma filas. Sus `@Preview` pasan a traer los datos del salón de ejemplo (docs/design/README.md) y una hora fija, y sus referencias se vuelven a grabar con el OK del humano, como pide DP-148 para un cambio del diseño.

## Contrato de la pieza

Lo fijan los tests y lo respeta la implementación.

- **`comun/red/ModelosDeRed.kt`:** `MesaDeRed.restaurant: UmbralesDeRed?`; `UmbralesDeRed(yellowTicketSeconds: Int?, redTicketSeconds: Int?, redPulseTicketSeconds: Int?)`; `SesionDeMesaDeRed.amountPaid: BigDecimal?`, `createdAt: String?`, `requestingHelp: Boolean?`, `users: List<ComensalDeRed>`; `ComensalDeRed(name: String?)`; `PedidoDeRed.confirmedAt: String?`. Todos con valor por defecto.
- **`salon/ModelosDeSalon.kt`:** `MesaActiva` suma `comensales: Comensales = Comensales()`, `pagado: BigDecimal? = null`, `ocupadaDesde: Instant? = null`, `pideAyuda: Boolean = false` y `umbrales: Umbrales = Umbrales()`; `Pedido` suma `confirmadoEn: Instant? = null`; `Comensales(cantidad: Int = 0, nombres: List<String> = emptyList())`, con `toString()` sin nombres; `Umbrales(amarillo: Int = 300, rojo: Int = 420, rojoParpadeante: Int = 600)`.
- **`salon/Demora.kt`:** `nivelDeDemora(segundos: Long, umbrales: Umbrales): NivelDeDemora`; `MesaActiva.inicioDeDemora(): Instant?`; `MesaActiva.estaSaldada(): Boolean`; `MesaActiva.demora(ahora: Instant): Demora?` (nula si está saldada o no tiene inicio); `Demora(segundos: Long, nivel: NivelDeDemora)`; `formatearCronometro(segundos: Long): String`; `minutosDeOcupacion(desde: Instant, ahora: Instant): Long`; `esFaseAlterna(ahora: Instant): Boolean`.
- **`salon/SalonViewModel.kt`:** `SalonViewModel(repositorio, reloj: Clock = Clock.systemUTC())`, con `ahora: StateFlow<Instant>`.
- **`salon/PantallaOrdenes.kt`:** `PantallaOrdenes(…, ahora: () -> Instant? = { null })` y `TarjetaDeOrdenes(mesa, grupos, modifier, ahora: () -> Instant? = { null }, pie)`. Sin hora, no hay píldora ni ocupación.
- **`testTag`:** `mesa-N` (ya está), `cabecera-mesa-N`, `cronometro-mesa-N`, `comensales-mesa-N`, `ocupacion-mesa-N`, `montos-mesa-N` y `ayuda-mesa-N`.

## Risks / Trade-offs

- **[Las capturas de TK-09 y TK-12 cambian]** → se graban de nuevo con el OK del humano, al lado de sus imágenes, en el cierre (D10).
- **[El color se lee en una imagen de Robolectric]** → se mira un punto de la cabecera lejos del texto y de la píldora, y se compara con el rol del tema exacto.
- **[c5-h3 dura más de 3 minutos en el dispositivo]** → es un método solo, con su tope, y saca ahí las capturas de los colores.
- **[El reloj de Docker Desktop y el del emulador no coinciden]** → el tiempo de la píldora se compara con el `confirmedAt` de T05 con una tolerancia de 2 s, y el nivel se espera con tope, no al segundo.
