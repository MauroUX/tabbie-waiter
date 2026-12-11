// Change tk-03-simulador-mesas-pedidos-y-cobros · apoyo de las pruebas del simulador: leer el registro del turno,
// JSON Lines con una línea por petición (design.md, D3; piezas de contrato, sección 6). No cubre scenarios.
import { existsSync, mkdtempSync, readFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import path from 'node:path';

/** Los valores de `peticion` (piezas de contrato, sección 6). */
export const PETICION = {
  invitado: 'POST /auth/guest',
  unirse: 'POST /table-sessions/join/restaurant/:restaurantId/table/:tableNumber',
  crearPedido: 'POST /orders',
  confirmarPedido: 'PUT /orders/:id/confirm',
  pedirCobro: 'POST /payments/in-person-request',
} as const;

/**
 * Los valores de `peticion` que suma TK-08 (ESC-4, ESC-7 y el cobro de otra tablet). Van aparte de `PETICION` para que
 * la comprobación de TK-03 sobre su propio registro no cambie.
 */
export const PETICION_TK08 = {
  pedirAyuda: 'PUT /table-sessions/:id/request-help',
  cancelarPedido: 'PUT /orders/:id/cancel',
  mesasActivas: 'GET /restaurants/:id/tables/active',
  cobroManual: 'POST /table-sessions/:id/add-payment',
  iniciarSesion: 'POST /auth/login',
} as const;

/** El método de Firebase que nombra la línea del inicio de sesión del segundo mozo (DP-132). */
export const METODO_DE_FIREBASE = 'accounts:signInWithPassword';

/**
 * Una línea del registro leída sin suponer de quién es: las del comensal traen `comensal` y las del mozo,
 * `comensal: null` y `mozo: {userId}` (DP-132, DP-134).
 */
export interface LineaConMozo extends Omit<LineaDelRegistro, 'comensal'> {
  comensal: LineaDelRegistro['comensal'] | null;
  mozo?: { userId: number } | null;
}

/** ISO 8601 en UTC con milisegundos. */
export const HORA_ISO_UTC_CON_MS = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d{3}Z$/;

export interface LineaDelRegistro {
  hora: string;
  escenario: string;
  peticion: string;
  restaurantId: string;
  mesa: number;
  comensal: { userId: number | null; guestId: string };
  tableSessionId: number | null;
  orderId: number | null;
  requestId: string | null;
  monto: number | null;
  estado: number | null;
  resultado: string;
  mensaje: string | null;
}

/** Las líneas no vacías del archivo, como texto; `[]` si el archivo no existe. */
export function lineasDeTexto(ruta: string): string[] {
  if (!existsSync(ruta)) {
    return [];
  }
  return readFileSync(ruta, 'utf8')
    .split('\n')
    .filter((linea) => linea.trim() !== '');
}

/** Cada línea leída como JSON; falla si alguna no lo es. */
export function leerLineas(lineas: string[]): LineaDelRegistro[] {
  return lineas.map((linea, indice) => {
    try {
      return JSON.parse(linea) as LineaDelRegistro;
    } catch {
      throw new Error(`La línea ${indice + 1} del registro no es JSON: ${linea}`);
    }
  });
}

/** Un directorio temporal propio de la prueba, para su archivo de registro. */
export function directorioTemporal(prefijo: string): string {
  return mkdtempSync(path.join(tmpdir(), `${prefijo}-`));
}

/** Cada línea leída como JSON, del comensal o del mozo; falla si alguna no lo es. */
export function leerLineasConMozo(lineas: string[]): LineaConMozo[] {
  return leerLineas(lineas) as unknown as LineaConMozo[];
}
