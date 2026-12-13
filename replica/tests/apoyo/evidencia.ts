// Change tk-08-simulador-ordenes · apoyo de las pruebas de seguridad: la evidencia de SEG-c1, SEG-c3 y SEG-c4 (DP-136).
// TK-13 (DP-163) le suma la de SEG-c2: el constructor recibe, al final y opcionales, la carpeta del ticket (por defecto
// `tk-08`) y el nombre del change (por defecto `tk-08-simulador-ordenes`), y `Metodo` suma `DELETE`. Lo de TK-08 no cambia.
// No cubre scenarios. Manda cada petición por HTTP y la anota, con su respuesta, en orden. Con EVIDENCIA_DIR definida y
// no vacía, `guardar()` escribe `${EVIDENCIA_DIR}/<carpeta>/<archivo>.md`; sin ella, no escribe nada (como en la CI).
// Todo texto con forma de JWT (`eyJ…`) se reemplaza por `[jwt]`, también el `access_token` de /auth/guest, y el
// encabezado Authorization se anota como `Bearer [jwt]`. Los emails y los tokens de mentira de MercadoPago quedan:
// son la evidencia de O4 y son sintéticos (PR-2, PR-3).
//
// Formato, que lee evidencia-tk08.test.ts:
//   ## Petición <n> · <MÉTODO> <ruta>
//   (Authorization y cuerpo)
//   ## Respuesta <n> · <código>
//   (cuerpo JSON)
import { mkdirSync, writeFileSync } from 'node:fs';
import path from 'node:path';
import request from 'supertest';
import { urlReplica } from './entorno';

export type Metodo = 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';

/** Cualquier texto con forma de JWT: empieza con `eyJ` y sigue con base64url y puntos. */
const FORMA_DE_JWT = /eyJ[A-Za-z0-9_\-.]*/g;

/** Reemplaza por `[jwt]` todo lo que tiene forma de JWT. */
export function sinJwt(texto: string): string {
  return texto.replace(FORMA_DE_JWT, '[jwt]');
}

/** El directorio de la evidencia, o `undefined` si EVIDENCIA_DIR no está definida o está vacía. */
export function directorioDeEvidencia(): string | undefined {
  const valor = process.env.EVIDENCIA_DIR;
  return valor !== undefined && valor !== '' ? valor : undefined;
}

const comoJson = (valor: unknown): string => sinJwt(JSON.stringify(valor, null, 2) ?? 'null');

export class Evidencia {
  private readonly bloques: string[] = [];
  private numero = 0;

  /**
   * `archivo` sin extensión (`seg-c1`); `titulo`, el del criterio; `carpeta`, la del ticket dentro de EVIDENCIA_DIR;
   * `change`, el nombre del change de OpenSpec que va en el encabezado.
   */
  constructor(
    private readonly archivo: string,
    private readonly titulo: string,
    private readonly carpeta: string = 'tk-08',
    private readonly change: string = 'tk-08-simulador-ordenes',
  ) {}

  /** Manda la petición, la anota con su respuesta y devuelve la respuesta. */
  async pedir(
    metodo: Metodo,
    ruta: string,
    opciones: { jwt?: string; cuerpo?: object } = {},
  ): Promise<request.Response> {
    this.numero += 1;
    const agente = request(urlReplica());
    let peticion: request.Test;
    switch (metodo) {
      case 'GET':
        peticion = agente.get(ruta);
        break;
      case 'POST':
        peticion = agente.post(ruta);
        break;
      case 'PUT':
        peticion = agente.put(ruta);
        break;
      case 'PATCH':
        peticion = agente.patch(ruta);
        break;
      case 'DELETE':
        peticion = agente.delete(ruta);
        break;
    }
    if (opciones.jwt !== undefined) {
      peticion = peticion.set('Authorization', `Bearer ${opciones.jwt}`);
    }
    if (opciones.cuerpo !== undefined) {
      peticion = peticion.send(opciones.cuerpo);
    }
    const respuesta = await peticion;

    const lineas = [`## Petición ${this.numero} · ${metodo} ${sinJwt(ruta)}`, ''];
    lineas.push(opciones.jwt !== undefined ? '- Authorization: `Bearer [jwt]`' : '- Sin `Authorization`');
    lineas.push('');
    if (opciones.cuerpo !== undefined) {
      lineas.push('```json', comoJson(opciones.cuerpo), '```');
    } else {
      lineas.push('Sin cuerpo.');
    }
    lineas.push('', `## Respuesta ${this.numero} · ${respuesta.status}`, '');
    lineas.push('```json', comoJson(respuesta.body), '```', '');
    this.bloques.push(lineas.join('\n'));
    return respuesta;
  }

  /** Anota algo que la prueba hace fuera de HTTP (por ejemplo, una fila sembrada en MySQL). */
  nota(texto: string): void {
    this.bloques.push(`> ${sinJwt(texto)}\n`);
  }

  /** Escribe el archivo si EVIDENCIA_DIR está definida; si no, no hace nada. */
  guardar(): void {
    const directorio = directorioDeEvidencia();
    if (directorio === undefined) {
      return;
    }
    const carpeta = path.join(directorio, this.carpeta);
    mkdirSync(carpeta, { recursive: true });
    const encabezado = [
      `# ${this.titulo}`,
      '',
      `Evidencia generada por \`replica/tests/seguridad/${this.archivo}.test.ts\` (change ${this.change}),`,
      'contra la réplica con sus datos iniciales. Cada JWT se reemplaza por `[jwt]`.',
      '',
    ].join('\n');
    writeFileSync(path.join(carpeta, `${this.archivo}.md`), sinJwt(`${encabezado}\n${this.bloques.join('\n')}`), 'utf8');
  }
}
