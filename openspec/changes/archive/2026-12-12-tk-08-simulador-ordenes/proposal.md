## Why

TK-08 ([issue #9](https://github.com/MauroUX/tabbie-waiter/issues/9), [ticket](../../../docs/backlog/tickets/TK-08-simulador-ordenes.md)) suma al simulador lo que piden las pruebas de "Órdenes", del inicio de sesión y de mandar a cocina: el pedido de ayuda (ESC-4), la cancelación del comensal (ESC-7), los pedidos en el segundo restaurante (ESC-8) y los cobros que registra otra tablet con la cuenta del segundo mozo. Para eso construye en la réplica los endpoints que el reparto de DP-53 le asigna: T08, T09, T11, T14 y `PUT /table-sessions/:id/request-help`. Con ellos comprueba O1, O3 y O4 contra la réplica (SEG-c1, SEG-c3 y SEG-c4).

Sin este cambio, TK-09, TK-10, TK-11 y TK-12 no tienen contra qué probar: ninguna mesa pide ayuda, ningún comensal cancela, ningún cobro sube lo pagado y ningún pedido pasa a cocina. Además, ninguno de los tres huecos de seguridad se comprobó en ejecución: el contexto los marca "observado en el código, sin verificar".

## What Changes

- **Cinco endpoints nuevos en la réplica** (`replica/src/`), con las rutas, los cuerpos y los eventos del contexto. Cada uno tiene su prueba de contrato y su entrada generada en `docs/api/openapi.yaml` (DP-52):
  - T08 `PUT /orders/:id/send-to-kitchen` (J + R; el pedido tiene que ser del restaurante del usuario): pasa el pedido a `in_kitchen` y fija `sentToKitchenAt`. Acepta también un `pending` sin recalcular el total, como el contexto (C5).
  - T09 `PUT /orders/:id/cancel` (J, sin `@Roles`): la misma ruta cancela como mozo y como comensal, con `reason` en la raíz del body (DP-19, C6). El rol se evalúa en el servicio.
  - T11 `POST /table-sessions/:id/add-payment` (J; `@Roles` **sin** `RolesGuard`): **reproduce O2 a propósito** (DP-50). Si la mesa queda saldada, marca los pedidos y borra las solicitudes de la sesión (C8, C9).
  - T14 `PATCH /table-sessions/close/:id`, **sin guard**: **reproduce O3 a propósito** (DP-50). Volver a cerrar una sesión cerrada libera la mesa aunque tenga otra sesión activa (C13).
  - `PUT /table-sessions/:id/request-help` (J): pone `requestingHelp` en `true`, y nada lo vuelve a `false`: **reproduce O1 a propósito** en la parte que la réplica construye (DP-50, DP-54).
- **Lo que pasa al saldar la mesa, en un solo lugar:** T11 lo usa ahora, y T12 (TK-13) lo va a usar sin escribirlo de nuevo.
- **El simulador** (`simulator/`):
  - ESC-4 (pedir ayuda) y ESC-7 (cancelar un pedido dado, en el momento en que la prueba lo pide);
  - `--invitado <guestId>` en ESC-2, ESC-4, ESC-5 y ESC-7, para que el mismo comensal actúe en varias corridas;
  - el cobro de otra tablet, con la cuenta del segundo mozo del restaurante 1: un monto, "dejá lo pagado en X" o "dejá el saldo en X", con centavos;
  - el inicio de sesión de ese mozo con Firebase y T01, o con un JWT que recibe por una variable de entorno;
  - una línea del registro del turno por cada petición nueva.
- **ESC-8** no es un escenario nuevo: es ESC-2 con `--restaurante` y un producto del restaurante 2.
- **Pruebas:**
  - el contrato de cada endpoint, en `replica/tests/contrato/`;
  - SEG-c1, SEG-c3 y SEG-c4, en `replica/tests/seguridad/` (DP-14), con su evidencia en `docs/evidencias/tk-08/`;
  - los escenarios, en `simulator/test/`;
  - una prueba local (`PRUEBAS_LOCALES=1`) del inicio de sesión real del segundo mozo.
- **`compose.yaml`:**
  - el simulador recibe la API key de Firebase, la contraseña del segundo mozo (de `cuentas.env`, opcional) y el JWT opcional;
  - las pruebas pueden escribir la evidencia.
- **Documentación:** `infraestructura.md` (los escenarios nuevos y cómo se corren), `componentes.md` (ESC-8 y el cobro de otra tablet), `AGENTS.md` (los comandos nuevos), `seguridad.md` (la línea "Comprobación" de O1, O3 y O4) y `docs/backlog/tickets/README.md`: DP-125 a DP-136, y la dependencia de TK-13 en TK-08.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `contrato-replica`: suma una entrada por cada endpoint que construye este cambio (T08, T09, T11, T14 y `request-help`), con sus huecos resueltos, y los criterios SEG-c1, SEG-c3 y SEG-c4. Ninguna ruta, cuerpo ni evento del contexto cambia (DP-49).
- `simulador-comensales`: suma ESC-4, ESC-7, el cobro de otra tablet y `--invitado`, con los scenarios de HU-02.c4, HU-02.h4, HU-02.h7, HU-02.h8, HU-01.h6 y HU-04.h2 en la parte que hereda el ticket, y la DoD propia del ticket. Cambian dos requirements: el de la línea de comandos y el del registro del turno.

## No-alcance

Lo que este cambio **no** hace (ticket, "No incluye"):

- **ESC-1, ESC-2, ESC-5, la sesión del comensal y el registro del turno:** ya existen (TK-03). Este cambio solo les suma `--invitado`, y al registro, las líneas del mozo.
- **ESC-6, la solicitud de MercadoPago, el cierre desde otra tablet, T12, T13 y la comprobación de O2 (SEG-c2):** TK-13. T11 reproduce O2, pero SEG-c2 no se comprueba acá.
- **La confirmación de una solicitud desde otra tablet (HU-12.h3):** ampliación.
- **`/attend` (T10), T04 y T18:** no se construyen (DP-54). SEG-c1 y SEG-c3 se comprueban con T05 y T14.
- **La parte de la app** de HU-02, HU-01 y HU-04: TK-09 a TK-12. Este cambio prueba solo lo que la réplica y el simulador ponen.
- **Ningún archivo de `android/`.**
- **Ningún cambio en `/join`** (DP-83): SEG-c4 siembra en MySQL lo que `/join` no deja hacer.
- **El código de Tabbie no se lee** (0010). Lo que el contexto no fija está en `design.md`, "Huecos del contrato", para que lo decida el humano.

## Impact

- **`replica/src/`:**
  - `OrderModule`: T08 y T09;
  - `TableSessionModule`: T11, T14 y `request-help`;
  - `PaymentModule`: el borrado de las solicitudes de una sesión, para T11 y T14.
  - Sin migraciones: las columnas ya existen (TK-01).
- **`replica/tests/`:** archivos nuevos en `contrato/` y `seguridad/`. Los existentes no cambian.
- **`simulator/src/` y `simulator/test/`:** escenarios, argumentos, cliente y registro. Las pruebas existentes no cambian.
- **`compose.yaml`:** variables del servicio `simulador` y de `pruebas-simulador`, y la carpeta de evidencia de `pruebas`.
- **Archivos locales de variables:** no hace falta ningún nombre nuevo. La prueba local usa `FIREBASE_WEB_API_KEY` (`local.env`) y `CONTRASENA_MOZO2_R1` (`cuentas.env`), que ya existen.
- **CI:** no cambia. Las dos suites ya corren en orden, y la prueba local no corre en la CI (DP-43).
- **Documentos:** los de "What Changes".
