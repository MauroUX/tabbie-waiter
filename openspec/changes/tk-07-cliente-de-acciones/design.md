## Context

- `ClienteHttp.crear` es el único cliente (DP-27).
  - Tiene `retryOnConnectionFailure(false)`, sin caché, y `callTimeout` de 10 s.
  - Las llamadas con `@Consulta` bajan a 4 s.
  - `paraEventos` deriva de él el cliente del stream.
- **Las consultas** pasan por `consultaConTope(contexto, bloque)`, con tope de coroutine. Con el contexto inyectado, los tests las corren en tiempo virtual (`TopeDeConsultaTest`).
- **Salón y Cobros** se usan desde un solo hilo, el principal. `Sincronizacion` corre en `Dispatchers.Main.immediate`, y los ViewModel de TK-12 usarán `viewModelScope`, también en el principal.
- **El Monitor de conexión** recibe noticias solo de `RepositorioDeSalon.consultarMesas`: `huboRespuesta` o `sinRespuesta` (DP-116).
- **La sonda previa** (`docs/evidencias/tk-07/repeticiones-de-okhttp.md`) mostró que OkHttp vuelve a mandar un `POST` después de un 307, 308 o 503 con `Retry-After: 0`, aun con `retryOnConnectionFailure(false)`. Con un 301, 302 o 303, lo convierte en `GET`.
- **Fuera de este change:** `salon/` (lo cambia TK-09), `comun/red/ModelosDeRed.kt`, `MainActivity` y las pantallas.

## Goals / Non-Goals

**Goals:**

- Que la regla de no repetir viva solo en `comun/red/` y cubra cualquier segundo envío de OkHttp, no solo los que se conocen hoy.
- Un contrato de acción que TK-12, TK-15 y TK-16 usen sin repetir nada:
  - el resultado de cada petición;
  - lo que encontró la actualización;
  - el aviso de "Actualizando…" (guía, sección 4.1).
- Que WS-c11 se pruebe contando las peticiones en MockWebServer.

**Non-Goals:**

- La revisión previa y el bloqueo de cada acción: son de cada historia.
- El 401 (SEG-c9): un 401 es una respuesta rechazada más.
- Cambiar el comportamiento de las consultas.

## Decisions

### D1 · Un solo envío a la red por petición de acción (DP-150)

Dos interceptores de `ClienteHttp.crear` hacen de guardia, solo para las peticiones que no son `GET` ni `HEAD`:

- **El de aplicación** corre una vez por llamada, antes de `RetryAndFollowUpInterceptor`. Le pone a la petición una marca propia, que cuenta los envíos.
- **El de red** corre en cada intento.
  - En el primero, anota el código de la respuesta.
  - En el segundo no deja salir nada: lanza `SegundoEnvioBloqueado(codigo)`, una `IOException` con el código de la primera respuesta.

Con `retryOnConnectionFailure(false)`, OkHttp no se recupera de esa excepción y la llamada termina. OkHttp copia las marcas en las peticiones de seguimiento, también cuando convierte un `POST` en `GET` con un 301, 302 o 303, así que la guardia ve todos los intentos.

- **Por qué así:** cubre cualquier causa de un segundo envío (redirecciones, 503 con `Retry-After: 0`, 421 y las que sume una versión futura de OkHttp) sin enumerarlas, y no toca las consultas.
- **Alternativas descartadas:**
  - `followRedirects(false)` en el cliente base: cambia las consultas y no cubre el 503.
  - Un cliente aparte para las acciones, derivado del base: tampoco cubre el 503, y una acción declarada por error en `ApiTabbie` quedaría sin protección.
  - Borrar `Location` o `Retry-After` de la respuesta: depende de saber qué encabezado mira OkHttp en cada caso.

### D2 · Lo que devuelve una acción (DP-151)

```kotlin
// comun/red/ClienteDeAcciones.kt
sealed interface ResultadoDeAccion<out T> {
    data class Hecha<T>(val valor: T) : ResultadoDeAccion<T>
    data class Rechazada(val codigo: Int) : ResultadoDeAccion<Nothing>
    data object SinRespuesta : ResultadoDeAccion<Nothing>
    data class Fallida(val motivo: String) : ResultadoDeAccion<Nothing>
}
data class Actualizacion(val mesas: ResultadoMesas, val solicitudes: ResultadoDeSolicitudes)
data class AccionTerminada<out R>(val envio: R, val actualizacion: Actualizacion)
```

Cada excepción da un resultado:

