# TK-09 · Capturas de "Órdenes" en el emulador

Cada captura, al lado de la maqueta del estado que implementa (DP-148). Emulador `tablet-8-1280x800` (API 35), con la variante local contra la réplica de `local.env` y datos sintéticos del simulador. 1920×1200 es el mismo emulador con `wm size 1920x1200` y `wm density 240`.

Cada captura se sacó mientras un método de `OrdenesDispositivoTest` esperaba algo en pantalla, porque si la prueba duerme, Compose no dibuja. El salón no es el que prepara `ordenes-en-dispositivo.sh`: se armó a mano, con la base recién cargada, antes de correr el método.

**Cómo se repiten:**
1. **El salón,** con el simulador (`docker compose --env-file replica/entornos/local.env --profile simulador run --rm --build --no-deps simulador …`):
   - `esc-2 --mesa 1 --productos 6x2,1`;
   - `esc-2 --mesa 2 --productos 8`, o `--productos 1,6` para O-03, O-04, O-06 y O-07;
   - `esc-2 --mesa 4 --productos 4,5,3`, `esc-2 --mesa 5 --productos 6`, `esc-1 --mesa 6` y `esc-2 --mesa 7 --productos 8x2`.
2. **El método,** con `pruebas-en-dispositivo.sh local`:
   - `HU_02_h8_…` para O-03, O-04, O-06 y O-07. O-03 se saca antes de armar el salón, y O-07 después de tocar "Ingresadas".
   - `HU_02_h6_sinRespuesta_…` para O-11, a los 9 s de `docker pause` de la réplica.
3. **La captura,** con `adb exec-out screencap -p`. Para 1920×1200, antes `adb shell wm size 1920x1200` y `adb shell wm density 240`, y al terminar `reset` de los dos.

**Lo que la maqueta tiene y TK-09 no dibuja:** la cabecera de la tarjeta lleva solo "Mesa N", en el gris del nivel 0. Los comensales, la ocupación, los montos, "Pide ayuda", el cronómetro, el color de demora, "Mandar a cocina" y la insignia de "Pagos" llegan con TK-10, TK-12 y TK-14. Los productos son los de los datos iniciales, no los del salón de ejemplo de las maquetas.

**Estados que van solo como `@Preview`:** O-01 (carga), O-02 (error) y O-05 ("Ingresadas" con pedidos).
- **La carga** dura lo que tarda la primera consulta de mesas después de iniciar sesión, unos 200 ms.
- **El error** de una consulta que no sea un corte no se provoca sin tocar la réplica.
- **Un pedido en cocina** necesita "Mandar a cocina", que llega con TK-12.

## O-03 · Sin mesas ocupadas

| Maqueta | 1280×800 | 1920×1200 |
|---|---|---|
| ![O-03](../../design/ordenes/O-03.png) | ![O-03 a 1280×800](capturas/O-03-1280.png) | ![O-03 a 1920×1200](capturas/O-03-1920.png) |

## O-04 · "Pendientes" con datos

| Maqueta | 1280×800 | 1920×1200 |
|---|---|---|
| ![O-04](../../design/ordenes.png) | ![O-04 a 1280×800](capturas/O-04-1280.png) | ![O-04 a 1920×1200](capturas/O-04-1920.png) |

## O-06 · Mesa sin pedidos

En TK-09 las tarjetas son más bajas que en la maqueta, así que las dos filas entran sin desplazar. La captura queda igual a la de O-04: la mesa 6 muestra "Sin pedidos".

| Maqueta | 1280×800 | 1920×1200 |
|---|---|---|
| ![O-06](../../design/ordenes/O-06.png) | ![O-06 a 1280×800](capturas/O-06-1280.png) | ![O-06 a 1920×1200](capturas/O-06-1920.png) |

## O-07 · "Ingresadas" sin pedidos

| Maqueta | 1280×800 | 1920×1200 |
|---|---|---|
| ![O-07](../../design/ordenes/O-07.png) | ![O-07 a 1280×800](capturas/O-07-1280.png) | ![O-07 a 1920×1200](capturas/O-07-1920.png) |

## O-11 · Sin conexión

La réplica en pausa (`docker pause`), a los 9 s.

| Maqueta | 1280×800 | 1920×1200 |
|---|---|---|
| ![O-11](../../design/ordenes/O-11.png) | ![O-11 a 1280×800](capturas/O-11-1280.png) | ![O-11 a 1920×1200](capturas/O-11-1920.png) |
