"""Малює дизайн-план CorvusDock (10 варіантів кружечка) у HTML для скриншота."""
import math
import re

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


def donut(cx, cy, ro, ri):
    return (f"M{cx - ro} {cy}a{ro} {ro} 0 1 0 {2 * ro} 0a{ro} {ro} 0 1 0 {-2 * ro} 0"
            f"M{cx - ri} {cy}a{ri} {ri} 0 1 1 {2 * ri} 0a{ri} {ri} 0 1 1 {-2 * ri} 0")


def sector(cx, cy, r, a0, a1):
    p = lambda a: (cx + r * math.cos(math.radians(a)), cy + r * math.sin(math.radians(a)))
    (x0, y0), (x1, y1) = p(a0), p(a1)
    return f"M{cx} {cy}L{x0:.1f} {y0:.1f}A{r} {r} 0 {int(a1 - a0 > 180)} 1 {x1:.1f} {y1:.1f}Z"


def frame(uid, defs, content):
    return (f'<svg viewBox="0 0 {W} {H}" width="260" height="260"><defs>{shadow(uid)}{defs}</defs>'
            f'<circle cx="{C}" cy="{C + 12}" r="{R + 28}" fill="url(#sh{uid})"/>{content}</svg>')


def huawei():
    defs = ('<linearGradient id="g4r" x1="0" y1="0" x2=".85" y2="1">'
            '<stop offset="0" stop-color="#FFFFFF"/><stop offset=".42" stop-color="#F2F3F5"/>'
            '<stop offset="1" stop-color="#9AA3B5"/></linearGradient>'
            '<radialGradient id="g4i" cx=".5" cy=".4" r=".62">'
            '<stop offset="0" stop-color="#9AA3B5" stop-opacity="0"/>'
            '<stop offset=".72" stop-color="#9AA3B5" stop-opacity=".05"/>'
            '<stop offset="1" stop-color="#7E8799" stop-opacity=".3"/></radialGradient>')
    body = f'<circle cx="{C}" cy="{C}" r="58" fill="#9AA3B5" fill-opacity=".16"/>'
    body += f'<path d="{donut(C, C, R - 1, 58)}" fill="url(#g4r)" fill-rule="evenodd"/>'
    body += f'<path d="{donut(C, C, R - 5, 62)}" fill="none" stroke="#FFFFFF" stroke-opacity=".35" stroke-width="1.5"/>'
    body += f'<circle cx="{C}" cy="{C}" r="58" fill="none" stroke="#7F889B" stroke-opacity=".55" stroke-width="2"/>'
    body += f'<circle cx="{C}" cy="{C}" r="60" fill="url(#g4i)"/>'
    body += f'<path d="{arc(C, C, 79, 198, 252)}" fill="none" stroke="#FFFFFF" stroke-opacity=".85" stroke-width="6" stroke-linecap="round"/>'
    body += f'<path d="{arc(C, C, 79, 28, 72)}" fill="none" stroke="#8E97AA" stroke-opacity=".45" stroke-width="5" stroke-linecap="round"/>'
    body += f'<circle cx="{C}" cy="{C}" r="{R - 1}" fill="none" stroke="#C9CED9" stroke-opacity=".6" stroke-width="1.5"/>'
    return frame("4", defs, body)


