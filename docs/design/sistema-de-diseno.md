# Sistema de diseño · Tabbie Waiter App

> La única fuente de las reglas visuales de la app: color, tipografía, medidas, controles, piezas propias, montos, textos y la lista de pantallas y estados que dibujan las maquetas de `docs/design/` (DP-105).
>
> - **Tokens:** los valores están en [`tokens.css`](tokens.css), con los mismos nombres. Una maqueta no usa un color ni una medida que no esté ahí.
> - **Base:** la [auditoría del panel actual](auditoria-panel-actual.md), que se cita por ID (H-NN, G-NN, R-NN, D-N, P-N) y no se repite.
> - **Palabra final:** la tienen los criterios de las historias, que los changes de OpenSpec copian tal cual (DP-08). Cuando la auditoría o una propuesta dice otra cosa, la guía sigue al criterio, y lo dice.

**Referencias:** las mismas que en los ADRs. Los IDs RF-n, RNF-n, HU-nn, TK-NN y DP-NN son los del PRD, del backlog y de los tickets. Los DS-n son las decisiones de esta guía (sección 0).

## 0. Decisiones de esta guía (2026-11-30)

Las tomó la IA con la opción recomendada, o con la que menos contradice los tickets y las decisiones del backlog, por delegación del humano.

| ID | Decisión | Por qué |
|---|---|---|
| DS-1 | Las medidas van en dp y en sp, y se diseña sobre un **lienzo de 960 × 600 dp**. | El AVD mínimo (1280 × 800 px, densidad 213) mide 961 × 601 dp ([android/CLAUDE.md](../../android/CLAUDE.md), "La tablet"). Una guía en px "de 1280 de ancho" no entra en la tablet mínima. |
| DS-2 | Las mesas van en una **grilla de tarjetas con desplazamiento vertical**, no en columnas con desplazamiento horizontal. Igual en "Órdenes" y en "Pagos". | La DoD de TK-09 pide seis mesas sin desplazamiento horizontal, y RNF-10 lo pide en todas las pantallas. Cierra R-01. |
| DS-3 | La tipografía es **Roboto**, la del sistema, con cifras tabulares en los montos y en el cronómetro. | No agrega archivos a la app. Con cifras tabulares, los números no saltan mientras el cronómetro cuenta. |
| DS-4 | La **barra lateral es blanca**. El ítem activo va en gris, con una marca de Rojo 500. Rojo 100 queda solo para la demora. | Una franja roja grande compite con el rojo de la demora (H-01). En P-2, Rojo 100 tenía dos roles. |
| DS-5 | Los botones de la solicitud dicen **"Confirmar pago"** y **"Eliminar"**, con texto visible. | Son los textos literales de HU-06.c2, HU-07 y HU-13.h3. P-3 proponía "Confirmar cobro" y una papelera sola, sin texto. |
| DS-6 | En la solicitud sin comensal, **"Confirmar pago" queda deshabilitado y la explicación está siempre a la vista** (P-3). | Cumple RF-25 sin gastar un toque. HU-07.h5 se sigue comprobando: si el mozo toca el botón, no pasa nada, lo pagado no cambia y la explicación está a la vista. |
| DS-7 | "Registrar cobro" está **solo en la tarjeta de "Órdenes"** (HU-05.c1). No se suma al pie de "Pagos". | El backlog lo ubica ahí ("Navegación principal y ubicación de las acciones"). La explicación de RF-25 dice dónde encontrarlo. |
| DS-8 | El aviso sin conexión **no deshabilita las acciones**: una acción que falla muestra su error normal. | Ningún criterio pide deshabilitarlas, y el Monitor de conexión es de TK-06 (0006). |
| DS-9 | La solicitud de MercadoPago **no tiene "Confirmar pago" pero sí "Eliminar"**. | HU-13.c3 y HU-13.h3. P-3 la dejaba sin ningún botón. |
| DS-10 | Un cobro registrado se marca con la etiqueta **"Pagado"**. El manual dice **"Pago manual"**. | HU-07.c2, HU-13.c1 ("marcados como pagados") y RF-23. P-3 decía "Cobro confirmado". |
| DS-11 | Los diálogos se cierran con **"Volver"**. La acción de HU-12 se llama **"Cancelar pedidos"**. | Así "Cancelar" nombra una sola cosa: la de RF-14 (H-07). |
| DS-12 | Los colores que marcan un estado (amarillo, verde y los rojos de la demora) **no se usan en etiquetas ni en adornos**. Las etiquetas de medio de pago son neutras. | En las capturas, el amarillo de "POS" y el verde de "Efectivo" (06) se confunden con la demora y con el éxito (H-01, H-10). |
| DS-13 | El pedido de ayuda es una **píldora oscura "Pide ayuda"**. Con HU-10 se le suma al lado el botón "Atendido", y tocar la píldora hace lo mismo. | La píldora es llamativa sin usar el rojo ni el amarillo de la demora. Cumple HU-10.c2 ("toca el ícono") y RF-16 (la acción "Atendido"). |
| DS-14 | El tercer umbral **alterna entre Rojo 700 y Rojo 800 una vez por segundo**, en lugar de prenderse y apagarse. | Cumple el "rojo parpadeante" de HU-02.c5. Los dos rojos tienen casi la misma luminancia, así que no es un destello (WCAG 2.3.1), y el texto blanco se lee igual en los dos. |

**Agregadas al dibujar las maquetas (`1·P5`, 2026-12-08):** la guía no fijaba estos datos, y las maquetas los necesitan para ser exactas. No agregan colores: solo dos medidas, `--casilla` y `--radio-casilla`.

| ID | Decisión | Por qué |
|---|---|---|
| DS-15 | La **fila de cobro va en dos líneas**: arriba el comensal y el monto; abajo "Pagado" y el medio de pago (sección 5.6). | En una línea no entra en la columna de 275 dp: las dos etiquetas y el monto ocupan unos 244 de los 251 dp útiles, y el nombre no tiene lugar ni cortándolo. |
| DS-16 | La **casilla** de "Cancelar pedidos" es un cuadro de 20 dp con radio de 4 dp: sin marcar, con borde Gris 500 de 2 dp; marcada, Rojo 600 con la tilde blanca; deshabilitada, Gris 200 sin borde (sección 5.1). | La guía la nombraba sin dibujo. Usa pares que ya pasan: borde Gris 500 (4,48:1) y blanco sobre Rojo 600 (4,96:1). |
| DS-17 | **Iconos sin nombre:** "Órdenes" usa `receipt_long`, "Pagos" `payments`, "Impresora" `print` y "Cerrar sesión" `logout`. El icono de un estado vacío es el de su sección en la barra (sección 4.11). | La barra y los vacíos pedían un icono sin decir cuál. Repetir el de la barra liga el vacío con su pantalla. |
| DS-18 | **Inicio de sesión:** el logo es solo el dibujo, en Rojo 500 y sin el disco blanco; "Tabbie Mozo" va en `--texto-titulo`, y el subtítulo en `--texto-cuerpo` Gris 600. Las dos columnas se separan 32 dp, y el aviso de error va dentro de la tarjeta, entre el subtítulo y los campos (sección 7.1). | La sección 7.1 daba las piezas sin su estilo. El dibujo del logo es `referencias/10-logo.png` sin el fondo, que en la app ya es la superficie. |

**Agregadas al dibujar "Órdenes" y "Pagos" (`1·P6`, 2026-12-08):** tampoco agregan colores. La única medida nueva es `--pausa-toques` (DS-30). El aviso al pie ocupa el ancho del contenido (DS-29), así que no tiene ancho máximo.

| ID | Decisión | Por qué |
|---|---|---|
| DS-19 | Arriba del contenido de "Órdenes" va una **franja blanca** de 48 dp, de lado a lado, con un divisor Gris 200 debajo y las pestañas a la izquierda, y la grilla empieza 16 dp más abajo. "Pagos" no tiene pestañas ni franja: la grilla empieza en el margen de arriba (sección 1.2). | La sección 1.2 daba la altura de las pestañas, pero no su fondo ni su borde. |
| DS-20 | **"Mandar a cocina" terminado** se avisa al pie: "Pedidos de la mesa %d mandados a cocina.". Lo mismo con la revisión previa sin nada para mandar: "La mesa %d ya no tiene pedidos para mandar a cocina." (secciones 4.10, 5.1 y 6.3). | Sin pedidos confirmados, la mesa sale de "Pendientes" (HU-02.h2), y un aviso en la tarjeta no tiene dónde quedar. Es la regla de la sección 4.10 para lo que ya no está. |
| DS-21 | Todas las tarjetas del **tercer nivel alternan en fase**, con un solo reloj (sección 5.2). Por eso O-09 dibuja la misma mesa dos veces, una por fase. | Sin esta regla, una grilla con varias mesas en rojo parpadea desordenada. |
| DS-22 | El **velo** de un diálogo cubre toda la pantalla, barra lateral incluida (sección 4.8). | La guía decía "el velo detrás" sin decir hasta dónde llega. |
| DS-23 | Cuando un estado necesita **dos imágenes**, la segunda lleva el ID con una `b`: O-12b, P-06b, P-08b, P-10b y P-13b (sección 7). | Hay una sola barra lateral: "al lado, la misma tarjeta después" no podía mostrar la insignia antes y después. |
| DS-24 | La **tarjeta de "Órdenes" es compacta**: los montos van en una línea, "Pagado $ 2.000,00 de $ 5.000,00", como en el pie de "Pagos", y las opciones de un pedido van en una sola línea debajo, separadas por " · " (sección 5.1). | La DoD de TK-09 pide "Órdenes" completa con seis mesas: las seis en la grilla de 3 columnas, sin desplazamiento horizontal, con la primera fila entera y, de la segunda, el número y la demora de cada mesa a la vista (DP-104). Con un rótulo y un monto por renglón y una opción por línea, la segunda fila no asomaba en los 600 dp. El resto de la segunda fila sigue con desplazamiento vertical (DS-2). |
| DS-25 | La **franja de atención**, una píldora arriba de la grilla por cada mesa con demora grave o que pide ayuda, **no entra en el lote 1**: queda como propuesta (sección 9.1), y ni TK-10 ni TK-14 la hacen (DP-103). | Ningún criterio la pide, y un ticket no tiene criterios propios: su scenario sería un criterio inventado (DP-08). En "Pagos" además contradice "igual que en el panel actual" (backlog, "Navegación principal y ubicación de las acciones"). |
| DS-26 | En el lote 1, la **explicación de la solicitud sin comensal** no nombra "Registrar cobro": "Registra el monto como cobro manual y después elimina esta solicitud." Con HU-05 suma dónde está el botón (sección 6.3). | En el lote 1 la app no tiene "Registrar cobro" (TK-15, "No incluye"): el texto no puede mandar a un botón que no existe. HU-07.h5 pide decir que se registre como cobro manual, y eso se mantiene. |
| DS-27 | Una **mesa con total $ 0,00 no se muestra "Saldada"**: en "Pagos" el pie dice "Sin consumo", sin barra, y en "Órdenes" el renglón de los montos dice lo mismo. "Cerrar mesa" sigue, y su diálogo es el de la mesa que pagó el total: dice "La mesa pagó el total." y suma debajo "Sin consumo." (secciones 5.1, 5.4 y 6.3). | La regla de saldada (TK-10 y TK-16) se cumple con $ 0,00 de $ 0,00, y una mesa recién ocupada se veía igual que una cobrada, con la barra llena. El diálogo no cambia el texto de HU-08.c2: solo le suma por qué no hubo nada que cobrar. |
| DS-28 | **Inicio de sesión:** debajo de "Entrar" deshabilitado va el porqué, "Escribe tu email y tu contraseña para entrar.", y la tarjeta queda anclada a 48 dp del borde de arriba: un aviso la alarga hacia abajo, sin moverla (sección 7.1). | La sección 4.1 pide el porqué de todo botón deshabilitado. Centrada, la tarjeta saltaba hacia arriba cuando aparecía el aviso. Con 48 dp, la más alta (I-06) termina en 524 dp, dentro de los 528 útiles (sección 1.1). |
| DS-29 | **Avisos de resultado:** el fallo de una acción de "Pagos" va en la tarjeta, como en "Órdenes", y dice lo que la app encontró al actualizar ("…y la solicitud sigue pendiente. Puedes volver a intentar."). Un aviso de error en la tarjeta queda hasta la próxima acción sobre esa tarjeta. El aviso al pie es una franja al pie del contenido, que achica la grilla y no tapa nada, y nombra la mesa y, si hay, el comensal (secciones 4.10 y 6.3). | Al pie, el error se iba a los 6 s sin decir el resultado, y el mozo podía volver a tocar sin saber si el cobro había pasado (M-2). Flotando sobre la grilla, el aviso tapaba "Eliminar" y saldos. Y "Pago confirmado." no decía de qué mesa, aunque "Mesa 2 cerrada." sí. |
| DS-30 | **Reacomodo:** cuando una solicitud o una mesa sale, lo que sigue se desliza a su lugar en `--transicion`, y la grilla no acepta toques mientras se mueve ni durante `--pausa-toques` (300 ms) después (sección 1.2). | "Eliminar" no pide confirmación (HU-07.c3), y un toque pensado para una tarjeta podía caer en la que se corrió a su lugar. |
| DS-31 | **Diálogos de "Pagos":** "Confirmar pago" lleva la mesa en el título ("¿Confirmar el pago de la mesa 1?"), el par "Total con propina" y, debajo de los pares, "A lo pagado de la mesa se suma el monto, sin la propina.". El de cierre avisa las solicitudes sin confirmar, que se descartan al cerrar (sección 6.3). | HU-07.c1 pide el monto y la propina, pero no dice de qué mesa es ni cuánto paga el comensal en total. Sin la línea de abajo, el total con propina se podía leer como lo que sube en la mesa, y HU-07.c2 dice que sube sin la propina. Al cerrar, una solicitud por el mismo monto que el saldo puede ser justamente el cobro que falta. |

