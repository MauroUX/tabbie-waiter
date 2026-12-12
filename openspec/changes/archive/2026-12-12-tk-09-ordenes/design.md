## Context

- **Lo que hay:** `MainActivity` muestra el inicio de sesión de TK-04 o `SalonConectado`, que dibuja `PantallaSalon`: el aviso sin conexión arriba y una `LazyColumn` (`lista-mesas`) con "Mesa N" por mesa. `RepositorioDeSalon` consulta T05 cada 1 s (es el sondeo del Monitor de conexión), expone `EstadoSalon` (`Cargando`, `ConMesas`, `SinMesas`, `Error`) y arma `MesaActiva(numero, sesionDeMesaId, pedidos)` con `Pedido(id, estado)`. Los `canceled` se conservan en `pedidos`, con estado `CANCELADO`.
- **Lo que no se toca:** TK-07 trabaja en paralelo sobre `comun/red/` (salvo `ModelosDeRed.kt`) y llama a `RepositorioDeSalon.consultarMesas(origen): ResultadoMesas`, cuya firma no cambia. `cobros/` tampoco se toca. El E2E está congelado (DP-107).
- **Lo que pide el diseño:** O-01 a O-07 y O-11, con la guía (secciones 1.2, 4.5, 4.6, 4.9, 4.11, 5.1, 6 y 7.2). Las imágenes muestran también la cabecera completa, los montos, "Pide ayuda", el cronómetro, "Mandar a cocina" y la insignia de "Pagos", que son de TK-10, TK-12 y TK-14: en TK-09 la tarjeta lleva "Mesa N" en la cabecera del nivel 0 y los pedidos.
- **Tests de antes que dependen de lo que cambia:** varios tests de TK-04 a TK-06 construyen `MesaActiva(1, 11)` y `Pedido(601, EstadoDePedido.CONFIRMADO)` por posición, y algunos comparan el estado entero del Salón con respuestas de T05 que traen `total`.

## Goals / Non-Goals

**Goals:**

- Navegación principal y "Órdenes" como en las imágenes, en 960 × 600 dp y en 1280 × 800 dp, sin desplazamiento horizontal.
- Salón: lee de T05 lo que la pantalla necesita, separa por pestaña y por categoría, con un orden estable.
- La tarjeta en piezas, para que TK-10 y TK-12 sumen lo suyo sin rehacerla.
- Los ocho criterios con su prueba, y WS-c1 y SEG-c7 mirando la pantalla nueva.

**Non-Goals:**

- Los datos de la tarjeta, la demora y el cronómetro (TK-10), "Mandar a cocina" (TK-12), "Pagos" (TK-14), el inicio de sesión con diseño (TK-11), la ampliación.
- Cambiar el contrato, la consulta periódica, el Monitor o los eventos.

## Decisions

### D1 · Qué se lee de T05 (DP-140)

`ModelosDeRed.kt` suma, siempre con valores por defecto, así un campo que falta no tira la consulta:

| Clase | Campos nuevos |
|---|---|
| `SesionDeMesaDeRed` | `total: BigDecimal?` (con `Monto`, del texto del JSON), por defecto `null` |
| `PedidoDeRed` | `items: List<ItemDeRed>`, por defecto vacía |
| `ItemDeRed` (nueva) | `id: Int`, `quantity: Int`, `product: ProductoDeRed?`, `selectedOptions: List<OpcionElegidaDeRed>` |
| `ProductoDeRed` (nueva) | `name: String`, `category: String?` |
| `OpcionElegidaDeRed` (nueva) | `id: Int`, `values: List<ValorDeOpcionDeRed>` |
| `ValorDeOpcionDeRed` (nueva) | `id: Int`, `description: String` |

