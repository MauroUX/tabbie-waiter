## MODIFIED Requirements

### Requirement: HU-02.c1 · Navegación principal

Con la sesión iniciada, la app SHALL mostrar la navegación principal: una barra lateral, a la izquierda y de alto completo, con el logo y los ítems "Órdenes" y "Pagos", con "Órdenes" activa al entrar. El ítem activo SHALL exponer la propiedad `selected` de accesibilidad. La barra SHALL verse en cualquier pantalla de la operación, y el aviso sin conexión SHALL ir arriba del contenido, a la derecha de la barra (guía, secciones 1.2, 4.6 y 4.9). "Pagos" SHALL poder tocarse y mostrar la pantalla "Pagos" (TK-14; reemplaza el estado provisorio de DP-147).

Criterio heredado, copiado tal cual de [HU-02](../../../../../docs/backlog/historias/HU-02-mesas-activas.md#criterios-de-aceptación) (DP-08).

> **HU-02.c1 · Navegación principal**
>
> - **Dado** que el mozo inició sesión
> - **Cuando** mira la pantalla de la operación
> - **Entonces** ve la navegación principal con "Órdenes" y "Pagos"

#### Scenario: HU-02.c1 · Con la sesión iniciada, la barra lateral muestra "Órdenes", activa, y "Pagos"

- **GIVEN** que el mozo inició sesión
- **WHEN** mira la pantalla de la operación
- **THEN** ve la barra lateral con "Órdenes" y "Pagos", y "Órdenes" está activa (`selected`) y "Pagos" no
- **AND** al tocar "Pagos", "Pagos" pasa a estar activa, se ve la pantalla "Pagos" y la barra sigue a la vista; al tocar "Órdenes", vuelve "Órdenes" en la pestaña en que estaba
- **AND** con el aviso sin conexión a la vista, la barra sigue a la vista y el aviso queda arriba del contenido, a la derecha de la barra, en "Órdenes" y en "Pagos"
- Se prueba en la suite, con Compose UI test sobre la pantalla con cada estado puesto directo, y en el dispositivo dentro del E2E (paso 2).
