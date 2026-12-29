"""Малює дизайн-план CorvusDock (3 варіанти кружечка) у HTML для скриншота."""
import math

W = H = 300
C = 150
R = 100


def shadow(uid):
    return (f'<radialGradient id="sh{uid}"><stop offset=".72" stop-color="#000" stop-opacity=".55"/>'
            f'<stop offset="1" stop-color="#000" stop-opacity="0"/></radialGradient>')


def body(uid, a="#232838", b="#0E1016"):
    return (f'<radialGradient id="bd{uid}" cx=".38" cy=".32" r=".75"><stop offset="0" stop-color="{a}"/>'
            f'<stop offset="1" stop-color="{b}"/></radialGradient>')


def arc(cx, cy, r, a0, a1):
    p = lambda a: (cx + r * math.cos(math.radians(a)), cy + r * math.sin(math.radians(a)))
    (x0, y0), (x1, y1) = p(a0), p(a1)
    return f"M{x0:.1f} {y0:.1f}A{r} {r} 0 {int(a1 - a0 > 180)} 1 {x1:.1f} {y1:.1f}"


def base(uid, extra_defs=""):
    return (f'<svg viewBox="0 0 {W} {H}" width="260" height="260"><defs>{shadow(uid)}{body(uid)}{extra_defs}</defs>'
            f'<circle cx="{C}" cy="{C + 12}" r="{R + 28}" fill="url(#sh{uid})"/>'
            f'<circle cx="{C}" cy="{C}" r="{R}" fill="url(#bd{uid})"/>')


def feather():
    defs = ('<linearGradient id="fA" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#5B74E0"/>'
            '<stop offset=".45" stop-color="#8A5FC4"/><stop offset="1" stop-color="#8A5FC4" stop-opacity="0"/></linearGradient>')
    s = base("A", defs)
    s += f'<circle cx="{C}" cy="{C}" r="{R - 5}" fill="none" stroke="#3B4A8C" stroke-opacity=".35" stroke-width="3"/>'
    # півмісяць переливу
    s += f'<path d="{arc(C, C, R - 7, 140, 330)}" fill="none" stroke="url(#fA)" stroke-width="13" stroke-linecap="round"/>'
    # бородки пера вздовж переливу
    for i in range(17):
        a = math.radians(150 + i * 10.5)
        x0, y0 = C + (R - 16) * math.cos(a), C + (R - 16) * math.sin(a)
        x1, y1 = C + (R - 34) * math.cos(a + .17), C + (R - 34) * math.sin(a + .17)
        s += f'<line x1="{x0:.1f}" y1="{y0:.1f}" x2="{x1:.1f}" y2="{y1:.1f}" stroke="#6B7BD0" stroke-opacity=".28" stroke-width="2"/>'
    s += f'<circle cx="{C}" cy="{C}" r="46" fill="#07080C"/><circle cx="{C}" cy="{C}" r="14" fill="#E9EAF2"/>'
    s += f'<path d="{arc(C, C, R - 22, 205, 255)}" fill="none" stroke="#AEB8E8" stroke-opacity=".45" stroke-width="5" stroke-linecap="round"/>'
    return s + "</svg>"


def pupil():
    s = base("B", '<radialGradient id="pB" cx=".5" cy=".68" r=".6"><stop offset="0" stop-color="#3B4A8C"/>'
                  '<stop offset=".6" stop-color="#171B30"/><stop offset="1" stop-color="#050608"/></radialGradient>')
    s += f'<circle cx="{C}" cy="{C}" r="{R - 3}" fill="none" stroke="#565F86" stroke-width="4"/>'
    s += f'<circle cx="{C}" cy="{C}" r="68" fill="url(#pB)"/>'
    s += f'<circle cx="{C}" cy="{C}" r="68" fill="none" stroke="#000" stroke-opacity=".8" stroke-width="5"/>'
    s += f'<circle cx="{C}" cy="{C}" r="44" fill="none" stroke="#8A5FC4" stroke-opacity=".7" stroke-width="3"/>'
    s += f'<circle cx="{C}" cy="{C}" r="20" fill="#040507"/><circle cx="{C - 15}" cy="{C - 18}" r="9" fill="#E9EAF2" fill-opacity=".9"/>'
    return s + "</svg>"


