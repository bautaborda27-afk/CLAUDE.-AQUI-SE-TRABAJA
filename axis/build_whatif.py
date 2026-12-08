#!/usr/bin/env python3
"""Axis — serie "¿Qué pasaría si…?" (reels 03–07, storytelling ilustrado).

Data-driven: each video is a list of scenes (voice line, caption, scene kind and
its parameters). Scene kinds: desk (room + characters + props), phone (chat),
board (process before/after), stat (big counting number), search (results
list), paper (top-down quote), ask (closing question) and brand (end card).
Drawing helpers come from build_axis2 (rig, rooms, props).

  python3 build_whatif.py [name ...]      # build compositions
  python3 build_whatif.py --render [name ...]   # build + render + finalize
"""
import json
import shutil
import subprocess
import sys
from pathlib import Path

import build_axis as ba
import build_axis2 as b2
from build_axis2 import K, S, bubble, char, clock, frame, lamp, laptop_back, laptop_front, mate, robot, sparkle, sweat, table, title, wall, window

ROOT = Path(__file__).resolve().parent
LEAD, TAIL, END_HOLD = 0.14, 0.24, 1.2
NIGHT, OFFICE, WARM, SAGE = "#5E5470", "#D7C7A1", "#A8543A", "#B7BF9C"
J, EV = [], []


def js(s):
    J.append(s)


P = {
    "martin": dict(skin="#E2A77A", hair="#5A3A25", style="short", shirt="#8FB7D6", stubble=True),
    "vend": dict(skin="#F0C29E", hair="#2A2028", style="slick", shirt="#B46AA6"),
    "laura": dict(skin="#C98862", hair="#2A2028", style="long", shirt="#6E9B7B"),
    "kid": dict(skin="#E2A77A", hair="#5A3A25", style="kid", shirt="#E2B33F"),
    "ana": dict(skin="#B9774F", hair="#2A2028", style="curly", shirt="#D9795F"),
    "tito": dict(skin="#E2A77A", hair="#3A3F52", style="cap", shirt="#E2B33F", stubble=True),
    "sol": dict(skin="#F0C29E", hair="#B0553A", style="long", shirt="#6E9B7B"),
    "cli": dict(skin="#F0C29E", hair="#C9A24E", style="short", shirt="#5FA39A"),
    "emp": dict(skin="#8E5A3C", hair="#1E1A1E", style="short", shirt="#E2B33F"),
    "caro": dict(skin="#E8B48E", hair="#3A2A22", style="long", shirt="#F3EAD3"),
}
PHONE = (f'<g class="held"><rect x="262" y="328" width="92" height="150" rx="16" fill="#2B2430" stroke="{K}" stroke-width="8" transform="rotate(-8 308 403)"/>'
         f'<rect x="274" y="342" width="68" height="112" rx="6" fill="#BFE3D8" transform="rotate(-8 308 403)"/></g>')
GEST = {
    "rest": {}, "phone": dict(rh=(300, 440), held=PHONE), "chin": dict(rh=(246, 292)), "wave": dict(rh=(380, 170)),
    "up": dict(rh=(360, 330)), "type": dict(lh=(150, 548), rh=(250, 548)), "cheer": dict(lh=(26, 214), rh=(374, 214)),
    "head": dict(lh=(110, 118), rh=(290, 118)), "think": dict(lh=(120, 300)),
}


def gest_js(g, cid, t, d):
    n = lambda p: max(1, int(d / p))
    if g == "phone":
        js(f'tl.fromTo(".c-{cid} .held", {{ rotation: -3 }}, {{ rotation: 3, duration: 0.5, ease: "sine.inOut", yoyo: true, repeat: {n(0.5)}, svgOrigin: "308 403" }}, {t});')
    elif g == "wave":
        js(f'tl.fromTo(".c-{cid} .armR", {{ rotation: -14 }}, {{ rotation: 14, duration: 0.22, ease: "sine.inOut", yoyo: true, repeat: {n(0.22)}, svgOrigin: "318 372" }}, {t});')
    elif g == "up":
        js(f'tl.fromTo(".c-{cid} .armR", {{ rotation: 8 }}, {{ rotation: -6, duration: 0.45, ease: "sine.inOut", yoyo: true, repeat: {n(0.45)}, svgOrigin: "318 372" }}, {t});')
    elif g == "type":
        js(f'tl.fromTo(".c-{cid} .armL", {{ y: 0 }}, {{ y: -7, duration: 0.1, yoyo: true, repeat: {n(0.1)}, ease: "none" }}, {t});')
        js(f'tl.fromTo(".c-{cid} .armR", {{ y: -7 }}, {{ y: 0, duration: 0.13, yoyo: true, repeat: {n(0.13)}, ease: "none" }}, {t});')
    elif g == "cheer":
        js(f'tl.fromTo(".c-{cid} .armL", {{ rotation: -9 }}, {{ rotation: 9, duration: 0.3, ease: "sine.inOut", yoyo: true, repeat: {n(0.3)}, svgOrigin: "82 372" }}, {t});')
        js(f'tl.fromTo(".c-{cid} .armR", {{ rotation: 9 }}, {{ rotation: -9, duration: 0.34, ease: "sine.inOut", yoyo: true, repeat: {n(0.34)}, svgOrigin: "318 372" }}, {t});')
    elif g == "think":
        js(f'tl.fromTo(".c-{cid} .armL", {{ rotation: 0 }}, {{ rotation: 7, duration: 0.5, ease: "sine.inOut", yoyo: true, repeat: {n(0.5)}, svgOrigin: "82 372" }}, {t});')
    elif g == "head":
        js(f'tl.fromTo(".c-{cid}", {{ x: -4 }}, {{ x: 4, duration: 0.08, yoyo: true, repeat: {n(0.08)}, ease: "none" }}, {t});')


