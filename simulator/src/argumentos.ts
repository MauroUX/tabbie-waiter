// Argumentos de la línea de comandos del simulador (design D2). Un escenario por corrida, con sus parámetros.
// Un argumento inválido es un `ErrorDeArgumentos`: la línea de comandos lo muestra con el uso y sale con 2,
// sin mandar ninguna petición ni escribir el registro.
import { parseArgs } from 'node:util';

export const ESCENARIOS = ['esc-1', 'esc-2', 'esc-4', 'esc-5', 'esc-6', 'esc-7', 'cobro-otra-tablet', 'eliminar-otra-tablet', 'cerrar-otra-tablet', 'confirmar-otra-tablet'] as const;
export type Escenario = (typeof ESCENARIOS)[number];

export const METODOS_DE_COBRO = ['POS', 'Cash'] as const;
export type MetodoDeCobro = (typeof METODOS_DE_COBRO)[number];

/** El restaurante 1 de los datos iniciales (DP-70). */
export const RESTAURANTE_POR_DEFECTO = '11111111-1111-4111-8111-111111111111';

export class ErrorDeArgumentos extends Error {
  constructor(message: string) {
    super(message);
    this.name = 'ErrorDeArgumentos';
  }
}

export interface ProductoPedido {
  productId: number;
  quantity: number;
}

interface Comunes {
  restauranteId: string;
  mesa: number;
  /** Ruta del registro del turno; `undefined` usa el nombre por defecto del día. */
  registro: string | undefined;
  replicaUrl: string;
}

/** Cómo se calcula el monto del cobro de otra tablet (DP-134), en centavos. */
export type MontoDelCobro =
  | { tipo: 'monto'; centavos: number }
  | { tipo: 'dejar-pagado'; centavos: number }
  | { tipo: 'dejar-saldo'; centavos: number };

export type Argumentos =
  | ({ escenario: 'esc-1'; comensales: number } & Comunes)
  | ({ escenario: 'esc-2'; pedidos: number; productos: ProductoPedido[]; invitado: string | undefined } & Comunes)
  | ({ escenario: 'esc-4'; invitado: string | undefined } & Comunes)
  | ({ escenario: 'esc-7'; invitado: string; pedido: number; motivo: string | undefined } & Comunes)
  | ({ escenario: 'cobro-otra-tablet'; cobro: MontoDelCobro } & Comunes)
  | ({ escenario: 'eliminar-otra-tablet'; solicitud: string | undefined } & Comunes)
  | ({ escenario: 'confirmar-otra-tablet'; solicitud: string | undefined } & Comunes)
  | ({ escenario: 'cerrar-otra-tablet' } & Comunes)
  | ({
      // esc-6 es esc-5 con `userId: "guest"` en la solicitud (DP-161).
      escenario: 'esc-5' | 'esc-6';
      invitado: string | undefined;
      monto: number;
      propina: number;
      metodo: MetodoDeCobro;
      pedidosCubiertos: number[];
      lineasCubiertas: number[];
    } & Comunes);

export const USO = `Uso:
  simulador esc-1 --mesa <n> [--restaurante <uuid>] [--comensales <n>]
  simulador esc-2 --mesa <n> [--restaurante <uuid>] [--pedidos <n>] [--productos <id>[x<cantidad>],...] [--invitado <guestId>]
  simulador esc-4 --mesa <n> [--restaurante <uuid>] [--invitado <guestId>]
  simulador esc-5 --mesa <n> --monto <n> [--restaurante <uuid>] [--propina <n>] [--metodo POS|Cash]
                  [--pedidos-cubiertos <id>,...] [--lineas-cubiertas <id>,...] [--invitado <guestId>]
  simulador esc-7 --mesa <n> --invitado <guestId> --pedido <id> [--restaurante <uuid>] [--motivo <texto>]
  simulador cobro-otra-tablet --mesa <n> (--monto <n> | --dejar-pagado <n> | --dejar-saldo <n>) [--restaurante <uuid>]
                  (montos con hasta 2 decimales; el segundo mozo sale de JWT_OTRA_TABLET o de Firebase, DP-132)
  simulador esc-6 --mesa <n> --monto <n> [las opciones de esc-5]   (la solicitud va con userId "guest", C11)
  simulador eliminar-otra-tablet --mesa <n> [--solicitud <id>]
                  (sin --solicitud, elimina la única solicitud de la mesa; con ella, comprueba que sea de --mesa;
                  el segundo mozo, como en cobro-otra-tablet)
  simulador confirmar-otra-tablet --mesa <n> [--solicitud <id>]
                  (confirma con T12 una solicitud de cobro, DP-213; sin --solicitud, la única de la mesa; con ella, comprueba
                  que sea de --mesa y que tenga comensal; el segundo mozo, como en cobro-otra-tablet)
  simulador cerrar-otra-tablet --mesa <n> [--restaurante <uuid>]
  comunes: [--registro <ruta>] [--replica <url>]   (sin --replica usa REPLICA_URL)`;

