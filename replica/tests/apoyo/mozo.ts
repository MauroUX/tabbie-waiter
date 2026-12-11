// Change tk-08-simulador-ordenes · apoyo de las pruebas de contrato: las peticiones de T08, T09, T11, T14 y
// `request-help`, y la lectura en MySQL de lo que esos endpoints cambian. No cubre scenarios.
// Rutas, cuerpos y respuestas: DP-125 a DP-130 (design.md, D1). Los datos los siembra cada test a la vista.
import request from 'supertest';
import { consultar } from './base';
import type { Conexion } from './base';
import { urlReplica } from './entorno';

/** Las rutas de cada endpoint en docs/api/openapi.yaml (DP-52). */
export const RUTA_OPENAPI = {
  mandarACocina: '/orders/{id}/send-to-kitchen',
  cancelar: '/orders/{id}/cancel',
  cobrar: '/table-sessions/{id}/add-payment',
  cerrar: '/table-sessions/close/{id}',
  pedirAyuda: '/table-sessions/{id}/request-help',
} as const;

/** `datetime` sin fracción, en JSON: ISO 8601 en UTC que termina en `.000Z`. */
export const FECHA_SIN_FRACCION = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.000Z$/;

/** Un instante literal, en el formato de MySQL, para sembrar fechas viejas sin leer el reloj. */
export const INSTANTE_VIEJO_SQL = '2026-01-01 12:00:00';
/** El mismo instante en ISO, como lo devuelve la lectura con `timezone: 'Z'`. */
export const INSTANTE_VIEJO_ISO = '2026-01-01T12:00:00.000Z';

function conJwt(peticion: request.Test, jwt: string | undefined): request.Test {
  return jwt === undefined ? peticion : peticion.set('Authorization', `Bearer ${jwt}`);
}

/** T08 · `PUT /orders/:id/send-to-kitchen`, sin body (DP-125). */
export function mandarACocina(jwt: string | undefined, pedidoId: number | string): request.Test {
  return conJwt(request(urlReplica()).put(`/orders/${pedidoId}/send-to-kitchen`), jwt);
}

/** T09 · `PUT /orders/:id/cancel`; sin `cuerpo`, no manda body (DP-126). */
export function cancelarPedido(jwt: string | undefined, pedidoId: number | string, cuerpo?: object): request.Test {
  const peticion = conJwt(request(urlReplica()).put(`/orders/${pedidoId}/cancel`), jwt);
  return cuerpo === undefined ? peticion : peticion.send(cuerpo);
}

/** T11 · `POST /table-sessions/:id/add-payment` con `{amount, noTipAmount?}` (DP-127). */
export function cobrarManual(jwt: string | undefined, sesionId: number | string, cuerpo: object): request.Test {
  return conJwt(request(urlReplica()).post(`/table-sessions/${sesionId}/add-payment`), jwt).send(cuerpo);
}

/** T14 · `PATCH /table-sessions/close/:id`; sin `jwt`, sin `Authorization` (O3, DP-129). */
export function cerrarSesion(sesionId: number | string, jwt?: string): request.Test {
  return conJwt(request(urlReplica()).patch(`/table-sessions/close/${sesionId}`), jwt);
}

/** `PUT /table-sessions/:id/request-help`, sin body (DP-130). */
export function pedirAyuda(jwt: string | undefined, sesionId: number | string): request.Test {
  return conJwt(request(urlReplica()).put(`/table-sessions/${sesionId}/request-help`), jwt);
}

/** T06 · `GET /payments/in-person-requests` con el JWT del mozo. */
export function solicitudesDeCobro(jwt: string): request.Test {
  return request(urlReplica()).get('/payments/in-person-requests').set('Authorization', `Bearer ${jwt}`);
}

/** T07 · `GET /table-sessions/:id/payments` con el JWT dado. */
export function pagosDeSesion(jwt: string, sesionId: number): request.Test {
  return request(urlReplica()).get(`/table-sessions/${sesionId}/payments`).set('Authorization', `Bearer ${jwt}`);
}

const iso = (valor: Date | string | null): string | null => (valor === null ? null : new Date(valor).toISOString());

export interface PedidoEnLaBase {
  id: number;
  status: string;
  sentToKitchenAt: string | null;
  canceledAt: string | null;
  cancellationReason: string | null;
  isPaid: number;
  paidAt: string | null;
}

/** Las columnas de `order` que cambian T08, T09 y T11, del pedido dado. */
export async function leerPedido(conexion: Conexion, pedidoId: number): Promise<PedidoEnLaBase> {
  const [fila] = await consultar<{
    id: number;
    status: string;
    sentToKitchenAt: Date | null;
    canceledAt: Date | null;
    cancellationReason: string | null;
    isPaid: number | string;
    paidAt: Date | null;
  }>(
    conexion,
    'SELECT id, status, sentToKitchenAt, canceledAt, cancellationReason, isPaid, paidAt FROM `order` WHERE id = ?',
    [pedidoId],
  );
  if (!fila) {
    throw new Error(`El pedido ${pedidoId} no está en la base.`);
  }
  return {
    id: Number(fila.id),
    status: fila.status,
    sentToKitchenAt: iso(fila.sentToKitchenAt),
    canceledAt: iso(fila.canceledAt),
    cancellationReason: fila.cancellationReason,
    isPaid: Number(fila.isPaid),
    paidAt: iso(fila.paidAt),
  };
}