def room(kind):
    if kind == "night":
        return wall(NIGHT) + window(90, 500, 300, 340) + lamp(540, 380)
    if kind == "night2":
        return wall(NIGHT) + window(700, 480, 300, 340) + lamp(300, 360)
    if kind == "office":
        return wall(OFFICE) + window(720, 470, 290, 300, night=False) + frame(110, 520)
    if kind == "office2":
        return wall(SAGE) + frame(780, 500) + window(90, 480, 280, 300, night=False)
    if kind == "warm":
        return wall(WARM) + window(80, 480, 250, 280) + lamp(540, 400)
    if kind == "shop":
        shelf = "".join(f'<rect x="{60 + k * 250}" y="640" width="210" height="14" fill="#8A5A36" stroke="{K}" stroke-width="5"/>'
                        + "".join(f'<rect x="{78 + k * 250 + j * 46}" y="{584 - (j % 2) * 14}" width="34" height="{56 + (j % 2) * 14}" rx="6" fill="{["#B0553A", "#7F9A6B", "#E2B33F", "#8FB7D6"][(j + k) % 4]}" stroke="{K}" stroke-width="5"/>' for j in range(4))
                        for k in range(4))
        return wall("#6C7A66") + shelf
    if kind == "beach":
        waves = "".join(f'<path d="M0 {960 + k * 60} q45 -22 90 0 t90 0 t90 0 t90 0 t90 0 t90 0 t90 0 t90 0 t90 0 t90 0 t90 0 t90 0" fill="none" stroke="#DFF3F5" stroke-width="6" opacity=".7"/>' for k in range(3))
        return (wall("#9FD3E6") + '<circle cx="860" cy="560" r="96" fill="#F6C453" stroke="#46291A" stroke-width="8"/>'
                '<ellipse cx="250" cy="520" rx="130" ry="40" fill="#fff" opacity=".85"/><ellipse cx="340" cy="490" rx="90" ry="36" fill="#fff" opacity=".85"/>'
                f'<rect y="900" width="1080" height="300" fill="#4FA3B8"/>{waves}'
                f'<path d="M150 1160 V700" stroke="{K}" stroke-width="12"/><path d="M-30 720 A180 150 0 0 1 330 720 Z" fill="#E0412F" stroke="{K}" stroke-width="8"/>'
                f'<path d="M90 720 A90 150 0 0 1 210 720 Z" fill="#FBF6E6" stroke="{K}" stroke-width="6"/>')
    return wall(kind)


def place(n, k, ty, who):
    s, x = [(1.45, [250]), (1.2, [10, 590]), (1.1, [-40, 320, 700])][n - 1]
    s = s * (0.8 if who == "kid" else 1)
    xx = x[k] + (40 if who == "kid" else 0)
    return xx, ty - 520 * s, s


def chip_html(txt):
    return f'<div class="chip">{txt}</div>' if txt else ""


def prop(p):
    k = p[0]
    if k == "laptop":
        x, st = p[1], p[2]
        return laptop_front(x, 1030, 250, robot(x + 125, 1118, 0.9, sleep=st != "awake", web=st == "web"))
    if k == "laptopback":
        return laptop_back(370, 1000, 340)
    if k == "mate":
        return mate(p[1], 1070)
    if k == "phonedown":
        return f'<rect x="{p[1]}" y="1218" width="70" height="42" rx="8" fill="#2B2430" stroke="{K}" stroke-width="6"/>'
    if k == "plates":
        return "".join(f'<ellipse cx="{x}" cy="1290" rx="110" ry="34" fill="#F3EAD3" stroke="{K}" stroke-width="7"/><ellipse cx="{x}" cy="1284" rx="62" ry="18" fill="{c}" stroke="{K}" stroke-width="5"/>'
                       for x, c in [(200, "#D98A4E"), (540, "#D98A4E"), (870, "#C9B64E")])
    if k == "cash":
        x = p[1]
        return "".join(f'<g class="cash"><rect x="{x}" y="{1120 - j * 26}" width="190" height="74" rx="8" fill="#8FC9A3" stroke="{K}" stroke-width="7"/>'
                       f'<rect x="{x + 78}" y="{1120 - j * 26}" width="34" height="74" fill="#FBF6E6" stroke="{K}" stroke-width="5"/></g>' for j in range(3))
    if k == "papers":
        x = p[1]
        return "".join(f'<g transform="rotate({-8 + j * 7} {x + 90} 1120)"><rect x="{x}" y="1040" width="180" height="150" fill="#F3EAD3" stroke="{K}" stroke-width="7"/>'
                       f'<path d="M{x + 22} 1080 h136 M{x + 22} 1112 h110 M{x + 22} 1144 h126" stroke="{K}" stroke-width="5" opacity=".5"/></g>' for j in range(3))
    if k == "calendar":
        x, y = p[1], p[2]
        cells = "".join(f'<rect class="cell" x="{x + 22 + (j % 5) * 44}" y="{y + 70 + (j // 5) * 44}" width="34" height="34" rx="6" fill="#3E8E7A"/>' for j in range(15))
        return (f'<rect x="{x}" y="{y}" width="260" height="220" rx="14" fill="#FBF6E6" stroke="{K}" stroke-width="8"/>'
                f'<rect x="{x}" y="{y}" width="260" height="52" rx="14" fill="#E0412F" stroke="{K}" stroke-width="8"/>{cells}')
    if k == "sparkles":
        return sparkle(380, 960, 34) + sparkle(700, 930, 26) + sparkle(560, 900, 20)
    if k == "sweat":
        return sweat(p[1], p[2])
    if k == "clock":
        return clock(p[1], p[2], p[3])
    return ""