- **No se declara** nada de O4 ni lo que no se usa: ni `users`, ni `user` del pedido, ni `note`, ni `price`, ni `restaurant`. El cliente ya ignora lo desconocido (`ignoreUnknownKeys`).
- **`category` nula, vacía o igual a "Otros"** (comparada con el mismo `Collator` de D2) y **`product` nulo:** el ítem va en el bloque **"Otros"**, que es uno solo y el último de la tarjeta. Sin producto, la fila dice **"Producto sin nombre"**. Se muestra igual, porque esconder un ítem le esconde al mozo algo que el comensal pidió.
- **Dominio:** `Pedido` suma `items: List<ItemDePedido> = emptyList()`, y `MesaActiva`, `total: BigDecimal? = null`, al final y con valor por defecto, así `consultarMesas` y los que construyen esos tipos por posición siguen compilando. `ItemDePedido(id, cantidad, producto: String?, categoria: String?, opciones: List<String>)`.

### D2 · El orden (DP-141)

- **Tarjetas:** por número de mesa, ascendente (guía, sección 1.2).
- **Categorías:** alfabético en español, con `Collator` de `es` en fuerza primaria (sin distinguir mayúsculas ni tildes), y "Otros" al final. Coincide con las imágenes ("Bebidas" antes que "Entradas"; "Entradas" antes que "Principales").
  - Alternativa descartada: el orden del menú. La réplica no tiene orden de menú, y el orden de llegada cambiaría con cada pedido nuevo.
- **Filas dentro de una categoría:** por id del pedido y, dentro del pedido, por id del ítem. Los ids no cambian entre consultas, así T05 en otro orden da la misma pantalla.
- **Opciones de una fila:** por id de la opción elegida y por id del valor, unidas con " · ".
- **Una fila por ítem,** sin juntar dos ítems iguales de pedidos distintos: cada pedido se manda a cocina (TK-12) y se cancela (HU-12) por separado.

### D3 · Qué mesa va en cada pestaña (DP-142)

| Mesa | "Pendientes" | "Ingresadas" |
|---|---|---|
| Con algún `confirmed` | Sí, con sus `confirmed` | Solo si además tiene `in_kitchen` |
| Con algún `in_kitchen` y ningún `confirmed` | No | Sí, con sus `in_kitchen` |
| Sin pedidos, o con todos `canceled` (o en estados desconocidos) | Sí, con "Sin pedidos" | No |

- **Un pedido `confirmed` o `in_kitchen` sin ítems** (T05 sin `items`, que DP-140 admite): en su pestaña, una fila **"Pedido sin detalle"** en el bloque "Otros", sin cantidad. Decir "Sin pedidos" contradiría por qué la mesa está en la pestaña. `FilaDeOrden.itemId` es nulo en esa fila, y `FilaDePedido` acepta `cantidad` nula (sin "N ×"), con su `@Preview` `FilaDePedidoSinDetalle`.

- **Pestaña vacía con mesas ocupadas:** "Pendientes" muestra el estado vacío con el icono de "Órdenes", **"No hay pedidos pendientes"** y **"Los pedidos que confirmen los comensales aparecen acá."**; "Ingresadas", el de O-07. "No hay mesas ocupadas" sería falso ahí. El texto nuevo entra en la guía, sección 6.3.
- **Sin mesas ocupadas** (`SinMesas`): las dos pestañas muestran O-03.
- **Dónde vive:** en Salón, como propiedades calculadas de `MesaActiva` (`pendientes` e `ingresadas`, cada una una lista de `GrupoDeCategoria(nombre, filas)` o vacía) y una función que da las mesas de una pestaña. Son funciones puras sobre el estado que ya expone el repositorio: no cambian `consultarMesas` ni el registro.
- **La pestaña elegida** vive en `SalonViewModel` (`pestana: StateFlow<Pestana>`, `elegirPestana`), en memoria. Abre en `PENDIENTES`. No vuelve a "Pendientes" al ir y volver de "Pagos": el ViewModel es de la actividad.

### D4 · El total (DP-143)

Salón lee `total` en `MesaActiva.total`, y HU-02.h8 lo comprueba en el estado del Salón: en la suite, con MockWebServer; en el dispositivo, leyendo el estado del repositorio único con un punto de entrada de Hilt declarado en `app/src/debug/` (`AccesoAlSalonDePrueba`), que no llega al APK de las otras compilaciones. TK-10 lo dibuja.

