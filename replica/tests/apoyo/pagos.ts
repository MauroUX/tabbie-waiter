// Change tk-13-simulador-pagos · apoyo de las pruebas de contrato: las peticiones de T12 (`POST /table-sessions/:id/pay`),
// T13 (`DELETE /payments/in-person-requests/:requestId`) y `POST /payments/in-person-request`, y el restaurante propio
// de cada describe con su limpieza (MySQL y Redis). No cubre scenarios.
// Rutas, cuerpos y respuestas: DP-155 a DP-160 (design.md de TK-13, D1). Los valores (mesas, precios, montos) los pasa
// cada test a la vista; acá solo está el mecanismo.
import request from 'supertest';
import { abrirConexion, Sembrado } from './base';
import type { Conexion } from './base';
import { exigirEstado, exigirOpenApi, Invitados } from './comensal';
import type { Registro } from './comensal';
import { urlReplica } from './entorno';
import type { StreamDeEventos } from './eventos';
import { borrarLoQueCreoLaReplica } from './limpieza';
import { solicitudesDeCobro } from './mozo';
import { borrarSolicitudesDe, conectarRedis } from './redis';
import type { ClienteRedis } from './redis';
import { sembrarRestaurante } from './restaurante';
import type { RestauranteDePrueba } from './restaurante';

/** Las rutas de T12 y T13 en docs/api/openapi.yaml (DP-52). */
export const RUTA_OPENAPI_TK13 = {
  pagar: '/table-sessions/{id}/pay',
  eliminarSolicitud: '/payments/in-person-requests/{requestId}',
} as const;

/** T17: el evento de una solicitud nueva. */
export const EVENTO_SOLICITUD_DE_COBRO = 'in-person-payment-request';
/** El evento de una solicitud eliminada (C9, DP-160). */
export const EVENTO_SOLICITUD_ELIMINADA = 'in-person-payment-request-deleted';

function conJwt(peticion: request.Test, jwt: string | undefined): request.Test {
  return jwt === undefined ? peticion : peticion.set('Authorization', `Bearer ${jwt}`);
}

/** Saca las claves con valor `undefined`, para mandar un cuerpo sin ese campo. */
export function sinIndefinidos(cuerpo: Record<string, unknown>): Record<string, unknown> {
  return Object.fromEntries(Object.entries(cuerpo).filter(([, valor]) => valor !== undefined));
}

/** T12 · `POST /table-sessions/:id/pay` con el JWT dado (o sin JWT si es `undefined`). */
export function confirmarPago(jwt: string | undefined, sesionId: number | string, cuerpo: object): request.Test {
  return conJwt(request(urlReplica()).post(`/table-sessions/${sesionId}/pay`), jwt).send(cuerpo);
}

/** T13 · `DELETE /payments/in-person-requests/:requestId` con el JWT dado (o sin JWT si es `undefined`). */
export function eliminarSolicitud(jwt: string | undefined, requestId: string): request.Test {
  return conJwt(request(urlReplica()).delete(`/payments/in-person-requests/${requestId}`), jwt);
}

/** `POST /payments/in-person-request` con el JWT dado: la solicitud de cobro del comensal (ESC-5, ESC-6). */
export function pedirCobro(jwt: string, cuerpo: object): request.Test {
  return request(urlReplica()).post('/payments/in-person-request').set('Authorization', `Bearer ${jwt}`).send(cuerpo);
}

/** `POST /payments/in-person-request` que tiene que salir bien: exige 201, valida contra el OpenAPI y devuelve la solicitud. */
export async function pedirCobroOk(jwt: string, cuerpo: object): Promise<Registro> {
  const respuesta = await pedirCobro(jwt, cuerpo);
  exigirEstado('POST /payments/in-person-request', respuesta, 201);
  exigirOpenApi({ ruta: '/payments/in-person-request', metodo: 'post', codigo: 201 }, respuesta.body);
  return respuesta.body as Registro;
}

/** T06 que tiene que responder 200: devuelve las solicitudes del restaurante del JWT. */
export async function solicitudesOk(jwt: string): Promise<Registro[]> {
  const respuesta = await solicitudesDeCobro(jwt);
  exigirEstado('T06', respuesta, 200);
  return respuesta.body as Registro[];
}

/** Los ids de una lista de solicitudes, ordenados. */
export const idsOrdenados = (solicitudes: Registro[]): string[] => solicitudes.map((s) => String(s.id)).sort();

export interface ContextoDePagos {
  invitados: Invitados;
  /** Los streams que abre el test: se cierran al final. */
  streams: StreamDeEventos[];
  base(): Conexion;
  redis(): ClienteRedis;
  /** Para sembrar filas de más (otro mozo, un admin): `deshacer()` las borra al final. */
  sembrado(): Sembrado;
  restaurante(): RestauranteDePrueba;
  /** Otro restaurante con su mozo, sin mesas ni productos (O2, rechazos de T13). */
  otro(): RestauranteDePrueba;
}

/**
 * Siembra en el beforeAll del describe un restaurante con su mozo, sus mesas y sus productos, más otro restaurante con
 * su mozo, y lo borra todo en el afterAll: las solicitudes de los dos en Redis, lo que creó la réplica (sesiones,
 * pedidos, pagos e invitados) y lo sembrado.
 */
export function conRestaurante(etiqueta: string, opciones: { mesas: number[]; precios: string[] }): ContextoDePagos {
  const estado: {
    conexion?: Conexion;
    sembrado?: Sembrado;
    redis?: ClienteRedis;
    restaurante?: RestauranteDePrueba;
    otro?: RestauranteDePrueba;
  } = {};
  const invitados = new Invitados();
  const streams: StreamDeEventos[] = [];
  beforeAll(async () => {
    estado.conexion = await abrirConexion();
    estado.redis = await conectarRedis();
    estado.sembrado = new Sembrado(estado.conexion);
    estado.restaurante = await sembrarRestaurante(estado.sembrado, etiqueta, opciones);
    estado.otro = await sembrarRestaurante(estado.sembrado, `${etiqueta} Otro`, { mesas: [], precios: [] });
  });
  afterAll(async () => {
    streams.forEach((stream) => stream.cerrar());
    const restaurantes = [estado.restaurante?.id, estado.otro?.id].filter((id): id is string => id !== undefined);
    if (estado.redis) {
      await borrarSolicitudesDe(estado.redis, restaurantes);
      estado.redis.disconnect();
    }
    if (estado.conexion) {
      await borrarLoQueCreoLaReplica(estado.conexion, { restaurantes, emailsDeInvitados: invitados.emails });
    }
    await estado.sembrado?.deshacer();
    await estado.conexion?.end();
  });
  return {
    invitados,
    streams,
    base: (): Conexion => estado.conexion as Conexion,
    redis: (): ClienteRedis => estado.redis as ClienteRedis,
    sembrado: (): Sembrado => estado.sembrado as Sembrado,
    restaurante: (): RestauranteDePrueba => estado.restaurante as RestauranteDePrueba,
    otro: (): RestauranteDePrueba => estado.otro as RestauranteDePrueba,
  };
}