# ------------------------------------------------------------------ scene kinds
def k_desk(i, sc, t, d, v):
    chars = sc.get("chars", [])
    n = len(chars)
    ty = 1180 if n == 3 else 1150
    tcol = sc.get("table", ("#B5723F", "#C98850"))
    back = [p for p in sc.get("props", []) if p[0] in ("clock", "calendar")]
    fore = [p for p in sc.get("props", []) if p[0] not in ("clock", "calendar")]
    h = S(room(sc.get("room", "office")) + "".join(prop(p) for p in back))
    for k, c in enumerate(chars):
        who = c["who"]
        cid = f"c{i}_{k}"
        x, y, s = place(n, k, ty, who)
        kw = dict(P[who])
        kw.update({a: c[a] for a in ("eye", "mo", "br", "look") if a in c})
        g = c.get("g", "rest")
        kw.update(GEST[g])
        h += char(cid, x, y, s, **kw)
        js(f'idle("{cid}", {t}, {d}, {k});')
        js(f'blink("{cid}", {t + 0.7 + k * 0.5:.2f});' + (f' blink("{cid}", {t + 2.6 + k * 0.4:.2f});' if d > 3.2 else ""))
        gest_js(g, cid, t, d)
    h += table(ty, *tcol) + S("".join(prop(p) for p in fore), z=5)
    if any(p[0] == "sparkles" for p in fore):
        js(f'tl.fromTo("#s{i} .spark", {{ scale: 0, rotation: -40 }}, {{ scale: 1, rotation: 0, duration: 0.4, ease: "back.out(3)", stagger: 0.14, transformOrigin: "50% 50%", immediateRender: true }}, {t + 0.25});')
        js(f'tl.to("#s{i} .spark", {{ scale: 0.6, duration: 0.4, ease: "sine.inOut", yoyo: true, repeat: {int(d / 0.4)}, stagger: 0.12, transformOrigin: "50% 50%" }}, {t + 0.9});')
    if any(p[0] == "sweat" for p in fore):
        js(f'tl.fromTo("#s{i} .sweat", {{ y: -10, opacity: 0 }}, {{ y: 46, opacity: 1, duration: 0.9, ease: "power1.in", stagger: 0.3, repeat: {int(d / 0.9)} }}, {t + 0.2});')
    if any(p[0] == "cash" for p in fore):
        js(f'tl.fromTo("#s{i} .cash", {{ y: -300, opacity: 0 }}, {{ y: 0, opacity: 1, duration: 0.4, ease: "bounce.out", stagger: 0.18, immediateRender: true }}, {t + v * 0.3:.2f});')
    if any(p[0] == "calendar" for p in back):
        js(f'tl.fromTo("#s{i} .cell", {{ scale: 0 }}, {{ scale: 1, duration: 0.2, ease: "back.out(3)", stagger: {max(0.05, (v - 0.6) / 15):.3f}, transformOrigin: "50% 50%", immediateRender: true }}, {t + 0.3});')
    for k, (txt, x, y, tail, f) in enumerate(sc.get("bubbles", [])):
        h += bubble(f"b{i}_{k}", x, y, txt, tail)
        js(f'pop("#b{i}_{k}", {t + v * f:.2f});')
        EV.append(("pop", t + v * f))
    if "title" in sc:
        h += title(f"t{i}", *sc["title"])
        js(f'tl.fromTo("#t{i} span", {{ yPercent: 40, opacity: 0 }}, {{ yPercent: 0, opacity: 1, duration: 0.4, ease: "back.out(1.6)", stagger: 0.1, immediateRender: {"false" if i == 0 else "true"} }}, {t + 0.03});')
    return h + chip_html(sc.get("chip"))


