## Why

[TK-09](../../../docs/backlog/tickets/TK-09-ordenes.md) (issue #10): hoy, con la sesión iniciada, la app muestra una lista sin diseño con el número de cada mesa, y nada más. El mozo no ve los pedidos de cada mesa, ni si están por mandar a cocina o ya en cocina. TK-09 trae la navegación principal y "Órdenes", la primera pantalla con diseño del lote 1 (DP-30), sobre la consulta periódica, los eventos y el Monitor de conexión que dejaron TK-05 y TK-06.

## What Changes

- **Navegación principal** (raíz del paquete): la barra lateral de la guía con "Órdenes" y "Pagos", y el aviso sin conexión arriba del contenido, de lado a lado a la derecha de la barra. El aviso sale de la pantalla del Salón y pasa a la navegación, así se ve en cualquier pantalla de la operación.
- **"Pagos"** se puede tocar y muestra un estado provisorio hasta TK-14 (DP-147).
- **Pantalla "Órdenes"** (`salon/`), que reemplaza la lista sin diseño: pestañas "Pendientes" e "Ingresadas", abre en "Pendientes", una grilla de tarjetas con desplazamiento vertical, una tarjeta por mesa ocupada con "Mesa N" y sus pedidos agrupados por categoría, y los estados de carga, error, vacío, pestaña vacía y sin conexión (O-01 a O-07 y O-11).
- **Salón lee más de T05:** de cada pedido, sus ítems con la cantidad, el producto con su nombre y su `category`, y las opciones elegidas; de cada sesión, su `total` (DP-140, DP-143). Sigue sin declarar los campos de O4.
- **Salón separa los pedidos por pestaña y por categoría,** descarta los `canceled` y decide qué mesa va en cada pestaña (DP-141, DP-142).
- **Componentes nuevos** en `comun/ui/componentes/`: barra lateral, pestañas, tarjeta de mesa en piezas (para que TK-10 y TK-12 la completen sin rehacerla, DP-146), bloque de categoría y fila de pedido.
- **Textos:** los del Salón pasan al registro de la guía (tú) y a sus textos literales; se suma el de "Pendientes" vacía con mesas ocupadas, que la guía no tenía (DP-142).
- **Pruebas en el dispositivo:** HU-02.h1, HU-02.h6, HU-02.h7 y HU-02.h8 contra la réplica, con un script que prepara los datos y mueve el simulador, la red del emulador y la réplica mientras la prueba mira la pantalla (DP-145, DP-149).
- **WS-c1 y SEG-c7 en el dispositivo:** la lista sin diseño se va, así que WS-c1 mira la grilla de "Órdenes", y SEG-c7 comprueba que el mozo sigue en el inicio de sesión, algo que se ve (DP-144).
- **Capturas** de cada estado a 960 × 600 dp y a 1280 × 800 dp, y en el emulador a 1280×800 y 1920×1200 (DP-148).

## Capabilities

### New Capabilities

- `ordenes`: la navegación principal y la pantalla "Órdenes", con los criterios HU-02.c1, HU-02.c2, HU-02.c3, HU-02.h1, HU-02.h2, HU-02.h6, HU-02.h7 y HU-02.h8.

### Modified Capabilities

- `app-base`: los scenarios de WS-c1 y SEG-c7 dejan de mirar la lista sin diseño (DoD de TK-09: "La lista sin diseño del skeleton deja de usarse"). Los criterios no cambian.

## No alcance

- Los datos de la tarjeta (comensales, total en pantalla, lo pagado, "Sin consumo", tiempo de ocupación, ayuda), el color de la demora y el cronómetro: TK-10. El `total` se lee en Salón, pero no se dibuja.
- "Mandar a cocina": TK-12. El E2E del flujo principal sigue fallando en su paso 3.
- El contenido de "Pagos" y su insignia: TK-14.
- El inicio de sesión con diseño (TK-11): "Órdenes" se abre después del inicio de sesión sin diseño de TK-04.
- Las notas de los ítems (`note`) y quién hizo cada pedido: ningún criterio los pide.
- La ampliación: HU-03, HU-05, HU-09, HU-10, HU-11 y HU-12.
- `comun/red/`, salvo `ModelosDeRed.kt`, y `cobros/`: los cambia TK-07, que corre en paralelo. La firma de `RepositorioDeSalon.consultarMesas` no cambia.
- El E2E (`FlujoPrincipalE2ETest`) no cambia (DP-107).

## Impact

- **App:** `MainActivity`, una navegación principal nueva en la raíz del paquete, `salon/` (modelos, repositorio, ViewModel y la pantalla, que pasa de `PantallaSalon` a `PantallaOrdenes`), `comun/red/ModelosDeRed.kt`, `comun/ui/componentes/`, `res/values/strings.xml` y un icono (`ic_payments`) y el logo en `res/`.
- **Pruebas:** tests locales nuevos de Salón, de la pantalla y de los componentes; los de TK-04 a TK-06 que miraban la lista o comparan el estado entero del Salón se ajustan; `CapturasTest` acepta `@Preview` a 1280 × 800 dp; WS-c1 y SEG-c7 del dispositivo cambian; una clase nueva en el dispositivo y su script.
- **Documentación:** DP-140 a DP-149 en `docs/backlog/tickets/README.md`; la guía (texto de "Pendientes" vacía); `android/CLAUDE.md` (el script nuevo); `componentes.md` y `walking-skeleton.md` donde nombran la lista sin diseño o el aviso de la pantalla del Salón.
- **Contrato:** ninguno. Solo se lee T05, que ya se consultaba.
