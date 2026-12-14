// Cliente HTTP del comensal (design D2): sin reintentos, ni propios ni de la librería, y con 10 s de espera por
// petición. Nunca repite una petición (RNF-6). Cada petición deja su línea en el registro, salga como salga.
import { randomUUID } from 'node:crypto';
import { limpiar } from './registro';
import type { Registro, Resultado } from './registro';

export const ESPERA_MAXIMA_MS = 10_000;

export const PETICION = {
  invitado: 'POST /auth/guest',
  unirse: 'POST /table-sessions/join/restaurant/:restaurantId/table/:tableNumber',
  crearPedido: 'POST /orders',
  confirmarPedido: 'PUT /orders/:id/confirm',
  pedirCobro: 'POST /payments/in-person-request',
  pedirAyuda: 'PUT /table-sessions/:id/request-help',
  cancelarPedido: 'PUT /orders/:id/cancel',
  // Las del segundo mozo (cobro de otra tablet, DP-134).
  iniciarSesion: 'POST /auth/login',
  mesasActivas: 'GET /restaurants/:id/tables/active',
  cobroManual: 'POST /table-sessions/:id/add-payment',
  // Las del eliminar y cerrar desde otra tablet (TK-13, DP-162).
  solicitudesDelMozo: 'GET /payments/in-person-requests',
  eliminarSolicitud: 'DELETE /payments/in-person-requests/:requestId',
  cerrarSesion: 'PATCH /table-sessions/close/:id',
  // La confirmación desde otra tablet (TK-15, DP-213): T12.
  confirmarPago: 'POST /table-sessions/:id/pay',
} as const;
export type Peticion = (typeof PETICION)[keyof typeof PETICION];

/** Una petición que la réplica rechazó (4xx o 5xx) o que no respondió: termina el escenario. */
export class ErrorDeEscenario extends Error {
  constructor(
    readonly escenario: string,
    readonly peticion: string,
    readonly estado: number | null,
    readonly detalle: string,
  ) {
    super(
      `${escenario}: ${peticion} ${estado === null ? 'no tuvo respuesta' : `terminó con ${estado}`}: ${detalle}`,
    );
    this.name = 'ErrorDeEscenario';
  }
}

export class Comensal {
  readonly guestId: string;
  userId: number | null = null;
  jwt: string | null = null;
  tableSessionId: number | null = null;

  /** Con `guestId`, el comensal entra por `/auth/guest` con ese invitado (DP-72, DP-133); sin él, uno nuevo. */
  constructor(guestId?: string) {
    this.guestId = guestId ?? randomUUID();
  }
}

/** El segundo mozo del cobro de otra tablet (DP-132): su JWT nunca sale de acá. */
export class Mozo {
  userId: number | null = null;
  constructor(public jwt: string | null = null) {}
}

export interface Turno {
  escenario: string;
  restauranteId: string;
  mesa: number;
  replicaUrl: string;
  registro: Registro;
}

export interface Envio {
  peticion: Peticion;
  metodo: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  ruta: string;
  cuerpo?: unknown;
  /** El comensal manda su JWT (todas menos `/auth/guest` y `/join`). */
  conJwt: boolean;
  /** Ids que se conocen antes de mandar la petición. */
  orderId?: number;
  monto?: number;
  /** El id de la solicitud, si se conoce antes de mandar (T13). */
  requestId?: string;
  /** La sesión, si el que manda no es un comensal con sesión (el mozo). */
  tableSessionId?: number;
}

export interface IdsDeLaRespuesta {
  tableSessionId?: number;
  orderId?: number;
  requestId?: string;
}

/** El mensaje de un error de la réplica (`message` de NestJS: texto o arreglo de textos), o un resumen del cuerpo. */
function mensajeDe(cuerpo: unknown, texto: string): string {
  const mensaje = (cuerpo as { message?: unknown } | null)?.message;
  if (Array.isArray(mensaje)) {
    return mensaje.map(String).join(' | ');
  }
  if (typeof mensaje === 'string' && mensaje !== '') {
    return mensaje;
  }
  return texto.trim() === '' ? 'sin mensaje' : texto.trim().slice(0, 300);
}

function motivoDeFallo(error: unknown): string {
  const e = error as { name?: string; message?: string; cause?: { code?: string; message?: string } };
  if (e.name === 'TimeoutError' || e.name === 'AbortError') {
    return `sin respuesta en ${ESPERA_MAXIMA_MS / 1000} s`;
  }
  const causa = e.cause?.code ?? e.cause?.message;
  return causa === undefined ? (e.message ?? 'fallo de red') : `${e.message ?? 'fallo de red'} (${causa})`;
}

/**
 * Manda una petición, la anota en el registro y devuelve el cuerpo si salió bien. Si la réplica la rechaza o no
 * responde, anota la línea y lanza `ErrorDeEscenario`: el escenario termina ahí, sin reintentar.
 */