type Opciones = Record<string, { type: 'string' }>;

const COMUNES: Opciones = {
  mesa: { type: 'string' },
  restaurante: { type: 'string' },
  registro: { type: 'string' },
  replica: { type: 'string' },
};

const OPCIONES_DE_ESC_5: Opciones = {
  ...COMUNES,
  invitado: { type: 'string' },
  monto: { type: 'string' },
  propina: { type: 'string' },
  metodo: { type: 'string' },
  'pedidos-cubiertos': { type: 'string' },
  'lineas-cubiertas': { type: 'string' },
};

const OPCIONES_DE: Record<Escenario, Opciones> = {
  'esc-1': { ...COMUNES, comensales: { type: 'string' } },
  'esc-2': { ...COMUNES, pedidos: { type: 'string' }, productos: { type: 'string' }, invitado: { type: 'string' } },
  'esc-4': { ...COMUNES, invitado: { type: 'string' } },
  'esc-7': { ...COMUNES, invitado: { type: 'string' }, pedido: { type: 'string' }, motivo: { type: 'string' } },
  'cobro-otra-tablet': {
    ...COMUNES,
    monto: { type: 'string' },
    'dejar-pagado': { type: 'string' },
    'dejar-saldo': { type: 'string' },
  },
  'esc-5': OPCIONES_DE_ESC_5,
  'esc-6': OPCIONES_DE_ESC_5,
  'eliminar-otra-tablet': { ...COMUNES, solicitud: { type: 'string' } },
  'confirmar-otra-tablet': { ...COMUNES, solicitud: { type: 'string' } },
  'cerrar-otra-tablet': { ...COMUNES },
};

/** El formato de `guestId` de `/auth/guest` (DP-73). */
const GUEST_ID = /^[A-Za-z0-9-]{1,64}$/;

function guestId(texto: string): string {
  if (!GUEST_ID.test(texto)) {
    throw new ErrorDeArgumentos(`--invitado tiene que tener de 1 a 64 letras, números o guiones (recibió "${texto}")`);
  }
  return texto;
}

/** Un importe con hasta 2 decimales, en centavos. */
function centavos(nombre: string, texto: string): number {
  if (!/^\d{1,10}(\.\d{1,2})?$/.test(texto)) {
    throw new ErrorDeArgumentos(`--${nombre} tiene que ser un importe con hasta 2 decimales (recibió "${texto}")`);
  }
  const [enteros, decimales = ''] = texto.split('.');
  return Number(enteros) * 100 + Number(decimales.padEnd(2, '0'));
}

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

function entero(nombre: string, texto: string, minimo: number): number {
  if (!/^\d+$/.test(texto) || !Number.isSafeInteger(Number(texto)) || Number(texto) < minimo) {
    throw new ErrorDeArgumentos(`--${nombre} tiene que ser un entero mayor o igual a ${minimo} (recibió "${texto}")`);
  }
  return Number(texto);
}

function listaDeEnteros(nombre: string, texto: string): number[] {
  return texto.split(',').map((parte) => entero(nombre, parte.trim(), 1));
}

function productos(texto: string): ProductoPedido[] {
  return texto.split(',').map((parte) => {
    const m = /^(\d+)(?:x(\d+))?$/.exec(parte.trim());
    if (m === null) {
      throw new ErrorDeArgumentos(`--productos tiene que ser <id>[x<cantidad>],... (recibió "${parte}")`);
    }
    return { productId: entero('productos', m[1], 1), quantity: m[2] === undefined ? 1 : entero('productos', m[2], 1) };
  });
}

