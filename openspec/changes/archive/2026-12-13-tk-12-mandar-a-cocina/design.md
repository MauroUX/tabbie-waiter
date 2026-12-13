## Context

- **Lo que ya está:**
  - TK-09 dejó "Órdenes" con sus pestañas, y `TarjetaDeOrdenes` con un `pie` vacío para este ticket.
  - TK-07 dejó `ClienteDeAcciones.ejecutar`:
    - cada petición termina hecha, rechazada, sin respuesta o fallida;
    - un aviso `alActualizar` avisa antes de actualizar;
    - mesas y solicitudes se actualizan una vez, al final (DP-151 a DP-153).
  - TK-08 dejó T08 en la réplica y ESC-7 en el simulador.
- **Lo que no está:**
  - las reglas que rodean a la acción: la revisión previa, el bloqueo y el aviso de resultado;
  - el lugar donde corre una acción.
- **Lo que pasa hoy con una acción en el ViewModel:** no hay biblioteca de navegación. `OrdenesConectada` toma su ViewModel con `hiltViewModel()`, del dueño más cercano, que es `MainActivity`.
  - **Pasar a "Pagos" no lo limpia:** la sección cambia dentro de la misma actividad.
  - **Sí lo limpia que se cierre la actividad,** con "Atrás" desde "Órdenes". El `viewModelScope` se cancela, la acción termina como `cancelada` y no se actualiza (DP-151).
  - **También lo limpiaría la navegación de TK-14,** si guarda un ViewModel por sección.
- **El diseño** está en O-12 a O-16 y en la guía, secciones 4.1, 4.10, 5.1, 6.3 y 7.2. La cabecera, los montos y la ayuda de las maquetas son de TK-10, que todavía no entró.

## Goals / Non-Goals

**Goals:**

- Las tres reglas comunes de 0007 escritas una sola vez, en `comun/acciones/`, usadas por "Mandar a cocina" y listas para TK-15 y TK-16.
- "Mandar a cocina" con DP-31 y DP-32, y los estados de la tarjeta de la guía.
- El aviso de resultado como componente.
- HU-04.h2 en el dispositivo con un rechazo real de la réplica.

**Non-Goals:**

- Cambiar `ClienteDeAcciones`, `replica/`, `simulator/`, `sesion/`, `cobros/`, `MainActivity` o el E2E congelado.
- Cancelar pedidos (HU-12) y el aviso de pedido confirmado (HU-03).

## Decisions

### D1 · Las reglas comunes viven en `comun/acciones/` (DP-165)

`estructura.md` decía que cada acción aplica la revisión previa y el bloqueo en su funcionalidad. Así se escribirían tres veces: en `salon/` (TK-12) y en `cobros/` (TK-15 y TK-16). Quedan en `comun/acciones/`, y cada acción sigue en su funcionalidad: `MandarACocina` en `salon/`, y confirmar, eliminar y cerrar en `cobros/`.

```kotlin
package com.tabbie.waiter.comun.acciones

/** Qué acción y sobre qué: el bloqueo y el aviso en la tarjeta van por clave. */
data class ClaveDeAccion(val accion: String, val objetivo: String)

/** Ausente del mapa = disponible. */
sealed interface EstadoDeAccion {
    data object EnCurso : EstadoDeAccion      // el rótulo en gerundio ("Mandando…")
    data object Actualizando : EstadoDeAccion // "Actualizando…" (guía, 4.1)
}

/** Un texto de la interfaz, que la pantalla resuelve. */
sealed interface Texto {
    data class Simple(@StringRes val id: Int, val argumentos: List<Any> = emptyList()) : Texto
    data class Plural(@PluralsRes val id: Int, val cantidad: Int, val argumentos: List<Any> = emptyList()) : Texto
}

sealed interface Aviso {
    data class EnTarjeta(val tipo: TipoDeAviso, val texto: Texto) : Aviso
    data class AlPie(val texto: Texto) : Aviso
}

sealed interface Revision<out P> {
    data class Actuar<P>(val datos: P) : Revision<P>
    data class NoActuar(val aviso: Aviso?) : Revision<Nothing>
}

sealed interface TrasLosEnvios {
    data object SigueEnCurso : TrasLosEnvios
    data class Actualizando(val aviso: Aviso.EnTarjeta?) : TrasLosEnvios
}

interface Accion<P, R> {
    val clave: ClaveDeAccion
    suspend fun revisar(): Revision<P>                    // la revisión previa (0007)
    suspend fun enviar(envios: Envios, datos: P): R       // las peticiones, cada una con envios.enviar
    fun trasLosEnvios(envio: R): TrasLosEnvios            // lo llama alActualizar de ClienteDeAcciones
    fun desenlace(datos: P, terminada: AccionTerminada<R>): Aviso?
}

@Singleton
class ReglasDeAcciones(
    cliente: ClienteDeAcciones,
    alcance: CoroutineScope,                 // D2
    sesiones: StateFlow<SesionActiva?>,
    registro: RegistroDiagnostico,
    puntoDeEspera: PuntoDeEsperaDePrueba?    // D8; null fuera de la variante de depuración
) {
    val estados: StateFlow<Map<ClaveDeAccion, EstadoDeAccion>>
    val avisosEnTarjeta: StateFlow<Map<ClaveDeAccion, Aviso.EnTarjeta>>
    val avisoAlPie: StateFlow<Aviso.AlPie?>
    /** false, sin hacer nada, si la clave ya está en curso (HU-04.h5). */
    fun lanzar(accion: Accion<*, *>): Boolean
}
```