export async function enviar(
  turno: Turno,
  comensal: Comensal | Mozo,
  envio: Envio,
  extraer: (cuerpo: unknown) => IdsDeLaRespuesta = () => ({}),
): Promise<unknown> {
  const encabezados: Record<string, string> = { Accept: 'application/json' };
  if (envio.cuerpo !== undefined) {
    encabezados['Content-Type'] = 'application/json';
  }
  if (envio.conJwt && comensal.jwt !== null) {
    encabezados.Authorization = `Bearer ${comensal.jwt}`;
  }

  // La hora se toma justo antes de mandar la petición (D3): es el "desde cuándo" de las mediciones.
  const hora = new Date().toISOString();
  let estado: number | null = null;
  let resultado: Resultado;
  let mensaje: string | null = null;
  let cuerpo: unknown = null;
  try {
    const respuesta = await fetch(`${turno.replicaUrl}${envio.ruta}`, {
      method: envio.metodo,
      headers: encabezados,
      body: envio.cuerpo === undefined ? undefined : JSON.stringify(envio.cuerpo),
      redirect: 'error',
      signal: AbortSignal.timeout(ESPERA_MAXIMA_MS),
    });
    estado = respuesta.status;
    const texto = await respuesta.text();
    try {
      cuerpo = texto === '' ? null : JSON.parse(texto);
    } catch {
      cuerpo = null;
    }
    if (respuesta.ok) {
      resultado = 'ok';
    } else {
      resultado = 'rechazada';
      mensaje = limpiar(mensajeDe(cuerpo, texto));
    }
  } catch (error) {
    resultado = 'sin respuesta';
    mensaje = limpiar(motivoDeFallo(error));
  }

  // D10: la línea se anota siempre. Si la respuesta exitosa no trae lo que el escenario necesita, queda como
  // rechazada, con el estado que llegó y un mensaje que dice qué falta, y el escenario termina.
  let ids: IdsDeLaRespuesta = {};
  if (resultado === 'ok') {
    try {
      ids = extraer(cuerpo);
    } catch (error) {
      resultado = 'rechazada';
      mensaje = limpiar(`respuesta incompleta: ${(error as Error).message}`);
    }
  }
  if (ids.tableSessionId !== undefined && comensal instanceof Comensal) {
    comensal.tableSessionId = ids.tableSessionId;
  }
  turno.registro.anotar({
    hora,
    escenario: turno.escenario,
    peticion: envio.peticion,
    restaurantId: turno.restauranteId,
    mesa: turno.mesa,
    ...(comensal instanceof Comensal
      ? { comensal: { userId: comensal.userId, guestId: comensal.guestId } }
      : { comensal: null, mozo: { userId: comensal.userId } }),
    tableSessionId: comensal instanceof Comensal ? comensal.tableSessionId : (ids.tableSessionId ?? envio.tableSessionId ?? null),
    orderId: ids.orderId ?? envio.orderId ?? null,
    requestId: ids.requestId ?? envio.requestId ?? null,
    monto: envio.monto ?? null,
    estado,
    resultado,
    mensaje,
  });
  if (resultado !== 'ok') {
    throw new ErrorDeEscenario(turno.escenario, envio.peticion, estado, mensaje ?? 'sin detalle');
  }
  return cuerpo;
}

/** Las variables de Firebase y de la contraseña del segundo mozo (DP-132). */
export const VARIABLES_DEL_MOZO = ['CONTRASENA_MOZO2_R1', 'FIREBASE_WEB_API_KEY'] as const;
export const EMAIL_DEL_MOZO_2 = 'waiterapp.mozo2.r1@example.com';
const BASE_IDENTITY_TOOLKIT = 'https://identitytoolkit.googleapis.com/v1';
const METODO_DE_FIREBASE = 'accounts:signInWithPassword';

/** El `userId` del payload de un JWT, sin verificarlo (solo para anotarlo en el registro); `null` si no lo trae. */
function userIdDelJwt(jwt: string): number | null {
  try {
    const payload = JSON.parse(Buffer.from(jwt.split('.')[1] ?? '', 'base64url').toString('utf8')) as { userId?: unknown };
    return typeof payload.userId === 'number' ? payload.userId : null;
  } catch {
    return null;
  }
}

/**
 * El segundo mozo (DP-132). Con `JWT_OTRA_TABLET`, la usa tal cual. Sin ella, inicia sesión en Firebase (REST,
 * `accounts:signInWithPassword`) y en T01. Si falta una variable, falla nombrándola, sin valores. El JWT, el ID token,
 * la contraseña, la API key y la URL con `?key=` no salen en ningún mensaje ni en el registro.
 */