/** Valida `argv` (sin `node` ni el script) y devuelve los argumentos del escenario, o lanza `ErrorDeArgumentos`. */
export function leerArgumentos(argv: string[], entorno: Record<string, string | undefined>): Argumentos {
  const [nombre, ...resto] = argv;
  if (nombre === undefined) {
    throw new ErrorDeArgumentos(`falta el escenario (${ESCENARIOS.join(', ')})`);
  }
  if (!(ESCENARIOS as readonly string[]).includes(nombre)) {
    throw new ErrorDeArgumentos(`el escenario "${nombre}" no existe (${ESCENARIOS.join(', ')})`);
  }
  const escenario = nombre as Escenario;

  let valores: Record<string, string | undefined>;
  try {
    valores = parseArgs({ args: resto, options: OPCIONES_DE[escenario], allowPositionals: false, strict: true })
      .values as Record<string, string | undefined>;
  } catch (error) {
    throw new ErrorDeArgumentos(`${(error as Error).message} (en ${escenario})`);
  }

  if (valores.mesa === undefined) {
    throw new ErrorDeArgumentos('falta --mesa');
  }
  const restauranteId = valores.restaurante ?? RESTAURANTE_POR_DEFECTO;
  if (!UUID.test(restauranteId)) {
    throw new ErrorDeArgumentos(`--restaurante tiene que ser un uuid (recibió "${restauranteId}")`);
  }
  const replicaUrl = (valores.replica ?? entorno.REPLICA_URL ?? '').trim();
  if (replicaUrl === '') {
    throw new ErrorDeArgumentos('falta la réplica: pasá --replica <url> o definí REPLICA_URL');
  }
  try {
    const url = new URL(replicaUrl);
    if (url.protocol !== 'http:' && url.protocol !== 'https:') {
      throw new Error('protocolo');
    }
  } catch {
    throw new ErrorDeArgumentos('--replica (o REPLICA_URL) tiene que ser una URL http o https');
  }
  const comunes: Comunes = {
    restauranteId,
    mesa: entero('mesa', valores.mesa, 1),
    registro: valores.registro,
    replicaUrl: replicaUrl.replace(/\/+$/, ''),
  };

  if (escenario === 'esc-1') {
    return { escenario, ...comunes, comensales: entero('comensales', valores.comensales ?? '1', 1) };
  }
  if (escenario === 'esc-2') {
    return {
      escenario,
      ...comunes,
      pedidos: entero('pedidos', valores.pedidos ?? '1', 1),
      productos: productos(valores.productos ?? '1'),
      invitado: valores.invitado === undefined ? undefined : guestId(valores.invitado),
    };
  }
  if (escenario === 'esc-4') {
    return { escenario, ...comunes, invitado: valores.invitado === undefined ? undefined : guestId(valores.invitado) };
  }
  if (escenario === 'esc-7') {
    if (valores.invitado === undefined) {
      throw new ErrorDeArgumentos('falta --invitado: esc-7 cancela como un comensal de la sesión del pedido');
    }
    if (valores.pedido === undefined) {
      throw new ErrorDeArgumentos('falta --pedido');
    }
    return {
      escenario,
      ...comunes,
      invitado: guestId(valores.invitado),
      pedido: entero('pedido', valores.pedido, 1),
      motivo: valores.motivo,
    };
  }
  if (escenario === 'cobro-otra-tablet') {
    const dados = (['monto', 'dejar-pagado', 'dejar-saldo'] as const).filter((nombreDelMonto) => valores[nombreDelMonto] !== undefined);
    if (dados.length !== 1) {
      throw new ErrorDeArgumentos(
        dados.length === 0
          ? 'falta el monto: pasá uno solo de --monto, --dejar-pagado o --dejar-saldo'
          : `los montos se excluyen: pasá uno solo de --monto, --dejar-pagado o --dejar-saldo (recibió ${dados.map((d) => `--${d}`).join(' y ')})`,
      );
    }
    const [tipo] = dados;
    return { escenario, ...comunes, cobro: { tipo, centavos: centavos(tipo, valores[tipo] as string) } };
  }
  if (escenario === 'cerrar-otra-tablet') {
    return { escenario, ...comunes };
  }
  if (escenario === 'eliminar-otra-tablet' || escenario === 'confirmar-otra-tablet') {
    if (valores.restaurante !== undefined) {
      throw new ErrorDeArgumentos(
        escenario === 'eliminar-otra-tablet'
          ? '--restaurante no se acepta en eliminar-otra-tablet: T13 elimina la solicitud del restaurante del mozo (DP-159)'
          : '--restaurante no se acepta en confirmar-otra-tablet: T12 confirma la solicitud del restaurante del mozo (DP-213)',
      );
    }
    if (valores.solicitud !== undefined && !/^[A-Za-z0-9-]{1,128}$/.test(valores.solicitud)) {
      throw new ErrorDeArgumentos(
        `--solicitud tiene que tener de 1 a 128 letras, números o guiones (recibió "${valores.solicitud}")`,
      );
    }
    return { escenario, ...comunes, solicitud: valores.solicitud };
  }
  if (valores.monto === undefined) {
    throw new ErrorDeArgumentos('falta --monto');
  }
  const metodo = valores.metodo ?? 'POS';
  if (!(METODOS_DE_COBRO as readonly string[]).includes(metodo)) {
    throw new ErrorDeArgumentos(`--metodo tiene que ser POS o Cash (recibió "${metodo}")`);
  }
  return {
    escenario: escenario as 'esc-5' | 'esc-6',
    ...comunes,
    invitado: valores.invitado === undefined ? undefined : guestId(valores.invitado),
    monto: entero('monto', valores.monto, 1),
    propina: entero('propina', valores.propina ?? '0', 0),
    metodo: metodo as MetodoDeCobro,
    pedidosCubiertos: valores['pedidos-cubiertos'] === undefined ? [] : listaDeEnteros('pedidos-cubiertos', valores['pedidos-cubiertos']),
    lineasCubiertas: valores['lineas-cubiertas'] === undefined ? [] : listaDeEnteros('lineas-cubiertas', valores['lineas-cubiertas']),
  };
}