**Lo que hace `lanzar`, en orden:**

1. **El bloqueo.** Si la clave ya está en el mapa, devuelve `false` y no hace nada. Si no, la pone en `EnCurso` y quita el aviso en la tarjeta de esa clave en el mismo paso, antes de suspender: un segundo toque que llega antes de dibujar ya la encuentra tomada.
2. **La revisión previa.** Con `NoActuar`, deja su aviso, libera la clave y no manda nada.
3. **El punto de espera** (D8), solo si está armado.
4. **Los envíos.** `ClienteDeAcciones.ejecutar(clave.accion, alActualizar = { trasLosEnvios(it) }) { enviar(this, datos) }`. Con `Actualizando`, la clave pasa a ese estado, con su aviso si trae uno.
5. **El desenlace.** Deja el aviso que devuelve `desenlace`, con lo que encontró la actualización, y recién ahí libera la clave. Así el botón no vuelve antes de actualizar (RNF-6).

**Una excepción inesperada de la acción:** `ClienteDeAcciones` ya actualizó antes de relanzarla. La regla la anota con `accion con error inesperado` y libera la clave. Una cancelación sigue su camino (DP-151).

`ReglasDeAcciones` es el componente Acciones de `componentes.md`: un repositorio con el estado compartido entre pantallas. `ClienteDeAcciones` no cambia.

### D2 · Una acción corre en un alcance de la app (DP-166)

**Dónde corre:**

- `ModuloAcciones` da un `CoroutineScope` de la app: `SupervisorJob() + Dispatchers.Main.immediate`.
- Va en el hilo principal porque Salón, Cobros y `ClienteDeAcciones` se usan desde un solo hilo.
- La acción ya no depende de qué pantalla, sección o ViewModel la lanzó: sigue y actualiza aunque se limpie el ViewModel o se cierre la actividad.

**Al cambiar la sesión:**

- `ReglasDeAcciones` observa la sesión y, si cambia, cancela las acciones en curso y vacía estados y avisos (PA-2).
- La cancelación sale como en DP-151: `accion cancelada`, sin actualizar.

**Alternativa descartada:** dejarla en el `viewModelScope` de "Órdenes". Hoy no se corta al pasar a "Pagos" (Context), pero sí al cerrarse la actividad, y se cortaría si TK-14 guarda un ViewModel por sección. Un test lo deja fijo: la acción sigue y actualiza después de `ViewModelStore.clear()`.

### D3 · El bloqueo, por clave (DP-167)

- **La clave de "Mandar a cocina"** es `ClaveDeAccion("mandar-a-cocina", "<número de mesa>")`.
- **Qué se bloquea:** el botón de esa mesa queda en curso desde el toque, revisión previa incluida, hasta que termina la actualización posterior. Las otras mesas siguen disponibles, cada una con su acción y su actualización.
- **El aviso en la tarjeta** se quita al lanzar otra acción con la misma clave (guía, 4.10: "queda hasta la próxima acción sobre esa tarjeta").
- **Las demás acciones:**
  - TK-15 usa como objetivo el id de la solicitud;
  - TK-16 usa el número de mesa con su propia acción, `"cerrar-mesa"`.

