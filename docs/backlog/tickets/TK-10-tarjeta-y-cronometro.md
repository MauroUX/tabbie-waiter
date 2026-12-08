# TK-10 · Datos de la tarjeta y cronómetro de demora

| | |
|---|---|
| **Tipo** | Frontend (app) |
| **Origen** | [HU-02](../historias/HU-02-mesas-activas.md) · Ver las mesas activas y sus pedidos (RF-7, RF-8, RF-9) |
| **Wireframe** | [`docs/design/ordenes.png`](../../design/ordenes.png) (DP-10), con los demás estados en el [índice de las maquetas](../../design/README.md) |

## Objetivo

Que cada tarjeta de "Órdenes" muestre los comensales, el total, lo pagado, el tiempo de ocupación y el pedido de ayuda de la mesa, y cambie de color con la demora según los umbrales del restaurante, sin mostrar datos sensibles.

## Criterios heredados

- [HU-02.c4](../historias/HU-02-mesas-activas.md#criterios-de-aceptación) · Datos de la tarjeta.
- [HU-02.c5](../historias/HU-02-mesas-activas.md#criterios-de-aceptación) · Color según la demora.
- [HU-02.h3](../historias/HU-02-mesas-activas.md#criterios-de-aceptación) · El cronómetro sigue con todo en "Ingresadas".
- [HU-02.h4](../historias/HU-02-mesas-activas.md#criterios-de-aceptación) · El cronómetro desaparece al saldar.
- [HU-02.h5](../historias/HU-02-mesas-activas.md#criterios-de-aceptación) · Sin datos sensibles.

## Alcance

**Incluye:**

- **Encabezado de la tarjeta:** los comensales por su nombre, el total, lo pagado, el tiempo de ocupación (desde el `createdAt` de la sesión de mesa) y el ícono de ayuda (`requestingHelp`) (backlog, "Cronómetro de demora y tiempo de ocupación").
- **Cronómetro de demora:** cuenta desde el `confirmedAt` más antiguo de la mesa, incluidos los pedidos en "Ingresadas"; pasa a amarillo, a rojo y a rojo parpadeante con los umbrales `yellowTicketSeconds`, `redTicketSeconds` y `redPulseTicketSeconds` que trae la mesa; deja de verse cuando la mesa queda saldada (`amountPaid >= total - 0.01`).
- **Franja de atención** ([sistema-de-diseno.md](../../design/sistema-de-diseno.md), sección 4.12 y DS-25): arriba a la derecha de "Órdenes", una píldora por mesa en el segundo o el tercer nivel de demora o que pide ayuda, que lleva a la tarjeta de esa mesa. Ningún criterio la pide: es parte del wireframe, para que una demora grave o un pedido de ayuda no queden debajo del borde de la pantalla.
- **Salón, lo que necesita la tarjeta:** arma estos datos a partir de T05 y no le pasa a la pantalla los emails ni las credenciales del restaurante (PA-5).

**No incluye:**

- La acción "Atendido" junto al ícono de ayuda (HU-10) y "Registrar cobro" (HU-05): van en la ampliación.
- Las pestañas y la lista de mesas: [TK-09](TK-09-ordenes.md).

## Dónde se trabaja

- **Carpetas** ([estructura.md](../../architecture/estructura.md)): `salon/`, con sus pruebas.
- **Componentes** ([componentes.md](../../architecture/componentes.md), sección 1): Salón y Pantalla "Órdenes".
- **Wireframe:** [`docs/design/ordenes.png`](../../design/ordenes.png), la tarjeta de la mesa.

## Contrato que usa

Por su fila de la [tabla de trazabilidad](../../context/panel-mozos-actual.md#2-tabla-de-trazabilidad): T05, con los umbrales del restaurante, `total`, `amountPaid`, `requestingHelp`, `createdAt` de la sesión y `confirmedAt` de cada pedido.

## Requisitos de prueba del backlog

Ninguno de la lista del backlog. Usa los umbrales de los datos iniciales ([TK-02](TK-02-datos-iniciales.md)), dos comensales de ESC-1 ([TK-03](TK-03-simulador-mesas-pedidos-y-cobros.md)), y el pedido de ayuda y el cobro de otra tablet de [TK-08](TK-08-simulador-ordenes.md) para lo pagado y la mesa saldada.

## Dependencias

- [TK-09](TK-09-ordenes.md): las tarjetas de "Órdenes".
- [TK-08](TK-08-simulador-ordenes.md): el pedido de ayuda y los cobros de otra tablet.

## Pasos

1. Crear el cambio de OpenSpec, con un scenario por cada criterio heredado.
2. Escribir las pruebas primero, y verlas fallar: pruebas locales del cálculo de la demora, del color y de la mesa saldada, con un reloj controlado; pruebas en el dispositivo contra la réplica para HU-02.c4, HU-02.h4 y HU-02.h5.
3. Escribir en Salón los datos de la tarjeta y el cronómetro, convirtiendo los montos que llegan como string.
4. Escribir el encabezado de la tarjeta y el cronómetro con sus colores, siguiendo el wireframe.
5. Comprobar que ninguna pantalla muestra un email ni los tokens de mentira de MercadoPago de los datos iniciales.
6. Abrir el PR desde una rama `mc`, con capturas de los tres colores.

## Definition of Done

- La de [Para todos](../definition-of-done.md#para-todos) y la de [Frontend](../definition-of-done.md#frontend-app).
- **Propio del ticket:**
  - El color y la desaparición del cronómetro se prueban con un reloj controlado, sin esperar los umbrales reales.
  - Los montos se muestran sin errores de redondeo a partir de los `decimal` que llegan como string.

## Riesgos y decisiones

- **Modelo de datos, sección 4:** "Los `decimal` llegan como string … `total`, `amountPaid`, `tips`, `amount` y `price` llegan por JSON como `"1250.00"`"; "Las fechas se guardan en UTC"; "El `@Check` de los umbrales no existe en MySQL".
- **RA-4** ([seguridad.md](../../architecture/seguridad.md)): T05 "trae los emails de los comensales y … la fila completa del restaurante con `mercadoPagoToken` y `mercadoPagoRefreshToken`".