| Excepción | Resultado |
|---|---|
| `HttpException` | `Rechazada(code)` |
| `SegundoEnvioBloqueado` | `Rechazada(codigo de la primera respuesta)` |
| Tope de 10 s vencido o `InterruptedIOException` (`callTimeout` y `SocketTimeoutException`) | `SinRespuesta` |
| `ConnectException` y `UnknownHostException` | `Fallida("sin-conexion")` |
| `UnknownServiceException` | `Fallida("http-sin-cifrar-bloqueado")` |
| Cualquier otra `IOException` | `Fallida("conexion-cortada")` |
| `SerializationException` | `Fallida("respuesta-invalida")`: el servidor la hizo y la app no pudo leer qué devolvió |
| Cualquier otra excepción | `Fallida("error-inesperado")` |
| Cancelación desde afuera | Se vuelve a lanzar, sin actualizar |

- `SinRespuesta` y `Fallida` significan lo mismo para el mozo: la app no sabe si se registró, y decide después de ver el estado actualizado (0007).
- Una acción de Retrofit se declara devolviendo `T`, no `Response<T>`: así un código que no es 2xx llega como `HttpException`.

### D3 · Las peticiones de una acción y la actualización final (DP-151, DP-32)

```kotlin
class ClienteDeAcciones(actualizador: Actualizador, registro: RegistroDiagnostico, contextoDelTope: CoroutineContext = Dispatchers.IO) {
    suspend fun <R> ejecutar(
        nombre: String,
        alActualizar: (R) -> Unit = {},
        envios: suspend Envios.() -> R
    ): AccionTerminada<R>
}
interface Envios { suspend fun <T> enviar(peticion: suspend () -> T): ResultadoDeAccion<T> }
fun interface Actualizador { suspend fun actualizar(): Actualizacion }
```

- **`enviar`:** una petición, una vez, con su tope de 10 s en `contextoDelTope`, anotada.
- **`ejecutar`:**
  1. corre el bloque, que puede tener varios `enviar` en serie;
  2. llama a `alActualizar` con lo que devolvió el bloque, para que la pantalla pase a "Actualizando…";
  3. actualiza una vez;
  4. devuelve `AccionTerminada`.
- **Si el bloque lanza** algo que no es una cancelación: actualiza igual y vuelve a lanzar.
- **Si es una cancelación** (de quien llama, también un tope suyo): anota `resultado=cancelada`, si la petición estaba en curso, y `accion cancelada`; no actualiza y vuelve a lanzar (D9).

Así la regla "actualizar antes de terminar" no depende de cada historia, y DP-32 (varias peticiones, una actualización al final) entra sin otro método.

- **Alternativa descartada:** `ejecutar` de una sola petición, con la actualización después de cada una. TK-12 actualizaría N veces.

### D4 · El tope y su tiempo virtual (DP-152)

- **La petición:** `withContext(contextoDelTope) { withTimeout(10 s) { peticion() } }`, como `consultaConTope`.
  - En la app, `contextoDelTope` es `Dispatchers.IO`, y el tope corre en tiempo real junto al `callTimeout` de OkHttp, también de 10 s. El que venza primero da `SinRespuesta`.
  - En los tests de la lógica, el contexto vacío lo pasa al tiempo virtual.
- **La actualización:** T05 y T06 a la vez, cada una con su tope de 4 s. Sin respuesta, la actualización dura 4 s, no 8.
- **Total:** una acción de una petición termina en 14 s como mucho (10 + 4).
  - La revisión previa de cada historia (otra T05, hasta 4 s) va antes del envío y no es de este change.
  - Con ella, del toque al resultado son 18 s como mucho.

### D5 · La actualización (DP-153)

- **`ActualizacionDeSalonYCobros`** (en `comun/red/ClienteDeAcciones.kt`) implementa `Actualizador`. Llama a la vez a:
  - `RepositorioDeSalon.consultarMesas(Origen.ACCION)`, sin cambiarla;
  - `RepositorioDeCobros.actualizarSolicitudes()`, nueva.
- **`actualizarSolicitudes(): ResultadoDeSolicitudes`** es lo mínimo de `cobros/`:
  - reusa la consulta de T06 de la periódica, con su tope, su lectura y su regla de versión de eventos;
  - el origen es `accion`;
  - devuelve `Solicitudes(lista)` con el estado que quedó, o `SinConexion`, `Fallida` o `SinSesion`;
  - si mientras tanto llegó un evento, devuelve el estado actual sin pisarlo.

  `ResultadoDeSolicitudes` va en `cobros/Cobros.kt`, junto a `SolicitudDeCobro`.
- **`Origen.ACCION("accion")`** se suma a `comun/diagnostico/Origen.kt`. Salón y Cobros anotan como siempre, solo si algo cambió.
- **Hilt:** `ModuloRed` provee `ClienteDeAcciones` con esa actualización.

### D6 · El Monitor (DP-116)

- `ClienteDeAcciones` no recibe al Monitor: una petición de acción sin respuesta no cuenta como corte.
- La T05 de la actualización pasa por `consultarMesas`, que sí le informa. Es un sondeo más, igual que el periódico.
- La T06 no le informa.

### D7 · El registro (PA-6)

