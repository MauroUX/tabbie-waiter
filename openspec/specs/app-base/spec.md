# app-base Specification

## Purpose

La base de la app del mozo: arranca contra la réplica en una de sus tres variantes, inicia sesión con la cuenta de prueba del mozo (Firebase y canje en T01), mantiene al día las mesas activas (T05), las solicitudes de cobro (T06) y los cobros (T07) de su restaurante con los eventos y la consulta periódica, con un solo cliente HTTP sin reintentos, habla solo por HTTPS fuera de la réplica local y anota cada cambio de su estado en un registro de diagnóstico sin datos sensibles.

## Requirements

### Requirement: SEG-c7 · Solo HTTPS fuera de la réplica local

Las variantes de demo y Tabbie SHALL hablar con el backend solo por HTTPS: el sistema MUST bloquear el tráfico sin cifrar hacia cualquier host. La variante de réplica local SHALL permitir HTTP sin cifrar solo hacia la máquina de desarrollo, y MUST bloquearlo hacia cualquier otro host. Un intento bloqueado SHALL terminar, para el mozo, en el estado de que no hay conexión, sin reintentos (PA-7, DP-27).

Criterio heredado, copiado tal cual de [seguridad.md](../../../../../docs/architecture/seguridad.md#43-criterios-nuevos) (DP-08).

> **SEG-c7 · Solo HTTPS fuera de la réplica local** (0003; PA-7, RA-6)
>
> - **Dado** una compilación de la variante de demo con una URL base `http://` que apunta a la réplica local
> - **Cuando** el mozo intenta iniciar sesión con una cuenta de prueba
> - **Entonces** la app no llega a la réplica: el sistema bloquea el tráfico sin cifrar, y la app muestra que no hay conexión
> - **Y** con la variante de réplica local, una URL base `http://` que apunta a un host que no es la máquina de desarrollo también se bloquea

#### Scenario: SEG-c7 · La variante de demo con una URL `http://` no llega a la réplica, y la local bloquea HTTP hacia otro host

- **GIVEN** una compilación de la variante de demo con la URL base `http://10.0.2.2:<puerto de la réplica>/`, que apunta a la réplica local, instalada en el emulador
- **WHEN** el mozo intenta iniciar sesión con la cuenta de prueba del primer mozo del restaurante 1
- **THEN** la app no llega a la réplica: el canje de T01 falla antes de abrir la conexión, porque el sistema bloquea el tráfico sin cifrar hacia ese host
- **AND** la app muestra que no hay conexión, y el mozo sigue en el inicio de sesión: el campo del email está a la vista y la navegación principal ("Órdenes") no aparece (desde TK-09, DP-144)
- **AND** el registro de diagnóstico anota el inicio de sesión fallido por el tráfico sin cifrar bloqueado
- **AND**, con una compilación de la variante de réplica local, una petición del cliente HTTP de la app a una URL `http://` de un host que no es la máquina de desarrollo se bloquea antes de abrir la conexión, mientras que la misma petición hacia la máquina de desarrollo no se bloquea
- Se prueba en el dispositivo (emulador). La parte de la demo necesita la configuración local de Firebase y la cuenta de prueba, así que no corre en la CI (DP-43); su evidencia va en el PR.

### Requirement: WS-c1 · La app arranca contra la réplica

La app SHALL iniciar sesión con email y contraseña en Firebase (T19) y canjear el ID token por el JWT de la réplica en T01, sin `Authorization` en el canje. SHALL guardar en memoria el JWT, su vencimiento, el `restaurantId` y el rol, y SHALL usar ese `restaurantId` en las consultas, con `Authorization: Bearer <JWT>` (PA-2). Con la sesión iniciada, SHALL abrir una sola conexión a `/sse/waiters`, con el JWT en el encabezado `Authorization` y nunca en la URL (0008), y SHALL consultar las mesas (T05), las solicitudes de cobro (T06) y los cobros de cada mesa activa (T07): T05 cada 1 s, que es también el sondeo del Monitor de conexión, y T06 y T07 cada 15 s (DP-25, DP-115). SHALL mostrar las mesas activas que devuelve T05, desde TK-09 en la grilla de tarjetas de "Órdenes", que reemplaza la lista sin diseño del skeleton (DoD de TK-09, DP-144), sin pasar a la pantalla los emails ni las credenciales de cobro que trae la respuesta (O4). El registro de diagnóstico SHALL anotar la sesión iniciada, la conexión de eventos abierta, con la respuesta de la réplica y el vencimiento del JWT, y la primera consulta de mesas, de solicitudes y de cobros, con la hora, qué cambió y de dónde vino, y MUST NOT anotar nada de lo que excluye PA-6.

Criterio heredado, copiado tal cual de [walking-skeleton.md](../../../../../docs/architecture/walking-skeleton.md#51-criterios-del-skeleton) (DP-08).

> **WS-c1 · La app arranca contra la réplica** (0002, 0004, 0006; HU-01 y HU-02, lo mínimo)
>
> - **Dado** que la réplica corre con sus datos iniciales, y el restaurante 1 tiene dos mesas ocupadas
> - **Cuando** la app arranca e inicia sesión con la cuenta de prueba del primer mozo del restaurante 1
> - **Entonces** la app muestra en su lista sin diseño las dos mesas que devuelve la réplica para el restaurante 1
> - **Y** el registro anota la conexión de eventos abierta y la primera consulta de mesas, solicitudes y cobros

#### Scenario: WS-c1 · El primer mozo del restaurante 1 inicia sesión y ve las dos mesas que ocupó ESC-1

- **GIVEN** que la réplica corre con sus datos iniciales y con Firebase activado (perfil `local.env`), recién cargada, y el simulador ocupó las mesas 1 y 2 del restaurante 1 con ESC-1
- **AND** una compilación de la variante de réplica local instalada en el emulador
- **WHEN** la app arranca e inicia sesión con la cuenta de prueba del primer mozo del restaurante 1
- **THEN** la app muestra en la grilla de "Órdenes" exactamente las tarjetas de las dos mesas que devuelve la réplica para el restaurante 1, la 1 y la 2 (`mesa-1` y `mesa-2`, y ninguna de la 3 a la 8). La "lista sin diseño" del criterio es la del skeleton, que TK-09 reemplaza por esa grilla (DP-144)
- **AND** el registro de diagnóstico anota la sesión iniciada y la primera consulta de mesas, con la hora, el origen (la consulta) y la cantidad de mesas (2)
- **AND** el registro de diagnóstico anota una sola conexión de eventos abierta, con la respuesta 200 de `GET /sse/waiters` y el vencimiento del JWT con que se abrió
- **AND** el registro de diagnóstico anota la primera consulta de solicitudes (0) y la primera de cobros, de las dos mesas (0 cada una), con el origen (la consulta)
- **AND** el Logcat del proceso de la app no contiene la contraseña ni el texto `token=`
- **AND** el email del mozo no aparece en el registro de diagnóstico ni en lo que escribe la app en Logcat. Las líneas del SDK de Firebase (etiquetas que empiezan por `Firebase`) quedan fuera de esta comprobación: el SDK escribe el email al iniciar sesión y la app no lo controla (DP-96)
- Se prueba en el dispositivo (emulador), contra la réplica local. Necesita Firebase, así que no corre en la CI (DP-43); su evidencia, con la captura a 1280×800, va en el PR.

### Requirement: WS-c2 · Un pedido confirmado llega por evento

Ante `order-confirmed-notification` (T16), la app SHALL consultar las mesas (T05) en el momento, sin esperar a la consulta periódica, y SHALL tener el pedido confirmado en su estado en 2 s o menos desde que el comensal lo confirmó (RNF-1). El evento se lee en dos pasos, `data` y después `data.body` (DP-78). Si no se puede leer, la conexión MUST seguir abierta y la app SHALL consultar las mesas igual (RF-12). Una consulta que salió antes del evento MUST NOT pisar lo que trajo la que salió después. El registro de diagnóstico SHALL anotar cada pedido confirmado que entra al estado, con su ID, su mesa y su origen (un evento o la consulta periódica).

Criterio heredado, copiado tal cual de [walking-skeleton.md](../../../docs/architecture/walking-skeleton.md#51-criterios-del-skeleton) (DP-08).

> **WS-c2 · Un pedido confirmado llega por evento** (RNF-1, 0006)
>
> - **Dado** que la app inició sesión y hay comunicación
> - **Cuando** el simulador confirma un pedido en una mesa del restaurante 1 (ESC-2)
> - **Entonces** el pedido está en el estado de la app en 2 s o menos desde que el simulador mandó la confirmación
> - **Y** el registro indica que llegó por un evento, no por la consulta periódica
> - Se repite 20 veces.

#### Scenario: WS-c2 · El pedido que confirma ESC-2 llega por evento en 2 s o menos, 20 de 20 veces

- **GIVEN** la app de la variante de réplica local abierta en el emulador, con la sesión del primer mozo del restaurante 1 y la conexión de eventos abierta
- **WHEN** el simulador corre ESC-2 en una mesa ocupada del restaurante 1 (`esc-2 --mesa 1`), que manda `PUT /orders/:id/confirm`
- **THEN** el registro de diagnóstico anota ese pedido, por su ID, en el estado de la app, y entre la hora en que el simulador mandó la confirmación (registro del turno) y esa anotación pasaron 2 s o menos, ya considerada la diferencia entre los relojes
- **AND** la anotación dice que llegó por un evento
- **AND** se repite 20 veces, separadas en el tiempo, y pasa solo si las 20 cumplen: no se promedia ni se descarta ninguna
- Se prueba en el dispositivo (emulador), contra la réplica local y con el simulador; no corre en la CI (DP-43). La tabla de cada repetición y los registros quedan en `docs/evidencias/tk-05/`.

### Requirement: WS-c3 · Una solicitud de cobro presencial llega por evento

Ante `in-person-payment-request` (T17), la app SHALL agregar la solicitud a su estado sin esperar a la consulta periódica, en 2 s o menos desde que el comensal la pidió (RNF-1), y ante `in-person-payment-request-deleted` SHALL quitarla (RF-22). Si uno de los dos no se puede leer, la conexión MUST seguir abierta, la app MUST NOT mostrar nada de ese evento y SHALL volver a consultar las solicitudes (DP-29). Una consulta que salió antes del evento MUST NOT deshacer lo que cambió el evento. El registro de diagnóstico SHALL anotar cada solicitud que entra al estado o sale de él, con su ID, su mesa y su origen, y MUST NOT anotar el nombre del comensal, tampoco con un evento que no se puede leer (PA-6, DP-84).

En TK-06 la réplica todavía no emitía `in-person-payment-request-deleted`, así que ese cambio probó el evento solo con MockWebServer. Desde TK-13, la réplica lo emite con T13 (DP-160).

Criterio heredado, copiado tal cual de [walking-skeleton.md](../../../docs/architecture/walking-skeleton.md#51-criterios-del-skeleton) (DP-08).

> **WS-c3 · Una solicitud de cobro presencial llega por evento** (RNF-1, 0006)
>
> - **Dado** que la app inició sesión y hay comunicación
> - **Cuando** el simulador pide un cobro presencial en una mesa del restaurante 1 (ESC-5)
> - **Entonces** la solicitud está en el estado de la app en 2 s o menos desde que el simulador la pidió
> - **Y** el registro indica que llegó por un evento
> - Se repite 20 veces.

#### Scenario: WS-c3 · La solicitud que pide ESC-5 llega por evento en 2 s o menos, 20 de 20 veces

- **GIVEN** la app de la variante de réplica local abierta en el emulador, con la sesión del primer mozo del restaurante 1 y la conexión de eventos abierta
- **WHEN** el simulador corre ESC-5 en una mesa ocupada del restaurante 1 (`esc-5 --mesa 1 --monto <n>`), que manda `POST /payments/in-person-request`
- **THEN** el registro de diagnóstico anota esa solicitud, por su ID, en el estado de la app, y entre la hora en que el simulador la pidió (registro del turno) y esa anotación pasaron 2 s o menos, ya considerada la diferencia entre los relojes
- **AND** la anotación dice que llegó por un evento
- **AND** se repite 20 veces, separadas en el tiempo, y pasa solo si las 20 cumplen: no se promedia ni se descarta ninguna
- Se prueba en el dispositivo (emulador), contra la réplica local y con el simulador; no corre en la CI (DP-43). La tabla de cada repetición y los registros quedan en `docs/evidencias/tk-05/`.

### Requirement: WS-c5 · Aviso de que no hay conexión

El Monitor de conexión SHALL tomar como sondeo la consulta de las mesas (T05), cada 1 s (DP-115). Un corte es no recibir respuesta del sondeo: falló la red o venció el tope de 4 s (DP-26). Cualquier respuesta HTTP, también un 401 o un 500, MUST contar como comunicación (DP-116). El Monitor SHALL mostrar el aviso de que no hay conexión a los 6,5 s de la última respuesta del sondeo, o del arranque de la sesión si todavía no hubo ninguna, aunque haya un sondeo colgado. Al mostrarlo, SHALL cerrar la conexión de eventos, aunque no haya dado error, y MUST NOT reabrirla mientras el aviso esté a la vista (DP-119). El registro de diagnóstico SHALL anotar la aparición del aviso, una vez, y el cierre de la conexión de eventos por el corte.

Criterio heredado, copiado tal cual de [walking-skeleton.md](../../../docs/architecture/walking-skeleton.md#51-criterios-del-skeleton) (DP-08).

> **WS-c5 · Aviso de que no hay conexión** (RNF-4, 0006)
>
> - **Dado** que la app inició sesión y hay comunicación
> - **Cuando** Toxiproxy corta la comunicación, de cualquiera de las dos formas (sección 4)
> - **Entonces** el aviso de que no hay conexión aparece no antes de los 5 s ni después de los 7 s desde el corte
> - Se repite 5 veces con cada forma de corte.

#### Scenario: WS-c5 · Con cualquiera de las dos formas de corte, el aviso aparece entre los 5 y los 7 s, 10 de 10 veces

- **GIVEN** la app con la sesión iniciada contra MockWebServer, que hace de réplica: la sincronización, el Monitor, el Salón, Cobros y la conexión de eventos reales, con el cliente HTTP de la app, T05 respondiendo y la conexión de eventos abierta
- **WHEN** la prueba corta la comunicación en MockWebServer, de una de las dos formas (DP-122):
  - **sin red:** MockWebServer se cierra, así rechaza las conexiones nuevas y cierra las abiertas;
  - **el sistema no responde:** MockWebServer acepta las conexiones y lee las peticiones, pero no devuelve datos, y el stream abierto deja de mandar
- **AND** el corte cae a 0, 200, 400, 600 u 800 ms de la última respuesta de T05, uno distinto en cada repetición
- **THEN** el registro de diagnóstico anota `aviso de sin conexion mostrado` no antes de los 5 s ni después de los 7 s desde la hora en que la prueba cortó
- **AND** lo anota una sola vez mientras dura el corte
- **AND** el registro anota la conexión de eventos cerrada con `motivo=corte-detectado`, si seguía abierta
- **AND** se repite 5 veces con cada forma de corte, en paralelo, cada repetición con su MockWebServer, y pasa solo si las 10 cumplen: no se promedia ni se descarta ninguna
- La lógica y los bordes (el aviso a los 6500 ms y no a los 6499; la cuenta que se reinicia con una respuesta; un sondeo sin respuesta que no lo muestra) se prueban en la suite, con tiempo virtual. Las 10 repeticiones corren en tiempo real, fuera de la CI (DP-122); la tabla y los registros quedan en `docs/evidencias/tk-06/`.

### Requirement: WS-c6 · Un corte corto no muestra el aviso

Una consulta que falla, por la red o por el tope de 4 s, MUST NOT mostrar el aviso por sí misma: solo lo muestra el Monitor, a los 6,5 s sin respuesta del sondeo (DP-117). La primera respuesta del sondeo después de uno sin respuesta SHALL reiniciar esa cuenta y, si la conexión de eventos está cerrada esperando para reabrirse, SHALL reabrirla en el momento (DP-119).

Criterio heredado, copiado tal cual de [walking-skeleton.md](../../../docs/architecture/walking-skeleton.md#51-criterios-del-skeleton) (DP-08).

> **WS-c6 · Un corte corto no muestra el aviso** (RNF-4)
>
> - **Dado** que la app inició sesión y hay comunicación
> - **Cuando** Toxiproxy corta la comunicación durante 3 s, de cualquiera de las dos formas, y la restablece
> - **Entonces** el aviso de que no hay conexión no aparece
> - Se repite 5 veces con cada forma de corte.

#### Scenario: WS-c6 · Un corte de 3 s, de cualquiera de las dos formas, no muestra el aviso, 10 de 10 veces

- **GIVEN** la app con la sesión iniciada contra MockWebServer, como en WS-c5, con T05 respondiendo y la conexión de eventos abierta
- **WHEN** la prueba corta la comunicación en MockWebServer durante 3 s, de una de las dos formas de WS-c5, y la restablece (con "sin red", MockWebServer vuelve a levantarse en el mismo puerto)
- **AND** el corte cae a 0, 200, 400, 600 u 800 ms de la última respuesta de T05, uno distinto en cada repetición
- **THEN** el registro de diagnóstico no anota `aviso de sin conexion mostrado` desde el corte hasta 10 s después de restablecida la comunicación
- **AND** el registro anota al menos una `consulta de mesas fallida` durante el corte (control positivo: el corte existió)
- **AND** después del corte, el registro anota la conexión de eventos abierta, si se había cerrado
- **AND** se repite 5 veces con cada forma de corte, en paralelo, y pasa solo si las 10 cumplen
- Los bordes (una respuesta a los 6499 ms de la anterior, que reinicia la cuenta; un 401, un 500 y un cuerpo ilegible, que cuentan como respuesta) se prueban en la suite, con tiempo virtual. Las 10 repeticiones corren en tiempo real, fuera de la CI; la tabla y los registros quedan en `docs/evidencias/tk-06/`.

### Requirement: WS-c7 · Recuperación después de un corte

Con el aviso a la vista, la primera respuesta del sondeo SHALL quitarlo y, sin que nadie toque la app, en 5 s o menos desde que volvió la comunicación: el Salón SHALL tomar esa T05 como la actualización de mesas al reconectar; Cobros SHALL cortar la T06 y la ronda de T07 que estén en curso, aunque estén colgadas, y sacarlas en el momento; y la conexión de eventos SHALL reabrirse en el momento (DP-118). Nada MUST esperar a una consulta colgada ni al próximo turno de 15 s. La recuperación MUST hacer solo consultas: ninguna acción que cambia datos (RNF-6). El registro de diagnóstico SHALL anotar mesas, solicitudes y cobros con el origen `reconexion`, siempre, aunque no hayan cambiado, la conexión de eventos abierta con `origen=reconexion` y el aviso quitado (DP-120).

Criterio heredado, copiado tal cual de [walking-skeleton.md](../../../docs/architecture/walking-skeleton.md#51-criterios-del-skeleton) (DP-08).

> **WS-c7 · Recuperación después de un corte** (RNF-4, 0006)
>
> - **Dado** que la app muestra el aviso de que no hay conexión, después de un corte de 20 s de cualquiera de las dos formas
> - **Cuando** Toxiproxy restablece la comunicación
> - **Entonces** en 5 s o menos desde que se restableció, el registro anota mesas, solicitudes y cobros actualizados, la conexión de eventos abierta y el aviso quitado
> - **Y** nadie tocó la app
> - Se repite 5 veces con cada forma de corte.

#### Scenario: WS-c7 · Después de un corte de 20 s, la app se recupera sola en 5 s o menos, 10 de 10 veces

- **GIVEN** la app con la sesión iniciada contra MockWebServer, como en WS-c5, con dos mesas activas
- **AND** la prueba cortó la comunicación durante 20 s, de una de las dos formas de WS-c5, y el registro anotó `aviso de sin conexion mostrado`
- **AND** el corte cayó a 0, 200, 400, 600 u 800 ms de la última respuesta de T05, uno distinto en cada repetición
- **WHEN** la prueba restablece la comunicación (con "sin red", MockWebServer vuelve a levantarse en el mismo puerto; con "no responde", lo retenido no se contesta nunca)
- **THEN** en 5 s o menos desde que se restableció, el registro anota `mesas actualizadas origen=reconexion`, `solicitudes actualizadas origen=reconexion`, `cobros actualizados origen=reconexion` de las dos mesas, `conexion de eventos abierta origen=reconexion respuesta=200` y `aviso de sin conexion quitado`
- **AND** ningún método de la app fue llamado por la prueba entre el corte y la recuperación
- **AND** todas las peticiones que recibió MockWebServer desde el corte son GET
- **AND** se repite 5 veces con cada forma de corte, en paralelo, y pasa solo si las 10 cumplen
- La lógica (cortar lo colgado, anotar siempre con `reconexion`, la ronda de T07 con cero mesas, los 15 s desde la reconexión) se prueba en la suite, con tiempo virtual, y la recuperación entera con las dos formas, en una prueba corta con MockWebServer y el umbral del Monitor acortado. Las 10 repeticiones corren en tiempo real, fuera de la CI; la tabla y los registros quedan en `docs/evidencias/tk-06/`.

### Requirement: WS-c9 · La app se reconecta sola después de un reinicio de la réplica

Si la conexión de eventos se cae sola mientras hay comunicación, SHALL reabrirse con espera creciente, de 500 ms, 1000, 2000 y 4000 ms de tope, que vuelve a 500 ms cuando una apertura responde 200; y en cuanto vuelve la comunicación, SHALL reabrirse en el momento, sin esperar su turno (DP-119). Una apertura que no responde en 4 s SHALL contar como caída. Con un 401, la conexión MUST NOT reabrirse hasta que cambie la sesión. El registro de diagnóstico SHALL anotar cada espera y cada reapertura.

Criterio heredado, copiado tal cual de [walking-skeleton.md](../../../docs/architecture/walking-skeleton.md#51-criterios-del-skeleton) (DP-08).

> **WS-c9 · La app se reconecta sola después de un reinicio de la réplica** (RNF-1, RNF-4, 0006; contexto, sección 5)
>
> - **Dado** que la app inició sesión y tiene la conexión de eventos abierta
> - **Cuando** la réplica se detiene, queda detenida 60 s y vuelve a arrancar
> - **Entonces** la app muestra el aviso de que no hay conexión mientras la réplica está detenida
> - **Y** en 5 s o menos desde que la réplica terminó de arrancar, el registro anota mesas, solicitudes y cobros actualizados, la conexión de eventos abierta y el aviso quitado
> - **Y** un pedido que el simulador confirma después llega por evento en 2 s o menos
> - Se repite 3 veces.

#### Scenario: WS-c9 · MockWebServer detenido 60 s y vuelto a levantar en el mismo puerto: la app se reconecta sola, 3 de 3 veces

- **GIVEN** la app con la sesión iniciada contra MockWebServer, como en WS-c5, con la conexión de eventos abierta y dos mesas activas
- **WHEN** la prueba cierra MockWebServer, lo deja cerrado 60 s y lo vuelve a levantar en el mismo puerto
- **AND** el cierre cae a 0, 333 o 667 ms de la última respuesta de T05, uno distinto en cada repetición
- **THEN** el registro anota `aviso de sin conexion mostrado` mientras MockWebServer está cerrado
- **AND** en 5 s o menos desde que MockWebServer volvió a aceptar conexiones, el registro anota `mesas actualizadas origen=reconexion`, `solicitudes actualizadas origen=reconexion`, `cobros actualizados origen=reconexion` de las dos mesas, `conexion de eventos abierta origen=reconexion respuesta=200` y `aviso de sin conexion quitado`
- **AND** un pedido que MockWebServer agrega a T05 y emite por la conexión reabierta, después de la recuperación, está en el estado de la app, anotado con origen evento, en 2 s o menos desde que se emitió
- **AND** se repite 3 veces, en paralelo, y pasa solo si las 3 cumplen
- La espera creciente y su tope (500, 1000, 2000, 4000 y 4000 ms), la vuelta a 500 ms después de una apertura 200, la reapertura en el momento con la vuelta de la comunicación, el 401 que no reabre y la apertura sin respuesta se prueban en la suite, con MockWebServer y las esperas inyectadas. Las 3 repeticiones corren en tiempo real, fuera de la CI; la tabla y los registros quedan en `docs/evidencias/tk-06/`.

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