### D5 · La navegación principal (raíz del paquete)

- `NavegacionPrincipal(seccion, sinConexion, alElegirSeccion, contenido)`, sin estado, y `NavegacionConectada`, con la sección en `rememberSaveable` y la conexión de un `NavegacionViewModel` que lee `MonitorDeConexion.estado`.
- **Estructura** (guía, 1.2 y 4.9): la barra de 80 dp a la izquierda, de alto completo; a la derecha, el aviso sin conexión (48 dp, solo durante un corte) y debajo el contenido.
- **El aviso sale de la pantalla del Salón:** así está en "Órdenes" y en "Pagos" sin que cada pantalla lo maneje. `SalonViewModel.conexion` se va.
- `MainActivity` muestra `NavegacionConectada` con la sesión, y el inicio de sesión sin ella.
- `NavegacionConectada(viewModel, ordenes = { OrdenesConectada() })`: el contenido de "Órdenes" entra por parámetro, así un test monta la navegación con un `SalonViewModel` real, sin Hilt, y comprueba que la pestaña sobrevive a ir y volver de "Pagos" (HU-02.c1).

### D6 · "Pagos" hasta TK-14 (DP-147)

Se puede tocar: queda activa y muestra el estado vacío con el icono `payments`, **"Pagos todavía no está disponible"** y **"Por ahora, sigue las mesas en Órdenes."**. Es provisorio: el texto no entra en la guía y TK-14 lo reemplaza por P-01 a P-04. Deshabilitar el ítem obligaría a inventar un estado de la barra que la guía no tiene.

### D7 · La pantalla "Órdenes"

- `PantallaOrdenes(estado: EstadoSalon, pestana, alElegirPestana, alVolverACargar)`, sin estado, con un `when` exhaustivo. `OrdenesConectada` la conecta con `SalonViewModel`. Reemplaza `PantallaSalon` y `SalonConectado`, que se borran.
- **Franja de pestañas** (DS-19): blanca, de 48 dp, de lado a lado, con divisor debajo; cada pestaña de 160 dp de ancho mínimo, `Modifier.selectable(selected, role = Tab)`.
- **Grilla:** `LazyVerticalGrid` con `GridCells.Adaptive(264 dp)`, separación de 12 dp y margen de 16 dp (16 dp debajo de la franja). Da 3 columnas en 960 dp y 4 en 1280 dp. `testTag` `grilla-mesas`. Las tarjetas de una fila se alinean arriba.
- **Estados:** carga (O-01) con "Cargando mesas…"; error (O-02); vacío (O-03); pestaña vacía (D3); con datos (O-04, O-05, O-06). Las pestañas se ven en todos.
- **`testTag`:** `navegacion-principal`, `aviso-sin-conexion`, `grilla-mesas`, `mesa-N` en la tarjeta, `pestana-pendientes`, `pestana-ingresadas`, `item-ordenes`, `item-pagos`. Los textos visibles, los de la guía, sección 6.3.

### D8 · La tarjeta en piezas (DP-146)

En `comun/ui/componentes/`, sin depender de `salon/`:

| Pieza | Qué es | Quién la completa |
|---|---|---|
| `TarjetaDeMesa(numero, modifier, colorCabecera = demora0, colorTextoCabecera = texto, accesorioDeCabecera = {}, datosDeCabecera = {}, cuerpo)` | La superficie, el radio y la elevación; la cabecera con "Mesa N" y un lugar a la derecha (el cronómetro) y debajo (comensales y ocupación); el cuerpo | TK-10 pasa el color, el cronómetro y los datos |
| `SeccionDePedidos(sinPedidos, contenido)` | El título "Pedidos" y debajo los bloques, o "Sin pedidos" | HU-12 suma "Cancelar pedidos" a la derecha del título |
| `BloqueDeCategoria(nombre, contenido)` | El bloque Gris 100 con radio 8 | — |
| `FilaDePedido(cantidad, nombre, opciones)` | "2 × Bastones de muzzarella" y las opciones debajo | — |
| `BarraLateral` e `ItemDeBarraLateral(icono, rotulo, activo, alTocar)` | La barra de la sección 4.6 | TK-14 suma la insignia |
| `Pestana(texto, activa, alTocar)` | La pestaña de la sección 4.5 | HU-03 suma la insignia |

