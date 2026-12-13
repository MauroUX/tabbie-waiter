// Change tk-13-simulador-pagos · spec simulador-comensales · requirement "Cada escenario se corre desde la línea de
// comandos con sus parámetros" · scenario "Argumentos inválidos de los escenarios de TK-13".
// Decisiones: DP-161 (ESC-6 con las opciones de ESC-5: --monto obligatorio, --metodo de los valores de ESC-5), DP-162
// (eliminar-otra-tablet acepta solo --mesa, obligatoria, y --solicitud, de 1 a 128 letras, números o guiones: actúa sobre
// el restaurante del segundo mozo y no acepta --restaurante; cerrar-otra-tablet acepta solo --mesa y --restaurante).
// Código 2 con argumentos inválidos (design.md de TK-03, D2).
// "Sin mandar ninguna petición": el simulador llega por REPLICA_URL a un servidor de la prueba que anota lo que recibe
// (apoyo/servidor.ts) y contesta 503 a todo. A las acciones del mozo se les pasa JWT_OTRA_TABLET firmado por la prueba
// (DP-132), para que no falte nada más que el argumento que se prueba.
// Control positivo (fuera del scenario): los mismos escenarios con argumentos válidos no terminan con 2 y sí mandan
// peticiones al servidor de la prueba; sin eso, los casos podrían terminar con 2 por un "escenario desconocido".
// El test usa su propio archivo de registro en un directorio temporal.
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
  { caso: 'esc-6 sin --monto', argumentos: ['esc-6', '--mesa', '1'], nombra: /--monto/ },
  {
    caso: 'esc-6 con --metodo Tarjeta',
    argumentos: ['esc-6', '--mesa', '1', '--monto', '100', '--metodo', 'Tarjeta'],
    nombra: /--metodo/,
  },
  {
    caso: 'eliminar-otra-tablet sin --mesa',
    argumentos: ['eliminar-otra-tablet', '--solicitud', '3f0c'],
    nombra: /--mesa/,
  },
  {
    caso: 'eliminar-otra-tablet con --solicitud inválida',
    argumentos: ['eliminar-otra-tablet', '--mesa', '1', '--solicitud', 'a b'],
    nombra: /--solicitud/,
  },
  {
    caso: 'cerrar-otra-tablet con --monto',
    argumentos: ['cerrar-otra-tablet', '--mesa', '1', '--monto', '10'],
    nombra: /--monto/,
  },
  {
    caso: 'eliminar-otra-tablet con --restaurante',
    argumentos: ['eliminar-otra-tablet', '--mesa', '1', '--restaurante', '22222222-2222-4222-8222-222222222222'],
    nombra: /--restaurante/,
  },
];

/** Los mismos escenarios con argumentos válidos: tienen que pasar el análisis y mandar alguna petición. */
const VALIDOS: Array<{ caso: string; argumentos: string[] }> = [
  { caso: 'esc-6 válido', argumentos: ['esc-6', '--mesa', '1', '--monto', '100'] },
  { caso: 'eliminar-otra-tablet válido', argumentos: ['eliminar-otra-tablet', '--mesa', '1', '--solicitud', '3f0c'] },
  { caso: 'cerrar-otra-tablet válido', argumentos: ['cerrar-otra-tablet', '--mesa', '1'] },
];

describe('Línea de comandos del simulador · TK-13', () => {
  let directorio = '';
  let servidor: ServidorQueAnota | undefined;

  beforeEach(async () => {
    directorio = directorioTemporal('registro-linea-de-comandos-tk13');
    servidor = await levantarServidorQueAnota();
  });

  afterEach(async () => {
    await servidor?.cerrar();
    rmSync(directorio, { recursive: true, force: true });
  });

  test('Argumentos inválidos de los escenarios de TK-13', async () => {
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
    expect(
      resultados.map(({ caso, codigo, nombraElArgumento, primera }) => ({
        caso,
        codigo,
        nombraElArgumento,
        primera: nombraElArgumento ? undefined : primera,
      })),
    ).toEqual(INVALIDOS.map(({ caso }) => ({ caso, codigo: 2, nombraElArgumento: true, primera: undefined })));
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
