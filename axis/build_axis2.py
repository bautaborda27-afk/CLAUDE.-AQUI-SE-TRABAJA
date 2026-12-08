#!/usr/bin/env python3
"""Axis — reel 02: "Pagó la IA y sigue trabajando igual" (storytelling ilustrado).

Illustrated story short (1080x1920, 30 fps): characters, rooms and props are
drawn as SVG by this script (a small parametric rig: head, hair, eyes, brows,
mouth, arms), one scene per voiceover line, speech bubbles, word-chunk
captions, and the Axis brand end card. Voice: Kokoro (local).

  python3 build_axis2.py && (cd reel-02 && hyperframes render) && ./finalize.sh reel-02 Axis_Reel02_Storytelling
"""
import json
import shutil
import subprocess
from pathlib import Path

import numpy as np

import build_axis as ba

ROOT = Path(__file__).resolve().parent
OUT = ROOT / "reel-02"
WORK = ROOT / "work2"
ba.OUT, ba.WORK = OUT, WORK
ba.SPEED = 1.16
LEAD, TAIL = 0.14, 0.24
SR = 48000
K = "#46291A"                      # outline
SKIN, HAIR, SHIRT = "#E2A77A", "#5A3A25", "#8FB7D6"   # Martín
HI = "#FFB23D"

# (voz, subtítulo con *palabra clave)
LINES = [
    ("Martín pagó por inteligencia artificial. Y sigue contestando mensajes a las once de la noche.",
     "Martín pagó por *IA. Y sigue contestando mensajes a las *once de la noche."),
    ("Hace tres meses, se la vendieron como magia.", "Hace tres meses se la vendieron como *magia."),
    ("Sonaba lógico: todos hablaban de eso.", "Sonaba *lógico: todos hablaban de eso."),
    ("Le instalaron un chat, y se fueron.", "Le instalaron un chat y se *fueron."),
    ("Pero los pedidos seguían entrando por guatsap.", "Pero los pedidos seguían entrando por *WhatsApp."),
    ("La planilla, la seguía cargando él.", "La planilla la seguía cargando *él."),
    ("Y los presupuestos, a mano.", "Y los presupuestos, *a *mano."),
    ("La herramienta andaba. El problema era otro.", "La herramienta andaba. El problema era *otro."),
    ("Nadie había cambiado el proceso.", "Nadie había cambiado el *proceso."),
    ("Así que automatizó una sola cosa: del pedido, a la factura.",
     "Así que automatizó *una sola cosa: del pedido a la *factura."),
    ("Hoy, el pedido entra, se carga y se factura solo. Y él cena con su familia.",
     "Hoy el pedido entra, se carga y se factura *solo. Y él cena con su *familia."),
    ("¿Tu tecnología trabaja para vos, o vos trabajás para ella?",
     "¿Tu tecnología trabaja para *vos, o vos trabajás para *ella?"),
    ("Comentá automatizar, y te decimos por dónde empezar.", None),
]
END_HOLD = 1.2
J = []          # timeline JS lines


def js(s):
    J.append(s)


# ------------------------------------------------------------------ rig
def eyes(kind, look, skin):
    lx, ly = look
    out = []
    for cx in (158, 242):
        if kind == "happy":
            out.append(f'<path d="M{cx - 22} 178 q22 -28 44 0" fill="none" stroke="{K}" stroke-width="8" stroke-linecap="round"/>')
            continue
        if kind == "closed":
            out.append(f'<path d="M{cx - 22} 170 q22 16 44 0" fill="none" stroke="{K}" stroke-width="8" stroke-linecap="round"/>')
            continue
        r, pr = (28, 8) if kind == "wide" else (23, 10)
        out.append(f'<circle cx="{cx}" cy="172" r="{r}" fill="#fff" stroke="{K}" stroke-width="6"/>'
                   f'<circle cx="{cx + lx}" cy="{174 + ly}" r="{pr}" fill="{K}"/>')
        if kind == "tired":
            out.append(f'<path d="M{cx - 26} 168 A26 26 0 0 1 {cx + 26} 168 Z" fill="{skin}" stroke="{K}" stroke-width="6" stroke-linejoin="round"/>'
                       f'<path d="M{cx - 20} 204 q20 10 40 0" fill="none" stroke="{K}" stroke-width="5" stroke-linecap="round" opacity=".45"/>')
    return f'<g class="eyes">{"".join(out)}</g>'


def brows(kind):
    d = {"n": ("M136 130 q22 -10 44 0", "M220 130 q22 -10 44 0"),
         "sad": ("M134 138 L180 122", "M220 122 L266 138"),
         "angry": ("M134 120 L180 136", "M220 136 L266 120"),
         "up": ("M134 116 q23 -14 46 0", "M220 116 q23 -14 46 0")}[kind]
    return "".join(f'<path d="{p}" fill="none" stroke="{K}" stroke-width="9" stroke-linecap="round"/>' for p in d)


def mouth(kind):
    if kind == "smile":
        return f'<path d="M168 232 q32 28 64 0" fill="none" stroke="{K}" stroke-width="8" stroke-linecap="round"/>'
    if kind == "open":
        return (f'<path d="M164 226 q36 56 72 0 Z" fill="#7A2E2E" stroke="{K}" stroke-width="7" stroke-linejoin="round"/>'
                f'<path d="M184 250 q16 -10 32 0 q-16 12 -32 0Z" fill="#E8846B"/>')
    if kind == "flat":
        return f'<path d="M176 242 h48" fill="none" stroke="{K}" stroke-width="8" stroke-linecap="round"/>'
    if kind == "frown":
        return f'<path d="M170 250 q30 -22 60 0" fill="none" stroke="{K}" stroke-width="8" stroke-linecap="round"/>'
    if kind == "o":
        return f'<ellipse cx="200" cy="244" rx="14" ry="18" fill="#7A2E2E" stroke="{K}" stroke-width="7"/>'
    return f'<path d="M168 242 q11 -12 22 0 t22 0 t22 0" fill="none" stroke="{K}" stroke-width="8" stroke-linecap="round"/>'


def hair_back(style, c):
    if style == "long":
        return (f'<path d="M80 185 C62 20 338 20 320 185 L330 335 Q302 362 278 332 L278 180 L122 180 L122 332 Q98 362 70 335 Z" '
                f'fill="{c}" stroke="{K}" stroke-width="8" stroke-linejoin="round"/>')
    if style == "curly":
        pts = [(100, 150), (112, 95), (155, 62), (205, 52), (255, 66), (292, 100), (302, 152), (88, 200), (312, 200)]
        return "".join(f'<circle cx="{x}" cy="{y}" r="42" fill="{c}" stroke="{K}" stroke-width="8"/>' for x, y in pts)
    return ""


def hair_front(style, c):
    if style == "short":
        d = "M94 168 C84 52 316 52 306 168 C292 112 252 96 200 102 C148 96 108 112 94 168 Z"
    elif style == "slick":
        d = "M94 172 C80 48 320 44 306 172 C302 122 262 86 152 108 C120 118 104 142 94 172 Z"
    elif style == "long":
        d = "M96 170 C92 70 308 70 304 170 C280 112 232 104 200 128 C168 104 120 112 96 170 Z"
    elif style == "curly":
        return "".join(f'<circle cx="{x}" cy="{y}" r="34" fill="{c}"/>' for x, y in [(130, 96), (175, 80), (225, 80), (270, 96)])
    elif style == "cap":
        return (f'<path d="M92 150 C92 40 308 40 308 150 Z" fill="{c}" stroke="{K}" stroke-width="8" stroke-linejoin="round"/>'
                f'<path d="M84 150 H350 Q360 150 352 164 H84 Z" fill="{c}" stroke="{K}" stroke-width="8" stroke-linejoin="round"/>')
    elif style == "kid":
        d = "M94 176 C82 50 318 50 306 176 C296 140 276 128 250 136 C236 112 164 112 150 136 C124 128 104 140 94 176 Z"
    else:
        return ""
    return f'<path d="{d}" fill="{c}" stroke="{K}" stroke-width="8" stroke-linejoin="round"/>'


