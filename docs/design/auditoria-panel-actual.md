# Auditoría UX/UI del panel de mozos actual

Hecha el 2026-11-30, en la conversación de diseño. Es el insumo de la guía del sistema de diseño (`sistema-de-diseno.md`).

## Fuente y método

- **Fuente:** las capturas de [`referencias/`](referencias/).
  - De 01 a 07 son maquetas: tienen marco de navegador con `www.url.com`.
  - 08 y 09 son capturas de la implementación.
  - 10 es el logo y 11 la paleta: Rojo Picante `#FF3345`, Blanco y Negro Nocturno.
- **Contra qué se compara:** el PRD (`docs/prd/tabbie-waiter-mvp.md`), HU-02 y la DoD de Frontend del repo.
- **Método:** M6 L2 y L3. Cada hallazgo cita la captura que lo demuestra. Antes de priorizar se clasifica cada línea en hecho, riesgo u opinión, y las opiniones salen de la lista con lo que habría que medir. El orden va primero por precedencia y, dentro de cada nivel, por daño dividido por radio.
- **Rebanadas:** Pagos (01, 02, 03, 05, 06 y 09), Órdenes (04, 07 y 08) y lo transversal (color, textos y formato).
- **Reversibilidad:** todos los hallazgos son cambios de UI, se deshacen con un revert y no tocan datos guardados. Ninguno necesita "una persona delante" más allá de la revisión normal.
- **Material:** el curso no tiene una lección de UX/UI. Lo de diseño sale de las pautas de Material 3 y de WCAG 2.2 (contraste AA de 4,5:1 para texto normal y 3:1 para texto grande, y áreas táctiles de 48 dp), no de una lección.

## Hechos

