# Diseño · Tabbie Waiter App

> Las maquetas de las pantallas del lote 1 y la hoja de componentes. Cada imagen sale de un HTML de [`maquetas/`](maquetas/), sobre el lienzo de 960 × 600 dp exportado a 1280 × 800 px, y sigue las reglas de la [guía del sistema de diseño](sistema-de-diseno.md) (DP-105).
>
> - **Reglas:** la guía es la única fuente. Este índice solo dice qué imagen muestra qué estado, con qué criterios y para qué ticket.
> - **IDs:** los de las tablas de estados de la guía (secciones 7.1, 7.2 y 7.3). La segunda imagen de un estado lleva una `b` (DS-23).
> - **Lo que no se dibuja:** la ampliación (guía, sección 7.5) y los criterios sin imagen propia (guía, sección 7.4, y [más abajo](#criterios-sin-imagen-propia)).

## Cómo se regeneran

Desde la raíz del repo, solo con Python y Chrome:

| Para qué | Comando |
|---|---|
| Escribir los HTML de "Órdenes" y "Pagos" desde el salón de ejemplo. No se editan a mano. | `python docs/design/maquetas/generar.py` |
| Imprimir las filas de las tablas de "Órdenes" y "Pagos" de este índice | `python docs/design/maquetas/generar.py --indice` |
| Exportar los PNG, todos o algunos por ID | `python docs/design/maquetas/exportar.py [O-04 P-13b …]` |
| Comprobar que ningún HTML, CSS o script de `maquetas/` usa un color fuera de `tokens.css` ni un recurso de la red, y que los hex de las tablas 2.1 y 2.2 de la guía coinciden con `tokens.css` | `python docs/design/maquetas/revisar-colores.py` |
| Volver a sacar el dibujo del logo, en el `--rojo-500` de `tokens.css` | `python docs/design/maquetas/derivar-logo.py` |

Los HTML del inicio de sesión y la hoja de componentes se escriben a mano.

## El salón de ejemplo

"Órdenes" y "Pagos" muestran el mismo restaurante, con siete mesas ocupadas. Los datos de cada criterio caen en la mesa que el criterio nombra. La hoja de componentes usa las mismas mesas y los mismos comensales.

| Mesa | Comensales | Total · Pagado | "Órdenes" | "Pagos" |
|---|---|---|---|---|
| 1 | Gonzalo, Inés | $ 3.000,00 · $ 0,00 | "Pendientes", nivel 0 | Gonzalo, $ 1.500,00 por POS, propina $ 150,00 (HU-06.c2) |
| 2 | Carla | $ 4.000,00 · $ 3.000,00 | "Pendientes" e "Ingresadas", nivel 2 | Carla, $ 1.000,00 en efectivo. Queda un saldo de $ 1.000,00 (HU-08.c3). |
| 3 | Diego, Elena, Facundo | $ 8.400,00 · $ 3.000,00 | Solo "Ingresadas", nivel 1 (HU-02.h2, HU-02.h3) | Sin solicitudes (HU-06.c1) |
| 4 | Ana, Beto · 25 min · pide ayuda | $ 5.000,00 · $ 2.000,00 (HU-02.c4) | Tres pedidos en "Pendientes" y uno en "Ingresadas", nivel 1 (HU-04.c1, HU-04.h2) | Ana, $ 1.500,00 en efectivo |
| 5 | Mara, Nico, Olga, Pablo | $ 7.200,00 · $ 0,00 | "Pendientes" e "Ingresadas", nivel 2 | Sin solicitudes |
| 6 | Tomás · menos de 1 min | $ 0,00 · $ 0,00 | "Pendientes" con "Sin pedidos" y "Sin consumo", sin cronómetro (HU-02.h1, HU-02.h2, DS-27) | Sin solicitudes, con "Sin consumo" en el pie (DS-27) |
| 7 | Raúl, Sofía | $ 9.800,00 · $ 0,00 | "Pendientes" e "Ingresadas", nivel 3 | Sin solicitudes |

## Inicio de sesión (sección 7.1)

| ID | Estado | Imagen | HTML | Criterios | Ticket |
|---|---|---|---|---|---|
| I-01 | Inicial | [inicio-de-sesion/I-01.png](inicio-de-sesion/I-01.png) | [I-01.html](maquetas/inicio-de-sesion/I-01.html) | HU-01.c1, HU-01.h5, RNF-10 | TK-11 |
| I-02 | Completo | [inicio-de-sesion.png](inicio-de-sesion.png) | [I-02.html](maquetas/inicio-de-sesion/I-02.html) | HU-01.c1 | TK-11 |
| I-03 | En curso | [inicio-de-sesion/I-03.png](inicio-de-sesion/I-03.png) | [I-03.html](maquetas/inicio-de-sesion/I-03.html) | HU-01.c1 (carga, DoD) | TK-11 |
| I-04 | Datos incorrectos | [inicio-de-sesion/I-04.png](inicio-de-sesion/I-04.png) | [I-04.html](maquetas/inicio-de-sesion/I-04.html) | HU-01.h1 | TK-11 |
| I-05 | Sin conexión | [inicio-de-sesion/I-05.png](inicio-de-sesion/I-05.png) | [I-05.html](maquetas/inicio-de-sesion/I-05.html) | HU-01.h2 | TK-11 |
| I-06 | No es mozo | [inicio-de-sesion/I-06.png](inicio-de-sesion/I-06.png) | [I-06.html](maquetas/inicio-de-sesion/I-06.html) | HU-01.c2 | TK-11 |
| I-07 | Teclado abierto | [inicio-de-sesion/I-07.png](inicio-de-sesion/I-07.png) | [I-07.html](maquetas/inicio-de-sesion/I-07.html) | RNF-10 | TK-11 |

## "Órdenes" (sección 7.2)

| ID | Estado | Imagen | HTML | Criterios | Ticket |
|---|---|---|---|---|---|
| O-01 | Carga | [ordenes/O-01.png](ordenes/O-01.png) | [O-01.html](maquetas/ordenes/O-01.html) | DoD de Frontend, HU-01.h3 | TK-09, TK-11 |
| O-02 | Error | [ordenes/O-02.png](ordenes/O-02.png) | [O-02.html](maquetas/ordenes/O-02.html) | DoD de Frontend | TK-09 |
| O-03 | Vacío | [ordenes/O-03.png](ordenes/O-03.png) | [O-03.html](maquetas/ordenes/O-03.html) | DoD de Frontend | TK-09 |
| O-04 | «Pendientes» con seis mesas | [ordenes.png](ordenes.png) | [O-04.html](maquetas/ordenes/O-04.html) | HU-02.c1, HU-02.c2, HU-02.c3, HU-02.h7, HU-01.c1, HU-01.h6, DoD de TK-09 | TK-09, TK-11 |
| O-05 | «Ingresadas» | [ordenes/O-05.png](ordenes/O-05.png) | [O-05.html](maquetas/ordenes/O-05.html) | HU-02.c3, HU-02.h2, HU-02.h3 | TK-09, TK-10 |
| O-06 | Mesa sin pedidos | [ordenes/O-06.png](ordenes/O-06.png) | [O-06.html](maquetas/ordenes/O-06.html) | HU-02.h1, HU-02.h2 | TK-09 |
| O-07 | «Ingresadas» vacía | [ordenes/O-07.png](ordenes/O-07.png) | [O-07.html](maquetas/ordenes/O-07.html) | HU-02.h2, DoD de Frontend | TK-09 |
| O-08 | Tarjeta completa | [ordenes/O-08.png](ordenes/O-08.png) | [O-08.html](maquetas/ordenes/O-08.html) | HU-02.c4, HU-02.h5 | TK-10 |
| O-09 | Los cuatro niveles de demora | [ordenes/O-09.png](ordenes/O-09.png) | [O-09.html](maquetas/ordenes/O-09.html) | HU-02.c5 | TK-10 |
| O-10 | Mesa saldada | [ordenes/O-10.png](ordenes/O-10.png) | [O-10.html](maquetas/ordenes/O-10.html) | HU-02.h4 | TK-10 |
| O-11 | Sin conexión | [ordenes/O-11.png](ordenes/O-11.png) | [O-11.html](maquetas/ordenes/O-11.html) | HU-02.h6 | TK-09 |
| O-12 | «Mandar a cocina» terminado | [ordenes/O-12.png](ordenes/O-12.png) | [O-12.html](maquetas/ordenes/O-12.html) | HU-04.c1 | TK-12 |
| O-12b | «Mandar a cocina» terminado, en «Ingresadas» | [ordenes/O-12b.png](ordenes/O-12b.png) | [O-12b.html](maquetas/ordenes/O-12b.html) | HU-04.c1 | TK-12 |
| O-13 | «Mandar a cocina» en curso | [ordenes/O-13.png](ordenes/O-13.png) | [O-13.html](maquetas/ordenes/O-13.html) | HU-04.h5 | TK-12 |
| O-14 | Envío fallido | [ordenes/O-14.png](ordenes/O-14.png) | [O-14.html](maquetas/ordenes/O-14.html) | HU-04.h1 | TK-12 |
| O-15 | Envío a medias | [ordenes/O-15.png](ordenes/O-15.png) | [O-15.html](maquetas/ordenes/O-15.html) | HU-04.h2 | TK-12 |
| O-16 | Pedido que llegó durante el envío | [ordenes/O-16.png](ordenes/O-16.png) | [O-16.html](maquetas/ordenes/O-16.html) | HU-04.h4 | TK-12 |

**Qué tener en cuenta:**

- **O-04:** la primera fila entra entera y de las mesas 5, 6 y 7 asoman abajo el número y la demora: es lo que la DoD de TK-09 llama "completa" (DS-24, DP-104). El resto de sus tarjetas sigue con desplazamiento vertical. O-06 es la misma pantalla desplazada hasta abajo.
- **O-08:** es el mismo momento que O-04. HU-02.c4 y HU-04.c1 ponen la misma mesa 4.
- **O-13 a O-16:** la grilla está desplazada hasta el pie de la mesa 4, donde están el botón y el aviso.
- **O-09:** cada tarjeta muestra un solo pedido, para que la segunda fila entre en la imagen. La mesa 7 aparece dos veces, una por fase del tercer nivel (DS-21): no son dos mesas.

## "Pagos" (sección 7.3)

| ID | Estado | Imagen | HTML | Criterios | Ticket |
|---|---|---|---|---|---|
| P-01 | Carga | [pagos/P-01.png](pagos/P-01.png) | [P-01.html](maquetas/pagos/P-01.html) | DoD de Frontend | TK-14 |
| P-02 | Error | [pagos/P-02.png](pagos/P-02.png) | [P-02.html](maquetas/pagos/P-02.html) | DoD de Frontend | TK-14 |
| P-03 | Vacío | [pagos/P-03.png](pagos/P-03.png) | [P-03.html](maquetas/pagos/P-03.html) | DoD de Frontend | TK-14 |
| P-04 | Con datos | [pagos.png](pagos.png) | [P-04.html](maquetas/pagos/P-04.html) | HU-06.c1, HU-06.c2, HU-06.h1, HU-06.h4, HU-06.h6, HU-08.c1 | TK-14, TK-16 |
| P-05 | Sin comensal identificado | [pagos/P-05.png](pagos/P-05.png) | [P-05.html](maquetas/pagos/P-05.html) | HU-06.h7, HU-07.h5 | TK-14, TK-15 |
| P-06 | Eliminando | [pagos/P-06.png](pagos/P-06.png) | [P-06.html](maquetas/pagos/P-06.html) | HU-07.c3 | TK-15 |
| P-06b | Eliminando, después | [pagos/P-06b.png](pagos/P-06b.png) | [P-06b.html](maquetas/pagos/P-06b.html) | HU-07.c3 | TK-15 |
| P-07 | Diálogo «Confirmar pago» | [pagos/P-07.png](pagos/P-07.png) | [P-07.html](maquetas/pagos/P-07.html) | HU-07.c1, HU-07.h4 | TK-15 |
| P-08 | Confirmando | [pagos/P-08.png](pagos/P-08.png) | [P-08.html](maquetas/pagos/P-08.html) | HU-07.c2, RNF-6 | TK-15 |
| P-08b | Confirmando, después de un fallo | [pagos/P-08b.png](pagos/P-08b.png) | [P-08b.html](maquetas/pagos/P-08b.html) | HU-07.h1, RNF-6 | TK-15 |
| P-09 | Pago confirmado | [pagos/P-09.png](pagos/P-09.png) | [P-09.html](maquetas/pagos/P-09.html) | HU-07.c2 | TK-15 |
| P-10 | Confirmar o eliminar falló | [pagos/P-10.png](pagos/P-10.png) | [P-10.html](maquetas/pagos/P-10.html) | HU-07.h1 | TK-15 |
| P-10b | Confirmar falló, pero el cobro se registró | [pagos/P-10b.png](pagos/P-10b.png) | [P-10b.html](maquetas/pagos/P-10b.html) | HU-07.h1 | TK-15 |
| P-11 | La solicitud ya no está | [pagos/P-11.png](pagos/P-11.png) | [P-11.html](maquetas/pagos/P-11.html) | HU-07.h2 | TK-15 |
| P-12 | Sin conexión | [pagos/P-12.png](pagos/P-12.png) | [P-12.html](maquetas/pagos/P-12.html) | HU-06.h5 | TK-14 |
| P-13 | Diálogo de cierre, pagó el total | [pagos/P-13.png](pagos/P-13.png) | [P-13.html](maquetas/pagos/P-13.html) | HU-08.c2, HU-08.h1, HU-08.h6 | TK-16 |
| P-13b | Diálogo de cierre, diferencia por redondeo | [pagos/P-13b.png](pagos/P-13b.png) | [P-13b.html](maquetas/pagos/P-13b.html) | HU-08.c2, HU-08.h6, HU-08.h7 | TK-16 |
| P-14 | Diálogo de cierre con saldo | [pagos/P-14.png](pagos/P-14.png) | [P-14.html](maquetas/pagos/P-14.html) | HU-08.c3, HU-08.h1, HU-08.h6 | TK-16 |
| P-15 | Cerrando | [pagos/P-15.png](pagos/P-15.png) | [P-15.html](maquetas/pagos/P-15.html) | HU-08.h2 | TK-16 |
| P-16 | Cierre fallido | [pagos/P-16.png](pagos/P-16.png) | [P-16.html](maquetas/pagos/P-16.html) | HU-08.h3 | TK-16 |
| P-17 | Mesa ya cerrada en otra tablet | [pagos/P-17.png](pagos/P-17.png) | [P-17.html](maquetas/pagos/P-17.html) | HU-08.h4 | TK-16 |
| P-18 | Mesa cerrada | [pagos/P-18.png](pagos/P-18.png) | [P-18.html](maquetas/pagos/P-18.html) | HU-08.c4, HU-08.h5 | TK-16 |

**Qué tener en cuenta:**

- **P-10 y P-16:** el fallo se ve en la tarjeta, después de actualizar, con lo que la app encontró (DS-29). P-16 es la mesa 2, en la primera fila.
- **Avisos al pie:** son una franja al pie del contenido que achica la grilla (DS-29), como en P-06b, P-09, P-10b, P-11, P-17 y P-18, y en O-12.

## Hoja de componentes

| Imagen | HTML | Qué muestra |
|---|---|---|
| [componentes.png](componentes.png) | [componentes.html](maquetas/componentes.html) | Cada control de la sección 4 y cada pieza de la sección 5 de la guía, en todos sus estados, con las de la ampliación marcadas como tales. |

## Cobertura de los criterios, de TK-09 a TK-16

Cada criterio con algo visible apunta a una imagen. Los que no tienen imagen propia están en la sección 7.4 de la guía.

| Ticket | Criterio | Imagen |
|---|---|---|
| TK-09 | HU-02.c1 · Navegación principal | O-04 |
| TK-09 | HU-02.c2 · Una tarjeta por mesa ocupada | O-04 |
| TK-09 | HU-02.c3 · Pestañas "Pendientes" e "Ingresadas" | O-04, O-05 |
| TK-09 | HU-02.h1 · Una mesa que se ocupa | O-06 |
| TK-09 | HU-02.h2 · Una mesa sin pedidos en una pestaña | O-05, O-06, O-07 |
| TK-09 | HU-02.h6 · Corte de conexión | O-11 |
| TK-09 | HU-02.h7 · Aislamiento | O-04 |
| TK-09 | HU-02.h8 · El comensal cancela un pedido | Sin imagen propia (7.4) |
| TK-10 | HU-02.c4 · Datos de la tarjeta | O-08 |
| TK-10 | HU-02.c5 · Color según la demora | O-09 |
| TK-10 | HU-02.h3 · El cronómetro sigue con todo en "Ingresadas" | O-05 |
| TK-10 | HU-02.h4 · El cronómetro desaparece al saldar | O-10 |
| TK-10 | HU-02.h5 · Sin datos sensibles | O-08 |
| TK-12 | HU-04.c1 · Mandar a cocina | O-12, O-12b |
| TK-12 | HU-04.h1 · El envío a cocina falla | O-14 |
| TK-12 | HU-04.h2 · Envío a medias | O-15 |
| TK-12 | HU-04.h4 · Pedido que llega durante el envío | O-16 |
| TK-12 | HU-04.h5 · Doble toque | O-13 |
| TK-14 | HU-06.c1 · Una tarjeta por mesa activa | P-04 |
| TK-14 | HU-06.c2 · Ítem de una solicitud presencial | P-04 |
| TK-14 | HU-06.h1 · Tiempo de una solicitud | P-04 |
| TK-14 | HU-06.h3 · Con dos tablets: eliminación | Sin imagen propia (7.4) |
| TK-14 | HU-06.h4 · Solicitud resuelta por otra vía | P-04; sin imagen propia (7.4) |
| TK-14 | HU-06.h5 · Solicitud creada durante un corte | P-12 |
| TK-14 | HU-06.h6 · Sin datos sensibles | P-04 |
| TK-14 | HU-06.h7 · Solicitud sin comensal identificado | P-05 |
| TK-15 | HU-07.c1 · Diálogo de confirmación | P-07 |
| TK-15 | HU-07.c2 · Confirmar el pago | P-08, P-09 |
| TK-15 | HU-07.c3 · Eliminar una solicitud | P-06, P-06b |
| TK-15 | HU-07.h1 · Confirmar o eliminar falla | P-08b, P-10, P-10b; "Eliminar" que falla, sin imagen propia (7.4) |
| TK-15 | HU-07.h2 · La misma solicitud se confirma en las dos | P-11 |
| TK-15 | HU-07.h4 · Cancelar el diálogo | P-07 |
| TK-15 | HU-07.h5 · Solicitud sin comensal identificado | P-05 |
| TK-16 | HU-08.c1 · Botón "Cerrar mesa" | P-04 |
| TK-16 | HU-08.c2 · Confirmación de una mesa que pagó el total | P-13, P-13b |
| TK-16 | HU-08.c3 · Advertencia de saldo pendiente | P-14 |
| TK-16 | HU-08.c4 · La mesa deja de estar activa | P-18 |
| TK-16 | HU-08.h1 · Cancelar el diálogo | P-13, P-14 |
| TK-16 | HU-08.h2 · Doble toque | P-15 |
| TK-16 | HU-08.h3 · El cierre falla | P-16 |
| TK-16 | HU-08.h4 · Mesa ya cerrada en otra tablet | P-17 |
| TK-16 | HU-08.h5 · Solicitudes pendientes al cerrar | P-18 |
| TK-16 | HU-08.h6 · Montos en el diálogo | P-13, P-14 |
| TK-16 | HU-08.h7 · Diferencia por redondeo | P-13b |

### Criterios sin imagen propia

Son los de la sección 7.4 de la guía: HU-01.c3, HU-01.h3, HU-01.h4, HU-02.h8, HU-06.h3, HU-06.h4 y HU-07.h1 cuando falla "Eliminar". Cada uno se comprueba con una imagen de arriba, o no cambia nada a la vista.