## 1. Lienzo, unidades y grilla

### 1.1 Lienzo y unidades

- **Unidades:** las medidas van en dp y los textos en sp. En las maquetas y en `tokens.css`, 1 px = 1 dp = 1 sp.
- **Lienzo mínimo:** 960 × 600 dp, en horizontal (RNF-10; DS-1). Con las barras del sistema visibles, el alto útil baja a unos **528 dp**: ninguna acción ni dato de una pantalla puede quedar debajo de ese alto sin desplazamiento vertical.
- **Referencia:** 1920 × 1200 px. A 240 dpi son 1280 × 800 dp, y en ese tamaño entra una columna más. La referencia no cambia ninguna regla.
- **Tema:** solo claro. El tema oscuro es una opinión de la auditoría, sin un dato que lo pida.

### 1.2 Estructura de la operación

| Zona | Medida | Token |
|---|---|---|
| Barra lateral, a la izquierda y de alto completo | 80 dp de ancho | `--ancho-barra-lateral` |
| Aviso sin conexión, arriba del contenido, solo mientras hay un corte | 48 dp de alto | `--alto-control` |
| Margen del contenido | 16 dp | `--espacio-4` |
| Franja de arriba, solo en "Órdenes": las pestañas (DS-19) | 48 dp de alto | `--alto-control` |
| Grilla de mesas | Columnas de 264 dp como mínimo, separadas 12 dp | `--ancho-minimo-tarjeta`, `--espacio-3` |
| Aviso al pie, abajo del contenido, solo mientras se ve (DS-29) | 48 dp de alto como mínimo | `--alto-control` |

- **Columnas:** con 960 dp entran **3 columnas de unos 275 dp**: 960 − 80 − 2 × 16 = 848 dp. Con 1280 dp entran 4.
- **Orden:** por número de mesa, ascendente, de izquierda a derecha y de arriba abajo (P-1). El orden no cambia con la demora.
- **Altura:** cada tarjeta mide lo que su contenido, y las tarjetas de una fila se alinean arriba. El desplazamiento es solo vertical, de toda la grilla.
- **Seis mesas** (DoD de TK-09) son dos filas de tres, sin desplazamiento horizontal: la primera entra entera y de la segunda asoman el número y la demora de cada mesa. El resto de la segunda fila se ve con desplazamiento vertical (DS-24, DP-104).
- **Reacomodo** (DS-30): cuando una solicitud o una mesa sale, lo que sigue se desliza a su lugar en `--transicion`. La grilla no acepta toques mientras se mueve, ni durante `--pausa-toques` después.

## 2. Color

Los contrastes están calculados con la fórmula de WCAG 2.2. Los umbrales son AA: **4,5:1 para texto normal**, y **3:1 para texto grande, iconos y bordes que identifican un control**. Es texto grande el de 24 sp o más, y el de 19 sp o más en negrita.

### 2.1 Escala de rojos (D-2, P-2)

| Paso | Hex | Token | Con blanco | Rol |
|---|---|---|---|---|
| 50 | `#FFF0F1` | `--rojo-50` | 1,11 | Fondo de un aviso de error y fondo del destructivo presionado. |
| 100 | `#FFDBDE` | `--rojo-100` | 1,28 | Solo la cabecera de la mesa en el segundo umbral (DS-4). |
| 500 | `#FF3345` | `--rojo-500` | 3,61 | **Marca:** el logo, el indicador de la pestaña activa, la marca del ítem activo de la barra y el anillo de foco. **Nunca lleva texto ni es texto.** |
| 600 | `#DE1428` | `--rojo-600` | 4,96 | Botón primario e insignia, con texto blanco. |
| 700 | `#C6101F` | `--rojo-700` | 6,01 | Primario presionado. Texto, icono y borde de las acciones destructivas. Saldo pendiente y texto de error. Cabecera del tercer umbral y píldora del segundo. |
| 800 | `#A00D19` | `--rojo-800` | 8,18 | Botón que confirma un cierre con saldo. Fase alterna del tercer umbral, texto de la píldora del tercer umbral y texto sobre Rojo 50. |
| 900 | `#730D15` | `--rojo-900` | 11,68 | El botón de Rojo 800, presionado. |

**Fuera de la escala:**
- **200 (borde del aviso de error, en P-2):** con blanco da 1,63:1, y un borde que tiene que verse pide 3:1. El aviso se reconoce por su fondo y su icono, así que no lleva borde.
- **300 y 400:** no tienen rol.

**Recálculo:**
- Los valores de P-2 se confirman, salvo dos:
  - **Rojo 600 con Negro Nocturno da 3,33:1,** no 3,7. Es un par que no se usa.
  - **Rojo 600 sobre Gris 100 da 4,51:1.** Alcanza para el borde de un botón, pero no para un texto de Rojo 600 sobre ese fondo, que la guía no usa.

### 2.2 Neutros, éxito y demora

| Hex | Token | Rol |
|---|---|---|
| `#1D1F23` | `--negro-nocturno` | Texto principal, superficie inversa (avisos y píldora de ayuda) y borde del campo con foco. |
| `#5C5F66` | `--gris-600` | Texto secundario, iconos de los estados vacíos y texto de los controles deshabilitados. |
| `#74777F` | `--gris-500` | Borde de los controles: campos, botones secundarios y etiquetas. |
| `#E4E4E7` | `--gris-200` | Fondo del seleccionado, fondo del deshabilitado, divisores y fondo de la barra de progreso. |
| `#F4F4F5` | `--gris-100` | Fondo de la app, grupos dentro de una tarjeta, cabecera neutra y secundario presionado. |
| `#FFFFFF` | `--blanco` | Superficie de tarjetas, diálogos y barra lateral, y texto sobre color. |
| `#1F7A3D` | `--verde-700` | Éxito: "Saldada", la etiqueta "Pagado", lo pagado en la barra de progreso y el aviso de éxito. |
| `#E6F4EA` | `--verde-50` | Fondo de la etiqueta "Pagado" y del aviso de éxito. |
| `#FFE08A` | `--amarillo-200` | Solo la cabecera de la mesa en el primer umbral (DS-12). |

### 2.3 Roles

Las pantallas usan los tokens de rol, no los de la escala.

| Token de rol | Valor | Para qué |
|---|---|---|
| `--color-texto` | Negro Nocturno | Todo el texto principal. |
| `--color-texto-secundario` | Gris 600 | Metadatos, opciones de un pedido, ayudas de un campo y textos de los estados. |
| `--color-texto-sobre-color` | Blanco | Texto e iconos sobre el primario, el destructivo lleno, la insignia, la cabecera del tercer umbral, la píldora del segundo y la superficie inversa. |
| `--color-texto-pendiente` | Rojo 700 | El saldo pendiente: pie de "Pagos" y diálogo de cierre (H-10). |
| `--color-texto-exito` | Verde 700 | "Saldada", la etiqueta "Pagado" y el icono del aviso de éxito. |
| `--color-texto-error` | Rojo 700 | El texto de error de un campo y el icono de error. |
| `--color-texto-sobre-rojo-claro` | Rojo 800 | Texto sobre Rojo 50: el rótulo del aviso de saldo en el diálogo de cierre. |
| `--color-fondo` | Gris 100 | El fondo de las pantallas, detrás de las tarjetas. |
| `--color-superficie` | Blanco | Tarjetas, diálogos, barra lateral y campos. |
| `--color-superficie-agrupada` | Gris 100 | Bloques dentro de una tarjeta: un grupo de pedidos por categoría o una solicitud de cobro. |
| `--color-superficie-inversa` | Negro Nocturno | El aviso sin conexión, el aviso al pie y la píldora "Pide ayuda". |
| `--color-seleccion` | Gris 200 | El ítem activo de la barra lateral y el botón de icono presionado. |
| `--color-velo` | Negro Nocturno al 50 % | Detrás de un diálogo. |
| `--color-borde-control` | Gris 500 | El borde de campos, botones secundarios y etiquetas. |
| `--color-borde-foco` | Negro Nocturno | El borde de 2 dp de un campo con foco. No es rojo, para que no se lea como error. |
| `--color-divisor` | Gris 200 | Líneas que separan zonas. Son decorativas, por eso no piden contraste. |
| `--color-marca` | Rojo 500 | El logo, el indicador de la pestaña activa y del ítem activo de la barra, y el anillo de foco de teclado, de 2 dp. |
| `--color-primario` | Rojo 600 | El botón primario. |
| `--color-primario-presionado` | Rojo 700 | El botón primario, presionado. |
| `--color-destructivo` | Rojo 700 | El texto, el icono y el borde de los botones destructivos con borde y de texto. |
| `--color-destructivo-presionado-fondo` | Rojo 50 | El fondo de esos botones, presionados. |
| `--color-destructivo-lleno` | Rojo 800 | "Cerrar con saldo" y "Cancelar N pedidos". |
| `--color-destructivo-lleno-presionado` | Rojo 900 | Esos dos, presionados. |
| `--color-secundario-presionado` | Gris 100 | El botón secundario, presionado. |
| `--color-deshabilitado-fondo` | Gris 200 | El fondo de un botón lleno deshabilitado. |
| `--color-deshabilitado-texto` | Gris 600 | El texto y el icono de cualquier control deshabilitado. |
| `--color-error-fondo` | Rojo 50 | El fondo de un aviso de error en una tarjeta o en el inicio de sesión, y el del aviso de saldo en el diálogo de cierre. |
| `--color-exito-fondo` | Verde 50 | El fondo del aviso de éxito en una tarjeta y de la etiqueta "Pagado". |
| `--color-insignia` | Rojo 600 | El número sobre "Pagos" y, en la ampliación, sobre "Órdenes" y "Pendientes". |
| `--color-demora-0-cabecera` | Gris 100 | La cabecera sin demora, o sin cronómetro (sección 5.2). |
| `--color-demora-1-cabecera` | Amarillo 200 | La cabecera en el primer umbral. |
| `--color-demora-2-cabecera` | Rojo 100 | La cabecera en el segundo umbral. |
| `--color-demora-2-pildora` | Rojo 700 | La píldora del cronómetro en el segundo umbral. |
| `--color-demora-3-cabecera` | Rojo 700 | La cabecera en el tercer umbral. |
| `--color-demora-3-cabecera-alterna` | Rojo 800 | La fase alterna del parpadeo del tercer umbral (DS-14). |
| `--color-demora-3-texto-pildora` | Rojo 800 | El texto y el icono de la píldora blanca del tercer umbral. |

### 2.4 Pares permitidos

Un par que no está en esta tabla no se usa. Todos pasan AA, también los de los controles deshabilitados.

**Texto sobre fondo** (umbral 4,5:1, salvo que se diga otra cosa):

