# TK-07 · "Hecho cuando" del walking skeleton

Se comprueba la [sección 8 de walking-skeleton.md](../../architecture/walking-skeleton.md#8-hecho-cuando): los ocho criterios de la sección 5.1 y los riesgos de la 6.1, en la rama `mc/tk-07-cliente-de-acciones`.

## Los ocho criterios

| Criterio | Cómo se probó | Corrida | Resultado | Evidencia |
|---|---|---|---|---|
| WS-c1 | En el emulador, contra la réplica: `WsC1DispositivoTest` | **Pendiente:** el turno del emulador, después de traer el merge de TK-09 | — | — |
| WS-c2 | En el emulador: `medir-eventos.sh`, 20 repeticiones | **Pendiente:** el mismo turno | — | — |
| WS-c3 | En el emulador: `medir-eventos.sh`, 20 repeticiones | **Pendiente:** el mismo turno | — | — |
| WS-c5 | MockWebServer en tiempo real: `CortesEnTiempoRealTest`, 5 con cada forma | 2026-12-12, `-PtiempoReal` | 10 de 10, entre 5 700 y 6 502 ms | [WS-c5.md](skeleton/WS-c5.md) y sus `.log` |
| WS-c6 | Igual: un corte de 3 s | 2026-12-12 | 10 de 10, sin aviso | [WS-c6.md](skeleton/WS-c6.md) |
| WS-c7 | Igual: un corte de 20 s | 2026-12-12 | 10 de 10, entre 41 y 3 955 ms | [WS-c7.md](skeleton/WS-c7.md) |
| WS-c9 | Igual: MockWebServer detenido 60 s | 2026-12-12 | 3 de 3, entre 276 y 974 ms; el pedido por evento, en 5 ms o menos | [WS-c9.md](skeleton/WS-c9.md) |
| WS-c11 | MockWebServer en tiempo real: `WsC11EnTiempoRealTest`, 10 con cada forma | 2026-12-12 | 20 de 20. Una sola T11 en cada una. Si retiene la respuesta, `sin-respuesta` entre los 10 015 y los 10 017 ms; si se desconecta, `fallida` a los 99 ms. T05 y T06 llegan después de T11 y antes del fin. | [WS-c11.md](WS-c11.md) y sus `.log` |

**WS-c5, WS-c6, WS-c7 y WS-c9 se volvieron a correr acá** porque TK-07 cambió el cliente HTTP único (DP-150) y, con la revisión adversarial, el tope de las consultas (D9). Las tablas son de la corrida posterior a esos arreglos. Además, en la suite (`./gradlew testLocalDebugUnitTest`, 362 tests, 0 fallos) corren:

- los bordes en tiempo virtual de WS-c5 a WS-c9;
- WS-c11 una vez con cada forma (`WsC11Test`);
- los segundos envíos de OkHttp (`RepeticionesDelClienteTest`).

## Los riesgos de la sección 6.1

| Riesgo | Criterio | Tests que lo despejan |
|---|---|---|
| Un stream caído sin heartbeat | WS-c5, WS-c7 | `ReconexionDeEventosTest` ("WS-c5 · cuando el Monitor muestra el aviso, cierra la conexión abierta por el corte", "WS-c7 · con la vuelta que quita el aviso la reabre en el momento"), `RecuperacionDePuntaAPuntaTest`, y `CortesEnTiempoRealTest` WS-c5 y WS-c7 con la forma "no responde" |
| La espera creciente de la reconexión no tiene tope | WS-c9 | `ReconexionDeEventosTest` ("WS-c9 · si el servidor la cierra, la reabre tras 500, 1000, 2000, 4000 y 4000 ms") y `CortesEnTiempoRealTest` WS-c9 |
| El JWT del stream | WS-c1 | `EventosTest` ("WS-c1 · abre una sola conexión, con el JWT en el encabezado y sin query"), `RegistroSinDatosSensiblesTest` y `WsC1DispositivoTest`, contra la réplica (pendiente del turno del emulador) |
| Los reintentos automáticos del cliente HTTP | WS-c11 | `WsC11Test`, `WsC11EnTiempoRealTest`, `RepeticionesDelClienteTest` (301, 302, 303, 307, 308 y 503 con `Retry-After: 0`, una sola petición), `ClienteHttpTest` (el corte después de recibir no se repite), `ReglasDelClienteTest` (`retryOnConnectionFailure(false)`, sin `retry`) y `UnSoloClienteTest` (ningún otro cliente, ni derivado, ni con los interceptores cambiados). La sonda previa está en [repeticiones-de-okhttp.md](repeticiones-de-okhttp.md). |
| Unirse a la mesa y autenticar al comensal | WS-c1 | Las pruebas del simulador de TK-03 (ESC-1 con el invitado y `/join`) y `WsC1DispositivoTest` con ESC-1 en las mesas 1 y 2 (pendiente del turno del emulador) |
| El reloj del emulador | WS-c2, WS-c3 | `medir-eventos.sh`, que antes de medir comprueba que el emulador y el contenedor no difieran más de 1 s de la máquina, y compara los relojes en cada repetición (pendiente del turno del emulador) |
