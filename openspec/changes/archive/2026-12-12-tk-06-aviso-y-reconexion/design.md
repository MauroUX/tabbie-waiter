## Context

TK-05 dejó la consulta periódica de T05 cada 5 s en el Salón, T06 y T07 cada 15 s en Cobros, y una conexión de eventos que no se reabre (DP-111). `Sincronizacion` arranca todo con la sesión y lo corta al irse. El Cliente HTTP es uno solo, sin reintentos (DP-27), con 4 s de tope para las consultas (DP-26) y sin tope para el stream (DP-108). OkHttp admite 5 peticiones a la vez por host (DP-112).

WS-c5 pide el aviso entre los 5 y los 7 s del corte; WS-c6, que un corte de 3 s no lo muestre; WS-c7 y WS-c9, la recuperación en 5 s o menos. Se prueban con MockWebServer (DP-04), con las dos formas de corte de `walking-skeleton.md`, sección 4.

## Goals / Non-Goals

**Goals:**

- El aviso a tiempo con las dos formas de corte, sin falsos avisos por cortes cortos ni por consultas que fallan.
- La recuperación en 5 s o menos en el peor caso, sin esperar nada colgado y sin ninguna acción que cambia datos.
- La conexión de eventos que nunca queda muerta sin que la app lo sepa.

**Non-Goals:**

- El aviso con diseño (TK-09), Toxiproxy (WS-c8), la renovación del JWT y el 401 del stream (ampliación).

## Decisions

### D1 · El sondeo cada 1 s y el aviso a los 6,5 s de la última respuesta (DP-115, cambia DP-25)

Con T05 cada 5 s, WS-c5 no se puede cumplir. Si el sistema no responde, la última respuesta pudo llegar hasta 5 s antes del corte. Para que el aviso caiga entre los 5 y los 7 s del corte, el umbral X, contado desde la última respuesta R, tendría que cumplir X − 5 ≥ 5 y X ≤ 7: no hay X.

Con T05 cada 1 s, desde que empezó la anterior (la regla de `ConsultaPeriodica`), y δ lo que tarda una respuesta:

- **R** cae entre C − 1 − δ y C, con C la hora del corte.
- **El aviso** sale a R + 6,5 s: entre C + 5,5 − δ y C + 6,5. Cumple con δ < 0,5 s. Con MockWebServer, δ es de milisegundos.
- **WS-c6, "no responde", 3 s:** el primer sondeo sin respuesta sale en h, entre C − δ y C + 1, y vence a h + 4. El siguiente sale a h + 4, después de que volvió la comunicación (C + 3), y responde a h + 4 + δ. R fue h − 1 + δ, así que el aviso tocaría a h + 5,5 + δ: llega 1,5 s antes. Con "sin red", los sondeos fallan en el momento, y el primero después de C + 3 responde antes de C + 4.

El aviso lo marca un vigilante con su propio reloj, no el resultado de un sondeo: un sondeo colgado no lo atrasa. T06 y T07 siguen cada 15 s y siempre al reconectar. Costo: T05 sale 3600 veces por hora por tablet en vez de 720; el contrato no cambia.

**Alternativa descartada:** sondeos superpuestos, uno por segundo aunque el anterior esté colgado. Con el stream y T07, se llena el límite de 5 peticiones por host (DP-112), y una T05 en cola vence sus 4 s sin haber salido: un corte falso.

### D2 · Qué es un corte (DP-116, DP-117)

Un corte es no recibir respuesta del sondeo: falló la red o venció el tope de 4 s. Cualquier respuesta HTTP es comunicación, también un 401, un 500 o un cuerpo ilegible.

- Solo cuenta el sondeo (T05, sea periódica, de un evento o de "volver a cargar"). T06, T07 y el stream no le hablan al Monitor: un solo origen, con la cadencia sobre la que se hizo la cuenta de D1.
- Una consulta sin sesión o cancelada (un evento corta la periódica, DP-110) no cuenta para ningún lado.
- **Una consulta que falla no muestra el aviso,** aunque el alcance del ticket diga "cuando falla una consulta". Con D1, un corte de 3 s haría fallar dos o tres sondeos, y WS-c6 prohíbe el aviso. Mandan los criterios.

### D3 · La recuperación (DP-118)

La primera respuesta del sondeo con el aviso a la vista lo quita y avisa la vuelta. En ese momento:

- **Salón:** esa misma T05 es la actualización de mesas al reconectar. No sale otra.
- **Cobros:** corta la T06 y la ronda de T07 en curso, aunque estén colgadas, y las saca en el momento, con origen `reconexion`. El reloj de 15 s arranca desde ahí. Si la ronda de T07 todavía no había empezado (la sesión arrancó sin comunicación), la primera sale con origen `reconexion`.
- **Eventos:** reabre la conexión en el momento, sin esperar la espera creciente.

**El peor caso de WS-c7, "no responde",** con E la hora en que vuelve la comunicación y N las mesas activas:

| Cuándo | Qué pasa |
|---|---|
| h, entre E − 4 y E | Sale un sondeo que nunca se contesta (lo retenido no se contesta, D8). |
| h + 4, como mucho E + 4,0 | Vence su tope. Como ya pasó 1 s desde que empezó, el siguiente sale en el momento. |
| E + 4,0 + δ | Responde. Se anotan las mesas (origen `reconexion`) y el aviso quitado. |
| E + 4,0 + δ, en paralelo | Cobros saca T06 (δ) y la ronda de T07, de a una mesa (N·δ). Eventos reabre la conexión (δ). |
| E + 4,0 + (N + 1)·δ | Todo anotado. |

Con las seis mesas que pide la DoD de TK-09, cumple si δ ≤ 140 ms por petición. Con "sin red" y en WS-c9, los sondeos fallan en el momento, así que el siguiente sale a E + 1 como mucho, y todo está anotado a E + 1 + (N + 1)·δ.

Las peticiones a la vez, en el peor momento: T05, T06, T07 y el stream, cuatro de las cinco por host. Cancelar una corrutina cancela su llamada de OkHttp y libera el lugar.

### D4 · La conexión de eventos (DP-119, ajusta DP-111)

`Eventos.escuchar(sesion)` sigue siendo una sola conexión, que termina al cerrarse, y se suma `Eventos.mantenerAbierta(sesion)`, que la reabre:

- **Al mostrarse el aviso,** la cierra aunque no haya dado error (`motivo=corte-detectado`) y no la reabre mientras dure. Así se despeja el riesgo del stream caído sin heartbeat.
- **Al volver la comunicación,** la reabre en el momento. "Volver" es la primera respuesta del sondeo después de uno sin respuesta, con aviso o sin él: así, después de un corte corto "sin red", el stream no espera su turno de la espera creciente.
- **Si se cae sola con comunicación** (el servidor la cierra, o falla la red sin que el sondeo lo note), la reabre con espera creciente: 500 ms, 1000, 2000 y 4000 ms de tope. La espera vuelve a 500 ms cuando una apertura responde 200.
- **Con un 401,** termina y no la reabre hasta que cambie la sesión: la renovación es de la ampliación. Cualquier otro código cuenta como caída.
- **Una apertura que no responde en 4 s** (el tope de las consultas, DP-26) se cierra con `motivo=sin-respuesta` y cuenta como caída. Si no, una apertura colgada sería un stream muerto sin error.

La primera apertura de la sesión se anota con `origen=sesion`, como hoy; cada reapertura, con `origen=reconexion`.

### D5 · El registro de diagnóstico (DP-120)

- `aviso de sin conexion mostrado origen=monitor` y `aviso de sin conexion quitado origen=monitor`, una vez por aparición y por desaparición.
- `conexion de eventos cerrada origen=eventos motivo=corte-detectado`, y `motivo=sin-respuesta` para la apertura sin respuesta.
- `conexion de eventos en espera origen=eventos espera=<ms>ms`, antes de cada reapertura con espera.
- `conexion de eventos abierta origen=reconexion respuesta=200 vence=<exp>` en cada reapertura.
- Un origen nuevo, `reconexion` (`Origen.RECONEXION`). Con ese origen, `mesas actualizadas`, `solicitudes actualizadas` y `cobros actualizados` (uno por mesa) se anotan siempre, aunque no haya cambios. Sin mesas activas, `cobros actualizados origen=reconexion cantidad=0`. Los `pedido confirmado`, `solicitud agregada` y `solicitud quitada` que traiga la actualización también llevan `origen=reconexion`.
- Nada de lo que excluye PA-6.

### D6 · La pantalla del Salón (DP-121, cierra lo provisorio de DP-111)