| Texto | Fondo | Contraste | Dónde |
|---|---|---|---|
| Negro Nocturno | Blanco | 16,50 | Texto principal |
| Negro Nocturno | Gris 100 | 15,01 | Grupos, solicitudes y cabecera neutra |
| Negro Nocturno | Gris 200 | 13,01 | Ítem activo de la barra |
| Negro Nocturno | Amarillo 200 | 12,79 | Cabecera del primer umbral |
| Negro Nocturno | Rojo 100 | 12,92 | Cabecera del segundo umbral |
| Negro Nocturno | Rojo 50 | 14,92 | Texto de un aviso de error |
| Negro Nocturno | Verde 50 | 14,53 | Texto de un aviso de éxito |
| Gris 600 | Blanco | 6,40 | Texto secundario, "Sin consumo" y el porqué de "Entrar" |
| Gris 600 | Gris 100 | 5,82 | Texto secundario dentro de un grupo, y secundario deshabilitado |
| Gris 600 | Gris 200 | 5,04 | Texto de un botón lleno deshabilitado |
| Blanco | Rojo 600 | 4,96 | Botón primario e insignia |
| Blanco | Rojo 700 | 6,01 | Primario presionado, cabecera del tercer umbral y píldora del segundo |
| Blanco | Rojo 800 | 8,18 | "Cerrar con saldo" y fase alterna del tercer umbral |
| Blanco | Rojo 900 | 11,68 | Destructivo lleno presionado |
| Blanco | Negro Nocturno | 16,50 | Avisos y píldora de ayuda |
| Rojo 700 | Blanco | 6,01 | Destructivo de texto y con borde, y saldo pendiente |
| Rojo 700 | Gris 100 | 5,47 | "Eliminar" dentro de una solicitud |
| Rojo 700 | Rojo 50 | 5,43 | Destructivo presionado, y el saldo grande del diálogo (28 sp en negrita, texto grande) |
| Rojo 800 | Blanco | 8,18 | Píldora del tercer umbral |
| Rojo 800 | Rojo 50 | 7,40 | Rótulo del aviso de saldo |
| Verde 700 | Blanco | 5,37 | "Saldada" |
| Verde 700 | Verde 50 | 4,73 | Etiqueta "Pagado" |
| Verde 700 | Gris 100 | 4,89 | "Pagado" dentro de una solicitud o de un grupo |

**Iconos, bordes e indicadores** (umbral 3:1):

| Elemento | Contra | Contraste |
|---|---|---|
| Borde Gris 500 de un control | Blanco / Gris 100 | 4,48 / 4,08 |
| Borde Negro Nocturno de un campo con foco | Blanco | 16,50 |
| Rojo 500: indicador de la pestaña, marca de la barra y anillo de foco | Blanco / Gris 100 | 3,61 / 3,29 |
| Rojo 600: borde del primario y de la insignia | Blanco / Gris 100 | 4,96 / 4,51 |
| Rojo 700: borde e icono del destructivo y del error | Blanco / Gris 100 / Rojo 50 | 6,01 / 5,47 / 5,43 |
| Píldora Rojo 700 del segundo umbral | Cabecera Rojo 100 | 4,70 |
| Verde 700 de la barra de progreso | Fondo Gris 200 | 4,23 |
| Gris 600 de un icono de estado vacío | Gris 100 | 5,82 |

**Sin contraste, a propósito:** las cabeceras de color contra el cuerpo blanco de la tarjeta (amarillo 1,29, Rojo 100 1,28 y Gris 100 1,09), y la tarjeta contra el fondo. Ninguna de esas diferencias es la única señal: cada nivel de demora tiene además icono y texto en la píldora (sección 5.2), y la tarjeta se reconoce por su elevación y su contenido.

### 2.5 El color nunca va solo (WCAG 1.4.1)

| Estado | Además del color |
|---|---|
| Nivel de demora | El icono de la píldora y la descripción accesible (sección 5.2) |
| Saldo pendiente | El rótulo "Pendiente" o "Quedan … sin cobrar" |
| Cobro registrado | La etiqueta con el texto "Pagado" y un icono de tilde |
| Error | El icono de error y un texto que dice qué falló |
| Ítem activo de la barra | El fondo gris, la marca y el texto en negrita |
| Pestaña activa | El indicador y el texto en Negro Nocturno, contra el texto Gris 600 de la inactiva |

## 3. Tipografía, espaciado, radios y elevación

### 3.1 Tipografía (DS-3)

- **Fuente** (`--fuente`): Roboto, la del sistema.
- **Cifras tabulares** (`--cifras-tabulares`): en los montos, el cronómetro y la insignia.
- **Tamaño mínimo:** 12 sp, y solo la insignia lo usa.

| Token | Peso, tamaño/interlínea | Uso |
|---|---|---|
| `--texto-monto-grande` | 700, 28/36 | El saldo del diálogo con saldo pendiente |
| `--texto-titulo` | 600, 22/28 | Títulos de diálogo y del inicio de sesión |
| `--texto-mesa` | 700, 22/28 | "Mesa 4" en la cabecera de la tarjeta (P-1) |
| `--texto-monto` | 700, 20/28 | El monto de una solicitud de cobro |
| `--texto-cuerpo` | 400, 16/24 | Pedidos, mensajes y valores de los campos |
| `--texto-cuerpo-fuerte` | 600, 16/24 | Nombre del comensal en una solicitud, montos de la tarjeta y títulos de los estados |
| `--texto-boton` | 500, 16/24 | Rótulos de botones y pestañas |
| `--texto-cronometro` | 700, 16/20 | El tiempo de la píldora del cronómetro |
| `--texto-chico` | 400, 14/20 | Opciones de un pedido, comensales, ocupación, explicaciones y ayudas |
| `--texto-chico-fuerte` | 600, 14/20 | Categorías, rótulos de los montos, etiquetas, rótulos de la barra lateral y de los campos |
| `--texto-insignia` | 700, 12/16 | El número de la insignia |

- **Mayúsculas:** los títulos de categoría van en minúscula, con mayúscula inicial ("Entradas"), no en MAYÚSCULAS (H-11).
- **Textos que no se cortan:** los nombres de comensales y de pedidos pasan a otra línea. Nunca se cortan con "…", porque HU-02.h5 y HU-06.h6 piden ver cada nombre.

### 3.2 Espaciado

Una escala de 4 dp.

| Token | dp | Uso |
|---|---|---|
| `--espacio-1` | 4 | Entre un icono y su texto, y entre las líneas de un mismo dato |
| `--espacio-2` | 8 | Entre filas de una lista, y entre una etiqueta y su valor |
| `--espacio-3` | 12 | Relleno de una tarjeta y de un grupo, y separación entre tarjetas de la grilla |
| `--espacio-4` | 16 | Margen de la pantalla y separación entre zonas de una tarjeta |
| `--espacio-6` | 24 | Relleno de un diálogo y del formulario de inicio de sesión |
| `--espacio-8` | 32 | Separación entre las dos columnas del inicio de sesión |

### 3.3 Radios

| Token | dp | Uso |
|---|---|---|
| `--radio-control` | 8 | Botones, campos, etiquetas y bloques dentro de una tarjeta |
| `--radio-tarjeta` | 12 | Tarjetas de mesa y de solicitud |
| `--radio-dialogo` | 16 | Diálogos y la tarjeta del inicio de sesión |
| `--radio-pildora` | 999 | La píldora del cronómetro, la de ayuda y la insignia |
| `--radio-casilla` | 4 | La casilla de "Cancelar pedidos" (DS-16) |

### 3.4 Elevación

| Token | En Android | Uso |
|---|---|---|
| `--elevacion-tarjeta` | 1 dp | Tarjetas de mesa y del inicio de sesión |
| `--elevacion-flotante` | 6 dp | Diálogos |

Nada más tiene sombra: los bloques dentro de una tarjeta se separan con el fondo Gris 100.

### 3.5 Medidas fijas

| Token | dp | Uso |
|---|---|---|
| `--lienzo-ancho`, `--lienzo-alto` | 960, 600 | El lienzo de las maquetas (DS-1) |
| `--area-tactil` | 48 | El área táctil mínima de cualquier control, aunque su dibujo sea más chico |
| `--alto-control` | 48 | Botones, pestañas, el aviso sin conexión y las filas tocables |
| `--alto-campo` | 56 | Campos de texto |
| `--icono` | 24 | Iconos de los controles y de las filas |
| `--icono-estado` | 48 | Iconos de los estados de carga, error y vacío |
| `--casilla` | 20 | El cuadro de la casilla de "Cancelar pedidos", dentro de su área táctil de 48 dp (DS-16) |
| `--ancho-barra-lateral` | 80 | La barra lateral |
| `--ancho-minimo-tarjeta` | 264 | La columna mínima de la grilla |
| `--ancho-dialogo` | 480 | El ancho máximo de un diálogo |
| `--ancho-formulario` | 400 | La tarjeta del inicio de sesión |
| `--alto-barra-progreso` | 8 | La barra de lo pagado en "Pagos" |
| `--grosor-indicador` | 3 | El indicador de la pestaña activa y la marca de la barra lateral |
| `--grosor-borde` | 1 | Bordes de los controles |
| `--grosor-borde-foco` | 2 | El borde del campo con foco, el de un campo con error y el anillo de foco |
| `--parpadeo-periodo` | 1000 ms | Un ciclo del parpadeo del tercer umbral (DS-14) y del aviso de HU-03 |
| `--transicion` | 200 ms | La aparición y la desaparición de avisos y diálogos, y el reacomodo de la grilla (DS-30) |
| `--pausa-toques` | 300 ms | Lo que la grilla sigue sin aceptar toques después de un reacomodo (DS-30) |

## 4. Controles y sus estados

### 4.1 Botones

Todos miden 48 dp de alto, llevan el rótulo en `--texto-boton` y tienen radio `--radio-control`. El rótulo es un verbo en infinitivo ("Mandar a cocina"), salvo "Entrar", "Volver" y "Eliminar", que piden los criterios o el uso.

| Variante | Normal | Presionado | Deshabilitado | En curso |
|---|---|---|---|---|
| **Primario** | Fondo Rojo 600, texto blanco | Fondo Rojo 700 | Fondo Gris 200, texto Gris 600 | Fondo Rojo 600, indicador circular blanco de 20 dp y el rótulo en gerundio ("Mandando…") |
| **Secundario** | Fondo blanco, borde Gris 500, texto Negro Nocturno | Fondo Gris 100 | Fondo Gris 100, sin borde, texto Gris 600 | Igual que el normal, con el indicador en Negro Nocturno y el gerundio |
| **Destructivo con borde** | Fondo blanco, borde y texto Rojo 700 | Fondo Rojo 50 | Fondo Gris 100, sin borde, texto Gris 600 | Indicador Rojo 700 y gerundio |
| **Destructivo lleno** | Fondo Rojo 800, texto blanco | Fondo Rojo 900 | Fondo Gris 200, texto Gris 600 | Fondo Rojo 800, indicador blanco y gerundio |
| **Destructivo de texto** | Sin fondo ni borde, icono y texto Rojo 700 | Fondo Rojo 50 | Icono y texto Gris 600 | Indicador Rojo 700 en lugar del icono, y gerundio |

- **En curso:** el botón no se puede tocar y mantiene su ancho (RNF-6, HU-04.h5, HU-08.h2). Si la acción falla o no responde, el botón sigue en curso con el rótulo "Actualizando…" hasta que la app termina de actualizar mesas y solicitudes. Recién ahí vuelve a estar disponible (RNF-6).
- **Deshabilitado:** se usa solo cuando la acción no corresponde, como en la solicitud sin comensal (DS-6) o en "Entrar" con los campos vacíos (DS-28). Al lado o debajo va siempre el porqué.

### 4.2 Botón de icono de 48 dp

- **Dibujo:** un icono de 24 dp en Negro Nocturno, centrado en un área táctil de 48 × 48 dp.
- **Estados:** presionado, con un círculo de 40 dp en Gris 200 detrás del icono; deshabilitado, con el icono en Gris 600, sin transparencia, para que siga pasando 3:1.
- **Siempre** con una descripción accesible que dice la acción ("Mostrar contraseña").
- **Solo para acciones sin texto posible:** mostrar u ocultar la contraseña. Ninguna acción que cambia datos es un botón de icono solo (H-05, H-06).

### 4.3 Qué botón lleva cada acción

RNF-9 es la única lista de acciones que piden confirmación.

