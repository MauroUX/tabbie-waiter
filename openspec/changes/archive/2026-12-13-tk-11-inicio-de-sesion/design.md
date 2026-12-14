## Context

- **Lo que hay:** `MainActivity` muestra `InicioDeSesionConectado` si `SesionEnMemoria.sesion` es `null`, y si no `NavegacionConectada`. `RepositorioDeSesion.iniciarSesion` hace T19 con `AutenticacionFirebase` y T01 con `ApiTabbie.canjear`, y guarda en memoria la sesión con cualquier rol. La pantalla de TK-04 es una columna sin diseño con dos `OutlinedTextField`, con `campo-email` y `campo-contrasena` en el campo y un `EstadoInicioDeSesion` sellado sin los valores de los campos. No hay DataStore en el proyecto.
- **Lo que no se toca:** `salon/` y `cobros/` (TK-12 y TK-14 corren en paralelo); el E2E (DP-107); el contrato. `Sincronizacion`, `RepositorioDeSalon` y `Cobros` siguen leyendo `SesionEnMemoria.sesion: StateFlow<SesionActiva?>`, que no cambia de forma.
- **Lo que pide el diseño:** I-01 a I-07 y la guía (secciones 3, 4.1, 4.2, 4.4, 4.10, 6.3 y 7.1; DS-18 y DS-28). Los textos de 6.3 van en tú, como el resto de la guía; los de TK-04 iban en vos y se reemplazan.
- **Las pruebas del dispositivo que inician sesión por la pantalla** (`WsC1DispositivoTest`, `SegC7DispositivoTest`, `MantenerAbiertaTest` y el E2E) suponen que la app abre en el inicio de sesión. Con la sesión guardada, la segunda que corre en el mismo `am instrument` abre en la operación.

## Goals / Non-Goals

**Goals:**

- El inicio de sesión como en I-01 a I-07, a 960 × 600 dp y a 1280 × 800 dp, sin desplazamiento horizontal.
- El rol controlado antes de que la sesión llegue a memoria, sin rastros en la tablet.
- La sesión cifrada en DataStore, recuperada al abrir, con el `exp` controlado.
- Los siete criterios con su prueba, y las pruebas del dispositivo de antes en verde.

**Non-Goals:**

- La renovación, el vencimiento con la app abierta y cerrar sesión (ampliación).
- Las marcas de "Atendido" en DataStore (TK-10 o la ampliación): `comun/almacenamiento/` trae solo la sesión.

## Decisions

### D1 · Las pruebas del dispositivo arrancan sin sesión (DP-175)

- **Regla `SinSesionGuardada`** (`androidTest/`), con `order` anterior a la de Compose: antes de abrir la actividad, llama a `RepositorioDeSesion.descartar()` por un punto de entrada de Hilt de `app/src/debug/` (`AccesoALaSesionDePrueba`, como `AccesoAlSalonDePrueba` de TK-09). La usan `WsC1DispositivoTest`, `SegC7DispositivoTest` y `MantenerAbiertaTest`.
- **`e2e.sh` y `ordenes-en-dispositivo.sh`** siguen con `pm clear` antes de cada corrida: el E2E no cambia.
- **`pruebas-en-dispositivo.sh` no suma `pm clear`:** HU-01.h3 necesita que la sesión quede entre dos invocaciones. La regla cubre a las clases que inician sesión, que es lo que hace falta.
- **Por qué `descartar()` y no borrar archivos:** la regla corre después de `Application.onCreate`, con el DataStore abierto y Sesión leyendo. Borrar el archivo debajo de DataStore deja un estado que no existe en producción; `descartar()` es el mismo camino que usan el rechazo y el vencimiento.

### D2 · El cifrado detrás de `Cifrador` (DP-176)

- `interface Cifrador { fun cifrar(claro: ByteArray): ByteArray; fun descifrar(cifrado: ByteArray): ByteArray }`. `descifrar` lanza `GeneralSecurityException` si el contenido no se puede descifrar o fue alterado.
- `CifradorDelKeystore`: AES-256-GCM con una clave del `AndroidKeyStore`, alias `tabbie-sesion`, creada la primera vez, sin autenticación del usuario. Cada cifrado lleva un IV nuevo de 12 bytes, que va delante del texto cifrado, con un byte de versión al principio.
- `SerializadorDeSesion(cifrador): Serializer<SesionActiva?>`: el JSON `{jwt, vence, restaurantId, rol}` (con `vence` en segundos de época) entero pasa por el `Cifrador`. `null` se escribe como cero bytes. El archivo es `files/datastore/sesion.cifrada`.
- **Pruebas:** las locales (Robolectric no tiene el Keystore) usan un `Cifrador` falso, reversible y que deja una marca, con un DataStore real en una carpeta temporal. En el dispositivo, `CifradorDelKeystoreTest` comprueba la ida y vuelta, que dos cifrados del mismo texto son distintos y que un byte cambiado falla; y HU-01.c1 lee el archivo real después de entrar y comprueba que no tiene el JWT, el `restaurantId` ni el rol, ni en UTF-8 ni en Base64.