def k_phone(i, sc, t, d, v):
    msgs = sc["msgs"]
    step = max(0.25, (v - 0.4) / max(1, len(msgs)))
    chat, y = "", 640
    for txt, side in msgs:
        if side == "seen":
            chat += f'<text class="msg" x="836" y="{y + 20}" text-anchor="end" font-family="BC" font-weight="700" font-size="38" fill="#6f8f9a">{txt}</text>'
            y += 70
            continue
        w = min(590, 70 + len(txt) * 19)
        fs = 48 if len(txt) <= 27 else int(48 * 27 / len(txt))
        x = 246 if side == "in" else 836 - w
        fill = "#fff" if side == "in" else "#CDEBC8"
        chat += (f'<g class="msg"><rect x="{x}" y="{y}" width="{w}" height="96" rx="26" fill="{fill}" stroke="{K}" stroke-width="6"/>'
                 f'<text x="{x + 30}" y="{y + 64}" font-family="BC" font-weight="700" font-size="{fs}" fill="{K}">{txt}</text></g>')
        y += 126
    err = ""
    if sc.get("error"):
        err = (f'<g class="err"><circle cx="540" cy="860" r="110" fill="#E0412F" stroke="{K}" stroke-width="9"/>'
               f'<path d="M495 815 l90 90 M585 815 l-90 90" stroke="#fff" stroke-width="22" stroke-linecap="round"/>'
               f'<text x="540" y="1060" text-anchor="middle" font-family="BC" font-weight="800" font-size="64" fill="{K}">{sc["error"]}</text></g>')
    badge = ""
    if sc.get("badge"):
        badge = (f'<g class="badge"><circle cx="880" cy="430" r="86" fill="#E0412F" stroke="{K}" stroke-width="9"/>'
                 f'<text id="bd{i}" x="880" y="464" text-anchor="middle" font-family="BC" font-weight="800" font-size="100" fill="#fff">{sc["badge"][1]}</text></g>')
    hc = sc.get("hcol", "#3E8E7A")
    ph = (f'<rect x="190" y="410" width="700" height="950" rx="64" fill="#2B2430" stroke="{K}" stroke-width="10"/>'
          f'<rect x="218" y="452" width="644" height="866" rx="30" fill="#E7DFC9"/>'
          f'<rect x="218" y="452" width="644" height="120" rx="30" fill="{hc}"/><rect x="218" y="520" width="644" height="52" fill="{hc}"/>'
          f'<text x="258" y="536" font-family="BC" font-weight="800" font-size="60" fill="#fff">{sc.get("head", "Mensajes")}</text>{chat}{err}{badge}'
          f'<path d="M130 1240 Q90 1460 230 1600 L760 1600 Q900 1440 890 1290 Q850 1270 830 1330 L830 1370 H240 L240 1270 Q190 1190 130 1240Z" fill="#E2A77A" stroke="{K}" stroke-width="9" stroke-linejoin="round"/>'
          f'<rect x="120" y="1580" width="840" height="400" fill="{sc.get("sleeve", "#8FB7D6")}" stroke="{K}" stroke-width="9"/>')
    js(f'tl.fromTo("#s{i} .msg", {{ scale: 0.4, opacity: 0 }}, {{ scale: 1, opacity: 1, duration: 0.28, ease: "back.out(2.2)", stagger: {step:.2f}, transformOrigin: "50% 100%", immediateRender: true }}, {t + 0.15});')
    for k in range(len(msgs)):
        EV.append(("buzz" if sc.get("badge") else "pop", t + 0.15 + k * step))
    if badge:
        js(f'tl.fromTo("#s{i} .badge", {{ scale: 0 }}, {{ scale: 1, duration: 0.4, ease: "back.out(3)", svgOrigin: "880 430", immediateRender: true }}, {t + 0.2});')
        js(f'count("bd{i}", {sc["badge"][0]}, {sc["badge"][1]}, {t + 0.3}, {max(0.4, v - 0.4):.2f});')
        js(f'tl.fromTo("#s{i} .phone", {{ rotation: -1.4 }}, {{ rotation: 1.4, duration: 0.09, ease: "sine.inOut", yoyo: true, repeat: {int(d / 0.09)}, transformOrigin: "50% 60%" }}, {t});')
    if err:
        js(f'tl.fromTo("#s{i} .err", {{ y: 60, opacity: 0 }}, {{ y: 0, opacity: 1, duration: 0.4, ease: "back.out(2.5)", immediateRender: true }}, {t + 0.2});')
        EV.append(("buzz", t + 0.2))
    bg = sc.get("bg", "#7A4A2B")
    return S(wall(bg) + '<circle cx="540" cy="880" r="660" fill="#fff" opacity=".10"/>') + S(ph, z=4, cls="phone") + chip_html(sc.get("chip"))


def k_board(i, sc, t, d, v):
    good, names, who = sc["good"], sc["boxes"], P[sc.get("who", "martin")]
    n = len(names)
    y0, gap = (560, 190) if n <= 3 else (540, 148)
    boxes = lines = ""
    for k, nm in enumerate(names):
        y = y0 + k * gap
        fs = 58 if len(nm) <= 9 else int(58 * 9.5 / len(nm))
        boxes += (f'<g class="bx"><rect x="120" y="{y}" width="350" height="108" rx="20" fill="{"#CFE8D8" if good else "#F6D9C8"}" stroke="{K}" stroke-width="7"/>'
                  f'<text x="295" y="{y + 74}" text-anchor="middle" font-family="BC" font-weight="800" font-size="{fs}" fill="{K}">{nm}</text></g>')
        if good:
            if k < n - 1:
                lines += f'<path class="ar" d="M295 {y + 114} V{y + gap - 14} m-22 -24 l22 26 l22 -26" fill="none" stroke="#3E8E7A" stroke-width="12" stroke-linecap="round" stroke-linejoin="round"/>'
            boxes += (f'<g class="ok"><circle cx="500" cy="{y + 20}" r="34" fill="#3E8E7A" stroke="{K}" stroke-width="6"/>'
                      f'<path d="M484 {y + 20} l12 13 l22 -24" fill="none" stroke="#fff" stroke-width="8" stroke-linecap="round" stroke-linejoin="round"/></g>')
        else:
            lines += f'<path class="ar" d="M476 {y + 54} L690 745" fill="none" stroke="#E0412F" stroke-width="9" stroke-linecap="round" stroke-dasharray="4 18"/>'
    sk = who["skin"]
    face = ('<g transform="translate(600 560) scale(1.05)"><g class="mh">' + b2.hair_back(who["style"], who["hair"])
            + f'<circle cx="97" cy="186" r="21" fill="{sk}" stroke="{K}" stroke-width="8"/><circle cx="303" cy="186" r="21" fill="{sk}" stroke="{K}" stroke-width="8"/>'
              f'<ellipse cx="200" cy="172" rx="105" ry="112" fill="{sk}" stroke="{K}" stroke-width="8"/>'
            + b2.hair_front(who["style"], who["hair"])
            + (b2.eyes("happy", (0, 0), sk) + b2.brows("n") + b2.mouth("open") if good else b2.eyes("wide", (-8, 0), sk) + b2.brows("sad") + b2.mouth("wavy"))
            + '</g></g>')
    extra = "" if good else sweat(1010, 640) + sweat(640, 700)
    h = S(wall(OFFICE) + f'<rect x="60" y="400" width="960" height="800" rx="18" fill="#FBF6E6" stroke="{K}" stroke-width="12"/>'
          f'<rect x="60" y="1200" width="960" height="26" fill="#8A5A36" stroke="{K}" stroke-width="7"/>'
          f'<text x="120" y="492" font-family="BC" font-weight="800" font-size="56" fill="{"#3E8E7A" if good else "#E0412F"}" letter-spacing="6">{sc.get("label", "AHORA" if good else "ANTES")}</text>'
          + lines + boxes + face + extra)
    if sc.get("bubble"):
        h += bubble(f"b{i}", 560, 1050, sc["bubble"], "u")
        js(f'pop("#b{i}", {t + v * 0.6:.2f});')
        EV.append(("pop", t + v * 0.6))
    st = max(0.12, v * 0.6 / n)
    if good:
        js(f'tl.fromTo("#s{i} .bx", {{ scale: 0.7, opacity: 0 }}, {{ scale: 1, opacity: 1, duration: 0.3, ease: "back.out(2)", stagger: {st:.2f}, transformOrigin: "50% 50%", immediateRender: true }}, {t + 0.15});')
        js(f'tl.fromTo("#s{i} .ar", {{ opacity: 0, y: -20 }}, {{ opacity: 1, y: 0, duration: 0.25, stagger: {st:.2f}, immediateRender: true }}, {t + 0.15 + st * 0.6:.2f});')
        js(f'tl.fromTo("#s{i} .ok", {{ scale: 0 }}, {{ scale: 1, duration: 0.3, ease: "back.out(3)", stagger: {st:.2f}, transformOrigin: "50% 50%", immediateRender: true }}, {t + 0.3});')
        js(f'tl.fromTo("#s{i} .mh", {{ rotation: -3 }}, {{ rotation: 3, duration: 0.6, ease: "sine.inOut", yoyo: true, repeat: {int(d / 0.6)}, svgOrigin: "200 180" }}, {t});')
        EV.append(("ding", t + 0.3 + st * n))
    else:
        js(f'tl.fromTo("#s{i} .bx", {{ x: -60, opacity: 0 }}, {{ x: 0, opacity: 1, duration: 0.3, ease: "back.out(1.6)", stagger: 0.1, immediateRender: true }}, {t + 0.05});')
        js(f'tl.fromTo("#s{i} .ar", {{ opacity: 0 }}, {{ opacity: 1, duration: 0.2, stagger: 0.12, immediateRender: true }}, {t + 0.5});')
        js(f'tl.fromTo("#s{i} .mh", {{ x: -5 }}, {{ x: 5, duration: 0.07, yoyo: true, repeat: {max(1, int((d - 0.9) / 0.07))}, ease: "none" }}, {t + 0.9});')
        js(f'tl.fromTo("#s{i} .sweat", {{ y: -10, opacity: 0 }}, {{ y: 50, opacity: 1, duration: 0.8, ease: "power1.in", stagger: 0.3, repeat: {int(d / 0.8)} }}, {t + 0.7});')
    return h + chip_html(sc.get("chip"))