def glass():
    stripes = [(-10, 40, "#2F5EDB"), (30, 36, "#6C4AD0"), (66, 46, "#D94E8A"),
               (112, 30, "#F0A030"), (142, 46, "#2FBFA0"), (188, 28, "#4B7CF0"),
               (216, 52, "#8A5FC4"), (268, 44, "#E0568A")]
    defs = (f'<clipPath id="g5c"><circle cx="{C}" cy="{C}" r="{R - 1}"/></clipPath>'
            '<radialGradient id="g5v" cx=".34" cy=".26" r=".9">'
            '<stop offset="0" stop-color="#FFFFFF" stop-opacity=".35"/>'
            '<stop offset=".5" stop-color="#FFFFFF" stop-opacity=".25"/>'
            '<stop offset="1" stop-color="#FFFFFF" stop-opacity=".18"/></radialGradient>'
            '<linearGradient id="g5e" x1="0" y1="0" x2="1" y2="1">'
            '<stop offset="0" stop-color="#FFFFFF" stop-opacity=".95"/>'
            '<stop offset=".3" stop-color="#FFFFFF" stop-opacity=".28"/>'
            '<stop offset=".55" stop-color="#FFFFFF" stop-opacity=".9"/>'
            '<stop offset=".8" stop-color="#FFFFFF" stop-opacity=".25"/>'
            '<stop offset="1" stop-color="#FFFFFF" stop-opacity=".8"/></linearGradient>')
    body = f'<g clip-path="url(#g5c)"><g transform="rotate(-30 {C} {C})">'
    for x, w, col in stripes:
        body += f'<rect x="{x}" y="-20" width="{w}" height="340" fill="{col}"/>'
    body += '</g>'
    body += f'<circle cx="{C}" cy="{C}" r="{R - 1}" fill="url(#g5v)"/>'
    body += f'<path d="{arc(C, C, 93, 105, 150)}" fill="none" stroke="#FFFFFF" stroke-opacity=".7" stroke-width="3" stroke-linecap="round"/>'
    body += '</g>'
    body += f'<circle cx="{C}" cy="{C}" r="{R - 2.5}" fill="none" stroke="url(#g5e)" stroke-width="7"/>'
    body += f'<circle cx="{C}" cy="{C}" r="{R - 10.5}" fill="none" stroke="#FFFFFF" stroke-opacity=".22" stroke-width="1.5"/>'
    body += f'<path d="{arc(C, C, 74, 203, 247)}" fill="none" stroke="#FFFFFF" stroke-opacity=".82" stroke-width="13" stroke-linecap="round"/>'
    body += f'<path d="{arc(C, C, 80, 30, 64)}" fill="none" stroke="#FFFFFF" stroke-opacity=".42" stroke-width="7" stroke-linecap="round"/>'
    return frame("5", defs, body)


def titan():
    defs = ('<linearGradient id="g6m" x1="0" y1="0" x2=".9" y2="1"><stop offset="0" stop-color="#A9B1C2"/>'
            '<stop offset=".35" stop-color="#9AA3B5"/><stop offset=".7" stop-color="#6A7282"/>'
            '<stop offset="1" stop-color="#4A505C"/></linearGradient>'
            '<linearGradient id="g6g1" gradientUnits="userSpaceOnUse" x1="78" y1="64" x2="150" y2="150">'
            '<stop offset="0" stop-color="#FFFFFF" stop-opacity=".72"/>'
            '<stop offset=".6" stop-color="#FFFFFF" stop-opacity=".2"/>'
            '<stop offset="1" stop-color="#FFFFFF" stop-opacity="0"/></linearGradient>'
            '<linearGradient id="g6g2" gradientUnits="userSpaceOnUse" x1="226" y1="236" x2="150" y2="150">'
            '<stop offset="0" stop-color="#FFFFFF" stop-opacity=".6"/>'
            '<stop offset=".6" stop-color="#FFFFFF" stop-opacity=".16"/>'
            '<stop offset="1" stop-color="#FFFFFF" stop-opacity="0"/></linearGradient>'
            f'<clipPath id="g6c"><circle cx="{C}" cy="{C}" r="{R - 1}"/></clipPath>')
    body = f'<g clip-path="url(#g6c)"><circle cx="{C}" cy="{C}" r="{R}" fill="url(#g6m)"/>'
    for i in range(26):
        r = 6 + i * 3.6
        if i % 2 == 0:
            col, op = "#F2F4F8", round(0.09 + 0.13 * ((i * 7) % 5) / 4, 2)
        else:
            col, op = "#2E333D", round(0.12 + 0.12 * ((i * 3) % 4) / 3, 2)
        body += f'<circle cx="{C}" cy="{C}" r="{r:.1f}" fill="none" stroke="{col}" stroke-opacity="{op}" stroke-width=".9"/>'
    body += f'<path d="{sector(C, C, 118, 203, 251)}" fill="url(#g6g1)" opacity=".9"/>'
    body += f'<path d="{sector(C, C, 118, 30, 68)}" fill="url(#g6g2)" opacity=".85"/>'
    body += '</g>'
    body += f'<circle cx="{C}" cy="{C}" r="{R - 1}" fill="none" stroke="#23262E" stroke-opacity=".85" stroke-width="2.5"/>'
    body += f'<circle cx="{C}" cy="{C}" r="{R - 6}" fill="none" stroke="#DCE1EA" stroke-opacity=".35" stroke-width="1.2"/>'
    return frame("6", defs, body)


