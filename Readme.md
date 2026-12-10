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

Tabbie Waiter App es una app Android para tablet con la que el mozo opera el salón durante todo el turno: ve las mesas ocupadas y sus pedidos, los manda a cocina, atiende los pedidos de ayuda, cobra en persona y cierra la mesa. Reemplaza al panel de mozos que hoy es una sección de la app de comensales de Tabbie, y usa el mismo backend sin modificarlo.

### **0.4. URL del proyecto:**

> Puede ser pública o privada, en cuyo caso deberás compartir los accesos de manera segura. Puedes enviarlos a [alvaro@lidr.co](mailto:alvaro@lidr.co) usando algún servicio como [onetimesecret](https://onetimesecret.com/).

https://github.com/MauroUX/tabbie-waiter/tree/feature/entrega-2-mc

Todavía no hay despliegue público: en la Entrega 2 el sistema se verifica en local, con las [instrucciones de instalación](#14-instrucciones-de-instalación). El entorno de demo en Railway y el APK en GitHub Releases llegan al final de la ampliación ([infraestructura.md](docs/architecture/infraestructura.md), secciones 2.2 y 3).

### 0.5. URL o archivo comprimido del repositorio

> Puedes tenerlo alojado en público o en privado, en cuyo caso deberás compartir los accesos de manera segura. Puedes enviarlos a [alvaro@lidr.co](mailto:alvaro@lidr.co) usando algún servicio como [onetimesecret](https://onetimesecret.com/). También puedes compartir por correo un archivo zip con el contenido

https://github.com/MauroUX/tabbie-waiter/tree/feature/entrega-2-mc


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

El MVP incluye lo necesario para que un restaurante opere un turno completo sin usar el panel web. Se organiza en siete épicas, priorizadas como Must o Should. El detalle está en el [alcance](docs/prd/tabbie-waiter-mvp.md#4-alcance-del-mvp) y los [requisitos funcionales](docs/prd/tabbie-waiter-mvp.md#6-requisitos-funcionales) del PRD.

| Épica | Prioridad | Qué hace el mozo |
|---|---|---|
| E1. Acceso del mozo | Must | Inicia sesión con email y contraseña. Solo entran mozos y la sesión se renueva sola. Cerrar sesión es Should. |
| E2. Vista del salón en tiempo real | Must | Ve las mesas ocupadas con sus pedidos, comensales, total, lo pagado y un cronómetro de demora, y recibe un aviso por cada pedido confirmado. |
| E3. Gestión de pedidos | Must | Manda a cocina los pedidos confirmados de una mesa y cancela pedidos que no tengan nada cobrado. |
| E4. Pedidos de ayuda | Should | Da por atendido un pedido de ayuda en su tablet. |
| E5. Cobros | Must | Registra cobros manuales, ve las solicitudes de cobro presencial, las confirma o elimina, y ve los cobros de cada mesa. |
| E6. Cierre de mesa | Must | Cierra la mesa, con una advertencia si queda saldo pendiente. |
| E7. Impresora virtual de comandas | Should | Consulta los pedidos confirmados que todavía no se mandaron a cocina. |

Además:

- **Requisitos no funcionales** ([sección 7 del PRD](docs/prd/tabbie-waiter-mvp.md#7-requisitos-no-funcionales)): tiempos máximos para que los cambios lleguen a la tablet, recuperación sola tras un corte de conexión, ninguna acción que cambie datos se repite sola, aislamiento por restaurante, confirmación de las acciones que cierran la sesión, la mesa o un cobro, y tablet en horizontal y en español.
- **Fuera del alcance** ([sección 5 del PRD](docs/prd/tabbie-waiter-mvp.md#5-no-alcance)): entre otros, tomar pedidos (los hace el comensal), cobrar con MercadoPago, imprimir en una impresora Bluetooth, operar sin conexión, avisos con la pantalla bloqueada y cualquier cambio en el backend.
- **Restricciones** ([sección 9 del PRD](docs/prd/tabbie-waiter-mvp.md#9-restricciones-y-supuestos)): app nativa Android para tablet, el mismo backend sin cambios y la misma autenticación que el panel actual.

### **1.3. Diseño y experiencia de usuario:**

> Proporciona imágenes y/o videotutorial mostrando la experiencia del usuario desde que aterriza en la aplicación, pasando por todas las funcionalidades principales.

**Estado en la Entrega 2:** la app tiene las dos pantallas del walking skeleton, **sin diseño** a propósito (TK-04): primero se conecta todo de punta a punta, y el diseño llega con las pantallas del lote 1.

1. **Inicio de sesión:** email y contraseña del mozo. Inicia sesión en Firebase y canjea el ID token por el JWT de la réplica (T01). Tiene sus estados de carga, error y sin conexión.
2. **Salón:** la lista de mesas ocupadas del restaurante del mozo (T05), con sus estados de carga, error, vacío y sin conexión. Las mesas las ocupa el simulador de comensales (ESC-1).

La tablet es horizontal y en español, con la referencia de 10,1" a 1920×1200 y el mínimo de 8" a 1280×800. Las pantallas con diseño ("Órdenes", "Pagos" y el inicio de sesión completo) implementan el diseño de `docs/design/` (DP-105), en los tickets TK-09 a TK-16.

### **1.4. Instrucciones de instalación:**
> Documenta de manera precisa las instrucciones para instalar y poner en marcha el proyecto en local (librerías, backend, frontend, servidor, base de datos, migraciones y semillas de datos, etc.)

Lo que funciona en la Entrega 2 (TK-01 a TK-04): la réplica con MySQL y Redis, los datos iniciales, el simulador de comensales y la app, que inicia sesión y muestra las mesas ocupadas. La lista completa de comandos está en [AGENTS.md](AGENTS.md#comandos) (réplica, datos y simulador) y en [android/CLAUDE.md](android/CLAUDE.md) (app).

**Requisitos**

- Docker con Docker Compose. La réplica, las pruebas y el simulador corren en contenedores de Node 20: en la máquina no hace falta Node.
- Para la app: JDK 17, el SDK de Android con la plataforma 35 y un emulador de tablet (el de referencia es un AVD de 8" a 1280×800, `tablet-8-1280x800`).
- Para iniciar sesión desde la app: el proyecto de Firebase de desarrollo (ADR 0009). Sin Firebase se levanta y se prueba la réplica, pero no se inicia sesión.

**1. Variables de entorno.** Cada archivo de `replica/entornos/` se crea copiando su `.example`, que trae solo los nombres de las variables. Los valores no se versionan.

| Perfil | Archivo | Para qué |
|---|---|---|
| Pruebas | `replica/entornos/pruebas.env` | Sin Firebase (`USE_FIREBASE` desactivada): la suite de la réplica y la del simulador, como en la CI |
| Local | `replica/entornos/local.env` | Con Firebase: iniciar sesión desde la app |
| Cuentas | `replica/entornos/cuentas.env` | El script que crea las cuentas de prueba en Firebase |

**2. Réplica, base de datos y datos iniciales.** Un solo comando levanta la réplica, MySQL 8 y Redis 7. La réplica corre sus migraciones al arrancar, y un servicio carga una vez los datos iniciales sintéticos: dos restaurantes, con sus mesas, su menú y sus mozos.

```bash
docker compose --env-file replica/entornos/local.env up -d --build --wait
```

Para volver a empezar desde cero, o al cambiar de perfil: `docker compose --env-file replica/entornos/local.env down -v`.

**3. Ocupar mesas con el simulador.** Los datos iniciales no traen mesas ocupadas (TK-02), así que sin este paso el Salón sale vacío. ESC-1 hace entrar comensales invitados a una mesa:

```bash
docker compose --env-file replica/entornos/local.env --profile simulador run --rm --build simulador esc-1 --mesa 1 --comensales 2
```

ESC-2 confirma pedidos (evento `order-confirmed-notification`) y ESC-5 pide un cobro presencial (evento `in-person-payment-request`).

**4. La app.** `android/app/google-services.json` es la configuración de Firebase de la app y no se versiona (DP-89). Sin él la app compila, pero el inicio de sesión falla con `motivo=sin-configuracion-de-firebase`. Desde `android/`, con el emulador levantado:

```bash
./gradlew installLocalDebug
```

La variante `local` apunta a `http://10.0.2.2:3000/`, que es la máquina de desarrollo vista desde el emulador. En una tablet física se compila con `-PurlBase=http://localhost:<puerto>/` y se usa `adb reverse tcp:<puerto> tcp:<puerto>` (DP-98).

**5. Qué verificar.** Con la cuenta del primer mozo del restaurante 1, el inicio de sesión lleva al Salón, que muestra la mesa que ocupó ESC-1. El registro de diagnóstico se lee con `adb logcat -d -v raw -s TabbieDiag:I`.

**Pruebas**

| Qué | Comando |
|---|---|
| Suite de la réplica (sin Firebase, con el stack levantado con `pruebas.env` sobre una base recién cargada) | `docker compose --env-file replica/entornos/pruebas.env --profile pruebas run --rm --build pruebas` |
| Suite del simulador, después de la de la réplica | `docker compose --env-file replica/entornos/pruebas.env --profile pruebas run --rm --build pruebas-simulador` |
| Carga de datos desde cero | `bash replica/tests/datos/carga-desde-cero.sh replica/entornos/pruebas.env` |
| Tests locales de la app y ktlint, desde `android/` | `./gradlew testLocalDebugUnitTest spotlessCheck` |
| Tests de la app en el emulador, contra la réplica de `local.env`, desde `android/` | `bash scripts/pruebas-en-dispositivo.sh local` |

**Cuentas de prueba:** usan un dominio reservado para ejemplos (`@example.com`). Las credenciales de las cuentas de prueba (los mozos y los demás usuarios de los datos iniciales) se entregan con el formulario de entrega y no se publican en el repositorio.

---

## 2. Arquitectura del Sistema

### **2.1. Diagrama de arquitectura:**
> Usa el formato que consideres más adecuado para representar los componentes principales de la aplicación y las tecnologías utilizadas. Explica si sigue algún patrón predefinido, justifica por qué se ha elegido esta arquitectura, y destaca los beneficios principales que aportan al proyecto y justifican su uso, así como sacrificios o déficits que implica.

La vista general está en [docs/architecture/README.md](docs/architecture/README.md), con el diagrama de contexto (C4, nivel 1), el patrón y la tabla completa de beneficios y sacrificios. En la Entrega 2 ya existen la réplica, MySQL, Redis, el simulador y la app base (TK-01 a TK-04), conectados como muestra el diagrama de contenedores, sin Toxiproxy; el resto de los componentes llega con los tickets del lote 1.

Diagrama de contenedores (C4, nivel 2) del sistema de pruebas: la app contra la réplica del backend, con el simulador en lugar del comensal y Toxiproxy en el medio para provocar cortes. Toxiproxy entra con la ampliación del backlog: en el lote 1 la app llega directo a la réplica.

```mermaid
flowchart LR
    mozo["Mozo<br/>[Persona]"]

    subgraph prueba["Sistema de pruebas"]
        app["Waiter App<br/>[Contenedor: app Android]<br/>Kotlin, Jetpack Compose, MVVM, Hilt,<br/>Retrofit y OkHttp, OkHttp SSE, DataStore"]
        toxi["Toxiproxy<br/>[Contenedor: proxy TCP controlado por API]<br/>Provoca cortes y demoras"]
        replica["Réplica del backend<br/>[Contenedor: NestJS 10, TypeORM, Node 20]<br/>Propia, desde el contrato del contexto"]
        mysql[("MySQL 8<br/>[Contenedor: base de datos relacional]<br/>Datos iniciales sintéticos")]
        redis[("Redis 7<br/>[Contenedor: almacén clave-valor]<br/>Solicitudes de cobro presencial, con TTL")]
        sim["Simulador de comensales<br/>[Contenedor: CLI en TypeScript sobre Node 20]"]
    end

    firebase["Firebase Authentication<br/>[Sistema externo: Google]<br/>Proyecto de Firebase de Tabbie"]

    mozo -->|"Usa, en la tablet"| app
    app -->|"Email y contraseña; recibe el ID token (SDK de Firebase)"| firebase
    app -->|"Canje: POST /auth/login con el ID token; recibe el JWT"| toxi
    app -->|"HTTP/JSON con Authorization: Bearer JWT"| toxi
    app -->|"Stream de eventos: GET /sse/waiters con Authorization: Bearer JWT"| toxi
    toxi -->|"Reenvía el mismo tráfico TCP"| replica
    replica -->|"Verifica el ID token (Firebase Admin)"| firebase
    replica -->|"Consultas SQL (TypeORM)"| mysql
    replica -->|"Solicitudes de cobro: escritura, SCAN, GET y DEL"| redis
    sim -->|"HTTP/JSON: endpoints de la app del comensal"| replica

    classDef persona fill:#08427b,stroke:#052e56,color:#ffffff
    classDef contenedor fill:#438dd5,stroke:#2e6295,color:#ffffff
    classDef externo fill:#6b6b6b,stroke:#4d4d4d,color:#ffffff
    class mozo persona
    class app,toxi,replica,mysql,redis,sim contenedor
    class firebase externo
    style prueba fill:none,stroke:#888888,stroke-dasharray:5 5
```

**Patrón:** un cliente nativo sobre un backend existente con contrato fijo, probado contra una réplica propia de ese contrato. La app usa los mismos endpoints y eventos que el panel actual y rodea los huecos del backend con su propio comportamiento. La réplica se construye desde el contrato y el comportamiento que documenta el contexto, con los huecos reproducidos a propósito; la intención es que pasar al backend real sea cambiar la URL base, y las diferencias que aparezcan al conectar se ajustan entonces (ADR 0010).

**Beneficios principales:**

- la herramienta del mozo se separa de la app de comensales sin tocar el backend;
- pasar al backend real debería ser cambiar la URL base: es la intención, no una garantía;
- la plataforma admite lo que viene después: impresora Bluetooth, operación sin conexión y avisos con la pantalla bloqueada;
- pruebas reproducibles, con datos sintéticos y fallos provocados;
- una sola fuente de verdad, y ningún cobro duplicado por reintentos.

**Sacrificios principales:**

- la app hereda los huecos del backend (O1 a O4): los rodea, no los resuelve;
- no hay renovación del JWT: renovar es volver a canjear el ID token de Firebase;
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

- **App** (Kotlin y Jetpack Compose, MVVM con flujo de datos unidireccional y Hilt):
  - **Sesión:** inicio de sesión en Firebase, canje por el JWT del backend, renovación, control del rol y cierre de sesión.
  - **Cliente HTTP** (Retrofit y OkHttp): un solo cliente para las consultas y las acciones; agrega el JWT, no reintenta nada por su cuenta y espera 4 s una consulta y 10 s una acción.
  - **Eventos** (OkHttp SSE): la única conexión al stream de mozos, con el JWT en el encabezado y con reconexión.
  - **Monitor de conexión:** un sondeo cada 5 s con las mesas activas, que detecta los cortes y muestra el aviso de que no hay conexión.
  - **Salón** y **Cobros:** mesas activas y pedidos, y solicitudes y cobros de cada mesa, en memoria.
  - **Acciones:** mandar a cocina, cancelar, cobrar, confirmar o eliminar una solicitud y cerrar la mesa, con revisión previa y sin reintentos.
  - **Marcas de "Atendido"** (DataStore).
  - **Pantallas:** inicio de sesión, navegación principal, "Órdenes", "Pagos" e impresora virtual.
- **Réplica** (NestJS 10, TypeORM, MySQL 8, Redis 7 y Node 20): un backend propio, construido desde el contrato y el comportamiento del contexto, con solo lo que usan la app y el simulador y con los huecos O1 a O4 reproducidos a propósito. Tiene módulos de autenticación y Firebase Admin, los guards, restaurantes, pedidos, sesiones de mesa, pagos (solicitudes en Redis) y el stream de eventos, sus migraciones propias y el OpenAPI generado desde el código.
- **Simulador de comensales** (TypeScript sobre Node 20): una línea de comandos con escenarios que hacen lo que hace el comensal, que entra como invitado (ocupar una mesa, confirmar pedidos, pedir ayuda, pedir un cobro presencial y cancelar), los cobros de otra tablet con la cuenta del segundo mozo, un registro del turno y la medición de las métricas, que lee MySQL con consultas de solo lectura.

El [walking skeleton](docs/architecture/walking-skeleton.md) es la épica facilitadora que conecta de punta a punta la app, la réplica y el simulador antes del lote 1 del backlog: inicio de sesión, eventos, consulta periódica, aviso sin conexión y recuperación después de un corte, con sus propios criterios de aceptación. Es delgado: la reconexión, el aviso y el cliente que no reintenta se prueban como lógica de la app, con MockWebServer, y los cortes reales con Toxiproxy, la renovación del JWT, el segundo mozo, el otro restaurante, el pedido de ayuda y MercadoPago pasan a la ampliación.

### **2.3. Descripción de alto nivel del proyecto y estructura de ficheros**

> Representa la estructura del proyecto y explica brevemente el propósito de las carpetas principales, así como si obedece a algún patrón o arquitectura específica.

Es un monorepo, para que un cambio y su spec entren en el mismo commit. En la Entrega 2 existen `replica/`, `simulator/`, `android/`, `openspec/`, `.claude/` y `.github/`; `docs/design/` y Toxiproxy llegan con los tickets que los usan.

```text
tabbie-waiter/
├── replica/      La réplica propia: el código NestJS con sus migraciones, datos sintéticos en SQL, cuentas de prueba, Toxiproxy, perfiles de entorno y pruebas
├── android/      La app del mozo, organizada por funcionalidad y por capas
├── simulator/    El simulador de comensales
├── docs/         PRD, contexto, backlog, ADRs, arquitectura, API (OpenAPI) y diseño
├── openspec/     Las specs y los changes de cada ticket (SDD)
├── .claude/      El harness: hooks (entre ellos el que bloquea credenciales y cuentas), skills y subagentes
├── .github/      La CI con GitHub Actions: replica.yml y app.yml
├── compose.yaml  MySQL, Redis, Toxiproxy y la carga de los datos iniciales del entorno local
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
            toxi["Toxiproxy<br/>proxy TCP, controlado por su API"]
            replicaL["Réplica del backend<br/>Dockerfile de replica/, Node 20"]
            mysqlL[("MySQL 8")]
            redisL[("Redis 7")]
        end
        simL["Simulador de comensales<br/>CLI, Node 20"]
        seed["Datos iniciales sintéticos<br/>y script de cuentas de Firebase"]
    end

    subgraph dispositivos["Dispositivos del mozo"]
        appL["Waiter App, variante local<br/>emulador o tablet"]
        appD["Waiter App, variante de demo<br/>emulador o tablet"]
    end

    subgraph railway["Railway: entorno de demo"]
        replicaD["Réplica del backend<br/>una sola instancia, HTTPS"]
        mysqlD[("MySQL administrado")]
        redisD[("Redis administrado")]
    end

    firebase["Firebase Authentication<br/>proyecto de Firebase de Tabbie"]
    releases["GitHub Releases<br/>APK de la variante de demo"]

    appL -->|"HTTP y SSE"| toxi
    toxi -->|"Reenvía el tráfico TCP"| replicaL
    replicaL --> mysqlL
    replicaL --> redisL
    simL -.->|"Endpoints del comensal, sin proxy"| replicaL
    seed -.->|"Carga después de crear el esquema"| mysqlL

    appD -->|"HTTPS y SSE"| replicaD
    replicaD --> mysqlD
    replicaD --> redisD
    simL -.->|"Endpoints del comensal, por HTTPS"| replicaD
    seed -.->|"Carga después de crear el esquema"| mysqlD

    appL -->|"Inicio de sesión, sin proxy"| firebase
    appD -->|"Inicio de sesión"| firebase
    replicaL -->|"Verifica el ID token"| firebase
    replicaD -->|"Verifica el ID token"| firebase
    seed -.->|"Crea las cuentas de prueba"| firebase
    releases -.->|"Se instala el APK"| appD

    classDef prueba fill:#438dd5,stroke:#2e6295,color:#ffffff
    classDef externo fill:#6b6b6b,stroke:#4d4d4d,color:#ffffff
    class toxi,replicaL,mysqlL,redisL,simL,seed,appL,appD,replicaD,mysqlD,redisD prueba
    class firebase,releases externo
```

- **Local:** Docker Compose con la réplica, que corre sus migraciones al arrancar, MySQL 8, Redis 7 y un servicio que carga una vez el SQL de los datos iniciales; la app, en un emulador o una tablet, y el simulador llegan directo a la réplica. Toxiproxy se suma con la ampliación, entre la app y la réplica, para los cortes de punta a punta.
- **CI:** GitHub Actions desde el primer PR de código, con ktlint, los tests de la app, los tests de la réplica, el control de que el OpenAPI generado no difiere del commiteado y gitleaks, sin credenciales de Firebase: las pruebas que las necesitan corren en local.
- **Demo:** la réplica en Railway, con MySQL y Redis administrados y HTTPS, sin Toxiproxy; el APK de la variante de demo se publica en GitHub Releases.

**Estado en la Entrega 2:** funcionan el entorno local (sin Toxiproxy) y la CI, con dos workflows: `replica.yml` (gitleaks sobre todo el historial, el control del OpenAPI, la carga de datos desde cero, la suite de la réplica y la del simulador) y `app.yml` (validación del wrapper de Gradle, `spotlessCheck`, los tests locales con Robolectric y la compilación de las pruebas en el dispositivo y de las tres variantes). La demo en Railway y el APK quedan para el final de la ampliación; mientras tanto, las URLs de las variantes `demo` y `tabbie` son hosts `.invalid` (DP-90).

**Una sola instancia:** el backend real y la réplica corren en una sola instancia, porque los eventos salen de la memoria del proceso y con dos un evento no llega a los mozos conectados a la otra. Cada despliegue corta todas las conexiones, y la app se recupera sola.

Cada entorno, el proceso de despliegue de la demo, los requisitos de prueba y las variables de entorno de la réplica están en [docs/architecture/infraestructura.md](docs/architecture/infraestructura.md).

### **2.5. Seguridad**

> Enumera y describe las prácticas de seguridad principales que se han implementado en el proyecto, añadiendo ejemplos si procede

- **App:**
  - solo entra el rol `waiter`;
  - usa un único restaurante, el del inicio de sesión, en todas las llamadas;
  - en la tablet solo quedan la sesión, cifrada con una clave del Android Keystore, y las marcas de "Atendido";
  - ninguna acción que cambia datos se repite sola;
  - no muestra ni registra datos sensibles: emails de comensales, credenciales del restaurante ni el JWT;
  - solo HTTPS, salvo en la variante de réplica local;
  - cada renovación de la sesión vuelve a pasar por Firebase y por el control del rol.
- **Réplica y repo:**
  - los secretos son variables de entorno y nunca entran al repo;
  - los datos iniciales son sintéticos;
  - las cuentas de prueba usan un dominio reservado para ejemplos, y sus credenciales no se publican: se entregan con el formulario de entrega (ADR 0009);
  - un hook de pre-commit bloquea credenciales y cuentas, y la CI corre gitleaks en cada PR.

**Riesgos aceptados**, porque el backend no se modifica: los huecos O1 a O4, que la réplica reproduce a propósito y se comprueban contra ella; las carreras entre dos tablets; el JWT en la URL del stream de eventos, hasta que TK-05 compruebe que el stream lo recibe en el encabezado (ADR 0008), y las cuentas de prueba en el proyecto de Firebase de Tabbie, que es de desarrollo (ADR 0009).

Cada práctica con su porqué, cada riesgo con lo que hace la app para acotarlo, y el criterio que prueba cada uno están en [docs/architecture/seguridad.md](docs/architecture/seguridad.md).

### **2.6. Tests**

> Describe brevemente algunos de los tests realizados

La estrategia está en la [Definition of Done](docs/backlog/definition-of-done.md): cada criterio heredado es un scenario del change de OpenSpec del ticket, y su test se escribe **primero** y se lo ve fallar antes de escribir el código. Los tests quedan congelados con una huella (`sha256sum`) que se comprueba al final: el código no puede cambiar los tests para pasar. Si un test nace en verde, su rojo se comprueba por mutación.

| Suite | Dónde | Cómo prueba | Ejemplos |
|---|---|---|---|
| Contrato de la réplica | `replica/tests/contrato/` | Jest y Supertest **por HTTP**, desde fuera del código, contra la réplica levantada con Docker Compose y MySQL y Redis reales (DP-14). Valida las respuestas contra `docs/api/openapi.yaml` | T01 sin Firebase responde 503; los guards aceptan el JWT por encabezado o por `?token=` y responden 401 sin él; T05 devuelve la forma de DP-60 y reproduce O4 a propósito; el stream responde 403 a un usuario sin restaurante; un invitado de `/auth/guest` se une a una mesa libre y la mesa aparece en T05 |
| Seguridad | `replica/tests/seguridad/` | Sobre el repo y la base cargada | SEG-c10: los únicos archivos de variables versionados son ejemplos sin valores; SEG-c11: los datos iniciales son sintéticos y las cuentas usan `@example.com` |
| Datos iniciales | `replica/tests/datos/` | Contra MySQL real, sobre una base recién cargada | Los datos respetan el modelo de datos (enums, FK, uuid, umbrales); recargar desde cero deja la misma foto; un `up` sobre la base cargada no duplica; la carga falla en alto sin migraciones |
| Cuentas de prueba | `replica/tests/cuentas/` | Solo en local, contra el proyecto de Firebase de desarrollo (DP-43) | El script crea solo las cuentas que faltan y una segunda corrida no cambia nada; el ID token de una cuenta de prueba se canjea en T01 |
| Simulador | `simulator/test/` | Corre los escenarios contra la réplica y escucha `/sse/waiters` | ESC-2 hace llegar `order-confirmed-notification` y ESC-5 `in-person-payment-request` al stream de mozos; argumentos inválidos salen con un error explícito |
| App, locales | `android/app/src/test/` | JUnit, MockK y Robolectric, sin emulador (en la CI) | El cliente HTTP no reintenta; las consultas tienen un tope total de 4 s (DP-100); un error no previsto termina en el estado de error (DP-99); el registro de diagnóstico no anota datos sensibles (PA-6) |
| App, en el dispositivo | `android/app/src/androidTest/` | En el emulador, contra la réplica de `local.env` y Firebase | WS-c1 (en parte): el primer mozo del restaurante 1 inicia sesión y ve en la lista las mesas que ocupó ESC-1; SEG-c7: la variante de demo con una URL `http://` no llega a la réplica |
| E2E del flujo principal | `android/app/src/androidTest/…/e2e/` | Compose UI test en el emulador, contra la réplica de `local.env` y Firebase. Un solo test, que actúa y comprueba solo por la pantalla | `FlujoPrincipalE2ETest`: del inicio de sesión a ver en "Ingresadas" los pedidos mandados a cocina |

**El E2E del flujo principal** se escribió antes que las pantallas que prueba: es la especificación ejecutable de lo que falta, y queda en rojo hasta TK-12 (DP-107). Con la mesa 4 con tres pedidos confirmados y la mesa 5 con uno:

1. el primer mozo del restaurante 1 inicia sesión;
2. ve "Órdenes", con las mesas 4 y 5 en "Pendientes" (hasta acá, con TK-09 y TK-11);
3. aprieta "Mandar a cocina" en la mesa 4: la 4 deja de verse en "Pendientes" y la 5 sigue;
4. en "Ingresadas" ve los tres pedidos de la mesa 4 y ninguno de la 5 (completo, con TK-12).

Un solo comando lo corre desde cero. Recrea la base de la réplica (`down -v`), carga los pedidos con el simulador, borra los datos de la app y guarda una captura del final:

```bash
bash android/scripts/e2e.sh
```

Si falla, el mensaje dice en qué paso. No corre en la CI, que solo lo compila, porque necesita Firebase y el emulador.

Las pruebas que necesitan Firebase corren solo en local, y su evidencia queda en el PR (DP-43); el resto corre en la CI en cada PR. Antes del merge, el subagente `adversarial-reviewer` revisa el PR contra los criterios del ticket, y sus hallazgos se resuelven en el mismo PR (por ejemplo, DP-83 a DP-87 en TK-03 y DP-97 a DP-102 en TK-04). Los criterios del [walking skeleton](docs/architecture/walking-skeleton.md) dicen cómo se provoca y se mide cada uno.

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

El contrato completo está en [docs/api/openapi.yaml](docs/api/openapi.yaml). Se genera desde el código de la réplica con `@nestjs/swagger` y no se edita a mano; la CI falla si difiere del que genera el código (DP-52). Las rutas, los cuerpos y los eventos son los del backend actual (el [inventario del contexto](docs/context/panel-mozos-actual.md#31-endpoints-y-eventos-usados)); lo que el contexto no fijaba lo deciden DP-55 a DP-64. Los campos sensibles llevan `x-sensitive: true`.

Estos son los tres endpoints de la base (TK-01), copiados del documento generado. Los esquemas de las entidades (`Table`, `TableSession`, `User`, `Order` y el árbol de ítems) están en el documento completo.

```yaml
openapi: 3.0.0
paths:
  /auth/login:
    post:
      summary: Canjea un ID token de Firebase por un JWT propio (T01)
      description: Público. Con USE_FIREBASE desactivada responde 503 y no emite ningún JWT. Un body sin firebaseIdToken, un token inválido o vencido, o un token sin email responden 401.
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/LoginDto'
      responses:
        '201':
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/RespuestaDeLogin'
        '401':
          description: ID token ausente, inválido, vencido o sin email.
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/ErrorHttp'
        '503':
          description: Firebase desactivado (USE_FIREBASE).
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/ErrorHttp'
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
  /sse/waiters:
    get:
      summary: Stream de eventos para los mozos del restaurante (T16, T17)
      description: 'Server-Sent Events del restaurante del usuario, sin heartbeat ni replay. Con un JWT vencido responde 401 antes de abrir el stream. Eventos: order-confirmed-notification, in-person-payment-request e in-person-payment-request-deleted; los emiten los endpoints de TK-03 y TK-13.'
      security:
        - bearer: []
      responses:
        '200':
          description: Stream abierto.
          content:
            text/event-stream:
              schema:
                type: string
        '401':
          description: Sin JWT, vencido, con otra firma o con un userId inexistente.
        '403':
          description: El usuario no tiene restaurante (DP-64).
components:
  schemas:
    LoginDto:
      type: object
      required: [firebaseIdToken]
      properties:
        firebaseIdToken:
          type: string
          x-sensitive: true
    RespuestaDeLogin:
      type: object
      required: [access_token, user]
      properties:
        access_token:
          type: string
          description: JWT propio, HS256, con los claims userId, role, iat y exp.
          x-sensitive: true
        user:
          type: object
          required: [id, email, name, role, restaurantId]
          properties:
            id: { type: integer }
            email: { type: string, x-sensitive: true }
            name: { type: string, nullable: true }
            role: { type: string, enum: [user, admin, waiter, backoffice] }
            restaurantId:
              type: string
              description: El uuid del restaurante, o "-1" si el usuario no tiene.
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

Cada ticket se trabaja en su rama `mc/tk-NN-<slug>` y entra en `feature/entrega-2-mc` por un PR con `Closes #n`. Todos siguen el mismo ciclo: change de OpenSpec aprobado por el humano, tests primero en rojo, implementación hasta el verde, CI en verde, revisión adversarial y merge del humano. En la Entrega 2 se mergearon [#19](https://github.com/MauroUX/tabbie-waiter/pull/19) (TK-01), [#20](https://github.com/MauroUX/tabbie-waiter/pull/20) y [#21](https://github.com/MauroUX/tabbie-waiter/pull/21) (TK-02), [#22](https://github.com/MauroUX/tabbie-waiter/pull/22) (TK-03) y [#23](https://github.com/MauroUX/tabbie-waiter/pull/23) (TK-04).

**Pull Request 1**

[#19 · TK-01 · Réplica base: proyecto, migraciones, inicio de sesión, mesas activas y stream](https://github.com/MauroUX/tabbie-waiter/pull/19)

- **Qué trae:** el proyecto NestJS de `replica/` sobre Node 20 en contenedor; la migración inicial con las 13 tablas y su `down`, con `synchronize` desactivado; T01 (`POST /auth/login`) con Firebase Admin, que responde 503 sin Firebase; los guards; T05 (`GET /restaurants/:id/tables/active`), que reproduce O4 a propósito; el stream `GET /sse/waiters`; `docs/api/openapi.yaml` generado con `@nestjs/swagger`, con las marcas `x-sensitive`, y la CI con gitleaks, el control del OpenAPI y la suite.
- **Cómo se probó:** cada scenario se vio fallar dos veces antes del código (sin réplica, y con la réplica sin el endpoint), y la huella de los tests siguió intacta al final.
- **Decisiones:** DP-55 a DP-64, los huecos del contrato que el contexto no fijaba, aprobados por el humano en el change.

**Pull Request 2**

[#22 · TK-03 · Simulador: ocupar mesas, confirmar pedidos y pedir cobros](https://github.com/MauroUX/tabbie-waiter/pull/22)

- **Qué trae:** siete endpoints de la réplica (los del comensal, T06 y T07), con los eventos T16 y T17 por `/sse/waiters`, y el simulador de comensales en `simulator/`, con ESC-1, ESC-2 y ESC-5 y su registro del turno fuera del repo. T07 reproduce O2 a propósito, y el PR lo dice para que no se lea como un fallo.
- **Cómo se probó:** el riesgo técnico del walking skeleton primero (un invitado se une a una mesa libre y la mesa aparece en T05); 21 tests nuevos de contrato vistos en rojo con TK-01 y TK-02 en verde, y la suite del simulador sobre la misma base.
- **Decisiones:** DP-72 a DP-82 en el change, y DP-83 a DP-87, de la revisión adversarial.

**Pull Request 3**

[#23 · TK-04 · App: proyecto, variantes, inicio de sesión mínimo y registro de diagnóstico](https://github.com/MauroUX/tabbie-waiter/pull/23)

- **Qué trae:** el proyecto Android con Compose, Hilt, Retrofit, OkHttp y Firebase Authentication; tres variantes (`local`, `demo` y `tabbie`) que cambian solo la URL base, y solo `local` permite HTTP sin cifrar; `google-services.json` fuera del repo; la sesión mínima (Firebase y el canje en T01); un único cliente HTTP sin reintentos; el Salón mínimo con T05; el registro de diagnóstico en Logcat, y la CI de la app.
- **Cómo se probó:** tests locales con Robolectric en la CI, y en el emulador, contra la réplica y Firebase, WS-c1 (el primer mozo inicia sesión y ve las mesas que ocupó ESC-1) y SEG-c7.
- **Decisiones:** DP-88 a DP-96 en el change y el plan, y DP-97 a DP-102, de la revisión adversarial.

