## Índice

0. [Ficha del proyecto](#0-ficha-del-proyecto)
1. [Descripción general del producto](#1-descripción-general-del-producto)
2. [Arquitectura del sistema](#2-arquitectura-del-sistema)
3. [Modelo de datos](#3-modelo-de-datos)
4. [Especificación de la API](#4-especificación-de-la-api)
5. [Historias de usuario](#5-historias-de-usuario)
6. [Tickets de trabajo](#6-tickets-de-trabajo)
7. [Pull requests](#7-pull-requests)

---

## 0. Ficha del proyecto

### **0.1. Tu nombre completo:**

Mauro Cocaro

### **0.2. Nombre del proyecto:**

Tabbie Waiter App

### **0.3. Descripción breve del proyecto:**

Tabbie Waiter App es una app Android para tablet con la que el mozo opera el salón: ve las mesas ocupadas y sus pedidos con la demora de cada una, manda los pedidos a cocina y confirma o elimina las solicitudes de cobro presencial. Reemplaza al panel de mozos que hoy es una sección de la app de comensales de Tabbie, con los mismos endpoints y eventos, y se prueba contra una réplica propia de ese backend.

### **0.4. URL del proyecto:**

> Puede ser pública o privada, en cuyo caso deberás compartir los accesos de manera segura. Puedes enviarlos a [alvaro@lidr.co](mailto:alvaro@lidr.co) usando algún servicio como [onetimesecret](https://onetimesecret.com/).

**Demo desplegada:**

- **La app:** el APK de la variante `demo`, en el [release `v1.0.0-demo`](https://github.com/MauroUX/tabbie-waiter/releases/tag/v1.0.0-demo). Se instala en un emulador o una tablet Android.
- **La réplica del backend:** `https://tabbie-waiter-production.up.railway.app`, en Railway, con MySQL y Redis administrados y los datos iniciales cargados.
- **Cómo se usa:** la [parte C de la sección 1.4](#parte-c--la-demo-en-railway), con el mozo de prueba de [Credenciales](#credenciales).

**El [video del recorrido del mozo](https://youtu.be/dEc0LY4Ahuk)** muestra la app en el emulador contra la réplica y el simulador. Lo que no necesita credenciales se verifica además en local, siguiendo la parte A de las [instrucciones de instalación y verificación](#14-instrucciones-de-instalación).

### 0.5. URL o archivo comprimido del repositorio

> Puedes tenerlo alojado en público o en privado, en cuyo caso deberás compartir los accesos de manera segura. Puedes enviarlos a [alvaro@lidr.co](mailto:alvaro@lidr.co) usando algún servicio como [onetimesecret](https://onetimesecret.com/). También puedes compartir por correo un archivo zip con el contenido

https://github.com/MauroUX/tabbie-waiter/tree/final-project-mc

La rama de la entrega final es `final-project-mc`.

---

## 1. Descripción general del producto

> Describe en detalle los siguientes aspectos del producto:

### **1.1. Objetivo:**

> Propósito del producto. Qué valor aporta, qué soluciona, y para quién.

Tabbie es una plataforma de pedidos y pagos para restaurantes: el comensal escanea el QR de la mesa, pide y paga desde su celular. El mozo atiende el salón con una herramienta que es una sección de esa misma app de comensales. Ese acoplamiento hace que lo que se cambia para uno afecte al otro, y ya tiene efectos en el turno: cobros que pueden quedar registrados dos veces, pedidos de ayuda que no se pueden dar por atendidos o pedidos ya cobrados que se pueden cancelar.

- **Para quién:** el mozo, único usuario de la app, que la usa durante todo el turno en una tablet que entrega el restaurante, en modo kiosco. No toma pedidos: los crea y confirma el comensal.
- **Qué aporta al mozo:** una app propia, separada de la app de comensales, que cubre el turno completo, con cobros que se registran una sola vez, avisos que se pueden atender, el salón al día aunque se corte la conexión y menos errores de operación.
- **Qué aporta al restaurante:** reemplaza el panel actual sin cambiar el resto del sistema. Usa las mismas operaciones y los mismos datos, y el backend no se modifica.

Documentos de referencia:

- [PRD del MVP](docs/prd/tabbie-waiter-mvp.md): problema, usuarios, propuesta de valor, alcance y no-alcance, requisitos funcionales y no funcionales, métricas, restricciones y supuestos.
- [Contexto del panel de mozos actual](docs/context/panel-mozos-actual.md): qué hace hoy el mozo (capacidades C1 a C14) y qué endpoints, eventos SSE, tablas y almacenamiento usa el panel, con trazabilidad hasta el código.

### **1.2. Características y funcionalidades principales:**

> Enumera y describe las características y funcionalidades específicas que tiene el producto para satisfacer las necesidades identificadas.

El MVP se organiza en siete épicas, priorizadas como Must o Should; el detalle está en el [alcance](docs/prd/tabbie-waiter-mvp.md#4-alcance-del-mvp) y los [requisitos funcionales](docs/prd/tabbie-waiter-mvp.md#6-requisitos-funcionales) del PRD. Se construyó el **lote 1** del [backlog](docs/backlog/README.md), sin el cierre de mesa (TK-16): el walking skeleton (TK-01 a TK-07) y las historias HU-01 (sin la renovación), HU-02, HU-04, HU-06 y HU-07, en los tickets TK-01 a TK-15 ([índice de tickets](docs/backlog/tickets/README.md)). La ampliación del backlog queda fuera de alcance.

| Épica | Prioridad | Qué hace el mozo | Estado |
|---|---|---|---|
| E1. Acceso del mozo | Must | Inicia sesión con email y contraseña. Solo entran mozos, y la sesión queda guardada en la tablet. | **Operativa en parte:** [HU-01](docs/backlog/historias/HU-01-iniciar-sesion.md) sin la renovación (TK-04 y TK-11). Fuera de alcance: la renovación (HU-01.c3, HU-01.c4 y HU-01.h4) y [HU-09](docs/backlog/historias/HU-09-cerrar-sesion.md), cerrar sesión |
| E2. Vista del salón en tiempo real | Must | Ve las mesas ocupadas en "Órdenes", con sus pedidos por categoría, sus comensales, el total, lo pagado, el tiempo de ocupación y un cronómetro de demora que cambia de color. | **Operativa en parte:** [HU-02](docs/backlog/historias/HU-02-mesas-activas.md) (TK-08 a TK-10), sobre los eventos y la consulta periódica del walking skeleton (TK-05 y TK-06). Fuera de alcance: [HU-03](docs/backlog/historias/HU-03-aviso-pedido-confirmado.md), el aviso de pedido confirmado |
| E3. Gestión de pedidos | Must | Manda a cocina los pedidos confirmados de una mesa. | **Operativa en parte:** [HU-04](docs/backlog/historias/HU-04-cocina-y-cancelacion.md), mandar a cocina (TK-12). Fuera de alcance: [HU-12](docs/backlog/historias/HU-12-cancelar-pedidos.md), cancelar pedidos |
| E4. Pedidos de ayuda | Should | — | **Fuera de alcance:** [HU-10](docs/backlog/historias/HU-10-pedido-de-ayuda-atendido.md). El ícono de ayuda se ve en la tarjeta (HU-02.c4), pero no se da por atendido |
| E5. Cobros | Must | Ve en "Pagos" las solicitudes de cobro presencial de cada mesa, con un indicador, y las confirma o elimina. | **Operativa en parte:** [HU-06](docs/backlog/historias/HU-06-solicitudes-y-cobros.md) (TK-13 y TK-14) y [HU-07](docs/backlog/historias/HU-07-confirmar-o-eliminar-solicitud.md) (TK-15). Fuera de alcance: [HU-05](docs/backlog/historias/HU-05-cobro-manual.md), el cobro manual, y [HU-13](docs/backlog/historias/HU-13-cobros-y-mercadopago.md), los cobros y MercadoPago |
| E6. Cierre de mesa | Must | — | **Fuera de alcance:** [HU-08](docs/backlog/historias/HU-08-cerrar-mesa.md). Su ticket, [TK-16](docs/backlog/tickets/TK-16-cerrar-mesa.md), no se hizo |
| E7. Impresora virtual de comandas | Should | — | **Fuera de alcance:** [HU-11](docs/backlog/historias/HU-11-impresora-virtual.md) |

**Funcionalidades operativas**, cada una con su verificación en la [sección 1.4](#14-instrucciones-de-instalación):

1. **Inicio de sesión del mozo** (HU-01): entra con email y contraseña, se rechaza a quien no es mozo, y la sesión sobrevive a un reinicio de la app.
2. **"Órdenes"** (HU-02): una tarjeta por mesa ocupada, con las pestañas "Pendientes" e "Ingresadas", los datos de la mesa y el cronómetro de demora en cuatro niveles.
3. **Mandar a cocina** (HU-04): un toque manda todos los pedidos confirmados de la mesa, con una petición por pedido y sin repetir ninguna, y dice qué pasó si algo falla.
4. **"Pagos"** (HU-06): las solicitudes de cobro presencial de cada mesa, al día con los eventos, con el indicador de pendientes en la navegación.
5. **Confirmar o eliminar una solicitud** (HU-07): el diálogo de confirmación, la revisión previa que evita un cobro duplicado entre dos tablets, y eliminar sin confirmación.

Las cinco se apoyan en lo mismo: la sesión del mozo, los eventos de `/sse/waiters` con la consulta periódica, el aviso de que no hay conexión con la recuperación sola, y un cliente HTTP que no repite ninguna acción (TK-05 a TK-07).

Además:

- **Requisitos no funcionales** ([sección 7 del PRD](docs/prd/tabbie-waiter-mvp.md#7-requisitos-no-funcionales)): los cambios llegan a la tablet en segundos, la app se recupera sola tras un corte, ninguna acción que cambia datos se repite sola, cada mozo ve solo su restaurante, y la tablet se usa en horizontal y en español.
- **Fuera del alcance del MVP** ([sección 5 del PRD](docs/prd/tabbie-waiter-mvp.md#5-no-alcance)): entre otros, tomar pedidos (los hace el comensal), cobrar con MercadoPago, imprimir en una impresora Bluetooth, operar sin conexión, avisos con la pantalla bloqueada y cualquier cambio en el backend.
- **Restricciones** ([sección 9 del PRD](docs/prd/tabbie-waiter-mvp.md#9-restricciones-y-supuestos)): app nativa Android para tablet, el mismo backend sin cambios y la misma autenticación que el panel actual.

### **1.3. Diseño y experiencia de usuario:**

> Proporciona imágenes y/o videotutorial mostrando la experiencia del usuario desde que aterriza en la aplicación, pasando por todas las funcionalidades principales.

El diseño está en `docs/design/`:

- **La [guía del sistema de diseño](docs/design/sistema-de-diseno.md):** colores, tipografía, componentes, pantallas y estados (DS-n).
- **Los [tokens](docs/design/tokens.css):** los mismos colores que usa la app. `ColoresDeTokensTest` falla si el tema de la app no coincide con ellos.
- **El [índice de las maquetas](docs/design/README.md):** qué imagen muestra cada estado de "Inicio de sesión", "Órdenes" y "Pagos", con sus criterios y su ticket, y la [hoja de componentes](docs/design/componentes.png).

La tablet es horizontal y en español, con la referencia de 10,1" a 1920×1200 y el mínimo de 8" a 1280×800. Cada pantalla implementa la maqueta de su estado (DP-105), y cada estado se compara con su captura de referencia en los tests (Roborazzi, sección 2.6).

**Video:** [el recorrido del mozo en YouTube](https://youtu.be/dEc0LY4Ahuk), con la app en el emulador de 1280×800, la réplica y el simulador de comensales: inicio de sesión, "Órdenes", mandar a cocina, "Pagos" y confirmar o eliminar solicitudes de cobro, con varias mesas a la vez.

El mismo recorrido en capturas, con la maqueta a la izquierda y la app real en el emulador de 1280×800 a la derecha:

| Paso | Maqueta | App real |
|---|---|---|
| 1. Inicia sesión (I-02) | <img src="docs/design/inicio-de-sesion.png" width="420" alt="Maqueta del inicio de sesión"> | <img src="docs/evidencias/tk-11/capturas/I-02-1280.png" width="420" alt="Inicio de sesión en el emulador"> |
| 2. Ve las mesas en "Órdenes", pestaña "Pendientes" (O-04) | <img src="docs/design/ordenes.png" width="420" alt="Maqueta de Órdenes"> | <img src="docs/evidencias/tk-09/capturas/O-04-1280.png" width="420" alt="Órdenes en el emulador"> |
| 3. Lee la tarjeta de la mesa, con el cronómetro (O-08) | <img src="docs/design/ordenes/O-08.png" width="420" alt="Maqueta de la tarjeta completa"> | <img src="docs/evidencias/tk-10/capturas/O-08-1280.png" width="420" alt="Tarjeta completa en el emulador"> |
| 4. Manda a cocina (O-12) | <img src="docs/design/ordenes/O-12.png" width="420" alt="Maqueta de Mandar a cocina terminado"> | <img src="docs/evidencias/tk-12/capturas/O-12-1280.png" width="420" alt="Mandar a cocina terminado en el emulador"> |
| 5. Ve las solicitudes de cobro en "Pagos" (P-04) | <img src="docs/design/pagos.png" width="420" alt="Maqueta de Pagos"> | <img src="docs/evidencias/tk-14/capturas/P-04-1280x800.png" width="420" alt="Pagos en el emulador"> |
| 6. Confirma un pago en el diálogo (P-07) | <img src="docs/design/pagos/P-07.png" width="420" alt="Maqueta del diálogo Confirmar pago"> | <img src="docs/evidencias/tk-15/capturas/P-07-1280.png" width="420" alt="Diálogo Confirmar pago en el emulador"> |
| 7. Ve el pago confirmado (P-09) | <img src="docs/design/pagos/P-09.png" width="420" alt="Maqueta del pago confirmado"> | <img src="docs/evidencias/tk-15/capturas/P-09-1280.png" width="420" alt="Pago confirmado en el emulador"> |

Las demás capturas del emulador, a 1280×800 y a 1920×1200, están en `docs/evidencias/tk-09/` a `docs/evidencias/tk-15/`, en la carpeta `capturas/` de cada ticket. Las de [TK-09](docs/evidencias/tk-09/capturas.md), [TK-11](docs/evidencias/tk-11/capturas.md) y [TK-12](docs/evidencias/tk-12/capturas.md) tienen además una página que las pone al lado de cada maqueta.

### **1.4. Instrucciones de instalación:**
> Documenta de manera precisa las instrucciones para instalar y poner en marcha el proyecto en local (librerías, backend, frontend, servidor, base de datos, migraciones y semillas de datos, etc.)

La verificación tiene tres partes. La **parte A** corre sin credenciales: la réplica, los datos, las suites, el simulador y los tests locales de la app. La **parte B** necesita las cuentas de prueba y Firebase: la app en el emulador, cada funcionalidad operativa y el E2E. Su resultado se ve en el [video](https://youtu.be/dEc0LY4Ahuk). La **parte C** usa la demo desplegada en Railway: el APK, la réplica pública y el simulador en la máquina de quien revisa, con el mozo de prueba del formulario. Todos los comandos salen de [AGENTS.md](AGENTS.md#comandos), [android/CLAUDE.md](android/CLAUDE.md#comandos) e [infraestructura.md](docs/architecture/infraestructura.md#21-local-desarrollo-y-pruebas), que tienen la lista completa.

<a id="credenciales"></a>**Credenciales.** Las credenciales de las cuentas de prueba y la configuración de Firebase (`replica/entornos/local.env`, `replica/entornos/cuentas.env` y `android/app/google-services.json`) no están en el repositorio ni se entregan con el formulario ([0009](docs/adr/0009-publicacion-del-repo-y-credenciales.md), actualizado el 2026-12-15). La parte A corre sin ellas, y la parte B queda documentada en el [video](https://youtu.be/dEc0LY4Ahuk). Quien tenga esos archivos repite la parte B con los pasos de abajo.

**Mozo de prueba para la demo (parte C).** Es el primer mozo del restaurante 1, una cuenta de prueba de Firebase sin acceso de administración: la cuenta de servicio y `JWT_SECRET` quedan como variables de Railway. Se publica solo durante la revisión; después se cambia su contraseña ([0009](docs/adr/0009-publicacion-del-repo-y-credenciales.md)).

| Campo | Valor |
|---|---|
| Email | `waiterapp.mozo1.r1@example.com` |
| Contraseña | `PENDIENTE-LA-AGREGA-EL-AUTOR` |

**Requisitos**

- Docker con Docker Compose. La réplica, las pruebas y el simulador corren en contenedores de Node 20: en la máquina no hace falta Node.
- Bash, para los scripts (en Windows, Git Bash).
- Para la app: JDK 17, el SDK de Android con la plataforma 35 y un AVD de tablet llamado `tablet-8-1280x800` (1280×800, densidad 213, horizontal).

**Perfiles de la réplica.** Cada archivo de `replica/entornos/` se crea copiando su `.example`, que trae solo los nombres de las variables, con un comentario por variable. Los valores no se versionan.

| Perfil | Archivo | Para qué | Parte |
|---|---|---|---|
| Pruebas | `replica/entornos/pruebas.env` | Sin Firebase (`USE_FIREBASE=false`): la réplica, las suites y el simulador, como en la CI. Los valores los elige quien lo crea: los sugeridos están en los comentarios del ejemplo, y los que usa la CI, en el paso "Escribir el perfil de pruebas" de [replica.yml](.github/workflows/replica.yml) | A |
| Local | `replica/entornos/local.env` | Con Firebase: el inicio de sesión desde la app | B |
| Cuentas | `replica/entornos/cuentas.env` | Las contraseñas de las cuentas de prueba, para el segundo mozo del simulador y las pruebas locales | B |

#### Parte A · Sin credenciales

**A1. La réplica, MySQL, Redis y los datos iniciales.** Un solo comando los levanta. La réplica corre sus migraciones al arrancar, y el servicio `carga` carga una vez los datos sintéticos: dos restaurantes con sus mesas y su menú, dos mozos en el restaurante 1, uno en el 2, una cuenta que no es de mozo y un comensal.

```bash
docker compose --env-file replica/entornos/pruebas.env up -d --build --wait
```

Para volver a empezar desde cero, y siempre al cambiar de perfil:

```bash
docker compose --env-file replica/entornos/pruebas.env down -v
```

**A2. La carga desde cero.** Hace `down -v`, carga varias veces, comprueba que la foto es la misma y deja el stack recién cargado:

```bash
bash replica/tests/datos/carga-desde-cero.sh replica/entornos/pruebas.env
```

**A3. Las suites de la réplica y del simulador,** en ese orden y sobre la base que dejó A2. La del simulador deja mesas y pedidos que rompen la de la réplica, así que para repetirlas se vuelve a A2.

```bash
docker compose --env-file replica/entornos/pruebas.env --profile pruebas run --rm --build pruebas
```

```bash
docker compose --env-file replica/entornos/pruebas.env --profile pruebas run --rm --build pruebas-simulador
```

Las pruebas que necesitan Firebase se saltean en este perfil y lo dicen; corren solo con `PRUEBAS_LOCALES=1` y `local.env` (DP-43).

**A4. Un escenario del simulador.** Ocupa la mesa 1 del restaurante 1 con dos comensales invitados y escribe una línea JSON con lo que creó (los ids, entre ellos el `guestId`):

```bash
docker compose --env-file replica/entornos/pruebas.env --profile simulador run --rm --build simulador esc-1 --mesa 1 --comensales 2
```

Los escenarios y sus parámetros están en [infraestructura.md](docs/architecture/infraestructura.md#21-local-desarrollo-y-pruebas), en "El simulador". El registro del turno queda en `simulator/registros/`, fuera del repo.

**A5. El contrato y los secretos.** Regenerar `docs/api/openapi.yaml` desde el código no deja diferencias con el commiteado, y gitleaks no encuentra secretos en ninguna rama:

```bash
docker compose --profile herramientas run --rm --build --no-deps openapi
```

```powershell
git fetch --all --prune; docker run --rm -v "${PWD}:/repo" ghcr.io/gitleaks/gitleaks:v8.30.1 git /repo --log-opts="--all" --redact
```

**A6. Los tests locales de la app,** desde `android/`, sin emulador: los tests con Robolectric y la verificación de las capturas de cada estado (Roborazzi), ktlint y las tres variantes.

```bash
./gradlew testLocalDebugUnitTest
```

```bash
./gradlew verifyRoborazziLocalDebug
```

```bash
./gradlew spotlessCheck
```

```bash
./gradlew assembleLocalDebug assembleDemoDebug assembleTabbieDebug
```

#### Parte B · Con las cuentas de prueba y Firebase

Hace falta lo que se describe en [Credenciales](#credenciales): `local.env` y `cuentas.env` en `replica/entornos/`, y `google-services.json` en `android/app/`. Sin `google-services.json` la app compila, pero el inicio de sesión falla con `motivo=sin-configuracion-de-firebase`. Las cuentas ya existen en el proyecto de Firebase, así que no hace falta crearlas. Se nombran por su papel: el primer y el segundo mozo del restaurante 1, el mozo del restaurante 2, la cuenta que no es de mozo (rol `user`, restaurante 1) y el comensal sin restaurante.

Los scripts de prueba en el dispositivo toman la contraseña del primer mozo del restaurante 1 de la variable de entorno `CONTRASENA_MOZO1_R1`, y la de la cuenta que no es de mozo de `CONTRASENA_USUARIO_R1`. Antes de un script que usa Docker, ni `COMPOSE_PROJECT_NAME` ni `PORT` tienen que estar definidas en el entorno.

**B1. La réplica con Firebase.** Si el stack de la parte A sigue levantado, primero el `down -v` de A1.

```bash
docker compose --env-file replica/entornos/local.env up -d --build --wait
```

**B2. El emulador y la app,** desde `android/`:

```bash
"$LOCALAPPDATA/Android/Sdk/emulator/emulator" -avd tablet-8-1280x800 -no-snapshot-save
```

```bash
adb wait-for-device shell 'while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 1; done'
```

```bash
./gradlew installLocalDebug
```

La variante `local` apunta a `http://10.0.2.2:3000/`, la máquina de desarrollo vista desde el emulador. En una tablet física se compila con `-PurlBase=http://localhost:<puerto>/` y se usa `adb reverse tcp:<puerto> tcp:<puerto>` (DP-98). El registro de diagnóstico se lee con `adb logcat -d -v raw -s TabbieDiag:I`.

**B3. Cada funcionalidad, a mano.** Con el stack de B1, los escenarios del simulador se corren con el mismo `--env-file replica/entornos/local.env`. El orden de la tabla arma un recorrido sobre la mesa 1 del restaurante 1.

| Funcionalidad | Qué se hace | Qué se ve en la pantalla |
|---|---|---|
| Inicio de sesión (HU-01) | Se abre la app y se entra con el primer mozo del restaurante 1. | "Órdenes", en su estado vacío, porque los datos iniciales no traen mesas ocupadas (HU-01.c1). Con la cuenta que no es de mozo, la app la rechaza y no entra (HU-01.c2). Al cerrar y volver a abrir la app, entra directo, con la sesión guardada (HU-01.h3) |
| "Órdenes" (HU-02) | `docker compose --env-file replica/entornos/local.env --profile simulador run --rm --build simulador esc-1 --mesa 1 --comensales 2` y después `docker compose --env-file replica/entornos/local.env --profile simulador run --rm --build simulador esc-2 --mesa 1 --pedidos 2 --productos 3x2,6` | Aparece la tarjeta de la mesa 1 en "Pendientes", sin tocar nada, con los pedidos agrupados por categoría, los dos comensales, el total, lo pagado y el tiempo de ocupación (HU-02.c2, HU-02.c4). El cronómetro cuenta desde el pedido confirmado más antiguo, y la tarjeta cambia de color al pasar cada umbral del restaurante (HU-02.c5) |
| Pedido de ayuda en la tarjeta (HU-02.c4) | `docker compose --env-file replica/entornos/local.env --profile simulador run --rm --build simulador esc-4 --mesa 1 --invitado <guestId>`, con el `guestId` de la línea JSON de `esc-1` | La tarjeta de la mesa 1 muestra el ícono de ayuda |
| Mandar a cocina (HU-04) | Se aprieta "Mandar a cocina" en la tarjeta de la mesa 1 | Los pedidos dejan "Pendientes" y aparecen en "Ingresadas" (HU-04.c1, O-12) |
| "Pagos" (HU-06) | `docker compose --env-file replica/entornos/local.env --profile simulador run --rm --build simulador esc-5 --mesa 1 --monto 2000 --propina 200 --metodo Cash` | En "Pagos", la tarjeta de la mesa 1 trae la solicitud con el comensal, el monto, la propina y el tipo de pago, y el indicador de "Pagos" en la navegación muestra una pendiente (HU-06.c1, HU-06.c2). Con `docker compose --env-file replica/entornos/local.env --profile simulador run --rm --build simulador esc-6 --mesa 1 --monto 2000`, la solicitud sale "sin comensal identificado" y "Confirmar pago" queda deshabilitado (HU-06.h7, HU-07.h5) |
| Confirmar un pago (HU-07) | Se aprieta "Confirmar pago" en la solicitud de `esc-5` y se confirma en el diálogo | El diálogo muestra el comensal, el monto, la propina y el tipo de pago (HU-07.c1). Al confirmar, lo pagado de la mesa sube en el monto sin la propina, en "Pagos" y en "Órdenes" (HU-07.c2) |
| Eliminar una solicitud (HU-07) | Se aprieta "Eliminar" en la solicitud sin comensal identificado de `esc-6` | La solicitud desaparece de la tarjeta, el indicador de "Pagos" baja en uno, y la app no pide confirmación (HU-07.c3) |
| Dos tablets sobre la misma solicitud (HU-07.h2) | Otra corrida de `esc-5`, que deja una sola solicitud en la mesa. Con el diálogo de "Confirmar pago" abierto, `docker compose --env-file replica/entornos/local.env --profile simulador run --rm --build simulador confirmar-otra-tablet --mesa 1`, que la confirma como el segundo mozo; después se confirma en la app | La app no manda su confirmación: avisa que la solicitud ya no está (P-11), y el cobro queda registrado una sola vez |

**B4. Las pruebas en el dispositivo,** desde `android/`. Cada script recrea la base con `local.env` (**hace `down -v`**), prepara los datos con el simulador, borra los datos de la app, corre las pruebas un método por vez y deja la evidencia en `docs/evidencias/`. Comprueban por la pantalla lo mismo que B3, y los huecos de cada historia.

`bash scripts/pruebas-en-dispositivo.sh local` es distinto: no recrea la base ni borra los datos de la app. Corre el arranque contra la réplica (WS-c1) y SEG-c7 sobre el stack de B1, con ESC-1 en las mesas 1 y 2.

| Funcionalidad | Comando | Evidencia |
|---|---|---|
| Inicio de sesión | `bash scripts/sesion-en-dispositivo.sh` | `docs/evidencias/tk-11/` |
| "Órdenes" | `bash scripts/ordenes-en-dispositivo.sh` | `docs/evidencias/tk-09/` |
| La tarjeta y el cronómetro (el paso `c5h3` dura unos 3 min) | `bash scripts/tarjeta-en-dispositivo.sh` | `docs/evidencias/tk-10/` |
| Mandar a cocina | `bash scripts/cocina-en-dispositivo.sh` | `docs/evidencias/tk-12/` |
| "Pagos" | `bash scripts/pagos-en-dispositivo.sh` | `docs/evidencias/tk-14/` |
| Confirmar o eliminar | `bash scripts/confirmar-en-dispositivo.sh` | `docs/evidencias/tk-15/` |

Una corrida está en verde solo si terminó, ninguna prueba falló y al menos una pasó. Con `--1920`, `tarjeta-en-dispositivo.sh`, `cocina-en-dispositivo.sh` y `confirmar-en-dispositivo.sh` corren a 1920×1200.

**B5. El E2E del flujo principal,** desde `android/`. Recrea la base (**hace `down -v`**), carga los pedidos con el simulador, borra los datos de la app, corre el test y guarda una captura del final en `app/build/e2e/`:

```bash
bash scripts/e2e.sh
```

Después de B4 o B5, para volver a usar la app a mano, se recrea la base con el `down -v` de A1 y el `up` de B1.

#### Parte C · La demo en Railway

La réplica de demo corre en Railway, en `https://tabbie-waiter-production.up.railway.app`, en una sola instancia, con MySQL y Redis administrados ([infraestructura.md](docs/architecture/infraestructura.md#22-demo)). Hace falta el mozo de prueba de [Credenciales](#credenciales) y, para el simulador, Docker y un clon del repositorio.

**C1. La app.** Se descarga `tabbie-waiter-demo.apk` del [release `v1.0.0-demo`](https://github.com/MauroUX/tabbie-waiter/releases/tag/v1.0.0-demo) y se instala en un emulador o una tablet Android, en horizontal. Con el emulador de la parte B, se instala con `adb install -r tabbie-waiter-demo.apk`. Es la variante `demo`, que solo habla por HTTPS con esa réplica. Se entra con el mozo de prueba.

**C2. El simulador contra la demo,** desde la raíz del repositorio. No necesita ningún archivo de `replica/entornos/`: la URL va con `--replica`, y `--no-deps` evita levantar la réplica local. Compose avisa que hay variables sin definir; esos avisos no afectan al simulador.

```bash
docker compose --profile simulador run --rm --build --no-deps simulador esc-1 --mesa 3 --comensales 2 --replica https://tabbie-waiter-production.up.railway.app
```

Los demás escenarios de la tabla de B3 corren igual: se saca `--env-file replica/entornos/local.env` y se agrega `--no-deps` y `--replica https://tabbie-waiter-production.up.railway.app`. Lo que crean aparece en la app en segundos, sin tocar nada.

- **La base de la demo es compartida y no se recrea entre pruebas:** las mesas que alguien ocupó siguen ocupadas, y un `esc-1` sobre una mesa ocupada suma comensales a su sesión. Para empezar limpio conviene elegir una mesa libre del restaurante 1, de la 1 a la 8.
- **Las solicitudes de cobro vencen solas a la hora** (`REDIS_EXPIRATION_TIME`).
- **`confirmar-otra-tablet` y los demás escenarios del segundo mozo** necesitan su contraseña, que no se publica: esos casos se ven en las pruebas de B4 y en su evidencia.

**C3. Los flujos a verificar en la demo.** Recorren las cinco funcionalidades operativas sobre una mesa libre; en el ejemplo, la 4. Cada escenario se corre con el comando de C2, cambiando lo que va después de `simulador` y antes de `--replica`. `<guestId1>` y `<guestId2>` son los dos `guestId` de la línea JSON que escribe `esc-1`.

| # | Flujo | Qué se hace | Qué se ve en la app |
|---|---|---|---|
| 1 | Inicio de sesión (HU-01) | Se entra con el mozo de prueba. Después se cierra la app y se vuelve a abrir | Entra a "Órdenes". Al reabrir, la sesión sigue y no pide la contraseña |
| 2 | "Órdenes" (HU-02) | `esc-1 --mesa 4 --comensales 2` y después `esc-2 --mesa 4 --pedidos 2 --productos 3x2,6 --invitado <guestId1>` | La tarjeta de la mesa 4 aparece en "Pendientes" sin tocar nada, con los pedidos por categoría, los comensales, el total y lo pagado. El cronómetro cambia de color a los 60, 120 y 180 s, los umbrales del restaurante 1 |
| 3 | Pedido de ayuda (HU-02.c4) | `esc-4 --mesa 4 --invitado <guestId2>` | La tarjeta muestra el ícono de ayuda |
| 4 | Mandar a cocina (HU-04) | Se aprieta "Mandar a cocina" en la tarjeta de la mesa 4 | Los pedidos pasan a "Ingresadas" |
| 5 | "Pagos" (HU-06) | `esc-5 --mesa 4 --monto 2000 --propina 200 --metodo Cash --invitado <guestId1>` | En "Pagos", la solicitud con el comensal, el monto, la propina y el tipo de pago. El indicador de la navegación marca una pendiente |
| 6 | Confirmar un pago (HU-07) | "Confirmar pago" en esa solicitud, y se confirma en el diálogo | El diálogo repite los datos. Al confirmar, lo pagado de la mesa sube 2000, en "Pagos" y en "Órdenes" |
| 7 | Eliminar una solicitud (HU-07) | `esc-6 --mesa 4 --monto 1000`, y después "Eliminar" en esa solicitud | Sale "sin comensal identificado", con "Confirmar pago" deshabilitado. Al eliminarla desaparece sin pedir confirmación, y el indicador baja |
| 8 | Sin conexión (RNF-4) | Se activa el modo avión del emulador o la tablet, y a los 10 s se desactiva | Entre los 5 y los 7 s aparece el aviso de que no hay conexión. Al volver, se quita solo en 5 s y la pantalla se pone al día |

---

## 2. Arquitectura del Sistema

### **2.1. Diagrama de arquitectura:**
> Usa el formato que consideres más adecuado para representar los componentes principales de la aplicación y las tecnologías utilizadas. Explica si sigue algún patrón predefinido, justifica por qué se ha elegido esta arquitectura, y destaca los beneficios principales que aportan al proyecto y justifican su uso, así como sacrificios o déficits que implica.

La vista general está en [docs/architecture/README.md](docs/architecture/README.md), con el diagrama de contexto (C4, nivel 1), el patrón y la tabla completa de beneficios y sacrificios.

Diagrama de contenedores (C4, nivel 2) de lo construido: la app contra la réplica del backend, con el simulador en lugar del comensal. La app llega directo a la réplica (DP-41).

```mermaid
flowchart LR
    mozo["Mozo<br/>[Persona]"]

    subgraph prueba["Sistema de pruebas (Docker Compose y emulador)"]
        app["Waiter App<br/>[Contenedor: app Android]<br/>Kotlin, Jetpack Compose, MVVM, Hilt,<br/>Retrofit y OkHttp, OkHttp SSE, DataStore"]
        replica["Réplica del backend<br/>[Contenedor: NestJS 10, TypeORM, Node 20]<br/>Propia, desde el contrato del contexto"]
        mysql[("MySQL 8<br/>[Contenedor: base de datos relacional]<br/>Datos iniciales sintéticos")]
        redis[("Redis 7<br/>[Contenedor: almacén clave-valor]<br/>Solicitudes de cobro presencial, con TTL")]
        sim["Simulador de comensales<br/>[Contenedor: CLI en TypeScript sobre Node 20]"]
    end

    firebase["Firebase Authentication<br/>[Sistema externo: Google]<br/>Proyecto de Firebase de Tabbie"]

    mozo -->|"Usa, en la tablet"| app
    app -->|"Email y contraseña; recibe el ID token (SDK de Firebase)"| firebase
    app -->|"Canje: POST /auth/login con el ID token; recibe el JWT"| replica
    app -->|"HTTP/JSON con Authorization: Bearer JWT"| replica
    app -->|"Stream de eventos: GET /sse/waiters con Authorization: Bearer JWT"| replica
    replica -->|"Verifica el ID token (Firebase Admin)"| firebase
    replica -->|"Consultas SQL (TypeORM)"| mysql
    replica -->|"Solicitudes de cobro: escritura, SCAN, GET y DEL"| redis
    sim -->|"HTTP/JSON: endpoints del comensal y del segundo mozo"| replica

    classDef persona fill:#08427b,stroke:#052e56,color:#ffffff
    classDef contenedor fill:#438dd5,stroke:#2e6295,color:#ffffff
    classDef externo fill:#6b6b6b,stroke:#4d4d4d,color:#ffffff
    class mozo persona
    class app,replica,mysql,redis,sim contenedor
    class firebase externo
    style prueba fill:none,stroke:#888888,stroke-dasharray:5 5
```

**Patrón:** un cliente nativo sobre un backend existente con contrato fijo, probado contra una réplica propia de ese contrato. La app usa los mismos endpoints y eventos que el panel actual y rodea los huecos del backend con su propio comportamiento. La réplica se construye desde el contrato y el comportamiento que documenta el contexto, con los huecos reproducidos a propósito; la intención es que pasar al backend real sea cambiar la URL base, y las diferencias que aparezcan al conectar se ajustan entonces (ADR 0010).

**Beneficios principales:**

- la herramienta del mozo se separa de la app de comensales sin tocar el backend;
- pasar al backend real debería ser cambiar la URL base: es la intención, no una garantía;
- la plataforma admite lo que viene después: impresora Bluetooth, operación sin conexión y avisos con la pantalla bloqueada;
- pruebas reproducibles, con datos sintéticos, un simulador de comensales y fallos provocados con MockWebServer;
- una sola fuente de verdad, y ningún cobro duplicado por reintentos.

**Sacrificios principales:**

- la app hereda los huecos del backend (O1 a O4): los rodea, no los resuelve;
- no hay renovación del JWT: renovar es volver a canjear el ID token de Firebase, y no se construyó;
- los eventos no tienen replay ni heartbeat, así que hace falta consulta periódica;
- el backend corre en una sola instancia;
- la réplica puede no ser igual al backend real: lo que el contexto no fija aparece recién al conectar, y se ajusta entonces (ADR 0010);
- las cuentas de prueba viven en el proyecto de Firebase de Tabbie.

**Decisiones de arquitectura** ([índice y formato](docs/adr/README.md)):

- [0001 · App nativa Android para tablet](docs/adr/0001-app-nativa-android.md)
- [0002 · Réplica del backend: copia sin cambios y simulador de comensales](docs/adr/0002-replica-del-backend.md)
- [0003 · Stack](docs/adr/0003-stack.md)
- [0004 · Autenticación y renovación de la sesión](docs/adr/0004-autenticacion-y-renovacion.md)
- [0005 · Estado de la app sin base de datos local](docs/adr/0005-estado-sin-base-local.md)
- [0006 · Tiempo real: eventos más consulta periódica](docs/adr/0006-tiempo-real.md)
- [0007 · Acciones que cambian datos](docs/adr/0007-acciones-que-cambian-datos.md)
- [0008 · JWT del stream en el encabezado](docs/adr/0008-jwt-del-stream-en-el-encabezado.md)
- [0009 · Publicación del repo y credenciales de prueba](docs/adr/0009-publicacion-del-repo-y-credenciales.md)
- [0010 · Réplica propia desde el contrato](docs/adr/0010-replica-propia-desde-el-contrato.md)

### **2.2. Descripción de componentes principales:**

> Describe los componentes más importantes, incluyendo la tecnología utilizada

El detalle de cada componente (responsabilidad, tecnología, RF y RNF que atiende y endpoints que usa), el diagrama de componentes de la app y el de secuencia del flujo principal están en [docs/architecture/componentes.md](docs/architecture/componentes.md).

- **App** (Kotlin y Jetpack Compose, MVVM con flujo de datos unidireccional y Hilt), en `android/app/src/main/java/com/tabbie/waiter/`:
  - **Sesión** (`sesion/`): inicio de sesión en Firebase, canje del ID token por el JWT de la réplica (T01) y control del rol `waiter`. La sesión se guarda cifrada entera con AES-256-GCM y una clave del Android Keystore (`comun/almacenamiento/`, DP-176), así sobrevive a un reinicio; si venció, la app vuelve al inicio de sesión.
  - **Cliente HTTP** (`comun/red/`, Retrofit y OkHttp): un solo cliente para las consultas y las acciones. Agrega el JWT, no reintenta nada (`retryOnConnectionFailure(false)`) y corta el segundo envío de una petición que no es `GET` ni `HEAD`, que OkHttp manda solo ante un 307, un 308 o un 503 (DP-150). Espera 4 s una consulta y 10 s una acción.
  - **Cliente de las acciones** (`ClienteDeAcciones`): termina cada petición como hecha, rechazada, sin respuesta o fallida, y actualiza mesas y solicitudes antes de terminar (DP-151 a DP-153).
  - **Eventos** (`comun/eventos/`, OkHttp SSE): la única conexión a `/sse/waiters`, con el JWT en el encabezado (0008), que se reabre sola después de un corte (DP-119).
  - **Consulta periódica y Monitor de conexión** (`comun/red/`): el sondeo de las mesas activas (T05) cada 1 s, y las solicitudes (T06) y los cobros (T07) cada 15 s y al reconectar. A los 6,5 s sin respuesta del sondeo, el Monitor muestra el aviso de que no hay conexión, que se quita solo al volver (DP-115).
  - **Salón y Cobros** (`salon/` y `cobros/`): repositorios únicos, en memoria, con las mesas y sus pedidos, y las solicitudes y los cobros de cada mesa (DP-109). `Sincronizacion` abre los eventos y arranca las consultas cuando hay sesión, y los corta cuando se va.
  - **Acciones** (`comun/acciones/`): las reglas comunes de revisión previa, bloqueo y actualización posterior (TK-12), que usan "Mandar a cocina", "Confirmar pago" y "Eliminar".
  - **Pantallas:** inicio de sesión, la navegación principal, "Órdenes" (pestañas "Pendientes" e "Ingresadas", tarjeta y cronómetro de demora) y "Pagos" (solicitudes, indicador y diálogo de confirmación). Usan el tema y los componentes de `comun/ui/`, hechos desde el sistema de diseño.
  - **Registro de diagnóstico** (`comun/diagnostico/`): una línea por petición, evento y acción en Logcat (`TabbieDiag`), sin cuerpos, JWT, emails ni credenciales (PA-6).
- **Réplica** (NestJS 10, TypeORM, MySQL 8, Redis 7 y Node 20), en `replica/src/`: un backend propio, construido desde el contrato y el comportamiento del contexto, con solo lo que usan la app y el simulador y con los huecos O1 a O4 reproducidos a propósito. Tiene los módulos de autenticación y Firebase Admin, los guards, restaurantes, mesas, pedidos, sesiones de mesa, pagos (solicitudes en Redis) y el stream de eventos, una migración propia con las 13 tablas y el OpenAPI generado desde el código. Atiende las 17 rutas de la [sección 4](#4-especificación-de-la-api).
- **Datos iniciales** (`replica/datos-iniciales/`): SQL sintético que el servicio `carga` de `compose.yaml` ejecuta una vez, después de las migraciones (DP-16). El script de `replica/firebase/` crea las cuentas de prueba en Firebase.
- **Simulador de comensales** (`simulator/`, TypeScript sobre Node 20): una línea de comandos con escenarios que hacen lo que hace el comensal, que entra como invitado (ocupar una mesa, confirmar pedidos, pedir ayuda, pedir un cobro presencial con o sin comensal identificado y cancelar un pedido), y lo que hace el segundo mozo desde otra tablet (cobrar, eliminar o confirmar una solicitud y cerrar la mesa). Deja un registro del turno, fuera del repo.

El [walking skeleton](docs/architecture/walking-skeleton.md) es la épica facilitadora que conectó de punta a punta la app, la réplica y el simulador antes de las historias (TK-01 a TK-07): inicio de sesión, eventos, consulta periódica, aviso sin conexión, recuperación después de un corte y el cliente sin reintentos, con sus propios criterios de aceptación. Los cortes se prueban con MockWebServer; los de punta a punta con Toxiproxy quedaron fuera de alcance (DP-04, DP-41).

### **2.3. Descripción de alto nivel del proyecto y estructura de ficheros**

> Representa la estructura del proyecto y explica brevemente el propósito de las carpetas principales, así como si obedece a algún patrón o arquitectura específica.

Es un monorepo, para que un cambio, su spec, sus tests y su documentación entren en el mismo PR.

```text
tabbie-waiter/
├── android/      La app del mozo, organizada por funcionalidad (sesion/, salon/, cobros/) y por capas, con comun/ para lo compartido; sus scripts de prueba en el dispositivo
├── replica/      La réplica propia: el código NestJS con su migración, los datos iniciales en SQL, el script de cuentas de Firebase, los ejemplos de los perfiles y las pruebas de contrato
├── simulator/    El simulador de comensales y sus pruebas
├── docs/         PRD, contexto, backlog, ADRs, arquitectura, API (OpenAPI), diseño y evidencias de cada ticket
├── openspec/     Las specs y los changes archivados de cada ticket (SDD)
├── .claude/      El harness: hooks (entre ellos el que bloquea credenciales y cuentas), skills y subagentes
├── .github/      La CI con GitHub Actions: replica.yml y app.yml
├── compose.yaml  La réplica, MySQL, Redis, la carga de los datos iniciales, las pruebas, el simulador, las cuentas y el generador del OpenAPI
├── AGENTS.md     Las reglas del proyecto y los comandos
├── Readme.md
└── Prompts.md
```

El árbol hasta el segundo nivel, el patrón de cada parte y qué carpetas toca cada tipo de ticket están en [docs/architecture/estructura.md](docs/architecture/estructura.md).

### **2.4. Infraestructura y despliegue**

> Detalla la infraestructura del proyecto, incluyendo un diagrama en el formato que creas conveniente, y explica el proceso de despliegue que se sigue

```mermaid
flowchart TB
    subgraph dev["Máquina de desarrollo"]
        subgraph compose["Docker Compose: entorno local"]
            replicaL["Réplica del backend<br/>replica/Dockerfile, Node 20"]
            mysqlL[("MySQL 8")]
            redisL[("Redis 7")]
            carga["carga<br/>datos iniciales sintéticos, una vez"]
            simL["simulador<br/>CLI, Node 20"]
            pruebas["pruebas y pruebas-simulador<br/>Jest y Supertest"]
            cuentas["cuentas<br/>script de Firebase"]
        end
        emu["Emulador de tablet<br/>Waiter App, variante local"]
    end

    subgraph gh["GitHub"]
        ci["GitHub Actions<br/>replica.yml y app.yml"]
    end

    firebase["Firebase Authentication<br/>proyecto de Firebase de Tabbie"]

    emu -->|"HTTP y SSE, http://10.0.2.2:3000/"| replicaL
    replicaL --> mysqlL
    replicaL --> redisL
    carga -.->|"Carga después de las migraciones"| mysqlL
    simL -->|"Endpoints del comensal y del segundo mozo"| replicaL
    pruebas -->|"HTTP, MySQL y Redis reales"| replicaL
    emu -->|"Inicio de sesión"| firebase
    replicaL -->|"Verifica el ID token"| firebase
    cuentas -.->|"Crea las cuentas de prueba"| firebase

    classDef prueba fill:#438dd5,stroke:#2e6295,color:#ffffff
    classDef externo fill:#6b6b6b,stroke:#4d4d4d,color:#ffffff
    class replicaL,mysqlL,redisL,carga,simL,pruebas,cuentas,emu prueba
    class firebase,ci externo
```

- **Local:** Docker Compose levanta la réplica, que corre sus migraciones al arrancar, MySQL 8, Redis 7 y el servicio que carga una vez los datos iniciales. Las pruebas, el simulador, las cuentas y el generador del OpenAPI son servicios de perfiles aparte (`pruebas`, `simulador`, `firebase` y `herramientas`). La app corre en un emulador de tablet, o en una tablet física con `adb reverse`, y llega directo a la réplica. El perfil se elige con `--env-file`: `pruebas.env` sin Firebase, `local.env` con Firebase.
- **Variantes de la app:** `local`, `demo` y `tabbie` cambian solo la URL base. Solo `local` permite HTTP sin cifrar, y solo hacia la máquina de desarrollo; `demo` apunta a la réplica de Railway, y `tabbie` a un host `.invalid`, porque no se conectó el backend real (DP-90).
- **Despliegue:** la réplica de demo corre en Railway (`https://tabbie-waiter-production.up.railway.app`), construida con el mismo Dockerfile desde `replica/`, en una sola instancia, con MySQL y Redis administrados y los datos iniciales cargados. Las credenciales de Firebase y `JWT_SECRET` son variables de Railway. El APK de la variante `demo` está en el [release `v1.0.0-demo`](https://github.com/MauroUX/tabbie-waiter/releases/tag/v1.0.0-demo). Cómo se usa, en la [parte C de la sección 1.4](#parte-c--la-demo-en-railway).

**CI:** dos workflows de GitHub Actions corren en cada PR y en cada push a `mc/**`, `feature/**` y `final-project-mc`. Ninguno tiene credenciales: la réplica corre sin Firebase, con secretos generados en cada corrida, y la app compila sin `google-services.json`.

| Workflow | Job | Qué comprueba |
|---|---|---|
| [replica.yml](.github/workflows/replica.yml) | `gitleaks` | Ningún secreto en todo el historial y todas las ramas (SEG-c10) |
| | `openapi` | Regenera `docs/api/openapi.yaml` desde el código y falla si difiere del commiteado (DP-52) |
| | `replica` | Levanta el stack con el perfil de pruebas, prueba la carga desde cero, corre la suite de contrato de la réplica y después la del simulador, y comprueba que la réplica no arranca con un `REDIS_EXPIRATION_TIME` inválido (DP-80) |
| [app.yml](.github/workflows/app.yml) | `app` | Que el wrapper de Gradle sea oficial (DP-102) y que `google-services.json` no esté en el repo; ktlint (`spotlessCheck`); los tests locales con la verificación de las capturas de Roborazzi (`verifyRoborazziLocalDebug`, DP-106); que `androidTest/` compila, sin correrlo (DP-107), y que compilan las tres variantes. Con JDK 17 |

Las pruebas en el emulador y las que necesitan Firebase no corren en la CI (DP-43): corren en local, y su evidencia queda en `docs/evidencias/` y en el PR.

**Una sola instancia:** el backend real y la réplica corren en una sola instancia, porque los eventos salen de la memoria del proceso y con dos un evento no llega a los mozos conectados a la otra. Cada reinicio corta todas las conexiones, y la app se recupera sola.

Cada entorno, los requisitos de prueba y las variables de entorno de la réplica están en [docs/architecture/infraestructura.md](docs/architecture/infraestructura.md).

### **2.5. Seguridad**

> Enumera y describe las prácticas de seguridad principales que se han implementado en el proyecto, añadiendo ejemplos si procede

- **App:**
  - solo entra el rol `waiter`: la cuenta que no es de mozo se rechaza y no queda guardada (HU-01.c2, HU-01.h5);
  - usa un único restaurante, el del inicio de sesión, en todas las llamadas (PA-1, PA-2, HU-01.h6, HU-02.h7);
  - en la tablet solo queda la sesión, cifrada con AES-256-GCM y una clave del Android Keystore: ni base local, ni archivos, ni caché HTTP en disco (0005, PA-3);
  - ninguna acción que cambia datos se repite sola: el cliente no reintenta y corta el segundo envío que OkHttp haría solo (0007, RNF-6, DP-150), y "Confirmar pago" revisa la solicitud antes de mandarla, para no cobrarla dos veces entre dos tablets (HU-07.h2);
  - no muestra ni registra datos sensibles: emails de comensales, credenciales del restaurante ni el JWT (PA-6, HU-02.h5, HU-06.h6);
  - el JWT del stream va en el encabezado, no en la URL (0008; RA-6, cerrado en TK-05);
  - solo HTTPS, salvo la variante local hacia la máquina de desarrollo (PA-7, SEG-c7).
- **Réplica y repo:**
  - los secretos son variables de entorno y nunca entran al repo: `replica/entornos/` trae solo ejemplos sin valores (SEG-c10);
  - los datos iniciales son sintéticos, y las cuentas de prueba usan un dominio reservado para ejemplos (SEG-c11). Sus credenciales no se publican (ADR 0009; ver [Credenciales](#credenciales));
  - un hook de pre-commit bloquea credenciales y cuentas, y la CI corre gitleaks en cada PR.

**Riesgos aceptados**, porque el backend no se modifica: los huecos O1 a O4, que la réplica reproduce a propósito y que las pruebas de SEG-c1 a SEG-c4 comprueban contra ella; las carreras entre dos tablets que la revisión previa no alcanza a ver (RA-5), y las cuentas de prueba en el proyecto de Firebase de Tabbie, que es de desarrollo (ADR 0009).

Cada práctica con su porqué, cada riesgo con lo que hace la app para acotarlo, y el criterio que prueba cada uno están en [docs/architecture/seguridad.md](docs/architecture/seguridad.md).

### **2.6. Tests**

> Describe brevemente algunos de los tests realizados

La estrategia está en la [Definition of Done](docs/backlog/definition-of-done.md): cada criterio heredado es un scenario del change de OpenSpec del ticket, y su test se escribe **primero** y se lo ve fallar antes de escribir el código. Los tests quedan congelados con una huella (`sha256sum`) que se comprueba al final: el código no puede cambiar los tests para pasar. Si un test nace en verde, su rojo se comprueba por mutación.

| Suite | Dónde | Cómo prueba | Ejemplos |
|---|---|---|---|
| Contrato de la réplica | `replica/tests/contrato/` | Jest y Supertest **por HTTP**, desde fuera del código, contra la réplica levantada con Docker Compose y MySQL y Redis reales (DP-14). Valida las respuestas contra `docs/api/openapi.yaml` | Un archivo por ruta, de T01 a T14, más los del comensal y el stream: T05 reproduce O4 a propósito; T08 responde 409 a un pedido `in_kitchen` o `canceled`; T12 con `userId: "guest"` reproduce C11; T13 emite `in-person-payment-request-deleted`. Las de concurrencia (`t11-`, `t12-`, `confirm-` y `join-concurrencia`) mandan peticiones a la vez sobre la misma mesa y comprueban que ninguna termina en 500 |
| Seguridad | `replica/tests/seguridad/` | Sobre el repo y contra la réplica | SEG-c1 a SEG-c4: O1 a O4 se siguen reproduciendo; SEG-c10: los únicos archivos de variables versionados son ejemplos sin valores; SEG-c11: los datos son sintéticos |
| Datos iniciales | `replica/tests/datos/` | Contra MySQL real, sobre una base recién cargada | Los datos respetan el modelo de datos (enums, FK, uuid, umbrales); recargar desde cero deja la misma foto |
| Cuentas de prueba | `replica/tests/cuentas/` | Solo en local, contra el proyecto de Firebase de desarrollo (DP-43) | El script crea solo las cuentas que faltan; el ID token de cada cuenta se canjea en T01 |
| Simulador | `simulator/test/` | Corre los escenarios por la línea de comandos contra la réplica y escucha `/sse/waiters` | ESC-2 hace llegar `order-confirmed-notification` y ESC-5 `in-person-payment-request`; los escenarios de "Órdenes" (TK-08), de "Pagos" (TK-13) y `confirmar-otra-tablet` (TK-15); argumentos inválidos salen con 2, sin mandar nada |
| App, locales | `android/app/src/test/` | JUnit, MockK, Turbine y MockWebServer, y Compose UI test sobre Robolectric, sin emulador (en la CI). Por paquete: `sesion`, `salon`, `cobros` y `comun` | El cliente no reintenta y deja salir un solo envío de cada acción (WS-c11); "Mandar a cocina" manda un `PUT` por pedido y sigue aunque uno falle; el cronómetro, en cada borde de un umbral, a un lado y al otro (300 s y 301 s); el diálogo de "Confirmar pago" no confirma si la solicitud ya no está; el registro no anota datos sensibles (PA-6) |
| Capturas de cada estado | `android/app/src/debug/` (el `@Preview`) y `android/app/src/test/capturas/` (la referencia) | Roborazzi sobre Robolectric, sin tolerancia: cualquier píxel distinto falla (DP-106). `CapturasTest` encuentra solo cada `@Preview` | Los estados de "Órdenes" y "Pagos", de la tarjeta y del diálogo de confirmación, cada uno contra su referencia |
| Cortes en tiempo real | `android/app/src/test/`, paquete `tiemporeal` | MockWebServer con el reloj real. Solo con `-PtiempoReal`, no en la CI (DP-122) | WS-c5 a WS-c9: el aviso de que no hay conexión llega entre los 5 y los 7 s y se va solo al volver |
| App, en el dispositivo | `android/app/src/androidTest/` | En el emulador, contra la réplica de `local.env` y Firebase, con un script por pantalla que prepara los datos con el simulador (sección 1.4, B4) | `SesionDispositivoTest` (HU-01), `OrdenesDispositivoTest` y `TarjetaDispositivoTest` (HU-02), `MandarACocinaDispositivoTest` (HU-04), `PagosDispositivoTest` (HU-06) y `ConfirmarOEliminarDispositivoTest` (HU-07). Mientras la prueba mira la pantalla, la máquina mueve el simulador, pausa la réplica o corta la red |
| E2E del flujo principal | `android/app/src/androidTest/…/e2e/` | Compose UI test en el emulador, contra la réplica de `local.env` y Firebase. Un solo test, que actúa y comprueba solo por la pantalla | `FlujoPrincipalE2ETest`: del inicio de sesión a ver en "Ingresadas" los pedidos mandados a cocina |

Con TK-15, el último ticket (PR [#36](https://github.com/MauroUX/tabbie-waiter/pull/36)), pasaron 999 tests locales de la app, 82 de la réplica (7 saltados, porque necesitan Firebase) y 31 del simulador (1 saltado).

**El E2E del flujo principal** se escribió antes que las pantallas que prueba, como especificación ejecutable, y quedó en rojo hasta TK-12 (DP-107). Está congelado: ningún ticket lo cambió. Con la mesa 4 con tres pedidos confirmados y la mesa 5 con uno:

1. el primer mozo del restaurante 1 inicia sesión;
2. ve "Órdenes", con las mesas 4 y 5 en "Pendientes";
3. aprieta "Mandar a cocina" en la mesa 4: la 4 deja de verse en "Pendientes" y la 5 sigue;
4. en "Ingresadas" ve los tres pedidos de la mesa 4 y ninguno de la 5.

**Resultado: pasa** en `final-project-mc`, después del merge del último ticket (PR #36). La salida versionada, con el registro de diagnóstico y la captura del final, es la de TK-12: [e2e.txt](docs/evidencias/tk-12/e2e.txt) y [e2e-final-1280.png](docs/evidencias/tk-12/capturas/e2e-final-1280.png). Se corre con `bash scripts/e2e.sh`, desde `android/` (sección 1.4, B5). No corre en la CI, que solo lo compila, porque necesita Firebase y el emulador.

Antes de cada merge, el subagente `adversarial-reviewer` revisa el PR contra los criterios del ticket, y sus hallazgos se resuelven en el mismo PR, con un test que falla primero (por ejemplo, en los PR [#32](https://github.com/MauroUX/tabbie-waiter/pull/32) y [#36](https://github.com/MauroUX/tabbie-waiter/pull/36)). Los criterios del [walking skeleton](docs/architecture/walking-skeleton.md) dicen cómo se provoca y se mide cada uno.

**Calidad del conjunto:** la [trazabilidad de los criterios](docs/calidad/trazabilidad.md) y la [revisión del conjunto](docs/calidad/revision-del-conjunto.md).

---

## 3. Modelo de Datos

### **3.1. Diagrama del modelo de datos:**

> Recomendamos usar mermaid para el modelo de datos, y utilizar todos los parámetros que permite la sintaxis para dar el máximo detalle, por ejemplo las claves primarias y foráneas.

El modelo de datos es el del backend actual de Tabbie, no uno nuevo. La réplica crea el esquema con migraciones propias escritas desde este modelo, solo con sus 13 tablas, y la app no tiene base local. El documento completo, con sus fuentes y convenciones (entre ellas, qué abrevian `BE/` y `TO/`), está en [docs/architecture/modelo-de-datos.md](docs/architecture/modelo-de-datos.md).

Las 13 tablas del inventario (contexto, sección 3.2), con las dos intermedias M:N. `table.activeSessionId` es una columna sin relación, porque no es una FK declarada.

```mermaid
erDiagram
    restaurant |o--o{ user : "personal del restaurante"
    restaurant |o--o{ table : "tiene"
    restaurant |o--o{ order : "recibe"
    restaurant |o--o{ product : "ofrece"
    table ||--o{ table_session : "ocupaciones"
    table_session ||--o{ table_session_users_user : "participantes"
    user ||--o{ table_session_users_user : "participa"
    table_session |o--o{ order : "agrupa"
    table_session ||--o{ payment : "registra"
    user |o--o{ order : "realiza"
    user |o--o{ payment : "paga"
    order |o--o{ order_product_details : "items"
    product |o--o{ order_product_details : "pedido como"
    order_product_details |o--o{ order_product_option : "opciones elegidas"
    product_option |o--o{ order_product_option : "elegida como"
    order_product_option ||--o{ order_product_option_values_product_option_value : "valores"
    product_option_value ||--o{ order_product_option_values_product_option_value : "elegido en"
    product |o--o{ product_option : "opciones"
    product_option |o--o{ product_option_value : "valores"

    restaurant {
        varchar id PK "uuid"
        varchar name
        varchar address
        varchar phone
        varchar mercadoPagoToken
        varchar mercadoPagoRefreshToken
        bigint mercadoPagoUserId
        tinyint isActive
        text specialtySubtitle
        text imageUrl
        text logoUrl
        enum paymentStyle
        int yellowTicketSeconds
        int redTicketSeconds
        int redPulseTicketSeconds
    }
    user {
        int id PK
        varchar email UK
        enum role
        tinyint isGuest
        varchar name
        varchar restaurantId FK
    }
    table {
        int id PK
        int number UK "unico junto con restaurantId"
        int seats
        varchar qrCode UK
        varchar restaurantId FK, UK "unico junto con number"
        int activeSessionId "sin FK"
        tinyint isBusy
    }
    table_session {
        int id PK
        int tableId FK
        decimal amountPaid
        decimal tips
        decimal total
        tinyint requestingHelp
        datetime createdAt
        datetime closedAt
    }
    table_session_users_user {
        int tableSessionId PK, FK
        int userId PK, FK
    }
    order {
        int id PK
        int tableSessionId FK
        int userId FK
        varchar restaurantId FK
        enum type
        enum status
        datetime createdAt
        datetime confirmedAt
        datetime sentToKitchenAt
        datetime canceledAt
        text cancellationReason
        tinyint isPaid
        datetime paidAt
    }
    order_product_details {
        int id PK
        int orderId FK
        int productId FK
        int quantity
        int quantityPaid
        text note
    }
    order_product_option {
        int id PK
        int orderProductId FK
        int productOptionId FK
    }
    order_product_option_values_product_option_value {
        int orderProductOptionId PK, FK
        int productOptionValueId PK, FK
    }
    product {
        int id PK
        varchar name
        text description
        datetime deletedSince
        text imageUrl
        tinyint hide
        decimal price
        tinyint acceptsNotes
        tinyint isVegan
        tinyint glutenFree
        text category
        varchar restaurantId FK
    }
    product_option {
        int id PK
        varchar name
        text description
        enum type
        int limit
        int productId FK
    }
    product_option_value {
        int id PK
        text description
        int limit
        decimal price
        int productOptionId FK
    }
    payment {
        int id PK
        int sessionId FK
        decimal amount
        varchar currency
        varchar method
        datetime createdAt
        tinyint prepaid
        int userId FK
    }
```

**Cardinalidad:** `|o` del lado padre quiere decir que la FK acepta nulos, y `||` que no los acepta. El tipo completo de cada columna, con largo y precisión, está en la tabla de cada entidad.

**Quedan fuera** del diagrama, porque no aparecen en la cadena del mozo (contexto, sección 3.2): `product_availability_period`, su intermedia `product_availability_periods_product_availability_period`, `feedback`, `association_rule_set` y `association_rule`.

### **3.2. Descripción de entidades principales:**

> Recuerda incluir el máximo detalle de cada entidad, como el nombre y tipo de cada atributo, descripción breve si procede, claves primarias y foráneas, relaciones y tipo de relación, restricciones (unique, not null…), etc.

#### 2.1 `restaurant`

**Entidad:** `Restaurant`, `BE/restaurants/restaurant.entity.ts:18`.

**En la cadena del mozo:** solo se lee. `JwtAuthGuard` la lee con el usuario en toda llamada autenticada (contexto, sección 0).

| Columna | Línea | Tipo en MySQL | Nulos | Por defecto | PK | FK | Único | Descripción |
|---|---|---|---|---|---|---|---|---|
| `id` | 19-20 | `varchar(36)` (uuid; por defecto de TypeORM en MySQL) | No | Lo genera TypeORM en la app, no la base | Sí | — | — | Identificador del restaurante |
| `name` | 22-23 | `varchar(100)` | No (por defecto de TypeORM) | — | — | — | — | Nombre |
| `address` | 25-26 | `varchar(255)` (por defecto de TypeORM) | Sí | — | — | — | — | Dirección |
| `phone` | 28-29 | `varchar(255)` (por defecto de TypeORM) | Sí | — | — | — | — | Teléfono |
| `mercadoPagoToken` | 31-32 | `varchar(255)` (por defecto de TypeORM) | Sí | — | — | — | — | Token de MercadoPago del restaurante. Llega en las respuestas de T05 (O4) |
| `mercadoPagoRefreshToken` | 34-35 | `varchar(255)` (por defecto de TypeORM) | Sí | — | — | — | — | Refresh token de MercadoPago. Llega en las respuestas de T05 (O4) |
| `mercadoPagoUserId` | 37-38 | `bigint` | Sí | — | — | — | — | Usuario de MercadoPago del restaurante |
| `isActive` | 40-41 | `tinyint` (boolean; por defecto de TypeORM) | No (por defecto de TypeORM) | `true` | — | — | — | Si el restaurante está activo |
| `specialtySubtitle` | 43-44 | `text` | Sí | — | — | — | — | Subtítulo de la especialidad |
| `imageUrl` | 46-47 | `text` | Sí | — | — | — | — | URL de la imagen |
| `logoUrl` | 49-50 | `text` | Sí | — | — | — | — | URL del logo |
| `paymentStyle` | 61-62 | `enum('before-order','after-order')` | No (por defecto de TypeORM) | `'after-order'` | — | — | — | Si el comensal paga antes o después de pedir |
| `yellowTicketSeconds` | 64-67 | `int` | No (por defecto de TypeORM) | `300` | — | — | — | Umbral amarillo del cronómetro, en segundos (C3) |
| `redTicketSeconds` | 69-72 | `int` | No (por defecto de TypeORM) | `420` | — | — | — | Umbral rojo del cronómetro, en segundos (C3) |
| `redPulseTicketSeconds` | 74-77 | `int` | No (por defecto de TypeORM) | `600` | — | — | — | Umbral rojo con pulso del cronómetro, en segundos (C3) |

**Relaciones:**

| Propiedad | Con | Tipo | Lado con la FK | Eager | `onDelete` |
|---|---|---|---|---|---|
| `products` (52-53) | `Product` | 1:N | `product.restaurantId` | No | No declarado |
| `tables` (55-56) | `Table` | 1:N | `table.restaurantId` | No | No declarado |
| `orders` (58-59) | `Order` | 1:N | `order.restaurantId` | No | No declarado |
| — | `User` | 1:N | `user.restaurantId` (la relación se declara solo en `User`) | No | No declarado |
| `availabilityPeriods` (79-83) | `ProductAvailabilityPeriod` | 1:N | Fuera del alcance | No | — |

**Índices y restricciones:**

- PK en `id`.
- Índice en `mercadoPagoUserId` (línea 16).
- `@Check` de que `yellowTicketSeconds < redTicketSeconds < redPulseTicketSeconds` (línea 15). **No se crea en MySQL:** TypeORM no sincroniza checks en MySQL (`TO/schema-builder/RdbmsSchemaBuilder.js:335-337` y `:696-698`).
- `@Min(10)` y `@Max(10800)` en los tres umbrales (líneas 65-66, 70-71 y 75-76) son de class-validator: no generan ninguna restricción en la base.

**Valores de `paymentStyle`:** `before-order` y `after-order` (`BE/restaurants/restaurant-payment-style.ts:2-3`). La cadena del mozo no escribe esta columna.

#### 2.2 `user`

**Entidad:** `User`, `BE/users/user.entity.ts:17`.

**En la cadena del mozo:** se lee en toda llamada autenticada. Se escribe solo en T01, con un INSERT la primera vez que inicia sesión un email que no está en la tabla.

| Columna | Línea | Tipo en MySQL | Nulos | Por defecto | PK | FK | Único | Descripción |
|---|---|---|---|---|---|---|---|---|
| `id` | 18-19 | `int` autoincremental (por defecto de TypeORM) | No | Autoincremental | Sí | — | — | Identificador del usuario |
| `email` | 21-22 | `varchar(255)` (por defecto de TypeORM) | No (por defecto de TypeORM) | — | — | — | Sí | Email. `POST /auth/login` busca el usuario por este campo (`BE/auth/auth.service.ts:33-35`) |
| `role` | 24-29 | `enum('user','admin','waiter','backoffice')` | No (por defecto de TypeORM) | `'user'` | — | — | — | Rol del usuario |
| `isGuest` | 31-32 | `tinyint` (boolean; por defecto de TypeORM) | No (por defecto de TypeORM) | `false` | — | — | — | Si es un invitado |
| `name` | 34-35 | `varchar(255)` (por defecto de TypeORM) | Sí | — | — | — | — | Nombre |
| `restaurantId` | 43-45 | `varchar(36)` (el de `restaurant.id`) | Sí | — | — | `restaurant.id` | — | Restaurante del personal. La columna la crea la relación `restaurant`, con `@JoinColumn()` |

La propiedad `restaurantId?: string` de la línea 47 no tiene decorador, así que no es una columna mapeada. La columna `restaurantId` existe por la relación.

**Relaciones:**

| Propiedad | Con | Tipo | Lado con la FK | Eager | `onDelete` |
|---|---|---|---|---|---|
| `restaurant` (43-45) | `Restaurant` | N:1 | `user.restaurantId` | **Sí** | No declarado |
| `orders` (37-38) | `Order` | 1:N | `order.userId` | No | No declarado |
| `payments` (40-41) | `Payment` | 1:N | `payment.userId` | No | No declarado |
| — | `TableSession` | M:N | Intermedia `table_session_users_user` (la relación se declara solo en `TableSession`) | No | `CASCADE` (ver 2.5) |

**Índices y restricciones:**

- PK en `id`.
- Único en `email` (línea 21).
- Índice en `restaurantId` (`@Index(['restaurant'])`, línea 15).

**Valores de `role`:**

| Valor | Origen |
|---|---|
| `user`, `admin`, `waiter`, `backoffice` | Enum `UserRole` (`BE/users/user-role.ts:2-5`) |
| `user` | Lo escribe T01 al crear el usuario en su primer inicio de sesión (`BE/auth/auth.service.ts:38-43`) |

Ningún servicio de la cadena del mozo escribe `waiter`: las filas de los mozos tienen que existir antes de su primer inicio de sesión.

#### 2.3 `table`

**Entidad:** `Table`, `BE/tables/table.entity.ts:19`.

**En la cadena del mozo:** T14 escribe `isBusy = false` y `activeSessionId = null` (`BE/table-sessions/table-session.service.ts:333-335`).

| Columna | Línea | Tipo en MySQL | Nulos | Por defecto | PK | FK | Único | Descripción |
|---|---|---|---|---|---|---|---|---|
| `id` | 20-21 | `int` autoincremental (por defecto de TypeORM) | No | Autoincremental | Sí | — | — | Identificador de la mesa |
| `number` | 23-24 | `int` (por defecto de TypeORM) | No (por defecto de TypeORM) | — | — | — | Sí, junto con `restaurantId` | Número de la mesa en el restaurante |
| `seats` | 26-27 | `int` (por defecto de TypeORM) | No (por defecto de TypeORM) | — | — | — | — | Cantidad de lugares |
| `qrCode` | 29-30 | `varchar(500)` | No (por defecto de TypeORM) | — | — | — | Sí | Código QR de la mesa |
| `restaurantId` | 32-33 | `varchar(36)` (el de `restaurant.id`) | Sí (por defecto de TypeORM) | — | — | `restaurant.id` | Sí, junto con `number` | Restaurante. La columna la crea la relación `restaurant` |
| `activeSessionId` | 35-36 | `int` | Sí | — | — | **No** (columna simple) | — | Sesión de mesa activa. No es una FK declarada |
| `isBusy` | 41-42 | `tinyint` (boolean; por defecto de TypeORM) | No (por defecto de TypeORM) | `false` | — | — | — | Si la mesa está ocupada |

**Relaciones:**

| Propiedad | Con | Tipo | Lado con la FK | Eager | `onDelete` |
|---|---|---|---|---|---|
| `restaurant` (32-33) | `Restaurant` | N:1 | `table.restaurantId` | No | No declarado |
| `tableSessions` (38-39) | `TableSession` | 1:N | `table_session.tableId` | No | No declarado |

**Índices y restricciones:**

- PK en `id`.
- Único en (`restaurantId`, `number`) (línea 16).
- Único en `qrCode` (línea 17).
- Índices en `restaurantId` (línea 12), `isBusy` (línea 13), `activeSessionId` (línea 14) y (`restaurantId`, `isBusy`) (línea 15).

#### 2.4 `table_session`

**Entidad:** `TableSession`, `BE/table-sessions/table-session.entity.ts:21`.

**En la cadena del mozo:**

- T09 recalcula `total` (`BE/orders/order.service.ts:433-439`).
- T11 y T12 suman `amountPaid` y `tips` (`BE/table-sessions/table-session.service.ts:923-927` y `:671-676`).
- T14 escribe `closedAt` (`:337`).

| Columna | Línea | Tipo en MySQL | Nulos | Por defecto | PK | FK | Único | Descripción |
|---|---|---|---|---|---|---|---|---|
| `id` | 22-23 | `int` autoincremental (por defecto de TypeORM) | No | Autoincremental | Sí | — | — | Identificador de la sesión de mesa (una ocupación) |
| `tableId` | 28-29 | `int` (por defecto de TypeORM) | No (por defecto de TypeORM) | — | — | `table.id` | — | Mesa. Columna declarada que comparte nombre con la FK de la relación `table` |
| `amountPaid` | 31-32 | `decimal(10,2)` | No (por defecto de TypeORM) | `0` | — | — | — | Lo pagado, sin propina (C8) |
| `tips` | 34-35 | `decimal(10,2)` | No (por defecto de TypeORM) | `0` | — | — | — | Propinas acumuladas (C8) |
| `total` | 37-38 | `decimal(10,2)` | No (por defecto de TypeORM) | `0` | — | — | — | Total de los pedidos que no están `pending` ni `canceled` (`BE/table-sessions/table-session.service.ts:757-785`) |
| `requestingHelp` | 40-41 | `tinyint` (boolean; por defecto de TypeORM) | No (por defecto de TypeORM) | `false` | — | — | — | Pedido de ayuda del comensal. Nada lo vuelve a `false` (O1) |
| `createdAt` | 53-54 | `datetime(6)` (por defecto de TypeORM) | No | `CURRENT_TIMESTAMP(6)` (por defecto de TypeORM) | — | — | — | Apertura de la sesión; base del tiempo de ocupación (C3) |
| `closedAt` | 56-57 | `datetime` (por defecto de TypeORM) | Sí | — | — | — | — | Cierre de la mesa. Nulo mientras la sesión está activa |

**Relaciones:**

| Propiedad | Con | Tipo | Lado con la FK | Eager | `onDelete` |
|---|---|---|---|---|---|
| `table` (25-26) | `Table` | N:1 | `table_session.tableId` | No | No declarado |
| `users` (43-45) | `User` | M:N | Intermedia `table_session_users_user` (`@JoinTable` en este lado) | No | `CASCADE` (ver 2.5) |
| `orders` (47-48) | `Order` | 1:N | `order.tableSessionId` | No | No declarado |
| `payments` (50-51) | `Payment` | 1:N | `payment.sessionId` | No | No declarado |

**Índices y restricciones:**

- PK en `id`.
- Índices en `tableId` (línea 17), `closedAt` (línea 18) y (`tableId`, `closedAt`) (línea 19).

#### 2.5 `table_session_users_user` (intermedia M:N)

**Entidad:** no tiene clase propia. La crea el `@JoinTable()` de `TableSession.users`, en `BE/table-sessions/table-session.entity.ts:43-45`.

**En la cadena del mozo:** se lee en T05, T11 y T12; no se escribe.

| Columna | Tipo en MySQL | Nulos | Por defecto | PK | FK | Único | Descripción |
|---|---|---|---|---|---|---|---|
| `tableSessionId` | `int` (el de `table_session.id`) | No | — | Sí, compuesta | `table_session.id` | — | Sesión de mesa |
| `userId` | `int` (el de `user.id`) | No | — | Sí, compuesta | `user.id` | — | Comensal que participa en la sesión |

Los nombres de la tabla y de las columnas, que las columnas no acepten nulos y que formen la PK salen de TypeORM, porque el `@JoinTable()` no declara nada (`TO/metadata-builder/JunctionEntityMetadataBuilder.js:80-95`).

**Relaciones:**

- N:1 con `table_session`, por `tableSessionId`. `onDelete: CASCADE` y `onUpdate: CASCADE` (por defecto de TypeORM, `TO/metadata-builder/JunctionEntityMetadataBuilder.js:172-178`).
- N:1 con `user`, por `userId`. `onDelete: CASCADE` y `onUpdate: CASCADE`: `User` no declara la relación inversa, así que TypeORM usa su valor por defecto (`:186-195`).

**Índices y restricciones:**

- PK compuesta (`tableSessionId`, `userId`).
- Un índice en `tableSessionId` y otro en `userId` (`TO/metadata-builder/JunctionEntityMetadataBuilder.js:200-218`).

#### 2.6 `order`

**Entidad:** `Order`, `BE/orders/order.entity.ts:25`.

**En la cadena del mozo:**

- T08 escribe `status` y `sentToKitchenAt` (`BE/orders/order.service.ts:561-562`).
- T09 escribe `status`, `canceledAt` y `cancellationReason` (`:428-430`).
- T11 y T12 escriben `isPaid` y `paidAt` (`BE/table-sessions/table-session.service.ts`, `markAllSessionOrdersAsPaid` en `:513`, `markSpecificOrdersAsPaid` en `:534`, `markLineItemsAsPaid` en `:560` y `markOrdersAsPaidForUser` en `:599`).

| Columna | Línea | Tipo en MySQL | Nulos | Por defecto | PK | FK | Único | Descripción |
|---|---|---|---|---|---|---|---|---|
| `id` | 26-27 | `int` autoincremental (por defecto de TypeORM) | No | Autoincremental | Sí | — | — | Identificador del pedido |
| `tableSessionId` | 29-31 | `int` (el de `table_session.id`) | Sí (por defecto de TypeORM) | — | — | `table_session.id` | — | Sesión de mesa del pedido |
| `userId` | 33-35 | `int` (el de `user.id`) | Sí (por defecto de TypeORM) | — | — | `user.id` | — | Comensal que hizo el pedido |
| `restaurantId` | 37-39 | `varchar(36)` (el de `restaurant.id`) | Sí (por defecto de TypeORM) | — | — | `restaurant.id` | — | Restaurante del pedido |
| `type` | 47-48 | `enum('appetizer','main_course','dessert')` | No (por defecto de TypeORM) | `'main_course'` | — | — | — | Tipo de plato del pedido |
| `status` | 50-51 | `enum('pending','confirmed','in_kitchen','canceled')` | No (por defecto de TypeORM) | `'pending'` | — | — | — | Estado del pedido (contexto, sección 4) |
| `createdAt` | 53-54 | `datetime(6)` (por defecto de TypeORM) | No | `CURRENT_TIMESTAMP(6)` (por defecto de TypeORM) | — | — | — | Creación del pedido |
| `confirmedAt` | 56-57 | `datetime` (por defecto de TypeORM) | Sí | — | — | — | — | Confirmación; base del cronómetro (C3) |
| `sentToKitchenAt` | 59-60 | `datetime` (por defecto de TypeORM) | Sí | — | — | — | — | Envío a cocina (T08) |
| `canceledAt` | 62-63 | `datetime` (por defecto de TypeORM) | Sí | — | — | — | — | Cancelación (T09) |
| `cancellationReason` | 65-66 | `text` | Sí | — | — | — | — | Motivo de la cancelación |
| `isPaid` | 68-69 | `tinyint` (boolean) | No (por defecto de TypeORM) | `false` | — | — | — | Si el pedido está pagado. No depende de `status` (contexto, sección 4) |
| `paidAt` | 71-72 | `datetime` (por defecto de TypeORM) | Sí | — | — | — | — | Cuándo se marcó como pagado |

**Relaciones:**

| Propiedad | Con | Tipo | Lado con la FK | Eager | `onDelete` |
|---|---|---|---|---|---|
| `tableSession` (29-31) | `TableSession` | N:1 | `order.tableSessionId` | No | No declarado |
| `user` (33-35) | `User` | N:1 | `order.userId` | No | No declarado |
| `restaurant` (37-39) | `Restaurant` | N:1 | `order.restaurantId` | No | No declarado |
| `items` (41-45) | `OrderProductDetails` | 1:N | `order_product_details.orderId` | **Sí** (con `cascade: true`) | `CASCADE`, declarado del lado de `OrderProductDetails` |

**Índices y restricciones:**

- PK en `id`.
- Índices en `tableSessionId` (línea 18), `restaurantId` (línea 19), `status` (línea 20), (`tableSessionId`, `status`) (línea 21), (`tableSessionId`, `isPaid`, `createdAt`) (línea 22) y (`tableSessionId`, `userId`, `isPaid`, `createdAt`) (línea 23).

**Valores de `status`:**

| Valor | Origen |
|---|---|
| `pending`, `confirmed`, `in_kitchen`, `canceled` | Enum `OrderStatus` (`BE/orders/order-status.ts:2-5`) |
| `in_kitchen` | T08 (`BE/orders/order.service.ts:561`) |
| `canceled` | T09 (`BE/orders/order.service.ts:428`) |

**Valores de `cancellationReason` en la cadena del mozo:** T09 guarda `reason || cancelReason || 'Cancelado por el cliente'` (`BE/orders/order.service.ts:430`). Para un `waiter`, `reason` es el del body ("Cancelada por el restaurante", en la Waiter App; C6) y `cancelReason` es "El restaurante ha cancelado el pedido" (`:372-377`).

**Valores de `type`:** `appetizer`, `main_course` y `dessert` (`BE/orders/product-type.ts:2-4`). La cadena del mozo no escribe esta columna.

#### 2.7 `order_product_details`

**Entidad:** `OrderProductDetails`, `BE/orders/order-product-details.entity.ts:10`.

**En la cadena del mozo:** T12 escribe `quantityPaid = quantity` cuando el cobro trae `lineItemIds` (`BE/table-sessions/table-session.service.ts:560-597`).

| Columna | Línea | Tipo en MySQL | Nulos | Por defecto | PK | FK | Único | Descripción |
|---|---|---|---|---|---|---|---|---|
| `id` | 11-12 | `int` autoincremental (por defecto de TypeORM) | No | Autoincremental | Sí | — | — | Identificador de la línea del pedido |
| `orderId` | 14-15 | `int` (el de `order.id`) | Sí (por defecto de TypeORM) | — | — | `order.id` | — | Pedido |
| `productId` | 17-18 | `int` (el de `product.id`) | Sí (por defecto de TypeORM) | — | — | `product.id` | — | Producto pedido |
| `quantity` | 20-21 | `int` | No (por defecto de TypeORM) | — | — | — | — | Cantidad |
| `quantityPaid` | 26-27 | `int` | No (por defecto de TypeORM) | `0` | — | — | — | Unidades pagadas. El comentario de las líneas 23-25 pide `0 <= quantityPaid <= quantity`, pero la base no lo controla |
| `note` | 29-30 | `text` | Sí | — | — | — | — | Nota del comensal |

**Relaciones:**

| Propiedad | Con | Tipo | Lado con la FK | Eager | `onDelete` |
|---|---|---|---|---|---|
| `order` (14-15) | `Order` | N:1 | `order_product_details.orderId` | No | **`CASCADE`** |
| `product` (17-18) | `Product` | N:1 | `order_product_details.productId` | **Sí** | No declarado |
| `selectedOptions` (32-36) | `OrderProductOption` | 1:N | `order_product_option.orderProductId` | **Sí** (con `cascade: true`) | `CASCADE`, declarado del lado de `OrderProductOption` |

**Índices y restricciones:**

- PK en `id`.
- Índices en `orderId` (línea 6), `productId` (línea 7) y (`orderId`, `productId`) (línea 8).

#### 2.8 `order_product_option`

**Entidad:** `OrderProductOption`, `BE/orders/order-product-option.entity.ts:9`.

**En la cadena del mozo:** solo se lee, dentro del árbol de ítems.

| Columna | Línea | Tipo en MySQL | Nulos | Por defecto | PK | FK | Único | Descripción |
|---|---|---|---|---|---|---|---|---|
| `id` | 10-11 | `int` autoincremental (por defecto de TypeORM) | No | Autoincremental | Sí | — | — | Identificador de la opción elegida |
| `orderProductId` | 13-14 | `int` (el de `order_product_details.id`) | Sí (por defecto de TypeORM) | — | — | `order_product_details.id` | — | Línea del pedido |
| `productOptionId` | 16-17 | `int` (el de `product_option.id`) | Sí (por defecto de TypeORM) | — | — | `product_option.id` | — | Opción del producto que se eligió |

**Relaciones:**

| Propiedad | Con | Tipo | Lado con la FK | Eager | `onDelete` |
|---|---|---|---|---|---|
| `orderProduct` (13-14) | `OrderProductDetails` | N:1 | `order_product_option.orderProductId` | No | **`CASCADE`** |
| `productOption` (16-17) | `ProductOption` | N:1 | `order_product_option.productOptionId` | **Sí** | No declarado |
| `values` (19-21) | `ProductOptionValue` | M:N | Intermedia `order_product_option_values_product_option_value` (`@JoinTable` en este lado) | **Sí** | `CASCADE` (ver 2.9) |

**Índices y restricciones:**

- PK en `id`.
- Índices en `orderProductId` (línea 6) y `productOptionId` (línea 7).

#### 2.9 `order_product_option_values_product_option_value` (intermedia M:N)

**Entidad:** no tiene clase propia. La crea el `@JoinTable()` de `OrderProductOption.values`, en `BE/orders/order-product-option.entity.ts:19-21`.

**En la cadena del mozo:** solo se lee, dentro del árbol de ítems.

| Columna | Tipo en MySQL | Nulos | Por defecto | PK | FK | Único | Descripción |
|---|---|---|---|---|---|---|---|
| `orderProductOptionId` | `int` (el de `order_product_option.id`) | No | — | Sí, compuesta | `order_product_option.id` | — | Opción elegida en la línea del pedido |
| `productOptionValueId` | `int` (el de `product_option_value.id`) | No | — | Sí, compuesta | `product_option_value.id` | — | Valor elegido |

Como en 2.5, los nombres, que no acepten nulos y la PK salen de TypeORM, porque el `@JoinTable()` no declara nada.

**Relaciones:**

- N:1 con `order_product_option`, por `orderProductOptionId`. `onDelete: CASCADE` y `onUpdate: CASCADE` (por defecto de TypeORM).
- N:1 con `product_option_value`, por `productOptionValueId`. `onDelete: CASCADE` y `onUpdate: CASCADE`, porque `ProductOptionValue` no declara la relación inversa (por defecto de TypeORM).

**Índices y restricciones:**

- PK compuesta (`orderProductOptionId`, `productOptionValueId`).
- Un índice en cada una de las dos columnas.

#### 2.10 `product`

**Entidad:** `Product`, `BE/products/product.entity.ts:11`.

**En la cadena del mozo:** solo se lee, dentro del árbol de ítems. `price` entra en el cálculo de `table_session.total`.

| Columna | Línea | Tipo en MySQL | Nulos | Por defecto | PK | FK | Único | Descripción |
|---|---|---|---|---|---|---|---|---|
| `id` | 12-13 | `int` autoincremental (por defecto de TypeORM) | No | Autoincremental | Sí | — | — | Identificador del producto |
| `name` | 15-16 | `varchar(255)` (por defecto de TypeORM) | No (por defecto de TypeORM) | — | — | — | — | Nombre |
| `description` | 18-19 | `text` | Sí | — | — | — | — | Descripción |
| `deletedSince` | 21-22 | `datetime` | Sí | — | — | — | — | Desde cuándo está borrado. No es un `@DeleteDateColumn`: TypeORM no lo filtra solo |
| `imageUrl` | 24-25 | `text` | Sí | — | — | — | — | URL de la imagen |
| `hide` | 27-28 | `tinyint` (boolean; por defecto de TypeORM) | No (por defecto de TypeORM) | — (sin valor por defecto) | — | — | — | Si el producto está oculto |
| `price` | 30-31 | `decimal(10,0)` (precisión y escala por defecto de TypeORM) | No (por defecto de TypeORM) | — | — | — | — | Precio, **sin decimales** |
| `acceptsNotes` | 33-34 | `tinyint` (boolean; por defecto de TypeORM) | No (por defecto de TypeORM) | `true` | — | — | — | Si acepta notas |
| `isVegan` | 36-37 | `tinyint` (boolean; por defecto de TypeORM) | No (por defecto de TypeORM) | `false` | — | — | — | Si es vegano |
| `glutenFree` | 39-40 | `tinyint` (boolean; por defecto de TypeORM) | No (por defecto de TypeORM) | `false` | — | — | — | Si es sin gluten |
| `category` | 42-43 | `text` | Sí | — | — | — | — | Categoría; el panel agrupa los pedidos por categoría (C3) |
| `restaurantId` | 45-46 | `varchar(36)` (el de `restaurant.id`) | Sí (por defecto de TypeORM) | — | — | `restaurant.id` | — | Restaurante |

**Relaciones:**

| Propiedad | Con | Tipo | Lado con la FK | Eager | `onDelete` |
|---|---|---|---|---|---|
| `restaurant` (45-46) | `Restaurant` | N:1 | `product.restaurantId` | No | No declarado |
| `productOptions` (48-49) | `ProductOption` | 1:N | `product_option.productId` | No (con `cascade: true`) | No declarado |
| — | `OrderProductDetails` | 1:N | `order_product_details.productId` (la relación se declara solo en `OrderProductDetails`) | No | No declarado |
| `availabilityPeriods` (51-53) | `ProductAvailabilityPeriod` | M:N | Intermedia fuera del alcance | No | — |

**Índices y restricciones:**

- PK en `id`.
- Índices en `restaurantId` (línea 6), (`restaurantId`, `name`) (línea 7), (`restaurantId`, `deletedSince`) (línea 8) y `deletedSince` (línea 9).

#### 2.11 `product_option`

**Entidad:** `ProductOption`, `BE/product-options/product-options.entity.ts:8`.

**En la cadena del mozo:** solo se lee, dentro del árbol de ítems.

| Columna | Línea | Tipo en MySQL | Nulos | Por defecto | PK | FK | Único | Descripción |
|---|---|---|---|---|---|---|---|---|
| `id` | 9-10 | `int` autoincremental (por defecto de TypeORM) | No | Autoincremental | Sí | — | — | Identificador de la opción |
| `name` | 12-13 | `varchar(255)` (por defecto de TypeORM) | No (por defecto de TypeORM) | — | — | — | — | Nombre |
| `description` | 15-16 | `text` | Sí | — | — | — | — | Descripción |
| `type` | 18-23 | `enum('single-choice','multiple-choice')` | No (por defecto de TypeORM) | `'single-choice'` | — | — | — | Si se elige un valor o varios |
| `limit` | 25-26 | `int` | No (por defecto de TypeORM) | — | — | — | — | Límite de la opción |
| `productId` | 28-29 | `int` (el de `product.id`) | Sí (por defecto de TypeORM) | — | — | `product.id` | — | Producto. La columna la crea la relación `product` |

La propiedad `productId?: number` de la línea 34 no tiene decorador, así que no es una columna mapeada.

**Relaciones:**

| Propiedad | Con | Tipo | Lado con la FK | Eager | `onDelete` |
|---|---|---|---|---|---|
| `product` (28-29) | `Product` | N:1 | `product_option.productId` | No | No declarado |
| `productOptionValues` (31-32) | `ProductOptionValue` | 1:N | `product_option_value.productOptionId` | No (con `cascade: true`) | No declarado |
| — | `OrderProductOption` | 1:N | `order_product_option.productOptionId` (la relación se declara solo en `OrderProductOption`) | No | No declarado |

**Índices y restricciones:**

- PK en `id`.
- Índice en `productId` (línea 6).

**Valores de `type`:** `single-choice` y `multiple-choice` (`BE/product-options/product-options-type.ts:2-3`). La cadena del mozo no escribe esta columna.

#### 2.12 `product_option_value`

**Entidad:** `ProductOptionValue`, `BE/product-option-values/product-option-values.entity.ts:6`.

**En la cadena del mozo:** solo se lee, dentro del árbol de ítems. `price` entra en el cálculo de `table_session.total`.

| Columna | Línea | Tipo en MySQL | Nulos | Por defecto | PK | FK | Único | Descripción |
|---|---|---|---|---|---|---|---|---|
| `id` | 7-8 | `int` autoincremental (por defecto de TypeORM) | No | Autoincremental | Sí | — | — | Identificador del valor |
| `description` | 10-11 | `text` | No | — | — | — | — | Descripción del valor |
| `limit` | 13-14 | `int` | No (por defecto de TypeORM) | — | — | — | — | Límite del valor |
| `price` | 16-17 | `decimal(10,0)` (precisión y escala por defecto de TypeORM) | No (por defecto de TypeORM) | — | — | — | — | Precio adicional, **sin decimales** |
| `productOptionId` | 19-20 | `int` (el de `product_option.id`) | Sí (por defecto de TypeORM) | — | — | `product_option.id` | — | Opción a la que pertenece. La columna la crea la relación `productOption` |

La propiedad `productOptionId?: number` de la línea 22 no tiene decorador, así que no es una columna mapeada.

**Relaciones:**

| Propiedad | Con | Tipo | Lado con la FK | Eager | `onDelete` |
|---|---|---|---|---|---|
| `productOption` (19-20) | `ProductOption` | N:1 | `product_option_value.productOptionId` | No | No declarado |
| — | `OrderProductOption` | M:N | Intermedia `order_product_option_values_product_option_value` (la relación se declara solo en `OrderProductOption`) | No | `CASCADE` (ver 2.9) |

**Índices y restricciones:**

- PK en `id`.
- Índice en `productOptionId` (línea 4).

#### 2.13 `payment`

**Entidad:** `Payment`, `BE/payments/payment.entity.ts:8`.

**En la cadena del mozo:** T11 y T12 insertan una fila (`BE/table-sessions/table-session.service.ts:929-935` y `:685-692`). T07 lee los pagos de una sesión.

| Columna | Línea | Tipo en MySQL | Nulos | Por defecto | PK | FK | Único | Descripción |
|---|---|---|---|---|---|---|---|---|
| `id` | 9-10 | `int` autoincremental (por defecto de TypeORM) | No | Autoincremental | Sí | — | — | Identificador del pago |
| `sessionId` | 12-13 | `int` (por defecto de TypeORM) | No (por defecto de TypeORM) | — | — | `table_session.id` | — | Sesión de mesa. Columna declarada que comparte nombre con la FK de la relación `session` |
| `amount` | 15-16 | `decimal(10,2)` | No (por defecto de TypeORM) | `0` | — | — | — | Monto cobrado, con propina (C10) |
| `currency` | 18-19 | `varchar(255)` (por defecto de TypeORM) | No (por defecto de TypeORM) | — | — | — | — | Moneda. T11 y T12 escriben `'UYU'` (`BE/table-sessions/table-session.service.ts:689` y `:932`) |
| `method` | 21-22 | `varchar(255)` (largo por defecto de TypeORM) | Sí | — | — | — | — | Método de pago. **No es un enum en la base** |
| `createdAt` | 24-25 | `datetime(6)` (por defecto de TypeORM) | No | `CURRENT_TIMESTAMP(6)` (por defecto de TypeORM) | — | — | — | Fecha del pago |
| `prepaid` | 27-28 | `tinyint` (boolean; por defecto de TypeORM) | No (por defecto de TypeORM) | `false` | — | — | — | Si fue prepago. T11 escribe `false`; T12, lo que trae el body |
| `userId` | 30-31 | `int` (por defecto de TypeORM) | Sí | — | — | `user.id` | — | Comensal que pagó. Nulo en los pagos manuales (C8, C10). Columna declarada que comparte nombre con la FK de la relación `user` |

**Relaciones:**

| Propiedad | Con | Tipo | Lado con la FK | Eager | `onDelete` |
|---|---|---|---|---|---|
| `session` (37-39) | `TableSession` | N:1 | `payment.sessionId` | No | No declarado |
| `user` (33-35) | `User` | N:1 | `payment.userId` | No | No declarado |

**Índices y restricciones:**

- PK en `id`.
- Índice en (`sessionId`, `createdAt`) (línea 6).

**Valores de `method`:**

| Valor | Origen |
|---|---|
| `POS`, `Cash`, `Mercadopago` | Enum `PaymentMethod` (`BE/payments/payment-method.enum.ts:2-4`). Es el tipo de `method` en el body de T12 (`BE/table-sessions/dtos/pay-session-dto.ts:10`), que lo guarda sin validarlo (`BE/table-sessions/table-session.service.ts:691`): el DTO no tiene decoradores de class-validator |
| `cash` | T11, en minúsculas (`BE/table-sessions/table-session.service.ts:934`) |

Fuera de la cadena del mozo también insertan en `payment` el webhook de MercadoPago (`BE/payments/Payment Types/MercadoPago/mercadopago.service.ts:152`) y `BE/payments/Payment Types/GenericPayment/generic-payment.service.ts:23`. Sus valores no se documentan acá.

Lo que se guarda fuera de la base (las solicitudes de cobro en Redis, y la sesión y las marcas de "Atendido" en la tablet) está en [modelo-de-datos.md, sección 3](docs/architecture/modelo-de-datos.md#3-almacenamiento-fuera-de-la-base).

---

## 4. Especificación de la API

> Si tu backend se comunica a través de API, describe los endpoints principales (máximo 3) en formato OpenAPI. Opcionalmente puedes añadir un ejemplo de petición y de respuesta para mayor claridad

El contrato completo está en [docs/api/openapi.yaml](docs/api/openapi.yaml). Se genera desde el código de la réplica con `@nestjs/swagger` y no se edita a mano; la CI falla si difiere del que genera el código (DP-52). Las rutas, los cuerpos y los eventos son los del backend actual (el [inventario del contexto](docs/context/panel-mozos-actual.md#31-endpoints-y-eventos-usados)); lo que el contexto no fijaba lo deciden las DP de cada ticket, citadas en la descripción de cada ruta. Los campos sensibles llevan `x-sensitive: true`.

**Las 17 rutas del contrato**, todas usadas por la app o por el simulador:

| Método y ruta | En el contexto | Qué hace | La usa |
|---|---|---|---|
| `POST /auth/login` | T01 | Canjea el ID token de Firebase por el JWT de la réplica | La app, al iniciar sesión; el simulador, para el segundo mozo |
| `POST /auth/guest` | T02 | Da un JWT de invitado a un comensal | El simulador, en cada escenario del comensal |
| `POST /table-sessions/join/restaurant/{restaurantId}/table/{tableNumber}` | DP-74 | El comensal se une a la mesa | El simulador (ESC-1) |
| `POST /orders` | DP-75 | El comensal crea un pedido `pending` | El simulador (ESC-2) |
| `PUT /orders/{id}/confirm` | DP-76 | Confirma un pedido y emite `order-confirmed-notification` | El simulador (ESC-2) |
| `PUT /orders/{id}/cancel` | T09 | Cancela un pedido | El simulador (ESC-7) |
| `PUT /table-sessions/{id}/request-help` | DP-130 | El comensal pide ayuda | El simulador (ESC-4) |
| `POST /payments/in-person-request` | DP-79 | El comensal pide pagar en persona y emite `in-person-payment-request` | El simulador (ESC-5 y ESC-6) |
| `GET /restaurants/{id}/tables/active` | T05 | Las mesas ocupadas con sus pedidos | La app, en el sondeo, la revisión previa y la actualización; el simulador |
| `GET /payments/in-person-requests` | T06 | Las solicitudes de cobro del restaurante | La app, en "Pagos" y en la revisión de "Confirmar pago"; el simulador (`eliminar-otra-tablet` y `confirmar-otra-tablet`) |
| `GET /table-sessions/{id}/payments` | T07 | Los pagos de una sesión de mesa | La app, en la consulta periódica de los cobros |
| `PUT /orders/{id}/send-to-kitchen` | T08 | Manda un pedido a cocina | La app ("Mandar a cocina") |
| `POST /table-sessions/{id}/add-payment` | T11 | Cobro manual del mozo | El simulador (`cobro-otra-tablet`) |
| `POST /table-sessions/{id}/pay` | T12 | Confirma una solicitud de cobro | La app ("Confirmar pago"); el simulador (`confirmar-otra-tablet`) |
| `DELETE /payments/in-person-requests/{requestId}` | T13 | Elimina una solicitud y emite `in-person-payment-request-deleted` | La app ("Eliminar"); el simulador (`eliminar-otra-tablet`) |
| `PATCH /table-sessions/close/{id}` | T14 | Cierra la sesión y libera la mesa | El simulador (`cerrar-otra-tablet`) |
| `GET /sse/waiters` | T16, T17 | El stream de eventos de los mozos del restaurante | La app; las pruebas del simulador |

**Los tres eventos de `/sse/waiters`**, sin heartbeat ni replay: `order-confirmed-notification` (lo emite `PUT /orders/{id}/confirm`), `in-person-payment-request` (lo emite `POST /payments/in-person-request`) e `in-person-payment-request-deleted` (lo emite `DELETE /payments/in-person-requests/{requestId}`).

Estos son los tres endpoints del flujo principal del mozo: ver las mesas (T05), mandar a cocina (T08) y confirmar un cobro (T12). Es un extracto del documento generado: las descripciones son las del código, y se omiten los `operationId`, los `tags` y las respuestas de error que se repiten. Los esquemas (`Table`, `PedidoDeRespuesta`, `SesionSinRelaciones`, `ErrorHttp`) están en el documento completo.

```yaml
openapi: 3.0.0
paths:
  /restaurants/{id}/tables/active:
    get:
      summary: Mesas ocupadas del restaurante con sus pedidos (T05)
      description: 'Mesas con isBusy y una sesión activa (closedAt nulo), por number ascendente. Cada sesión trae sus usuarios y sus pedidos (sin los pending, con los canceled, por createdAt ascendente). Reproduce O4 a propósito (DP-50): no excluye campos, así que llegan mercadoPagoToken, mercadoPagoRefreshToken y los email. El JWT va en Authorization: Bearer o en ?token=.'
      security:
        - bearer: []
      parameters:
        - name: id
          in: path
          required: true
          description: Uuid del restaurante.
          schema:
            type: string
      responses:
        '200':
          content:
            application/json:
              schema:
                type: array
                items:
                  $ref: '#/components/schemas/Table'
        '401':
          description: Sin JWT, vencido, con otra firma o con un userId inexistente.
        '403':
          description: Rol fuera de @Roles o restaurante distinto del del usuario.
  /orders/{id}/send-to-kitchen:
    put:
      summary: Manda un pedido a cocina (T08, DP-125)
      description: Sin body. confirmed o pending pasan a in_kitchen con sentToKitchenAt (UTC, sin fracción). No recalcula table_session.total (C5, a propósito). No emite eventos.
      security:
        - bearer: []
      parameters:
        - name: id
          in: path
          required: true
          schema:
            type: integer
      responses:
        '200':
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/PedidoDeRespuesta'
        '403':
          description: Rol fuera de admin, backoffice y waiter, o pedido de otro restaurante.
        '404':
          description: El pedido no existe.
        '409':
          description: El pedido está in_kitchen o canceled.
  /table-sessions/{id}/pay:
    post:
      summary: Confirma una solicitud de cobro (T12, DP-155)
      description: 'amountPaid += noTipAmount y tips += amount - noTipAmount, con un payment (method, prepaid y userId del cuerpo). Si la sesión queda saldada marca los pedidos y, con prepaid falso, borra las solicitudes de la sesión; siempre borra la solicitud paymentRequestId, sin evento y sin comprobar que existía (RA-5). Reproduce O2 a propósito: sin RolesGuard ni chequeo de restaurante. Reproduce C11 a propósito: con userId no numérico ("guest") escribe amountPaid y tips y responde 400, sin payment, sin marcar pedidos y sin borrar la solicitud (DP-156).'
      security:
        - bearer: []
      parameters:
        - name: id
          in: path
          required: true
          schema:
            type: integer
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/ConfirmacionDePagoDto'
      responses:
        '201':
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/SesionSinRelaciones'
        '400':
          description: Id o cuerpo inválidos, monto mayor que el total, userId inválido, o C11.
        '404':
          description: La sesión no existe.
        '409':
          description: La sesión está cerrada.
components:
  schemas:
    ConfirmacionDePagoDto:
      type: object
      required: [paymentRequestId, userId, amount]
      properties:
        paymentRequestId:
          type: string
          description: 'El id de la solicitud confirmada: texto no vacío.'
        userId:
          oneOf:
            - type: integer
            - type: string
          description: user.id del comensal. Con "guest", C11 (DP-156).
        amount:
          type: number
          description: Monto con propina. Mayor que 0, con 2 decimales como máximo.
        noTipAmount:
          type: number
          description: 'La parte sin propina: entre 0 y amount. Si falta, vale amount.'
        method:
          type: string
          description: Se guarda tal cual, sin validar el valor (POS, Cash, Mercadopago…).
        prepaid:
          type: boolean
          description: Si falta, falso. Con true, no se borran las otras solicitudes de la sesión.
```

**Ejemplo de T05.** Petición:

```http
GET /restaurants/3f0c1d2e-0000-4000-8000-000000000001/tables/active
Authorization: Bearer <jwt del mozo>
```

Respuesta `200`, recortada (los `decimal` llegan como string y las fechas en UTC):

```json
[
  {
    "id": 7,
    "number": 4,
    "seats": 4,
    "isBusy": true,
    "activeSessionId": 31,
    "restaurant": { "id": "3f0c1d2e-0000-4000-8000-000000000001", "name": "Restaurante de ejemplo", "yellowTicketSeconds": 300, "redTicketSeconds": 420, "redPulseTicketSeconds": 600, "mercadoPagoToken": "…" },
    "activeSession": {
      "id": 31,
      "createdAt": "2026-01-01T12:00:00.000Z",
      "total": "2500.00",
      "amountPaid": "0.00",
      "tips": "0.00",
      "requestingHelp": false,
      "users": [ { "id": 12, "email": "comensal@example.com", "role": "user", "restaurant": null } ],
      "orders": [
        { "id": 90, "status": "confirmed", "confirmedAt": "2026-01-01T12:05:00.000Z", "user": { "id": 12 }, "items": [ { "quantity": 2, "product": { "name": "Milanesa", "price": "1250" }, "selectedOptions": [] } ] }
      ]
    }
  }
]
```

**Ejemplo de T12**, como lo manda la app al confirmar una solicitud de $ 2.000 con $ 200 de propina, en efectivo. Petición:

```http
POST /table-sessions/31/pay
Authorization: Bearer <jwt del mozo>
Content-Type: application/json

{ "paymentRequestId": "<id de la solicitud>", "userId": 12, "amount": 2200, "noTipAmount": 2000, "method": "Cash", "prepaid": false }
```

Respuesta `201`: la sesión con `amountPaid` sumado en 2000 y `tips` en 200. Si otra tablet ya la confirmó, la réplica la cobra igual (RA-5): por eso la app revisa la solicitud con T06 antes de mandar T12 (HU-07.h2).

---

## 5. Historias de Usuario

> Documenta 3 de las historias de usuario principales utilizadas durante el desarrollo, teniendo en cuenta las buenas prácticas de producto al respecto.

El backlog completo tiene 13 historias (10 Must y 3 Should) y se ve en [docs/backlog/README.md](docs/backlog/README.md), con la cobertura de los RF, la matriz impacto/complejidad, el orden del backlog y los riesgos aceptados.

El orden tiene dos partes:

- **Lote 1:** el flujo principal. Va primero HU-02, con la pantalla "Órdenes"; después HU-01 sin la renovación, verificada sobre "Órdenes"; después HU-04, HU-06, HU-07 y HU-08.
- **Ampliación:**
  1. la renovación de la sesión;
  2. cancelar pedidos (HU-12);
  3. HU-03;
  4. los cobros y MercadoPago (HU-13);
  5. HU-05, HU-10, HU-09 y HU-11;
  6. el entorno de demo en Railway.

HU-04 y HU-06 se partieron para eso: la cancelación pasó a HU-12 y los cobros a HU-13.

**Historia de Usuario 1**

**[HU-02. Ver las mesas activas y sus pedidos](docs/backlog/historias/HU-02-mesas-activas.md)**

- **Épica:** E2. Vista del salón en tiempo real
- **Prioridad:** Must
- **Lote:** lote 1, primera historia
- **Estimación:** 5 puntos
- **Estado:** operativa, en TK-08, TK-09 y TK-10 ([#28](https://github.com/MauroUX/tabbie-waiter/pull/28), [#29](https://github.com/MauroUX/tabbie-waiter/pull/29) y [#35](https://github.com/MauroUX/tabbie-waiter/pull/35))

**Como** mozo,
**quiero** ver las mesas ocupadas con sus pedidos, sus comensales, el total, lo pagado, cuánto tiempo lleva ocupada cada una y la demora,
**para** saber en todo momento qué mesa necesita atención y darle prioridad a la que más espera.

Criterios de aceptación del camino feliz:

**HU-02.c1 · Navegación principal**

- **Dado** que el mozo inició sesión
- **Cuando** mira la pantalla de la operación
- **Entonces** ve la navegación principal con "Órdenes" y "Pagos"

**HU-02.c2 · Una tarjeta por mesa ocupada**

- **Dado** que el restaurante tiene tres mesas ocupadas, cada una con pedidos sin mandar a cocina, y dos libres
- **Cuando** el mozo abre la pestaña "Pendientes" de "Órdenes"
- **Entonces** ve tres tarjetas, una por cada mesa ocupada, y ninguna de las mesas libres
- **Y** en cada tarjeta los pedidos aparecen agrupados por categoría

**HU-02.c3 · Pestañas "Pendientes" e "Ingresadas"**

- **Dado** que una mesa tiene un pedido confirmado que no se mandó a cocina y otro que ya se mandó
- **Cuando** el mozo mira las dos pestañas de "Órdenes"
- **Entonces** en "Pendientes" ve solo el primero
- **Y** en "Ingresadas" ve solo el segundo

**HU-02.c4 · Datos de la tarjeta**

- **Dado** que una mesa está ocupada hace 25 minutos, tiene dos comensales, un total de $5000, $2000 pagados y un pedido de ayuda
- **Cuando** el mozo mira su tarjeta
- **Entonces** ve los dos comensales, el total de $5000, $2000 pagados, 25 minutos de ocupación y el ícono de ayuda

**HU-02.c5 · Color según la demora**

- **Dado** que el restaurante configuró sus tres umbrales de demora
- **Cuando** el pedido confirmado más antiguo de la mesa supera cada umbral
- **Entonces** la tarjeta pasa a amarillo al superar el primero, a rojo al superar el segundo y a rojo parpadeante al superar el tercero
- **Y** el cronómetro muestra el tiempo transcurrido desde ese pedido

Tiene 8 criterios más para los huecos (HU-02.h1 a HU-02.h8), que se ven en [su archivo](docs/backlog/historias/HU-02-mesas-activas.md).

**Historia de Usuario 2**

**[HU-04. Mandar pedidos a cocina](docs/backlog/historias/HU-04-cocina-y-cancelacion.md)**

- **Épica:** E3. Gestión de pedidos
- **Prioridad:** Must
- **Lote:** lote 1
- **Estimación:** 3 puntos
- **Estado:** operativa, en TK-12 ([#32](https://github.com/MauroUX/tabbie-waiter/pull/32)). La cancelación, HU-12, queda fuera de alcance

**Como** mozo,
**quiero** mandar a cocina los pedidos confirmados de una mesa,
**para** que la cocina reciba a tiempo lo que tiene que preparar.

Criterio de aceptación del camino feliz:

**HU-04.c1 · Mandar a cocina**

- **Dado** que la mesa 4 tiene tres pedidos en "Pendientes" y la mesa 5 tiene uno
- **Cuando** el mozo aprieta "Mandar a cocina" en la tarjeta de la mesa 4
- **Entonces** los tres pedidos de la mesa 4 dejan de verse en "Pendientes" y aparecen en "Ingresadas"
- **Y** el pedido de la mesa 5 sigue en "Pendientes"

Tiene 4 criterios más para los huecos (HU-04.h1, HU-04.h2, HU-04.h4 y HU-04.h5), que se ven en [su archivo](docs/backlog/historias/HU-04-cocina-y-cancelacion.md). La cancelación de pedidos, con HU-04.c2, HU-04.c3 y los huecos que la acompañaban, pasó a [HU-12](docs/backlog/historias/HU-12-cancelar-pedidos.md), en la ampliación.

**Historia de Usuario 3**

**[HU-07. Confirmar o eliminar una solicitud de cobro](docs/backlog/historias/HU-07-confirmar-o-eliminar-solicitud.md)**

- **Épica:** E5. Cobros
- **Prioridad:** Must
- **Lote:** lote 1
- **Estimación:** 5 puntos
- **Estado:** operativa, en TK-13 y TK-15 ([#31](https://github.com/MauroUX/tabbie-waiter/pull/31) y [#36](https://github.com/MauroUX/tabbie-waiter/pull/36)), salvo "el ítem queda marcado como pagado" de HU-07.c2, que pasó a HU-13, fuera de alcance

**Como** mozo,
**quiero** confirmar las solicitudes de cobro que cobro en persona y eliminar las que no corresponden,
**para** que cada cobro quede registrado una sola vez, sin errores, y la lista de lo que falta cobrar esté al día.

Criterios de aceptación del camino feliz:

**HU-07.c1 · Diálogo de confirmación**

- **Dado** que una solicitud presencial identifica al comensal
- **Cuando** el mozo aprieta "Confirmar pago" en su ítem
- **Entonces** aparece un diálogo de confirmación con el comensal, el monto, la propina y el tipo de pago de la solicitud

**HU-07.c2 · Confirmar el pago**

- **Dado** que el diálogo de confirmación está abierto
- **Cuando** el mozo confirma
- **Entonces** el ítem queda marcado como pagado
- **Y** lo pagado de la mesa sube en el monto de la solicitud sin la propina

**HU-07.c3 · Eliminar una solicitud**

- **Dado** que una solicitud no corresponde
- **Cuando** el mozo aprieta "Eliminar"
- **Entonces** la solicitud desaparece de la tarjeta de su mesa
- **Y** el número de "Pagos" baja en uno
- **Y** la app no pide confirmación antes de eliminarla

Tiene 4 criterios más para los huecos (HU-07.h1, HU-07.h2, HU-07.h4 y HU-07.h5), que se ven en [su archivo](docs/backlog/historias/HU-07-confirmar-o-eliminar-solicitud.md). Los dos criterios de MercadoPago, HU-07.c4 y HU-07.h3, pasaron a [HU-13](docs/backlog/historias/HU-13-cobros-y-mercadopago.md), en la ampliación.

---

## 6. Tickets de Trabajo

> Documenta 3 de los tickets de trabajo principales del desarrollo, uno de backend, uno de frontend, y uno de bases de datos. Da todo el detalle requerido para desarrollar la tarea de inicio a fin teniendo en cuenta las buenas prácticas al respecto. 

Son 16 tickets: los del walking skeleton delgado y los de las historias del lote 1 (HU-02, HU-01 sin la renovación, HU-04, HU-06, HU-07 y HU-08), en el orden en que se hacen. Antes del primero va el setup del proyecto. Los tickets de la ampliación se escriben cuando arranque. Ningún ticket tiene criterios propios: hereda los de las historias, del walking skeleton y de seguridad por su ID, y suma la Definition of Done de su tipo. El índice, con el orden y las dependencias, está en [docs/backlog/tickets/README.md](docs/backlog/tickets/README.md), y la Definition of Done en [docs/backlog/definition-of-done.md](docs/backlog/definition-of-done.md).

**Ticket 1**

### TK-01 · Réplica base: proyecto, migraciones, inicio de sesión, mesas activas y stream

| | |
|---|---|
| **Tipo** | Backend (réplica y simulador) |
| **Origen** | [Walking skeleton](docs/architecture/walking-skeleton.md): "Réplica" en el alcance; [0010](docs/adr/0010-replica-propia-desde-el-contrato.md), "Reparto" (DP-53) |
| **Readme.md** | Ticket de backend de la sección 6 |
| **Estado** | Hecho: [#19](https://github.com/MauroUX/tabbie-waiter/pull/19) |

#### Objetivo

Dejar la réplica base corriendo en el entorno local: el proyecto NestJS propio en `replica/`, con sus migraciones, el inicio de sesión, las mesas activas y el stream de eventos de los mozos, construidos desde el contrato del contexto y comprobados por HTTP (0010).

#### Criterios heredados

- [SEG-c10](docs/architecture/seguridad.md#43-criterios-nuevos) · Los secretos no están en el repo.
- [WS-c1](docs/architecture/walking-skeleton.md#5-criterios-de-aceptación) · La app arranca contra la réplica. **En parte:** que la réplica arranca desde cero con `compose.yaml`, corre sus migraciones y atiende T01, T05 y el stream de `/sse/waiters`. El criterio completo es de [TK-05](docs/backlog/tickets/TK-05-eventos-y-consulta-periodica.md).

#### Alcance

**Incluye:**

- **El proyecto NestJS** en `replica/src/`, con el stack de 0003 (NestJS 10, TypeORM, MySQL 8, Redis 7 y Node 20) y su Dockerfile (0010, DP-48).
- **Las migraciones de TypeORM** (DP-51), escritas desde [modelo-de-datos.md](docs/architecture/modelo-de-datos.md), solo con las 13 tablas del inventario (contexto, sección 3.2). Cada una dice cómo se deshace. `synchronize` queda desactivado.
- **El inicio de sesión (T01):** `POST /auth/login` canjea el ID token de Firebase por el JWT propio, con Firebase Admin, y crea la fila `user` en el primer inicio de sesión de un email (contexto, C1 y T01). Con `USE_FIREBASE` desactivada, la réplica arranca sin las credenciales de Firebase (DP-43).
- **Los guards:** `JwtAuthGuard`, que toma el JWT del encabezado `Authorization: Bearer` o del query param `?token=` y carga el usuario con su restaurante, y `RolesGuard`, que solo actúa donde se declara (contexto, sección 0, "Convenciones del backend").
- **Las mesas activas (T05):** `GET /restaurants/:id/tables/active`, con el control del restaurante y la respuesta que describe el contexto, incluidos los campos de O4, que se reproducen a propósito (DP-50).
- **El stream `GET /sse/waiters`** (T16, T17), alimentado por un `Subject` por restaurante en la memoria del proceso, sin heartbeat ni replay (contexto, sección 5). Abre con el JWT en el encabezado (0008) y responde 401 con un JWT vencido antes de abrirse (C1). Los eventos los emiten los endpoints que los originan, en [TK-03](docs/backlog/tickets/TK-03-simulador-mesas-pedidos-y-cobros.md) y [TK-13](docs/backlog/tickets/TK-13-simulador-pagos.md).
- **`compose.yaml`:** la réplica, construida desde `replica/`; MySQL 8, vacío al primer arranque, y Redis 7, sin persistencia ([infraestructura.md](docs/architecture/infraestructura.md), sección 2.1).
- **`replica/entornos/`:** los ejemplos de los dos perfiles, el normal y el de pruebas, con los nombres de las variables de [infraestructura.md](docs/architecture/infraestructura.md), sección 5, y sin valores. El perfil de pruebas tiene un vencimiento corto de `REDIS_EXPIRATION_TIME`, para HU-06.h4.
- **Las pruebas del contrato por HTTP**, en `replica/tests/` (DP-14): una por cada pieza de la base. Comprueban el método y la ruta, los guards de la tabla de trazabilidad (sin JWT responde 401 donde hay "J"), los campos del cuerpo que manda la app y los de la respuesta que lee, y validan cada respuesta contra `docs/api/openapi.yaml`.
- **El JWT de mozo de la prueba** (DP-15): la prueba inserta un mozo en MySQL y firma su JWT con el `JWT_SECRET` de la réplica, sin pasar por Firebase.
- **`docs/api/openapi.yaml`, generado** (DP-52) desde el código con `@nestjs/swagger`, con los campos sensibles marcados `x-sensitive: true`. Este ticket resuelve cómo se logra esa marca con el generador. Tres endpoints se copian en la sección 4 del `Readme.md`, cuando existan.
- **La CI** de `.github/workflows/` (DP-11), con el paso que regenera el OpenAPI y falla si difiere del commiteado (DP-52).
- **El detector de secretos** de SEG-c10, sobre todo el historial y todas las ramas.

**No incluye:**

- Los datos iniciales y las cuentas de prueba: [TK-02](docs/backlog/tickets/TK-02-datos-iniciales.md).
- Los demás endpoints y los eventos que emiten: [TK-03](docs/backlog/tickets/TK-03-simulador-mesas-pedidos-y-cobros.md), [TK-08](docs/backlog/tickets/TK-08-simulador-ordenes.md) y [TK-13](docs/backlog/tickets/TK-13-simulador-pagos.md), según el reparto de DP-53 ([índice](docs/backlog/tickets/README.md#decisiones-tomadas-2026-11-17)).
- La comprobación de O1 a O4 (SEG-c1 a SEG-c4), que necesita el simulador: TK-08 y TK-13.
- Los escenarios del simulador: TK-03, TK-08 y TK-13.
- Toxiproxy y los cortes de punta a punta: van en la ampliación (DP-04; ver el [índice](docs/backlog/tickets/README.md), "Fuera de esta descomposición").
- El entorno de demo en Railway: va al final de la ampliación.
- La app: [TK-04](docs/backlog/tickets/TK-04-app-base.md).

#### Dónde se trabaja

- **Carpetas** ([estructura.md](docs/architecture/estructura.md)): `replica/src/` (con las migraciones), `compose.yaml`, `replica/entornos/`, `replica/tests/`, `docs/api/` y `.github/workflows/`.
- **Componentes** ([componentes.md](docs/architecture/componentes.md), sección 2): `AppModule`, `AuthModule`, `FirebaseAdminModule`, los guards, `UsersModule`, `RestaurantsModule`, `TableModule`, las entidades de pedidos y productos que trae T05, `SseModule` y `RedisModule`.

#### Contrato que usa

Por su fila de la [tabla de trazabilidad](docs/context/panel-mozos-actual.md#2-tabla-de-trazabilidad) y del [inventario](docs/context/panel-mozos-actual.md#31-endpoints-y-eventos-usados):

- **HTTP:** T01 y T05.
- **Stream:** `GET /sse/waiters`, el de T16 y T17, sin los endpoints que emiten sus eventos.

Si al contexto le falta un dato del contrato, se marca como hueco y se resuelve con el humano: el código de Tabbie no se lee (0010).

#### Requisitos de prueba del backlog

- **Un vencimiento corto, configurable, de las solicitudes de cobro:** el perfil de pruebas de `replica/entornos/`. El de la sesión es de la renovación, que va en la ampliación.

#### Dependencias

- El setup del proyecto (DP-06; ver el [índice](docs/backlog/tickets/README.md), "Antes del primer ticket").

#### Pasos

1. Crear el cambio de OpenSpec, con los scenarios de SEG-c10 y de la parte de WS-c1, y una spec del contrato con una entrada por cada pieza de la base (T01, T05 y el stream), tomada del contexto.
2. Escribir las pruebas primero, y verlas fallar: el detector de secretos, el arranque de la réplica, las migraciones y el contrato.
3. Armar el proyecto NestJS en `replica/src/`, con su Dockerfile, y las migraciones de las 13 tablas.
4. Escribir los ejemplos de los perfiles en `replica/entornos/`, y armar el archivo local de variables, que no entra al repo, con las credenciales del proyecto de Firebase de Tabbie y un `JWT_SECRET` propio del entorno local.
5. Escribir `compose.yaml` con la réplica, MySQL y Redis. Levantar y comprobar que la réplica corre sus migraciones y se conecta a MySQL y Redis, también con `USE_FIREBASE` desactivada.
6. Implementar T01, los guards, T05 y el stream hasta que pasen las pruebas del contrato, con el mozo insertado y su JWT firmado.
7. Generar `docs/api/openapi.yaml`, con la marca `x-sensitive`, y validar cada respuesta contra él. Sumar a la CI el control del OpenAPI.
8. Correr el detector de secretos sobre todo el historial y todas las ramas.
9. Actualizar [infraestructura.md](docs/architecture/infraestructura.md) con los comandos reales del entorno local, [estructura.md](docs/architecture/estructura.md) si alguna carpeta quedó distinta, y la sección "Comandos" de `AGENTS.md`.
10. Abrir el PR desde una rama `mc`.

#### Definition of Done

- La de [Para todos](docs/backlog/definition-of-done.md#para-todos) y la de [Backend](docs/backlog/definition-of-done.md#backend-réplica-y-simulador).
- **Propio del ticket:**
  - La réplica arranca desde cero con `compose.yaml` y un archivo local de variables, siguiendo solo lo que dice [infraestructura.md](docs/architecture/infraestructura.md), y corre sus migraciones.
  - T01, T05 y el stream tienen su entrada en `docs/api/openapi.yaml`, generada desde el código, y su prueba del contrato, que pasa.
  - La CI falla si `docs/api/openapi.yaml` difiere del que genera el código.
  - Si una prueba del contrato no coincide con el contexto, se corrige la réplica. Si el contexto está incompleto, el hueco se lleva al humano.

#### Riesgos y decisiones

- **Riesgo aceptado (0010):** la réplica no tiene que ser 100 % igual a Tabbie. Las diferencias aparecen al conectar la app con el backend real, y se ajustan entonces.
- **Decidido (DP-48 a DP-53):** réplica propia desde el contrato, con migraciones propias y el OpenAPI generado; este ticket deja solo la base ([0010](docs/adr/0010-replica-propia-desde-el-contrato.md); [índice](docs/backlog/tickets/README.md#decisiones-tomadas-2026-11-17)).
- **Decidido (DP-14):** las pruebas de integración y de contrato de la réplica viven en `replica/tests/`, en TypeScript con Jest y Supertest, y van por HTTP contra la réplica levantada con Docker Compose, con MySQL y Redis reales ([índice](docs/backlog/tickets/README.md#decisiones-tomadas-2026-11-14)).
- **Decidido (DP-15):** la prueba del contrato inserta un mozo en MySQL y firma su JWT con el `JWT_SECRET` de la réplica, porque la réplica, como el backend (contexto, sección 0), solo verifica la firma y busca el `userId`. El canje con Firebase se prueba en [TK-02](docs/backlog/tickets/TK-02-datos-iniciales.md).
- **Decidido (DP-41):** en el lote 1, `compose.yaml` no tiene Toxiproxy y la app llega directo a la réplica. Toxiproxy se suma con la ampliación ([infraestructura.md](docs/architecture/infraestructura.md), sección 2.1).
- **Decidido (DP-43):** en la CI, las pruebas del contrato corren con `USE_FIREBASE` desactivada y un `JWT_SECRET` de prueba, sin credenciales de Firebase ([infraestructura.md](docs/architecture/infraestructura.md#6-integración-continua)).

**Ticket 2**

### TK-02 · Datos iniciales sintéticos y cuentas de prueba

| | |
|---|---|
| **Tipo** | Datos |
| **Origen** | [Walking skeleton](docs/architecture/walking-skeleton.md): "Réplica: arranca con sus datos iniciales"; backlog, "Requisitos de prueba" y "Comportamientos entre tablets" |
| **Readme.md** | Ticket de base de datos de la sección 6 |
| **Estado** | Hecho: [#20](https://github.com/MauroUX/tabbie-waiter/pull/20) y [#21](https://github.com/MauroUX/tabbie-waiter/pull/21) |

#### Objetivo

Cargar en una réplica recién creada dos restaurantes sintéticos, con sus mesas, su menú y sus mozos, y crear en el proyecto de Firebase de Tabbie las cuentas de prueba que les corresponden.

#### Criterios heredados

- [SEG-c11](docs/architecture/seguridad.md#43-criterios-nuevos) · Datos iniciales sintéticos y cuentas de prueba reconocibles.
- [WS-c1](docs/architecture/walking-skeleton.md#5-criterios-de-aceptación) · La app arranca contra la réplica. **En parte:** que la réplica corre con sus datos iniciales y que la cuenta de prueba del primer mozo del restaurante 1 inicia sesión por T01. El criterio completo es de [TK-05](docs/backlog/tickets/TK-05-eventos-y-consulta-periodica.md).

#### Alcance

**Incluye:**

- **Restaurante 1**, para el skeleton y para las pruebas con dos tablets:
  - nombre, dirección y teléfono inventados;
  - los tres umbrales de demora, ordenados (amarillo < rojo < rojo parpadeante) y entre 10 y 10800 s, con valores que dejen ver los tres colores de HU-02.c5 en pocos minutos;
  - `mercadoPagoToken` y `mercadoPagoRefreshToken` con valores de mentira que se reconocen como tales, para SEG-c4;
  - al menos seis mesas, numeradas desde 1, con su `qrCode` único y sus lugares. HU-02.c2 pide tres ocupadas y dos libres, HU-02.h2 nombra las mesas 3 y 6, y HU-04.c1 las mesas 4 y 5;
  - un menú con productos de al menos tres categorías, para agrupar los pedidos (HU-02.c2), precios sin decimales, y al menos un producto con una opción y sus valores, para que T05 traiga el árbol de ítems completo.
- **Restaurante 2**, para el aislamiento (RNF-7) de HU-01.h6 y HU-02.h7: sus propias mesas y su propio menú, y sus propios valores de mentira de MercadoPago. El skeleton no lo usa (DP-04), pero las historias del lote 1 sí.
- **Usuarios**, todos con email del dominio reservado para ejemplos (PR-3):
  - dos mozos del restaurante 1 y uno del restaurante 2, con rol `waiter` y su `restaurantId`. Tienen que existir antes de su primer inicio de sesión ([modelo-de-datos.md](docs/architecture/modelo-de-datos.md), sección 4). El segundo mozo del restaurante 1 es la "otra tablet" de los cobros del simulador y de las pruebas con dos tablets del lote 1;
  - una cuenta que no es de mozo, con rol `user` y el restaurante 1 asignado. La usan HU-01.c2 y HU-01.h5, y SEG-c4 como "un usuario que tiene asignado el restaurante 1" (DP-36);
  - una cuenta de comensal, con rol `user` y sin restaurante, solo para las comprobaciones de seguridad: es "el comensal sin restaurante" de SEG-c4 (DP-36, ajustada por DP-54). Para todo lo demás, el comensal del simulador entra como invitado, con `POST /auth/guest` (DP-17).
- **`replica/firebase/`:** el script que crea en el proyecto de Firebase de Tabbie una cuenta por cada usuario de los datos iniciales, con las mismas direcciones. Si una cuenta ya existe, no la duplica. Las contraseñas son exclusivas de estas cuentas.
- **La carga** (DP-16): el SQL de `replica/datos-iniciales/` y el servicio de `compose.yaml` que corre una sola vez, espera a que terminen las migraciones de la réplica (DP-51) y lo ejecuta. La réplica no tiene seeder.
- **Las credenciales de prueba,** que no se publican: se entregan con el formulario de entrega, y el `Readme.md` dice eso en lugar de listarlas (backlog, "Comportamientos entre tablets"; RA-7; [0009](docs/adr/0009-publicacion-del-repo-y-credenciales.md)).
- **La forma de cargar y de volver a cargar desde cero**, documentada con sus comandos en [infraestructura.md](docs/architecture/infraestructura.md), sección 2.1.

**No incluye:**

- El esquema: lo crea la réplica al arrancar ([TK-01](docs/backlog/tickets/TK-01-replica.md)).
- Las mesas ocupadas, los pedidos, los pedidos de ayuda, las solicitudes y los cobros: los genera el simulador ([TK-03](docs/backlog/tickets/TK-03-simulador-mesas-pedidos-y-cobros.md), [TK-08](docs/backlog/tickets/TK-08-simulador-ordenes.md) y [TK-13](docs/backlog/tickets/TK-13-simulador-pagos.md)).
- La baja y el alta de una cuenta de prueba, para HU-01.c4: va con la renovación, en la ampliación.
- La carga en la base de Railway: va con el entorno de demo, al final de la ampliación.

#### Dónde se trabaja

- **Carpetas** ([estructura.md](docs/architecture/estructura.md)): `replica/datos-iniciales/`, `replica/firebase/` y `compose.yaml`, para el servicio que carga los datos (DP-16). La prueba de la carga y de las cuentas, en `replica/tests/` (DP-14).
- **Componentes** ([componentes.md](docs/architecture/componentes.md), sección 2): las tablas que leen `UsersModule`, `RestaurantsModule`, `TableModule` y los módulos de productos; `FirebaseAdminModule`, que verifica el ID token de las cuentas en T01. Ningún componente de la app.

#### Contrato que usa

Por su fila de la [tabla de trazabilidad](docs/context/panel-mozos-actual.md#2-tabla-de-trazabilidad):

- **T19:** el script crea las cuentas en Firebase Authentication, y la prueba obtiene con ellas un ID token.
- **T01:** cada cuenta canjea su ID token y recibe su rol y su restaurante.
- **T05:** la prueba consulta las mesas activas del restaurante 1 con el JWT de su primer mozo, y no recibe ninguna, porque los datos iniciales no traen mesas ocupadas.

#### Requisitos de prueba del backlog

- **Datos iniciales con dos restaurantes, y dos mozos en el primero:** este ticket lo cumple. En el lote 1 los usan HU-01.h6 y HU-02.h7 (dos restaurantes), y HU-06.h3, HU-07.h2 y HU-08.h4 (dos mozos).

#### Dependencias

- [TK-01](docs/backlog/tickets/TK-01-replica.md): la réplica base, cuyas migraciones crean el esquema sobre el que se cargan los datos.

#### Pasos

1. Crear el cambio de OpenSpec, con los scenarios de SEG-c11 y de la parte de WS-c1.
2. Escribir las pruebas primero, y verlas fallar: la carga sobre una base recién creada, la recarga desde cero, el inicio de sesión de cada cuenta por T01 y las comprobaciones de SEG-c11.
3. Escribir el servicio de `compose.yaml` que corre una sola vez, espera a que la réplica cree el esquema y ejecuta el SQL de `replica/datos-iniciales/` (DP-16; [estructura.md](docs/architecture/estructura.md), sección 3).
4. Escribir los datos de los dos restaurantes, sus mesas, su menú y sus usuarios, revisando cada tabla contra [modelo-de-datos.md](docs/architecture/modelo-de-datos.md): las columnas que no aceptan nulos y no tienen valor por defecto, el uuid de `restaurant.id`, las FK que aceptan nulos pero tienen que llenarse y los valores de los enums.
5. Escribir el script de `replica/firebase/`: crea las cuentas que faltan y no toca las que existen.
6. Cargar sobre una base recién creada, recrear la base y volver a cargar. Las dos veces el resultado tiene que ser el mismo.
7. Iniciar sesión con cada cuenta por T01 contra la réplica local y comprobar su rol y su restaurante.
8. Preparar las credenciales de prueba para el formulario de entrega, fuera del repo; escribir en el `Readme.md` que se entregan así, y documentar los pasos de carga en [infraestructura.md](docs/architecture/infraestructura.md) (DP-35).
9. Abrir el PR desde una rama `mc`.

#### Definition of Done

- La de [Para todos](docs/backlog/definition-of-done.md#para-todos) y la de [Datos](docs/backlog/definition-of-done.md#datos).
- **Propio del ticket:**
  - Cada cuenta de Firebase coincide con una fila `user` de los datos, y cada fila `user` tiene su cuenta ([estructura.md](docs/architecture/estructura.md), sección 3).
  - Cada mozo recibe por T01 el rol `waiter` y su `restaurantId`; la cuenta que no es de mozo recibe su rol y el restaurante 1.
  - Correr el script dos veces no duplica ninguna cuenta.
  - **Cómo se deshace:** solo recreando la base, que vacía también lo que generó el simulador. Las cuentas de Firebase no se tocan.

#### Riesgos y decisiones

- **RA-7** ([seguridad.md](docs/architecture/seguridad.md)): "Las cuentas de prueba existen en el proyecto de Firebase de Tabbie". Sus credenciales no se publican: se entregan con el formulario de entrega ([0009](docs/adr/0009-publicacion-del-repo-y-credenciales.md)). Igual usan el dominio reservado y contraseñas exclusivas (PR-3), y el hook de pre-commit bloquea sus contraseñas (DP-07).
- **Modelo de datos, sección 4:** "El `@Check` de los umbrales no existe en MySQL"; "Los precios no tienen decimales"; "`restaurant.id` lo genera TypeORM, no MySQL"; "Los mozos tienen que existir antes de su primer inicio de sesión".
- **Decidido (DP-16):** los datos iniciales son SQL propio en `replica/datos-iniciales/`, que carga un servicio de Compose que corre una sola vez ([componentes.md](docs/architecture/componentes.md#decisiones-tomadas-2026-11-14)).
- **Decidido (DP-17, DP-36 y DP-54):** el comensal del simulador entra como invitado. Este ticket crea una sola cuenta de comensal, para SEG-c4, y le da el rol `user` a la cuenta que no es de mozo.
- **Decidido (DP-15):** este ticket prueba el canje con Firebase (T01) de cada cuenta; la prueba del contrato de [TK-01](docs/backlog/tickets/TK-01-replica.md) no lo necesita.
- **Decidido (DP-37):** SEG-c11 compara los datos iniciales con las cuentas que crea el script de `replica/firebase/`, no con una lista del `Readme.md`.
- **Decidido (DP-43):** la carga y SEG-c11 corren en la CI; el canje de cada cuenta por T01 necesita el proyecto de Firebase de Tabbie, así que se marca como prueba local y su evidencia va en el PR.

**Ticket 3**

### TK-12 · Mandar a cocina desde "Órdenes"

| | |
|---|---|
| **Tipo** | Frontend (app) |
| **Origen** | [HU-04](docs/backlog/historias/HU-04-cocina-y-cancelacion.md) · Mandar pedidos a cocina (RF-13) |
| **Readme.md** | Ticket de frontend de la sección 6 |
| **Estado** | Hecho: [#32](https://github.com/MauroUX/tabbie-waiter/pull/32) |
| **Diseño** | [O-12](docs/design/ordenes/O-12.png) envío terminado · [O-12b](docs/design/ordenes/O-12b.png) envío terminado, en "Ingresadas" · [O-13](docs/design/ordenes/O-13.png) en curso · [O-14](docs/design/ordenes/O-14.png) envío fallido · [O-15](docs/design/ordenes/O-15.png) envío a medias · [O-16](docs/design/ordenes/O-16.png) pedido que llegó durante el envío (DP-105) |

#### Objetivo

Que el mozo mande a cocina, con un toque en la tarjeta de la mesa en "Pendientes", todos los pedidos confirmados de esa mesa, sin que la acción se repita sola y sabiendo qué se mandó cuando algo falla.

#### Criterios heredados

- [HU-04.c1](docs/backlog/historias/HU-04-cocina-y-cancelacion.md#camino-feliz-1) · Mandar a cocina.
- [HU-04.h1](docs/backlog/historias/HU-04-cocina-y-cancelacion.md#huecos) · El envío a cocina falla.
- [HU-04.h2](docs/backlog/historias/HU-04-cocina-y-cancelacion.md#huecos) · Envío a medias.
- [HU-04.h4](docs/backlog/historias/HU-04-cocina-y-cancelacion.md#huecos) · Pedido que llega durante el envío.
- [HU-04.h5](docs/backlog/historias/HU-04-cocina-y-cancelacion.md#huecos) · Doble toque. **En parte:** el envío a cocina. La cancelación se comprueba con HU-12, en la ampliación.

#### Alcance

**Incluye:**

- **El botón "Mandar a cocina"** en la tarjeta de cada mesa, en la pestaña "Pendientes", solo en las mesas con pedidos `confirmed`. No pide confirmación (RNF-9).
- **La acción**, con las reglas comunes de Acciones (0007), que este ticket deja escritas para las acciones que vienen después ([TK-15](docs/backlog/tickets/TK-15-confirmar-o-eliminar-solicitud.md) y [TK-16](docs/backlog/tickets/TK-16-cerrar-mesa.md)):
  - **revisión previa:** actualiza la mesa (T05) antes de actuar. Si ya no tiene pedidos `confirmed`, avisa y no actúa;
  - **bloqueo:** mientras la acción está en curso, el botón de esa mesa no está disponible (HU-04.h5);
  - **sin reintentos:** usa el cliente de las acciones de [TK-07](docs/backlog/tickets/TK-07-cliente-de-acciones.md);
  - **actualización posterior:** al terminar, actualiza mesas y solicitudes (T05 y T06). Si la acción falla o no responde, las actualiza antes de dejar intentarla de nuevo.
- **Qué pedidos manda** (HU-04.h4): los que el mozo veía al tocar el botón y que, en la revisión previa, siguen `confirmed` (DP-31).
- **Una petición por pedido** (C5): un `PUT /orders/:id/send-to-kitchen` sin body por cada uno de esos pedidos. Van en serie y siguen aunque una falle; al final, la app actualiza la mesa y avisa cuáles no salieron, sin reintentos (RNF-6, DP-32).
- **El resultado, por pedido:**
  - **todos salen bien:** los pedidos pasan a "Ingresadas" con la actualización posterior;
  - **algunos fallan:** los que salieron bien pasan a "Ingresadas", los otros siguen en "Pendientes", y la app avisa cuántos no se mandaron (HU-04.h2);
  - **falla o no responde en 10 s:** la app avisa que no se pudo confirmar el envío, no lo repite y actualiza las mesas antes de habilitar el botón otra vez (HU-04.h1).
- **El pedido que llega durante el envío** queda en "Pendientes", con su aviso, y no se manda sin que el mozo lo haya visto (HU-04.h4, DP-31).
- **Los estados de la tarjeta durante la acción:** en curso, terminada, a medias y fallida, con sus mensajes en español.
- **Registro de diagnóstico:** cada envío y su resultado por pedido, por ID y sin cuerpos (PA-6).

**No incluye:**

- Cancelar pedidos: HU-12, en la ampliación.
- El aviso de pedido confirmado y el contador que parpadea: HU-03, en la ampliación. HU-03.h5 usa los envíos de este ticket.
- Cambios en la réplica: el envío es T08, que construye [TK-08](docs/backlog/tickets/TK-08-simulador-ordenes.md).

#### Dónde se trabaja

- **Carpetas** ([estructura.md](docs/architecture/estructura.md)): `salon/`, donde viven la pantalla "Órdenes" y sus acciones, con sus pruebas en `test/` y `androidTest/`. Usa, sin cambiarlo, el cliente de `comun/red/`.
- **Componentes** ([componentes.md](docs/architecture/componentes.md), sección 1): Acciones (reglas comunes y "Mandar a cocina"), Pantalla "Órdenes", Salón (revisión previa y actualización) y Cobros (actualización de solicitudes).
- **Diseño:** las imágenes del campo "Diseño", y la [guía del sistema de diseño](docs/design/sistema-de-diseno.md), secciones 4.1, 4.10, 5.1, 6.3 y 7.2. El tema y los componentes genéricos ya están en `comun/ui/`.

#### Contrato que usa

Por su fila de la [tabla de trazabilidad](docs/context/panel-mozos-actual.md#2-tabla-de-trazabilidad):

- **T08:** `PUT /orders/:id/send-to-kitchen`, sin body, uno por pedido.
- **T05:** la revisión previa y la actualización de mesas.
- **T06:** la actualización de solicitudes.

#### Requisitos de prueba del backlog

- **Una forma de provocar fallos parciales al mandar a cocina:**
  - **fallo, falta de respuesta o demora de una sola petición** (HU-04.h1, HU-04.h2 y HU-04.h4): en la app, con MockWebServer (DP-20; [infraestructura.md](docs/architecture/infraestructura.md), sección 4);
  - **fallo de negocio** (HU-04.h2), en el dispositivo: el simulador cancela, como comensal, uno de los pedidos justo antes del envío ([TK-08](docs/backlog/tickets/TK-08-simulador-ordenes.md)); la réplica rechaza ese y acepta los demás.

#### Dependencias

- [TK-09](docs/backlog/tickets/TK-09-ordenes.md): "Órdenes" con sus pestañas.
- [TK-07](docs/backlog/tickets/TK-07-cliente-de-acciones.md): el cliente de las acciones.
- [TK-08](docs/backlog/tickets/TK-08-simulador-ordenes.md): ESC-7, para el fallo de negocio de HU-04.h2.

#### Pasos

1. Crear el cambio de OpenSpec, con un scenario por cada criterio heredado, con el `PUT` de T08 y las respuestas de la réplica.
2. Escribir las pruebas primero, y verlas fallar:
   - **locales**, de Acciones con MockWebServer (DP-20): todos bien, uno que falla y los siguientes que salen igual (DP-32), ninguno responde, el bloqueo, la actualización antes de habilitar otra vez, y el pedido nuevo que llega durante una petición demorada y no entra (HU-04.h4, DP-31);
   - **en el dispositivo**, contra la réplica local: HU-04.h2 con ESC-7 y HU-04.h5 con dos toques seguidos. La de HU-04.c1 ya está escrita: es el E2E del flujo principal (DP-107).
3. Escribir las reglas comunes de Acciones: revisión previa, bloqueo y actualización posterior.
4. Escribir la acción "Mandar a cocina": qué pedidos manda, una petición por pedido en serie y el resultado de cada uno.
5. Escribir el botón y los estados de la tarjeta, con sus mensajes, siguiendo el diseño.
6. Pasar todas las pruebas, en la tablet de referencia y en la mínima.
7. Comprobar que qué pedidos se mandan y las peticiones en serie siguen lo que dicen DP-31 y DP-32 en [componentes.md](docs/architecture/componentes.md#decisiones-tomadas-2026-11-14), y corregirlo ahí si la implementación encontró algo que lo contradice.
8. Abrir el PR desde una rama `mc`, con capturas de los estados de la tarjeta.

#### Definition of Done

- La de [Para todos](docs/backlog/definition-of-done.md#para-todos) y la de [Frontend](docs/backlog/definition-of-done.md#frontend-app).
- **Propio del ticket:**
  - El registro de diagnóstico de cada prueba muestra una sola petición por pedido, también cuando la acción no respondió.
  - Las reglas comunes de Acciones quedan en un solo lugar, listas para confirmar y eliminar solicitudes, cerrar una mesa y las acciones de la ampliación.
  - Las pruebas comprueban DP-31 y DP-32, tal como están escritas en [componentes.md](docs/architecture/componentes.md#decisiones-tomadas-2026-11-14).
  - El E2E del flujo principal, `bash android/scripts/e2e.sh`, pasa completo, sin cambiar el test (DP-107). Es la prueba de HU-04.c1 en el dispositivo: no se escribe otra. Busca el botón por su texto, "Mandar a cocina", dentro de la tarjeta de la mesa.

#### Riesgos y decisiones

- **C5:** el envío es un `PUT` por pedido, así que un envío puede salir a medias, y un pedido que ya no está `confirmed` se rechaza.
- **0007, Consecuencias:** "Si una acción no responde, la app no sabe si se registró. El mozo decide si repetirla después de ver el estado actualizado".
- **Decidido (DP-31):** "Mandar a cocina" manda los pedidos que el mozo veía al tocar el botón y que, en la revisión previa, siguen `confirmed`. Los que llegaron durante el envío quedan en "Pendientes" con su aviso ([componentes.md](docs/architecture/componentes.md#decisiones-tomadas-2026-11-14)).
- **Decidido (DP-32):** las peticiones van en serie y siguen aunque una falle. Al final, la app actualiza la mesa y avisa cuáles no salieron, sin reintentos (RNF-6).
- **Decidido (DP-20 y DP-04):** el fallo de una sola petición se prueba en la app con MockWebServer. Los cortes de punta a punta con Toxiproxy van en la ampliación.

---

## 7. Pull Requests

> Documenta 3 de las Pull Requests realizadas durante la ejecución del proyecto

**Cómo se trabajó.** Cada ticket se trabaja en su rama `mc/tk-NN-<slug>` y entra por un PR con `Closes #n`: los de la Entrega 2 en `feature/entrega-2-mc`, y desde el diseño, en `final-project-mc`. Todos siguen el mismo ciclo: el change de OpenSpec aprobado por el humano, los tests primero y vistos en rojo, congelados por su huella, la implementación hasta el verde, la CI en verde, la revisión adversarial y el merge del humano. Los tickets que no dependían entre sí se trabajaron en paralelo, en tres clones del repositorio, cada uno en su rama. Antes de cada merge, el subagente `adversarial-reviewer` revisó el PR contra los criterios del ticket, su informe quedó como comentario del PR, y los hallazgos que se corrigieron entraron en el mismo PR, con un test que falla primero.

En la Entrega 2 se mergearon [#19](https://github.com/MauroUX/tabbie-waiter/pull/19) (TK-01), [#20](https://github.com/MauroUX/tabbie-waiter/pull/20) y [#21](https://github.com/MauroUX/tabbie-waiter/pull/21) (TK-02), [#22](https://github.com/MauroUX/tabbie-waiter/pull/22) (TK-03) y [#23](https://github.com/MauroUX/tabbie-waiter/pull/23) (TK-04). Hacia `final-project-mc`:

- [#24](https://github.com/MauroUX/tabbie-waiter/pull/24) · El sistema de diseño y las maquetas del lote 1
- [#25](https://github.com/MauroUX/tabbie-waiter/pull/25) · El E2E del flujo principal, escrito antes que las pantallas
- [#26](https://github.com/MauroUX/tabbie-waiter/pull/26) · TK-05 · App: eventos y consulta periódica
- [#27](https://github.com/MauroUX/tabbie-waiter/pull/27) · TK-06 · Aviso sin conexión y reconexión, con MockWebServer
- [#28](https://github.com/MauroUX/tabbie-waiter/pull/28) · TK-08 · Simulador: lo que piden "Órdenes" y el inicio de sesión
- [#29](https://github.com/MauroUX/tabbie-waiter/pull/29) · TK-09 · Navegación principal y pantalla "Órdenes"
- [#30](https://github.com/MauroUX/tabbie-waiter/pull/30) · TK-07 · App: cliente de las acciones, sin reintentos (WS-c11)
- [#31](https://github.com/MauroUX/tabbie-waiter/pull/31) · TK-13 · Simulador: lo que piden "Pagos"
- [#32](https://github.com/MauroUX/tabbie-waiter/pull/32) · TK-12 · "Mandar a cocina" y las reglas comunes de las acciones
- [#33](https://github.com/MauroUX/tabbie-waiter/pull/33) · TK-11 · Inicio de sesión: pantalla, rechazo y sesión guardada
- [#34](https://github.com/MauroUX/tabbie-waiter/pull/34) · TK-14 · La pantalla "Pagos" con las solicitudes de cobro y su indicador
- [#35](https://github.com/MauroUX/tabbie-waiter/pull/35) · TK-10 · Datos de la tarjeta y cronómetro de demora
- [#36](https://github.com/MauroUX/tabbie-waiter/pull/36) · TK-15 · Confirmar o eliminar una solicitud de cobro

Los tres de abajo muestran, de punta a punta, la regla que más cuida el producto: que ningún cobro ni ninguna acción salga dos veces (RNF-6, M-2).

**Pull Request 1**

[#30 · TK-07 · App: cliente de las acciones, sin reintentos (WS-c11)](https://github.com/MauroUX/tabbie-waiter/pull/30)

- **Qué trae:** `ClienteDeAcciones`, que manda cada petición una sola vez, con un tope de 10 s, la termina como hecha, rechazada, sin respuesta o fallida, y actualiza mesas y solicitudes antes de terminar. También trae la guardia del cliente HTTP contra el segundo envío.
- **Qué encontró:** una sonda con MockWebServer mostró que OkHttp vuelve a mandar un `POST` ante un 307, un 308 o un 503 con `Retry-After: 0`, aunque `retryOnConnectionFailure` esté apagado. De ahí salió la guardia (DP-150), con un interceptor de aplicación que marca la petición y uno de red que corta el segundo envío.
- **Cómo se probó:** 55 tests escritos primero y congelados; 48 en rojo contra el esqueleto, y los 7 que pasaron eran los controles declarados en el plan. WS-c11, 20 de 20 en tiempo real: una sola T11 en cada repetición.
- **Revisión adversarial:** no encontró ningún camino por el que una acción salga dos veces a la red. Siete de sus hallazgos (R1 a R4 y R6 a R8), entre ellos una cancelación que dejaba la acción sin resultado en el registro y un test que no detectaba un segundo cliente, se corrigieron en el mismo PR, cada uno con su test primero.

**Pull Request 2**

[#32 · TK-12 · "Mandar a cocina" y las reglas comunes de las acciones](https://github.com/MauroUX/tabbie-waiter/pull/32)

- **Qué trae:** el botón "Mandar a cocina" en la tarjeta de cada mesa de "Pendientes", con un `PUT` por pedido, en serie, que sigue aunque uno falle, y las reglas comunes de las acciones (revisión previa, bloqueo y actualización posterior) que después reusó TK-15. Es el ticket de frontend de la sección 6.
- **Cómo se probó:** 533 tests locales en verde, capturas incluidas; en el emulador, HU-04.h2 (un pedido cancelado por el comensal justo antes, con ESC-7, recibe el 409 y los otros salen) y HU-04.h5 (dos toques seguidos mandan un solo `PUT` por pedido), a 1280×800 y a 1920×1200. Con este PR el E2E del flujo principal pasó completo, sin cambiar el test.
- **Revisión adversarial:** encontró que un pedido repetido en la respuesta de T05 salía en dos `PUT`, y que el aviso de un envío fallido pasaba a un grupo nuevo en la misma mesa. Los dos se corrigieron con un test que falla primero y un 5 porqués en el PR.

**Pull Request 3**

[#36 · TK-15 · Confirmar o eliminar una solicitud de cobro](https://github.com/MauroUX/tabbie-waiter/pull/36)

- **Qué trae:** "Confirmar pago", con un diálogo y una revisión previa propia (una T06 después del toque) que no confirma si la solicitud ya no está o cambió; "Eliminar", sin diálogo; un bloqueo por solicitud, compartido por las dos acciones, y el escenario `confirmar-otra-tablet` del simulador, que hace de segunda tablet.
- **Cómo se probó:** 999 tests locales en verde; la réplica, 82 tests, y el simulador, 31, sobre una base recién cargada; en el emulador, los seis pasos de `confirmar-en-dispositivo.sh` a 1280×800 y a 1920×1200. La prueba de dos tablets (HU-07.h2) falla si se quita la revisión previa: la app manda su T12 y la réplica lo cobra.
- **Revisión adversarial:** encontró dos órdenes de eventos que la revisión previa no veía, uno de ellos con un cobro duplicado entre dos tablets. Se corrigieron en el mismo PR (`c2c41bc`), con 8 tests nuevos que fallaban contra el código anterior.
