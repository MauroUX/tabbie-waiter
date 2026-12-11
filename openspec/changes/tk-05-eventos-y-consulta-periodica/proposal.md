## Why

TK-05 ([issue #6](https://github.com/MauroUX/tabbie-waiter/issues/6), [ticket](../../../docs/backlog/tickets/TK-05-eventos-y-consulta-periodica.md)): hoy la app consulta las mesas una sola vez y no se entera de nada más. Para servir de panel tiene que recibir los pedidos confirmados y las solicitudes de cobro en 2 s o menos (RNF-1) y mantenerse al día sola (RNF-2). Completa WS-c1 y es la primera medición de la app contra la réplica.

## What Changes

- **Eventos:** una sola conexión a `/sse/waiters` por sesión, con el JWT en el encabezado `Authorization` (0008), para los tres eventos. Un evento que no se puede leer no cierra la conexión: pide la consulta que corresponde (RF-12, DP-29).
- **Salón:** consulta T05 al iniciar sesión, cada 5 s y ante un evento de pedido (DP-25). Guarda en memoria las mesas con sus pedidos.
- **Cobros (nuevo):** consulta T06 cada 15 s y T07 cada 15 s, una vez por mesa activa (DP-25). Agrega y quita solicitudes por evento.
- **Cliente HTTP:** sigue siendo uno solo y sin reintentos (DP-27). La conexión de eventos no tiene tope de espera; las consultas siguen en 4 s (DP-26).
- **Registro de diagnóstico:** anota la apertura y el cierre de la conexión de eventos, y de cada cambio dice si vino de un evento o de la consulta.
- **Medición:** un script corre las 20 repeticiones de WS-c2 y las 20 de WS-c3 en el emulador y cruza el registro de la app con el del simulador. Los resultados quedan en `docs/evidencias/tk-05/`.
- **Documentación:** RA-6 en `seguridad.md` y las decisiones nuevas como DP en `docs/backlog/tickets/README.md`.

## Capabilities

### New Capabilities

(Ninguna.)

### Modified Capabilities

- `app-base`: WS-c1 pasa a estar entero, sin el "en parte" (se suman la conexión de eventos y la primera consulta de solicitudes y cobros), y entran WS-c2 y WS-c3.

## No-alcance

- El aviso sin conexión, la reconexión y la actualización al reconectar: TK-06. Hasta entonces, una conexión de eventos que se cae se anota y no se reabre, y una consulta que falla espera a la siguiente.
- Lo que ve el mozo con cada evento: TK-09 ("Órdenes") y TK-14 ("Pagos"). Este cambio no tiene pantallas nuevas. La lista sin diseño del Salón es la misma, y ahora se actualiza sola.
- El aviso y el sonido de pedido confirmado (HU-03), WS-c4, la renovación del JWT y el 401: ampliación.
- **`in-person-payment-request-deleted` contra la réplica:** la réplica no lo emite hasta TK-13. La app ya lo atiende, pero acá se prueba solo con MockWebServer. No es un fallo de este cambio.
- El E2E `FlujoPrincipalE2ETest`, en rojo hasta TK-12 (DP-107): no se toca.
- Ningún cambio en `replica/`, en `simulator/` ni en el contrato del contexto (DP-49).

## Impact

- **Código:** `comun/eventos/` y `cobros/` (nuevos), `comun/red/`, `comun/diagnostico/` y `salon/` en `android/app/src/main`, con sus pruebas. Cambian tests de TK-04 que decían que el Salón consulta una sola vez; cada uno va en el plan, con su motivo.
- **Dependencias nuevas:** `okhttp-sse`, de la misma versión que OkHttp (5.3.2).
- **Scripts:** la medición, en `android/scripts/`.
- **Contrato:** ninguno cambia. La app consume T05, T06, T07 y `/sse/waiters` (T16, T17 y `in-person-payment-request-deleted`).