| Acción | Dónde | Texto | Variante | Confirmación (RNF-9) | Criterio |
|---|---|---|---|---|---|
| Entrar | Inicio de sesión | "Entrar" | Primario, de lado a lado | No | HU-01.c1 |
| Mandar a cocina | Pie de la tarjeta, en "Pendientes", solo si hay pedidos confirmados | "Mandar a cocina" | Primario, de lado a lado | No | HU-04.c1 |
| Registrar cobro | Pie de la tarjeta de "Órdenes", debajo de "Mandar a cocina", en las dos pestañas (DS-7) | "Registrar cobro"; en el diálogo, "Registrar" | Secundario; en el diálogo, primario | No: el diálogo es un formulario | HU-05.c1, HU-05.h6 |
| Cancelar pedidos | A la derecha del título "Pedidos" de la tarjeta | "Cancelar pedidos"; en el diálogo, "Cancelar 2 pedidos" | Destructivo de texto; en el diálogo, destructivo lleno | No | HU-12.c1 |
| Atendido | Al lado de la píldora "Pide ayuda", en "Órdenes" y en "Pagos" (DS-13) | "Atendido" | Secundario | No | HU-10.c2 |
| Confirmar pago | Pie de la solicitud | "Confirmar pago"; en el diálogo, "Confirmar pago" | Primario | **Sí** | HU-06.c2, HU-07.c1 |
| Eliminar | Arriba a la derecha de la solicitud, separado de "Confirmar pago" | "Eliminar", con icono de papelera | Destructivo de texto | No | HU-06.c2, HU-07.c3, HU-13.h3 |
| Cerrar mesa | Pie de la tarjeta de "Pagos" | "Cerrar mesa" | Destructivo con borde (H-04) | **Sí** | HU-08.c1 |
| Confirmar el cierre | Diálogo de cierre | "Cerrar mesa" si pagó el total; "Cerrar con saldo" si no | Primario / destructivo lleno | — | HU-08.c2, HU-08.c3 |
| Cerrar sesión | Al pie de la barra lateral | "Cerrar sesión"; en el diálogo, "Cerrar sesión" | Ítem de la barra; en el diálogo, primario | **Sí** | HU-09.c1 |
| Cerrar un diálogo | Diálogos | "Volver" | Secundario | — | HU-07.h4, HU-08.h1, HU-09.h1 |
| Volver a consultar | Estado de error de una pantalla | "Volver a cargar" | Secundario | No. Es una consulta que pide el mozo, no una acción que cambia datos ni un reintento automático. | DoD de Frontend |

### 4.4 Campo de texto

- **Anatomía:** el rótulo arriba (`--texto-chico-fuerte`), una caja de 56 dp de alto con borde Gris 500 de 1 dp y radio 8, el valor en `--texto-cuerpo` y una línea de ayuda o de error debajo (`--texto-chico`).
- **Con foco:** borde Negro Nocturno de 2 dp.
- **Con error:** borde Rojo 700 de 2 dp, y debajo un icono de error y el texto en Rojo 700. El texto dice qué corregir ("El máximo es $ 100,00.").
- **Deshabilitado:** fondo Gris 100, sin borde, texto Gris 600. Pasa mientras "Entrar" o "Registrar" están en curso.
- **Montos:** el campo muestra el prefijo "$ " fijo, abre el teclado numérico y acepta coma decimal.
- **Contraseña:** a la derecha, un botón de icono de 48 dp que la muestra y la oculta.

### 4.5 Pestañas

- **Dónde:** "Pendientes" e "Ingresadas" van arriba de la grilla de "Órdenes", alineadas a la izquierda. Cada una mide al menos 160 dp de ancho y 48 dp de alto. No hay "Servidas" (RF-6, H-07).
- **Activa:** texto Negro Nocturno en `--texto-boton`, con un indicador Rojo 500 de 3 dp debajo, del ancho del texto.
- **Inactiva:** texto Gris 600. Presionada, con fondo Gris 100.
- **Ampliación (HU-03.c4):** a la derecha del texto de "Pendientes" va la insignia con el número de pedidos sin mandar. La pestaña parpadea como el ítem de la barra (sección 4.6).

### 4.6 Barra lateral

- **Superficie:** blanca, de 80 dp de ancho y alto completo, con un divisor Gris 200 a la derecha (DS-4).
- **Arriba:** el logo, de 40 dp ([`referencias/10-logo.png`](referencias/10-logo.png)), en Rojo 500.
- **Ítems:** un icono de 24 dp sobre un rótulo en `--texto-chico-fuerte`. Cada ítem mide 80 × 64 dp. En orden (iconos de DS-17):
  1. "Órdenes", con `receipt_long`;
  2. "Pagos", con `payments`;
  3. "Impresora", con `print`, que llega con HU-11.
- **Al pie, separado:** "Cerrar sesión", con `logout`, que llega con HU-09. Su rótulo no entra en 80 dp y va en dos líneas: el ítem mide 80 × 84 dp.
- **Activo:** una píldora Gris 200 de 56 × 32 dp detrás del icono, el icono y el rótulo en Negro Nocturno con el rótulo en negrita, y una marca Rojo 500 de 3 dp en el borde izquierdo del ítem.
- **Inactivo:** icono y rótulo en Gris 600.
- **Insignia:**
  - un círculo Rojo 600 de 20 dp como mínimo, con el número en blanco en `--texto-insignia`, arriba a la derecha del icono;
  - desde 100 dice "99+";
  - con 0 no se muestra;
  - su descripción accesible dice "3 solicitudes de cobro".
  - Sobre "Pagos" cuenta las solicitudes que no son de MercadoPago (RF-21). Sobre "Órdenes" llega con HU-03.
- **Parpadeo de aviso (HU-03.c3, ampliación):** el fondo del ítem alterna, una vez por segundo, entre transparente y Negro Nocturno, con el icono y el rótulo en blanco en la fase oscura. No usa los colores de la demora.

### 4.7 Etiqueta

- **Forma:** no se toca. Mide 28 dp de alto, con radio 8, relleno horizontal de 8 dp y un icono de 16 dp opcional a la izquierda. El texto va en `--texto-chico-fuerte`.
- **Medio de pago:** fondo blanco y borde Gris 500, con texto e icono en Negro Nocturno. Los valores son "Efectivo" (`Cash`), "POS" y "MercadoPago". Nunca va en amarillo ni en verde (DS-12).
- **"Pagado":** fondo Verde 50, con texto Verde 700 e icono de tilde (DS-10).
- **"Cobrado"** (HU-12): igual que la de medio de pago. Marca un pedido que no se puede cancelar.

### 4.8 Diálogos

- **Contenedor:** superficie blanca, de 480 dp de ancho como máximo, con radio 16, relleno de 24 dp, elevación flotante y el velo detrás.
- **Anatomía:**
  - el título en `--texto-titulo`, como pregunta en los de confirmación ("¿Cerrar la mesa 4?");
  - el cuerpo en `--texto-cuerpo`;
  - si hay montos, una lista de pares rótulo/valor, con el rótulo en `--texto-chico-fuerte` Gris 600 a la izquierda y el valor en `--texto-cuerpo-fuerte` a la derecha, con cifras tabulares;
  - las acciones abajo a la derecha: primero "Volver" (secundario) y, a su derecha, la acción (primaria, o destructiva llena).
- **Mientras la acción está en curso:** el botón de la acción pasa a en curso, "Volver" queda deshabilitado, y ni el velo ni "Atrás" cierran el diálogo (HU-08.h2).
- **Fuera de una acción en curso:** el velo y "Atrás" equivalen a "Volver".
- **El velo** cubre toda la pantalla, barra lateral incluida (DS-22).
- **Al terminar:** si sale bien, el diálogo se cierra y el resultado se ve en la pantalla. Si falla o no responde, se cierra, y el botón de la tarjeta que abrió el diálogo sigue en curso con "Actualizando…" hasta que la app termina de actualizar (sección 4.1). Después, el error va en la tarjeta si sigue en pantalla, o en un aviso al pie si ya no está (sección 4.10, DS-29).
- **De formulario** ("Registrar cobro", "Cancelar pedidos"): la misma forma. No es una confirmación de RNF-9, sino el lugar donde se hace la acción.

### 4.9 Aviso sin conexión (G-04)

- **Dónde:** una franja de 48 dp de alto arriba del contenido de la operación, de lado a lado a la derecha de la barra lateral. Empuja el contenido hacia abajo y no lo tapa.
- **Aspecto:** superficie inversa, con un icono `cloud_off` blanco y el texto en blanco en `--texto-cuerpo`: "Sin conexión. Lo que ves puede no estar al día."
- **Comportamiento:** lo maneja solo el Monitor de conexión (0006). Aparece a los 5 s de un corte y se va sola cuando vuelve la comunicación (RNF-4). No tiene botón de cerrar, y la pantalla no tiene otro manejo de los cortes.
- **Las acciones siguen disponibles** (DS-8).
- **En el inicio de sesión** no aparece: el corte se avisa en el formulario (HU-01.h2).

### 4.10 Avisos de resultado

| Dónde | Cuándo | Aspecto |
|---|---|---|
| **En la tarjeta**, arriba de sus botones | El resultado es de una acción de esa tarjeta, y la tarjeta sigue en pantalla después de actualizar: "Mandar a cocina" fallido, a medias o con un pedido que llegó durante el envío (TK-12), "Cancelar pedidos", y en "Pagos" confirmar, eliminar o cerrar que falló (DS-29). En "Pagos" va dentro de la solicitud, arriba de "Confirmar pago", o en el pie, arriba de "Cerrar mesa". | Un bloque con radio 8 y relleno de 12 dp, con un icono de 24 dp y el texto en `--texto-chico` Negro Nocturno. **Error o a medias:** fondo Rojo 50 e icono Rojo 700; dice lo que la app encontró al actualizar, y queda hasta la próxima acción sobre esa tarjeta. **Éxito:** fondo Verde 50 e icono de tilde Verde 700, y se quita a los 4 s. **Información:** fondo Gris 100 e icono `info` Negro Nocturno. |
| **Al pie de la pantalla** | Lo que se tocó ya no está: "Mandar a cocina" terminado, que saca la mesa de "Pendientes" (DS-20), una solicitud confirmada o eliminada, una mesa cerrada, una solicitud que ya no está, una mesa ya cerrada | Una franja de superficie inversa de lado a lado del contenido, abajo, de 48 dp de alto como mínimo, con relleno de 12 × 16 dp: la grilla se achica por arriba y no queda nada tapado (DS-29). El texto va en blanco en `--texto-cuerpo`, sin botones, y nombra la mesa y, si hay, el comensal. Dura 6 s, y un aviso nuevo reemplaza al anterior. |

El aviso de pedido confirmado (HU-03, G-03) usa el aviso al pie.

### 4.11 Estados de carga, error y vacío (G-09)

Cada pantalla los tiene además del estado con datos ([android/CLAUDE.md](../../android/CLAUDE.md), "Los estados de cada pantalla").

- **Carga:** un indicador circular Rojo 600 de 48 dp, centrado, y debajo un texto en `--texto-chico` Gris 600. Solo hasta la primera respuesta: después, las actualizaciones no muestran carga.
- **Error:** solo cuando todavía no hay datos.
  - **Contenido:** un icono de error Rojo 700 de 48 dp, un título en `--texto-cuerpo-fuerte`, una línea en `--texto-chico` Gris 600 que dice cómo sigue, y el botón secundario "Volver a cargar".
  - **Con datos ya en pantalla,** una consulta que falla no cambia la pantalla: el corte lo avisa el aviso sin conexión.
- **Vacío:** un icono de 48 dp Gris 600, el de la sección en la barra lateral (DS-17), un título en `--texto-cuerpo-fuerte` y una línea en `--texto-chico` Gris 600. No es un error: no lleva rojo ni botón.
- **Vacío dentro de una tarjeta:** una línea en `--texto-chico` Gris 600, sin icono ("Sin pedidos", "Sin solicitudes de cobro").

## 5. Piezas propias

### 5.1 Tarjeta de mesa en "Órdenes"

Es blanca, con radio 12 y elevación de tarjeta, y ocupa una columna de la grilla. De arriba abajo:

