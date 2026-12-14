## Why

[TK-15](../../../docs/backlog/tickets/TK-15-confirmar-o-eliminar-solicitud.md) (issue #16): "Pagos" ya muestra las solicitudes de cobro presencial (TK-14), pero "Confirmar pago" y "Eliminar" no hacen nada (DP-190). El mozo no puede registrar el cobro que hace en persona ni sacar una solicitud que no corresponde, y un cobro confirmado dos veces (en dos tablets, o por una confirmación que no respondió) es un cobro duplicado (M-2, RA-5, DP-157). TK-15 trae las dos acciones, con el diálogo de RNF-9, la revisión previa y la regla de RF-25 (HU-07, RF-24 a RF-26).

## What Changes

- **"Confirmar pago"** en cada solicitud presencial con comensal identificado: abre el diálogo "¿Confirmar el pago de la mesa N?" con el comensal, el monto, la propina, el total con propina y el tipo de pago (P-07, DS-31). "Volver", el velo y "Atrás" lo cierran sin cambiar nada (HU-07.h4).
- **Confirmar** (T12, `POST /table-sessions/:id/pay`) como una acción de `cobros/` con las reglas comunes de Acciones (TK-12): antes de mandar, una revisión previa con T06. Si la solicitud ya no está, o cambió respecto de lo que mostró el diálogo, no confirma y avisa (HU-07.h2); si la T06 falla, no confirma y avisa. El cuerpo lleva los campos de DP-155 con `prepaid` falso, sin `orderIds` ni `lineItemIds` (DP-158).
- **Solicitud sin comensal identificado** (RF-25, C11): la acción no manda ninguna petición, aunque se la llame por fuera del botón (HU-07.h5).
- **"Eliminar"** (T13, `DELETE /payments/in-person-requests/:requestId`) en todas las solicitudes de "Pagos", sin confirmación (HU-07.c3). Un 404 se dice con lo que encuentra la actualización (DP-159).
- **Un solo bloqueo por solicitud** para confirmar y eliminar: con una en curso, la otra no sale (DP-157, DP-167).
- **El resultado** (HU-07.h1): sin repetir, actualizando mesas y solicitudes antes de dejar volver a intentar; el aviso en la solicitud si sigue (P-10) o al pie si ya no está (P-09, P-10b, P-11, P-06b), con los textos de la guía (6.3).
- **El reacomodo de DS-30:** cuando una solicitud sale de la grilla, "Pagos" no acepta toques durante el deslizamiento ni durante la pausa siguiente (pendiente de TK-14).
- **Estados de la tarjeta de solicitud** (guía, 5.5): "Eliminando…", "Confirmar pago" en curso o "Actualizando…", el otro botón deshabilitado y el aviso dentro de la solicitud.
- **Simulador:** `confirmar-otra-tablet --mesa <n> [--solicitud <id>]`, T12 con el segundo mozo (DP-132), como `eliminar-otra-tablet` (DP-162), para probar HU-07.h2 con un solo emulador.
- **Después del rebase sobre TK-10:** lo pagado de la mesa se comprueba en el estado del Salón y en la tarjeta de "Órdenes", y "N comensales" pasa a la cabecera de "Pagos" (cierra esa parte de DP-191).

## Capabilities

### New Capabilities

- `confirmar-o-eliminar`: confirmar una solicitud de cobro con su diálogo y su revisión previa, y eliminarla, con HU-07.c1, HU-07.c2, HU-07.c3, HU-07.h1, HU-07.h2, HU-07.h4 y HU-07.h5.

### Modified Capabilities

- `pagos`: el requirement de HU-06.c2 deja de decir que "Confirmar pago" y "Eliminar" no mandan nada hasta TK-15 (DP-190). El criterio no cambia.
- `simulador-comensales`: suma `confirmar-otra-tablet`, la parte del simulador de HU-07.h2 (en parte).

## No alcance

- El cobro manual que sugiere RF-25 (HU-05) y "Registrar cobro": la ampliación.
- La lista de cobros de cada mesa, las solicitudes de MercadoPago, HU-07.c4 y HU-07.h3: HU-13, en la ampliación (DP-38). Las de MercadoPago se pueden eliminar desde la acción, pero no se ven en "Pagos".
- El pie de la tarjeta de "Pagos" (lo pagado, lo pendiente y "Cerrar mesa"), que se ve en P-09 y P-10b: TK-16. La diferencia se declara en las capturas.
- `salon/`, `sesion/` y `MainActivity`: los cambian TK-10 y TK-11. "Pagos" solo lee `RepositorioDeSalon`.
- `ClienteDeAcciones` no cambia (DP-165).
- El E2E (`FlujoPrincipalE2ETest`) no cambia (DP-107).
- La réplica no cambia. Del simulador, solo el escenario nuevo con su test.

## Impact

- **App:** `cobros/` (las dos acciones, el cuerpo de T12 en su archivo, la revisión previa en `RepositorioDeCobros`, el ViewModel de las acciones, el diálogo, la pantalla con el aviso al pie y el reacomodo), `comun/red/ApiTabbie.kt` (T12 y T13), `comun/acciones/` (el nombre de la acción separado de la clave del bloqueo, sin cambiar `ClienteDeAcciones`), `comun/ui/componentes/TarjetaDeSolicitud.kt` (sus estados nuevos) y `res/values/strings_pagos.xml`.
- **Pruebas:** tests locales nuevos (acciones con MockWebServer, ViewModel, diálogo, pantalla, tarjeta), los `@Preview` de P-05 a P-11, una clase nueva en el dispositivo y su script.
- **Simulador:** `simulator/src/` (el escenario) y un test nuevo en `simulator/test/`.
- **Documentación:** DP-205 a DP-214 en `docs/backlog/tickets/README.md`; la guía (6.3) con los textos nuevos; `android/CLAUDE.md` (el script nuevo); `AGENTS.md` y `docs/architecture/infraestructura.md` (el escenario nuevo del simulador); `docs/evidencias/tk-15/`.
- **Contrato:** ninguno. T12 y T13 ya existen en la réplica (TK-13); la app empieza a usarlos.