def arm(side, hand, shirt, skin, cls):
    sx, sy = (82, 372) if side == "L" else (318, 372)
    hx, hy = hand
    ex = (sx + hx) / 2 + (-48 if side == "L" else 48)
    ey = max(sy, hy) + 38 if hy < sy + 70 else (sy + hy) / 2 + 10
    d = f"M{sx} {sy} Q{ex:.0f} {ey:.0f} {hx} {hy}"
    return (f'<g class="{cls}"><path d="{d}" fill="none" stroke="{K}" stroke-width="72" stroke-linecap="round"/>'
            f'<path d="{d}" fill="none" stroke="{shirt}" stroke-width="56" stroke-linecap="round"/>'
            f'<circle cx="{hx}" cy="{hy}" r="31" fill="{skin}" stroke="{K}" stroke-width="8"/></g>')


def char(cid, x, y, s, skin=SKIN, hair=HAIR, style="short", shirt=SHIRT, eye="normal", mo="smile", br="n",
         look=(0, 0), lh=(96, 546), rh=(304, 546), stubble=False, held="", zb=2, za=4):
    """Bust character. Local box 400x560; local y=520 sits on the table edge."""
    w, h = 400 * s, 560 * s
    st = f"left:{x}px;top:{y}px;width:{w:.0f}px;height:{h:.0f}px"
    body = (f'<path d="M30 580 C30 404 82 320 200 320 C318 320 370 404 370 580 Z" fill="{shirt}" stroke="{K}" stroke-width="8" stroke-linejoin="round"/>'
            f'<rect x="170" y="258" width="60" height="76" rx="18" fill="{skin}" stroke="{K}" stroke-width="8"/>'
            f'<path d="M150 326 L200 378 L250 326" fill="none" stroke="{K}" stroke-width="8" stroke-linejoin="round" stroke-linecap="round"/>')
    head = (f'<g class="head">{hair_back(style, hair)}'
            f'<circle cx="97" cy="186" r="21" fill="{skin}" stroke="{K}" stroke-width="8"/><circle cx="303" cy="186" r="21" fill="{skin}" stroke="{K}" stroke-width="8"/>'
            f'<ellipse cx="200" cy="172" rx="105" ry="112" fill="{skin}" stroke="{K}" stroke-width="8"/>'
            + (f'<path d="M108 214 C118 300 282 300 292 214 C272 268 128 268 108 214 Z" fill="{K}" opacity=".13"/>' if stubble else "")
            + f'<circle cx="132" cy="218" r="20" fill="#E8725B" opacity=".4"/><circle cx="268" cy="218" r="20" fill="#E8725B" opacity=".4"/>'
            f'{hair_front(style, hair)}{eyes(eye, look, skin)}{brows(br)}'
            f'<path d="M200 188 q9 14 -4 19" fill="none" stroke="{K}" stroke-width="6" stroke-linecap="round" opacity=".7"/>'
            f'{mouth(mo)}</g>')
    arms = arm("L", lh, shirt, skin, "armL") + arm("R", rh, shirt, skin, "armR") + held
    svg = '<svg viewBox="0 0 400 560" xmlns="http://www.w3.org/2000/svg" style="width:100%;height:100%;overflow:visible">'
    return (f'<div class="char c-{cid}" style="{st};z-index:{zb}">{svg}{body}{head}</svg></div>'
            f'<div class="char c-{cid}" style="{st};z-index:{za}">{svg}{arms}</svg></div>')


def martin(cid, x, y, s, **o):
    return char(cid, x, y, s, stubble=True, **o)


# ------------------------------------------------------------------ props (scene coords 1080x1920)
def S(inner, z=1, cls=""):
    return (f'<svg class="layer {cls}" style="z-index:{z}" viewBox="0 0 1080 1920" xmlns="http://www.w3.org/2000/svg">{inner}</svg>')


def wall(c, floor=None):
    return f'<rect width="1080" height="1920" fill="{c}"/>' + (f'<rect y="1500" width="1080" height="420" fill="{floor}"/>' if floor else "")


def table(ty=1150, c="#B5723F", top="#C98850"):
    planks = "".join(f'<path d="M0 {ty + 26 + k * 150} H1080" stroke="{K}" stroke-width="4" opacity=".22"/>' for k in range(1, 6))
    return S(f'<rect y="{ty}" width="1080" height="{1920 - ty}" fill="{c}"/><rect y="{ty}" width="1080" height="28" fill="{top}"/>'
             f'{planks}<path d="M0 {ty} H1080" stroke="{K}" stroke-width="8"/>', z=3)


