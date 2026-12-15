// Change tk-08-simulador-ordenes, modificado por tk-13-simulador-pagos (suma pagos.test.ts y
// linea-de-comandos-tk13.test.ts) y por tk-15-confirmar-o-eliminar (suma confirmar-otra-tablet.test.ts) · apoyo de
// las pruebas del simulador: el orden en que Jest corre los archivos.
// No cubre scenarios. Sin cache de tiempos (cada `run --rm` empieza sin ella), Jest corre primero los archivos más
// grandes, y los de TK-08 suponen un orden entre archivos sobre la misma base recién cargada:
//   - escenarios.test.ts (TK-03) exige que T05 del restaurante 1 empiece en [] (WS-c1): corre antes que cualquier
//     archivo que ocupe mesas del restaurante 1;
//   - restaurante-2.test.ts (HU-01.h6) necesita mesas ocupadas del restaurante 1: corre después de ordenes.test.ts;
//   - pagos.test.ts (TK-13, DP-164) cierra y reusa la mesa 8 del restaurante 1: corre después de restaurante-2.test.ts,
//     cuando ya no hace falta ninguna mesa ocupada más, y antes de cobro-local.test.ts;
//   - confirmar-otra-tablet.test.ts (TK-15, DP-213) vuelve a ocupar la mesa 8 que deja libre pagos.test.ts y suma una
//     solicitud a la mesa 7: corre después de pagos.test.ts;
//   - linea-de-comandos-tk13.test.ts (TK-13) no toca la réplica: va con las otras pruebas de la línea de comandos;
//   - cobro-local.test.ts (local, PRUEBAS_LOCALES=1) usa la mesa 1 de una base recién cargada y se corre solo: va al
//     final para no ocupar nada antes que los demás si alguien corre la suite entera con la variable.
// Los archivos que no están en la lista van después de los de la lista y antes de cobro-local.test.ts, por nombre.
// En JavaScript porque Jest carga el secuenciador sin transformarlo.
const path = require('node:path');
const Sequencer = require('@jest/test-sequencer').default;

const ORDEN = [
  'escenarios.test.ts',
  'linea-de-comandos.test.ts',
  'registro-servidor.test.ts',
  'registro.test.ts',
  'linea-de-comandos-tk08.test.ts',
  'linea-de-comandos-tk13.test.ts',
  'ordenes.test.ts',
  'restaurante-2.test.ts',
  'pagos.test.ts',
  'confirmar-otra-tablet.test.ts',
];
const AL_FINAL = ['cobro-local.test.ts'];

function posicion(prueba) {
  const nombre = path.basename(prueba.path);
  const enOrden = ORDEN.indexOf(nombre);
  if (enOrden !== -1) {
    return enOrden;
  }
  const alFinal = AL_FINAL.indexOf(nombre);
  return alFinal !== -1 ? ORDEN.length + 1 + alFinal : ORDEN.length;
}

class OrdenDeArchivos extends Sequencer {
  sort(pruebas) {
    return [...pruebas].sort((a, b) => posicion(a) - posicion(b) || a.path.localeCompare(b.path));
  }
}

module.exports = OrdenDeArchivos;
