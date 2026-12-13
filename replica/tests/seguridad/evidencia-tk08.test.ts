// Change tk-08-simulador-ordenes, modificado por tk-13-simulador-pagos · spec contrato-replica · requirement
// "La evidencia de SEG-c1, SEG-c3 y SEG-c4 solo tiene datos sintéticos" (MODIFIED en TK-13: el nombre se conserva y
// suma SEG-c2).
// Scenario: "La evidencia guardada no tiene JWT, contraseñas ni datos de fuera de los datos iniciales".
// Decisiones: DP-136 (la evidencia de TK-08), DP-163 (la de SEG-c2, en docs/evidencias/tk-13/, con un control positivo
// propio), PR-2 y PR-3 (datos sintéticos), DP-71 (marca de MercadoPago y emails).
// Lee los archivos VERSIONADOS del repo montado en REPO_PATH, no los que escribe la corrida: corre también en la CI y no
// depende del orden de la suite. El formato lo escribe apoyo/evidencia.ts:
//   "## Petición <n> · <MÉTODO> <ruta>" y "## Respuesta <n> · <código>", con el cuerpo en bloques ```json.
// Controles positivos: SEG-c4 es la evidencia de O4 (trae al menos un token de mentira) y SEG-c2 la de O2 y dice quién
// cobró: trae al menos una respuesta 201 de POST /table-sessions/<id>/pay cuya nota inmediatamente anterior (la última
// línea "> " antes de su "## Petición") empieza con "> Con el JWT del invitado B", y una de
// POST /table-sessions/<id>/add-payment cuya nota inmediatamente anterior empieza con
// "> Con el JWT del mozo del restaurante 2". Las notas las escribe `Evidencia.nota` como una línea "> <texto>".
import { existsSync, readFileSync } from 'node:fs';
import path from 'node:path';
import { rutaRepo } from '../apoyo/entorno';

const ARCHIVOS: Array<{ carpeta: string; nombre: string }> = [
  { carpeta: 'docs/evidencias/tk-08', nombre: 'seg-c1' },
  { carpeta: 'docs/evidencias/tk-08', nombre: 'seg-c3' },
  { carpeta: 'docs/evidencias/tk-08', nombre: 'seg-c4' },
  { carpeta: 'docs/evidencias/tk-13', nombre: 'seg-c2' },
];
const MARCA_DE_MENTIRA = 'FALSO-NO-ES-MERCADOPAGO-';

const PETICION = /^## Petición (\d+) · (GET|POST|PUT|PATCH|DELETE) (\/\S*)$/gm;
const RESPUESTA = /^## Respuesta (\d+) · (\d{3})$/gm;
const EMAIL = /[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}/g;
/** El valor de un campo de MercadoPago en el JSON: una cadena o null. */
const CAMPO_DE_MERCADOPAGO = /"(mercadoPagoToken|mercadoPagoRefreshToken)"\s*:\s*("(?:[^"\\]|\\.)*"|null)/g;
/** Prefijos de tokens reales de MercadoPago. */
const PREFIJOS_REALES = ['APP_USR-', 'TEST-'];
/** La ruta de T12 con un id de sesión. */
const RUTA_DE_PAY = /^\/table-sessions\/\d+\/pay$/;
/** La ruta de T11 con un id de sesión. */
const RUTA_DE_ADD_PAYMENT = /^\/table-sessions\/\d+\/add-payment$/;
/** Una nota de apoyo/evidencia.ts: una línea que empieza con "> ". */
const NOTA = /^> .*$/gm;
const NOTA_DEL_INVITADO_B = '> Con el JWT del invitado B';
const NOTA_DEL_MOZO_DEL_RESTAURANTE_2 = '> Con el JWT del mozo del restaurante 2';

/**
 * Las peticiones POST de `texto` cuya ruta cumple `ruta`, cada una con el código de su respuesta (por número) y la última
 * nota que aparece antes de su encabezado "## Petición", o `undefined` si no hay ninguna antes.
 */
function postsConSuNota(texto: string, ruta: RegExp): Array<{ codigo: number | undefined; nota: string | undefined }> {
  const codigos = new Map(
    [...texto.matchAll(RESPUESTA)].map((coincidencia) => [Number(coincidencia[1]), Number(coincidencia[2])]),
  );
  const notas = [...texto.matchAll(NOTA)].map((coincidencia) => ({
    posicion: coincidencia.index ?? 0,
    texto: coincidencia[0],
  }));
  return [...texto.matchAll(PETICION)]
    .filter((coincidencia) => coincidencia[2] === 'POST' && ruta.test(coincidencia[3]))
    .map((coincidencia) => {
      const posicion = coincidencia.index ?? 0;
      const anteriores = notas.filter((nota) => nota.posicion < posicion);
      return {
        codigo: codigos.get(Number(coincidencia[1])),
        nota: anteriores.length > 0 ? anteriores[anteriores.length - 1].texto : undefined,
      };
    });
}