def window(x, y, w, h, night=True):
    sky, bld = ("#262E48", "#161B30") if night else ("#BFDCE2", "#98B6BC")
    b = ""
    cols = [(0.04, 0.5), (0.26, 0.72), (0.5, 0.42), (0.72, 0.62)]
    for k, (fx, fh) in enumerate(cols):
        bx, bw, bh = x + fx * w, 0.22 * w, fh * h
        b += f'<rect x="{bx:.0f}" y="{y + h - bh:.0f}" width="{bw:.0f}" height="{bh:.0f}" fill="{bld}"/>'
        if night:
            for r in range(int(bh // 44)):
                for cix in range(2):
                    if (k + r + cix) % 3:
                        b += f'<rect x="{bx + 12 + cix * 28:.0f}" y="{y + h - bh + 14 + r * 44:.0f}" width="14" height="18" fill="#F2B631"/>'
    return (f'<rect x="{x}" y="{y}" width="{w}" height="{h}" fill="{sky}"/>{b}'
            f'<rect x="{x}" y="{y}" width="{w}" height="{h}" fill="none" stroke="{K}" stroke-width="10"/>'
            f'<path d="M{x + w / 2} {y} V{y + h} M{x} {y + h / 2} H{x + w}" stroke="{K}" stroke-width="7"/>'
            f'<rect x="{x - 14}" y="{y + h}" width="{w + 28}" height="18" fill="#E9DDBF" stroke="{K}" stroke-width="7"/>')


def lamp(cx, y=470, c="#E8A33D"):
    return (f'<circle cx="{cx}" cy="{y + 60}" r="230" fill="#FFD27A" opacity=".16"/><path d="M{cx} 0 V{y}" stroke="{K}" stroke-width="7"/>'
            f'<path d="M{cx - 30} {y} H{cx + 30} L{cx + 88} {y + 70} H{cx - 88} Z" fill="{c}" stroke="{K}" stroke-width="8" stroke-linejoin="round"/>'
            f'<ellipse cx="{cx}" cy="{y + 72}" rx="30" ry="12" fill="#FFE9A8" stroke="{K}" stroke-width="6"/>')


def clock(x, y, txt):
    return (f'<rect x="{x}" y="{y}" width="210" height="92" rx="16" fill="#2B2430" stroke="{K}" stroke-width="8"/>'
            f'<text x="{x + 105}" y="{y + 67}" text-anchor="middle" font-family="BC" font-weight="800" font-size="64" fill="#FF8A3D">{txt}</text>')


def frame(x, y):
    return (f'<rect x="{x}" y="{y}" width="170" height="130" fill="#E9DDBF" stroke="{K}" stroke-width="8"/>'
            f'<path d="M{x + 16} {y + 112} l40 -58 l28 34 l22 -24 l44 48 Z" fill="#7F9A6B" stroke="{K}" stroke-width="6" stroke-linejoin="round"/>'
            f'<circle cx="{x + 128}" cy="{y + 40}" r="13" fill="#F2B631"/>')


def poster(x, y, rot=0):
    return (f'<g transform="rotate({rot} {x + 75} {y + 95})"><rect x="{x}" y="{y}" width="150" height="190" fill="#F3EAD3" stroke="{K}" stroke-width="7"/>'
            f'<text x="{x + 75}" y="{y + 118}" text-anchor="middle" font-family="BC" font-weight="800" font-size="88" fill="#B0553A">IA</text>'
            f'<path d="M{x + 30} {y + 150} h90" stroke="{K}" stroke-width="5" opacity=".4"/></g>')


def robot(cx, cy, s=1.0, sleep=True, web=False):
    e = (f'<path d="M-30 -2 h22 M8 -2 h22" stroke="{K}" stroke-width="7" stroke-linecap="round"/>' if sleep else
         f'<circle cx="-19" cy="-4" r="10" fill="{K}"/><circle cx="19" cy="-4" r="10" fill="{K}"/>')
    m = f'<path d="M-16 22 h32" stroke="{K}" stroke-width="6" stroke-linecap="round"/>' if sleep else \
        f'<path d="M-18 18 q18 16 36 0" fill="none" stroke="{K}" stroke-width="6" stroke-linecap="round"/>'
    w = (f'<g stroke="{K}" stroke-width="3" opacity=".55" fill="none"><path d="M-62 -52 L-22 -20 M-62 -52 L-62 -2 M-62 -52 L-14 -52 M-62 -22 Q-44 -26 -38 -52 M-62 -36 Q-52 -38 -50 -52"/></g>'
         if web else "")
    return (f'<g transform="translate({cx} {cy}) scale({s})"><path d="M0 -44 V-64" stroke="{K}" stroke-width="6"/><circle cx="0" cy="-70" r="9" fill="#FF8A3D" stroke="{K}" stroke-width="5"/>'
            f'<rect x="-52" y="-44" width="104" height="88" rx="22" fill="{"#9AA3B5" if sleep else "#8FD0C0"}" stroke="{K}" stroke-width="7"/>{e}{m}{w}</g>')


def laptop_front(x, y, w, inner=""):
    h = w * 0.64
    return (f'<rect x="{x}" y="{y}" width="{w}" height="{h:.0f}" rx="16" fill="#2B2430" stroke="{K}" stroke-width="8"/>'
            f'<rect x="{x + 16}" y="{y + 16}" width="{w - 32}" height="{h - 32:.0f}" rx="6" fill="#EFE6D2"/>{inner}'
            f'<path d="M{x - 26} {y + h:.0f} H{x + w + 26} L{x + w + 6} {y + h + 26:.0f} H{x - 6} Z" fill="#8A8FA0" stroke="{K}" stroke-width="8" stroke-linejoin="round"/>')


def laptop_back(x, y, w):
    h = w * 0.66
    return (f'<rect x="{x}" y="{y}" width="{w}" height="{h:.0f}" rx="16" fill="#3A3F52" stroke="{K}" stroke-width="8"/>'
            f'<circle cx="{x + w / 2}" cy="{y + h / 2:.0f}" r="16" fill="#8A8FA0"/>'
            f'<path d="M{x - 24} {y + h:.0f} H{x + w + 24} L{x + w + 6} {y + h + 22:.0f} H{x - 6} Z" fill="#8A8FA0" stroke="{K}" stroke-width="8" stroke-linejoin="round"/>')


def mate(x, y):
    return (f'<path d="M{x + 36} {y - 10} L{x + 70} {y - 86}" stroke="#C9CDD6" stroke-width="8" stroke-linecap="round"/>'
            f'<path d="M{x} {y} Q{x - 8} {y + 84} {x + 36} {y + 88} Q{x + 80} {y + 84} {x + 72} {y} Z" fill="#7A4A2B" stroke="{K}" stroke-width="8" stroke-linejoin="round"/>'
            f'<ellipse cx="{x + 36}" cy="{y}" rx="37" ry="13" fill="#7F9A4E" stroke="{K}" stroke-width="7"/>')


def sweat(x, y, cls="sweat"):
    return f'<path class="{cls}" d="M{x} {y} q-16 26 0 34 q16 -8 0 -34Z" fill="#9FD8EE" stroke="{K}" stroke-width="5" stroke-linejoin="round"/>'


def sparkle(x, y, r, cls="spark"):
    return (f'<path class="{cls}" d="M{x} {y - r} Q{x + r * .18} {y - r * .18} {x + r} {y} Q{x + r * .18} {y + r * .18} {x} {y + r} '
            f'Q{x - r * .18} {y + r * .18} {x - r} {y} Q{x - r * .18} {y - r * .18} {x} {y - r}Z" fill="#F2B631" stroke="{K}" stroke-width="5" stroke-linejoin="round"/>')


def bubble(bid, x, y, text, tail="l"):
    return f'<div class="bub" id="{bid}" style="left:{x}px;top:{y}px">{text}<i class="tail {tail}"></i></div>'


def title(tid, l1, l2):
    return f'<div class="ttl" id="{tid}"><span>{l1}</span><span>{l2}</span></div>'


def scene(i, inner, first=False):
    v = ' style="visibility: visible"' if first else ""
    return f'<div class="scene" id="s{i}"{v}><div class="inner">{inner}</div></div>'


# ------------------------------------------------------------------ scenes
def build_scenes(T, D, V):
    H = []
    NIGHT, OFFICE = "#5E5470", "#D7C7A1"

    def idle(cid, i, k=0):
        js(f'idle("{cid}", {T[i]}, {D[i]}, {k});')

    # 0 — hook: 23:00, sigue con el celular
    t, d = T[0], D[0]
    phone = (f'<g class="held"><rect x="262" y="328" width="92" height="150" rx="16" fill="#2B2430" stroke="{K}" stroke-width="8" transform="rotate(-8 308 403)"/>'
             f'<rect x="274" y="342" width="68" height="112" rx="6" fill="#BFE3D8" transform="rotate(-8 308 403)"/></g>')
    H.append(scene(0, S(wall(NIGHT) + window(90, 500, 300, 340) + clock(810, 740, "23:00") + lamp(540, 380))
                   + martin("m0", 250, 396, 1.45, eye="tired", mo="flat", br="sad", look=(8, 8), rh=(300, 440), held=phone)
                   + table()
                   + S(laptop_front(60, 1030, 250, robot(185, 1118, 0.9, sleep=True)) +
                       '<text class="zz" x="250" y="1010" font-family="BC" font-weight="800" font-size="54" fill="#EFE6D2">z z</text>', z=5)
                   + bubble("b0", 690, 528, "¿y la IA?", "l") + title("t0", "Pagó la IA y sigue", f'trabajando <b>igual</b>'), first=True))
    idle("m0", 0)
    js(f'blink("m0", {t + 1.6}); blink("m0", {t + 4.2});')
    js(f'tl.fromTo("#t0 span", {{ yPercent: 40, opacity: 0 }}, {{ yPercent: 0, opacity: 1, duration: 0.4, ease: "back.out(1.6)", stagger: 0.1, immediateRender: false }}, {t + 0.02});')
    js(f'tl.fromTo(".c-m0 .held", {{ rotation: -3 }}, {{ rotation: 3, duration: 0.5, ease: "sine.inOut", yoyo: true, repeat: {int(d / 0.5)}, svgOrigin: "308 403" }}, {t});')
    js(f'tl.fromTo("#s0 .zz", {{ y: 0, opacity: 0.2 }}, {{ y: -26, opacity: 1, duration: 1.1, ease: "sine.inOut", yoyo: true, repeat: {int(d / 1.1)} }}, {t});')
    js(f'pop("#b0", {t + V[0] * 0.45});')

    # 1 — se la vendieron como magia
    t, d = T[1], D[1]
    H.append(scene(1, S(wall(OFFICE) + window(720, 470, 290, 300, night=False) + frame(110, 520))
                   + char("v1", 10, 526, 1.2, skin="#F0C29E", hair="#2A2028", style="slick", shirt="#B46AA6", eye="happy", mo="open", rh=(360, 330))
                   + martin("m1", 590, 526, 1.2, eye="normal", mo="o", br="up", look=(-9, 4))
                   + table()
                   + S(laptop_front(400, 985, 270, robot(535, 1078, 0.95, sleep=False)) + sparkle(380, 960, 34) + sparkle(700, 930, 26) + sparkle(560, 900, 20), z=5)
                   + bubble("b1", 90, 400, "se hace todo solo", "l")))
    idle("v1", 1, 0); idle("m1", 1, 1)
    js(f'pop("#b1", {t + 0.35}); blink("m1", {t + 1.3});')
    js(f'tl.fromTo("#s1 .spark", {{ scale: 0, rotation: -40 }}, {{ scale: 1, rotation: 0, duration: 0.4, ease: "back.out(3)", stagger: 0.14, transformOrigin: "50% 50%", immediateRender: true }}, {t + 0.25});')
    js(f'tl.to("#s1 .spark", {{ scale: 0.6, duration: 0.4, ease: "sine.inOut", yoyo: true, repeat: {int(d / 0.4)}, stagger: 0.12, transformOrigin: "50% 50%" }}, {t + 0.9});')
    js(f'tl.fromTo(".c-v1 .armR", {{ rotation: 8 }}, {{ rotation: -6, duration: 0.45, ease: "sine.inOut", yoyo: true, repeat: {int(d / 0.45)}, svgOrigin: "318 372" }}, {t});')

    # 2 — sonaba lógico
    t, d = T[2], D[2]
    H.append(scene(2, S(wall(OFFICE) + poster(110, 520, -5) + poster(290, 560, 4) + poster(800, 530, 6))
                   + martin("m2", 250, 396, 1.45, eye="normal", mo="smile", br="up", look=(8, -9), rh=(246, 292))
                   + table() + bubble("b2", 600, 430, "dale, la quiero", "l")))
    idle("m2", 2)
    js(f'pop("#b2", {t + V[2] * 0.45}); blink("m2", {t + 0.9});')
    js(f'tl.fromTo("#s2 .layer g", {{ y: -30, opacity: 0 }}, {{ y: 0, opacity: 1, duration: 0.4, ease: "back.out(2)", stagger: 0.12, immediateRender: true }}, {t + 0.1});')

    # 3 — le instalaron un chat y se fueron
    t, d = T[3], D[3]
    door = (f'<rect x="770" y="560" width="270" height="600" fill="#F3E6BE" stroke="{K}" stroke-width="10"/>'
            f'<path d="M770 560 L690 600 V1160 H770 Z" fill="#8A5A36" stroke="{K}" stroke-width="8" stroke-linejoin="round"/><circle cx="712" cy="880" r="10" fill="#F2B631" stroke="{K}" stroke-width="4"/>')
    H.append(scene(3, S(wall(OFFICE) + frame(120, 520) + door)
                   + char("v3", 740, 712, 0.84, skin="#F0C29E", hair="#2A2028", style="slick", shirt="#B46AA6", eye="happy", mo="open", rh=(380, 170))
                   + martin("m3", 20, 496, 1.25, eye="normal", mo="flat", br="n", look=(10, 2))
                   + table()
                   + S(laptop_front(420, 1010, 250, robot(545, 1096, 0.9, sleep=False)), z=5)
                   + bubble("b3", 690, 560, "¡listo!", "r")))
    idle("m3", 3, 1)
    js(f'pop("#b3", {t + 0.4}); blink("m3", {t + 1.2});')
    js(f'tl.fromTo(".c-v3 .armR", {{ rotation: -14 }}, {{ rotation: 14, duration: 0.22, ease: "sine.inOut", yoyo: true, repeat: {int(d / 0.22)}, svgOrigin: "318 372" }}, {t});')
    js(f'tl.to(".c-v3", {{ x: 60, opacity: 0, duration: 0.5, ease: "power2.in" }}, {t + V[3] * 0.72});')

    # 4 — los pedidos seguían entrando por WhatsApp
    t, d = T[4], D[4]
    msgs = ["¿me pasás precio?", "¿tenés stock?", "¿me mandás la factura?", "hola??", "¿cuándo llega?"]
    chat = "".join(
        f'<g class="msg"><rect x="345" y="{600 + k * 118}" width="{64 + len(m) * 17}" height="92" rx="24" fill="#fff" stroke="{K}" stroke-width="6"/>'
        f'<text x="372" y="{660 + k * 118}" font-family="BC" font-weight="700" font-size="44" fill="{K}">{m}</text></g>' for k, m in enumerate(msgs))
    ph = (f'<rect x="290" y="420" width="500" height="900" rx="56" fill="#2B2430" stroke="{K}" stroke-width="10"/>'
          f'<rect x="316" y="462" width="448" height="816" rx="26" fill="#E7DFC9"/>'
          f'<rect x="316" y="462" width="448" height="104" rx="26" fill="#3E8E7A"/><rect x="316" y="520" width="448" height="46" fill="#3E8E7A"/>'
          f'<text x="350" y="534" font-family="BC" font-weight="800" font-size="52" fill="#fff">Pedidos</text>{chat}'
          f'<g class="badge"><circle cx="790" cy="440" r="82" fill="#E0412F" stroke="{K}" stroke-width="9"/>'
          f'<text id="n47" x="790" y="472" text-anchor="middle" font-family="BC" font-weight="800" font-size="96" fill="#fff">47</text></g>'
          f'<path d="M240 1200 Q200 1420 330 1560 L700 1560 Q820 1400 800 1250 Q760 1230 740 1290 L740 1330 H330 L330 1230 Q290 1150 240 1200Z" fill="{SKIN}" stroke="{K}" stroke-width="9" stroke-linejoin="round"/>'
          f'<rect x="200" y="1540" width="680" height="400" fill="{SHIRT}" stroke="{K}" stroke-width="9"/>')
    H.append(scene(4, S(wall("#7A4A2B") + '<circle cx="540" cy="860" r="640" fill="#9A6238" opacity=".5"/>') + S(ph, z=4, cls="phone")))
    js(f'tl.fromTo("#s4 .msg", {{ scale: 0.4, opacity: 0 }}, {{ scale: 1, opacity: 1, duration: 0.28, ease: "back.out(2.2)", stagger: {max(0.2, (V[4] - 0.5) / 5):.2f}, transformOrigin: "0% 100%", immediateRender: true }}, {t + 0.12});')
    js(f'tl.fromTo("#s4 .badge", {{ scale: 0 }}, {{ scale: 1, duration: 0.4, ease: "back.out(3)", svgOrigin: "790 440", immediateRender: true }}, {t + 0.2});')
    js(f'count("n47", 9, 47, {t + 0.3}, {V[4] - 0.3:.2f});')
    js(f'tl.fromTo("#s4 .phone", {{ rotation: -1.6 }}, {{ rotation: 1.6, duration: 0.09, ease: "sine.inOut", yoyo: true, repeat: {int(d / 0.09)}, transformOrigin: "50% 60%" }}, {t});')

    # 5 — la planilla la seguía cargando él
    t, d = T[5], D[5]
    H.append(scene(5, S(wall(NIGHT) + window(700, 480, 300, 340) + clock(110, 560, "22:40") + lamp(430, 360))
                   + martin("m5", 250, 396, 1.45, eye="tired", mo="frown", br="sad", look=(0, 12), lh=(150, 548), rh=(250, 548))
                   + table()
                   + S(laptop_back(370, 1000, 340) + mate(820, 1070) + sweat(700, 610), z=5)
                   + bubble("b5", 700, 440, "uf…", "l")))
    idle("m5", 5)
    js(f'pop("#b5", {t + V[5] * 0.5}); blink("m5", {t + 0.8});')
    js(f'tl.fromTo(".c-m5 .armL", {{ y: 0 }}, {{ y: -7, duration: 0.1, yoyo: true, repeat: {int(d / 0.1)}, ease: "none" }}, {t});')
    js(f'tl.fromTo(".c-m5 .armR", {{ y: -7 }}, {{ y: 0, duration: 0.13, yoyo: true, repeat: {int(d / 0.13)}, ease: "none" }}, {t});')
    js(f'tl.fromTo("#s5 .sweat", {{ y: -10, opacity: 0 }}, {{ y: 46, opacity: 1, duration: 0.9, ease: "power1.in", repeat: {int(d / 0.9)} }}, {t + 0.2});')

    # 6 — los presupuestos, a mano (cenital)
    t, d = T[6], D[6]
    rows = "".join(f'<path class="wr" d="M350 {760 + k * 92} H{640 + (k * 37) % 90}" stroke="{K}" stroke-width="9" stroke-linecap="round" opacity=".75"/>'
                   f'<text class="wn" x="760" y="{776 + k * 92}" text-anchor="end" font-family="BC" font-weight="700" font-size="50" fill="{K}">$ {[48, 125, 9, 310][k]}.000</text>'
                   for k in range(4))
    planks = "".join(f'<path d="M{k * 216} 0 V1920" stroke="{K}" stroke-width="5" opacity=".22"/>' for k in range(1, 5))
    keys = "".join(f'<rect x="{96 + (k % 3) * 58}" y="{1010 + (k // 3) * 58}" width="44" height="44" rx="8" fill="#E7DFC9" stroke="{K}" stroke-width="4"/>' for k in range(9))
    H.append(scene(6, S(wall("#B5723F") + planks
                        + f'<g transform="rotate(-4 540 860)"><rect x="290" y="560" width="520" height="680" fill="#F3EAD3" stroke="{K}" stroke-width="8"/>'
                          f'<text x="330" y="660" font-family="BC" font-weight="800" font-size="60" fill="#B0553A">PRESUPUESTO</text>'
                          f'<path d="M330 690 H770" stroke="{K}" stroke-width="5" opacity=".4"/>{rows}</g>'
                        + f'<rect x="70" y="880" width="210" height="330" rx="22" fill="#3A3F52" stroke="{K}" stroke-width="8"/><rect x="92" y="904" width="166" height="76" rx="8" fill="#BFE3D8" stroke="{K}" stroke-width="5"/>{keys}'
                        + mate(150, 520))
                   + S(f'<g class="hand"><path d="M1180 1560 Q980 1420 800 1150" fill="none" stroke="{K}" stroke-width="150" stroke-linecap="round"/>'
                       f'<path d="M1180 1560 Q980 1420 800 1150" fill="none" stroke="{SHIRT}" stroke-width="132" stroke-linecap="round"/>'
                       f'<path d="M690 1010 L790 1170" stroke="#F2B631" stroke-width="22" stroke-linecap="round"/><path d="M690 1010 L676 986" stroke="{K}" stroke-width="12" stroke-linecap="round"/>'
                       f'<circle cx="790" cy="1140" r="74" fill="{SKIN}" stroke="{K}" stroke-width="9"/></g>', z=4)))
    step = max(0.3, (V[6] + 0.2) / 4)
    js(f'tl.fromTo("#s6 .wr", {{ scaleX: 0 }}, {{ scaleX: 1, duration: {step * 0.8:.2f}, ease: "none", stagger: {step:.2f}, transformOrigin: "0% 50%", immediateRender: true }}, {t + 0.05});')
    js(f'tl.fromTo("#s6 .wn", {{ opacity: 0 }}, {{ opacity: 1, duration: 0.1, stagger: {step:.2f}, immediateRender: true }}, {t + 0.05 + step * 0.8:.2f});')
    for k in range(4):
        js(f'tl.fromTo("#s6 .hand", {{ x: -330, y: {-250 + k * 92} }}, {{ x: {-40 + (k * 37) % 90}, y: {-270 + k * 92}, duration: {step * 0.8:.2f}, ease: "none", immediateRender: {"true" if k == 0 else "false"} }}, {t + 0.05 + k * step:.2f});')

    # 7 — la herramienta andaba, el problema era otro
    t, d = T[7], D[7]
    H.append(scene(7, S(wall(NIGHT) + frame(760, 500) + lamp(300, 360))
                   + martin("m7", 10, 446, 1.35, eye="normal", mo="flat", br="up", look=(11, 6), lh=(120, 300))
                   + table()
                   + S(laptop_front(560, 880, 440, robot(780, 1030, 1.5, sleep=True, web=True)) +
                       '<text class="zz" x="900" y="950" font-family="BC" font-weight="800" font-size="60" fill="#46291A">z z z</text>', z=5)
                   + bubble("b7", 330, 430, "¿entonces?", "l")))
    idle("m7", 7)
    js(f'pop("#b7", {t + V[7] * 0.5}); blink("m7", {t + 1.0});')
    js(f'tl.fromTo(".c-m7 .armL", {{ rotation: 0 }}, {{ rotation: 7, duration: 0.5, ease: "sine.inOut", yoyo: true, repeat: {int(d / 0.5)}, svgOrigin: "82 372" }}, {t});')
    js(f'tl.fromTo("#s7 .zz", {{ y: 0, opacity: 0.3 }}, {{ y: -22, opacity: 1, duration: 1.0, ease: "sine.inOut", yoyo: true, repeat: {int(d / 1.0)} }}, {t});')

    # 8/9 — la pizarra: antes / ahora
    def board(i, now):
        names = ["PEDIDO", "CARGA", "FACTURA"] if now else ["PEDIDO", "WHATSAPP", "PLANILLA", "FACTURA"]
        n = len(names)
        y0, gap = (560, 190) if now else (540, 148)
        boxes, lines = "", ""
        for k, nm in enumerate(names):
            y = y0 + k * gap
            fill = "#CFE8D8" if now else "#F6D9C8"
            boxes += (f'<g class="bx"><rect x="120" y="{y}" width="350" height="108" rx="20" fill="{fill}" stroke="{K}" stroke-width="7"/>'
                      f'<text x="295" y="{y + 74}" text-anchor="middle" font-family="BC" font-weight="800" font-size="58" fill="{K}">{nm}</text></g>')
            if now:
                if k < n - 1:
                    lines += f'<path class="ar" d="M295 {y + 114} V{y + gap - 14} m-22 -24 l22 26 l22 -26" fill="none" stroke="#3E8E7A" stroke-width="12" stroke-linecap="round" stroke-linejoin="round"/>'
                boxes += (f'<g class="ok"><circle cx="500" cy="{y + 20}" r="34" fill="#3E8E7A" stroke="{K}" stroke-width="6"/>'
                          f'<path d="M484 {y + 20} l12 13 l22 -24" fill="none" stroke="#fff" stroke-width="8" stroke-linecap="round" stroke-linejoin="round"/></g>')
            else:
                lines += f'<path class="ar" d="M476 {y + 54} L690 745" fill="none" stroke="#E0412F" stroke-width="9" stroke-linecap="round" stroke-dasharray="4 18"/>'
        face = ('<g transform="translate(600 560) scale(1.05)"><g class="mh">'
                + f'<circle cx="97" cy="186" r="21" fill="{SKIN}" stroke="{K}" stroke-width="8"/><circle cx="303" cy="186" r="21" fill="{SKIN}" stroke="{K}" stroke-width="8"/>'
                  f'<ellipse cx="200" cy="172" rx="105" ry="112" fill="{SKIN}" stroke="{K}" stroke-width="8"/>'
                  f'<path d="M108 214 C118 300 282 300 292 214 C272 268 128 268 108 214 Z" fill="{K}" opacity=".13"/>'
                + hair_front("short", HAIR) + (eyes("happy", (0, 0), SKIN) + brows("n") + mouth("open") if now else
                                               eyes("wide", (-8, 0), SKIN) + brows("sad") + mouth("wavy")) + '</g></g>')
        extra = "" if now else sweat(1010, 640, "sweat") + sweat(640, 700, "sweat")
        head = "AHORA" if now else "ANTES"
        return scene(i, S(wall(OFFICE) + f'<rect x="60" y="400" width="960" height="800" rx="18" fill="#FBF6E6" stroke="{K}" stroke-width="12"/>'
                          f'<rect x="60" y="1200" width="960" height="26" fill="#8A5A36" stroke="{K}" stroke-width="7"/>'
                          f'<text x="120" y="492" font-family="BC" font-weight="800" font-size="56" fill="{"#3E8E7A" if now else "#E0412F"}" letter-spacing="6">{head}</text>'
                          + lines + boxes + face + extra)
                     + bubble(f"b{i}", 560, 1060 if now else 1040, "de punta a punta" if now else "todo pasa por mí", "u"))

    t, d = T[8], D[8]
    H.append(board(8, False))
    js(f'tl.fromTo("#s8 .bx", {{ x: -60, opacity: 0 }}, {{ x: 0, opacity: 1, duration: 0.3, ease: "back.out(1.6)", stagger: 0.1, immediateRender: true }}, {t + 0.05});')
    js(f'tl.fromTo("#s8 .ar", {{ opacity: 0 }}, {{ opacity: 1, duration: 0.2, stagger: 0.12, immediateRender: true }}, {t + 0.5});')
    js(f'tl.fromTo("#s8 .mh", {{ x: -5 }}, {{ x: 5, duration: 0.07, yoyo: true, repeat: {int((d - 0.9) / 0.07)}, ease: "none" }}, {t + 0.9});')
    js(f'tl.fromTo("#s8 .sweat", {{ y: -10, opacity: 0 }}, {{ y: 50, opacity: 1, duration: 0.8, ease: "power1.in", stagger: 0.3, repeat: {int(d / 0.8)} }}, {t + 0.7});')
    js(f'pop("#b8", {t + V[8] * 0.55});')
    t, d = T[9], D[9]
    H.append(board(9, True))
    js(f'tl.fromTo("#s9 .bx", {{ scale: 0.7, opacity: 0 }}, {{ scale: 1, opacity: 1, duration: 0.3, ease: "back.out(2)", stagger: {V[9] * 0.22:.2f}, transformOrigin: "50% 50%", immediateRender: true }}, {t + V[9] * 0.3:.2f});')
    js(f'tl.fromTo("#s9 .ar", {{ opacity: 0, y: -20 }}, {{ opacity: 1, y: 0, duration: 0.25, stagger: {V[9] * 0.22:.2f}, immediateRender: true }}, {t + V[9] * 0.42:.2f});')
    js(f'tl.fromTo("#s9 .ok", {{ scale: 0 }}, {{ scale: 1, duration: 0.3, ease: "back.out(3)", stagger: {V[9] * 0.22:.2f}, transformOrigin: "50% 50%", immediateRender: true }}, {t + V[9] * 0.38:.2f});')
    js(f'tl.fromTo("#s9 .mh", {{ rotation: -3 }}, {{ rotation: 3, duration: 0.6, ease: "sine.inOut", yoyo: true, repeat: {int(d / 0.6)}, svgOrigin: "200 180" }}, {t});')
    js(f'pop("#b9", {t + V[9] * 0.72});')

    # 10 — cena con su familia
    t, d = T[10], D[10]
    plates = "".join(f'<ellipse cx="{x}" cy="1290" rx="110" ry="34" fill="#F3EAD3" stroke="{K}" stroke-width="7"/><ellipse cx="{x}" cy="1284" rx="62" ry="18" fill="{c}" stroke="{K}" stroke-width="5"/>'
                     for x, c in [(200, "#D98A4E"), (540, "#D98A4E"), (870, "#C9B64E")])
    H.append(scene(10, S(wall("#A8543A") + window(80, 480, 250, 280) + clock(810, 430, "21:00") + lamp(540, 400))
                   + char("w10", -30, 608, 1.1, skin="#C98862", hair="#2A2028", style="long", shirt="#6E9B7B", eye="happy", mo="smile", look=(6, 0))
                   + martin("m10", 320, 608, 1.1, eye="happy", mo="open", rh=(330, 300))
                   + char("k10", 700, 738, 0.85, skin="#E2A77A", hair="#5A3A25", style="kid", shirt="#E2B33F", eye="normal", mo="open", br="up", look=(-9, -4))
                   + table(1180, "#8A5A36", "#A36B40")
                   + S(plates + f'<rect x="610" y="1218" width="70" height="42" rx="8" fill="#2B2430" stroke="{K}" stroke-width="6"/>', z=5)
                   + bubble("b10a", 610, 610, "¿y el celu?", "r") + bubble("b10b", 250, 470, "trabajando solo", "l")))
    idle("w10", 10, 0); idle("m10", 10, 1); idle("k10", 10, 2)
    js(f'pop("#b10a", {t + V[10] * 0.5}); pop("#b10b", {t + V[10] * 0.72}); blink("k10", {t + 1.4}); blink("w10", {t + 2.6});')
    js(f'tl.fromTo(".c-m10 .armR", {{ rotation: -8 }}, {{ rotation: 8, duration: 0.5, ease: "sine.inOut", yoyo: true, repeat: {int(d / 0.5)}, svgOrigin: "318 372" }}, {t});')

    # 11 — pregunta final
    t, d = T[11], D[11]
    shelf = "".join(f'<rect x="{60 + k * 250}" y="640" width="210" height="14" fill="#8A5A36" stroke="{K}" stroke-width="5"/>'
                    + "".join(f'<rect x="{78 + k * 250 + j * 46}" y="{584 - (j % 2) * 14}" width="34" height="{56 + (j % 2) * 14}" rx="6" fill="{["#B0553A", "#7F9A6B", "#E2B33F", "#8FB7D6"][(j + k) % 4]}" stroke="{K}" stroke-width="5"/>' for j in range(4))
                    for k in range(4))
    H.append(scene(11, S(wall(NIGHT) + shelf)
                   + char("a11", -40, 608, 1.1, skin="#B9774F", hair="#2A2028", style="curly", shirt="#B0553A", eye="tired", mo="flat", br="sad")
                   + char("c11", 700, 608, 1.1, skin="#F0C29E", hair="#B0553A", style="long", shirt="#6E9B7B", eye="tired", mo="wavy", br="sad")
                   + char("b11", 320, 568, 1.1, skin="#E2A77A", hair="#3A3F52", style="cap", shirt="#E2B33F", eye="wide", mo="frown", br="sad", zb=2)
                   + table(1180, "#8A5A36", "#A36B40")
                   + S(sweat(300, 700) + sweat(1010, 720), z=5)
                   + title("t11", "¿Tu IA trabaja,", "o trabajás <b>vos</b>?")))
    idle("a11", 11, 0); idle("b11", 11, 1); idle("c11", 11, 2)
    js(f'blink("a11", {t + 0.9}); blink("c11", {t + 1.7}); blink("b11", {t + 2.3});')
    js(f'tl.fromTo("#t11 span", {{ yPercent: 40, opacity: 0 }}, {{ yPercent: 0, opacity: 1, duration: 0.4, ease: "back.out(1.6)", stagger: 0.12, immediateRender: true }}, {t + 0.1});')
    js(f'tl.fromTo("#s11 .sweat", {{ y: -10, opacity: 0 }}, {{ y: 46, opacity: 1, duration: 0.9, ease: "power1.in", stagger: 0.35, repeat: {int(d / 0.9)} }}, {t + 0.3});')

    # 12 — cierre de marca
    t, v = T[12], V[12]
    H.append(f"""<div class="scene brand" id="s12">
  <div class="abs logo" id="logo">{ba.PYR.format(id="lg", w="3.2")}</div>
  <div class="abs wm"><span>A</span><span>X</span><span>I</span><span>S</span></div>
  <div class="abs agency mono" id="agency"><span>Agency</span></div>
  <div class="abs tag serif" id="tag">Que la tecnología trabaje por vos.</div>
  <div class="abs cta-l mono" id="ctal">Comentá esta palabra</div>
  <div class="abs cbox" id="cbox"><span class="av">{ba.PYR.format(id="lg2", w="9")}</span><span class="ty"><span id="typed"></span><i id="caret"></i></span><span class="send" id="send">{ba.ARROW}</span></div>
  <div class="abs cta-s" id="ctas">y te decimos por dónde empezar.</div>
  <div class="abs handle mono" id="handle">@axis.cba · Córdoba</div>
</div>""")
    js(f'''tl.fromTo("#logo path", {{ strokeDasharray: 1, strokeDashoffset: 1 }}, {{ strokeDashoffset: 0, duration: 0.6, ease: "power2.inOut", stagger: {{ each: 0.08, from: "end" }}, immediateRender: true }}, {t + 0.05});
tl.fromTo("#s12 .wm span", {{ yPercent: 40, opacity: 0 }}, {{ yPercent: 0, opacity: 1, duration: 0.5, ease: "expo.out", stagger: 0.06, immediateRender: true }}, {t + 0.25});
tl.fromTo("#agency, #tag", {{ opacity: 0, y: 14 }}, {{ opacity: 1, y: 0, duration: 0.5, stagger: 0.15, immediateRender: true }}, {t + 0.55});
tl.fromTo("#ctal", {{ opacity: 0 }}, {{ opacity: 1, duration: 0.3, immediateRender: true }}, {t + 0.3});
tl.fromTo("#cbox", {{ y: 140, opacity: 0, scale: 0.9 }}, {{ y: 0, opacity: 1, scale: 1, duration: 0.55, ease: "back.out(1.5)", immediateRender: true }}, {t + 0.3});
{{ const word = "AUTOMATIZAR", typed = document.getElementById("typed"), o = {{ n: 0 }};
  tl.to(o, {{ n: word.length, duration: 0.7, ease: "none", onUpdate: () => {{ typed.textContent = word.slice(0, Math.round(o.n)); }} }}, {t + 0.55}); }}
tl.to("#caret", {{ opacity: 0, duration: 0.01 }}, {t + 1.5});
tl.fromTo("#send", {{ scale: 1 }}, {{ scale: 1.22, duration: 0.16, yoyo: true, repeat: 1, immediateRender: false }}, {t + 1.5});
tl.fromTo("#ctas, #handle", {{ opacity: 0, y: 20 }}, {{ opacity: 1, y: 0, duration: 0.45, stagger: 0.2, immediateRender: true }}, {t + v * 0.5});
tl.to("#cbox", {{ scale: 1.035, duration: 0.7, ease: "sine.inOut", yoyo: true, repeat: 1 }}, {t + v * 0.85});''')
    return H


def captions(T, V):
    out = []
    for i, (_, cap) in enumerate(LINES):
        if not cap:
            continue
        words = cap.split()
        chunks, cur = [], []
        for w in words:
            cur.append(w)
            plain = " ".join(cur).replace("*", "")
            if len(cur) == 3 or len(plain) >= 15 or w[-1] in ".:,?":
                chunks.append(cur)
                cur = []
        if cur:
            chunks.append(cur)
        total = sum(len(" ".join(c)) for c in chunks)
        t = T[i] + LEAD * 0.6
        span = V[i] + 0.1
        for k, c in enumerate(chunks):
            dur = span * len(" ".join(c)) / total
            html = " ".join(f"<b>{w[1:]}</b>" if w.startswith("*") else w for w in c)
            cid = f"cp{i}_{k}"
            out.append(f'<div class="cap" id="{cid}">{html}</div>')
            end = t + dur if k < len(chunks) - 1 else T[i] + LEAD + V[i] + TAIL - 0.03
            js(f'cap("#{cid}", {t:.3f}, {end:.3f});')
            t += dur
    return "".join(out)


CSS_EXTRA = """
@font-face { font-family: "BC"; src: url("fonts/BarlowCondensed-Bold.woff2") format("woff2"); font-weight: 700; font-display: block; }
@font-face { font-family: "BC"; src: url("fonts/BarlowCondensed-ExtraBold.woff2") format("woff2"); font-weight: 800; font-display: block; }
.scene { background: #5E5470; }
.scene .inner { position: absolute; inset: 0; transform-origin: 50% 45%; }
.layer { position: absolute; left: 0; top: 0; width: 1080px; height: 1920px; overflow: visible; }
.char { position: absolute; }
.bub { position: absolute; z-index: 6; background: #FBF6E6; color: #46291A; border: 7px solid #46291A; border-radius: 34px; padding: 12px 30px 16px;
  font-family: "BC"; font-weight: 700; font-size: 58px; line-height: 1; white-space: nowrap; transform-origin: 20% 100%; }
.bub .tail { position: absolute; width: 34px; height: 34px; background: #FBF6E6; border-right: 7px solid #46291A; border-bottom: 7px solid #46291A; bottom: -24px; transform: rotate(45deg) skew(12deg, 12deg); }
.bub .tail.l { left: 46px; } .bub .tail.r { right: 46px; }
.bub .tail.u { left: 120px; bottom: auto; top: -24px; border: 0; border-left: 7px solid #46291A; border-top: 7px solid #46291A; }
.ttl { position: absolute; left: 0; right: 0; top: 292px; z-index: 8; text-align: center; font-family: "BC"; font-weight: 800; font-size: 96px; line-height: 1.02; color: #FBF6E6;
  -webkit-text-stroke: 16px #46291A; paint-order: stroke fill; letter-spacing: 1px; }
.ttl span { display: block; } .ttl b { color: #FFB23D; font-weight: 800; }
.cap { position: absolute; left: 60px; right: 60px; top: 1296px; z-index: 40; text-align: center; font-family: "BC"; font-weight: 800; font-size: 78px; line-height: 1; color: #FBF6E6;
  -webkit-text-stroke: 14px #46291A; paint-order: stroke fill; visibility: hidden; }
.cap b { color: #FFB23D; font-weight: 800; }
.disc { position: absolute; left: 60px; top: 1410px; z-index: 40; font-family: "BC"; font-weight: 700; font-size: 24px; color: #FBF6E6; opacity: .55; letter-spacing: 1px; }
.grain { position: absolute; inset: 0; z-index: 45; background: url("grain.png"); background-size: 540px 960px; mix-blend-mode: multiply; opacity: .55; pointer-events: none; }
.vig { position: absolute; inset: 0; z-index: 44; background: radial-gradient(ellipse at 50% 42%, transparent 55%, rgba(40,20,10,.38) 100%); pointer-events: none; }
.scene.brand { background: radial-gradient(1000px 900px at 0% 8%, rgba(162,75,232,.30), transparent 68%), radial-gradient(1000px 900px at 100% 12%, rgba(47,170,190,.20), transparent 68%),
  radial-gradient(900px 700px at 50% 100%, rgba(240,69,122,.14), transparent 70%), #0D0D10; z-index: 46; font-family: "CG"; color: #EEE9E0; }
.scene.brand .tag { font-size: 62px; }
"""

JS_HEAD = r"""
const tl = gsap.timeline({ paused: true });
const pop = (sel, at) => tl.fromTo(sel, { scale: 0, rotation: -6 }, { scale: 1, rotation: 0, duration: 0.34, ease: "back.out(2.4)", immediateRender: true }, at);
const blink = (c, at) => tl.to(".c-" + c + " .eyes", { scaleY: 0.1, duration: 0.07, yoyo: true, repeat: 1, svgOrigin: "200 174" }, at);
const idle = (c, t0, d, k) => {
  const p = 1.0 + k * 0.17;
  tl.fromTo(".c-" + c + " .head", { rotation: k % 2 ? 1.8 : -1.8 }, { rotation: k % 2 ? -1.8 : 1.8, duration: p, ease: "sine.inOut", yoyo: true, repeat: Math.ceil(d / p), svgOrigin: "200 290" }, t0);
  tl.fromTo(".c-" + c, { y: 0 }, { y: -7, duration: p * 0.9, ease: "sine.inOut", yoyo: true, repeat: Math.ceil(d / (p * 0.9)) }, t0);
};
const cap = (sel, a, b) => { tl.set(sel, { autoAlpha: 1 }, a); tl.fromTo(sel, { scale: 0.86 }, { scale: 1, duration: 0.16, ease: "back.out(3)" }, a); tl.set(sel, { autoAlpha: 0 }, b); };
const count = (id, from, to, at, dur) => { const o = { v: from }, el = document.getElementById(id);
  tl.to(o, { v: to, duration: dur, ease: "none", onUpdate: () => { el.textContent = Math.round(o.v); } }, at); };
T.forEach((t, i) => {
  if (i > 0) { tl.set("#s" + i, { autoAlpha: 1 }, t); tl.set("#s" + (i - 1), { autoAlpha: 0 }, t); }
  if (i < T.length - 1) {
    tl.fromTo("#s" + i + " .inner", { scale: 1.07 }, { scale: 1, duration: 0.3, ease: "expo.out", immediateRender: i === 0 ? false : true }, t);
    tl.to("#s" + i + " .inner", { scale: 1.035, duration: D[i] - 0.3, ease: "none" }, t + 0.3);
  }
});
tl.set(".disc, .grain, .vig", { autoAlpha: 0 }, T[T.length - 1]);
"""


def synth(dur, events):
    """Light marimba-style bed (C major pentatonic, 112 BPM) + SFX."""
    rng = np.random.default_rng(5)
    n = int(dur * SR)
    bed, sfx = np.zeros(n), np.zeros(n)

    def put(buf, sig, t, g):
        i = max(0, int(t * SR)); j = min(n, i + len(sig))
        if j > i:
            buf[i:j] += sig[: j - i] * g

    def pluck(f, ln=0.5, dec=0.12):
        tt = np.arange(int(ln * SR)) / SR
        return (np.sin(2 * np.pi * f * tt) + 0.35 * np.sin(2 * np.pi * 3 * f * tt) * np.exp(-tt / 0.03)) * np.exp(-tt / dec) * np.minimum(1, tt / 0.003)

    beat = 60 / 112
    scale = [261.63, 293.66, 329.63, 392.0, 440.0, 523.25]
    pat = [0, 2, 3, 2, 4, 3, 2, 1, 0, 2, 3, 5, 4, 3, 2, 3]
    bass = [130.81, 130.81, 110.0, 98.0]
    for s in range(int(dur / (beat / 2)) + 1):
        t0 = s * beat / 2
        put(bed, pluck(scale[pat[s % 16]]), t0, 0.42 if s % 2 == 0 else 0.26)
        if s % 4 == 0:
            put(bed, pluck(bass[(s // 8) % 4], 0.8, 0.3), t0, 0.5)
        if s % 2 == 1:
            hn = int(0.04 * SR); h = rng.standard_normal(hn)
            put(bed, (h - np.convolve(h, np.ones(5) / 5, "same")) * np.exp(-np.arange(hn) / SR / 0.01), t0, 0.05)
    for kind, t0 in events:
        if kind == "pop":
            tt = np.arange(int(0.12 * SR)) / SR
            fr = 500 + 420 * np.exp(-tt / 0.02)
            put(sfx, np.sin(2 * np.pi * np.cumsum(fr) / SR) * np.exp(-tt / 0.035), t0, 0.3)
        elif kind == "cut":
            ln = int(0.16 * SR); x = np.convolve(rng.standard_normal(ln), np.ones(20) / 20, "same")
            put(sfx, x * np.sin(np.linspace(0, np.pi, ln)) ** 2 * 5, t0, 0.14)
        elif kind == "buzz":
            tt = np.arange(int(0.22 * SR)) / SR
            put(sfx, np.sign(np.sin(2 * np.pi * 150 * tt)) * np.exp(-tt / 0.09) * 0.4, t0, 0.2)
        elif kind == "ding":
            tt = np.arange(int(0.9 * SR)) / SR
            put(sfx, (np.sin(2 * np.pi * 880 * tt) + 0.5 * np.sin(2 * np.pi * 1320 * tt)) * np.exp(-tt / 0.25), t0, 0.18)
        elif kind == "impact":
            tt = np.arange(int(0.6 * SR)) / SR
            fr = 40 + 60 * np.exp(-tt / 0.05)
            put(sfx, np.sin(2 * np.pi * np.cumsum(fr) / SR) * np.exp(-tt / 0.2), t0, 0.7)
        elif kind == "tick":
            tt = np.arange(int(0.03 * SR)) / SR
            put(sfx, np.sin(2 * np.pi * 2100 * tt) * np.exp(-tt / 0.006), t0, 0.14)
    bed = bed / (np.max(np.abs(bed)) + 1e-9)
    ba.write_wav(WORK / "bed.wav", bed * 0.5)
    ba.write_wav(WORK / "sfx.wav", sfx)


def build():
    if not (OUT / "index.html").exists():
        subprocess.run(["hyperframes", "init", OUT.name, "--non-interactive", "--example", "blank", "--resolution", "portrait"],
                       cwd=ROOT, check=True, stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    for sub in ("fonts", "vendor"):
        (OUT / sub).mkdir(exist_ok=True)
    for f in (ROOT / "fonts").glob("*.woff2"):
        shutil.copy(f, OUT / "fonts" / f.name)
    shutil.copy(ba.GSAP, OUT / "vendor/gsap.min.js")
    WORK.mkdir(exist_ok=True)
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "lavfi", "-i", "color=c=0xDCDCDC:s=540x960,noise=alls=34:allf=u,format=gray",
                    "-frames:v", "1", str(OUT / "grain.png")], check=True)

    T, D, V, vo = [], [], [], []
    t = 0.0
    for i, (line, _) in enumerate(LINES):
        wav = ba.tts(i, line)
        v = ba.duration(wav)
        d = round((LEAD + v + TAIL + (END_HOLD if i == len(LINES) - 1 else 0)) * 30) / 30
        T.append(round(t, 3)); D.append(d); V.append(round(v, 3))
        vo.append((wav, t + LEAD))
        t += d
    dur = round(t, 3)

    scenes = build_scenes(T, D, V)
    caps = captions(T, V)
    ev = [("cut", s - 0.05) for s in T[1:]] + [("pop", T[0] + V[0] * 0.45), ("pop", T[1] + 0.35), ("pop", T[2] + V[2] * 0.45),
          ("pop", T[3] + 0.4), ("pop", T[5] + V[5] * 0.5), ("pop", T[7] + V[7] * 0.5), ("pop", T[8] + V[8] * 0.55),
          ("ding", T[9] + V[9] * 0.8), ("pop", T[9] + V[9] * 0.72), ("pop", T[10] + V[10] * 0.5), ("pop", T[10] + V[10] * 0.72),
          ("impact", T[12] + 0.05), ("ding", T[12] + 1.5)]
    ev += [("buzz", T[4] + 0.12 + k * max(0.2, (V[4] - 0.5) / 5)) for k in range(5)]
    ev += [("tick", T[12] + 0.55 + k * 0.064) for k in range(11)]
    synth(dur + 0.5, ev)
    ba.mix(vo, dur)

    doc = f"""<!doctype html>
<html lang="es" data-resolution="portrait">
  <head>
    <meta charset="UTF-8" />
    <meta name="viewport" content="width=1080, height=1920" />
    <script src="vendor/gsap.min.js"></script>
    <style>{ba.CSS}{CSS_EXTRA}</style>
  </head>
  <body>
    <div id="root" data-composition-id="main" data-start="0" data-duration="{dur}" data-width="1080" data-height="1920">
{chr(10).join(scenes)}
      {caps}
      <div class="disc">Historia ilustrativa. Info general.</div>
      <div class="vig"></div><div class="grain"></div>
      <audio id="master" class="clip" src="master.m4a" data-start="0" data-duration="{dur}" data-track-index="9" data-volume="1"></audio>
    </div>
    <script>
      const T = {json.dumps(T)}, D = {json.dumps(D)}, V = {json.dumps(V)};
{JS_HEAD}
{chr(10).join(J)}
      window.__timelines["main"] = tl;
      tl.seek(0);
    </script>
  </body>
</html>
"""
    (OUT / "index.html").write_text(doc)
    (OUT / "timeline.json").write_text(json.dumps({"duration": dur, "T": T, "D": D, "V": V}, indent=1))
    print(f"reel-02: {dur}s · scenes at {T}")


if __name__ == "__main__":
    build()