### D3 · Al abrir: leyendo, sin sesión o con sesión (DP-177, DP-178, DP-182)

- `SesionEnMemoria` suma `estado: StateFlow<EstadoDeSesion>`, con `Leyendo`, `SinSesion` y `ConSesion(sesion)`, que empieza en `Leyendo`. `sesion` sigue igual y es `null` en `Leyendo` y en `SinSesion`.
- `TabbieWaiterApp.onCreate` lanza `RepositorioDeSesion.recuperar()`:
  - guardada, con `vence` posterior a `reloj.instant()` → `ConSesion`, y anota `sesion recuperada` con rol, restaurante y vencimiento;
  - guardada, con `vence` igual o anterior → borra el almacén, cierra Firebase, `SinSesion` y anota `sesion vencida`;
  - ilegible (el `Cifrador` falla con cualquier error, por ejemplo porque la clave ya no está o el Keystore lanza `ProviderException`) → borra el almacén, cierra Firebase, `SinSesion` y anota `sesion guardada ilegible`;
  - vacía → `SinSesion`, sin anotar.
- `recuperar()` y `descartar()` van con un mismo `Mutex`, y `recuperar()` no hace nada si el estado ya no es `Leyendo`: así la regla de D1 y la lectura no se pisan.
- `RaizDeLaApp(estado, inicio, operacion)`: en `Leyendo` dibuja solo el fondo (`leyendo-sesion`), sin el inicio de sesión ni la operación. La lectura de DataStore y el descifrado tardan decenas de ms.
- **Una sesión que no se pudo escribir** (`IOException` al guardar): el mozo entra igual, con la sesión en memoria, y el registro anota `sesion no guardada`. Al reabrir, vuelve a pedir los datos. Bloquear la entrada por eso deja al mozo sin trabajar.

### D4 · El rechazo y los fallos, sin rastros (DP-179)

- El rol se controla en `canjear`, antes de `SesionEnMemoria.guardar`: si `user.role != "waiter"` (exacto), cierra Firebase, no toca el almacén ni la memoria, anota `sesion rechazada motivo=no-es-mozo rol=<rol>` y devuelve `NoEsMozo`.
- Cualquier fallo después de que Firebase inició sesión (canje 401, 5xx, corte, respuesta ilegible, JWT sin `exp`) también cierra Firebase, y también los fallos de Firebase mismo (sin conexión o sin ID token después de iniciar) y el canje cancelado mientras espera. Al abrir sin sesión guardada, se cierra Firebase por si quedó una. Así la tablet nunca queda con sesión de Firebase y sin sesión de la app.
- `AutenticacionFirebase` suma `fun cerrarSesion()` (`FirebaseAuth.signOut()`).
- **En el dispositivo,** entre el rechazo y la reapertura, el script comprueba con `run-as` que `files/datastore/sesion.cifrada` no existe o tiene cero bytes, y que ningún archivo de `shared_prefs/` contiene `com.google.firebase.auth.FIREBASE_USER`, sin mostrar el contenido. Después de reabrir, la prueba comprueba `FirebaseAuth.getInstance().currentUser == null`.

### D5 · Los campos llevan el `testTag` en el campo editable (DP-180)

- `CampoDeTexto` y `CampoDeContrasena` suman `modificadorDelCampo: Modifier = Modifier`, que va al `BasicTextField`, y `accionesDeTeclado: KeyboardActions = KeyboardActions.Default`; `CampoDeContrasena` suma también `opcionesDeTeclado`. Lo que ya los usa no cambia.
- La pantalla pone `campo-email` y `campo-contrasena` en `modificadorDelCampo`. El E2E y SEG-c7 escriben ahí (DoD de TK-11, DP-144).
- **Aviso en bloque** (guía, 4.10): `AvisoEnBloque(texto, modifier)`, en su archivo de `comun/ui/componentes/`, con el fondo Rojo 50, el icono de error Rojo 700 de 24 dp, el texto en `--texto-chico` Negro Nocturno, radio 8, relleno de 12 dp y región viva educada. Por ahora solo la variante de error, que es la que usa TK-11.

### D6 · El formulario en el ViewModel (DP-183)

- `data class FormularioDeInicio(email, contrasena, enviando, aviso: AvisoDeInicio?)`, con `puedeEntrar = !enviando && email.isNotBlank() && contrasena.isNotEmpty()`. Su `toString` no lleva la contraseña.
- `enum class AvisoDeInicio { DATOS_INCORRECTOS, SIN_CONEXION, NO_ES_MOZO, ERROR }`.
- `InicioDeSesionViewModel`: `formulario: StateFlow<FormularioDeInicio>`, `alCambiarEmail`, `alCambiarContrasena` y `entrar()`. `entrar()` no hace nada si no `puedeEntrar` (RNF-6), manda el email sin espacios a los lados y la contraseña tal cual.
- Al terminar: `NO_ES_MOZO` vacía los dos campos (I-06); los demás avisos los dejan como estaban (I-04, I-05). El aviso queda hasta el próximo "Entrar".
- La tecla "Ir" del teclado, en la contraseña, hace lo mismo que tocar "Entrar".
- La contraseña vive solo en memoria, en el ViewModel; no va a `SavedStateHandle`.

