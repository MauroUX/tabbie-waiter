## Why

[TK-10](../../../docs/backlog/tickets/TK-10-tarjeta-y-cronometro.md) (issue #11): hoy la tarjeta de "Órdenes" muestra solo "Mesa N" y los pedidos. El mozo no ve quién está en la mesa, cuánto consumió y pagó, hace cuánto la ocuparon, si pidió ayuda ni cuánto hace que espera su pedido más antiguo. TK-10 completa la cabecera de la tarjeta y suma el cronómetro de demora, que cambia de color con los umbrales del restaurante y desaparece al saldar la mesa (HU-02, RF-7, RF-8, RF-9).

## What Changes

- **Salón lee más de T05** (`comun/red/ModelosDeRed.kt`): de cada mesa, solo los tres umbrales de `restaurant`; de la sesión, `amountPaid`, `createdAt`, `requestingHelp` y el `name` de cada usuario; de cada pedido, `confirmedAt`. Todo con valores por defecto. No se declaran `email`, el resto de la fila del restaurante ni los demás campos de O4 (PA-5, RA-4).
- **`MesaActiva` suma** los comensales (cuántos y los nombres que se pueden mostrar), lo pagado, desde cuándo está ocupada, si pide ayuda y sus umbrales; `Pedido` suma su `confirmedAt`. Ni los nombres ni los emails llegan al registro, y `toString()` no incluye los nombres (DP-84).
- **Las reglas de la demora** (`salon/`), sin interfaz: desde cuándo cuenta, el nivel con cada umbral, si la mesa está saldada, y los formatos del cronómetro y de la ocupación.
- **Un solo tic por pantalla:** `SalonViewModel` expone la hora, del `Clock` de `ModuloComun`, una vez por segundo. Todas las tarjetas leen la misma, así el tercer nivel alterna en fase (DS-21).
- **La tarjeta de "Órdenes"** (`salon/PantallaOrdenes.kt`): cabecera con el color del nivel, la píldora del cronómetro, los comensales y la ocupación; la línea de los montos o "Sin consumo"; la píldora "Pide ayuda" (O-05, O-08, O-09, O-10).
- **Componentes nuevos** en `comun/ui/componentes/`, cada uno en su archivo: la píldora del cronómetro, la píldora de ayuda, el dato con icono de la cabecera y la línea de lo pagado. `TarjetaDeMesa` suma parámetros opcionales, así "Pagos" compila sin tocarse. Los iconos `group`, `schedule`, `hourglass_bottom`, `warning` y `support_agent`.
- **Textos** en `res/values/strings_ordenes.xml`, y los que la guía no tenía, en su sección 6.3.
- **Pruebas en el dispositivo** contra la réplica local: HU-02.c4 con ESC-1, el pedido de ayuda y un cobro de otra tablet; HU-02.c5 y HU-02.h3 con los umbrales del restaurante 1; HU-02.h4 con `cobro-otra-tablet --dejar-saldo 0`; HU-02.h5 con los emails de invitado de T05, con un script que prepara los datos de cada método.
- **Capturas** de O-05, O-08, O-09 y O-10, a 960 × 600 dp y a 1280 × 800 dp, y en el emulador a 1280×800 y 1920×1200.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `ordenes`: se suman los requirements de HU-02.c4, HU-02.c5, HU-02.h3, HU-02.h4 y HU-02.h5. Los que ya estaban no cambian.

## No alcance

- "Atendido" junto a la píldora de ayuda (HU-10) y "Registrar cobro" (HU-05): son de la ampliación.
- "N comensales" en la tarjeta de "Pagos" (DP-191): lo hace TK-15 después de este merge, con los campos nuevos de `MesaActiva`. `cobros/` no se toca.
- El pie de "Pagos" con lo pagado y "Saldada": TK-16.
- La franja de atención (DS-25, DP-103).
- Las pestañas y la lista de mesas (TK-09) y "Mandar a cocina" (TK-12) no cambian de comportamiento.
- `sesion/`, `MainActivity` y `comun/red/` fuera de `ModelosDeRed.kt`: no se tocan.
- El E2E (`FlujoPrincipalE2ETest`) no cambia (DP-107).
- La réplica y el simulador no cambian.

## Impact

- **App:** `comun/red/ModelosDeRed.kt`, `salon/` (modelos, repositorio, reglas de la demora, ViewModel y pantalla), `comun/ui/componentes/` (cuatro componentes nuevos y los parámetros opcionales de `TarjetaDeMesa`), cinco iconos y `res/values/strings_ordenes.xml`.
- **Pruebas:** tests locales nuevos (lectura de T05, reglas, ViewModel, pantalla y componentes), una clase nueva en el dispositivo y su script. Los `@Preview` de "Órdenes" y de "Mandar a cocina" que dibujan tarjetas cambian, y sus referencias se vuelven a grabar con el OK del humano.
- **Documentación:** DP-195 a DP-204 en `docs/backlog/tickets/README.md`; la guía (5.2 y 6.3); `android/CLAUDE.md` (la clase y el script nuevos); `docs/evidencias/tk-10/`.
- **Contrato:** ninguno. Se lee T05, que ya se consultaba.