En `salon/`, `TarjetaDeOrdenes(mesa, grupos, modifier, pie = {})` arma la tarjeta: el cuerpo es la sección de pedidos y, debajo, `pie`. TK-10 suma los montos y la ayuda arriba de los pedidos; TK-12 pasa "Mandar a cocina" en `pie`.

### D9 · Recursos

- Iconos `ic_payments.xml` (Material Symbols, Apache 2.0, como `ic_receipt_long`).
- Logo: `docs/design/maquetas/recursos/logo.png` copiado a `res/drawable-nodpi/logo_tabbie.png`, dibujado a 40 dp.
- Textos del Salón reescritos con los de la guía ("No hay mesas ocupadas" sin punto, con su línea; "No se pudieron cargar las mesas" con "La app vuelve a consultar sola en unos segundos."), en tú.

### D10 · Tests del dispositivo que cambian (DP-144)

- **`WsC1DispositivoTest`:** pide `grilla-mesas` a la vista en lugar de `lista-mesas`; lo demás (`mesa-1`, `mesa-2`, ninguna de la 3 a la 8, el registro) sigue igual. Motivo: la lista sin diseño se va (DoD de TK-09).
- **`SegC7DispositivoTest`, la demo:** `lista-mesas` no existe nunca desde TK-09, así que la comprobación pasaría siempre. La reemplaza una que se ve: después de "No hay conexión", `campo-email` está a la vista y `navegacion-principal` no existe.

### D11 · Cómo se corta la comunicación en el dispositivo (DP-145)

- **Comprobado antes de escribir el test** (2026-12-12, emulador API 35): con `cmd connectivity airplane-mode enable`, una petición del dispositivo a `10.0.2.2:3000` falla con `Network is unreachable`; con `disable`, vuelve a responder. Con `docker pause tabbie-waiter-replica-1`, la conexión se acepta y no llega respuesta en 5 s; con `unpause`, vuelve a responder.
- **Sin red:** la prueba prende y apaga el modo avión desde el shell de la instrumentación. El reloj de los 5 s arranca cuando el shell de la instrumentación vuelve a recibir respuesta de la réplica (`nc`, cada 200 ms): "al volver la conexión" es eso, y no el momento del comando, porque el emulador tarda en volver a conectarse.
- **Sin respuesta:** lo hace la máquina, con `docker pause` y `docker unpause`. Justo antes de cada uno escribe la hora del dispositivo en ms (`adb shell date +%s%3N`) en el archivo `.pausada` o `.reanudada`, y la prueba cuenta el corte y la vuelta desde esas horas, no desde que ve el archivo: así lo que tarda el aviso entre la máquina y la prueba no se descuenta. La pausa no deja que el simulador confirme un pedido, así que en esta forma "las mesas se actualizan" es la consulta de la reconexión, después del aviso.
- **Los tiempos:** el aviso, no antes de 5 s ni después de 8 s del corte (6,5 s del Monitor y el margen del sondeo y del dibujo); la vuelta, 5 s o menos. La prueba anota los dos en Logcat con la etiqueta `TabbiePrueba` (`tiempo paso=<paso> que=<aviso|vuelta> ms=<n>`), y el script los copia a la evidencia.
- El pedido nuevo de durante el corte lo confirma el simulador (`esc-2 --mesa 1 --invitado <guestId>`), que habla con la réplica desde la máquina.

### D12 · Las pruebas de "Órdenes" en el dispositivo (DP-149)