| ID | Hecho | Dónde se ve | Daño: qué se rompe y quién lo nota | Radio (contado) | Precedencia |
|---|---|---|---|---|---|
| H-01 | El rojo de marca `#FF3345` cumple **cinco roles a la vez**: identidad (barra lateral), acción primaria ("Confirmar Pago"), acción que cierra algo ("Cerrar mesa", "Eliminar"), iconos decorativos (persona, ticket, lápiz, papelera) y, según HU-02.c5, el estado de demora "rojo" y "rojo parpadeante" de la tarjeta. | 05, 06, 07 | El mozo no distingue una mesa demorada en una pantalla que ya es roja: el aviso más urgente del turno (RF-8) se pierde. | 5 roles: identidad, primaria, destructiva, iconos y demora | **Abarata H-02, H-04, H-10 y G-01.** Va primero. |
| H-02 | Texto blanco sobre `#FF3345`: **3,61:1**, por debajo del 4,5:1 de AA para texto normal. Los rótulos de los botones son de ~14-16 px y sin negrita. Los iconos rojos sobre la tarjeta gris `#F1F1F1` dan 3,2:1. | 01 a 09: todos los botones rojos | Se lee mal en una tablet a un brazo de distancia y en un salón iluminado. | Un token: el color de la superficie del botón primario | Depende de H-01. |
| H-03 | Las cabeceras de las mesas tienen un color fijo por mesa (Mesa 1 celeste, 2 verde, 3 amarillo y 4 rosa), igual en Órdenes y en Pagos, aunque la mesa no tenga pedidos (Mesa 4 en 06). HU-02.c5 dice que **la tarjeta cambia a amarillo y a rojo según la demora**. | 06, 07 | Si son colores de identidad, el amarillo y el rosa de identidad se confunden con los de demora. Si son de demora, el celeste y el verde no están en la regla. En los dos casos el mozo no puede leer el color sin aprendérselo. | 1 componente: la cabecera de la tarjeta de mesa | **Es una decisión (D-1) y precede a G-01.** |
| H-04 | "Cerrar mesa" tiene el mismo estilo que "Confirmar Pago" (botón rojo lleno, de lado a lado) y se repite al pie de cada columna. El diálogo de cierre **con saldo pendiente** usa el mismo botón "Confirmar" que el de la mesa saldada. | 01, 02, 05, 06 | Cerrar una mesa con saldo es la acción más cara del turno (M-3, conciliación), y visualmente es igual de fácil que confirmar un cobro. | 3 sitios: el botón del pie, el diálogo de mesa saldada y el diálogo con saldo | Depende de H-01, que tiene que dar un rol "destructivo" distinto del primario. |
| H-05 | La papelera para eliminar una solicitud de cobro es un icono de ~16 px pegado al título, sin confirmación (RNF-9 la excluye a propósito). El lápiz de la cabecera de Órdenes tiene el mismo tamaño. Los dos quedan por debajo de los 48 dp. | 05, 06, 07 | Un toque de más borra una solicitud de cobro **en todas las tablets** (RF-26) y no hay forma de deshacerlo. | 2 controles: papelera y lápiz | Ninguna. **Se parte** (ver el orden). |
| H-06 | Las dos acciones del pie de Órdenes son solo iconos: la campana (mandar a cocina, RF-13) y la mano con `$` (cobro manual, RF-17). El lápiz de la cabecera abre "Seleccionar productos que desea eliminar": el icono dice "editar" y la acción es **cancelar pedidos** (RF-14). | 04, 07 | "Mandar a cocina" es la acción más frecuente del turno. Un mozo nuevo, en una tablet compartida (RF-4), tiene que adivinar cuál es cuál. | 3 controles: campana, mano y lápiz | Depende de H-07, porque los rótulos necesitan el vocabulario. |
| H-07 | El vocabulario no coincide con el del PRD: "Editar orden" y "Eliminar" (el PRD dice cancelar pedidos, que quedan como "Cancelada por el restaurante"), "Pago solicitado" y "Confirmar Pago" (el PRD dice solicitud de cobro y confirmarla), "integrantes" (el PRD dice comensales) y la pestaña "Servidas", **que no existe en RF-6** (solo "Pendientes" e "Ingresadas"). Si "Eliminar" pasa a "Cancelar pedidos", choca con el botón "Cancelar" que cierra el diálogo. | 04, 05, 06, 07, 08 | El mozo, el PRD y el código hablan de cosas distintas. La colisión con "Cancelar" es un error de un toque. | 6 términos: orden/pedido, eliminar/cancelar, pago/cobro, integrantes/comensales, "Servidas" y "Cancelar" del diálogo | **Abarata H-06 y H-08.** Va primero. |
| H-08 | Ortografía y registro: "Confiramar pago" (03), "Aun no se ha solicitado ningun pago" sin tildes (05, 06), "Ordenes" (todas) y "Jamon" (07). El registro está mezclado: "¿Deseás cerrarla?" con vos (01), "¿Desea cerrarla de todas formas?" con usted (02) y "Selecciona… deseas" con tú (08). | 01, 02, 03, 05 a 08 | Poco daño funcional, pero la app parece descuidada y RNF-10 pide los textos en español. | 4 erratas y 3 diálogos con registros distintos | Depende de H-07: los textos se reescriben una sola vez. |
| H-09 | Los montos no tienen un formato único: "$1300.00 / $2000" (decimales en uno sí y en otro no), "$0 / $2000" sin decimales (01) y ningún separador de miles. | 01, 02, 05, 06, 07, 09 | Leer mal un monto al cobrar es justo lo que miden M-2 y M-3. | 5 sitios: pie de Pagos, diálogos de cierre, total de Órdenes, tarjeta de solicitud y diálogo de cobro manual | Ninguna: un solo formateador. Requiere D-5. |
| H-10 | El saldo **pendiente** va en verde en el pie de las columnas ("$2000.00 / $2000" en Mesa 4, que no pagó nada), y el mismo dato va en rojo en el diálogo de cierre con saldo (02). En el resto de la app el verde significa "todo bien" ("Pago confirmado"). | 02, 05, 06 | El mozo lee "verde" en una mesa que debe todo. | 2 sitios: pie de columna y diálogo de cierre | Depende de H-01, que fija los roles de éxito y de alerta. |
| H-11 | La maqueta y la implementación del mismo diálogo no coinciden: "Editar orden Mesa 1" contra "Editar pedido de la Mesa 5", secciones en minúscula contra MAYÚSCULAS, "Cancelar" con borde rojo contra borde gris, y la implementación muestra "Solicitado por", "Opciones" y "Nota", que la maqueta no tiene. | 04 contra 08 | No hay una fuente de verdad visual: un agente no sabe cuál copiar. | 2 pantallas comparables | Se resuelve con el sistema de diseño en código. Va junto con H-01. |
| H-12 | Pagos tiene dos variantes sin decidir. En 05 el botón va pegado a la tarjeta y "Pago confirmado" es una barra verde llena. En 06 hay un título "Pago solicitado", el botón es redondeado y "Pago confirmado" va en texto verde. | 05 contra 06 | El diseño no está cerrado: se implementa una y se rehace. | 1 componente: la tarjeta de solicitud | Ninguna. Es D-3. |

