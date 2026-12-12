# TK-07 · Repeticiones de OkHttp con `retryOnConnectionFailure(false)`

Comprobación previa al change, el 2026-12-12, con OkHttp 5.3.2 y MockWebServer 3. El cliente es `ClienteHttp.crear` de la app, sin cambios. Manda un `POST /table-sessions/11/add-payment` con cuerpo de 14 bytes. MockWebServer responde primero lo que dice cada fila y después un `201`, que haría pasar una repetición. La prueba fue descartable y no quedó en el repositorio. Las pruebas que la reemplazan son las de `RepeticionesDelClienteTest` (DP-150).

| Primera respuesta | Peticiones recibidas | Resultado que vio la app | Qué recibió MockWebServer |
|---|---|---|---|
| 307 + `Location` | 2 | 201 | `POST /table-sessions/11/add-payment` (14 B), `POST /redirigida` (14 B) |
| 308 + `Location` | 2 | 201 | `POST /table-sessions/11/add-payment` (14 B), `POST /redirigida` (14 B) |
| 301 + `Location` | 2 | 201 | `POST …/add-payment` (14 B), `GET /redirigida` (0 B) |
| 302 + `Location` | 2 | 201 | `POST …/add-payment` (14 B), `GET /redirigida` (0 B) |
| 303 + `Location` | 2 | 201 | `POST …/add-payment` (14 B), `GET /redirigida` (0 B) |
| 503 + `Retry-After: 0` | 2 | 201 | `POST …/add-payment` (14 B), `POST …/add-payment` (14 B) |
| 503 sin `Retry-After` | 1 | 503 | `POST …/add-payment` (14 B) |
| 408 | 1 | 408 | `POST …/add-payment` (14 B) |

- **307 y 308:** OkHttp reenvía el mismo `POST`, con el cuerpo, a la `Location`.
- **503 con `Retry-After: 0`:** OkHttp repite el mismo `POST` al mismo endpoint. `retryOnConnectionFailure(false)` no lo apaga; el 408 sí lo respeta.
- **301, 302 y 303:** la segunda petición es un `GET` sin cuerpo. No repite el cobro, pero la app recibe como resultado de la acción la respuesta de otra petición.
