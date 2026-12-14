# TK-12 · Capturas de "Mandar a cocina" en el emulador

Cada captura está al lado de la maqueta del estado que implementa (DP-174). Se sacaron en el emulador `tablet-8-1280x800` (API 35), con la variante local contra la réplica de `local.env` y datos sintéticos del simulador. Las de 1920×1200 son del mismo emulador con `wm size 1920x1200` y `wm density 240`.

Cada captura se saca mientras un método de `MandarACocinaDispositivoTest` espera algo en pantalla: la prueba pide la captura con `tabbie-cocina.captura.<nombre>` y espera `tabbie-cocina.capturada.<nombre>` (DP-173).

**Cómo se repiten:** `bash android/scripts/cocina-en-dispositivo.sh`, y después con `--1920`. El script hace por su cuenta todo lo de cada método:
- recrea la base con `local.env`;
- prepara la mesa 4 con ESC-2 y un comensal;
- hace de máquina;
- saca las capturas.

| Captura | Método | Qué hace la máquina |
|---|---|---|
| O-12, O-12b | `h5` | Nada: la prueba toca "Mandar a cocina" dos veces y espera el aviso al pie; O-12b, después de tocar "Ingresadas" |
| O-13 | `o13` | Nada: la prueba frena la acción con el punto de espera (DP-172) |
| O-14 | `o14` | `docker pause` de la réplica con la acción frenada; la suelta y espera "Actualizando…" |
| O-15 al pie | `h2` | ESC-7 cancela la Pasta con la acción frenada; la réplica la rechaza con 409 |
| O-16 | `o16` | ESC-2 confirma un Agua mineral del mismo comensal con la acción frenada |

**Lo que la maqueta tiene y TK-12 no dibuja:** la cabecera de la tarjeta lleva solo "Mesa N", como en TK-09. Los comensales, la ocupación, los montos, "Pide ayuda", el cronómetro y la insignia de "Pagos" llegan con TK-10, TK-11 y TK-14. Las maquetas de O-13 a O-16 están desplazadas hasta el pie de la mesa 4 y tienen otras mesas. Acá hay una sola mesa, la 4, con los productos de los datos iniciales.

**O-14 lleva la franja "Sin conexión":** la réplica está pausada, y el Monitor de conexión la muestra mientras la acción espera su respuesta. La maqueta no la tiene.

**O-15 en la tarjeta va solo como `@Preview` (`OrdenesEnvioAMedias`):** un pedido que la réplica rechaza y que sigue `confirmed` no se provoca sin tocar la réplica. En el dispositivo, el rechazado es el que canceló el comensal, así que la mesa sale de "Pendientes" y el aviso va al pie (DP-169, DP-170).

## O-12 · "Mandar a cocina" terminado

| Maqueta | 1280×800 | 1920×1200 |
|---|---|---|
| ![O-12](../../design/ordenes/O-12.png) | ![O-12 a 1280×800](capturas/O-12-1280.png) | ![O-12 a 1920×1200](capturas/O-12-1920.png) |

## O-12b · Terminado, en "Ingresadas"

| Maqueta | 1280×800 | 1920×1200 |
|---|---|---|
| ![O-12b](../../design/ordenes/O-12b.png) | ![O-12b a 1280×800](capturas/O-12b-1280.png) | ![O-12b a 1920×1200](capturas/O-12b-1920.png) |

## O-13 · En curso

| Maqueta | 1280×800 | 1920×1200 |
|---|---|---|
| ![O-13](../../design/ordenes/O-13.png) | ![O-13 a 1280×800](capturas/O-13-1280.png) | ![O-13 a 1920×1200](capturas/O-13-1920.png) |

## O-14 · Envío fallido

| Maqueta | 1280×800 | 1920×1200 |
|---|---|---|
| ![O-14](../../design/ordenes/O-14.png) | ![O-14 a 1280×800](capturas/O-14-1280.png) | ![O-14 a 1920×1200](capturas/O-14-1920.png) |

## O-15 · Envío a medias, con la mesa fuera de "Pendientes"

| Maqueta (en la tarjeta) | 1280×800 | 1920×1200 |
|---|---|---|
| ![O-15](../../design/ordenes/O-15.png) | ![O-15 al pie a 1280×800](capturas/O-15-al-pie-1280.png) | ![O-15 al pie a 1920×1200](capturas/O-15-al-pie-1920.png) |

## O-16 · Pedido que llegó durante el envío

| Maqueta | 1280×800 | 1920×1200 |
|---|---|---|
| ![O-16](../../design/ordenes/O-16.png) | ![O-16 a 1280×800](capturas/O-16-1280.png) | ![O-16 a 1920×1200](capturas/O-16-1920.png) |

## HU-04.c1 · El E2E del flujo principal

La captura del final de `bash android/scripts/e2e.sh` (`FlujoPrincipalE2ETest`, congelado), corrido de nuevo después de los arreglos de la revisión adversarial. La salida y el registro de diagnóstico están en [e2e.txt](e2e.txt).

| Maqueta | 1280×800 |
|---|---|
| ![O-12b](../../design/ordenes/O-12b.png) | ![El final del E2E a 1280×800](capturas/e2e-final-1280.png) |