### Lo que el PRD pide y ninguna captura tiene

Estos también son hechos: el requisito existe y la pantalla no lo tiene. No se priorizan contra los de arriba, porque se diseñan al hacer cada pantalla, pero el diseño no está completo sin ellos.

| ID | Falta | Requisito | Prioridad del PRD |
|---|---|---|---|
| G-01 | Cronómetro y color de la tarjeta según la demora | RF-8, HU-02.c5 | Must |
| G-02 | En Órdenes: lo pagado, el tiempo que lleva ocupada y el pedido de ayuda (07 solo tiene integrantes y total) | RF-7 | Must |
| G-03 | Aviso de pedido confirmado con el número de mesa | RF-10 | Must |
| G-04 | Aviso sin conexión y recuperación | RNF-4, DoD de Frontend | Must |
| G-05 | Solicitud de MercadoPago visible pero no confirmable, y solicitud sin comensal que explica que hay que usar el cobro manual (en 05 y 06 todas tienen "Confirmar Pago") | RF-24, RF-25 | Must |
| G-06 | "Pago manual" en la lista de cobros de la mesa | RF-23 | Must |
| G-07 | Campo de propina en el cobro manual (09 dice "sin propina" y no lo tiene) | RF-17 | Must |
| G-08 | Pedido con algo cobrado: aparece deshabilitado y explica por qué no se cancela | RF-15 | Must |
| G-09 | Estados de carga y de error (solo hay vacío, en Mesa 4 de 05 y 06), y Órdenes sin vacío | DoD de Frontend | Must |
| G-10 | Pedido de ayuda con "Atendido", en Órdenes y en Pagos | RF-16 | Should |
| G-11 | Cerrar sesión e impresora virtual: la barra lateral no tiene ninguna de las dos | RF-4, RF-32 | Should |

## Riesgos

| ID | Riesgo | Cuelga de |
|---|---|---|
| R-01 | Cada columna mide ~260 px y en 1280 px entran 4 mesas. Con más mesas ocupadas hay que desplazar en horizontal, y la mesa más demorada puede quedar fuera de la vista. El orden de las columnas además cambia entre pantallas: 2, 3, 1, 4 en Pagos (06) y 1, 2, 3, 4 en Órdenes (07), sin un criterio a la vista. | H-03, G-01 |

## Orden

Primero por precedencia. Dentro de cada nivel, por daño dividido por radio.

| Puesto | Qué | Por qué ahí |
|---|---|---|
| 1 | **H-01 + D-1:** roles de color del tema (identidad, primaria, destructiva, éxito, alerta, demora 1, demora 2 y demora 3) | Desbloquea H-02, H-04, H-10 y el cronómetro (G-01). Un solo sitio: el tema. |
| 2 | **H-07 + D-4:** glosario de la UI (términos del PRD, registro elegido y "Volver" en lugar de "Cancelar" para cerrar diálogos) | Desbloquea H-06 y H-08. Un solo archivo de textos. |
| 3 | **H-05, contención:** papelera y lápiz con área táctil de 48 dp, separados del título | Daño alto y radio 2. Sobrevive a cualquier decisión sobre deshacer. |
| 4 | **H-02:** contraste del primario | Daño alto y radio 1 (un token), una vez fijado H-01. |
| 5 | **H-10:** el pendiente en el color de alerta, no en el de éxito | Radio 2. |
| 6 | **H-04:** "Cerrar mesa" como acción secundaria, y el diálogo con saldo con un botón destructivo y el saldo destacado | Radio 3. |
| 7 | **H-09:** un solo formateador de montos | Radio 5, un solo arreglo. |
| 8 | **H-06:** rótulos en las acciones de Órdenes | Radio 3. Usa el glosario. |
| 9 | **H-08:** textos reescritos | Sale casi solo del glosario. |
| 10 | **H-11 y H-12:** el sistema de diseño en código como fuente de verdad, y la variante de Pagos | Se cierran al hacer los componentes base. |
| ~~11~~ | ~~**H-05, arreglo:** "Deshacer" durante unos segundos después de eliminar una solicitud~~ | Descartado por el humano (D-6 = b, 2026-11-30). |