export async function iniciarSesionDelMozo(turno: Turno, entorno: Record<string, string | undefined>): Promise<Mozo> {
  const dada = entorno.JWT_OTRA_TABLET;
  if (dada !== undefined && dada.trim() !== '') {
    const mozo = new Mozo(dada.trim());
    mozo.userId = userIdDelJwt(mozo.jwt as string);
    return mozo;
  }
  const faltan = VARIABLES_DEL_MOZO.filter((nombre) => (entorno[nombre] ?? '') === '');
  if (faltan.length > 0) {
    throw new ErrorDeEscenario(
      turno.escenario,
      'inicio de sesión del segundo mozo',
      null,
      `falta ${faltan.join(' y ')} (o JWT_OTRA_TABLET): sin ellas no se inicia sesión como ${EMAIL_DEL_MOZO_2}`,
    );
  }

  const mozo = new Mozo();
  const hora = new Date().toISOString();
  const linea = (peticion: string, estado: number | null, resultado: Resultado, mensaje: string | null, horaDeLinea: string) =>
    turno.registro.anotar({
      hora: horaDeLinea,
      escenario: turno.escenario,
      peticion,
      restaurantId: turno.restauranteId,
      mesa: turno.mesa,
      comensal: null,
      mozo: { userId: mozo.userId },
      tableSessionId: null,
      orderId: null,
      requestId: null,
      monto: null,
      estado,
      resultado,
      mensaje,
    });

  // Firebase: solo el método y el código en los mensajes; la URL (con ?key=) y el cuerpo no salen.
  let idToken: string | undefined;
  let fallo: { estado: number | null; codigo: string } | undefined;
  try {
    const respuesta = await fetch(
      `${BASE_IDENTITY_TOOLKIT}/${METODO_DE_FIREBASE}?key=${encodeURIComponent(entorno.FIREBASE_WEB_API_KEY as string)}`,
      {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: EMAIL_DEL_MOZO_2, password: entorno.CONTRASENA_MOZO2_R1, returnSecureToken: true }),
        redirect: 'error',
        signal: AbortSignal.timeout(ESPERA_MAXIMA_MS),
      },
    );
    let json: unknown = null;
    try {
      json = await respuesta.json();
    } catch {
      json = null;
    }
    const cuerpo = (json ?? {}) as { idToken?: unknown; error?: { message?: unknown } };
    if (respuesta.ok && typeof cuerpo.idToken === 'string') {
      idToken = cuerpo.idToken;
    } else {
      const crudo = typeof cuerpo.error?.message === 'string' ? cuerpo.error.message : '';
      fallo = { estado: respuesta.status, codigo: /^[A-Z][A-Z0-9_]*/.exec(crudo)?.[0] ?? 'SIN_CODIGO' };
    }
  } catch {
    fallo = { estado: null, codigo: 'SIN_RESPUESTA' };
  }
  const nombreDeFirebase = `POST ${METODO_DE_FIREBASE} (Firebase Auth)`;
  if (idToken === undefined) {
    const f = fallo as { estado: number | null; codigo: string };
    linea(nombreDeFirebase, f.estado, f.estado === null ? 'sin respuesta' : 'rechazada', f.codigo, hora);
    throw new ErrorDeEscenario(turno.escenario, nombreDeFirebase, f.estado, `Firebase ${METODO_DE_FIREBASE}: ${f.codigo}`);
  }

  // T01 con el ID token: la línea de Firebase se anota después, para que lleve el userId del mozo.
  const horaT01 = new Date().toISOString();
  let estadoT01: number | null = null;
  let mensajeT01: string | null = null;
  let resultadoT01: Resultado = 'rechazada';
  try {
    const respuesta = await fetch(`${turno.replicaUrl}/auth/login`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
      body: JSON.stringify({ firebaseIdToken: idToken }),
      redirect: 'error',
      signal: AbortSignal.timeout(ESPERA_MAXIMA_MS),
    });
    estadoT01 = respuesta.status;
    const texto = await respuesta.text();
    let cuerpo: unknown = null;
    try {
      cuerpo = texto === '' ? null : JSON.parse(texto);
    } catch {
      cuerpo = null;
    }
    const login = cuerpo as { access_token?: unknown; user?: { id?: unknown } } | null;
    if (respuesta.ok && typeof login?.access_token === 'string' && typeof login.user?.id === 'number') {
      mozo.jwt = login.access_token;
      mozo.userId = login.user.id;
      resultadoT01 = 'ok';
    } else {
      mensajeT01 = respuesta.ok ? 'respuesta incompleta: T01 no trae access_token y user.id' : limpiar(mensajeDe(cuerpo, texto));
    }
  } catch (error) {
    resultadoT01 = 'sin respuesta';
    mensajeT01 = limpiar(motivoDeFallo(error));
  }
  linea(nombreDeFirebase, 200, 'ok', null, hora);
  linea(PETICION.iniciarSesion, estadoT01, resultadoT01, mensajeT01, horaT01);
  if (resultadoT01 !== 'ok') {
    throw new ErrorDeEscenario(turno.escenario, PETICION.iniciarSesion, estadoT01, mensajeT01 ?? 'sin detalle');
  }
  return mozo;
}