### D4 · La revisión previa y qué pedidos manda (DP-168, completa DP-31)

**Lo que la tarjeta manda al tocar:** la `MesaActiva` que dibujó. "Lo que el mozo veía" (V) son los ids de sus pedidos `CONFIRMADO`.

**La revisión previa:** `RepositorioDeSalon.consultarMesas(Origen.ACCION)`, una T05 que también pone al día la pantalla.

| La revisión encuentra | Qué hace |
|---|---|
| T05 sin respuesta o fallida | No manda nada. Aviso de error en la tarjeta: "No se pudo confirmar el envío. Revisa la mesa antes de volver a intentar." La revisión ya fue la actualización, así que el botón vuelve enseguida. |
| Sin sesión | No manda nada y no avisa: la sesión cambió (D2). |
| La mesa ya no está, por número y `sesionDeMesaId`, o ninguno de V sigue `confirmed` | No manda nada. Aviso al pie: "La mesa %d ya no tiene pedidos para mandar a cocina." (DS-20) |
| Si no | Manda S = V ∩ `confirmed` en la revisión, por id ascendente |

**Cada pedido de S:**

- un `envios.enviar { api.mandarACocina(id) }`, en serie, que sigue aunque uno falle (DP-32);
- antes y después, el registro anota `envio a cocina` (`mesa`, `pedido`) y `resultado del envio a cocina` (`pedido`, `resultado` y `codigo` si fue rechazado), con el origen `accion`;
- la revisión anota `revision previa` (`accion`, `mesa`, `vistos=[…]`, `a-mandar=[…]`) o `accion sin actuar` (`accion`, `mesa`, `motivo`).

**T08 en `ApiTabbie`:** `@PUT("orders/{id}/send-to-kitchen") suspend fun mandarACocina(@Path("id") pedidoId: Int)`. No lleva `@Body`, así que Retrofit manda un cuerpo vacío, y devuelve `Unit`, así que la respuesta no se lee: sus campos no se declaran (O4).

### D5 · El resultado se dice con lo que encontró la actualización (DP-169)

- **Después de los envíos** (`trasLosEnvios`):
  - si ninguno salió `Hecha`, pasa a `Actualizando` con el aviso de error del envío fallido (O-14);
  - si alguno falló, pasa a `Actualizando` sin aviso;
  - si todos salieron bien, sigue `EnCurso` ("Mandando…").
- **Después de la actualización** (`desenlace`):
  - M es la mesa en la T05 de la actualización, por número y `sesionDeMesaId`;
  - F son los pedidos de S que en M no están `in_kitchen`. Si la actualización falló o M no está, F son los de S cuyo `PUT` no salió `Hecha`;
  - N son los pedidos `confirmed` de M que no estaban en V.

| La tarjeta, después de actualizar | F | N | Aviso |
|---|---|---|---|
| Sigue en "Pendientes" (M tiene algún `confirmed`, o la actualización falló) | = S | — | Error en la tarjeta: "No se pudo confirmar el envío. Revisa la mesa antes de volver a intentar." (HU-04.h1, O-14) |
| Sigue | ⊂ S, no vacío | — | Error en la tarjeta: "1 pedido no se mandó a cocina." / "%d pedidos no se mandaron a cocina." (HU-04.h2, O-15) |
| Sigue | vacío | no vacío | Información en la tarjeta: "Llegó un pedido nuevo durante el envío y quedó en Pendientes." (HU-04.h4, O-16) |
| Sigue | vacío | vacío | Ninguno |
| Salió de "Pendientes" | vacío | — | Al pie: "Pedidos de la mesa %d mandados a cocina." (HU-04.c1, O-12) |
| Salió | no vacío | — | Al pie: "1 pedido de la mesa %d no se mandó a cocina." / "%d pedidos de la mesa %d no se mandaron a cocina." (DP-170) |

**Por qué así:**

- **Un error tapa la información:** la tarjeta tiene un solo aviso.
- **El aviso dice lo que la app encontró al actualizar** (guía, 4.10), no lo que respondió cada `PUT`. Un `PUT` sin respuesta que sí llegó a la cocina no se cuenta como no mandado (0007: el mozo decide con el estado al día).

