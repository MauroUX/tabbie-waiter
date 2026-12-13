## Why

TK-13 ([issue #14](https://github.com/MauroUX/tabbie-waiter/issues/14), [ticket](../../../docs/backlog/tickets/TK-13-simulador-pagos.md)) suma al simulador lo que piden las pruebas de "Pagos": la solicitud de cobro sin comensal identificado (ESC-6), y la eliminación de una solicitud y el cierre de una mesa desde otra tablet, con la cuenta del segundo mozo del restaurante 1. Para eso construye en la réplica los dos endpoints que el reparto de DP-53 le asigna: T12 (`POST /table-sessions/:id/pay`) y T13 (`DELETE /payments/in-person-requests/:requestId`), con el evento `in-person-payment-request-deleted`. Con ellos comprueba O2 contra la réplica (SEG-c2).

Sin este cambio, TK-14, TK-15 y TK-16 no tienen contra qué probar: ninguna solicitud llega sin comensal identificado, ninguna se confirma ni se elimina, ningún evento de eliminación llega por `/sse/waiters` y ninguna mesa se cierra desde otra tablet. Además, O2 sigue "observado en el código, sin verificar" en el contexto.

## What Changes

- **Dos endpoints nuevos en la réplica** (`replica/src/`), con las rutas, los cuerpos y el evento del contexto. Cada uno tiene su prueba de contrato y su entrada generada en `docs/api/openapi.yaml` (DP-52):
  - T12 `POST /table-sessions/:id/pay` (J; `@Roles` **sin** `RolesGuard` ni chequeo de restaurante): **reproduce O2 a propósito** (DP-50). Confirma una solicitud como T11 cobra: suma lo pagado y la propina, inserta un `payment` con el comensal y el método de la solicitud, salda la mesa si corresponde y borra la solicitud, sin evento (C9). **Reproduce C11 a propósito:** con un `userId` que no es número, escribe `amountPaid` y `tips` y después responde 400.
  - T13 `DELETE /payments/in-person-requests/:requestId` (J + R): borra la solicitud del restaurante del usuario en Redis y emite `in-person-payment-request-deleted` con `data: {requestId, restaurantId}` (C9, C12).
- **El simulador** (`simulator/`):
  - ESC-6, "Pedir un cobro sin comensal identificado": ESC-5 con `userId: "guest"` (C11);
  - la eliminación de una solicitud desde otra tablet (T13) y el cierre de una mesa desde otra tablet (T14), con el segundo mozo, como el cobro de otra tablet (DP-132);
  - una línea del registro del turno por cada petición nueva.
- **Pruebas:**
  - el contrato de T12, de T13 y de su evento, en `replica/tests/contrato/`;
  - SEG-c2 en `replica/tests/seguridad/` (DP-14), con JWT firmados y en la CI, con su evidencia en `docs/evidencias/tk-13/`, y la comprobación de la evidencia extendida a ese archivo;
  - los escenarios nuevos, en `simulator/test/`.
- **Documentación:** `infraestructura.md` y `AGENTS.md` (los escenarios nuevos y cómo se corren), `componentes.md` (ESC-6 y lo que hace el segundo mozo), `seguridad.md` (la "Comprobación" de O2), `compose.yaml` (los comentarios de la evidencia y de los escenarios) y `docs/backlog/tickets/README.md`: DP-155 a DP-164.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `contrato-replica`: suma una entrada por T12, por T13 y por su evento, con sus huecos resueltos, y el criterio SEG-c2. Cambia el requirement de la evidencia sintética, que pasa a cubrir también SEG-c2. Ninguna ruta, cuerpo ni evento del contexto cambia (DP-49).
- `simulador-comensales`: suma ESC-6, la eliminación y el cierre desde otra tablet, con los scenarios de HU-06.h3, HU-06.h4, HU-06.h7 y HU-07.h5 en la parte que hereda el ticket. Cambian dos requirements: el de la línea de comandos y el del registro del turno.

## No-alcance

Lo que este cambio **no** hace (ticket, "No incluye", y huecos decididos en `design.md`):

- **ESC-5 y el registro del turno:** ya existen (TK-03). ESC-6 reusa ESC-5.
- **El cobro manual de otra tablet:** ya existe (TK-08).
- **La confirmación de una solicitud desde otra tablet** (T12 por el simulador, HU-12.h3): ampliación. El simulador no llama a T12; T12 se prueba por HTTP en `replica/tests/`.
- **Las solicitudes y los cobros de MercadoPago** (HU-13, DP-38).
- **Pagar por pedido o por ítem** (`order`, `orderIds`, `lineItemIds` en T12) **ni marcar como pagados los pedidos "por usuario":** T12 acepta esos campos y no los usa; los pedidos se marcan solo al saldar la mesa (DP-128). La app no los manda y el contexto no fija cómo se calculan (design, D1).
- **La parte de la app** de HU-06, HU-07 y HU-08: TK-14 a TK-16. Ningún archivo de `android/`.
- **El código de Tabbie no se lee** (0010). Lo que el contexto no fija está en `design.md`, "Huecos del contrato".

## Impact

- **`replica/src/`:**
  - `TableSessionModule`: T12, que reusa el bloqueo de T11, `saldarSiCorresponde` y `borrarSolicitudesDeSesion` (DP-127, DP-128, DP-139);
  - `PaymentModule`: T13 y el borrado de una solicitud por su id;
  - el evento `in-person-payment-request-deleted`, en el stream que ya existe.
  - Sin migraciones: las columnas ya existen (TK-01).
- **`replica/tests/`:** archivos nuevos en `contrato/` y `seguridad/`. Cambian dos de apoyo y de evidencia: `apoyo/evidencia.ts` (la carpeta del ticket y `DELETE`, con lo de TK-08 igual) y `seguridad/evidencia-tk08.test.ts` (suma `tk-13/seg-c2.md`).
- **`simulator/src/` y `simulator/test/`:** escenarios, argumentos, cliente (`DELETE` y `PATCH`) y registro. Un archivo de prueba nuevo, que corre al final de la suite. Las pruebas existentes no cambian, salvo el orden de archivos (`apoyo/orden-de-archivos.js`).
- **`compose.yaml`:** solo comentarios; las variables del segundo mozo ya llegan al simulador (TK-08).
- **Archivos locales de variables:** ningún nombre nuevo.
- **CI:** no cambia. SEG-c2 corre con la suite de la réplica, sin Firebase.
- **Documentos:** los de "What Changes".