| Zona | Contenido | Criterio |
|---|---|---|
| **Cabecera**, con el color de la demora (sección 5.2) y relleno de 12 dp | **Fila 1:** "Mesa 4" en `--texto-mesa` a la izquierda, y la píldora del cronómetro a la derecha.<br>**Fila 2:** icono `group` y "2 comensales · Ana, Beto", en `--texto-chico`.<br>**Fila 3:** icono `schedule` y "Ocupada hace 25 min", en `--texto-chico`.<br>En los niveles 0 a 2 todo el texto va en Negro Nocturno. En el nivel 3 va en blanco. | HU-02.c4, HU-02.c5, HU-02.h5 |
| **Montos**, sobre blanco | Una línea: "Pagado $ 2.000,00 de $ 5.000,00", en `--texto-chico` con los montos en `--texto-chico-fuerte` (DS-24). Con total $ 0,00 o sin total, "Sin consumo" en Gris 600 (DS-27, DP-201); pero con total $ 0,00 y algo pagado, "Pagado $ 2.000,00 de $ 0,00", para que se vea el cobro de un pedido cancelado (DP-201). | HU-02.c4 |
| **Pedido de ayuda**, solo si la mesa lo pidió y no está marcada en esta tablet | La píldora "Pide ayuda" (sección 5.3) y, con HU-10, el botón "Atendido" | HU-02.c4, HU-10 |
| **Pedidos** | Un título "Pedidos" en `--texto-chico-fuerte` y, con HU-12, "Cancelar pedidos" a su derecha. Debajo, un bloque Gris 100 por categoría, con radio 8. Si la mesa no tiene pedidos en esa pestaña, la línea "Sin pedidos". | HU-02.c2, HU-02.h1, HU-02.h2 |
| **Mensaje**, solo después de una acción | El aviso en la tarjeta (sección 4.10) | HU-04.h1, HU-04.h2, HU-04.h4 |
| **Pie** | "Mandar a cocina" (primario), solo en "Pendientes" y si hay pedidos confirmados. Con HU-05, "Registrar cobro" (secundario) debajo, salvo si la mesa está saldada (HU-05.h7). | HU-04.c1, HU-05.c1 |

**Comensales:**
- Van por su nombre, separados por comas, en tantas líneas como haga falta (HU-02.h5).
- Nunca aparece un email (RF-9).
- Con uno solo, el texto dice "1 comensal · Ana".
- La cantidad es la de todos los comensales; los nombres en blanco o con `@` no se muestran, y si no queda ninguno el texto es solo "2 comensales". Sin comensales, la fila no va (DP-196).

**Fila de pedido:**
- "2 × Bastones de muzzarella" en `--texto-cuerpo`, con la cantidad en cifras tabulares.
- Debajo, las opciones elegidas en una sola línea, separadas por " · ", en `--texto-chico` Gris 600 (DS-24). Si no entran, pasan a otra línea.
- No muestra quién lo pidió: ningún criterio lo pide (H-11).

**Fila de pedido en el diálogo "Cancelar pedidos" (HU-12, G-08):**
- Una casilla de 48 dp a la izquierda de la fila: el cuadro de `--casilla` con radio `--radio-casilla`. Sin marcar, borde Gris 500 de 2 dp; marcada, fondo Rojo 600 con la tilde blanca de 16 dp; deshabilitada, fondo Gris 200 sin borde (DS-16).
- Un pedido con algo cobrado tiene la casilla deshabilitada, la etiqueta "Cobrado" y, debajo, "Ya tiene algo cobrado: no se puede cancelar." en `--texto-chico`.
- Arriba de la lista va la casilla "Seleccionar todos", que marca solo los que se pueden cancelar (HU-12.h2).

**Estados de la tarjeta durante "Mandar a cocina" (TK-12):**

| Estado | Qué cambia |
|---|---|
| Disponible | "Mandar a cocina" en su estado normal |
| En curso | El botón en curso, con "Mandando…" (HU-04.h5) |
| Terminada | Los pedidos pasan a "Ingresadas". Sin pedidos confirmados, la tarjeta sale de "Pendientes" (HU-02.h2), así que el aviso va al pie: "Pedidos de la mesa 4 mandados a cocina." (HU-04.c1, DS-20) |
| A medias | Los que salieron dejan "Pendientes", y el aviso de error dice cuántos no salieron (HU-04.h2) |
| A medias, y la mesa sale de "Pendientes" | Ningún pedido queda confirmado (por ejemplo, el que falló lo canceló el comensal), así que el aviso va al pie y nombra la mesa (HU-04.h2, DS-29, DP-170) |
| Fallida | Aviso de error, y el botón en "Actualizando…" hasta que se actualizan las mesas (HU-04.h1) |
| Pedido que llegó durante el envío | Queda en la lista, y el aviso de información lo dice (HU-04.h4) |
| La mesa ya no tiene pedidos para mandar | Aviso al pie, sin enviar nada (revisión previa de TK-12, DS-20) |

### 5.2 Cronómetro y niveles de demora (G-01, P-1, D-1)

La cabecera no tiene un color por mesa (D-1): la mesa se reconoce por su número, y la cabecera muestra la demora (H-03).

- **Píldora del cronómetro:** radio de píldora, 32 dp de alto, relleno horizontal de 12 dp. Lleva un icono de 20 dp y el tiempo en `--texto-cronometro`.
- **Qué cuenta:** el tiempo desde el pedido confirmado más antiguo de la mesa, incluidos los que están en "Ingresadas" (HU-02.h3), nunca desde uno cancelado. Segundos truncados; si da negativo, porque la tablet va atrasada, "00:00" en el nivel 0 (DP-197).
- **Umbrales:** `yellowTicketSeconds`, `redTicketSeconds` y `redPulseTicketSeconds`, que trae cada mesa (DP-198):
  - "superó" es estrictamente mayor, sobre los segundos enteros: con 60 s, 60 s es el nivel 0 y 61 s el nivel 1;
  - cada umbral se evalúa por separado y el nivel es el más alto superado, así unos umbrales desordenados no hacen volver al amarillo;
  - los que no llegan valen 300, 420 y 600 s, y uno en 0 o negativo no cuenta.

| Nivel | Cuándo | Cabecera | Píldora | Icono |
|---|---|---|---|---|
| 0 · En tiempo | Antes del primer umbral | Gris 100, texto Negro Nocturno | Blanca, texto Negro Nocturno | `schedule` |
| 1 · Amarillo | Superó el primero | Amarillo 200, texto Negro Nocturno | Blanca, texto Negro Nocturno | `hourglass_bottom` |
| 2 · Rojo | Superó el segundo | Rojo 100, texto Negro Nocturno | Rojo 700, texto blanco | `warning` |
| 3 · Rojo parpadeante | Superó el tercero | Rojo 700, texto blanco; alterna con Rojo 800 cada `--parpadeo-periodo`, con una transición de 300 ms (DS-14), en fase en todas las tarjetas (DS-21) | Blanca, texto Rojo 800 | `error` |

HU-02.c5 dice "la tarjeta pasa a amarillo… a rojo… a rojo parpadeante": lo que cambia es la cabecera, que es la parte de color de la tarjeta.

- **Formato del tiempo:** `mm:ss` hasta 59:59, y `h:mm:ss` desde una hora ("1:05:12"). La píldora no cambia de ancho mientras cuenta.
- **Descripción accesible:** dice el nivel y el tiempo. Por ejemplo: "Demora de 12 minutos 5 segundos, primer umbral superado". Las horas van solo desde una hora; los minutos y los segundos, siempre, también en cero ("1 minuto 0 segundos") (DP-203).
- **Sin cronómetro:**
  - **Mesa saldada** (HU-02.h4): lo pagado llega al total menos $ 0,01. La píldora desaparece y la cabecera vuelve al nivel 0. "Ocupada hace …" sigue en su lugar. Sin total, la mesa no está saldada; con total $ 0,00, sí (DP-201).
  - **Mesa sin pedidos confirmados:** no hay píldora, y la cabecera queda en el nivel 0.
- **Tiempo de ocupación:** no es el cronómetro.
  - Va siempre, como texto, en la fila 3 de la cabecera ("Ocupada hace 25 min"; "Ocupada hace 1 h 05 min").
  - Cuenta desde que la mesa se ocupó (RF-7).

### 5.3 Pedido de ayuda (G-10, DS-13)

- **Píldora:** superficie inversa, radio de píldora y 32 dp de alto. Lleva el icono `support_agent` en blanco y el texto "Pide ayuda" en `--texto-chico-fuerte` blanco. Su descripción accesible es "Pedido de ayuda".
- **Lote 1 (TK-10):** solo se muestra, en la tarjeta de "Órdenes".
- **Con HU-10:**
  - va en las tarjetas de "Órdenes" y de "Pagos";
  - a su derecha se suma el botón secundario "Atendido";
  - tocar la píldora o "Atendido" oculta la ayuda en las dos tarjetas de esta tablet, sin confirmación (HU-10.c2), también sin conexión (HU-10.h6);
  - el área táctil de la píldora es de 48 dp.

### 5.4 Tarjeta de mesa en "Pagos" (P-3, D-3)

Parte de la variante 06 (D-3). Tiene la misma forma que la de "Órdenes", sin cronómetro: TK-14 no lo pide.

| Zona | Contenido | Criterio |
|---|---|---|
| **Cabecera**, Gris 100 | "Mesa 4" en `--texto-mesa`, y "2 comensales" en `--texto-chico` a la derecha | HU-06.c1 |
| **Pedido de ayuda** | La píldora y "Atendido", como en "Órdenes" | HU-10.c1 |
| **Solicitudes** | Una tarjeta de solicitud por cada una, de la más antigua a la más nueva, separadas 8 dp. Si no hay ninguna, la línea "Sin solicitudes de cobro". | HU-06.c1, HU-06.c2 |
| **Cobros registrados** (HU-13) | Las filas de cobro, debajo de las solicitudes | HU-13.c1 |
| **Pie**, con un divisor arriba | **Fila 1:** "Pagado $ 700,00 de $ 2.000,00", en `--texto-chico`, con los montos en `--texto-chico-fuerte`.<br>**Fila 2:** la barra de progreso, de 8 dp de alto y radio de píldora, con el fondo Gris 200 y lo pagado en Verde 700.<br>**Fila 3:** "Pendiente $ 1.300,00" en `--texto-cuerpo-fuerte` Rojo 700 o, si está saldada, "Saldada" en Verde 700 con un icono de tilde (H-10). Está saldada si lo pagado es igual o mayor que el total menos $ 0,01.<br>**Con total $ 0,00:** las filas 1 a 3 son una sola, "Sin consumo", en `--texto-chico` Gris 600 (DS-27).<br>**Mensaje:** si "Cerrar mesa" falló y la mesa sigue, el aviso de error en la tarjeta (sección 4.10, DS-29).<br>**Fila 4:** "Cerrar mesa", destructivo con borde, de lado a lado (H-04). | HU-08.c1, HU-08.h3, DP-39 |

### 5.5 Tarjeta de solicitud de cobro (P-3, G-05)

Fondo Gris 100, radio 12 y relleno de 12 dp, dentro de la tarjeta de la mesa.

- **Fila 1:**
  - **El comensal:** su nombre en `--texto-cuerpo-fuerte`. Si no está identificado, "Comensal sin identificar", con el icono `person_off` en Gris 600 (HU-06.h7). Si está identificado pero la solicitud no trae su nombre, lo trae en blanco o trae algo con `@`, que puede ser un email, "Comensal sin nombre", con el mismo aspecto que un nombre (DP-186).
  - **"Eliminar":** a la derecha, destructivo de texto con el icono de papelera, de 48 dp. Queda separado del nombre y lejos de "Confirmar pago" (H-05, DS-5).
- **Fila 2:** el monto en `--texto-monto` y, a la derecha, la etiqueta del medio de pago.
- **Fila 3**, solo si la solicitud trae propina: "Propina $ 150,00" en `--texto-chico` Gris 600.
- **Fila 4:** "Confirmar pago", primario, de lado a lado.

| Variante | Qué cambia | Criterio |
|---|---|---|
| **Presencial con comensal** | La base | HU-06.c2 |
| **Sin comensal identificado** | "Confirmar pago" deshabilitado y, encima, el icono `info` con la explicación de RF-25 en `--texto-chico` Negro Nocturno (sección 6.3, DS-26). "Eliminar" sigue disponible. | HU-06.h7, HU-07.h5, DS-6 |
| **MercadoPago** (HU-13) | Sin "Confirmar pago". En su lugar, "El comensal paga desde su app con MercadoPago." en `--texto-chico` Gris 600. "Eliminar" sigue disponible. | HU-13.c3, HU-13.h3, DS-9 |
| **Eliminando** | "Eliminar" en curso con "Eliminando…", y "Confirmar pago" deshabilitado. Si falla o no responde, "Eliminar" sigue en curso con "Actualizando…" hasta que la app termina de actualizar (sección 4.1). | HU-07.c3, HU-07.h1, RNF-6 |
| **Confirmando** | La confirmación pasa en el diálogo (sección 6.3). Detrás, la tarjeta tiene "Confirmar pago" en curso y "Eliminar" deshabilitado. Si sale bien, la solicitud desaparece. | HU-07.c2, RNF-6 |
| **Actualizando después de un fallo** | Si la confirmación falla o no responde, el diálogo se cierra y "Confirmar pago" sigue en curso, con "Actualizando…", y "Eliminar" deshabilitado, hasta que la app termina de actualizar las solicitudes (sección 4.1). Recién ahí se ve el resultado: la variante siguiente, o el aviso al pie si la solicitud ya no está. | HU-07.h1, RNF-6 |
| **Confirmar o eliminar falló** | Si después de actualizar la solicitud sigue, el aviso de error va arriba de "Confirmar pago", que vuelve a estar disponible (sección 4.10, DS-29) | HU-07.h1 |