## Opiniones: fuera de la lista, con lo que habría que medir

| Opinión | Qué medir para que entre |
|---|---|
| Cambiar las columnas por una grilla de mesas con un panel de detalle (lista y detalle de Material 3). | Cuántas mesas ocupadas a la vez hay en un turno real (dato de Tabbie, o el simulador con una carga realista) y cuánto tarda el mozo en encontrar la mesa más demorada con cada diseño. |
| Letra más grande para leer a distancia. | Dónde está la tablet durante el turno: fija en el mostrador o en la mano. |
| Tema oscuro con Negro Nocturno. | La luz del salón durante el turno. Hoy no hay ningún dato que lo pida. |

## Decisiones del humano (2026-11-30)

| ID | Decisión | Lo que decidió el humano | Qué queda |
|---|---|---|---|
| D-1 | ¿Qué significa el color de la cabecera de la mesa? | **No significa nada:** solo diferencia las mesas. A puede proponer algo mejor. | Propuesta P-1. |
| D-2 | ¿Cómo se arregla el contraste del rojo? | **Una escala de rojos a partir de `#FF3345`**, cada uno con el contraste que pide su uso. | Propuesta P-2. |
| D-3 | ¿Qué variante de Pagos queda? | **06 es la actual.** A puede proponer una nueva. | Propuesta P-3. |
| D-4 | ¿Qué registro usa la app? | **Tú.** | Los textos se reescriben con el glosario (H-07 y H-08). |
| D-5 | ¿Qué moneda y qué formato? | **Peso uruguayo.** | Formato en P-4. |
| D-6 | ¿Eliminar una solicitud se puede deshacer? | **No (b):** solo la contención de H-05. | El arreglo de H-05 (puesto 11 del orden) sale de la lista. |

## Propuestas de A sobre las decisiones

Son propuestas hasta que el humano las acepte. Los contrastes están calculados con la fórmula de WCAG 2.2.

### P-1 · La cabecera muestra la demora, y la mesa se reconoce por su número

Como el color de la cabecera no significa nada (D-1), se saca, y la cabecera queda libre para lo único que el PRD le pide: la demora (RF-8 y HU-02.c5). Con eso se cierran H-03 y G-01 a la vez.

- **Para diferenciar las mesas** basta el número grande ("Mesa 2", en 22 sp y negrita), la tarjeta blanca sobre el fondo gris y el espacio entre columnas.
- **Cada nivel de demora tiene color, texto e icono**, para que no dependa solo del color (WCAG 1.4.1):

| Nivel | Cabecera | Cronómetro |
|---|---|---|
| En tiempo (antes del primer umbral) | Gris `#F4F4F5`, texto Negro Nocturno | Píldora gris con `mm:ss` |
| Primer umbral | Amarillo `#FFE08A`, texto Negro Nocturno (12,8:1) | Píldora amarilla con icono de reloj |
| Segundo umbral | Rojo 100 `#FFDBDE`, texto Rojo 800 (6,4:1) | Píldora Rojo 700 con texto blanco |
| Tercer umbral | Rojo 700 `#C6101F`, texto blanco (6,0:1) | Igual, y la cabecera parpadea |

- **Mismo orden en las dos pantallas:** por número de mesa, ascendente. Ordenar por demora haría saltar las columnas mientras corre el tiempo, y el mozo se acostumbra a dónde está cada mesa. Con esto se cierra la segunda parte de R-01.

### P-2 · Escala de rojos y su rol

Tono de `#FF3345`: hsl(355°, 100 %, 60 %). El 600 está ajustado a mano para que llegue a 4,5:1 con blanco.