def star(cx, cy, r, fill="#F2B631"):
    import math
    pts = []
    for k in range(10):
        a = -math.pi / 2 + k * math.pi / 5
        rr = r if k % 2 == 0 else r * 0.45
        pts.append(f"{cx + rr * math.cos(a):.1f},{cy + rr * math.sin(a):.1f}")
    return f'<polygon points="{" ".join(pts)}" fill="{fill}" stroke="{K}" stroke-width="4" stroke-linejoin="round"/>'


def k_stat(i, sc, t, d, v):
    good = sc.get("good", False)
    a, b = sc["count"]
    col = "#3E8E7A" if good else "#E0412F"
    lab = "".join(f'<text x="540" y="{1000 + k * 76}" text-anchor="middle" font-family="BC" font-weight="800" font-size="68" fill="{K}">{ln}</text>' for k, ln in enumerate(sc["label"]))
    stars = "".join(star(360 + k * 90, 1160, 36) for k in range(5)) if sc.get("stars") else ""
    fs = 200 if sc.get("suf") else (330 if max(a, b) < 1000 else 250)
    h = S(wall(SAGE if good else NIGHT) + '<circle cx="540" cy="860" r="620" fill="#fff" opacity=".08"/>'
          + f'<g class="card"><rect x="130" y="470" width="820" height="{790 if stars else 700}" rx="44" fill="#FBF6E6" stroke="{K}" stroke-width="12"/>'
            f'<text x="540" y="{850 if fs == 330 else 810}" text-anchor="middle" font-family="BC" font-weight="800" font-size="{fs}" fill="{col}">{sc.get("pre", "")}<tspan id="st{i}">{b}</tspan>{sc.get("suf", "")}</text>'
            f'<path d="M260 900 H820" stroke="{K}" stroke-width="6" opacity=".25"/>{lab}{stars}</g>')
    js(f'tl.fromTo("#s{i} .card", {{ scale: 0.8, opacity: 0 }}, {{ scale: 1, opacity: 1, duration: 0.4, ease: "back.out(2)", svgOrigin: "540 820", immediateRender: true }}, {t + 0.04});')
    js(f'count("st{i}", {a}, {b}, {t + 0.25}, {max(0.5, v * 0.6):.2f});')
    EV.extend(("tick", t + 0.25 + k * max(0.5, v * 0.6) / 8) for k in range(8))
    EV.append(("ding" if good else "buzz", t + 0.25 + max(0.5, v * 0.6)))
    if not good:
        js(f'tl.fromTo("#s{i} .card", {{ x: -6 }}, {{ x: 6, duration: 0.06, yoyo: true, repeat: 5, ease: "none" }}, {t + 0.25 + max(0.5, v * 0.6):.2f});')
    return h + chip_html(sc.get("chip"))


