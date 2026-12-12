// Change tk-08-simulador-ordenes · spec simulador-comensales · requirement "Cada escenario se corre desde la línea de
// comandos con sus parámetros" · scenario "Argumentos inválidos de los escenarios de TK-08".
// Decisiones: DP-133 (--invitado, formato de DP-73, ESC-7 exige --invitado y --pedido), DP-134 (un monto, uno solo y
// obligatorio, con hasta 2 decimales). Código 2 con argumentos inválidos (design.md de TK-03, D2).
// "Sin mandar ninguna petición": el simulador llega por REPLICA_URL a un servidor de la prueba que anota lo que recibe
// (apoyo/servidor.ts) y contesta 503 a todo. Al cobro se le pasa JWT_OTRA_TABLET firmado por la prueba (DP-132), para
// que no falte nada más que el argumento que se prueba.
// Control positivo (fuera del scenario): los mismos escenarios con argumentos válidos no terminan con 2 y sí mandan
// peticiones al servidor de la prueba; sin eso, hoy los seis pasarían con el "escenario desconocido" de TK-03.
// Cada test usa su propio archivo de registro en un directorio temporal.
import { rmSync } from 'node:fs';
import path from 'node:path';
import { jwtDelMozo2 } from './apoyo/jwt';
import { directorioTemporal, lineasDeTexto } from './apoyo/registro';
import { primeraLinea } from './apoyo/salida';
import { levantarServidorQueAnota } from './apoyo/servidor';
import type { ServidorQueAnota } from './apoyo/servidor';
import { correrSimulador } from './apoyo/simulador';

/** Cada caso inválido del scenario, con el argumento que tiene que nombrar la primera línea de stderr. */
const INVALIDOS: Array<{ caso: string; argumentos: string[]; nombra: RegExp }> = [
  { caso: 'esc-7 sin --invitado', argumentos: ['esc-7', '--mesa', '1', '--pedido', '3'], nombra: /--invitado/ },
  { caso: 'esc-7 sin --pedido', argumentos: ['esc-7', '--mesa', '1', '--invitado', 'abc'], nombra: /--pedido/ },
  { caso: 'esc-4 con --invitado inválido', argumentos: ['esc-4', '--mesa', '1', '--invitado', 'a@b'], nombra: /--invitado/ },
  {
    caso: 'cobro-otra-tablet sin monto',
    argumentos: ['cobro-otra-tablet', '--mesa', '1'],
    nombra: /--monto|--dejar-pagado|--dejar-saldo/,
  },
  {
    caso: 'cobro-otra-tablet con dos montos',
    argumentos: ['cobro-otra-tablet', '--mesa', '1', '--monto', '10', '--dejar-saldo', '0'],
    nombra: /--monto|--dejar-saldo/,
  },
  {
    caso: 'cobro-otra-tablet con tres decimales',
    argumentos: ['cobro-otra-tablet', '--mesa', '1', '--monto', '1.234'],
    nombra: /--monto/,
  },
];

/** Los mismos escenarios con argumentos válidos: tienen que pasar el análisis y mandar alguna petición. */
const VALIDOS: Array<{ caso: string; argumentos: string[] }> = [
  { caso: 'esc-7 válido', argumentos: ['esc-7', '--mesa', '1', '--invitado', 'abc', '--pedido', '3'] },
  { caso: 'esc-4 válido', argumentos: ['esc-4', '--mesa', '1', '--invitado', 'abc'] },
  { caso: 'cobro-otra-tablet válido', argumentos: ['cobro-otra-tablet', '--mesa', '1', '--monto', '1.23'] },
];

describe('Línea de comandos del simulador · TK-08', () => {
  let directorio = '';
  let servidor: ServidorQueAnota | undefined;

  beforeEach(async () => {
    directorio = directorioTemporal('registro-linea-de-comandos-tk08');
    servidor = await levantarServidorQueAnota();
  });

  afterEach(async () => {
    await servidor?.cerrar();
    rmSync(directorio, { recursive: true, force: true });
  });

  test('Argumentos inválidos de los escenarios de TK-08', async () => {
    const srv = servidor as ServidorQueAnota;
    const registro = path.join(directorio, 'turno.jsonl');
    const entorno = { REPLICA_URL: srv.url, JWT_OTRA_TABLET: jwtDelMozo2() };

    const resultados = [];
    for (const { caso, argumentos, nombra } of INVALIDOS) {
      const corrida = await correrSimulador([...argumentos, '--registro', registro], entorno);
      const primera = primeraLinea(corrida.stderr);
      resultados.push({ caso, codigo: corrida.codigo, nombraElArgumento: nombra.test(primera), primera });
    }

    // Las seis terminan con código 2, y la primera línea de stderr nombra el argumento que falta, sobra o es inválido.
    expect(resultados.map(({ caso, codigo, nombraElArgumento, primera }) => ({
      caso,
      codigo,
      nombraElArgumento,
      primera: nombraElArgumento ? undefined : primera,
    }))).toEqual(INVALIDOS.map(({ caso }) => ({ caso, codigo: 2, nombraElArgumento: true, primera: undefined })));
    // Sin mandar ninguna petición ni agregar ninguna línea al registro.
    expect(srv.recibidas).toEqual([]);
    expect(lineasDeTexto(registro)).toEqual([]);

    // Control positivo: con argumentos válidos, los mismos escenarios mandan peticiones (el servidor contesta 503, así
    // que terminan con 1, no con 2).
    for (const { caso, argumentos } of VALIDOS) {
      const antes = srv.recibidas.length;
      const corrida = await correrSimulador([...argumentos, '--registro', registro], entorno);
      expect({ caso, codigo: corrida.codigo, mandoPeticiones: srv.recibidas.length > antes }).toEqual({
        caso,
        codigo: 1,
        mandoPeticiones: true,
      });
    }
  });
});
