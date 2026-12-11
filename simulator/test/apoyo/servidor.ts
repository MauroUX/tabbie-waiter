// Change tk-08-simulador-ordenes · apoyo de las pruebas del simulador: un servidor HTTP de la prueba que anota cada
// petición que recibe y contesta 503 a todas. No cubre scenarios.
// Lo usan las pruebas de la línea de comandos: el simulador llega a él por REPLICA_URL (la variable de la que sale
// `--replica`, design.md de TK-03, D2), y la prueba ve si mandó alguna petición. Escucha solo en 127.0.0.1.
import http from 'node:http';
import type { AddressInfo } from 'node:net';

export interface PeticionRecibida {
  metodo: string;
  ruta: string;
}

export interface ServidorQueAnota {
  url: string;
  recibidas: PeticionRecibida[];
  cerrar(): Promise<void>;
}

export function levantarServidorQueAnota(): Promise<ServidorQueAnota> {
  const recibidas: PeticionRecibida[] = [];
  const servidor = http.createServer((peticion, respuesta) => {
    recibidas.push({ metodo: peticion.method ?? '', ruta: peticion.url ?? '' });
    peticion.resume();
    const texto = JSON.stringify({ statusCode: 503, message: 'Servidor de la prueba: no atiende peticiones' });
    respuesta.writeHead(503, {
      'Content-Type': 'application/json; charset=utf-8',
      'Content-Length': Buffer.byteLength(texto),
    });
    respuesta.end(texto);
  });
  return new Promise((resolver, rechazar) => {
    servidor.on('error', rechazar);
    servidor.listen(0, '127.0.0.1', () => {
      const { port } = servidor.address() as AddressInfo;
      resolver({
        url: `http://127.0.0.1:${port}`,
        recibidas,
        cerrar: () =>
          new Promise((terminar) => {
            servidor.closeAllConnections();
            servidor.close(() => terminar());
          }),
      });
    });
  });
}
