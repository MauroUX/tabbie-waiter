# sesion Specification

## Purpose

El acceso del mozo a la app: el inicio de sesión con email y contraseña, el rechazo de quien no es mozo sin dejar rastros, y la sesión guardada, cifrada, que sobrevive a un reinicio, siempre en el único restaurante de la sesión.

## Requirements

### Requirement: HU-01.c1 · Entrar con email y contraseña

La app SHALL mostrar el inicio de sesión de I-01 a I-06 (guía, secciones 4.1, 4.4, 6.3 y 7.1; DS-18, DS-28): "Inicia sesión", "Usa tu cuenta de mozo.", los campos "Email" y "Contraseña", con los `testTag` `campo-email` y `campo-contrasena` en el campo donde se escribe, y "Entrar" (`boton-entrar`). "Entrar" SHALL estar deshabilitado, con "Escribe tu email y tu contraseña para entrar." debajo, mientras el email esté en blanco o la contraseña vacía (DP-183). Al tocarlo, la app SHALL iniciar sesión en Firebase (T19) y canjear el ID token por el JWT (T01); mientras tanto, "Entrar" SHALL decir "Entrando…" y no poder tocarse, y los campos SHALL estar deshabilitados (I-03, RNF-6). Con el rol `waiter`, la app SHALL guardar la sesión cifrada (DP-176) y mostrar "Órdenes". Ningún paso del inicio de sesión MUST repetirse solo (0007).