Por cada acción, con `origen=accion`:

1. `accion enviada accion=<nombre>`, una por petición;
2. `resultado de la accion accion=<nombre> resultado=hecha|rechazada|sin-respuesta|fallida [codigo=n] [motivo=m]`, una por petición;
3. `actualizacion antes de terminar accion=<nombre> mesas=<ok|sin-conexion|fallida|sin-sesion> solicitudes=<ok|sin-conexion|fallida|sin-sesion>`;
4. `accion terminada accion=<nombre>`.

`nombre` lo da quien llama (por ejemplo, `T11` o `T08`). Ni el cuerpo, ni la URL, ni la excepción ni su mensaje.

### D8 · Cómo se prueba (DP-154)

- **T11, solo en la prueba:** `interface PruebaT11 { @POST("table-sessions/{id}/add-payment") suspend fun registrarCobro(@Path("id") id: Int, @Body cuerpo: JsonObject): JsonObject }`, creada con `ClienteHttp.crearRetrofit(url, cliente)`, el mismo cliente que `ApiTabbie`.
- **En la suite:**
  - **WS-c11:** una vez con cada forma, con MockWebServer real y la acción en tiempo virtual. Se cuentan las peticiones y se comprueba que la actualización va entre T11 y el fin.
  - **Los bordes:** con `Actualizador` y peticiones de prueba, en tiempo virtual.
  - **Los segundos envíos:** con MockWebServer.
  - **Las reglas del cliente:** se leen en las fuentes.
- **En tiempo real (`tiemporeal`, solo con `-PtiempoReal`):** las 10 repeticiones de cada forma, en paralelo, cada una con su MockWebServer, contra el cliente real: `contextoDelTope` = IO y el `callTimeout` de OkHttp. La tabla y los registros van a `build/evidencias/tk-07/` y se copian a `docs/evidencias/tk-07/`.

### D9 · Lo que cambió con la revisión adversarial del PR #30

- **R1 y R8 · La cancelación de afuera:** el tope propio se separa del de quien llama con `withTimeoutOrNull`, en `enviar` y en `consultaConTope`. Una cancelación de afuera ya no es "sin respuesta" ni le informa al Monitor: anota `resultado=cancelada` y `accion cancelada` y sale hacia quien llama, sin actualizar.
- **R2 · Un solo cliente:** `UnSoloClienteTest` lee las fuentes. Falla con un `OkHttpClient()` propio, con un `newBuilder()` sobre el cliente fuera de `ClienteHttp`, con `crearRetrofit` fuera de `ClienteHttp` y `ModuloRed`, o si alguien toca los interceptores.
- **R3 · Dos T06 cruzadas:** cada T06 toma un número al salir. Si ya se aplicó una que salió después, la respuesta se descarta, y la acción devuelve lo que quedó en el estado.
- **R4 · La sesión cambia durante la actualización:** `ActualizacionDeSalonYCobros` recibe la sesión y la vigila. Si cambia, corta las dos consultas antes de que apliquen y devuelve sin sesión en las dos (PA-2). No toca `salon/`.
- **R6 · El canje:** la guardia no marca T01, que no cambia datos. Queda como antes de TK-07.
- **R7 · `comun/` depende de `salon/` y `cobros/`** para la actualización. Se declara como excepción en `estructura.md`, como la que ya tenía Eventos: `PruebaT11` y los tests congelados usan los tipos de la actualización desde `comun/red`.

## Risks / Trade-offs

- **Una acción que lanza `SegundoEnvioBloqueado` termina rechazada, aunque el servidor haya pedido una redirección legítima.** → Ninguna ruta de acción del contexto redirige: una redirección de una acción es un error del servidor o del proxy, y la app no la sigue.
- **La T05 de la actualización y la periódica pueden cruzarse, y una respuesta más vieja aplicarse después de una más nueva.** → La próxima T05, en 1 s, la corrige. `consultarMesas` no cambia por TK-09. Para la T06, que tarda hasta 15 s, el cruce se resuelve con el número de cada consulta (D9).
- **El corte por cambio de sesión supone que la actualización corre en el hilo principal,** como Salón y Cobros. → Lo dice el KDoc de `ClienteDeAcciones`; las historias la llaman desde `viewModelScope`.
- **La guardia depende de que OkHttp copie las marcas en las peticiones de seguimiento.** → Un test por cada código de la sonda (301, 302, 303, 307, 308 y 503 con `Retry-After: 0`), que cuenta una sola petición en MockWebServer. Si una versión nueva de OkHttp deja de copiarlas, fallan.
- **WS-c11 en tiempo real tarda unos 11 s,** con las 20 repeticiones en paralelo. No entra en la CI (DP-122).

## Migration Plan

No hay datos ni migraciones. Si se revierte el change, se va el cliente de las acciones. Ninguna pantalla lo usa todavía.
