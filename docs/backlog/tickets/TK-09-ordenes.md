# TK-09 · Navegación principal y "Órdenes": pestañas y tarjetas

| | |
|---|---|
| **Tipo** | Frontend (app) |
| **Origen** | [HU-02](../historias/HU-02-mesas-activas.md) · Ver las mesas activas y sus pedidos (RF-5, RF-6) |
| **Diseño** | [O-04](../../design/ordenes.png) "Pendientes" con seis mesas · [O-01](../../design/ordenes/O-01.png) carga · [O-02](../../design/ordenes/O-02.png) error · [O-03](../../design/ordenes/O-03.png) vacío · [O-05](../../design/ordenes/O-05.png) "Ingresadas" · [O-06](../../design/ordenes/O-06.png) mesa sin pedidos · [O-07](../../design/ordenes/O-07.png) "Ingresadas" vacía · [O-11](../../design/ordenes/O-11.png) sin conexión (DP-105) |

## Objetivo

Que el mozo vea, desde la navegación principal, una tarjeta por cada mesa ocupada de su restaurante, con sus pedidos por categoría en las pestañas "Pendientes" e "Ingresadas", siempre al día. Es la primera pantalla con diseño del lote 1 (DP-30).

## Criterios heredados

- [HU-02.c1](../historias/HU-02-mesas-activas.md#criterios-de-aceptación) · Navegación principal.
- [HU-02.c2](../historias/HU-02-mesas-activas.md#criterios-de-aceptación) · Una tarjeta por mesa ocupada.
- [HU-02.c3](../historias/HU-02-mesas-activas.md#criterios-de-aceptación) · Pestañas "Pendientes" e "Ingresadas".
- [HU-02.h1](../historias/HU-02-mesas-activas.md#criterios-de-aceptación) · Una mesa que se ocupa.
- [HU-02.h2](../historias/HU-02-mesas-activas.md#criterios-de-aceptación) · Una mesa sin pedidos en una pestaña.
- [HU-02.h6](../historias/HU-02-mesas-activas.md#criterios-de-aceptación) · Corte de conexión.
- [HU-02.h7](../historias/HU-02-mesas-activas.md#criterios-de-aceptación) · Aislamiento.
- [HU-02.h8](../historias/HU-02-mesas-activas.md#criterios-de-aceptación) · El comensal cancela un pedido.

## Alcance

**Incluye:**

- **Navegación principal**, visible desde cualquier pantalla de la operación (backlog, "Navegación principal y ubicación de las acciones"): "Órdenes" y "Pagos", y el aviso de que no hay conexión con diseño, que reemplaza al del skeleton. "Pagos" queda vacía hasta [TK-14](TK-14-pagos-solicitudes.md).
- **Pantalla "Órdenes":** una tarjeta por mesa activa y ninguna de las libres, con su número de mesa.
- **Pestañas:** "Pendientes", con los pedidos `confirmed`, e "Ingresadas", con los `in_kitchen`, agrupados por categoría. Los `canceled` no se muestran (RF-6).
- **Mesas sin pedidos en una pestaña:** en "Pendientes", una mesa ocupada sin ningún pedido aparece con "Sin pedidos"; una mesa con pedidos solo en "Ingresadas" no aparece en "Pendientes", y una sin pedidos no aparece en "Ingresadas" (HU-02.h2).
- **Salón, lo que necesita la pantalla:** separa los pedidos por estado y por categoría a partir de T05, con el restaurante de la sesión.
- **Sobre el inicio de sesión mínimo del skeleton** (DP-30): "Órdenes" se abre después del inicio de sesión sin diseño de [TK-04](TK-04-app-base.md). El inicio de sesión con diseño llega en [TK-11](TK-11-inicio-de-sesion.md).

**No incluye:**

- Los datos de cada tarjeta (comensales, total, lo pagado, tiempo de ocupación, ayuda) y el cronómetro: [TK-10](TK-10-tarjeta-y-cronometro.md).
- "Mandar a cocina": [TK-12](TK-12-mandar-a-cocina.md).
- El contenido de "Pagos" y su indicador: [TK-14](TK-14-pagos-solicitudes.md).
- La acción para eliminar pedidos (HU-12), el contador y el aviso de pedido confirmado (HU-03), "Registrar cobro" (HU-05), "Atendido" (HU-10) y el acceso a la impresora virtual (HU-11): van en la ampliación.

## Dónde se trabaja

- **Carpetas** ([estructura.md](../../architecture/estructura.md)): la raíz del paquete base (navegación principal) y `salon/`, con sus pruebas.
- **Componentes** ([componentes.md](../../architecture/componentes.md), sección 1): Navegación principal, Pantalla "Órdenes" y Salón.
- **Diseño:** las imágenes del campo "Diseño", y la [guía del sistema de diseño](../../design/sistema-de-diseno.md), secciones 1.2, 4.5, 4.6, 4.9, 4.11, 5.1, 6 y 7.2. El tema y los componentes genéricos ya están en `comun/ui/`.

## Contrato que usa

Por su fila de la [tabla de trazabilidad](../../context/panel-mozos-actual.md#2-tabla-de-trazabilidad): T05. Los cambios llegan por la consulta periódica y los eventos que deja el skeleton.

## Requisitos de prueba del backlog

- **Datos iniciales con dos restaurantes:** HU-02.h7 se prueba con el segundo restaurante, con mesas ocupadas por ESC-8 ([TK-08](TK-08-simulador-ordenes.md)).

## Dependencias

- [TK-05](TK-05-eventos-y-consulta-periodica.md) y [TK-06](TK-06-aviso-y-reconexion.md): la consulta periódica, los eventos y el aviso sin conexión del skeleton.
- [TK-08](TK-08-simulador-ordenes.md): ESC-7, para HU-02.h8, y ESC-8, para HU-02.h7.

## Pasos

1. Crear el cambio de OpenSpec, con un scenario por cada criterio heredado.
2. Escribir las pruebas primero, y verlas fallar: pruebas locales de Salón (separación por estado y categoría, mesas sin pedidos) y pruebas en el dispositivo contra la réplica, con el simulador ocupando mesas, confirmando y cancelando pedidos, y la red del emulador cortada para HU-02.h6.
3. Escribir la navegación principal con "Órdenes", "Pagos" y el aviso sin conexión, siguiendo el diseño.
4. Escribir en Salón la separación de los pedidos por pestaña y por categoría.
5. Escribir la pantalla "Órdenes" con sus pestañas y tarjetas, y sus estados de carga, de error y vacío.
6. Comprobar los 30 s de HU-02.h1 y HU-02.h8, y los 5 s de HU-02.h6.
7. Abrir el PR desde una rama `mc`, con capturas en la tablet de referencia y en la mínima.

## Definition of Done

- La de [Para todos](../definition-of-done.md#para-todos) y la de [Frontend](../definition-of-done.md#frontend-app).
- **Propio del ticket:**
  - La lista sin diseño del skeleton deja de usarse.
  - "Órdenes" se ve completa con al menos las seis mesas del restaurante 1 ocupadas: las seis en la grilla de 3 columnas, sin desplazamiento horizontal, con la primera fila entera y, de la segunda, el número y la demora de cada mesa a la vista; el resto, con desplazamiento vertical (DP-104).
  - El E2E del flujo principal, `bash android/scripts/e2e.sh`, llega al paso 2, sin cambiar el test (DP-107): pasa los pasos 1 y 2, y falla en el 3 porque "Mandar a cocina" es de [TK-12](TK-12-mandar-a-cocina.md). Le pide a esta pantalla:
    - que "Órdenes" abra en "Pendientes";
    - que la pestaña activa se sepa por la propiedad `selected` de accesibilidad;
    - que `mesa-N` sea el `testTag` de la tarjeta de cada mesa, y que adentro estén los nombres de los productos;
    - que la grilla de tarjetas se pueda desplazar: el test llega a "Mandar a cocina" desplazándose hasta el botón.

## Riesgos y decisiones

- **Componentes, Salón:** la réplica "Descarta los pedidos `pending` y mantiene los `canceled`" en T05 ([componentes.md](../../architecture/componentes.md), sección 2). La app tiene que descartar los `canceled`.
- **RNF-2:** HU-02.h1 y HU-02.h8 dependen del intervalo de la consulta periódica de las mesas: 1 s (DP-115; antes, 5 s), con el sondeo del Monitor de conexión (DP-25). Con WS-c4 en la ampliación, HU-02.h1 es además la que comprueba la consulta periódica en el lote 1 ([walking-skeleton.md](../../architecture/walking-skeleton.md), sección 5).
- **Decidido (DP-30):** "Órdenes" va antes que el resto de HU-01, así la primera pantalla con diseño llega antes.
