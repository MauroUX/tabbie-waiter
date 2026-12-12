# TK-09 · Capturas de "Órdenes" en el emulador

Cada captura, al lado de la maqueta del estado que implementa (DP-148). Emulador `tablet-8-1280x800` (API 35), con la variante local contra la réplica de `local.env` y datos sintéticos del simulador. 1920×1200 es el mismo emulador con `wm size 1920x1200` y `wm density 240`.

Cada captura se sacó mientras una prueba de `OrdenesDispositivoTest` esperaba algo en pantalla: la prueba inicia sesión con la cuenta de prueba, y la máquina prepara los datos y corta la réplica.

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