- **`OrdenesDispositivoTest`,** en el paquete `com.tabbie.waiter.ordenes`, que `pruebas-en-dispositivo.sh` excluye al correr todas (como `e2e` y `medicion`), porque necesitan la máquina al lado.
- **`android/scripts/ordenes-en-dispositivo.sh`:** comprueba lo que necesita, recrea la base con `local.env` (`down -v` y `up --build --wait`, como `e2e.sh`), y corre cada método por separado (`-e class Clase#metodo`), con los datos de cada uno preparados antes y los datos de la app borrados.
- **Dentro de un método, la prueba y la máquina se hablan con archivos de `/data/local/tmp`:** la prueba crea `tabbie-ordenes.<paso>.listo` desde su shell; la máquina lo ve con `adb shell ls`, hace lo suyo y crea `tabbie-ordenes.<paso>.hecho`. Los ids que necesita la máquina (el `guestId` y el pedido para ESC-7) salen del registro del simulador (`--registro`), nunca de la app.
- **Las esperas** son con condición y con tope (30 s para HU-02.h1 y HU-02.h8; 5 s para la vuelta de HU-02.h6), medidas con `SystemClock.elapsedRealtime()` del dispositivo.
- **Las evidencias** (salida, registro de diagnóstico y tiempos de `TabbiePrueba`, todo filtrado sin emails ni JWT) quedan en `docs/evidencias/tk-09/`.

### D13 · Capturas (DP-148)

- **`@Preview`** en `app/src/debug/`, con los datos del salón de ejemplo de `docs/design/README.md`: uno por estado a 960 × 600 dp (DP-106) y, para O-01 a O-07 y O-11, uno más a 1280 × 800 dp (sufijo `Referencia`). O-06 muestra la segunda fila (mesas 5, 6 y 7), porque un `@Preview` no se desplaza.
- **`CapturasTest`** toma el tamaño del `@Preview` cuando es mayor que 960 × 600 dp (`RuntimeEnvironment.setQualifiers`). Los de 960 × 600 dp siguen con la configuración de hoy, así ninguna referencia existente cambia.
- **En el emulador,** a 1280×800 (el AVD) y a 1920×1200 (`wm size 1920x1200` y `wm density 240` sobre el mismo emulador, y `reset` al terminar): O-03, O-04, O-06 (desplazada hasta abajo, si la grilla no entra entera), O-07 y O-11, sacadas mientras una prueba de `OrdenesDispositivoTest` espera algo en pantalla (si la prueba duerme, Compose no dibuja). O-01 va solo como `@Preview`: la carga dura lo que tarda la primera T05 después de iniciar sesión, unos 200 ms, y ni la pausa de la réplica ni el modo avión llegan antes. O-02 y O-05 también: un error de T05 que no sea un corte, o pedidos en cocina, no se pueden provocar sin cambiar la réplica o la base a mano, y "Mandar a cocina" llega con TK-12.
- Van en `docs/evidencias/tk-09/capturas/`, cada una al lado de su maqueta en `docs/evidencias/tk-09/capturas.md`.

## Risks / Trade-offs

- **[El modo avión puede tardar en devolver la red]** → el reloj de la vuelta arranca cuando la réplica vuelve a responder al dispositivo (D11), y la evidencia anota lo que tardaron el aviso y la vuelta.
- **[Los tests de antes que comparan el estado entero del Salón]** con respuestas que traen `total` dejan de coincidir → `android-test-writer` los ajusta, con el motivo, y quedan congelados con los nuevos.
- **[El estado vacío de "Pendientes" con mesas no está dibujado]** → usa la pieza de vacío de la guía (4.11) con un texto nuevo, que entra en la guía en este PR (DP-142).
- **[O-02 y O-05 sin captura en el emulador]** → quedan como `@Preview` a los dos tamaños (D13).
- **[`performScrollTo` del E2E sobre una grilla perezosa]** → la grilla expone el desplazamiento por semántica; si TK-12 encuentra que no alcanza, lo resuelve sin tocar esta pantalla más que en `pie`.
- **[`down -v` del script]** borra la base de la réplica del puerto 3000, que en esta ola es de esta sesión.
