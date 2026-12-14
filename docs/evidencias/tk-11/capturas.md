# TK-11 · Capturas del inicio de sesión en el emulador

Cada captura, al lado de la maqueta del estado que implementa (DP-105, DP-184). Emulador `tablet-8-1280x800` (API 35), con la variante local contra la réplica de `local.env` y las cuentas de prueba de `example.com`. 1920×1200 es el mismo emulador con `wm size 1920x1200` y `wm density 240`, que el script pone y restaura.

Cada captura la saca un método de `SesionDispositivoTest` mientras espera algo en pantalla, con `Dispositivo.capturar(<nombre>)`; el script la baja y la borra del dispositivo.

**Cómo se repiten:** `bash android/scripts/sesion-en-dispositivo.sh --capturas 1280` (o `1920`), con `CONTRASENA_MOZO1_R1` y `CONTRASENA_USUARIO_R1` cargadas. Hace `down -v` y recrea la base. Sin pasos, corre todos más `i03`; con pasos, `i03` hay que pedirlo.

| Estado | De qué método sale |
|---|---|
| I-01 · Inicial | `HU_01_h5_…`, al reabrir después del rechazo |
| I-02 · Completo | `HU_01_c1_…`, después de escribir la cuenta, cerrar el teclado y ver "Entrar" habilitado |
| I-03 · En curso | `I_03_entrandoConLaReplicaPausada`, con `docker pause` de la réplica |
| I-04 · Datos incorrectos | `HU_01_h1_…` |
| I-05 · Sin conexión | `HU_01_h2_…`, en modo avión |
| I-06 · No es mozo | `HU_01_c2_…` |
| I-07 · Teclado abierto | `RNF_10_…`, con `show_ime_with_hard_keyboard` en 1 |

**Lo que se ve distinto de la maqueta y no es de la pantalla:**
- La barra de estado y la de navegación del sistema, y el teclado de Android, más alto que el de la maqueta. Con el teclado abierto, la pantalla deja a la vista el campo con foco y "Entrar" con el margen de la tarjeta debajo (I-07).
- En I-02 el campo de la contraseña conserva el foco, con su borde oscuro: la prueba cierra el teclado, pero no le quita el foco al campo.
- En I-02, I-03 y I-05 el email es el de la cuenta de prueba, no el de la maqueta.

## I-01 · Inicial

| Maqueta | 1280×800 | 1920×1200 |
|---|---|---|
| ![I-01](../../design/inicio-de-sesion/I-01.png) | ![I-01 a 1280×800](capturas/I-01-1280.png) | ![I-01 a 1920×1200](capturas/I-01-1920.png) |

## I-02 · Completo

| Maqueta | 1280×800 | 1920×1200 |
|---|---|---|
| ![I-02](../../design/inicio-de-sesion.png) | ![I-02 a 1280×800](capturas/I-02-1280.png) | ![I-02 a 1920×1200](capturas/I-02-1920.png) |

## I-03 · En curso

| Maqueta | 1280×800 | 1920×1200 |
|---|---|---|
| ![I-03](../../design/inicio-de-sesion/I-03.png) | ![I-03 a 1280×800](capturas/I-03-1280.png) | ![I-03 a 1920×1200](capturas/I-03-1920.png) |

## I-04 · Datos incorrectos

| Maqueta | 1280×800 | 1920×1200 |
|---|---|---|
| ![I-04](../../design/inicio-de-sesion/I-04.png) | ![I-04 a 1280×800](capturas/I-04-1280.png) | ![I-04 a 1920×1200](capturas/I-04-1920.png) |

## I-05 · Sin conexión

| Maqueta | 1280×800 | 1920×1200 |
|---|---|---|
| ![I-05](../../design/inicio-de-sesion/I-05.png) | ![I-05 a 1280×800](capturas/I-05-1280.png) | ![I-05 a 1920×1200](capturas/I-05-1920.png) |

## I-06 · No es mozo

| Maqueta | 1280×800 | 1920×1200 |
|---|---|---|
| ![I-06](../../design/inicio-de-sesion/I-06.png) | ![I-06 a 1280×800](capturas/I-06-1280.png) | ![I-06 a 1920×1200](capturas/I-06-1920.png) |

## I-07 · Teclado abierto

| Maqueta | 1280×800 | 1920×1200 |
|---|---|---|
| ![I-07](../../design/inicio-de-sesion/I-07.png) | ![I-07 a 1280×800](capturas/I-07-1280.png) | ![I-07 a 1920×1200](capturas/I-07-1920.png) |