En el lote 1 no se ven las solicitudes de MercadoPago (DP-38).

### 5.6 Fila de cobro (G-06, HU-13)

- **Forma:** una fila sin tarjeta, de 48 dp de alto como mínimo y 8 dp de relleno arriba y abajo, con un divisor Gris 200 entre filas. Va en dos líneas (DS-15).
- **Línea 1:** el comensal en `--texto-cuerpo`, o "Pago manual" en un cobro sin comensal (RF-23), y el monto alineado a la derecha en `--texto-cuerpo-fuerte`.
- **Línea 2:** la etiqueta "Pagado" y, a su derecha, la etiqueta del medio de pago.
- **Monto:** el que se registró, con la propina incluida. "Pago manual" por $ 110,00 en HU-05.h4.

## 6. Montos y textos

### 6.1 Formatos (P-4, D-5)

- **Montos:** siempre `$ 1.300,00`.
  - El símbolo `$`, un **espacio de no separación** (U+00A0), punto para los miles, coma para los decimales y **siempre dos decimales**.
  - Un solo formateador para todos los montos (H-09).
  - `$U` solo si algún día se muestra otra moneda.
- **Cifras tabulares** en todos los montos y tiempos.
- **Cronómetro:** `mm:ss`, y `h:mm:ss` desde una hora (sección 5.2).
- **Tiempo de ocupación:** "25 min" o "1 h 05 min". Debajo de un minuto, "menos de 1 min".
- **Plurales:** "1 comensal" y "2 comensales"; "1 pedido" y "2 pedidos".

### 6.2 Glosario (H-07, D-4)

- **Registro:** tú en toda la app (D-4).
- **Los textos literales de un criterio** se usan tal cual, aunque el glosario prefiera otra palabra. Por eso quedan "Confirmar pago" y "Pago manual" (DS-5, DS-10).

| Se dice | No se dice | Nota |
|---|---|---|
| Pedido | Orden, plato | Un plato con su cantidad y sus opciones (PRD, "Qué es un pedido"). |
| Órdenes | Ordenes | El nombre de la sección, literal de HU-02.c1, con tilde. |
| Pendientes, Ingresadas | Servidas | Las dos pestañas de RF-6. |
| Mesa 4 | Mesa nº 4 | |
| Comensal, comensales | Integrante, cliente | |
| Mandar a cocina | Enviar a cocina, campana | |
| Cancelar pedidos | Eliminar, Editar orden | RF-14 (DS-11). El pedido cancelado queda registrado como "Cancelada por el restaurante" y no se muestra. |
| Solicitud de cobro | Pago solicitado, pedido de pago | |
| Confirmar pago | Confirmar Pago, Confiramar pago | El botón, literal de HU-06.c2 y HU-07. |
| Eliminar | Borrar | El botón de la solicitud, literal de HU-06.c2. |
| Cobro | Pago, salvo en los textos literales | Lo que se registró. |
| Pagado | Pago confirmado, Cobro confirmado | La marca de un cobro registrado (DS-10). Y "Pagado", rótulo del monto en la tarjeta. |
| Pago manual | Cobro manual, en un cobro de la lista | Literal de RF-23. La acción se llama "Registrar cobro". |
| Registrar cobro, Registrar | Pago manual, en el botón | Literales de HU-05.c1 y HU-05.h6. |
| Propina | | |
| Pendiente, saldo pendiente | Restante, falta | |
| Saldada | Pagada, cerrada | Una mesa sin saldo pendiente. |
| Comensal sin identificar | Invitado, guest | Literal de HU-06.h7. |
| Efectivo, POS, MercadoPago | Cash | El medio de pago. |
| Pide ayuda, Atendido | Llamado, mozo | La píldora y la acción de RF-16. |
| Cerrar mesa | Liberar mesa | |
| Cerrar sesión | Salir | |
| Impresora | Impresora de comandas | Rótulo de la barra. La pantalla se llama "Impresora virtual". |
| Volver | Cancelar | Cierra un diálogo (DS-11). |
| Sin conexión | Offline, error de red | |
| Sin pedidos | | Literal de HU-02.h1. |

**Ortografía (H-08):** "Órdenes", "aún", "ningún", "jamón" y "confirmar", con sus tildes. Los textos de TK-04 en `strings.xml` están con vos ("Revisá", "volvé"): los reescribe en tú el ticket que toca cada pantalla (TK-09 y TK-11).

### 6.3 Texto de cada acción y de cada diálogo

`%d` es un número de mesa o una cantidad, y `%s` un monto o un nombre ya formateados.

**Inicio de sesión (TK-11):**

| Situación | Texto |
|---|---|
| Título y subtítulo | "Inicia sesión" · "Usa tu cuenta de mozo." |
| Campos | "Email" · "Contraseña" · "Mostrar contraseña" / "Ocultar contraseña" (descripción del botón de icono) |
| Botón | "Entrar" · en curso, "Entrando…" · deshabilitado, debajo: "Escribe tu email y tu contraseña para entrar." (DS-28) |
| Datos incorrectos (HU-01.h1) | "El email o la contraseña no son correctos." |
| Sin conexión (HU-01.h2) | "No hay conexión. Revisa la red y vuelve a intentar." |
| No es mozo (HU-01.c2) | "Esta cuenta no tiene acceso. La app es solo para mozos." |
| Otro error | "No se pudo iniciar sesión. Vuelve a intentar." |
| La renovación falló (HU-01.c4, ampliación) | "Tu sesión terminó. Vuelve a entrar." |

**Navegación y avisos comunes:**

| Situación | Texto |
|---|---|
| Barra lateral | "Órdenes" · "Pagos" · "Impresora" · "Cerrar sesión" |
| Insignia de "Pagos" (descripción) | "1 solicitud de cobro" / "%d solicitudes de cobro" |
| Aviso sin conexión | "Sin conexión. Lo que ves puede no estar al día." |
| Pedido confirmado (HU-03, ampliación) | "Nuevo pedido en la mesa %d" |

**"Órdenes" (TK-09, TK-10, TK-12):**

| Situación | Texto |
|---|---|
| Pestañas | "Pendientes" · "Ingresadas" |
| Cabecera | "Mesa %d" · "1 comensal · %s" / "%d comensales · %s" · sin nombres para mostrar, "1 comensal" / "%d comensales" · "Ocupada hace %s" · "Ocupada hace menos de 1 min" |
| Píldora del cronómetro (descripción) | "Demora de %s, en tiempo" · "Demora de %s, primer umbral superado" · "Demora de %s, segundo umbral superado" · "Demora de %s, tercer umbral superado", con el tiempo como "1 hora 5 minutos 12 segundos" (DP-203) |
| Montos | "Pagado %s de %s" · "Sin consumo" (DS-24, DS-27) |
| Ayuda | "Pide ayuda" · "Atendido" |
| Lista | "Pedidos" · "Sin pedidos" |
| Carga | "Cargando mesas…" |
| Error | "No se pudieron cargar las mesas" · "La app vuelve a consultar sola en unos segundos." · "Volver a cargar" |
| Vacío | "No hay mesas ocupadas" · "Cuando un comensal ocupe una mesa, aparece acá." |
| "Pendientes" sin pedidos, con mesas ocupadas (DP-142) | "No hay pedidos pendientes" · "Los pedidos que confirmen los comensales aparecen acá." |
| "Ingresadas" sin pedidos | "No hay pedidos en cocina" · "Los pedidos que mandes a cocina aparecen acá." |
| Mandar a cocina | "Mandar a cocina" · "Mandando…" · "Actualizando…" |
| Envío terminado (HU-04.c1), al pie (DS-20) | "Pedidos de la mesa %d mandados a cocina." |
| Envío a medias (HU-04.h2) | "1 pedido no se mandó a cocina." / "%d pedidos no se mandaron a cocina." |
| Envío a medias, al pie, si la mesa salió de "Pendientes" (HU-04.h2, DP-170) | "1 pedido de la mesa %d no se mandó a cocina." / "%d pedidos de la mesa %d no se mandaron a cocina." |
| Envío fallido (HU-04.h1) | "No se pudo confirmar el envío. Revisa la mesa antes de volver a intentar." |
| Pedido que llegó durante el envío (HU-04.h4) | "Llegó un pedido nuevo durante el envío y quedó en Pendientes." |
| Revisión previa: no hay nada para mandar, al pie (DS-20) | "La mesa %d ya no tiene pedidos para mandar a cocina." |

**"Órdenes", ampliación (HU-05, HU-12):**

| Situación | Texto |
|---|---|
| Registrar cobro: título y campos | "Registrar cobro · Mesa %d" · "Monto" · "Propina (opcional)" · ayuda: "Saldo pendiente: %s" |
| Registrar cobro: botones | "Volver" · "Registrar" · "Registrando…" |
| Monto mayor que el saldo (HU-05.h1) | "El máximo es %s." |
| El saldo cambió (HU-05.h8) | "El saldo cambió. El máximo es %s." |
| Cancelar pedidos: título y lista | "Cancelar pedidos · Mesa %d" · "Seleccionar todos" · "Ya tiene algo cobrado: no se puede cancelar." |
| Cancelar pedidos: botones | "Volver" · "Cancelar 1 pedido" / "Cancelar %d pedidos" · "Cancelando…" |
| Cancelación a medias (HU-12.h1) | "No se pudo cancelar: %s." |

**"Pagos" (TK-14, TK-15, TK-16):**

| Situación | Texto |
|---|---|
| Tarjeta | "Mesa %d" · "%d comensales" · "Sin solicitudes de cobro" |
| Solicitud | El nombre, o "Comensal sin nombre", o "Comensal sin identificar" · "Propina %s" · "Confirmar pago" · en curso, "Confirmando…" · "Eliminar" · "Eliminando…" · al actualizar, "Actualizando…" (DP-212) |
| Sin comensal (RF-25), lote 1 (DS-26) | "No se puede confirmar sin comensal. Registra el monto como cobro manual y después elimina esta solicitud." |
| Sin comensal, con HU-05 | "No se puede confirmar sin comensal. Registra el monto con «Registrar cobro» en Órdenes y después elimina esta solicitud." |
| MercadoPago (HU-13) | "El comensal paga desde su app con MercadoPago." |
| Pie | "Pagado %s de %s" · "Pendiente %s" · "Saldada" · "Sin consumo" (DS-27) · "Cerrar mesa" |
| Carga, error y vacío | "Cargando pagos…" · "No se pudieron cargar los pagos" · "La app vuelve a consultar sola en unos segundos." · "Volver a cargar" · "No hay mesas ocupadas" · "Cuando un comensal ocupe una mesa, aparece acá." |

**Diálogos de "Pagos":**

| Diálogo | Título | Cuerpo | Botones |
|---|---|---|---|
| Confirmar pago (HU-07.c1) | "¿Confirmar el pago de la mesa %d?" (DS-31) | Pares: "Comensal", "Monto", "Propina", "Total con propina" (DS-31) y "Tipo de pago"; sin propina, "Propina" dice "$ 0,00" y "Total con propina" el monto (DP-209). Debajo: "A lo pagado de la mesa se suma el monto, sin la propina." (DS-31) | "Volver" · "Confirmar pago" · en curso, "Confirmando…" |
| Cerrar una mesa que pagó el total (HU-08.c2, HU-08.h7) | "¿Cerrar la mesa %d?" | El icono de tilde Verde 700 y "La mesa pagó el total.". Pares: "Total", "Pagado" y "Pendiente" (HU-08.h6). Si la diferencia es de $ 0,01 o menos, "Pendiente" muestra el valor real y debajo dice "Diferencia por redondeo." Con total $ 0,00, el mismo texto y, debajo de los pares, "Sin consumo." (DS-27) | "Volver" · "Cerrar mesa" (primario) · en curso, "Cerrando…" |
| Cerrar una mesa con saldo (HU-08.c3) | "¿Cerrar la mesa %d con saldo pendiente?" | Un bloque Rojo 50 con el icono `warning` Rojo 700, el rótulo "Quedan sin cobrar" en Rojo 800 y el saldo en `--texto-monto-grande` Rojo 700. Debajo, los pares "Total" y "Pagado" (HU-08.h6). | "Volver" · "Cerrar con saldo" (destructivo lleno) · en curso, "Cerrando…" |
| Cerrar sesión (HU-09, ampliación) | "¿Cerrar sesión?" | "Las marcas de «Atendido» quedan guardadas en esta tablet." | "Volver" · "Cerrar sesión" (primario) |