export interface SesionEnLaBase {
  id: number;
  tableId: number;
  amountPaid: string;
  tips: string;
  total: string;
  requestingHelp: number;
  closedAt: string | null;
}

/** Las columnas de `table_session` que cambian T09, T11, T14 y `request-help` (decimales como string). */
export async function leerSesion(conexion: Conexion, sesionId: number): Promise<SesionEnLaBase> {
  const [fila] = await consultar<{
    id: number;
    tableId: number;
    amountPaid: string;
    tips: string;
    total: string;
    requestingHelp: number | string;
    closedAt: Date | null;
  }>(
    conexion,
    'SELECT id, tableId, amountPaid, tips, total, requestingHelp, closedAt FROM `table_session` WHERE id = ?',
    [sesionId],
  );
  if (!fila) {
    throw new Error(`La sesión ${sesionId} no está en la base.`);
  }
  return {
    id: Number(fila.id),
    tableId: Number(fila.tableId),
    amountPaid: String(fila.amountPaid),
    tips: String(fila.tips),
    total: String(fila.total),
    requestingHelp: Number(fila.requestingHelp),
    closedAt: iso(fila.closedAt),
  };
}

export interface MesaEnLaBase {
  id: number;
  isBusy: number;
  activeSessionId: number | null;
}

/** `isBusy` y `activeSessionId` de las mesas de un restaurante, por id. */
export async function leerMesas(conexion: Conexion, restauranteId: string): Promise<MesaEnLaBase[]> {
  const filas = await consultar<{ id: number; isBusy: number | string; activeSessionId: number | null }>(
    conexion,
    'SELECT id, isBusy, activeSessionId FROM `table` WHERE restaurantId = ? ORDER BY id',
    [restauranteId],
  );
  return filas.map((fila) => ({
    id: Number(fila.id),
    isBusy: Number(fila.isBusy),
    activeSessionId: fila.activeSessionId === null ? null : Number(fila.activeSessionId),
  }));
}

/** `isBusy` y `activeSessionId` de una mesa. */
export async function leerMesa(conexion: Conexion, mesaId: number): Promise<MesaEnLaBase> {
  const [fila] = await consultar<{ id: number; isBusy: number | string; activeSessionId: number | null }>(
    conexion,
    'SELECT id, isBusy, activeSessionId FROM `table` WHERE id = ?',
    [mesaId],
  );
  if (!fila) {
    throw new Error(`La mesa ${mesaId} no está en la base.`);
  }
  return {
    id: Number(fila.id),
    isBusy: Number(fila.isBusy),
    activeSessionId: fila.activeSessionId === null ? null : Number(fila.activeSessionId),
  };
}

export interface PagoEnLaBase {
  id: number;
  sessionId: number;
  amount: string;
  currency: string;
  method: string | null;
  prepaid: number;
  userId: number | null;
}

/** Los `payment` de una sesión, por id. */
export async function leerPagos(conexion: Conexion, sesionId: number): Promise<PagoEnLaBase[]> {
  const filas = await consultar<{
    id: number;
    sessionId: number;
    amount: string;
    currency: string;
    method: string | null;
    prepaid: number | string;
    userId: number | null;
  }>(
    conexion,
    'SELECT id, sessionId, amount, currency, method, prepaid, userId FROM `payment` WHERE sessionId = ? ORDER BY id',
    [sesionId],
  );
  return filas.map((fila) => ({
    id: Number(fila.id),
    sessionId: Number(fila.sessionId),
    amount: String(fila.amount),
    currency: fila.currency,
    method: fila.method,
    prepaid: Number(fila.prepaid),
    userId: fila.userId === null ? null : Number(fila.userId),
  }));
}

/**
 * Deja un pedido en `in_kitchen` o `canceled` directo en la base, con fechas literales: así el estado de partida no
 * depende de T08 ni de T09. No recalcula `table_session.total`.
 */
export async function ponerEstado(
  conexion: Conexion,
  pedidoId: number,
  estado: 'in_kitchen' | 'canceled',
): Promise<void> {
  if (estado === 'in_kitchen') {
    await conexion.query("UPDATE `order` SET status = 'in_kitchen', sentToKitchenAt = ? WHERE id = ?", [
      INSTANTE_VIEJO_SQL,
      pedidoId,
    ]);
  } else {
    await conexion.query(
      "UPDATE `order` SET status = 'canceled', canceledAt = ?, cancellationReason = ? WHERE id = ?",
      [INSTANTE_VIEJO_SQL, 'Cancelado en la siembra de la prueba', pedidoId],
    );
  }
}

/** Cierra una sesión directo en la base, con un `closedAt` literal, y libera su mesa (sin pasar por T14). */
export async function cerrarEnLaBase(conexion: Conexion, sesionId: number, mesaId: number): Promise<void> {
  await conexion.query('UPDATE `table_session` SET closedAt = ? WHERE id = ?', [INSTANTE_VIEJO_SQL, sesionId]);
  await conexion.query('UPDATE `table` SET isBusy = 0, activeSessionId = NULL WHERE id = ?', [mesaId]);
}
