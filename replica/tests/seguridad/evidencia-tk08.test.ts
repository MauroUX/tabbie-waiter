// Change tk-08-simulador-ordenes · spec contrato-replica · requirement
// "La evidencia de SEG-c1, SEG-c3 y SEG-c4 solo tiene datos sintéticos".
// Scenario: "La evidencia guardada no tiene JWT, contraseñas ni datos de fuera de los datos iniciales".
// Decisiones: DP-136 (la evidencia), PR-2 y PR-3 (datos sintéticos), DP-71 (marca de MercadoPago y emails).
// Lee los archivos VERSIONADOS del repo montado en REPO_PATH, no los que escribe la corrida: corre también en la CI y no
// depende del orden de la suite. El formato lo escribe apoyo/evidencia.ts:
//   "## Petición <n> · <MÉTODO> <ruta>" y "## Respuesta <n> · <código>", con el cuerpo en bloques ```json.
import { existsSync, readFileSync } from 'node:fs';
import path from 'node:path';
import { rutaRepo } from '../apoyo/entorno';

const ARCHIVOS = ['seg-c1', 'seg-c3', 'seg-c4'];
const CARPETA = 'docs/evidencias/tk-08';
const MARCA_DE_MENTIRA = 'FALSO-NO-ES-MERCADOPAGO-';

const PETICION = /^## Petición (\d+) · (GET|POST|PUT|PATCH|DELETE) (\/\S*)$/gm;
const RESPUESTA = /^## Respuesta (\d+) · (\d{3})$/gm;
const EMAIL = /[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}/g;
/** El valor de un campo de MercadoPago en el JSON: una cadena o null. */
const CAMPO_DE_MERCADOPAGO = /"(mercadoPagoToken|mercadoPagoRefreshToken)"\s*:\s*("(?:[^"\\]|\\.)*"|null)/g;
/** Prefijos de tokens reales de MercadoPago. */
const PREFIJOS_REALES = ['APP_USR-', 'TEST-'];

describe('La evidencia de SEG-c1, SEG-c3 y SEG-c4 solo tiene datos sintéticos', () => {
  test('La evidencia guardada no tiene JWT, contraseñas ni datos de fuera de los datos iniciales', () => {
    const repo = rutaRepo();
    for (const nombre of ARCHIVOS) {
      const ruta = path.join(repo, CARPETA, `${nombre}.md`);
      expect({ archivo: nombre, existe: existsSync(ruta) }).toEqual({ archivo: nombre, existe: true });
      const texto = readFileSync(ruta, 'utf8');

      // Cada petición (método y ruta, y su cuerpo) tiene su respuesta (código y cuerpo), con el mismo número.
      const peticiones = [...texto.matchAll(PETICION)].map((coincidencia) => Number(coincidencia[1]));
      const respuestas = [...texto.matchAll(RESPUESTA)].map((coincidencia) => Number(coincidencia[1]));
      expect({ archivo: nombre, alMenosUna: peticiones.length > 0 }).toEqual({ archivo: nombre, alMenosUna: true });
      expect({ archivo: nombre, respuestas }).toEqual({ archivo: nombre, respuestas: peticiones });
      expect({ archivo: nombre, bloquesJson: (texto.match(/```json/g) ?? []).length >= peticiones.length }).toEqual({
        archivo: nombre,
        bloquesJson: true,
      });

      // Donde iba un JWT dice [jwt], y no queda ningún eyJ….
      expect({ archivo: nombre, conJwtReemplazado: texto.includes('Bearer [jwt]'), conEyJ: texto.includes('eyJ') }).toEqual({
        archivo: nombre,
        conJwtReemplazado: true,
        conEyJ: false,
      });

      // Todos los emails son de example.com.
      const ajenos = (texto.match(EMAIL) ?? []).filter((email) => !email.endsWith('@example.com'));
      expect({ archivo: nombre, emailsAjenos: ajenos }).toEqual({ archivo: nombre, emailsAjenos: [] });

      // Todo token de MercadoPago que aparezca empieza con la marca, y no hay ninguno con forma real.
      const tokens = [...texto.matchAll(CAMPO_DE_MERCADOPAGO)]
        .map((coincidencia) => coincidencia[2])
        .filter((valor) => valor !== 'null')
        .map((valor) => JSON.parse(valor) as string);
      expect({ archivo: nombre, sinLaMarca: tokens.filter((token) => !token.startsWith(MARCA_DE_MENTIRA)) }).toEqual({
        archivo: nombre,
        sinLaMarca: [],
      });
      expect({
        archivo: nombre,
        conFormaReal: PREFIJOS_REALES.filter((prefijo) => texto.includes(`"${prefijo}`)),
      }).toEqual({ archivo: nombre, conFormaReal: [] });
    }

    // Control positivo: SEG-c4 es la evidencia de O4, así que trae al menos un token de mentira.
    const seg4 = readFileSync(path.join(repo, CARPETA, 'seg-c4.md'), 'utf8');
    expect(seg4.includes(MARCA_DE_MENTIRA)).toBe(true);
  });
});