En el diálogo con saldo, el bloque dice "Quedan sin cobrar" y el monto debajo. Juntos se leen como HU-08.c3: "quedan $ 1.000,00 sin cobrar". La descripción accesible del bloque es la frase entera.

**Solicitudes sin confirmar en el diálogo de cierre (DS-31):** si la mesa tiene alguna, los dos diálogos de cierre suman, arriba de los botones, un aviso de información: "La solicitud de cobro de %s por %s sigue sin confirmar. Al cerrar la mesa, se descarta." · sin comensal: "La solicitud de cobro sin comensal por %s sigue sin confirmar. Al cerrar la mesa, se descarta." / "%d solicitudes de cobro, por %s, siguen sin confirmar. Al cerrar la mesa, se descartan."

**Avisos al pie de "Pagos"** (nombran la mesa y, si hay, el comensal: DS-29):

| Situación | Texto |
|---|---|
| Pago confirmado (HU-07.c2) | "Pago de %s confirmado en la mesa %d." |
| Solicitud eliminada (HU-07.c3) | "Solicitud de %s eliminada en la mesa %d." · sin comensal: "Solicitud sin comensal eliminada en la mesa %d." |
| La solicitud ya no está (HU-07.h2) | "La solicitud de %s en la mesa %d ya no está. No se confirmó ningún pago." |
| Confirmar o eliminar falló, y al actualizar la solicitud ya no está (HU-07.h1) | "La solicitud de %s en la mesa %d ya no está. Revisa lo pagado de la mesa." · sin comensal, `%s` es "Comensal sin identificar" (DP-211) |
| Mesa cerrada (HU-08.c4), también si el cierre falló pero al actualizar la mesa ya no está (HU-08.h3) | "Mesa %d cerrada." |
| La mesa ya estaba cerrada (HU-08.h4) | "La mesa %d ya estaba cerrada." |

**Avisos en la tarjeta de "Pagos"** (de error, hasta la próxima acción sobre esa tarjeta: DS-29):

| Situación | Texto |
|---|---|
| Confirmar falló, y al actualizar la solicitud sigue (HU-07.h1) | "No se pudo confirmar el pago, y la solicitud sigue pendiente. Puedes volver a intentar." |
| Confirmar falló, y la actualización también falló (HU-07.h1, DP-211) | "No se pudo confirmar el pago, y no se pudo revisar si se registró. Revisa lo pagado de la mesa antes de volver a intentar." |
| Revisión previa: la solicitud cambió desde que se abrió el diálogo (DP-210) | "La solicitud cambió desde que la abriste, y no se confirmó ningún pago. Revísala y vuelve a intentar." |
| Revisión previa: no se pudo consultar (DP-210) | "No se pudo revisar la solicitud, y no se confirmó ningún pago. Puedes volver a intentar." |
| Eliminar falló, y al actualizar la solicitud sigue o la actualización falló (HU-07.h1, DP-211) | "No se pudo eliminar la solicitud, y sigue en la mesa. Puedes volver a intentar." |
| Cerrar falló, y al actualizar la mesa sigue (HU-08.h3) | "No se pudo cerrar la mesa, y sigue abierta. Puedes volver a intentar." |

## 7. Pantallas, estados y criterios

Es la lista de imágenes de `1·P5` y `1·P6`. Cada fila es una imagen sobre el lienzo de 960 × 600 dp.
- **Nombre:** el archivo que enlaza el ticket es el estado principal de su pantalla: `inicio-de-sesion.png` es I-02, `ordenes.png` es O-04 y `pagos.png` es P-04. Los demás van en una carpeta con el nombre de la pantalla y su ID, como `ordenes/O-09.png`. La segunda imagen de un estado lleva una `b` (DS-23), como `pagos/P-13b.png`.
- **Índice:** [`README.md`](README.md) lista cada imagen con su HTML, sus criterios y el ticket que la implementa.
- **Datos de ejemplo:** sintéticos, con las mesas y los montos de los criterios cuando los dan.
- **Maquetas:** cada imagen sale de un HTML de `maquetas/`, con el ID en el nombre (`maquetas/inicio-de-sesion/I-03.html`), y la hoja de componentes de `maquetas/componentes.html`. Usan solo `tokens.css` y `maquetas/recursos/` (la Roboto de Android, OFL 1.1, y el dibujo del logo), y se abren sin red.
  - `python docs/design/maquetas/generar.py` escribe los HTML de "Órdenes" y "Pagos" desde un único salón de ejemplo; esos HTML no se editan a mano. Con `--indice` imprime las filas del índice.
  - `python docs/design/maquetas/exportar.py` exporta los PNG con Chrome sin interfaz, a escala 4/3: 1280 × 800 px.
  - `python docs/design/maquetas/revisar-colores.py` falla si una maqueta o un script de `maquetas/` usa un color fuera de `tokens.css` o un recurso de la red, o si un hex de las tablas 2.1 y 2.2 no coincide con `tokens.css`.
  - `python docs/design/maquetas/derivar-logo.py` vuelve a sacar el dibujo del logo de `referencias/10-logo.png`, en el `--rojo-500` que lee de `tokens.css`.
- **Sin barras del sistema:** las maquetas muestran los 960 × 600 dp de la app, sin la barra de estado ni la de navegación. Todo el inicio de sesión entra en los 528 dp útiles (sección 1.1).

### 7.1 Inicio de sesión (TK-11, HU-01)

| ID | Estado | Qué se ve | Criterio |
|---|---|---|---|
| I-01 | Inicial | Dos columnas: a la izquierda el logo de 96 dp con "Tabbie Mozo"; a la derecha la tarjeta de 400 dp, anclada a 48 dp del borde de arriba, con "Inicia sesión", los campos vacíos y "Entrar" deshabilitado con el porqué debajo (estilos de DS-18 y DS-28). Es también lo que se ve al reabrir la app después de un rechazo. | HU-01.c1, HU-01.h5, RNF-10 |
| I-02 | Completo | Email y contraseña escritos, y "Entrar" disponible | HU-01.c1 |
| I-03 | En curso | "Entrando…" y los campos deshabilitados | HU-01.c1 (carga, DoD) |
| I-04 | Datos incorrectos | Aviso de error arriba de los campos, con los campos sin borrar. La tarjeta no se mueve: crece hacia abajo (DS-28). | HU-01.h1 |
| I-05 | Sin conexión | Aviso de error de sin conexión, en el formulario | HU-01.h2 |
| I-06 | No es mozo | Aviso de error de RF-2, con los campos vacíos y el porqué de "Entrar" deshabilitado | HU-01.c2 |
| I-07 | Teclado abierto | El teclado en pantalla tapa la mitad de abajo, y el campo con foco y "Entrar" siguen visibles con desplazamiento vertical. El teclado es del sistema: la maqueta lo dibuja como un esquema neutro, en Gris 200 con teclas blancas. | RNF-10 |
| I-08 | La renovación falló (ampliación) | Aviso de información "Tu sesión terminó…" | HU-01.c4 |

### 7.2 "Órdenes" (TK-09, TK-10, TK-12, HU-02, HU-04)

| ID | Estado | Qué se ve | Criterio |
|---|---|---|---|
| O-01 | Carga | La barra lateral con "Órdenes" activa, las pestañas y el indicador de carga | DoD de Frontend, HU-01.h3 |
| O-02 | Error | El estado de error con "Volver a cargar" | DoD de Frontend |
| O-03 | Vacío | "No hay mesas ocupadas" | DoD de Frontend |
| O-04 | "Pendientes" con seis mesas | 3 columnas y 2 filas, sin desplazamiento horizontal: la primera fila entera y, de la segunda, el número y la demora de cada mesa (DS-24, DP-104). Pedidos agrupados por categoría, "Mandar a cocina" en cada tarjeta, la barra lateral con "Órdenes" y "Pagos", y la insignia sobre "Pagos". | HU-02.c1, HU-02.c2, HU-02.c3, HU-02.h7, HU-01.c1, HU-01.h6, DoD de TK-09 |
| O-05 | "Ingresadas" | Solo los pedidos mandados, sin "Mandar a cocina", y una mesa con todo en "Ingresadas" con el cronómetro corriendo | HU-02.c3, HU-02.h2, HU-02.h3 |
| O-06 | Mesa sin pedidos | En "Pendientes", la tarjeta de una mesa recién ocupada con "Sin pedidos", "Sin consumo" (DS-27) y sin cronómetro | HU-02.h1, HU-02.h2 |
| O-07 | "Ingresadas" vacía | "No hay pedidos en cocina" | HU-02.h2, DoD de Frontend |
| O-08 | Tarjeta completa | "Mesa 4", dos comensales por su nombre, "Pagado $ 2.000,00 de $ 5.000,00", "Ocupada hace 25 min" y "Pide ayuda", sin ningún email | HU-02.c4, HU-02.h5 |
| O-09 | Los cuatro niveles de demora | Cuatro tarjetas, una por nivel. El tercer nivel, en sus dos fases: la misma mesa dos veces, que no son dos mesas sino los dos momentos del parpadeo (DS-21). | HU-02.c5 |
| O-10 | Mesa saldada | La cabecera en el nivel 0, sin píldora, con "Ocupada hace …" | HU-02.h4 |
| O-11 | Sin conexión | El aviso sin conexión arriba, y las tarjetas debajo | HU-02.h6 |
| O-12 | "Mandar a cocina" terminado | "Pendientes" sin la mesa y el aviso al pie (DS-20). O-12b: "Ingresadas" con los pedidos de esa mesa. | HU-04.c1 |
| O-13 | "Mandar a cocina" en curso | El botón con "Mandando…", sin poder tocarlo | HU-04.h5 |
| O-14 | Envío fallido | El aviso de error y el botón en "Actualizando…" | HU-04.h1 |
| O-15 | Envío a medias | De los tres pedidos de la mesa, dos pasaron a "Ingresadas"; "1 pedido no se mandó a cocina.", y ese pedido sigue en la lista | HU-04.h2 |
| O-16 | Pedido que llegó durante el envío | El aviso de información, y el pedido nuevo en la lista | HU-04.h4 |

### 7.3 "Pagos" (TK-14, TK-15, TK-16, HU-06, HU-07, HU-08)

