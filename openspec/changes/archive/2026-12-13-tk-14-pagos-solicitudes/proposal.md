## Why

[TK-14](../../../docs/backlog/tickets/TK-14-pagos-solicitudes.md) (issue #15): hoy "Pagos" muestra un estado provisorio (DP-147) y el mozo no ve las solicitudes de cobro presencial que le piden los comensales, ni cuántas hay. Cobros ya consulta T06 y escucha T17 e `in-person-payment-request-deleted` (TK-05, TK-13), pero nada de eso llega a la pantalla. TK-14 trae la pantalla "Pagos" y el indicador sobre "Pagos" en la navegación principal (HU-06, RF-20 a RF-22).

## What Changes

- **Pantalla "Pagos"** (`cobros/`), que reemplaza el estado provisorio de DP-147: una tarjeta por mesa activa de Salón, por número de mesa, con sus solicitudes de cobro presenciales o "Sin solicitudes de cobro", y los estados de carga, error y vacío (P-01 a P-04). El aviso sin conexión sigue siendo de la navegación (P-12).
- **Ítem de cada solicitud** (P-04, P-05): el comensal por su nombre, o "Comensal sin identificar" cuando el `userId` no es un entero mayor que cero (C11), aunque la solicitud traiga nombre (DP-161); el monto, la propina si la hay y el medio de pago; "Confirmar pago" y "Eliminar", que todavía no hacen nada (sus acciones son de TK-15).
- **Indicador sobre "Pagos"** en la navegación principal: cuenta las solicitudes que se ven en "Pagos", es decir, las presenciales de las mesas activas de Salón, sin las de MercadoPago (RF-21, DP-38).
- **Cobros lee más de cada solicitud:** el nombre del comensal (`userName`), que es un dato sensible (DP-84) y nunca llega al registro. Reconoce las de MercadoPago por `method` o por el `requestId` `mp-…`. Expone si T06 falló sin datos, para el estado de error, y deja volver a consultar.
- **Componentes nuevos** en `comun/ui/componentes/`: la tarjeta de solicitud de cobro (guía, 5.5) y la insignia de la barra lateral (guía, 4.6), que `ItemDeBarraLateral` suma como parámetro. Un formateador único de montos (guía, 6.1).
- **Textos** en `res/values/strings_pagos.xml`; se quitan los del estado provisorio.
- **Pruebas en el dispositivo** contra la réplica local con Firebase: ESC-5 y ESC-6, la eliminación y el cierre desde otra tablet, el cobro de otra tablet, el vencimiento corto y la red del emulador cortada, con un script que prepara los datos de cada método, y la medición de los 2 s de HU-06.h1.
- **Capturas** de P-01 a P-05 y P-12 a 960 × 600 dp y a 1280 × 800 dp, y en el emulador a 1280×800 y 1920×1200, más las dos pantallas de HU-06.h3.

## Capabilities

### New Capabilities

- `pagos`: la pantalla "Pagos" y el indicador sobre "Pagos", con los criterios HU-06.c1, HU-06.c2, HU-06.h1, HU-06.h3, HU-06.h4, HU-06.h5, HU-06.h6 y HU-06.h7.

### Modified Capabilities

- `ordenes`: el requirement de HU-02.c1 deja de decir que "Pagos" muestra un estado provisorio hasta TK-14 (DP-147). El criterio no cambia.

## No alcance

- Confirmar y eliminar una solicitud, la regla de RF-25 (no confirmar sin comensal, HU-07.h5) y el reacomodo de la grilla con la pausa de toques (DS-30), que protege toques sobre acciones que todavía no existen: TK-15.
- El pie de cada tarjeta (lo pagado, lo pendiente, "Saldada", "Sin consumo" y "Cerrar mesa"): TK-16.
- "N comensales" en la cabecera de la tarjeta: Salón no lee los comensales de T05 (DP-140), y eso es de TK-10.
- Las solicitudes de MercadoPago y los cobros registrados de cada mesa: HU-13, en la ampliación (DP-38).
- "Atendido" en "Pagos" (HU-10) y la franja de atención (DS-25, DP-103).
- `salon/`, `sesion/` y `MainActivity`: los cambian TK-12 y TK-11, que corren en paralelo. "Pagos" solo lee `RepositorioDeSalon.estado` y llama a `volverACargar`, que ya existen.
- El E2E (`FlujoPrincipalE2ETest`) no cambia (DP-107).
- La réplica y el simulador no cambian: el vencimiento corto se pasa por el entorno del shell al recrear la réplica.

## Impact

- **App:** `cobros/` (modelo de la solicitud, lector, repositorio, lo que se ve en "Pagos", la pantalla y sus ViewModels), `NavegacionPrincipal.kt` (el contenido de "Pagos" y la insignia), `comun/ui/componentes/` (tarjeta de solicitud, insignia y el parámetro nuevo de `ItemDeBarraLateral`), `comun/ui/` (formato de montos), `res/values/strings_pagos.xml`, `res/values/strings.xml` (se quitan los textos provisorios) y dos iconos (`person_off`, `info`).
- **Pruebas:** tests locales nuevos de Cobros, de la pantalla, de la navegación con la insignia y de los componentes; `NavegacionPrincipalTest` y el `@Preview` provisorio de TK-09 cambian porque DP-147 se va; una clase nueva en el dispositivo y su script.
- **Documentación:** DP-185 a DP-194 en `docs/backlog/tickets/README.md`; `android/CLAUDE.md` (el script nuevo); la guía si el plan aprobado suma un texto; `componentes.md` si nombra el estado provisorio; `docs/evidencias/tk-14/`.
- **Contrato:** ninguno. Se leen T05, T06, T17 e `in-person-payment-request-deleted`, que ya se consultaban o escuchaban.