Criterio heredado, copiado tal cual de [HU-01](../../../../../docs/backlog/historias/HU-01-iniciar-sesion.md#criterios-de-aceptación) (DP-08).

> **HU-01.c1 · Entrar con email y contraseña**
>
> - **Dado** que el mozo tiene una cuenta de mozo con email y contraseña
> - **Cuando** entra con su email y su contraseña
> - **Entonces** la app muestra la sección "Órdenes" con las mesas de su restaurante

#### Scenario: HU-01.c1 · El primer mozo del restaurante 1 entra por la pantalla y ve "Órdenes" con sus mesas

- **GIVEN** que el mozo tiene una cuenta de mozo con email y contraseña (la del primer mozo del restaurante 1), sin sesión guardada, con la mesa 1 del restaurante 1 ocupada
- **WHEN** entra con su email y su contraseña en `campo-email` y `campo-contrasena` y toca "Entrar"
- **THEN** la app muestra la sección "Órdenes" (`navegacion-principal`, con "Órdenes" activa) con la mesa 1 (`mesa-1`)
- **AND** el registro anota `sesion iniciada` con el rol `waiter` y el restaurante 1, y el archivo de la sesión existe y no tiene el JWT, el `restaurantId` ni el rol en texto claro (DoD de TK-11, PA-3)
- Se prueba en la suite (el ViewModel, Sesión con MockWebServer y un Firebase falso, el almacén con un `Cifrador` falso y la pantalla con cada estado puesto directo) y en el dispositivo, contra la réplica.

### Requirement: HU-01.c2 · Rechazo de quien no es mozo

Si el rol que devuelve T01 no es exactamente `waiter`, Sesión SHALL cerrar la sesión de Firebase, descartar el JWT y terminar en "no es mozo" sin guardar nada: ni en memoria, ni en DataStore (PA-1, 0004). El estado de la sesión MUST NOT pasar por "con sesión" en ningún momento. La pantalla SHALL mostrar el aviso "Esta cuenta no tiene acceso. La app es solo para mozos." con los campos vacíos y "Entrar" deshabilitado con su porqué (I-06).

Criterio heredado, copiado tal cual de [HU-01](../../../../../docs/backlog/historias/HU-01-iniciar-sesion.md#criterios-de-aceptación) (DP-08).

> **HU-01.c2 · Rechazo de quien no es mozo**
>
> - **Dado** que una persona tiene una cuenta que no es de mozo
> - **Cuando** entra con su email y su contraseña
> - **Entonces** la app le muestra un mensaje que explica que no tiene acceso
> - **Y** vuelve al inicio de sesión con la sesión cerrada
> - **Y** en ningún momento muestra una pantalla de la operación

#### Scenario: HU-01.c2 · La cuenta que no es de mozo ve el mensaje de RF-2 y nunca la operación

- **GIVEN** que una persona tiene una cuenta que no es de mozo (la de rol `user` del restaurante 1, de TK-02), sin sesión guardada
- **WHEN** entra con su email y su contraseña
- **THEN** la app le muestra "Esta cuenta no tiene acceso. La app es solo para mozos."
- **AND** vuelve al inicio de sesión con la sesión cerrada: los campos vacíos, Firebase sin usuario, ninguna sesión en memoria ni en DataStore, y el registro anota `sesion rechazada` con `motivo=no-es-mozo`
- **AND** en ningún momento muestra una pantalla de la operación: el estado de la sesión no pasa por "con sesión", `navegacion-principal` no aparece mientras dura el intento, y "Atrás" cierra la app sin mostrarla
- Se prueba en la suite (Sesión con el rol `user` y el estado de la sesión recorrido con Turbine) y en el dispositivo, contra la réplica.

### Requirement: HU-01.h1 · Credenciales incorrectas

Si Firebase rechaza el email o la contraseña, o el canje responde 401, la pantalla SHALL mostrar "El email o la contraseña no son correctos." entre el subtítulo y los campos, con los campos sin borrar, y "Entrar" disponible (I-04). Nada se guarda.

Criterio heredado, copiado tal cual de [HU-01](../../../../../docs/backlog/historias/HU-01-iniciar-sesion.md#criterios-de-aceptación) (DP-08).

> **HU-01.h1 · Credenciales incorrectas**
>
> - **Dado** que el mozo está en el inicio de sesión
> - **Cuando** entra con un email o una contraseña incorrectos
> - **Entonces** la app le avisa que los datos no son correctos
> - **Y** sigue en el inicio de sesión, sin mostrar ninguna pantalla de la operación

#### Scenario: HU-01.h1 · Con una contraseña incorrecta, la app avisa y sigue en el inicio de sesión

- **GIVEN** que el mozo está en el inicio de sesión
- **WHEN** entra con su email y una contraseña incorrecta
- **THEN** la app le avisa "El email o la contraseña no son correctos."
- **AND** sigue en el inicio de sesión con los campos como estaban, sin mostrar ninguna pantalla de la operación (`navegacion-principal` no existe) y sin sesión guardada
- Se prueba en la suite y en el dispositivo, contra Firebase y la réplica.

### Requirement: HU-01.h2 · Sin conexión al entrar

Si Firebase o el canje fallan por la red, la pantalla SHALL mostrar "No hay conexión. Revisa la red y vuelve a intentar." en el formulario, sin el aviso sin conexión de la operación (guía, 4.9), con los campos sin borrar y "Entrar" disponible (I-05). La app MUST NOT volver a intentar sola (0007).

Criterio heredado, copiado tal cual de [HU-01](../../../../../docs/backlog/historias/HU-01-iniciar-sesion.md#criterios-de-aceptación) (DP-08).

> **HU-01.h2 · Sin conexión al entrar** (RNF-4)
>
> - **Dado** que la tablet no tiene conexión
> - **Cuando** el mozo intenta iniciar sesión
> - **Entonces** la app le avisa que no hay conexión
> - **Y** sigue en el inicio de sesión

#### Scenario: HU-01.h2 · Con la red del emulador cortada, la app avisa que no hay conexión

- **GIVEN** que la tablet no tiene conexión (el modo avión del emulador)
- **WHEN** el mozo intenta iniciar sesión con su email y su contraseña
- **THEN** la app le avisa "No hay conexión. Revisa la red y vuelve a intentar."
- **AND** sigue en el inicio de sesión, con los campos como estaban, sin sesión guardada y sin otro intento que el del toque
- Se prueba en la suite (Firebase sin conexión y el canje cortado, contando las peticiones) y en el dispositivo.

### Requirement: HU-01.h3 · La sesión sobrevive a un reinicio

Al abrir la app, Sesión SHALL leer la sesión guardada antes de decidir qué se ve: mientras la lee, MUST NOT verse ni el inicio de sesión ni la operación (DP-178). Con una sesión cuyo `exp` es posterior a la hora del `Clock` inyectado, SHALL verse "Órdenes" del restaurante guardado, sin pedir datos. Con una sesión vencida (`exp` igual o anterior a esa hora) o ilegible, Sesión SHALL descartarla (DataStore y Firebase) y SHALL verse el inicio de sesión (DP-177, DP-182).

Criterio heredado, copiado tal cual de [HU-01](../../../../../docs/backlog/historias/HU-01-iniciar-sesion.md#criterios-de-aceptación) (DP-08).

> **HU-01.h3 · La sesión sobrevive a un reinicio** (RNF-5, RNF-8)
>
> - **Dado** que el mozo inició sesión
> - **Cuando** la app se cierra o la tablet se reinicia y se vuelve a abrir la app
> - **Entonces** el mozo ve "Órdenes" sin volver a escribir sus datos

#### Scenario: HU-01.h3 · Después de cerrar el proceso de la app, al reabrirla se ve "Órdenes" sin el inicio de sesión

- **GIVEN** que el mozo inició sesión por la pantalla
- **WHEN** la app se cierra (`am force-stop`, que termina el proceso) y se vuelve a abrir
- **THEN** el mozo ve "Órdenes" con la mesa 1 sin volver a escribir sus datos, y `campo-email` no aparece en ningún momento antes de `navegacion-principal`
- **AND** el registro anota `sesion recuperada` con el rol y el restaurante, sin el JWT
- Se prueba en la suite (la lectura, el borde del `exp` a un segundo de cada lado, la sesión ilegible y el estado "leyendo" que no dibuja ninguna de las dos) y en el dispositivo, con un reinicio real del proceso entre dos métodos.

### Requirement: HU-01.h5 · El rechazo no deja la sesión guardada

Después de un rechazo por el rol, el almacenamiento privado de la app MUST NOT tener sesión de DataStore ni de Firebase (DoD de TK-11). Al reabrir la app SHALL verse el inicio de sesión de I-01.

Criterio heredado, copiado tal cual de [HU-01](../../../../../docs/backlog/historias/HU-01-iniciar-sesion.md#criterios-de-aceptación) (DP-08).

> **HU-01.h5 · El rechazo no deja la sesión guardada** (RF-2, RNF-8)
>
> - **Dado** que un usuario que no es mozo fue rechazado
> - **Cuando** se cierra y se vuelve a abrir la app
> - **Entonces** la app muestra el inicio de sesión
> - **Y** no muestra ninguna pantalla de la operación

#### Scenario: HU-01.h5 · Después del rechazo y de un reinicio real, se ve el inicio de sesión y no queda sesión en la tablet

- **GIVEN** que un usuario que no es mozo fue rechazado (el paso de HU-01.c2)
- **WHEN** se cierra (`am force-stop`) y se vuelve a abrir la app
- **THEN** la app muestra el inicio de sesión de I-01: los campos vacíos y "Entrar" deshabilitado con su porqué
- **AND** no muestra ninguna pantalla de la operación (`navegacion-principal` no aparece)
- **AND** antes de reabrir, desde la máquina con `run-as`, la carpeta privada de la app no tiene el archivo de la sesión, y ningún archivo de `shared_prefs` tiene la clave del usuario de Firebase; después de reabrir, Firebase no tiene usuario
- Se prueba en la suite (Sesión no llama al almacén y sí a cerrar Firebase) y en el dispositivo.

### Requirement: HU-01.h6 · Solo su restaurante

Toda llamada que lleva restaurante SHALL usar el `restaurantId` de la sesión, el de T01 o el de la sesión guardada, nunca uno de una pantalla ni de una respuesta (PA-2).

Criterio heredado, copiado tal cual de [HU-01](../../../../../docs/backlog/historias/HU-01-iniciar-sesion.md#criterios-de-aceptación) (DP-08).

> **HU-01.h6 · Solo su restaurante** (RNF-7)
>
> - **Dado** que hay mesas ocupadas en dos restaurantes
> - **Cuando** entra un mozo del restaurante A
> - **Entonces** en "Órdenes" ve solo las mesas del restaurante A

#### Scenario: HU-01.h6 · Con mesas ocupadas en los dos restaurantes, el mozo del restaurante 1 ve solo las suyas

- **GIVEN** que hay mesas ocupadas en dos restaurantes: las mesas 3 y 4 del restaurante 2, por ESC-8 (DP-135), y la mesa 1 del restaurante 1
- **WHEN** entra el primer mozo del restaurante 1 por la pantalla
- **THEN** en "Órdenes" ve solo la mesa 1: `mesa-3` y `mesa-4` no existen, y el registro anota la consulta de mesas con `cantidad=1`
- **AND** después de reabrir la app con la sesión guardada, sigue viendo solo la mesa 1 (el restaurante sale de la sesión guardada)
- Se prueba en la suite (la consulta de T05 va al restaurante de la sesión recuperada, con MockWebServer) y en el dispositivo, contra la réplica.