def k_search(i, sc, t, d, v):
    res = ""
    for k, (nm, rating, me) in enumerate(sc["results"]):
        y = 690 + k * 196
        res += (f'<g class="res"><rect x="130" y="{y}" width="820" height="168" rx="26" fill="{"#FFE7B8" if me else "#fff"}" stroke="{"#F08A24" if me else K}" stroke-width="{11 if me else 6}"/>'
                f'<circle cx="200" cy="{y + 84}" r="38" fill="{"#F08A24" if me else "#9AA3B5"}" stroke="{K}" stroke-width="6"/><circle cx="200" cy="{y + 84}" r="13" fill="#fff"/>'
                f'<text x="262" y="{y + 72}" font-family="BC" font-weight="800" font-size="58" fill="{K}">{nm}</text>'
                + "".join(star(278 + j * 44, y + 118, 18) for j in range(5))
                + f'<text x="500" y="{y + 134}" font-family="BC" font-weight="700" font-size="42" fill="{K}">{rating}</text>'
                + (f'<rect x="780" y="{y + 50}" width="140" height="68" rx="34" fill="#F08A24" stroke="{K}" stroke-width="6"/><text x="850" y="{y + 100}" text-anchor="middle" font-family="BC" font-weight="800" font-size="46" fill="#fff">VOS</text>' if me else "")
                + '</g>')
    h = S(wall(sc.get("bg", "#6C7A66")) + f'<rect x="70" y="430" width="940" height="900" rx="40" fill="#F3EAD3" stroke="{K}" stroke-width="12"/>'
          f'<rect x="130" y="490" width="820" height="130" rx="65" fill="#fff" stroke="{K}" stroke-width="8"/>'
          f'<circle cx="205" cy="552" r="26" fill="none" stroke="{K}" stroke-width="9"/><path d="M224 572 l22 24" stroke="{K}" stroke-width="10" stroke-linecap="round"/>'
          f'<text id="q{i}" x="270" y="578" font-family="BC" font-weight="700" font-size="64" fill="{K}"></text>{res}')
    q = sc["query"]
    js(f'{{ const el = document.getElementById("q{i}"), o = {{ n: 0 }}, w = {json.dumps(q)}; tl.to(o, {{ n: w.length, duration: 0.6, ease: "none", onUpdate: () => {{ el.textContent = w.slice(0, Math.round(o.n)); }} }}, {t + 0.1}); }}')
    st = max(0.2, (v - 1.0) / 3)
    js(f'tl.fromTo("#s{i} .res", {{ y: 60, opacity: 0 }}, {{ y: 0, opacity: 1, duration: 0.32, ease: "back.out(1.8)", stagger: {st:.2f}, immediateRender: true }}, {t + 0.8});')
    EV.extend(("tick", t + 0.1 + k * 0.06) for k in range(10))
    EV.extend(("pop", t + 0.8 + k * st) for k in range(3))
    if any(r[2] for r in sc["results"]):
        js(f'tl.fromTo("#s{i} .res:first-of-type", {{ scale: 1 }}, {{ scale: 1.04, duration: 0.4, ease: "sine.inOut", yoyo: true, repeat: {max(1, int((d - 1.4) / 0.4))}, svgOrigin: "540 774" }}, {t + 1.3});')
        EV.append(("ding", t + 1.2))
    return h + chip_html(sc.get("chip"))


def k_paper(i, sc, t, d, v):
    amounts = sc["rows"]
    rows = "".join(f'<path class="wr" d="M350 {760 + k * 92} H{640 + (k * 37) % 90}" stroke="{K}" stroke-width="9" stroke-linecap="round" opacity=".75"/>'
                   f'<text class="wn" x="760" y="{776 + k * 92}" text-anchor="end" font-family="BC" font-weight="700" font-size="50" fill="{K}">{a}</text>'
                   for k, a in enumerate(amounts))
    planks = "".join(f'<path d="M{k * 216} 0 V1920" stroke="{K}" stroke-width="5" opacity=".22"/>' for k in range(1, 5))
    stack = "".join(f'<rect x="{300 + j * 10}" y="{580 - j * 12}" width="520" height="680" fill="#EADFC4" stroke="{K}" stroke-width="7" transform="rotate({-4 + j * 3} 540 860)"/>' for j in (3, 2, 1))
    h = S(wall("#B5723F") + planks + stack
          + f'<g transform="rotate(-4 540 860)"><rect x="290" y="560" width="520" height="680" fill="#F3EAD3" stroke="{K}" stroke-width="8"/>'
            f'<text x="330" y="660" font-family="BC" font-weight="800" font-size="60" fill="#B0553A">{sc.get("head", "PRESUPUESTO")}</text>'
            f'<path d="M330 690 H770" stroke="{K}" stroke-width="5" opacity=".4"/>{rows}</g>' + mate(150, 520))
    h += S(f'<g class="hand"><path d="M1180 1560 Q980 1420 800 1150" fill="none" stroke="{K}" stroke-width="150" stroke-linecap="round"/>'
           f'<path d="M1180 1560 Q980 1420 800 1150" fill="none" stroke="{sc.get("sleeve", "#E2B33F")}" stroke-width="132" stroke-linecap="round"/>'
           f'<path d="M690 1010 L790 1170" stroke="#F2B631" stroke-width="22" stroke-linecap="round"/><path d="M690 1010 L676 986" stroke="{K}" stroke-width="12" stroke-linecap="round"/>'
           f'<circle cx="790" cy="1140" r="74" fill="#E2A77A" stroke="{K}" stroke-width="9"/></g>', z=4)
    n = len(amounts)
    step = max(0.3, (v + 0.2) / n)
    js(f'tl.fromTo("#s{i} .wr", {{ scaleX: 0 }}, {{ scaleX: 1, duration: {step * 0.8:.2f}, ease: "none", stagger: {step:.2f}, transformOrigin: "0% 50%", immediateRender: true }}, {t + 0.05});')
    js(f'tl.fromTo("#s{i} .wn", {{ opacity: 0 }}, {{ opacity: 1, duration: 0.1, stagger: {step:.2f}, immediateRender: true }}, {t + 0.05 + step * 0.8:.2f});')
    for k in range(n):
        js(f'tl.fromTo("#s{i} .hand", {{ x: -330, y: {-250 + k * 92} }}, {{ x: {-40 + (k * 37) % 90}, y: {-270 + k * 92}, duration: {step * 0.8:.2f}, ease: "none", immediateRender: {"true" if k == 0 else "false"} }}, {t + 0.05 + k * step:.2f});')
    return h + chip_html(sc.get("chip"))


