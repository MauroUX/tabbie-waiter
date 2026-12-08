"""Exporta las maquetas de docs/design/maquetas/ a PNG con Chrome sin interfaz.

Cada HTML se dibuja sobre el lienzo de la guía (960 × 600 dp, 1 px de CSS = 1 dp)
a escala 4/3, o sea a 1280 × 800 px (sistema-de-diseno.md, secciones 1 y 7).
La hoja de componentes mide 960 dp de ancho y el alto de su contenido: el alto
se lee del atributo data-alto que la propia hoja pone en <html> al cargar.

Los nombres son los de la sección 7 de la guía: el estado principal de cada
pantalla va en docs/design/<pantalla>.png, y los demás en
docs/design/<pantalla>/<ID>.png.

Uso, desde cualquier carpeta y solo con la biblioteca estándar:
    python docs/design/maquetas/exportar.py            # todas
    python docs/design/maquetas/exportar.py I-02 I-07  # algunas
La ruta de Chrome se puede indicar con la variable CHROME.
"""

import os
import re
import struct
import subprocess
import sys
import tempfile
from pathlib import Path

AQUI = Path(__file__).resolve().parent
DISENO = AQUI.parent
ESCALA = "1.3333333333"
ANCHO, ALTO = 960, 600

# HTML -> PNG. El estado principal de cada pantalla lleva el nombre que enlaza su ticket.
PRINCIPALES = {"inicio-de-sesion": "I-02", "ordenes": "O-04", "pagos": "P-04"}

CANDIDATOS = [
    os.environ.get("CHROME", ""),
    r"C:\Program Files\Google\Chrome\Application\chrome.exe",
    r"C:\Program Files (x86)\Google\Chrome\Application\chrome.exe",
    "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
    "/usr/bin/google-chrome",
    "/usr/bin/chromium",
]


def chrome():
    for ruta in CANDIDATOS:
        if ruta and Path(ruta).exists():
            return ruta
    raise SystemExit("No encuentro Chrome: indica su ruta en la variable CHROME.")


def maquetas():
    yield AQUI / "componentes.html", DISENO / "componentes.png", True
    for pantalla in sorted(p for p in AQUI.iterdir() if p.is_dir() and p.name != "recursos"):
        for html in sorted(pantalla.glob("*.html")):
            ident = html.stem
            if PRINCIPALES.get(pantalla.name) == ident:
                png = DISENO / f"{pantalla.name}.png"
            else:
                png = DISENO / pantalla.name / f"{ident}.png"
            yield html, png, False


def correr(args):
    perfil = tempfile.mkdtemp(prefix="maquetas-chrome-")
    base = [
        chrome(), "--headless=new", "--disable-gpu", "--hide-scrollbars",
        "--no-first-run", "--no-default-browser-check", "--disable-extensions",
        "--allow-file-access-from-files", f"--user-data-dir={perfil}",
        "--virtual-time-budget=3000",
    ]
    return subprocess.run(base + args, capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=120)


def alto_de(html):
    salida = correr([f"--window-size={ANCHO},{ALTO}", "--dump-dom", html.as_uri()]).stdout
    m = re.search(r'data-alto="(\d+)"', salida)
    if not m:
        raise SystemExit(f"{html.name}: no encuentro data-alto en <html>.")
    return int(m.group(1))


def tamano_png(png):
    cabecera = png.read_bytes()[16:24]
    return struct.unpack(">II", cabecera)


def exportar(html, png, alto_variable):
    alto = alto_de(html) if alto_variable else ALTO
    png.parent.mkdir(parents=True, exist_ok=True)
    if png.exists():
        png.unlink()
    r = correr([
        f"--window-size={ANCHO},{alto}",
        f"--force-device-scale-factor={ESCALA}",
        f"--screenshot={png}",
        html.as_uri(),
    ])
    if not png.exists():
        raise SystemExit(f"{html.name}: Chrome no escribió el PNG.\n{r.stderr}")
    ancho_px, alto_px = tamano_png(png)
    esperado = (round(ANCHO * 4 / 3), round(alto * 4 / 3))
    if (ancho_px, alto_px) != esperado:
        raise SystemExit(f"{png.name}: mide {ancho_px} × {alto_px} px y se esperaba {esperado[0]} × {esperado[1]}.")
    print(f"{html.relative_to(AQUI)} -> {png.relative_to(DISENO)} ({ancho_px} × {alto_px} px)")


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    pedidos = set(sys.argv[1:])
    for html, png, alto_variable in maquetas():
        if pedidos and html.stem not in pedidos:
            continue
        exportar(html, png, alto_variable)


if __name__ == "__main__":
    main()
