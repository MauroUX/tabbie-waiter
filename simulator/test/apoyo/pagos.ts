// Change tk-13-simulador-pagos · apoyo de las pruebas del simulador: lo que suma TK-13 (ESC-6, la eliminación y el
// cierre desde otra tablet). No cubre scenarios.
// Los valores de `peticion` del registro, la forma de la línea JSON de stdout de cada acción nueva (DP-162) y T06 del
// primer mozo exigiendo 200 con un arreglo. Va aparte de apoyo/registro.ts y apoyo/salida.ts para no cambiar lo que
// comprueban las pruebas de TK-03 y TK-08.
import { solicitudesDeCobro } from './replica';
import type { Registro } from './replica';

/** Los valores de `peticion` que suma TK-13 (DP-162). */
export const PETICION_TK13 = {
  solicitudes: 'GET /payments/in-person-requests',
  eliminarSolicitud: 'DELETE /payments/in-person-requests/:requestId',
  mesasActivas: 'GET /restaurants/:id/tables/active',
  cerrarSesion: 'PATCH /table-sessions/close/:id',
  iniciarSesion: 'POST /auth/login',
} as const;

/** Salida de `eliminar-otra-tablet`: `tableSessionId` de la solicitud si se leyó de T06, si no `null` (DP-162). */
export interface SalidaDeEliminacion {
  escenario: string;
  restaurantId: string;
  mesa: number;
  tableSessionId: number | null;
  requestId: string;
}

/** Salida de `cerrar-otra-tablet` (DP-162). */
export interface SalidaDeCierre {
  escenario: string;
  restaurantId: string;
  mesa: number;
  tableSessionId: number;
  closedAt: string;
}

/** T06 que tiene que responder 200 con un arreglo; si no, la prueba falla con el estado y el cuerpo. */
export async function solicitudesOk(jwt: string): Promise<Registro[]> {
  const { estado, cuerpo } = await solicitudesDeCobro(jwt);
  if (estado !== 200 || !Array.isArray(cuerpo)) {
    throw new Error(`T06 respondió ${estado} con ${JSON.stringify(cuerpo)}; se esperaba 200 con un arreglo.`);
  }
  return cuerpo as Registro[];
}

/** Los ids, ordenados, de las solicitudes de T06 con ese `tableNumber`. */
export function idsDeLaMesa(solicitudes: Registro[], mesa: number): string[] {
  return solicitudes
    .filter((solicitud) => Number(solicitud.tableNumber) === mesa)
    .map((solicitud) => String(solicitud.id))
    .sort();
}