### D6 · Los textos que faltaban (DP-170)

**El aviso al pie de un envío a medias cuando la mesa sale de "Pendientes".** Pasa en el dispositivo con ESC-7: el pedido rechazado está cancelado y no queda ninguno `confirmed`. La guía tenía el aviso a medias solo en la tarjeta, y un aviso al pie nombra la mesa (DS-29). Se suman a la guía, sección 6.3:

- "1 pedido de la mesa %d no se mandó a cocina."
- "%d pedidos de la mesa %d no se mandaron a cocina."

**El trato:** los textos de TK-12 siguen la guía, de "tú" ("Revisa la mesa"). `strings.xml` tiene textos de voseo del inicio de sesión, que corrige TK-11. Todos los textos nuevos van en `res/values/strings_ordenes.xml`, así este cambio no toca `strings.xml`.

### D7 · El aviso de resultado como componente (DP-171)

En `comun/ui/componentes/AvisoDeResultado.kt`:

- `enum class TipoDeAviso { Error, Exito, Informacion }`.
- `AvisoEnTarjeta(tipo, texto, modifier)`: un bloque con radio 8 (`Formas.control`), relleno de 12 dp, un icono de 24 dp y el texto en `Tipografia.chico`, en `Colores.texto`.

  | Tipo | Fondo | Icono |
  |---|---|---|
  | Error | `Colores.errorFondo` | `ic_error`, en `Colores.textoError` |
  | Éxito | `Colores.exitoFondo` | `ic_check`, en `Colores.textoExito` |
  | Información | `Colores.superficieAgrupada` | `ic_info` (nuevo, `info` de Material Symbols), en `Colores.texto` |

- `AvisoAlPie(texto, modifier)`: una franja de `Colores.superficieInversa` de lado a lado, de 48 dp de alto como mínimo, con relleno de 12 × 16 dp y el texto en blanco (`Colores.textoSobreColor`) en `Tipografia.cuerpo`, sin botones.

**Los tiempos los maneja `ReglasDeAcciones`, con el tiempo virtual en las pruebas:**

- el aviso al pie dura 6 s, y uno nuevo reemplaza al anterior y vuelve a contar;
- uno de éxito en la tarjeta se quita a los 4 s;
- uno de error o de información queda hasta la próxima acción con su clave.

**Dónde va cada uno en "Órdenes":**

- **en la tarjeta,** arriba del botón;
- **al pie,** debajo de la grilla: la grilla se achica por arriba y nada queda tapado (DS-29). Va en `PantallaOrdenes` y no en la navegación, porque cada pantalla dibuja sus avisos.

Ningún color es nuevo: todos los roles están en `Colores` y en `tokens.css`.

### D8 · El punto de espera, solo en la variante de depuración (DP-172)

**Por qué hace falta:** si ESC-7 cancela antes del toque, la revisión previa no manda el pedido, y el rechazo nunca se prueba. La cancelación tiene que caer entre la revisión previa y el `PUT` de ese pedido.

**Cómo es:**

- `main` declara `interface PuntoDeEsperaDePrueba { suspend fun trasLaRevision(clave: ClaveDeAccion) }` y `@BindsOptionalOf` en `ModuloAcciones`.
- `src/debug/` lo implementa con `EsperaArmable`:
  - lo liga en un módulo de Hilt;
  - lo expone con un `@EntryPoint`, como DP-143;
  - expone `armar()`, `llego(): Boolean` y `soltar()`.
- Sin armar, no hace nada. Armado:
  - la primera acción que pasa queda frenada después de su revisión previa;
  - se suelta con `soltar()` o a los 30 s, el tope para que una prueba rota no la deje colgada;
  - después se desarma solo;
  - anota `punto de espera` (`accion`, `objetivo`) en el registro.

**Fuera de la variante de depuración** no hay implementación: el `Optional` llega vacío y la regla pasa de largo. La prueba corre en el mismo proceso que la app, así que la arma por el `@EntryPoint`, sin archivos que la app tenga que leer. Con la máquina se habla con archivos, como DP-149.

### D9 · Las pruebas de "Mandar a cocina" en el dispositivo (DP-173)

**`MandarACocinaDispositivoTest`, en `androidTest/…/ordenes/`, con un método por paso:**

