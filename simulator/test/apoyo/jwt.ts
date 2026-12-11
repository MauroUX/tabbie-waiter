// Change tk-03-simulador-mesas-pedidos-y-cobros · apoyo de las pruebas del simulador: JWT del primer mozo del
// restaurante 1, firmado por la prueba (DP-15, DP-57). No cubre scenarios.
// HS256 con JWT_SECRET del entorno y claims {userId, role, iat, exp}, con fechas literales, sin reloj.
// TK-08 suma los JWT del segundo mozo del restaurante 1 (`userId` 2, el de JWT_OTRA_TABLET, DP-132) y del mozo del
// restaurante 2 (`userId` 3), con la misma firma.
import jwt from 'jsonwebtoken';
import { variable } from './entorno';
import { MOZO_1_DEL_RESTAURANTE_1, MOZO_2_DEL_RESTAURANTE_1, MOZO_DEL_RESTAURANTE_2 } from './replica';

/** 2026-01-01T00:00:00Z */
const IAT_VIGENTE = 1767225600;
/** 2100-01-01T00:00:00Z */
const EXP_VIGENTE = 4102444800;

/** JWT vigente del primer mozo del restaurante 1 (`userId` 1, rol `waiter`, DP-71). */
export function jwtDelMozo1(): string {
  return jwt.sign(
    { userId: MOZO_1_DEL_RESTAURANTE_1, role: 'waiter', iat: IAT_VIGENTE, exp: EXP_VIGENTE },
    variable('JWT_SECRET'),
    { algorithm: 'HS256' },
  );
}

/** JWT vigente de un mozo (rol `waiter`) de los datos iniciales, por su `userId` (DP-71). */
export function jwtDeMozo(userId: number): string {
  return jwt.sign({ userId, role: 'waiter', iat: IAT_VIGENTE, exp: EXP_VIGENTE }, variable('JWT_SECRET'), {
    algorithm: 'HS256',
  });
}

/** JWT vigente del segundo mozo del restaurante 1 (`userId` 2): el que se pasa en JWT_OTRA_TABLET (DP-132). */
export function jwtDelMozo2(): string {
  return jwtDeMozo(MOZO_2_DEL_RESTAURANTE_1);
}

/** JWT vigente del mozo del restaurante 2 (`userId` 3, DP-71). */
export function jwtDelMozoDelRestaurante2(): string {
  return jwtDeMozo(MOZO_DEL_RESTAURANTE_2);
}
