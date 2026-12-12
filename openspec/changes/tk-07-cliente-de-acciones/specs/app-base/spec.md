## ADDED Requirements

### Requirement: WS-c11 · Una acción que cambia datos y no responde no se repite

Cada petición de una acción que cambia datos SHALL salir hacia la red una sola vez, por el cliente HTTP único (DP-27). La app MUST NOT repetirla, y tampoco el cliente. Eso incluye los reintentos al fallar la conexión y cualquier segundo envío automático de una petición que no es `GET` ni `HEAD`: una redirección (301, 302, 303, 307 o 308) o un 503 con `Retry-After: 0` (DP-150). Una consulta (`GET`) MUST NOT cambiar por esta regla.

Cada petición de una acción SHALL terminar de una de cuatro formas (DP-151):

- **hecha:** respuesta 2xx;
- **rechazada:** cualquier otra respuesta, con su código HTTP, incluido el de una primera respuesta que pedía un segundo envío;
- **sin respuesta:** no respondió en 10 s (DP-26);
- **fallida:** se cerró la conexión, no se pudo conectar o la respuesta 2xx no se pudo leer, con su motivo.

Antes de dar la acción por terminada, sea cual sea el resultado, la app SHALL pedir a la vez las mesas activas (T05) y las solicitudes de cobro (T06), y SHALL devolver lo que encontró en cada una (DP-153). Si la actualización no responde, la acción SHALL terminar igual, a los 4 s del tope de cada consulta: una acción de una petición termina en 14 s como mucho (DP-152). Una acción de varias peticiones (DP-32) SHALL mandarlas en serie, seguir aunque una falle y actualizar una sola vez, al final. Las peticiones de una acción MUST NOT informar al Monitor de conexión (DP-116).

El registro de diagnóstico SHALL anotar, con el origen `accion`:

- cada petición de la acción enviada;
- cómo terminó;
- lo que encontró la actualización;
- la acción terminada.

MUST NOT anotar el cuerpo de la petición ni el de la respuesta, la URL, el JWT ni nada de lo que excluye PA-6.

Criterio heredado, copiado tal cual de [walking-skeleton.md](../../../../../docs/architecture/walking-skeleton.md#51-criterios-del-skeleton) (DP-08).

> **WS-c11 · Una acción que cambia datos y no responde no se repite** (RNF-6, 0007; M-2)
>
> - **Dado** que una mesa del restaurante 1 tiene saldo pendiente
> - **Cuando** una prueba de la app, sin pantalla, pide al cliente HTTP un cobro manual de $100 en esa mesa (T11), y Toxiproxy deja llegar la petición a la réplica y después:
>   - retiene la respuesta, o
>   - cierra la conexión sin devolver la respuesta
> - **Entonces** lo pagado de la mesa, consultado desde la máquina directo a la réplica, subió $100 una sola vez
> - **Y** el registro anota una sola petición enviada, y la acción terminada como "sin respuesta" a los 10 s (si se retuvo la respuesta) o como fallida (si se cerró la conexión)
> - **Y** antes de dar la acción por terminada, la app actualizó mesas y solicitudes
> - Se repite 10 veces con cada forma.

#### Scenario: WS-c11 · Un cobro manual de $100 que no responde o se corta llega una sola vez, 20 de 20 veces

- **GIVEN** MockWebServer como réplica (DP-04; walking skeleton, sección 4). T05 devuelve una mesa del restaurante 1 con saldo pendiente, y T06, una lista de solicitudes
- **AND** la app con la sesión iniciada en memoria, con su cliente HTTP, su Salón y su Cobros reales
- **WHEN** la prueba, sin pantalla, pide al cliente de las acciones un cobro manual de $100 en esa mesa: `POST /table-sessions/:id/add-payment` con `{"amount":100,"noTipAmount":100}` (T11), declarado en una interfaz de Retrofit de la prueba armada con el cliente de la app (DP-154)
- **AND** MockWebServer recibe la petición y después, según la forma:
  - **retiene la respuesta:** no devuelve nada;
  - **se desconecta:** cierra la conexión sin devolver la respuesta
- **THEN** MockWebServer recibió una sola petición de T11, con ese cuerpo
- **AND** la acción terminó como sin respuesta, no antes de los 10 s (si se retuvo la respuesta), o como fallida (si se cerró la conexión)
- **AND** el registro de diagnóstico anota una sola `accion enviada` y su resultado, `sin-respuesta` o `fallida`
- **AND** MockWebServer recibió una T05 y una T06 después de la petición de T11 y antes de que la acción terminara, y lo que devolvió la acción trae las mesas y las solicitudes que respondieron
- **AND** el registro no contiene el cuerpo de la petición, la URL, el JWT ni nada de PA-6
- **AND** se repite 10 veces con cada forma, en tiempo real y en paralelo, y pasa solo si las 20 cumplen: no se promedia ni se descarta ninguna
- La lógica y los bordes se prueban en la suite, con tiempo virtual: el tope de 10 s (9999 y 10000 ms), el de la actualización (3999 y 4000 ms), el total de 14 s, los segundos envíos de OkHttp (301, 302, 303, 307, 308 y 503 con `Retry-After: 0`) y que una consulta no cambia. Las 20 repeticiones corren en tiempo real, fuera de la CI (DP-122). La tabla y los registros quedan en `docs/evidencias/tk-07/`.