- **`h2`:**
  1. arma el punto de espera y toca;
  2. espera a que la acción llegue al punto, y crea `tabbie-cocina.h2.listo`;
  3. la máquina corre `esc-7 --invitado <guestId> --pedido <id>` y crea `.hecho`;
  4. la prueba suelta la acción y comprueba lo del scenario.
- **`h5`:** dos `performClick` seguidos.

**`android/scripts/cocina-en-dispositivo.sh` hace de máquina, como `ordenes-en-dispositivo.sh`:**

- recrea la base con `local.env` antes de cada método;
- prepara los pedidos con ESC-2, con el mismo comensal (`--invitado`), y saca el `guestId` y los ids del registro del simulador;
- borra los datos de la app;
- corre el método;
- copia a `docs/evidencias/tk-12/` la salida y el registro de diagnóstico (`TabbieDiag`), con el filtro de emails y JWT.

**Tres métodos más sacan las capturas de D10 que el emulador puede provocar:**

- **`o13`:** frenada en el punto de espera;
- **`o14`:** la máquina hace `docker pause` de la réplica con la acción frenada;
- **`o16`:** la máquina corre ESC-2 con un pedido nuevo con la acción frenada.

Las esperas tienen tope (30 s) y se miden con el reloj del dispositivo, como en DP-149.

### D10 · Las capturas (DP-174)

**Los `@Preview` nuevos:**

- **Del componente:** `AvisoEnTarjetaError`, `AvisoEnTarjetaExito`, `AvisoEnTarjetaInformacion` y `AvisoAlPieVisible`.
- **De la pantalla, en `MandarACocinaPreviews.kt`:**

  | `@Preview` | Imagen |
  |---|---|
  | `OrdenesEnvioTerminado` | O-12 |
  | `OrdenesEnvioTerminadoIngresadas` | O-12b |
  | `OrdenesEnvioEnCurso` | O-13 |
  | `OrdenesEnvioFallido` | O-14 |
  | `OrdenesEnvioAMedias` | O-15 |
  | `OrdenesPedidoDuranteElEnvio` | O-16 |

  Cada uno a 960 × 600 dp y con su `Referencia` a 1280 × 800 dp (DP-148), con el salón de ejemplo y solo lo que la tarjeta tiene hoy (sin lo de TK-10).

**Las referencias que cambian:** "Mandar a cocina" aparece en cada tarjeta de "Pendientes" con pedidos confirmados (O-04), así que cambian las de TK-09 que muestran esas tarjetas:

- `OrdenesPendientes` y `OrdenesPendientesReferencia`;
- `OrdenesSinConexion` y `OrdenesSinConexionReferencia`;
- `OrdenesMesaSinPedidos` y `OrdenesMesaSinPedidosReferencia`.

Se vuelven a grabar con el OK del humano, después de ver cada una al lado de su imagen.

**En el emulador,** a 1280×800 y a 1920×1200, en `docs/evidencias/tk-12/capturas/`, mientras una prueba espera algo en pantalla:

| Captura | Cuándo |
|---|---|
| O-12 y O-12b | En `h5`, después del envío |
| O-13 | En `o13` |
| O-14 | En `o14` |
| O-16 | En `o16` |
| El aviso al pie del envío a medias | En `h2` |

O-15 en la tarjeta queda solo en su `@Preview`: un pedido que la réplica rechaza y sigue `confirmed` no se provoca sin tocar la réplica (como O-01, O-02 y O-05 en DP-148).

### D11 · El contrato de "Mandar a cocina" en `salon/`

```kotlin
package com.tabbie.waiter.salon

data class EnvioDePedido(val pedidoId: Int, val resultado: ResultadoDeAccion<Unit>)

/** La acción para la mesa que el mozo veía al tocar (D4, D5). */
class MandarACocina @Inject constructor(
    api: ApiTabbie, salon: RepositorioDeSalon, registro: RegistroDiagnostico
) {
    fun para(mesa: MesaActiva): Accion<List<Int>, List<EnvioDePedido>>
    companion object { const val ACCION = "mandar-a-cocina" }
}

/** Separado de SalonViewModel, que no cambia: solo lee las reglas y lanza la acción. */
@HiltViewModel
class MandarACocinaViewModel @Inject constructor(
    reglas: ReglasDeAcciones, mandarACocina: MandarACocina
) : ViewModel() {
    val estados: StateFlow<Map<Int, EstadoDeAccion>>        // por número de mesa
    val avisos: StateFlow<Map<Int, Aviso.EnTarjeta>>        // por número de mesa
    val avisoAlPie: StateFlow<Aviso.AlPie?>
    fun mandar(mesa: MesaActiva)
}
```

