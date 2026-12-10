# TK-11 · Inicio de sesión: pantalla, errores, rechazo y sesión guardada

| | |
|---|---|
| **Tipo** | Frontend (app) |
| **Origen** | [HU-01](../historias/HU-01-iniciar-sesion.md) · Iniciar sesión y mantenerla todo el turno (RF-1, RF-2), sin la renovación |
| **Diseño** | [I-02](../../design/inicio-de-sesion.png) completo · [I-01](../../design/inicio-de-sesion/I-01.png) inicial · [I-03](../../design/inicio-de-sesion/I-03.png) en curso · [I-04](../../design/inicio-de-sesion/I-04.png) datos incorrectos · [I-05](../../design/inicio-de-sesion/I-05.png) sin conexión · [I-06](../../design/inicio-de-sesion/I-06.png) no es mozo · [I-07](../../design/inicio-de-sesion/I-07.png) teclado abierto (DP-105) |

## Objetivo

Que el mozo entre con su email y su contraseña a la operación de su restaurante, que quien no es mozo no llegue a ninguna pantalla de la operación, y que la sesión sobreviva a un reinicio. Se verifica sobre "Órdenes", que ya existe (DP-30).

## Criterios heredados

- [HU-01.c1](../historias/HU-01-iniciar-sesion.md#criterios-de-aceptación) · Entrar con email y contraseña.
- [HU-01.c2](../historias/HU-01-iniciar-sesion.md#criterios-de-aceptación) · Rechazo de quien no es mozo.
- [HU-01.h1](../historias/HU-01-iniciar-sesion.md#criterios-de-aceptación) · Credenciales incorrectas.
- [HU-01.h2](../historias/HU-01-iniciar-sesion.md#criterios-de-aceptación) · Sin conexión al entrar.
- [HU-01.h3](../historias/HU-01-iniciar-sesion.md#criterios-de-aceptación) · La sesión sobrevive a un reinicio.
- [HU-01.h5](../historias/HU-01-iniciar-sesion.md#criterios-de-aceptación) · El rechazo no deja la sesión guardada.
- [HU-01.h6](../historias/HU-01-iniciar-sesion.md#criterios-de-aceptación) · Solo su restaurante.

## Alcance

**Incluye:**

- **Pantalla de inicio de sesión** con diseño, en español y para tablet en horizontal: email, contraseña y "Entrar"; el aviso de datos incorrectos (HU-01.h1) y el de que no hay conexión (HU-01.h2), sin salir del inicio de sesión. Reemplaza la pantalla sin diseño de [TK-04](TK-04-app-base.md).
- **Control del rol** (PA-1, 0004): si el rol que devuelve T01 no es `waiter`, cierra la sesión de Firebase, descarta el JWT, muestra el mensaje de RF-2 y no guarda nada de esa sesión.
- **Sesión guardada** (PA-3, 0005): DataStore cifrado con una clave del Android Keystore, con el JWT, su `exp`, el `restaurantId` y el rol. Junto con la sesión que guarda el SDK de Firebase, al reabrir la app entra sin pedir datos.
- **Navegación según la sesión:** sin sesión se ve solo el inicio de sesión, y ninguna pantalla de la operación, tampoco con "Atrás".
- **Un único restaurante** (PA-2): el de T01, en todas las llamadas.

**No incluye:**

- La renovación que el mozo no nota, la que falla y la sesión que vence durante un corte (HU-01.c3, HU-01.c4 y HU-01.h4): van en la ampliación, con la renovación.
- Cerrar sesión: HU-09, en la ampliación.
- HU-01.h8, campos vacíos: está entre los descartados de la historia.

## Dónde se trabaja

- **Carpetas** ([estructura.md](../../architecture/estructura.md)): `sesion/`, `comun/almacenamiento/` y la raíz del paquete base, donde la navegación decide entre el inicio de sesión y la operación.
- **Componentes** ([componentes.md](../../architecture/componentes.md), sección 1): Sesión, Pantalla de inicio de sesión y Navegación principal (solo la decisión según la sesión), y el DataStore cifrado.
- **Diseño:** las imágenes del campo "Diseño", y la [guía del sistema de diseño](../../design/sistema-de-diseno.md), secciones 4.1, 4.2, 4.4, 6.3 y 7.1. El tema y los componentes genéricos ya están en `comun/ui/`.

## Contrato que usa

Por su fila de la [tabla de trazabilidad](../../context/panel-mozos-actual.md#2-tabla-de-trazabilidad): T19 (inicio de sesión en Firebase), T01 (canje, rol y restaurante) y T05 (las mesas de su restaurante).

## Requisitos de prueba del backlog

- **Datos iniciales con dos restaurantes:** HU-01.h6 se prueba con el segundo restaurante, con mesas ocupadas por ESC-8 ([TK-08](TK-08-simulador-ordenes.md)). La cuenta que no es de mozo es de [TK-02](TK-02-datos-iniciales.md).

## Dependencias

- [TK-09](TK-09-ordenes.md): "Órdenes", sobre la que se verifican HU-01.c1, HU-01.h3 y HU-01.h6.
- [TK-08](TK-08-simulador-ordenes.md): ESC-8, para HU-01.h6.

## Pasos

1. Crear el cambio de OpenSpec, con un scenario por cada criterio heredado.
2. Escribir las pruebas primero, y verlas fallar: pruebas locales del ViewModel y de Sesión, y pruebas en el dispositivo contra la réplica local con la cuenta de mozo, la que no es de mozo, datos incorrectos, la red del emulador cortada y un reinicio de la app.
3. Escribir la pantalla de inicio de sesión, siguiendo el diseño, con sus estados de carga, de error y sin conexión.
4. Escribir el control del rol, sin dejar nada guardado.
5. Guardar la sesión en DataStore cifrado y recuperarla al abrir la app.
6. Hacer que la navegación muestre el inicio de sesión o la operación según el estado de Sesión.
7. Abrir el PR desde una rama `mc`, con capturas en la tablet de referencia y en la mínima.

## Definition of Done

- La de [Para todos](../definition-of-done.md#para-todos) y la de [Frontend](../definition-of-done.md#frontend-app).
- **Propio del ticket:**
  - Después de un rechazo, el almacenamiento privado de la app no tiene sesión de DataStore ni de Firebase.
  - El JWT, el `restaurantId` y el rol no aparecen en texto claro en el archivo de la sesión (PA-3).
  - El E2E del flujo principal, `bash android/scripts/e2e.sh`, sigue llegando al paso 2, con la pantalla nueva y sin cambiar el test (DP-107). Para eso, `campo-email` y `campo-contrasena` son el `testTag` del campo donde se escribe. Hoy el `modifier` de `CampoDeTexto` y de `CampoDeContrasena` va a la columna que también tiene el rótulo: con el `testTag` ahí, el test no puede escribir y falla en el paso 1.

## Riesgos y decisiones

- **RA-7** ([seguridad.md](../../architecture/seguridad.md)): las cuentas de prueba existen en el proyecto de Firebase de Tabbie, y sus credenciales se entregan con el formulario de entrega ([0009](../../adr/0009-publicacion-del-repo-y-credenciales.md)); "ese usuario no tiene el rol `waiter` en el backend real, así que la app lo rechaza y no llega a la operación (PA-1, HU-01.c2)".
- **PA-3, Límite:** "la sesión de Firebase queda en el almacenamiento privado de la app sin la clave del Keystore (0005, Consecuencias)".
- **Decidido (DP-30):** el resto de HU-01 va después de "Órdenes" y se verifica sobre ella.