def k_ask(i, sc, t, d, v):
    who = sc.get("who", ["ana", "tito", "sol"])
    moods = [("tired", "flat"), ("wide", "frown"), ("tired", "wavy")]
    h = S(room("shop"))
    for k in (0, 2, 1):
        x, y, s = place(3, k, 1180, who[k])
        cid = f"c{i}_{k}"
        h += char(cid, x, y - (40 if k == 1 else 0), s, eye=moods[k][0], mo=moods[k][1], br="sad", **P[who[k]])
        js(f'idle("{cid}", {t}, {d}, {k}); blink("{cid}", {t + 0.9 + k * 0.6:.2f});')
    h += table(1180, "#8A5A36", "#A36B40") + S(sweat(300, 700) + sweat(1010, 720), z=5) + title(f"t{i}", *sc["title"])
    js(f'tl.fromTo("#t{i} span", {{ yPercent: 40, opacity: 0 }}, {{ yPercent: 0, opacity: 1, duration: 0.4, ease: "back.out(1.6)", stagger: 0.12, immediateRender: true }}, {t + 0.1});')
    js(f'tl.fromTo("#s{i} .sweat", {{ y: -10, opacity: 0 }}, {{ y: 46, opacity: 1, duration: 0.9, ease: "power1.in", stagger: 0.35, repeat: {int(d / 0.9)} }}, {t + 0.3});')
    return h


def brand(i, t, v, tag):
    js(f'''tl.fromTo("#logo path", {{ strokeDasharray: 1, strokeDashoffset: 1 }}, {{ strokeDashoffset: 0, duration: 0.6, ease: "power2.inOut", stagger: {{ each: 0.08, from: "end" }}, immediateRender: true }}, {t + 0.05});
tl.fromTo("#s{i} .wm span", {{ yPercent: 40, opacity: 0 }}, {{ yPercent: 0, opacity: 1, duration: 0.5, ease: "expo.out", stagger: 0.06, immediateRender: true }}, {t + 0.25});
tl.fromTo("#agency, #tag", {{ opacity: 0, y: 14 }}, {{ opacity: 1, y: 0, duration: 0.5, stagger: 0.15, immediateRender: true }}, {t + 0.55});
tl.fromTo("#ctal", {{ opacity: 0 }}, {{ opacity: 1, duration: 0.3, immediateRender: true }}, {t + 0.3});
tl.fromTo("#cbox", {{ y: 140, opacity: 0, scale: 0.9 }}, {{ y: 0, opacity: 1, scale: 1, duration: 0.55, ease: "back.out(1.5)", immediateRender: true }}, {t + 0.3});
{{ const word = "AUTOMATIZAR", typed = document.getElementById("typed"), o = {{ n: 0 }};
  tl.to(o, {{ n: word.length, duration: 0.7, ease: "none", onUpdate: () => {{ typed.textContent = word.slice(0, Math.round(o.n)); }} }}, {t + 0.55}); }}
tl.to("#caret", {{ opacity: 0, duration: 0.01 }}, {t + 1.5});
tl.fromTo("#send", {{ scale: 1 }}, {{ scale: 1.22, duration: 0.16, yoyo: true, repeat: 1, immediateRender: false }}, {t + 1.5});
tl.fromTo("#ctas, #handle", {{ opacity: 0, y: 20 }}, {{ opacity: 1, y: 0, duration: 0.45, stagger: 0.2, immediateRender: true }}, {t + v * 0.5});
tl.to("#cbox", {{ scale: 1.035, duration: 0.7, ease: "sine.inOut", yoyo: true, repeat: 1 }}, {t + v * 0.85});''')
    EV.extend([("impact", t + 0.05), ("ding", t + 1.5)] + [("tick", t + 0.55 + k * 0.064) for k in range(11)])
    return f"""<div class="scene brand" id="s{i}">
  <div class="abs logo" id="logo">{ba.PYR.format(id="lg", w="3.2")}</div>
  <div class="abs wm"><span>A</span><span>X</span><span>I</span><span>S</span></div>
  <div class="abs agency mono" id="agency"><span>Agency</span></div>
  <div class="abs tag serif" id="tag">{tag}</div>
  <div class="abs cta-l mono" id="ctal">Comentá esta palabra</div>
  <div class="abs cbox" id="cbox"><span class="av">{ba.PYR.format(id="lg2", w="9")}</span><span class="ty"><span id="typed"></span><i id="caret"></i></span><span class="send" id="send">{ba.ARROW}</span></div>
  <div class="abs cta-s" id="ctas">y te decimos por dónde empezar.</div>
  <div class="abs handle mono" id="handle">@axis.cba · Córdoba</div>
</div>"""


KINDS = dict(desk=k_desk, phone=k_phone, board=k_board, stat=k_stat, search=k_search, paper=k_paper, ask=k_ask)


