"""Deriva recursos/logo.png desde referencias/10-logo.png.

El logo de referencia es el dibujo en Rojo 500 (--rojo-500) sobre un disco
blanco con un borde gris. Las maquetas usan solo el dibujo: este script lo
recorta a su caja, lo pasa a transparencia y lo achica a 384 px (96 dp a 4x).
La opacidad sale de R - G, que vale 204 en el rojo y 0 en el blanco y en el gris
del borde, así que el disco desaparece y los bordes suaves se conservan. El
color del dibujo se lee de --rojo-500 en tokens.css: no hay un color literal acá.

Uso, desde la raíz del repo y solo con la biblioteca estándar:
    python docs/design/maquetas/derivar-logo.py
"""

import re
import struct
import zlib
from pathlib import Path

AQUI = Path(__file__).resolve().parent
ORIGEN = AQUI.parent / "referencias" / "10-logo.png"
DESTINO = AQUI / "recursos" / "logo.png"
TOKENS = AQUI.parent / "tokens.css"
LADO = 384


def rojo_500():
    """El --rojo-500 de tokens.css, como (r, g, b)."""
    m = re.search(r"--rojo-500\s*:\s*#([0-9a-fA-F]{6})\s*;", TOKENS.read_text(encoding="utf-8"))
    if not m:
        raise SystemExit("tokens.css no define --rojo-500 como #RRGGBB")
    return tuple(bytes.fromhex(m.group(1)))


def leer_png(ruta):
    datos = ruta.read_bytes()
    pos, idat = 8, b""
    while pos < len(datos):
        largo, = struct.unpack(">I", datos[pos:pos + 4])
        tipo = datos[pos + 4:pos + 8]
        cuerpo = datos[pos + 8:pos + 8 + largo]
        pos += 12 + largo
        if tipo == b"IHDR":
            ancho, alto, prof, color, _, _, entrelazado = struct.unpack(">IIBBBBB", cuerpo)
            if prof != 8 or color not in (2, 6) or entrelazado:
                raise SystemExit("formato de PNG no soportado")
        elif tipo == b"IDAT":
            idat += cuerpo
    bpp = 4 if color == 6 else 3
    crudo = zlib.decompress(idat)
    paso = ancho * bpp
    filas, previa, i = [], bytearray(paso), 0
    for _ in range(alto):
        filtro = crudo[i]
        fila = bytearray(crudo[i + 1:i + 1 + paso])
        i += 1 + paso
        for x in range(paso):
            a = fila[x - bpp] if x >= bpp else 0
            b = previa[x]
            c = previa[x - bpp] if x >= bpp else 0
            if filtro == 1:
                fila[x] = (fila[x] + a) & 255
            elif filtro == 2:
                fila[x] = (fila[x] + b) & 255
            elif filtro == 3:
                fila[x] = (fila[x] + (a + b) // 2) & 255
            elif filtro == 4:
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                fila[x] = (fila[x] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        filas.append(fila)
        previa = fila
    return ancho, alto, bpp, filas


def escribir_png(ruta, lado, rgba):
    def bloque(tipo, cuerpo):
        return struct.pack(">I", len(cuerpo)) + tipo + cuerpo + struct.pack(">I", zlib.crc32(tipo + cuerpo))

    crudo = b"".join(b"\x00" + bytes(rgba[y * lado * 4:(y + 1) * lado * 4]) for y in range(lado))
    ruta.write_bytes(
        b"\x89PNG\r\n\x1a\n"
        + bloque(b"IHDR", struct.pack(">IIBBBBB", lado, lado, 8, 6, 0, 0, 0))
        + bloque(b"IDAT", zlib.compress(crudo, 9))
        + bloque(b"IEND", b"")
    )


def main():
    rojo = bytes(rojo_500())
    ancho, alto, bpp, filas = leer_png(ORIGEN)
    alfa = [[0.0] * ancho for _ in range(alto)]
    xs, ys = [], []
    for y in range(alto):
        fila = filas[y]
        for x in range(ancho):
            r, g = fila[x * bpp], fila[x * bpp + 1]
            a = max(0.0, min(1.0, (r - g) / 204))
            if bpp == 4:
                a *= fila[x * bpp + 3] / 255
            alfa[y][x] = a
            if a > 0.02:
                xs.append(x)
                ys.append(y)
    x0, x1, y0, y1 = min(xs), max(xs) + 1, min(ys), max(ys) + 1
    lado_origen = max(x1 - x0, y1 - y0)
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    ox, oy = cx - lado_origen / 2, cy - lado_origen / 2
    escala = lado_origen / LADO
    rgba = bytearray(LADO * LADO * 4)
    for y in range(LADO):
        for x in range(LADO):
            suma, n = 0.0, 0
            sy0, sy1 = int(oy + y * escala), int(oy + (y + 1) * escala)
            sx0, sx1 = int(ox + x * escala), int(ox + (x + 1) * escala)
            for sy in range(max(sy0, 0), min(max(sy1, sy0 + 1), alto)):
                for sx in range(max(sx0, 0), min(max(sx1, sx0 + 1), ancho)):
                    suma += alfa[sy][sx]
                    n += 1
            k = (y * LADO + x) * 4
            rgba[k:k + 3] = rojo
            rgba[k + 3] = round(255 * suma / n) if n else 0
    escribir_png(DESTINO, LADO, rgba)
    print(f"{DESTINO.name}: {LADO} x {LADO}, caja de origen {x0},{y0} a {x1},{y1}")


if __name__ == "__main__":
    main()