def facets():
    s = base("C")
    n = 7
    pts = lambda r, off: [(C + r * math.cos(math.radians(off + i * 360 / n)), C + r * math.sin(math.radians(off + i * 360 / n)))
                          for i in range(n)]
    outer, inner = pts(R - 2, -90), pts(52, -64)
    shades = ["#2A3152", "#1C2036", "#12141F", "#0B0C12", "#171A2A", "#3B3563", "#4C5CA8"]
    for i in range(n):
        j = (i + 1) % n
        tri1 = [outer[i], outer[j], inner[i]]
        tri2 = [outer[j], inner[j], inner[i]]
        for tri, col in ((tri1, shades[(i + 4) % n]), (tri2, shades[(i + 2) % n])):
            d = " ".join(f"{x:.1f},{y:.1f}" for x, y in tri)
            s += f'<polygon points="{d}" fill="{col}" stroke="#7F8CD0" stroke-opacity=".22" stroke-width="1"/>'
    d = " ".join(f"{x:.1f},{y:.1f}" for x, y in inner)
    s += f'<polygon points="{d}" fill="#0A0B11" stroke="#9D86D8" stroke-opacity=".55" stroke-width="2"/>'
    s += f'<circle cx="{C}" cy="{C}" r="11" fill="#E9EAF2"/>'
    return s + "</svg>"


cards = [
    ("А. Перо", "Перелив крила повертається за пальцем. Спокійний у стані спокою, оживає від дотику.", feather(), "рекомендую, ідея фази 1"),
    ("Б. Зіниця", "Глибока лінза з кільцем. Добре читається на світлому й темному.", pupil(), ""),
    ("В. Огранка", "Колотий обсидіан: грані ловлять світло по черзі.", facets(), "найсміливіший"),
]
tokens = [("Обсидіан", "#0E1016"), ("Синя грань", "#3B4A8C"), ("Фіолет", "#6B4E9E"),
          ("Перо", "#8E9AE0"), ("Кістка", "#E9EAF2")]

html = """<!doctype html><meta charset="utf-8"><style>
body{margin:0;background:#171A24;color:#E9EAF2;font:18px/1.45 'DejaVu Sans',sans-serif;padding:36px;width:928px}
h1{font-size:30px;margin:0 0 4px}p{margin:0;color:#A7ADC4}
.row{display:flex;gap:20px;margin-top:26px}.c{flex:1;background:#0E1016;border-radius:22px;padding:14px 16px 20px}
.c.light{background:#EEF0F5}.c h2{font-size:21px;margin:6px 0}.c p{font-size:15px}.tag{color:#8E9AE0;font-size:14px;min-height:22px}
.sw{display:flex;gap:14px;margin-top:26px}.sw div{flex:1;font-size:13px;color:#A7ADC4}
.sw i{display:block;height:44px;border-radius:12px;margin-bottom:6px;border:1px solid #ffffff22}
.mini{display:flex;justify-content:space-around;margin-top:26px;background:#EEF0F5;border-radius:22px;padding:10px}
.mini svg{width:96px;height:96px}
</style><h1>CorvusDock: три варіанти кружечка</h1><p>Скін «Крило ворона». Унизу ті самі три на світлому тлі й дрібно.</p><div class="row">"""
for name, desc, svg, tag in cards:
    html += f'<div class="c">{svg}<h2>{name}</h2><p>{desc}</p><p class="tag">{tag}</p></div>'
html += '</div><div class="mini">' + "".join(c[2] for c in cards) + '</div><div class="sw">'
html += "".join(f'<div><i style="background:{h}"></i>{n}<br>{h}</div>' for n, h in tokens) + "</div>"
open("design.html", "w", encoding="utf-8").write(html)