def captions(scenes, T, V):
    out = []
    for i, sc in enumerate(scenes):
        cap = sc.get("cap")
        if not cap:
            continue
        chunks, cur = [], []
        for w in cap.split():
            cur.append(w)
            plain = " ".join(cur).replace("*", "")
            if len(cur) == 3 or len(plain) >= 15 or w[-1] in ".:,?":
                chunks.append(cur)
                cur = []
        if cur:
            chunks.append(cur)
        total = sum(len(" ".join(c)) for c in chunks)
        t, span = T[i] + LEAD * 0.6, V[i] + 0.1
        for k, c in enumerate(chunks):
            dur = span * len(" ".join(c)) / total
            html = " ".join(f"<b>{w[1:]}</b>" if w.startswith("*") else w for w in c)
            end = t + dur if k < len(chunks) - 1 else T[i] + LEAD + V[i] + TAIL - 0.03
            out.append(f'<div class="cap" id="cp{i}_{k}">{html}</div>')
            js(f'cap("#cp{i}_{k}", {t:.3f}, {end:.3f});')
            t += dur
    return "".join(out)


CSS_MORE = """
.chip { position: absolute; left: 60px; top: 296px; z-index: 9; background: #FFB23D; color: #46291A; border: 7px solid #46291A; border-radius: 18px;
  padding: 6px 24px 10px; font-family: "BC"; font-weight: 800; font-size: 58px; line-height: 1; letter-spacing: 2px; transform: rotate(-3deg); box-shadow: 6px 8px 0 rgba(70,41,26,.35); }
.grain { opacity: .38; }
"""

CTA_VO = "Comentá automatizar, y te decimos por dónde empezar."


def build(name, spec):
    J.clear(); EV.clear()
    out = ROOT / name
    work = ROOT / "work3" / name
    ba.OUT, ba.WORK, ba.VOICE, ba.SPEED = out, work, spec.get("voice", "em_alex"), 1.16
    if not (out / "index.html").exists():
        subprocess.run(["hyperframes", "init", name, "--non-interactive", "--example", "blank", "--resolution", "portrait"],
                       cwd=ROOT, check=True, stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    for sub in ("fonts", "vendor"):
        (out / sub).mkdir(exist_ok=True)
    for f in (ROOT / "fonts").glob("*.woff2"):
        shutil.copy(f, out / "fonts" / f.name)
    shutil.copy(ba.GSAP, out / "vendor/gsap.min.js")
    work.mkdir(parents=True, exist_ok=True)
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "lavfi", "-i", "color=c=0xDCDCDC:s=540x960,noise=alls=34:allf=u,format=gray",
                    "-frames:v", "1", str(out / "grain.png")], check=True)
    scenes = spec["scenes"] + [dict(vo=CTA_VO, kind="brand")]
    T, D, V, vo = [], [], [], []
    t = 0.0
    for i, sc in enumerate(scenes):
        wav = ba.tts(i, sc["vo"])
        v = ba.duration(wav)
        d = round((LEAD + v + TAIL + (END_HOLD if i == len(scenes) - 1 else 0)) * 30) / 30
        T.append(round(t, 3)); D.append(d); V.append(round(v, 3))
        vo.append((wav, t + LEAD))
        t += d
    dur = round(t, 3)
    html = []
    for i, sc in enumerate(scenes):
        if sc["kind"] == "brand":
            html.append(brand(i, T[i], V[i], spec.get("tag", "Que la tecnología trabaje por vos.")))
        else:
            html.append(b2.scene(i, KINDS[sc["kind"]](i, sc, T[i], D[i], V[i]), first=i == 0))
    caps = captions(scenes, T, V)
    EV.extend(("cut", s - 0.05) for s in T[1:])
    b2.WORK = work
    b2.synth(dur + 0.5, list(EV))
    ba.mix(vo, dur)
    doc = f"""<!doctype html>
<html lang="es" data-resolution="portrait">
  <head>
    <meta charset="UTF-8" />
    <meta name="viewport" content="width=1080, height=1920" />
    <script src="vendor/gsap.min.js"></script>
    <style>{ba.CSS}{b2.CSS_EXTRA}{CSS_MORE}</style>
  </head>
  <body>
    <div id="root" data-composition-id="main" data-start="0" data-duration="{dur}" data-width="1080" data-height="1920">
{chr(10).join(html)}
      {caps}
      <div class="disc">Escenario ilustrativo. Cifras ficticias.</div>
      <div class="vig"></div><div class="grain"></div>
      <audio id="master" class="clip" src="master.m4a" data-start="0" data-duration="{dur}" data-track-index="9" data-volume="1"></audio>
    </div>
    <script>
      const T = {json.dumps(T)}, D = {json.dumps(D)}, V = {json.dumps(V)};
{b2.JS_HEAD}
{chr(10).join(J)}
      window.__timelines["main"] = tl;
      tl.seek(0);
    </script>
  </body>
</html>
"""
    (out / "index.html").write_text(doc)
    (out / "timeline.json").write_text(json.dumps({"duration": dur, "T": T, "D": D, "V": V}, indent=1))
    print(f"{name}: {dur}s · {len(scenes)} escenas")


def render(name, spec):
    out = ROOT / name
    subprocess.run(["hyperframes", "render"], cwd=out, check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    src = sorted((out / "renders").glob("*.mp4"), key=lambda p: p.stat().st_mtime)[-1]
    (ROOT / "output").mkdir(exist_ok=True)
    dst = ROOT / "output" / f"{spec['file']}.mp4"
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", str(src), "-vf", "format=yuv420p", "-c:v", "libx264", "-preset", "slow",
                    "-b:v", "6M", "-maxrate", "8M", "-bufsize", "14M", "-r", "30", "-af", "loudnorm=I=-14:TP=-1.5:LRA=9",
                    "-ar", "48000", "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart", str(dst)], check=True)
    print("render:", dst.name, f"{dst.stat().st_size / 1e6:.1f} MB")


if __name__ == "__main__":
    from whatif_scripts import VIDEOS
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    for name in args or VIDEOS:
        build(name, VIDEOS[name])
        if "--render" in sys.argv:
            render(name, VIDEOS[name])