def amber():
    lens = ("M150 50 C202 50 246 92 246 146 C246 190 226 224 194 240 "
            "C180 248 165 250 150 250 C135 250 120 248 106 240 "
            "C74 224 54 190 54 146 C54 92 98 50 150 50 Z")
    defs = ('<radialGradient id="g7a" cx=".5" cy=".56" r=".64"><stop offset="0" stop-color="#FFD67A"/>'
            '<stop offset=".22" stop-color="#F5B93F"/><stop offset=".5" stop-color="#E0A030"/>'
            '<stop offset=".78" stop-color="#9A5E14"/><stop offset="1" stop-color="#5A3608"/></radialGradient>'
            '<radialGradient id="g7g" cx=".5" cy=".58" r=".42"><stop offset="0" stop-color="#FFF3C2" stop-opacity=".9"/>'
            '<stop offset=".45" stop-color="#FFC84D" stop-opacity=".4"/>'
            '<stop offset="1" stop-color="#FFB020" stop-opacity="0"/></radialGradient>'
            '<linearGradient id="g7b" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#D99A3A"/>'
            '<stop offset=".5" stop-color="#6B400B"/><stop offset="1" stop-color="#2A1804"/></linearGradient>'
            f'<clipPath id="g7c"><path d="{lens}"/></clipPath>')
    body = f'<path d="{lens}" fill="url(#g7a)"/>'
    body += '<g clip-path="url(#g7c)">'
    body += f'<ellipse cx="{C}" cy="{C + 8}" rx="72" ry="62" fill="url(#g7g)"/>'
    body += f'<ellipse cx="{C}" cy="{C + 10}" rx="34" ry="28" fill="#FFE39A" fill-opacity=".22"/>'
    body += f'<path d="{arc(C, C + 4, 78, 20, 160)}" fill="none" stroke="#FFE4A6" stroke-opacity=".22" stroke-width="2.5"/>'
    body += f'<path d="{arc(C, C + 4, 66, 195, 345)}" fill="none" stroke="#7A480C" stroke-opacity=".35" stroke-width="3"/>'
    body += f'<path d="{arc(C, C, 78, 206, 246)}" fill="none" stroke="#FFF6DC" stroke-opacity=".62" stroke-width="11" stroke-linecap="round"/>'
    body += f'<path d="{arc(C, C, 82, 28, 56)}" fill="none" stroke="#FFE0A0" stroke-opacity=".25" stroke-width="5" stroke-linecap="round"/>'
    body += '</g>'
    body += f'<path d="{lens}" fill="none" stroke="url(#g7b)" stroke-width="6"/>'
    body += f'<g transform="translate({C} {C}) scale(.955) translate({-C} {-C})"><path d="{lens}" fill="none" stroke="#FFD98C" stroke-opacity=".3" stroke-width="1.3"/></g>'
    return frame("7", defs, body)