| Paso | Hex | Con blanco | Con Negro Nocturno | Rol |
|---|---|---|---|---|
| 50 | `#FFF0F1` | 1,1 | 14,9 | Fondo de un aviso de error |
| 100 | `#FFDBDE` | 1,3 | 12,9 | Cabecera en el segundo umbral y elemento seleccionado |
| 200 | `#FFB8BE` | 1,6 | 10,1 | Borde de un aviso de error |
| 300 | `#FF8A93` | 2,3 | 7,3 | Sin uso por ahora |
| 400 | `#FF5C69` | 3,0 | 5,5 | Sin uso por ahora |
| **500** | **`#FF3345`** | **3,6** | 4,6 | **Marca:** logo, indicador de pestaña activa, anillo de foco y textos grandes (desde 24 px, o desde 18,66 px en negrita). Pasa el 3:1 de los iconos y bordes sobre blanco. **Nunca lleva texto chico encima.** |
| 600 | `#DE1428` | 5,0 | 3,7 | **Botón primario** y barra lateral, con texto blanco |
| 700 | `#C6101F` | 6,0 | 2,8 | Botón primario presionado, texto y borde de las acciones destructivas, saldo pendiente y cabecera en el tercer umbral |
| 800 | `#A00D19` | 8,2 | 2,0 | Botón que confirma algo destructivo (cerrar una mesa con saldo) y texto sobre Rojo 50 o 100 |
| 900 | `#730D15` | 11,7 | 1,4 | Sin uso por ahora |

Colores que no son rojos:

| Rol | Hex | Contraste |
|---|---|---|
| Texto principal | Negro Nocturno `#1D1F23` | 16,5:1 sobre blanco |
| Texto secundario e iconos decorativos | `#5C5F66` | 6,4:1 sobre blanco y 5,8:1 sobre `#F4F4F5` |
| Éxito ("Cobro confirmado") | `#1F7A3D` | 5,4:1 sobre blanco |
| Fondos | Blanco y `#F4F4F5` | — |

Con esto el rojo deja de cumplir cinco roles (H-01). Los iconos decorativos pasan a gris, y el saldo pendiente pasa de verde a Rojo 700 (H-10).

### P-3 · Pagos, a partir de la 06

- **Pie de la columna:** una barra de progreso con "Pagado $ 700,00 de $ 2.000,00" y, debajo, "Pendiente $ 1.300,00" en Rojo 700. Si no queda nada pendiente, "Saldada" en verde. "Cerrar mesa" pasa a botón con borde (secundario), no relleno (H-04).
- **Tarjeta de solicitud de cobro:**
  - el comensal, el monto y una etiqueta del medio (Efectivo, POS o MercadoPago);
  - el botón primario "Confirmar cobro" en Rojo 600;
  - la papelera como botón de icono de 48 dp arriba a la derecha, separada del título y con `contentDescription` "Eliminar solicitud" (contención de H-05).
- **Variantes de la tarjeta:**
  - **MercadoPago:** sin botón, con la línea "Se cobra por MercadoPago" (RF-24).
  - **Sin comensal:** el botón queda deshabilitado, con la explicación "Regístralo como cobro manual y después elimina esta solicitud" (RF-25).
- **Cobros registrados:** filas compactas ("Cobro confirmado · Efectivo · $ 500,00" o "Pago manual · $ 300,00"), sin tarjeta, debajo de las solicitudes (RF-23).
- **Cobro manual:** también se puede abrir desde el pie de Pagos, con el texto "Registrar cobro manual". Es una acción de cobro, y hoy solo se llega a ella desde un icono sin texto en Órdenes (H-06).
- **Diálogo para cerrar una mesa con saldo:** título "¿Cerrar la mesa 2 con saldo pendiente?", el saldo en grande y en Rojo 700, el botón "Cerrar con saldo" en Rojo 800 y "Volver" con borde. La mesa saldada usa el diálogo normal, con "Cerrar mesa" en Rojo 600.

### P-4 · Formato del peso uruguayo

- **Siempre** `$ 1.300,00`: símbolo `$`, un espacio, punto para los miles, coma para los decimales y **siempre dos decimales**. Esconder los centavos cuando son cero haría que la misma columna mezcle formatos (H-09), y la conciliación (M-3) trabaja al centésimo.
- Un solo formateador en el código para todos los montos (los 5 sitios de H-09). El símbolo `$U` solo se usa si la app llega a mostrar montos en otra moneda.
