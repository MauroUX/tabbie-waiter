// Change tk-08-simulador-ordenes · apoyo de las pruebas del simulador: la línea JSON que deja en stdout cada corrida
// exitosa, y la exigencia del código de salida. No cubre scenarios.
// Forma (design.md de TK-03, D2, y de TK-08, DP-134):
//   ESC-1, ESC-2, ESC-4, ESC-5 y ESC-7: {escenario, restaurantId, mesa, tableSessionId, comensales: [{userId, guestId}],
//     orderIds, requestId};
//   cobro-otra-tablet: {escenario, restaurantId, mesa, tableSessionId, cobro: {amount, amountPaidAntes,
//     amountPaidDespues, total}}, con amount número y los demás como los strings de T05.
import type { ResultadoDeCorrida } from './simulador';

export interface SalidaDeEscenario {
  escenario: string;
  restaurantId: string;
  mesa: number;
  tableSessionId: number;
  comensales: Array<{ userId: number; guestId: string }>;
  orderIds: number[];
  requestId: string | null;
}

export interface SalidaDeCobro {
  escenario: string;
  restaurantId: string;
  mesa: number;
  tableSessionId: number;
  cobro: { amount: number; amountPaidAntes: string; amountPaidDespues: string; total: string };
}

/** Exige el código de salida; si no coincide, el error muestra stdout y stderr de la corrida. */
export function exigirCodigo(paso: string, resultado: ResultadoDeCorrida, codigo: number): void {
  const coincide = resultado.codigo === codigo;
  expect({
    paso,
    codigo: resultado.codigo,
    stdout: coincide ? undefined : resultado.stdout,
    stderr: coincide ? undefined : resultado.stderr,
  }).toEqual({ paso, codigo, stdout: undefined, stderr: undefined });
}

/** La última línea no vacía de stdout, leída como JSON; falla mostrando stdout si no lo es. */
export function salidaJson<T>(resultado: ResultadoDeCorrida): T {
  const lineas = resultado.stdout.split('\n').filter((linea) => linea.trim() !== '');
  const ultima = lineas[lineas.length - 1] ?? '';
  try {
    return JSON.parse(ultima) as T;
  } catch {
    throw new Error(`La salida del simulador no termina con una línea JSON: ${JSON.stringify(resultado.stdout)}`);
  }
}

/** La primera línea no vacía de un texto, o '' si no tiene ninguna. */
export function primeraLinea(texto: string): string {
  return texto.split('\n').find((linea) => linea.trim() !== '')?.trim() ?? '';
}
