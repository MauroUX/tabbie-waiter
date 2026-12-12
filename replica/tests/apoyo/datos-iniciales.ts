// Change tk-08-simulador-ordenes · apoyo de las pruebas de seguridad: lo que usan de los datos iniciales (DP-70, DP-71,
// DP-136). No cubre scenarios. Los ids de los usuarios y de los productos se leen de la base por email y por restaurante,
// sin suponerlos; el uuid del restaurante 1 lo fija DP-71.
import { consultar } from './base';
import type { Conexion } from './base';

/** DP-71: uuid del restaurante 1. */
export const RESTAURANTE_1 = '11111111-1111-4111-8111-111111111111';

/** DP-71: los emails de las cuentas de los datos iniciales que usan las pruebas de seguridad. */
export const EMAIL = {
  mozo1DelRestaurante1: 'waiterapp.mozo1.r1@example.com',
  usuarioDelRestaurante1: 'waiterapp.usuario.r1@example.com',
  comensalSinRestaurante: 'waiterapp.comensal@example.com',
} as const;

/** La marca de los valores de mentira de MercadoPago (DP-71, PR-2). */
export const MARCA_DE_MENTIRA = 'FALSO-NO-ES-MERCADOPAGO-';

/** El `user.id` de un email de los datos iniciales; falla si no está. */
export async function idDeUsuario(conexion: Conexion, email: string): Promise<number> {
  const [fila] = await consultar<{ id: number }>(conexion, 'SELECT id FROM `user` WHERE email = ?', [email]);
  if (!fila) {
    throw new Error(`No está el usuario ${email} de los datos iniciales: corré carga-desde-cero.sh.`);
  }
  return Number(fila.id);
}

/** El primer producto (por id) del restaurante, con su precio. */
export async function primerProducto(conexion: Conexion, restauranteId: string): Promise<{ id: number; price: string }> {
  const [fila] = await consultar<{ id: number; price: string }>(
    conexion,
    'SELECT id, price FROM `product` WHERE restaurantId = ? ORDER BY id LIMIT 1',
    [restauranteId],
  );
  if (!fila) {
    throw new Error(`El restaurante ${restauranteId} no tiene productos en los datos iniciales.`);
  }
  return { id: Number(fila.id), price: String(fila.price) };
}

/** Los dos tokens de MercadoPago del restaurante, tal como están en la base. */
export async function tokensDelRestaurante(
  conexion: Conexion,
  restauranteId: string,
): Promise<{ mercadoPagoToken: string | null; mercadoPagoRefreshToken: string | null }> {
  const [fila] = await consultar<{ mercadoPagoToken: string | null; mercadoPagoRefreshToken: string | null }>(
    conexion,
    'SELECT mercadoPagoToken, mercadoPagoRefreshToken FROM `restaurant` WHERE id = ?',
    [restauranteId],
  );
  if (!fila) {
    throw new Error(`No está el restaurante ${restauranteId} de los datos iniciales.`);
  }
  return fila;
}
