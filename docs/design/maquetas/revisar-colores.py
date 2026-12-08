"""Control de las maquetas: ningún color fuera de tokens.css y ningún recurso externo.

Revisa cada .html y .css de docs/design/maquetas/ y falla (código 1) si encuentra:
  1. un color literal en el CSS (en los .css, en los bloques <style> o en los
     atributos style=""): #hex, rgb(), rgba(), hsl(), hsla(), hwb(), lab(),
     lch(), color() o un color con nombre. Se permiten transparent,
     currentColor e inherit;
  2. un var(--…) que no está definido en tokens.css ni en las propias maquetas;
  3. un recurso de la red (http:// o https://), salvo el espacio de nombres de SVG.

Los colores solo existen en tokens.css, que está fuera de esta carpeta.

Uso, solo con la biblioteca estándar:
    python docs/design/maquetas/revisar-colores.py
"""

import re
import sys
from pathlib import Path

AQUI = Path(__file__).resolve().parent
TOKENS = AQUI.parent / "tokens.css"

NOMBRES = """aliceblue antiquewhite aqua aquamarine azure beige bisque black blanchedalmond blue
blueviolet brown burlywood cadetblue chartreuse chocolate coral cornflowerblue cornsilk crimson
cyan darkblue darkcyan darkgoldenrod darkgray darkgreen darkgrey darkkhaki darkmagenta
darkolivegreen darkorange darkorchid darkred darksalmon darkseagreen darkslateblue darkslategray
darkslategrey darkturquoise darkviolet deeppink deepskyblue dimgray dimgrey dodgerblue firebrick
floralwhite forestgreen fuchsia gainsboro ghostwhite gold goldenrod gray green greenyellow grey
honeydew hotpink indianred indigo ivory khaki lavender lavenderblush lawngreen lemonchiffon
lightblue lightcoral lightcyan lightgoldenrodyellow lightgray lightgreen lightgrey lightpink
lightsalmon lightseagreen lightskyblue lightslategray lightslategrey lightsteelblue lightyellow
lime limegreen linen magenta maroon mediumaquamarine mediumblue mediumorchid mediumpurple
mediumseagreen mediumslateblue mediumspringgreen mediumturquoise mediumvioletred midnightblue
mintcream mistyrose moccasin navajowhite navy oldlace olive olivedrab orange orangered orchid
palegoldenrod palegreen paleturquoise palevioletred papayawhip peachpuff peru pink plum
powderblue purple rebeccapurple red rosybrown royalblue saddlebrown salmon sandybrown seagreen
seashell sienna silver skyblue slateblue slategray slategrey snow springgreen steelblue tan teal
thistle tomato turquoise violet wheat white whitesmoke yellow yellowgreen""".split()

RE_HEX = re.compile(r"#[0-9a-fA-F]{3,8}\b")
RE_FUNCION = re.compile(r"\b(rgba?|hsla?|hwb|lab|lch|oklab|oklch|color)\(", re.I)
RE_NOMBRE = re.compile(r"(?<![\w-])(" + "|".join(NOMBRES) + r")(?![\w-])", re.I)
RE_VAR = re.compile(r"var\(\s*(--[\w-]+)")
RE_DEF = re.compile(r"(--[\w-]+)\s*:")
RE_URL = re.compile(r"https?://[^\s'\")]+")
PERMITIDAS = {"http://www.w3.org/2000/svg"}


def sin_comentarios(css):
    return re.sub(r"/\*.*?\*/", "", css, flags=re.S)


def css_de(ruta, texto):
    """Devuelve los trozos de CSS del archivo, con su número de línea."""
    if ruta.suffix == ".css":
        yield 1, sin_comentarios(texto)
        return
    for m in re.finditer(r"<style[^>]*>(.*?)</style>", texto, flags=re.S):
        yield texto.count("\n", 0, m.start()) + 1, sin_comentarios(m.group(1))
    for m in re.finditer(r"\sstyle=\"([^\"]*)\"", texto):
        yield texto.count("\n", 0, m.start()) + 1, m.group(1)


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    definidas = set(RE_DEF.findall(sin_comentarios(TOKENS.read_text(encoding="utf-8"))))
    archivos = sorted(p for p in AQUI.rglob("*") if p.suffix in (".html", ".css"))
    for ruta in archivos:
        for _, css in css_de(ruta, ruta.read_text(encoding="utf-8")):
            definidas |= set(RE_DEF.findall(css))

    errores = []
    for ruta in archivos:
        texto = ruta.read_text(encoding="utf-8")
        nombre = ruta.relative_to(AQUI)
        for linea0, css in css_de(ruta, texto):
            # Las máscaras de los iconos son SVG en data URI: su trazado no lleva color.
            css_sin_datos = re.sub(r"url\(\"data:[^\"]*\"\)", "url()", css)
            for numero, renglon in enumerate(css_sin_datos.splitlines() or [css_sin_datos], start=linea0):
                for patron, que in ((RE_HEX, "color hexadecimal"), (RE_FUNCION, "función de color"), (RE_NOMBRE, "color con nombre")):
                    for m in patron.finditer(renglon):
                        errores.append(f"{nombre}:{numero}: {que} «{m.group(0)}»")
                for m in RE_VAR.finditer(renglon):
                    if m.group(1) not in definidas:
                        errores.append(f"{nombre}:{numero}: var({m.group(1)}) no está en tokens.css")
        for m in RE_URL.finditer(texto):
            if m.group(0) not in PERMITIDAS:
                errores.append(f"{nombre}:{texto.count(chr(10), 0, m.start()) + 1}: recurso externo «{m.group(0)}»")

    if errores:
        print("\n".join(errores))
        print(f"\n{len(errores)} problema(s) en {len(archivos)} archivo(s).")
        sys.exit(1)
    print(f"Sin colores fuera de tokens.css ni recursos externos en {len(archivos)} archivo(s).")


if __name__ == "__main__":
    main()