| ID | Estado | Qué se ve | Criterio |
|---|---|---|---|
| P-01 | Carga | La barra lateral con "Pagos" activa y el indicador de carga | DoD de Frontend |
| P-02 | Error | El estado de error con "Volver a cargar" | DoD de Frontend |
| P-03 | Vacío | "No hay mesas ocupadas" | DoD de Frontend |
| P-04 | Con datos | Una tarjeta por mesa activa. Una sin solicitudes, con "Sin solicitudes de cobro". Solicitudes con el nombre, el monto y el medio de pago, "Confirmar pago" y "Eliminar". La insignia "3" sobre "Pagos", y el pie de cada mesa con lo pagado, lo pendiente o "Sin consumo" (DS-27), y "Cerrar mesa". | HU-06.c1, HU-06.c2, HU-06.h1, HU-06.h4, HU-06.h6, HU-08.c1 |
| P-05 | Sin comensal identificado | "Comensal sin identificar", "Confirmar pago" deshabilitado y la explicación de RF-25 del lote 1 (DS-26) | HU-06.h7, HU-07.h5 |
| P-06 | Eliminando | La solicitud con "Eliminando…". P-06b: la misma tarjeta después, sin la solicitud, con la insignia en uno menos (DS-23) y el aviso al pie "Solicitud de Carla eliminada en la mesa 2." | HU-07.c3 |
| P-07 | Diálogo "Confirmar pago" | La mesa en el título; comensal, monto, propina, total con propina y tipo de pago, y la línea de que lo pagado sube sin la propina (DS-31), con "Volver" y "Confirmar pago" | HU-07.c1, HU-07.h4 |
| P-08 | Confirmando | El diálogo con "Confirmando…" y "Volver" deshabilitado. P-08b: el diálogo cerrado después de un fallo, con "Confirmar pago" en "Actualizando…" y "Eliminar" deshabilitado | HU-07.c2, HU-07.h1, RNF-6 |
| P-09 | Pago confirmado | La solicitud ya no está, lo pagado del pie subió, y el aviso al pie "Pago de Gonzalo confirmado en la mesa 1." | HU-07.c2 |
| P-10 | Confirmar o eliminar falló | La solicitud como quedó después de actualizar, con el aviso de error dentro, que dice que sigue pendiente, y "Confirmar pago" disponible (DS-29). P-10b: el cobro se había registrado; al actualizar la solicitud ya no está, lo pagado subió y el aviso al pie dice "…ya no está. Revisa lo pagado de la mesa." (DS-23). En el lote 1, "el ítem aparece como pagado" es eso: la solicitud deja de verse y lo pagado sube (DP-38). | HU-07.h1 |
| P-11 | La solicitud ya no está | El aviso "La solicitud de Gonzalo en la mesa 1 ya no está…", y la tarjeta sin la solicitud | HU-07.h2 |
| P-12 | Sin conexión | El aviso sin conexión arriba, y las tarjetas debajo | HU-06.h5 |
| P-13 | Diálogo de cierre, pagó el total | "La mesa pagó el total.", Total, Pagado y Pendiente, con "Cerrar mesa". P-13b muestra la variante con $ 0,01 de diferencia. | HU-08.c2, HU-08.h1, HU-08.h6, HU-08.h7 |
| P-14 | Diálogo de cierre con saldo | El bloque "Quedan sin cobrar" con $ 1.000,00, Total y Pagado, el aviso de la solicitud sin confirmar (DS-31), y "Cerrar con saldo" | HU-08.c3, HU-08.h1, HU-08.h6 |
| P-15 | Cerrando | El diálogo con "Cerrando…", sin poder volver a tocar | HU-08.h2 |
| P-16 | Cierre fallido | La mesa como quedó después de actualizar, con el aviso de error en su pie, que dice que sigue abierta, y "Cerrar mesa" disponible (DS-29) | HU-08.h3 |
| P-17 | Mesa ya cerrada en otra tablet | El aviso "La mesa 2 ya estaba cerrada.", y la mesa fuera de la grilla | HU-08.h4 |
| P-18 | Mesa cerrada | La grilla sin esa mesa, la insignia en menos (sus solicitudes se fueron con ella) y el aviso "Mesa 2 cerrada." | HU-08.c4, HU-08.h5 |

### 7.4 Criterios sin imagen propia

Se comprueban con imágenes de arriba o no cambian nada a la vista.

| Criterio | Por qué no tiene imagen propia |
|---|---|
| HU-01.c3 | La renovación no muestra nada: el criterio pide justamente eso. |
| HU-01.h3 | Al reabrir la app se ve O-01 y después O-04, sin pasar por el inicio de sesión. |
| HU-01.h4 | Se ve O-11 y, al volver la conexión, O-04. |
| HU-02.h8 | Es O-04 con un pedido menos y el total más bajo. |
| HU-06.h3 | Es P-04 en las dos tablets. La evidencia es la captura de las dos pantallas (backlog, "Comportamientos entre tablets"), no un wireframe. |
| HU-06.h4 | Es P-04 sin la solicitud resuelta y con la insignia en menos. |
| HU-07.h1, cuando falla "Eliminar" | Mientras actualiza, es P-06 con "Actualizando…" en lugar de "Eliminando…" (sección 5.5). Si la solicitud sigue, es P-10 con el aviso "No se pudo eliminar la solicitud, y sigue en la mesa. Puedes volver a intentar."; si ya no está, sale de la tarjeta con el mismo aviso al pie de P-10b (sección 6.3). Respecto de esas imágenes, solo cambia el texto. |

### 7.5 La ampliación

No entra en `1·P5` ni en `1·P6`, pero sus piezas ya están en la guía.

| Historia | Dónde se ve | Piezas |
|---|---|---|
| HU-03 | La barra lateral, "Pendientes" y el aviso al pie | Insignia y parpadeo de aviso (secciones 4.5 y 4.6); el texto, en la sección 6.3 |
| HU-05 | Tarjeta de "Órdenes" y diálogo de formulario | "Registrar cobro" (secciones 4.3, 4.4 y 6.3), y la explicación de RF-25 que lo nombra (DS-26) |
| HU-09 | Barra lateral y diálogo | "Cerrar sesión" (secciones 4.6 y 6.3) |
| HU-10 | Tarjetas de "Órdenes" y de "Pagos" | Píldora y "Atendido" (sección 5.3) |
| HU-11 | Barra lateral | El ítem "Impresora". La pantalla de la impresora virtual se diseña con su ticket. |
| HU-12 | Tarjeta de "Órdenes" y diálogo de formulario | "Cancelar pedidos" (secciones 4.3, 5.1 y 6.3) |
| HU-13 | Tarjeta de "Pagos" | Fila de cobro y solicitud de MercadoPago (secciones 5.5 y 5.6) |

## 8. Cobertura de la auditoría

| ID | Cómo queda | Dónde |
|---|---|---|
| H-01 | **Resuelto.** El rojo tiene un rol por paso, los iconos decorativos pasan a gris y la barra lateral es blanca (DS-4). | 2.1, 2.3, 4.6 |
| H-02 | **Resuelto.** El primario pasa a Rojo 600 (4,96:1), y Rojo 500 no lleva texto. | 2.1, 2.4, 4.1 |
| H-03 | **Resuelto.** Sin color por mesa (D-1): la cabecera muestra la demora. | 5.2 |
| H-04 | **Resuelto.** "Cerrar mesa" es destructivo con borde, y el diálogo con saldo tiene "Cerrar con saldo" en Rojo 800 y el saldo destacado. | 4.3, 5.4, 6.3 |
| H-05 | **Resuelto con la contención** (D-6). "Eliminar" lleva texto, mide 48 dp y queda separado de "Confirmar pago". El lápiz sale: "Cancelar pedidos" es un botón con texto. | 4.3, 5.5 |
| H-06 | **Resuelto.** Ninguna acción es solo un icono: "Mandar a cocina", "Registrar cobro" y "Cancelar pedidos" llevan texto. | 4.2, 4.3 |
| H-07 | **Resuelto.** Glosario con los términos del PRD y los literales de los criterios; "Volver" cierra los diálogos y no hay "Servidas". | 6.2, DS-11 |
| H-08 | **Resuelto.** Todos los textos están escritos en tú y con su ortografía. | 6.2, 6.3 |
| H-09 | **Resuelto.** Un formato y un formateador: `$ 1.300,00`. | 6.1 |
| H-10 | **Resuelto.** El pendiente va en Rojo 700 con su rótulo, y lo saldado en verde. | 5.4 |
| H-11 | **Resuelto.** Esta guía es la fuente de verdad visual. El diálogo de cancelar pedidos queda definido. "Solicitado por" sale, porque ningún criterio lo pide. | 3.1, 5.1 |
| H-12 | **Resuelto.** Queda la 06 (D-3), con los cambios de P-3 y con DS-5, DS-9 y DS-10. | 5.4, 5.5 |
| G-01 | **Resuelto.** Cronómetro y cuatro niveles de demora. | 5.2 |
| G-02 | **Resuelto.** La tarjeta muestra comensales, total, pagado, ocupación y ayuda. | 5.1 |
| G-03 | **Resuelto en la guía:** el aviso al pie y su texto. **Fuera:** el sonido y el contador, que son de HU-03, en la ampliación, y no tienen pantalla propia. | 4.10, 6.3 |
| G-04 | **Resuelto.** El aviso sin conexión. | 4.9 |
| G-05 | **Resuelto.** Las variantes sin comensal y de MercadoPago. | 5.5 |
| G-06 | **Resuelto.** La fila de cobro con "Pago manual". | 5.6 |
| G-07 | **Resuelto.** El campo "Propina (opcional)" en "Registrar cobro". | 4.4, 6.3 |
| G-08 | **Resuelto.** El pedido cobrado aparece deshabilitado, con "Cobrado" y la explicación. | 5.1 |
| G-09 | **Resuelto.** Carga, error y vacío en las tres pantallas, también en "Órdenes". | 4.11, 7 |
| G-10 | **Resuelto.** "Pide ayuda" y "Atendido", en "Órdenes" y en "Pagos". | 5.3 |
| G-11 | **Resuelto.** "Impresora" y "Cerrar sesión" están en la barra lateral. **Fuera:** la pantalla de la impresora virtual, que se diseña con HU-11. | 4.6 |
| R-01 | **Resuelto.** La grilla sin desplazamiento horizontal y el orden fijo por número de mesa. | 1.2, DS-2 |

## 9. Fuera de la guía

| Qué | Por qué |
|---|---|
| Tema oscuro | Es una opinión de la auditoría, sin un dato que lo pida. |
| Letra más grande para leer a distancia | Es una opinión de la auditoría: falta saber dónde está la tablet durante el turno. La escala ya parte de 16 sp para el cuerpo. |
| Lista y detalle en lugar de la grilla | Es una opinión de la auditoría. La grilla de DS-2 cumple RNF-10 sin cambiar la navegación del backlog. |
| Deshabilitar las acciones mientras no hay conexión | Ningún criterio lo pide (DS-8). Si se quiere, es un ticket aparte. |
| "Registrar cobro manual" en el pie de "Pagos" (P-3) | Cambiaría la ubicación que fija el backlog (DS-7). |
| La pantalla de la impresora virtual | Se diseña con HU-11. La guía solo deja su ítem en la barra lateral. |
| El sonido de "Nuevo pedido" | No es visual. Es de HU-03. |
| La franja de atención | Ningún criterio la pide (DS-25, DP-103). Queda como propuesta, en la sección 9.1. |

### 9.1 Propuesta: la franja de atención (DS-25)

No entra en el lote 1 ni en ningún ticket: ningún criterio la pide, y un ticket no tiene criterios propios (DP-08, DP-103). Entra solo si una historia suma un criterio que la pida, y su ticket la hereda por ese criterio. Lo que sigue es la propuesta, para no volver a diseñarla desde cero.

- **Para qué:** una mesa en el tercer nivel de demora o que pide ayuda puede quedar debajo del borde de la pantalla, y desde "Pagos" no se ve ninguna de las dos cosas.
- **Dónde:** a la derecha de las pestañas de "Órdenes", con 16 dp de margen, y en "Pagos" en una franja de arriba propia (DS-19).
- **Qué lleva:** una píldora por mesa en el segundo o el tercer nivel de demora (sección 5.2) o que pide ayuda (sección 5.3), en orden de número de mesa. Una mesa con demora que además pide ayuda lleva una sola píldora, la de su nivel, con el icono `support_agent` después del número.
- **Píldora:** 32 dp de alto, radio de píldora, relleno horizontal de 12 dp, el icono de 20 dp y "Mesa 7" en `--texto-chico-fuerte`, con un área táctil de 48 dp.
  - **Segundo nivel:** fondo Rojo 100, texto Negro Nocturno e icono `warning`.
  - **Tercer nivel:** fondo Rojo 700, texto blanco e icono `error`; alterna con Rojo 800 en fase con las tarjetas (DS-21).
  - **Pide ayuda:** fondo blanco con borde Negro Nocturno de 1 dp, texto Negro Nocturno e icono `support_agent`. No es igual a la píldora "Pide ayuda" de la tarjeta, que con HU-10 se toca para marcar "Atendido" (DS-13): esta solo lleva a la mesa.
- **Marcas de "Atendido":** con HU-10, una mesa marcada como atendida en esta tablet no lleva píldora por la ayuda, igual que su tarjeta (sección 5.1). Antes de HU-10, el pedido de ayuda queda en `true` hasta que se cierra la mesa (O1), así que la píldora de ayuda solo tiene sentido junto con "Atendido".
- **Al tocarla:** lleva a "Órdenes", a la pestaña donde está la mesa, con su tarjeta a la vista.
- **Si no entran:** la última dice "+3", en Gris 100 con texto Negro Nocturno, y lleva a "Órdenes".
- **Sin mesas para avisar:** en "Órdenes", la franja queda vacía; en "Pagos" dice "Ninguna mesa con demora ni pedido de ayuda" en `--texto-chico` Gris 600.
- **Textos:** "Mesa %d" · "+%d". Descripción accesible del grupo: "Mesas que necesitan atención"; de cada píldora, la mesa y el motivo: "Mesa %d, segundo umbral superado" / "Mesa %d, tercer umbral superado" / "Mesa %d, pide ayuda".
- **Colores:** los de la cabecera de cada nivel y los neutros: no agrega colores ni pares.
