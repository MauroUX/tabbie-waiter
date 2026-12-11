// Change tk-08-simulador-ordenes · apoyo de las pruebas de contrato: sembrar un restaurante propio de la prueba con su
// mozo, sus mesas y sus productos, y armar un pedido confirmado por los endpoints del comensal. No cubre scenarios.
// Los valores (números de mesa, precios) los pasa cada test en la llamada, a la vista; acá solo está el mecanismo.
import { randomUUID } from 'node:crypto';
import type { Sembrado } from './base';
import { confirmarOk, pedirOk } from './comensal';
import type { Invitado } from './comensal';

export interface RestauranteDePrueba {
  /** uuid del restaurante, generado por la prueba. */
  id: string;
  /** `user.id` del mozo (rol `waiter`) del restaurante. */
  mozo: number;
  /** `table.id` de cada número de mesa pedido. */
  mesas: Record<number, number>;
  /** `product.id` de cada precio pedido, en el mismo orden. */
  productos: number[];
}

/** Un nombre sin espacios para los emails y los qrCode. */
const enMinusculas = (etiqueta: string): string => etiqueta.toLowerCase().replace(/[^a-z0-9]+/g, '-');

/**
 * Inserta un restaurante con un mozo, las mesas con esos números (libres) y un producto por cada precio (sin
 * decimales, como `product.price`). Todo lo borra `Sembrado.deshacer()`.
 */
export async function sembrarRestaurante(
  s: Sembrado,
  etiqueta: string,
  { mesas, precios }: { mesas: number[]; precios: string[] },
): Promise<RestauranteDePrueba> {
  const id = randomUUID();
  const corta = enMinusculas(etiqueta);
  await s.insertar('restaurant', { id, name: `Restaurante ${etiqueta} de Prueba` });
  const mozo = await s.insertar('user', {
    email: `mozo-${corta}-${randomUUID()}@example.com`,
    role: 'waiter',
    isGuest: 0,
    name: `Mozo ${etiqueta} de Prueba`,
    restaurantId: id,
  });
  const idsDeMesas: Record<number, number> = {};
  for (const numero of mesas) {
    idsDeMesas[numero] = await s.insertar('table', {
      number: numero,
      seats: 4,
      qrCode: `qr-${corta}-${numero}-${randomUUID()}`,
      restaurantId: id,
      isBusy: 0,
      activeSessionId: null,
    });
  }
  const productos: number[] = [];
  for (const precio of precios) {
    productos.push(
      await s.insertar('product', {
        name: `Producto ${precio} ${etiqueta} de Prueba`,
        hide: 0,
        price: precio,
        category: 'Categoría de prueba',
        restaurantId: id,
      }),
    );
  }
  return { id, mozo, mesas: idsDeMesas, productos };
}

/** `POST /orders` con una unidad del producto y `confirm` del mismo invitado; devuelve el id del pedido. */
export async function pedidoConfirmado(invitado: Invitado, sesionId: number, productoId: number): Promise<number> {
  const pedidoId = await pedidoPendiente(invitado, sesionId, productoId);
  await confirmarOk(invitado.jwt, pedidoId);
  return pedidoId;
}

/** `POST /orders` con una unidad del producto; el pedido queda `pending`. */
export async function pedidoPendiente(invitado: Invitado, sesionId: number, productoId: number): Promise<number> {
  const pedido = await pedirOk(invitado.jwt, {
    tableSessionId: sesionId,
    items: [{ productId: productoId, quantity: 1 }],
  });
  return Number(pedido.id);
}
