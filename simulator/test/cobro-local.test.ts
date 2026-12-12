// Change tk-08-simulador-ordenes · spec simulador-comensales · requirement "El segundo mozo inicia sesión con su cuenta
// de Firebase, sin dejar secretos en la salida" · scenario "Local · el cobro de otra tablet con la cuenta real del
// segundo mozo".
// Local (DP-43): corre solo con PRUEBAS_LOCALES=1, contra la réplica con local.env (USE_FIREBASE activada) y sus datos
// iniciales recién cargados, con FIREBASE_WEB_API_KEY y CONTRASENA_MOZO2_R1 en el entorno. Se corre sola: usa la mesa 1
// del restaurante 1, que la suite entera ocupa (apoyo/orden-de-archivos.js la deja al final).
// Decisiones: DP-132 (sin JWT_OTRA_TABLET: Firebase y T01; nada de JWT, ID token, contraseña, API key ni `?key=` en la
// salida ni en el registro), DP-134 (el cobro y las líneas del mozo).
// Ningún secreto entra en un mensaje de aserción: se comparan booleanos. La contraseña equivocada se genera en el momento
// y se pasa solo al proceso hijo.
import { randomUUID } from 'node:crypto';
import { readFileSync, rmSync } from 'node:fs';
import path from 'node:path';
import { jwtDelMozo1 } from './apoyo/jwt';
import { mesaNumero, mesasOcupadas } from './apoyo/replica';
import type { Registro } from './apoyo/replica';
import {
  directorioTemporal,
  leerLineasConMozo,
  lineasDeTexto,
  METODO_DE_FIREBASE,
  PETICION_TK08,
} from './apoyo/registro';
import { exigirCodigo } from './apoyo/salida';
import { correrSimulador } from './apoyo/simulador';

const pruebasLocales = process.env.PRUEBAS_LOCALES === '1';
const describirSiLocal = pruebasLocales ? describe : describe.skip;

const VARIABLES = ['CONTRASENA_MOZO2_R1', 'FIREBASE_WEB_API_KEY'];

/** Si el texto tiene algo que no puede salir; solo booleanos, nunca los valores. */
function secretosEn(texto: string, contrasena: string, claveDeApi: string): Record<string, boolean> {
  return {
    jwt: /eyJ/.test(texto),
    contrasena: contrasena !== '' && texto.includes(contrasena),
    claveDeApi: claveDeApi !== '' && texto.includes(claveDeApi),
    urlConClave: texto.includes('?key='),
  };
}

const SIN_SECRETOS = { jwt: false, contrasena: false, claveDeApi: false, urlConClave: false };

describirSiLocal('El segundo mozo inicia sesión con su cuenta de Firebase (local)', () => {
  const directorio = directorioTemporal('registro-cobro-local');
  const registro = path.join(directorio, 'turno.jsonl');

  afterAll(() => {
    rmSync(directorio, { recursive: true, force: true });
  });

  test('Local · el cobro de otra tablet con la cuenta real del segundo mozo', async () => {
    // Solo los nombres de las variables que faltan, nunca sus valores.
    expect({ faltan: VARIABLES.filter((nombre) => !process.env[nombre]) }).toEqual({ faltan: [] });
    const contrasena = process.env.CONTRASENA_MOZO2_R1 as string;
    const claveDeApi = process.env.FIREBASE_WEB_API_KEY as string;

    // Dado: la mesa 1 del restaurante 1 ocupada con esc-2.
    expect((await mesasOcupadas(jwtDelMozo1())).map((m) => m.number)).not.toContain(1);
    const esc2 = await correrSimulador(['esc-2', '--mesa', '1', '--registro', registro]);
    exigirCodigo('esc-2 --mesa 1', esc2, 0);

    // Sin JWT_OTRA_TABLET: inicia sesión con Firebase y T01.
    const desde = lineasDeTexto(registro).length;
    const cobro = await correrSimulador(['cobro-otra-tablet', '--mesa', '1', '--monto', '100', '--registro', registro], {
      JWT_OTRA_TABLET: undefined,
    });

    expect({ codigo: cobro.codigo }).toEqual({ codigo: 0 });
    const sesion = mesaNumero(await mesasOcupadas(jwtDelMozo1()), 1).activeSession as Registro;
    expect(sesion.amountPaid).toBe('100.00');
    // El registro tiene las líneas de Firebase, T01, T05 y T11 con mozo {userId: 2}.
    const lineas = leerLineasConMozo(lineasDeTexto(registro).slice(desde));
    const peticiones = lineas.map(({ peticion, mozo }) => ({
      firebase: peticion.includes(METODO_DE_FIREBASE),
      peticion: peticion.includes(METODO_DE_FIREBASE) ? undefined : peticion,
      mozo: mozo ?? null,
    }));
    for (const esperada of [
      { firebase: true, peticion: undefined },
      { firebase: false, peticion: PETICION_TK08.iniciarSesion },
      { firebase: false, peticion: PETICION_TK08.mesasActivas },
      { firebase: false, peticion: PETICION_TK08.cobroManual },
    ]) {
      expect(peticiones).toContainEqual({ ...esperada, mozo: { userId: 2 } });
    }
    // stdout, stderr y el registro no tienen ningún JWT, la contraseña ni la API key.
    const textoDelRegistro = readFileSync(registro, 'utf8');
    expect({
      stdout: secretosEn(cobro.stdout, contrasena, claveDeApi),
      stderr: secretosEn(cobro.stderr, contrasena, claveDeApi),
      registro: secretosEn(textoDelRegistro, contrasena, claveDeApi),
    }).toEqual({ stdout: SIN_SECRETOS, stderr: SIN_SECRETOS, registro: SIN_SECRETOS });

    // Otra vez, con una contraseña equivocada.
    const equivocada = `contrasena-equivocada-${randomUUID()}`;
    const desdeOtra = lineasDeTexto(registro).length;
    const fallida = await correrSimulador(
      ['cobro-otra-tablet', '--mesa', '1', '--monto', '100', '--registro', registro],
      { JWT_OTRA_TABLET: undefined, CONTRASENA_MOZO2_R1: equivocada },
    );

    // Código 1, con un mensaje que nombra el método de Firebase y su código, sin secretos, y sin T01 ni T11.
    expect({ codigo: fallida.codigo }).toEqual({ codigo: 1 });
    expect({
      nombraElMetodo: fallida.stderr.includes('signInWithPassword'),
      nombraElCodigo: /\b[A-Z][A-Z_]{5,}\b/.test(fallida.stderr),
    }).toEqual({ nombraElMetodo: true, nombraElCodigo: true });
    const nuevas = lineasDeTexto(registro).slice(desdeOtra);
    expect({
      stdout: secretosEn(fallida.stdout, equivocada, claveDeApi),
      stderr: secretosEn(fallida.stderr, equivocada, claveDeApi),
      registro: secretosEn(nuevas.join('\n'), equivocada, claveDeApi),
    }).toEqual({ stdout: SIN_SECRETOS, stderr: SIN_SECRETOS, registro: SIN_SECRETOS });
    const peticionesFallidas = leerLineasConMozo(nuevas).map(({ peticion }) => peticion);
    expect({
      conT01: peticionesFallidas.includes(PETICION_TK08.iniciarSesion),
      conT11: peticionesFallidas.includes(PETICION_TK08.cobroManual),
    }).toEqual({ conT01: false, conT11: false });
    expect((mesaNumero(await mesasOcupadas(jwtDelMozo1()), 1).activeSession as Registro).amountPaid).toBe('100.00');
  });
});
