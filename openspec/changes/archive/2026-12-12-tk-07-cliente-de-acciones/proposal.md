## Why

TK-07 ([issue #8](https://github.com/MauroUX/tabbie-waiter/issues/8), [ticket](../../../docs/backlog/tickets/TK-07-cliente-de-acciones.md)): `ClienteHttp` ya no reintenta al fallar la conexión y corta a los 10 s, pero todavía no hay un cliente de las acciones. Falta lo de alrededor: cómo termina una acción, la actualización de mesas y solicitudes antes de terminar, y el registro. Una prueba previa con MockWebServer (`docs/evidencias/tk-07/repeticiones-de-okhttp.md`) mostró además dos repeticiones que `retryOnConnectionFailure(false)` no apaga. OkHttp reenvía el mismo `POST`, con su cuerpo, cuando recibe una redirección 307 o 308, o un 503 con `Retry-After: 0`. Con un 301, 302 o 303 lo repite como `GET`. Un cobro de T11 se registraría dos veces sin que la app lo sepa (M-2). Con este ticket se cierra el walking skeleton.

## What Changes

- **Un solo envío por acción (`comun/red/`, DP-150):** el cliente HTTP único no deja salir un segundo envío automático de una petición que no es `GET` ni `HEAD`, sea cual sea la causa (redirección, 503 con `Retry-After: 0` u otra que OkHttp sume). La acción termina como rechazada, con el código de la primera respuesta. Las consultas (`GET`) no cambian.
- **El cliente de las acciones (`comun/red/`, nuevo):** cada petición de una acción se manda una vez, con un tope de 10 s (DP-26). Termina como hecha, rechazada (con el código HTTP), sin respuesta (a los 10 s) o fallida (con su motivo) (DP-151). Ninguna se repite. Una acción de varias peticiones (DP-32) las manda en serie y se actualiza una sola vez, al final.
- **La actualización antes de terminar (DP-153):** sea cual sea el resultado, antes de dar la acción por terminada el cliente pide a la vez las mesas (`RepositorioDeSalon.consultarMesas`, sin cambiarla) y las solicitudes (`RepositorioDeCobros.actualizarSolicitudes`, nueva). Devuelve lo que encontró en cada una, para los avisos de DS-29. Si la actualización tampoco responde, la acción termina igual, a los 4 s del tope de cada consulta. Del toque al resultado, una acción de una petición tarda como mucho 14 s (DP-152).
- **Las acciones no le hablan al Monitor de conexión** (DP-116). La T05 de la actualización es un sondeo más, como cualquier otra T05.
- **Registro de diagnóstico:** cada petición de una acción enviada y cómo terminó, la actualización con lo que encontró y la acción terminada, con el origen nuevo `accion`. Nunca el cuerpo, la URL, el JWT ni nada de PA-6.
- **WS-c11, sin pantalla:** T11 se declara solo en una interfaz de Retrofit de la prueba, armada con el cliente de la app; `ApiTabbie` no cambia (DP-154).
- **El "Hecho cuando" del skeleton:** se comprueban los ocho criterios de la sección 5.1 y los riesgos de la 6.1, con los registros como evidencia en `docs/evidencias/tk-07/`.
- **Documentación:** DP-150 a DP-154 en su sección de `docs/backlog/tickets/README.md`. Se actualizan `componentes.md`, `walking-skeleton.md` (sección 8), `android/CLAUDE.md` y los tickets TK-12, TK-15 y TK-16, que usan el cliente.

## Capabilities

### New Capabilities

(Ninguna.)

### Modified Capabilities

- `app-base`: entra WS-c11.

## No-alcance

- Las acciones con pantalla, su revisión previa y su bloqueo: TK-12, TK-15 y TK-16. Este cambio no tiene pantallas, y los estados de pantalla y RNF-10 no aplican.
- Registrar cobros desde la app (T11 en `ApiTabbie`): HU-05, en la ampliación.
- El 401 en una acción o en una consulta (SEG-c9) y la revisión de los registros de un turno (SEG-c6): ampliación, con la renovación.
- `salon/` (lo cambia TK-09), `comun/red/ModelosDeRed.kt`, `MainActivity`, `replica/` y `simulator/` no se tocan.
- WS-c1, WS-c2 y WS-c3 se vuelven a medir en el emulador, en el turno que da el humano, después de traer el merge de TK-09. Este cambio no los modifica.
