## ADDED Requirements

### Requirement: HU-04.c1 · Mandar a cocina

En "Pendientes", la tarjeta de cada mesa con pedidos `confirmed` SHALL tener al pie el botón primario "Mandar a cocina", de lado a lado, sin pedir confirmación (RNF-9; guía, secciones 4.3 y 5.1). Al tocarlo, la app SHALL hacer la revisión previa con T05 y SHALL mandar, con un `PUT /orders/:id/send-to-kitchen` sin body por pedido, en serie (T08, C5, DP-32), los pedidos que el mozo veía en la tarjeta al tocar y que en la revisión siguen `confirmed` (DP-31). Al terminar, SHALL actualizar mesas y solicitudes (T05 y T06) con `ClienteDeAcciones` (DP-151 a DP-153). Si la mesa ya no tiene pedidos `confirmed`, sale de "Pendientes" (HU-02.h2), y el aviso al pie SHALL decir "Pedidos de la mesa %d mandados a cocina." durante 6 s (guía, sección 4.10, DS-20). El registro de diagnóstico SHALL anotar cada envío y su resultado por pedido, por su ID, sin cuerpos (PA-6).

Criterio heredado, copiado tal cual de [HU-04](../../../../../docs/backlog/historias/HU-04-cocina-y-cancelacion.md#camino-feliz-1) (DP-08).

> **HU-04.c1 · Mandar a cocina**
>
> - **Dado** que la mesa 4 tiene tres pedidos en "Pendientes" y la mesa 5 tiene uno
> - **Cuando** el mozo aprieta "Mandar a cocina" en la tarjeta de la mesa 4
> - **Entonces** los tres pedidos de la mesa 4 dejan de verse en "Pendientes" y aparecen en "Ingresadas"
> - **Y** el pedido de la mesa 5 sigue en "Pendientes"

#### Scenario: HU-04.c1 · La mesa 4 manda sus tres pedidos y la mesa 5 sigue en "Pendientes"

- **GIVEN** que T05 devuelve la mesa 4 con tres pedidos `confirmed` y la mesa 5 con uno, y "Órdenes" está en "Pendientes"
- **WHEN** el mozo toca "Mandar a cocina" en la tarjeta de la mesa 4 (`mesa-4`)
- **THEN** la app hace una T05 de revisión previa y después un `PUT /orders/<id>/send-to-kitchen` sin body por cada uno de los tres pedidos, uno detrás del otro y por orden de id, y ninguno para el pedido de la mesa 5
- **AND**, con la réplica respondiendo 200 a cada `PUT`, la app actualiza T05 y T06 una sola vez, al final
- **AND**, con la T05 de la actualización mostrando los tres pedidos `in_kitchen`, la mesa 4 deja de verse en "Pendientes" y aparece en "Ingresadas" con los tres, la mesa 5 sigue en "Pendientes" con el suyo, y el aviso al pie dice "Pedidos de la mesa 4 mandados a cocina." hasta los 6 s
- **AND** el registro de diagnóstico anota la revisión previa con los tres pedidos y, por cada uno, el envío y su resultado (`hecha`), por su ID y sin cuerpos
- En la app con MockWebServer, que cuenta una sola petición por pedido. En el dispositivo, contra la réplica, es el E2E del flujo principal, `bash android/scripts/e2e.sh`, que no cambia (DP-107).

### Requirement: HU-04.h1 · El envío a cocina falla

Si ninguna de las peticiones del envío sale bien (rechazada, sin respuesta a los 10 s o fallida, DP-151), la app SHALL no repetirlas, SHALL mostrar en la tarjeta el aviso de error "No se pudo confirmar el envío. Revisa la mesa antes de volver a intentar." y el botón en "Actualizando…", sin poder tocarlo, y SHALL dejarlo disponible otra vez recién cuando termina la actualización de mesas y solicitudes (RNF-6; guía, sección 4.1). El aviso SHALL quedar hasta la próxima acción sobre esa tarjeta.

Criterio heredado, copiado tal cual de [HU-04](../../../../../docs/backlog/historias/HU-04-cocina-y-cancelacion.md#huecos) (DP-08).

> **HU-04.h1 · El envío a cocina falla** (RNF-6)
>
> - **Dado** que el mozo apretó "Mandar a cocina"
> - **Cuando** la acción falla o no responde
> - **Entonces** la app avisa que no se pudo confirmar el envío
> - **Y** no lo repite sola
> - **Y** actualiza las mesas antes de dejar intentarlo de nuevo

#### Scenario: HU-04.h1 · El `PUT` falla o no responde, y el botón vuelve recién después de actualizar

- **GIVEN** que la mesa 4 tiene un pedido `confirmed` en "Pendientes"
- **WHEN** el mozo toca "Mandar a cocina", y el `PUT` del pedido recibe un 500, en un caso, o no recibe respuesta, en el otro
- **THEN** la app manda un solo `PUT` para ese pedido: ni ella ni el cliente HTTP lo repiten
- **AND** a los 10 s del `PUT` sin respuesta (y no a los 9,999 s), la tarjeta muestra el aviso de error "No se pudo confirmar el envío. Revisa la mesa antes de volver a intentar." y el botón en "Actualizando…", sin poder tocarlo
- **AND** mientras la T05 de la actualización no respondió, el botón sigue en "Actualizando…", y un toque no manda nada
- **AND** cuando la actualización termina, con el pedido todavía `confirmed`, el botón "Mandar a cocina" vuelve a estar disponible y el aviso sigue en la tarjeta
- **AND** el registro de diagnóstico anota el envío del pedido y su resultado (`rechazada` con el código 500, o `sin-respuesta`), una sola vez
- En la app, con MockWebServer y el tiempo virtual (DP-20).

### Requirement: HU-04.h2 · Envío a medias

Si unas peticiones salen bien y otras no, la app SHALL seguir con las siguientes aunque una falle (DP-32), y al final SHALL avisar cuántos pedidos no se mandaron, según lo que encontró la actualización (DP-169): en la tarjeta, si la mesa sigue en "Pendientes" ("1 pedido no se mandó a cocina." / "%d pedidos no se mandaron a cocina."), y al pie, nombrando la mesa, si salió ("1 pedido de la mesa %d no se mandó a cocina." / "%d pedidos de la mesa %d no se mandaron a cocina.", DP-170).

Criterio heredado, copiado tal cual de [HU-04](../../../../../docs/backlog/historias/HU-04-cocina-y-cancelacion.md#huecos) (DP-08).

> **HU-04.h2 · Envío a medias** (C5, RNF-6)
>
> - **Dado** que una mesa tiene tres pedidos en "Pendientes"
> - **Cuando** el envío a cocina sale bien para dos y falla para uno
> - **Entonces** los dos quedan en "Ingresadas"
> - **Y** el otro sigue en "Pendientes"
> - **Y** la app avisa que un pedido no se mandó

#### Scenario: HU-04.h2 · El segundo de tres pedidos se rechaza y el tercero se manda igual

- **GIVEN** que la mesa 4 tiene tres pedidos `confirmed` en "Pendientes"
- **WHEN** el mozo toca "Mandar a cocina", y la réplica responde 200 al primer `PUT`, 409 al segundo y 200 al tercero
- **THEN** la app manda los tres `PUT`, uno por pedido y en ese orden, sin repetir el rechazado
- **AND**, con la T05 de la actualización mostrando el primero y el tercero `in_kitchen` y el segundo `confirmed`, los dos quedan en "Ingresadas", el otro sigue en "Pendientes" en la tarjeta de la mesa 4, y la tarjeta muestra el aviso de error "1 pedido no se mandó a cocina."
- **AND** con dos rechazados de tres, el aviso dice "2 pedidos no se mandaron a cocina."
- **AND** el registro de diagnóstico anota los tres envíos con su resultado por pedido, el segundo `rechazada` con el código 409
- En la app, con MockWebServer (DP-20).

#### Scenario: HU-04.h2 · En el dispositivo, ESC-7 cancela un pedido después de la revisión previa y la réplica lo rechaza

- **GIVEN** que la réplica corre recién cargada con Firebase (perfil `local.env`), y el simulador confirmó tres pedidos en una mesa del restaurante 1 con ESC-2
- **AND** la variante local de depuración en el emulador, con el mozo en "Pendientes" y el punto de espera armado por la prueba (DP-172)
- **WHEN** el mozo toca "Mandar a cocina", la acción se frena después de la revisión previa, que vio los tres `confirmed`, y la máquina corre ESC-7, que cancela uno de los tres como comensal
- **THEN**, al soltar la acción, la app manda los tres `PUT`; la réplica responde 409 al cancelado y 200 a los otros dos
- **AND** los dos quedan en "Ingresadas"; el cancelado no se ve en ninguna pestaña, porque ya no está `confirmed` (HU-02.h8)
- **AND**, como la mesa salió de "Pendientes", el aviso al pie dice "1 pedido de la mesa <n> no se mandó a cocina." (DP-170)
- **AND** el registro de diagnóstico anota el rechazo de la réplica: el resultado `rechazada` con el código 409 para el ID del pedido cancelado, y `hecha` para los otros dos, una vez cada uno
- Se corre con `bash android/scripts/cocina-en-dispositivo.sh`. Necesita Firebase, así que no corre en la CI (DP-43); la evidencia va en `docs/evidencias/tk-12/`. Que "el otro sigue en Pendientes" no se puede ver en el dispositivo, porque el pedido cancelado no está `confirmed`: lo prueba el scenario de MockWebServer.

### Requirement: HU-04.h4 · Pedido que llega durante el envío

La app SHALL mandar solo los pedidos que el mozo veía en la tarjeta al tocar y que en la revisión previa siguen `confirmed` (DP-31). Un pedido que aparece después del toque SHALL quedar en "Pendientes" sin mandarse y, si no hubo fallas, la tarjeta SHALL mostrar el aviso de información "Llegó un pedido nuevo durante el envío y quedó en Pendientes." (guía, secciones 4.10 y 6.3).

Criterio heredado, copiado tal cual de [HU-04](../../../../../docs/backlog/historias/HU-04-cocina-y-cancelacion.md#huecos) (DP-08).

> **HU-04.h4 · Pedido que llega durante el envío**
>
> - **Dado** que el mozo apretó "Mandar a cocina"
> - **Cuando** un comensal de esa mesa confirma un pedido mientras el envío está en curso
> - **Entonces** ese pedido queda en "Pendientes"
> - **Y** no se manda a cocina sin que el mozo lo haya visto

#### Scenario: HU-04.h4 · Un pedido confirmado durante un `PUT` demorado no se manda y queda con su aviso

- **GIVEN** que la mesa 4 tiene dos pedidos `confirmed` en "Pendientes"
- **WHEN** el mozo toca "Mandar a cocina", el primer `PUT` tarda en responder y, mientras tanto, la T05 periódica trae un tercer pedido `confirmed` en la mesa 4
- **THEN** la app manda solo los dos `PUT` de los pedidos que se veían al tocar, y ninguno para el tercero
- **AND**, con la actualización mostrando los dos `in_kitchen` y el tercero `confirmed`, la tarjeta de la mesa 4 sigue en "Pendientes" con el tercero, y muestra el aviso de información "Llegó un pedido nuevo durante el envío y quedó en Pendientes."
- **AND** un pedido que ya está `confirmed` en la revisión previa pero no se veía en la tarjeta al tocar tampoco se manda
- En la app, con MockWebServer (DP-20).

### Requirement: HU-04.h5 · Doble toque, en el envío a cocina

Desde el toque y hasta que termina la actualización posterior, el botón "Mandar a cocina" de esa mesa SHALL estar en curso ("Mandando…", o "Actualizando…" si algo falló), sin poder tocarlo y con su ancho (guía, sección 4.1). Un segundo toque, aunque llegue antes de que se dibuje el estado en curso, MUST NOT lanzar otra acción (0007). Las demás mesas SHALL seguir disponibles. La parte que nombra la cancelación es de HU-12, en la ampliación.

Criterio heredado, copiado tal cual de [HU-04](../../../../../docs/backlog/historias/HU-04-cocina-y-cancelacion.md#huecos) (DP-08). En parte: el envío a cocina (TK-12).

> **HU-04.h5 · Doble toque**
>
> - **Dado** que un envío a cocina o una cancelación están en curso
> - **Cuando** el mozo vuelve a tocar la misma acción
> - **Entonces** la acción no está disponible hasta que termina la primera

#### Scenario: HU-04.h5 · Un segundo toque durante el envío no manda nada

- **GIVEN** que la mesa 4 tiene dos pedidos `confirmed` y la mesa 5 uno, en "Pendientes"
- **WHEN** el mozo toca "Mandar a cocina" en la mesa 4 y lo vuelve a tocar mientras el envío está en curso
- **THEN** el botón de la mesa 4 muestra "Mandando…" y no se puede tocar hasta que termina la actualización posterior
- **AND** la app manda una sola revisión previa y un solo `PUT` por pedido de la mesa 4
- **AND** dos pedidos de lanzar la misma acción seguidos, sin que se dibuje nada en el medio, lanzan una sola
- **AND** mientras tanto, el botón de la mesa 5 sigue disponible
- En la app, con MockWebServer y Compose UI test.

#### Scenario: HU-04.h5 · En el dispositivo, dos toques seguidos mandan un `PUT` por pedido

- **GIVEN** que la réplica corre recién cargada con Firebase (perfil `local.env`), y el simulador confirmó dos pedidos en una mesa del restaurante 1 con ESC-2
- **AND** la variante local en el emulador, con el mozo en "Pendientes"
- **WHEN** el mozo toca "Mandar a cocina" en esa mesa dos veces seguidas
- **THEN** los dos pedidos quedan en "Ingresadas"
- **AND** el registro de diagnóstico anota una sola revisión previa y un solo envío por pedido, cada uno `hecha`
- Se corre con `bash android/scripts/cocina-en-dispositivo.sh`. Necesita Firebase, así que no corre en la CI (DP-43); la evidencia va en `docs/evidencias/tk-12/`.