def tactical():
    defs = ('<radialGradient id="g8o" cx=".42" cy=".34" r=".78"><stop offset="0" stop-color="#6A7245"/>'
            '<stop offset=".35" stop-color="#5B6236"/><stop offset=".72" stop-color="#383D20"/>'
            '<stop offset="1" stop-color="#1F2214"/></radialGradient>'
            '<pattern id="g8p" width="6" height="6" patternUnits="userSpaceOnUse">'
            '<circle cx="1.5" cy="1.5" r=".8" fill="#0C0E07" fill-opacity=".35"/>'
            '<circle cx="4.5" cy="4.5" r=".6" fill="#8F9862" fill-opacity=".25"/></pattern>')
    pts = []
    for i in range(48):
        a = math.radians(-90 + i * 7.5)
        r = R if i % 2 == 0 else R - 6
        pts.append((C + r * math.cos(a), C + r * math.sin(a)))
    d = " ".join(f"{x:.1f},{y:.1f}" for x, y in pts)
    body = f'<polygon points="{d}" fill="url(#g8o)"/>'
    body += f'<polygon points="{d}" fill="url(#g8p)"/>'
    for i in range(24):
        av = math.radians(-90 + i * 15 + 7.5)
        at = math.radians(-90 + i * 15)
        body += (f'<line x1="{C + 80 * math.cos(av):.1f}" y1="{C + 80 * math.sin(av):.1f}" '
                 f'x2="{C + (R - 6) * math.cos(av):.1f}" y2="{C + (R - 6) * math.sin(av):.1f}" '
                 f'stroke="#0B0D07" stroke-opacity=".85" stroke-width="3.5" stroke-linecap="round"/>')
        body += (f'<line x1="{C + 86 * math.cos(at):.1f}" y1="{C + 86 * math.sin(at):.1f}" '
                 f'x2="{C + (R - 1) * math.cos(at):.1f}" y2="{C + (R - 1) * math.sin(at):.1f}" '
                 f'stroke="#8E985C" stroke-opacity=".22" stroke-width="1.5" stroke-linecap="round"/>')
    body += f'<circle cx="{C}" cy="{C}" r="72" fill="none" stroke="#232714" stroke-opacity=".7" stroke-width="2.5"/>'
    body += f'<circle cx="{C}" cy="{C}" r="70" fill="none" stroke="#78814E" stroke-opacity=".25" stroke-width="1.2"/>'
    body += f'<circle cx="{C}" cy="{C}" r="32" fill="none" stroke="#AAB27A" stroke-opacity=".55" stroke-width="3.5"/>'
    body += f'<line x1="{C}" y1="{C - 44}" x2="{C}" y2="{C - 20}" stroke="#C6CE98" stroke-opacity=".8" stroke-width="3.5" stroke-linecap="round"/>'
    body += f'<polygon points="{d}" fill="none" stroke="#12150B" stroke-opacity=".8" stroke-width="1.2"/>'
    return frame("8", defs, body)


def eclipse():
    defs = ('<linearGradient id="g9c" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#E9EAF2"/>'
            '<stop offset=".55" stop-color="#A98FD0"/><stop offset="1" stop-color="#6B4E9E"/></linearGradient>'
            '<radialGradient id="g9g" cx=".5" cy=".5" r=".5"><stop offset="0" stop-color="#E9EAF2" stop-opacity=".5"/>'
            '<stop offset=".55" stop-color="#A98FD0" stop-opacity=".22"/>'
            '<stop offset="1" stop-color="#6B4E9E" stop-opacity="0"/></radialGradient>'
            '<radialGradient id="g9d" cx=".38" cy=".3" r=".85"><stop offset="0" stop-color="#101320"/>'
            '<stop offset=".45" stop-color="#090A10"/><stop offset="1" stop-color="#07080C"/></radialGradient>')
    body = f'<circle cx="{C - 4}" cy="{C + 5}" r="{R + 7}" fill="url(#g9g)" opacity=".65"/>'
    body += f'<circle cx="{C - 3}" cy="{C + 4}" r="{R + 1.5}" fill="url(#g9c)"/>'
    body += f'<circle cx="{C}" cy="{C}" r="{R}" fill="url(#g9d)"/>'
    body += f'<circle cx="{C}" cy="{C}" r="{R - 0.8}" fill="none" stroke="#161824" stroke-opacity=".9" stroke-width="1.6"/>'
    return frame("9", defs, body)


def raven():
    defs = ('<radialGradient id="g10d" cx=".38" cy=".3" r=".85"><stop offset="0" stop-color="#2B2D40"/>'
            '<stop offset=".4" stop-color="#151622"/><stop offset="1" stop-color="#07080C"/></radialGradient>'
            '<linearGradient id="g10r" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#F7F8FC"/>'
            '<stop offset=".55" stop-color="#E9EAF2"/><stop offset="1" stop-color="#B8BDD4"/></linearGradient>'
            '<linearGradient id="g10v" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#9C82D4"/>'
            '<stop offset=".5" stop-color="#6B4E9E"/><stop offset="1" stop-color="#6B4E9E"/></linearGradient>'
            '<linearGradient id="g10b" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#7F8AD8"/>'
            '<stop offset=".5" stop-color="#4A3F86"/><stop offset="1" stop-color="#2A2148"/></linearGradient>'
            f'<clipPath id="g10c"><circle cx="{C}" cy="{C}" r="{R}"/></clipPath>')
    body = f'<circle cx="{C}" cy="{C}" r="{R}" fill="url(#g10d)"/>'
    body += '<g clip-path="url(#g10c)">'
    body += f'<path d="{arc(C, C, 84, 198, 248)}" fill="none" stroke="#8A74C0" stroke-opacity=".16" stroke-width="12" stroke-linecap="round"/>'
    body += f'<path d="{arc(C, C, 92, 20, 70)}" fill="none" stroke="#000000" stroke-opacity=".4" stroke-width="10" stroke-linecap="round"/>'
    body += '</g>'
    # ворон, а не голуб: довгий важкий дзьоб із гачком і скуйовджене горло
    pts = [(230, 160), (220, 141), (196, 126), (172, 118), (154, 103), (130, 99), (108, 110), (93, 133), (86, 164),
           (80, 208), (101, 193), (99, 222), (119, 200), (126, 224), (141, 196), (152, 180), (163, 165), (192, 159), (220, 155)]
    d = " ".join(f"{x},{y}" for x, y in pts)
    body += f'<polygon points="{d}" fill="url(#g10b)" stroke="#B9C0F0" stroke-width="2" stroke-linejoin="round"/>'
    body += '<path d="M218,149 L164,145" stroke="#07080C" stroke-width="2.5" fill="none"/>'
    body += '<circle cx="148" cy="129" r="7" fill="#07080C"/><circle cx="150" cy="127" r="3.4" fill="#F7F8FC"/>'
    body += f'<circle cx="{C}" cy="{C}" r="{R - 2}" fill="none" stroke="url(#g10v)" stroke-width="2.5"/>'
    return frame("10", defs, body)