### D7 · La pantalla (I-01 a I-07)

- `PantallaInicioDeSesion(formulario, alCambiarEmail, alCambiarContrasena, alEntrar)`, sin estado, con dos columnas separadas 32 dp: a la izquierda el logo de 96 dp (`logo_tabbie`) y "Tabbie Mozo" en `--texto-titulo`, centrados; a la derecha la tarjeta de 400 dp (radio 16, elevación 1 dp, relleno 24 dp, separación 16 dp), anclada a 48 dp del borde de arriba.
- **Teclado (I-07):** `android:windowSoftInputMode="adjustResize"`, la pantalla con desplazamiento vertical y el espacio del teclado (`imePadding`), y con el foco en un campo, el campo y "Entrar" se traen a la vista.
- `testTag`: `inicio-de-sesion`, `campo-email`, `campo-contrasena`, `boton-entrar`, `aviso-inicio` y `porque-entrar`.

### D8 · Pruebas en el dispositivo y su script (DP-181)

- `SesionDispositivoTest` (paquete `com.tabbie.waiter.sesion`, excluido de la corrida general de `pruebas-en-dispositivo.sh`), un método por paso, que corre `android/scripts/sesion-en-dispositivo.sh`:
  1. recrea la base con `local.env` (`down -v`, como `e2e.sh`), ESC-1 en la mesa 1 del restaurante 1 y ESC-8 en las mesas 3 y 4 del restaurante 2 (DP-135);
  2. `pm clear`, `HU_01_c1_…` (con la DoD de PA-3) y `HU_01_h6_…`, que miran el mismo salón; `am force-stop`; `HU_01_h3_…` y `HU_01_h6_alReabrir…`;
  3. `pm clear`; `HU_01_h1_…`; `HU_01_h2_…` (el modo avión, como DP-145, y siempre lo apaga al terminar);
  4. `pm clear`; `HU_01_c2_…`; `am force-stop`; las comprobaciones de D4 con `run-as`; `HU_01_h5_…`;
  5. `pm clear`; `RNF_10_conElTecladoAbierto…` (I-07).
- **La cuenta que no es de mozo** sigue el camino de DP-101: `CONTRASENA_USUARIO_R1` (obligatoria para el paso 4) y `EMAIL_USUARIO_R1` (opcional; por defecto `waiterapp.usuario.r1@example.com`), que `cuenta-de-prueba.sh` lee como la del mozo y `pruebas-en-dispositivo.sh` pasa a `am instrument` como `emailUsuario` y `contrasenaUsuario`, y tapa en la salida.
- **HU-01.h1** usa la contraseña del mozo con un sufijo que la vuelve incorrecta, armada en la prueba: no hay una contraseña literal.
- **La evidencia** va a `docs/evidencias/tk-11/`: la salida de cada paso, las líneas de `TabbieDiag` y el resultado de las comprobaciones de `run-as`, todo con el filtro de emails y JWT. Nunca Logcat entero (DP-96).

### D9 · Capturas en el emulador (DP-184)

- `sesion-en-dispositivo.sh --capturas 1280|1920`: con 1920, antes `wm size 1920x1200` y `wm density 240`, y `reset` al terminar. Los métodos sacan la captura con `screencap` cuando la pantalla está en el estado de I-01 a I-07, si llega el argumento `capturas`. El script las baja a `docs/evidencias/tk-11/capturas/I-0N-<ancho>.png`.
- **I-03** (en curso) dura lo que tarda el canje. En el modo de capturas, la prueba avisa con un archivo de `/data/local/tmp/`, el script pausa la réplica (`docker pause`), la prueba toca "Entrar" y captura "Entrando…", y el script la reanuda (como D12 de TK-09).
- **I-07** no tiene `@Preview`: el teclado es del sistema y Robolectric no lo dibuja. Se ve solo en el emulador.
- **El `@Preview` de cada estado de I-01 a I-06,** más el error genérico y "leyendo", a 960 × 600 dp, con su referencia de Roborazzi.

## Risks / Trade-offs

- **[Choque con TK-12]** TK-12 puede crear su propio aviso de la sección 4.10 → `AvisoEnBloque` va en su archivo y con el nombre de la guía; quien mergea segundo reusa el del otro.
- **[El teclado en horizontal]** Android puede abrir el teclado a pantalla completa en horizontal → se comprueba en el emulador a 1280×800; si pasa, se suma `ImeOptions` sin extracción.
- **[La clave del Keystore se pierde]** (restauración, reseteo de credenciales) → la sesión queda ilegible y se ve el inicio de sesión (D3).
- **[`strings.xml` compartido]** salen las cuatro líneas de TK-04; los textos nuevos van en `strings_sesion.xml`, así el choque con TK-12 y TK-14 es mínimo.