**Lo que suma `PantallaOrdenes`:** parámetros con valor por defecto, así los tests y los `@Preview` de TK-09 siguen compilando sin cambios.

```kotlin
envios: Map<Int, EstadoDeAccion> = emptyMap(),
avisos: Map<Int, Aviso.EnTarjeta> = emptyMap(),
avisoAlPie: Aviso.AlPie? = null,
alMandarACocina: (MesaActiva) -> Unit = {}
```

**El pie de la tarjeta:**

- solo en "Pendientes" y si la mesa tiene algún pedido `CONFIRMADO`;
- de arriba abajo, el aviso de su mesa y `Boton("Mandar a cocina", enCurso = "Mandando…" | "Actualizando…")`, de lado a lado (`fillMaxWidth`).

**Los `testTag`:**

| `testTag` | Qué es |
|---|---|
| `mandar-a-cocina-<n>` | El botón |
| `aviso-mesa-<n>` | El aviso en la tarjeta |
| `aviso-al-pie` | El aviso al pie |

`mandar-a-cocina-<n>` y `aviso-mesa-<n>` van dentro de `mesa-<n>`. El E2E busca el botón por su texto, dentro de `mesa-4`.

**Los textos,** en `res/values/strings_ordenes.xml`:

| Nombre | Qué es |
|---|---|
| `cocina_mandar` | El botón |
| `cocina_mandando` | En curso |
| `accion_actualizando` | "Actualizando…" |
| `cocina_terminado` | El aviso al pie del envío terminado |
| `cocina_fallido` | El aviso del envío fallido |
| `cocina_a_medias` | El aviso a medias en la tarjeta (`plurals`) |
| `cocina_a_medias_al_pie` | El aviso a medias al pie (`plurals`, con la mesa) |
| `cocina_llego_pedido` | El aviso del pedido que llegó durante el envío |
| `cocina_nada_para_mandar` | El aviso al pie de la revisión previa |

**Hilt (`ModuloAcciones`, en `comun/acciones/`):**

- el alcance de la app;
- `ReglasDeAcciones` como `@Singleton`, con la sesión de `SesionEnMemoria` y el punto de espera opcional;
- `@BindsOptionalOf PuntoDeEsperaDePrueba`.

## Risks / Trade-offs

- **Un alcance de la app sobrevive a la pantalla** → la acción cambia un estado que nadie mira. Es lo buscado (la actualización es del Salón, que es único), y se corta al cambiar la sesión.
- **Varias acciones a la vez, en mesas distintas,** actualizan cada una por su lado → más T05 y T06 durante un momento. DP-152 ya acota cada actualización, y no se repite ninguna petición que cambia datos.
- **El punto de espera es código de depuración en el camino de una acción** → solo existe en `src/debug/`, sin armar no hace nada, y tiene tope.
- **Un aviso de error en la tarjeta queda hasta la próxima acción** → si la mesa sale de "Pendientes" por otra tablet, no se ve, y vuelve si la mesa vuelve con su `sesionDeMesaId`. Se acepta: es lo que dice la guía. Si vuelve otro grupo (otro `sesionDeMesaId`), su tarjeta no lo muestra: `MandarACocinaViewModel` anota la sesión al tocar, y `OrdenesConectada` muestra solo los avisos de la misma sesión. Si el ViewModel se recrea con un aviso puesto, no tiene la sesión anotada y lo muestra (riesgo residual).
- **Un pedido repetido en la T05 de la revisión** → se manda una sola vez (`distinct()`).
- **Las capturas de TK-09 que cambian** → el cambio es el que pide O-04, y las ve el humano antes de grabarlas.

## Migration Plan

Sin migraciones ni datos iniciales: es código de la app. Se deshace revirtiendo el PR.

## Open Questions

Ninguna: cada punto lleva su propuesta como DP-165 a DP-174, y las cierra el OK del humano sobre este change.