Se va `EstadoSalon.SinConexion`. Una T05 sin respuesta y sin datos deja el Salón en `Cargando`; con datos, los conserva. El aviso es el `AvisoSinConexion` de `comun/ui/componentes/`, arriba de la pantalla, sobre cualquier estado, cuando el Monitor está sin conexión. `RepositorioDeSalon` expone el estado del Monitor (`conexion`), y el ViewModel lo lee. "Volver a cargar" queda solo para `Error`. `ResultadoMesas.SinConexion` sigue: es lo que devolvió una consulta, no un estado de la pantalla.

### D7 · El Monitor y la sesión (DP-123)

`Sincronizacion` arranca el vigilante del Monitor con la sesión, junto con las consultas y la conexión de eventos, y lo reinicia, sin anotar, cuando la sesión cambia o se va. La cuenta empieza al arrancar: si la primera T05 no responde en 6,5 s, aparece el aviso. Sobre "cargando", eso es lo que ve el mozo que inicia sesión sin comunicación.

### D8 · Las pruebas (DP-122)

- **Las dos formas de corte en MockWebServer:**
  - **sin red:** el servidor se cierra (rechaza las conexiones nuevas y cierra las abiertas) y se vuelve a levantar en el mismo puerto. Es también el reinicio de WS-c9;
  - **no responde:** el servidor acepta y lee cada petición, y no contesta nunca (`SocketEffect.Stall`); el stream abierto deja de mandar. Lo retenido no se contesta ni al volver: es el peor caso de D3.
- **En la suite (la CI):** la lógica y los bordes con el tiempo virtual de `runTest` (el Monitor, el Salón, la consulta periódica, Cobros, la sincronización); la conexión de eventos con MockWebServer y esperas inyectadas; y dos pruebas cortas de punta a punta con MockWebServer, una por forma de corte, con el umbral del Monitor acortado, que comprueban la recuperación entera, que todas las peticiones de la recuperación son GET y que el registro no lleva nada de PA-6.
- **Las repeticiones en tiempo real,** con los 6,5 s y el 1 s reales, en `com.tabbie.waiter.tiemporeal`, que `testLocalDebugUnitTest` excluye salvo con `-PtiempoReal`, y que la CI no corre:
  - las repeticiones de un criterio corren en paralelo, cada una con su MockWebServer, su cliente y su app, en su propio hilo;
  - el corte cae en distintos momentos entre dos sondeos: 0, 200, 400, 600 y 800 ms después de una respuesta de T05 (en WS-c9, 0, 333 y 667 ms);
  - cada repetición deja su registro, y la clase arma la tabla; se copian a `docs/evidencias/tk-06/`;
  - una repetición que no cumple hace fallar la tanda: no se descarta ni se mueve el umbral.

### D9 · `Salon.kt` partido

En un commit aparte y sin cambiar nada: `ModelosDeSalon.kt` (pedidos, mesas, `ResultadoMesas`, `EstadoSalon`), `RepositorioDeSalon.kt`, `SalonViewModel.kt` y `PantallaSalon.kt`.

## Risks / Trade-offs

- **[Windows rechaza tarde una conexión a un puerto cerrado, ~1 s]** → con "sin red" en la máquina local, un sondeo puede tardar en fallar. La cuenta de D1 y D3 lo absorbe (en WS-c6, el sondeo que sale después de C + 3 sigue respondiendo antes de R + 6,5), y las repeticiones lo miden en esta máquina.
- **[Las repeticiones en paralelo compiten por la CPU]** → δ crece. Los márgenes son de 0,5 s (WS-c5) y de 1 − 7·δ (WS-c7); si una no cumple, se para y se muestran los números.
- **[Volver a levantar MockWebServer en el mismo puerto puede fallar si otro proceso lo toma]** → la prueba lo dice y falla en alto; no pasa por una repetición cumplida.
- **[T05 cada 1 s multiplica por 5 su carga]** → aceptado: es el único endpoint del sondeo (0006), y el contrato no cambia.
- **[La espera vuelve a 500 ms con cada apertura 200]** → un servidor que abre y cierra en seguida recibe una apertura cada 0,5 s. Aceptado en el skeleton; WS-c10 y la ampliación revisan la renovación.

## Open Questions

Ninguna: cada pregunta del plan trae su propuesta, y lo que decida el humano se vuelca acá.