cards = [
    ("А. Перо", "Перелив крила іде за пальцем, оживає від дотику.", feather(), "рекомендую, ідея фази 1"),
    ("Б. Зіниця", "Глибока лінза з кільцем. Добре читається на світлому й темному.", pupil(), ""),
    ("В. Огранка", "Колотий обсидіан: грані ловлять світло по черзі.", facets(), ""),
    ("Г. Huawei Classic", "Біле матове кільце з порожньою напівпрозорою серединою.", huawei(), ""),
    ("Д. Скло", "Прозорий об'єм: крізь нього видно кольорові смуги.", glass(), ""),
    ("Е. Титан", "Шліфований метал із тонкими кільцями й двома бліками.", titan(), ""),
    ("Ж. Янтар", "Тепле авіаторське скло з глибоким свіченням зсередини.", amber(), ""),
    ("З. Тактичний", "Матова олива, 24 насічки по краю і стримана риска в центрі.", tactical(), ""),
    ("И. Затемнення", "Чорний диск із тонкою асиметричною короною, без крапки.", eclipse(), ""),
    ("І. Ворон", "Обсидіан: профіль ворона, око-крапка, тонке фіолетове кільце.", raven(), ""),
]

html = """<!doctype html><meta charset="utf-8"><style>
body{margin:0;background:#171A24;color:#E9EAF2;font:18px/1.45 'DejaVu Sans',sans-serif;padding:36px;width:1400px}
h1{font-size:32px;margin:0 0 6px}.sub{margin:0;color:#A7ADC4;font-size:16px}
.grid{display:grid;grid-template-columns:repeat(5,1fr);gap:20px;margin-top:26px}
.c{background:#0E1016;border-radius:22px;padding:14px 12px 16px;text-align:center;border:1px solid #ffffff0d}
.c svg{width:220px;height:220px;display:block;margin:0 auto}
.c h2{font-size:20px;margin:8px 0 4px;line-height:1.25}
.c p{font-size:14px;line-height:1.4;margin:0;color:#A7ADC4}
.tag{color:#8E9AE0;font-size:14px;min-height:20px;margin:8px 0 0}
.mini{display:flex;justify-content:space-around;align-items:center;margin-top:26px;background:#EEF0F5;border-radius:22px;padding:16px 10px}
.mini svg{width:96px;height:96px;flex:none}
</style><h1>CorvusDock: десять варіантів кружечка</h1><p class="sub">Скін «Крило ворона». Унизу всі десять на світлому тлі #EEF0F5 у розмірі 96 px.</p><div class="grid">"""
for name, desc, svg, tag in cards:
    html += f'<div class="c">{svg}<h2>{name}</h2><p>{desc}</p><p class="tag">{tag}</p></div>'
def remap_ids(svg):
    svg = re.sub(r'id="([^"]+)"', r'id="m\1"', svg)
    return re.sub(r'url\(#([^)]+)\)', r'url(#m\1)', svg)


html += '</div><div class="mini">' + "".join(remap_ids(c[2]) for c in cards) + '</div>'
open("design.html", "w", encoding="utf-8").write(html)