describe('La evidencia de SEG-c1, SEG-c3 y SEG-c4 solo tiene datos sintéticos', () => {
  test('La evidencia guardada no tiene JWT, contraseñas ni datos de fuera de los datos iniciales', () => {
    const repo = rutaRepo();
    for (const { carpeta, nombre } of ARCHIVOS) {
      const archivo = `${carpeta}/${nombre}.md`;
      const ruta = path.join(repo, carpeta, `${nombre}.md`);
      expect({ archivo, existe: existsSync(ruta) }).toEqual({ archivo, existe: true });
      const texto = readFileSync(ruta, 'utf8');

      // Cada petición (método y ruta, y su cuerpo) tiene su respuesta (código y cuerpo), con el mismo número.
      const peticiones = [...texto.matchAll(PETICION)].map((coincidencia) => Number(coincidencia[1]));
      const respuestas = [...texto.matchAll(RESPUESTA)].map((coincidencia) => Number(coincidencia[1]));
      expect({ archivo, alMenosUna: peticiones.length > 0 }).toEqual({ archivo, alMenosUna: true });
      expect({ archivo, respuestas }).toEqual({ archivo, respuestas: peticiones });
      expect({ archivo, bloquesJson: (texto.match(/```json/g) ?? []).length >= peticiones.length }).toEqual({
        archivo,
        bloquesJson: true,
      });

      // Donde iba un JWT dice [jwt], y no queda ningún eyJ….
      expect({ archivo, conJwtReemplazado: texto.includes('Bearer [jwt]'), conEyJ: texto.includes('eyJ') }).toEqual({
        archivo,
        conJwtReemplazado: true,
        conEyJ: false,
      });

      // Todos los emails son de example.com.
      const ajenos = (texto.match(EMAIL) ?? []).filter((email) => !email.endsWith('@example.com'));
      expect({ archivo, emailsAjenos: ajenos }).toEqual({ archivo, emailsAjenos: [] });

      // Todo token de MercadoPago que aparezca empieza con la marca, y no hay ninguno con forma real.
      const tokens = [...texto.matchAll(CAMPO_DE_MERCADOPAGO)]
        .map((coincidencia) => coincidencia[2])
        .filter((valor) => valor !== 'null')
        .map((valor) => JSON.parse(valor) as string);
      expect({ archivo, sinLaMarca: tokens.filter((token) => !token.startsWith(MARCA_DE_MENTIRA)) }).toEqual({
        archivo,
        sinLaMarca: [],
      });
      expect({
        archivo,
        conFormaReal: PREFIJOS_REALES.filter((prefijo) => texto.includes(`"${prefijo}`)),
      }).toEqual({ archivo, conFormaReal: [] });
    }

    // Control positivo: SEG-c4 es la evidencia de O4, así que trae al menos un token de mentira.
    const seg4 = readFileSync(path.join(repo, 'docs/evidencias/tk-08', 'seg-c4.md'), 'utf8');
    expect(seg4.includes(MARCA_DE_MENTIRA)).toBe(true);

    // Control positivo: SEG-c2 es la evidencia de O2 y dice quién cobró. Trae al menos un POST /table-sessions/<id>/pay
    // con respuesta 201 cuya nota inmediatamente anterior es la del JWT del invitado B, y al menos un
    // POST /table-sessions/<id>/add-payment con respuesta 201 cuya nota inmediatamente anterior es la del JWT del mozo del
    // restaurante 2.
    const seg2 = readFileSync(path.join(repo, 'docs/evidencias/tk-13', 'seg-c2.md'), 'utf8');
    const payDelInvitadoB = postsConSuNota(seg2, RUTA_DE_PAY).some(
      ({ codigo, nota }) => codigo === 201 && nota !== undefined && nota.startsWith(NOTA_DEL_INVITADO_B),
    );
    const addPaymentDelMozoR2 = postsConSuNota(seg2, RUTA_DE_ADD_PAYMENT).some(
      ({ codigo, nota }) => codigo === 201 && nota !== undefined && nota.startsWith(NOTA_DEL_MOZO_DEL_RESTAURANTE_2),
    );
    expect({
      'POST /table-sessions/<id>/pay con 201 tras la nota del invitado B': payDelInvitadoB,
      'POST /table-sessions/<id>/add-payment con 201 tras la nota del mozo del restaurante 2': addPaymentDelMozoR2,
    }).toEqual({
      'POST /table-sessions/<id>/pay con 201 tras la nota del invitado B': true,
      'POST /table-sessions/<id>/add-payment con 201 tras la nota del mozo del restaurante 2': true,
    });
  });
});
