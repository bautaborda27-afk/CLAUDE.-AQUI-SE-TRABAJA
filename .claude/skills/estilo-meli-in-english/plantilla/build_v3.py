"""v3 "de lujo" a pantalla completa: 3 frases para ganar tiempo (IMG_5359 + IMG_5389).

El video se ve SIEMPRE entero (sin achicarlo). Jerarquía:
  * Llamativo: gancho, las 3 frases, ejemplos, repaso y CTA en una tarjeta de vidrio oscuro
    con filete dorado a la altura del pecho; en esos momentos un punch-in anclado abajo sube
    la cara para dejar lugar. Etiqueta "FRASE 0N / 03" arriba de la cabeza.
  * Sutil: subtítulos corridos (Manrope) en el mismo lugar cuando no hay tarjeta.
Todo dentro de la zona segura de Reels (y 288–1248).
"""
import json, subprocess, os, html

S = "/tmp/claude-0/s/232476780556/scratchpad"
W = f"{S}/work"
P = f"{S}/lux3"
A = f"{P}/assets"
os.makedirs(A, exist_ok=True)
TAIL = 2.6
GAP, PRE, POST = 0.40, 0.10, 0.18
ZCARD = 1.11

def load(name, src, t0, t1):
    ws = json.load(open(f"{W}/{name}.words.json"))
    return [dict(x, src=src) for x in ws if x["s"] >= t0 - 1e-6 and x["e"] <= t1 + 1e-6]

words = load("IMG_5359", "n5359.mov", 0, 7.25) + load("IMG_5389", "n5389.mov", 3.2, 99)
for w in words:
    w["w"] = {"dan": "dame", "continuas": "continuás", "estudias": "estudiás", "quieres": "querés"}.get(w["w"], w["w"])

chunks, cur = [], [words[0]]
for a, b in zip(words, words[1:]):
    if b["src"] != a["src"] or b["s"] - a["e"] > GAP:
        chunks.append(cur); cur = []
    cur.append(b)
chunks.append(cur)
segs = [[c[0]["src"], max(0, c[0]["s"] - PRE), c[-1]["e"] + POST, c] for c in chunks]
for a, b in zip(segs, segs[1:]):
    if a[0] == b[0] and a[2] > b[1]:
        a[2] = b[1] = (a[2] + b[1]) / 2
FPS = 30
def fr(x): return round(x * FPS) / FPS  # todo corte en cuadros exactos: audio y video miden lo mismo
for s in segs:
    s[1], s[2] = fr(s[1]), fr(s[2])

# ---- timeline editado (antes de codificar: el zoom depende de las tarjetas)
tl, off = [], 0.0
for s in segs:
    src, t0, t1, ws = s
    s.append(off)
    for w in ws:
        tl.append(dict(w=w["w"], s=round(off + w["s"] - t0, 3), e=round(off + w["e"] - t0, 3)))
    off += t1 - t0
SPEECH = off
DUR = round(SPEECH + TAIL, 3)

def norm(x): return x.lower().strip(",.?¿!¡…")
def find(seq, after=0.0):
    seq = [norm(x) for x in seq]
    for i in range(len(tl) - len(seq) + 1):
        if tl[i]["s"] >= after - 1e-3 and all(norm(tl[i + k]["w"]) == seq[k] for k in range(len(seq))):
            return i
    raise SystemExit(f"no encontrado: {seq} después de {after}")
def T(seq, after=0.0): return tl[find(seq, after)]["s"]
def Tend(seq, after=0.0): return tl[find(seq, after) + len(seq) - 1]["e"]
def nxt(t):  # inicio de la primera palabra que empieza después de t
    return next((w["s"] for w in tl if w["s"] > t + 0.01), SPEECH)
def hold(t_end, extra=0.6):  # sostener después de la última palabra, sin pisar la siguiente
    return min(t_end + extra, nxt(t_end) - 0.06)

intro_end = next(s[4] for s in segs if s[0] == "n5389.mov")
h1 = T(["let", "me", "think"]); h1_tr = T(["déjame"]); h1_e = hold(Tend(["pensarlo"]))
e1 = T(["what", "do", "you"]); e1_tr = T(["¿qué", "querés"]); e1_a = T(["let", "me", "think"], e1)
e1_e = hold(Tend(["let", "me", "think"], e1_a))
h2 = T(["that's", "a", "good"]); h2_tr = T(["es", "una", "buena"], h2); h2_e = hold(Tend(["pregunta"], h2))
e2 = T(["why", "are", "you"]); e2_a = T(["that's", "a", "good"], e2); e2_tr = T(["¿por", "qué"], e2)
e2_e = hold(Tend(["pregunta"], e2_tr))
e2b = T(["for", "my", "job"]); e2b_tr = T(["por", "mi", "trabajo"]); e2b_e = hold(Tend(["principalmente"]))
h3 = T(["give", "me", "a"]); h3_tr = T(["dame", "un"]); h3_e = hold(Tend(["segundo"], h3))
e3 = T(["your", "booking"]); e3_a = T(["give", "me", "a"], e3); e3_e = hold(Tend(["second"], e3_a))
rc = T(["estas", "tres", "frases"]); rc_ord = T(["ordenar", "las"]); rc_e = T(["darte", "minutos"]) - 0.06
c1, c2, c3 = T(["la", "primera"]), T(["el", "segundo"]), T(["y", "la", "tercera"])
cta = SPEECH + 0.05

CARDS = [("hook", 0, intro_end), ("h1", h1 - 0.12, h1_e), ("e1", e1 - 0.1, e1_e), ("h2", h2 - 0.12, h2_e),
         ("e2", e2 - 0.1, e2_e), ("e2b", e2b - 0.1, e2b_e), ("h3", h3 - 0.12, h3_e), ("e3", e3 - 0.1, e3_e),
         ("rc", rc - 0.1, rc_e), ("cta", cta, DUR)]
WIN = [(a, b) for _, a, b in CARDS]
def in_card(t): return any(a - 0.02 <= t < b for a, b in WIN)

# ---- piezas: dividir donde empieza/termina una tarjeta, zoom según haya tarjeta o no
pieces = []
for src, t0, t1, ws, eo in segs:
    cuts = [0.0, t1 - t0]
    for a, b in WIN:
        for x in (a - 0.25, b):  # el punch-in entra un poco antes que la tarjeta
            r = x - eo
            if 0.3 < r < (t1 - t0) - 0.3:
                cuts.append(r)
    cuts = sorted(set(fr(c) for c in cuts))
    for a, b in zip(cuts, cuts[1:]):
        mid = eo + (a + b) / 2
        pieces.append(dict(src=src, a=t0 + a, b=t0 + b, card=in_card(mid) or any(x - 0.3 <= mid < x for x, _ in WIN)))
alt = 0
for p in pieces:
    if p["card"]:
        p["z"] = ZCARD; alt = 0
    else:
        p["z"] = [1.0, 1.06][alt % 2]; alt += 1
pieces[-1]["z"] = ZCARD  # el último cuadro queda congelado detrás del CTA

GRADE = ("eq=contrast=1.07:saturation=1.07:gamma=0.98,"
         "colorbalance=rs=0.02:bs=-0.03:rm=0.025:bm=-0.025:rh=0.015:bh=-0.02,vignette=angle=0.42")
parts = []
for i, p in enumerate(pieces):
    z, d = p["z"], p["b"] - p["a"]
    vf = ""
    if z > 1:
        w2 = int(round(1080 * z / 2) * 2); h2_ = int(round(1920 * z / 2) * 2)
        vf = f"scale={w2}:{h2_},crop=1080:1920:{(w2-1080)//2}:{h2_-1920},"  # anclado abajo: la cara sube
    out = f"{W}/v3_{i:02d}.mov"
    nf = round(d * FPS)
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-ss", f"{p['a']:.3f}", "-i", f"{W}/{p['src']}", "-t", f"{d:.3f}",
                    "-vf", vf + GRADE + ",format=yuv420p",
                    "-af", f"afade=t=in:d=0.012,afade=t=out:st={max(0, d-0.02):.3f}:d=0.02",
                    "-c:v", "libx264", "-crf", "14", "-preset", "fast", "-r", "30", "-frames:v", str(nf),
                    "-c:a", "pcm_s16le", "-ar", "48000", "-ac", "2", out], check=True)
    parts.append(out)
open(f"{W}/v3list.txt", "w").writelines(f"file '{x}'\n" for x in parts)
subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "concat", "-safe", "0", "-i", f"{W}/v3list.txt", "-c", "copy", f"{W}/v3cut.mov"], check=True)
subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", f"{W}/v3cut.mov", "-an", "-vf", f"tpad=stop_mode=clone:stop_duration={TAIL}",
                "-c:v", "libx264", "-crf", "15", "-preset", "medium", "-g", "30", "-pix_fmt", "yuv420p", f"{A}/base.mp4"], check=True)
# voz: cortada por muestra exacta desde el original (no del concat) para que coincida al cuadro con el video
srcs = sorted(set(p["src"] for p in pieces)); idx = {x: i for i, x in enumerate(srcs)}
fl = []
for i, p in enumerate(pieces):
    d = round((p["b"] - p["a"]) * FPS) / FPS
    fl.append(f"[{idx[p['src']]}:a]aresample=48000,atrim=start={p['a']:.6f}:duration={d:.6f},asetpts=PTS-STARTPTS,"
              f"afade=t=in:d=0.012,afade=t=out:st={max(0, d-0.02):.4f}:d=0.02[a{i}]")
fl.append("".join(f"[a{i}]" for i in range(len(pieces))) + f"concat=n={len(pieces)}:v=0:a=1,"
          "highpass=f=80,afftdn=nr=8,acompressor=threshold=-20dB:ratio=2.5:attack=10:release=200,"
          f"loudnorm=I=-15:TP=-2:LRA=9,aresample=48000,apad=pad_dur={TAIL}[out]")
cmd = ["ffmpeg", "-v", "error", "-y"]
for x in srcs: cmd += ["-i", f"{W}/{x}"]
subprocess.run(cmd + ["-filter_complex", ";".join(fl), "-map", "[out]", "-ar", "48000", "-ac", "2", f"{A}/voice.wav"], check=True)

# ---- subtítulos (sutiles)
EN = {"let", "me", "think", "that's", "good", "question", "what", "do", "you", "want", "to", "eat", "why", "are",
      "learning", "english", "for", "my", "job", "mostly", "give", "second", "your", "booking", "number", "a"}
STRONG = EN - {"a", "me", "to", "my", "do", "you", "for", "your"}
def is_en(i):
    w = norm(tl[i]["w"])
    if w not in EN: return False
    if w in STRONG: return True
    return any(norm(tl[j]["w"]) in STRONG for j in (i - 1, i + 1) if 0 <= j < len(tl))
GOLD = {"tres", "frases", "ganar", "tiempo", "guardá", "muchísimo", "nativo", "respuesta", "ordenar", "idea", "bien"}
groups, g = [], []
for i, w in enumerate(tl):
    if in_card(w["s"]):
        if g: groups.append(g); g = []
        continue
    if g:
        prev = tl[g[-1]]; txt = " ".join(tl[j]["w"] for j in g)
        if len(g) >= 4 or len(txt) + len(w["w"]) > 24 or w["s"] - prev["e"] > 0.3 or prev["w"][-1] in ".,?!":
            groups.append(g); g = []
    g.append(i)
if g: groups.append(g)

def esc(s): return html.escape(s, quote=False)
cap_html, js, sfx = [], [], []
for k, g in enumerate(groups):
    s = tl[g[0]]["s"] - 0.04
    e = tl[g[-1]]["e"] + 0.12
    if k + 1 < len(groups):
        e = min(max(e, s + 0.5), tl[groups[k + 1][0]]["s"] - 0.04)
    e = min(e, next((a for a, b in WIN if a > s), DUR))
    spans = []
    for j in g:
        w = tl[j]["w"]; txt = w.rstrip(",.") if w[-1] in ",." else w
        cls = "en" if is_en(j) else ("gold" if norm(w) in GOLD else "")
        spans.append(f'<span class="{cls}">{esc(txt)}</span>' if cls else esc(txt))
    cap_html.append(f'<div id="cap{k}" class="clip cap" data-start="{s:.3f}" data-duration="{e-s:.3f}" data-track-index="9">'
                    f'<span class="capi">{" ".join(spans)}</span></div>')
    js.append(f'capIn("#cap{k} .capi",{s:.3f},{e:.3f});')

# ---- tarjetas (llamativas)
blocks = []
def gold_last(text):
    ws = text.split()
    return " ".join(f'<span class="w"><span class="g">{esc(w)}</span></span>' if i == len(ws) - 1
                    else f'<span class="w">{esc(w)}</span>' for i, w in enumerate(ws))
def card(cid, s, e, inner, cls=""):
    blocks.append(f'<div id="{cid}" class="clip slot" data-start="{s:.3f}" data-duration="{e-s:.3f}" data-track-index="2">'
                  f'<div class="card {cls}">{inner}</div></div>')
    js.append(f'cardIn("#{cid}",{s:.3f},{e:.3f});')

card("hook", 0, intro_end,
     '<div class="kick"><span class="rule-s"></span>INGLÉS PARA LA VIDA REAL<span class="rule-s"></span></div>'
     '<div class="big"><span class="g3">3</span> frases</div><div class="it">para ganar tiempo</div>', "hk")
sfx.append(("shimmer", 0.3))

def hero(n, s, tr_t, e, phrase, tr):
    card(f"h{n}", s, e, f'<div class="phrase">{gold_last(phrase)}</div><div class="rule"></div><div class="tr">{esc(tr)}</div>', "hero")
    js.append(f'heroAnim("#h{n}",{s:.3f},{tr_t:.3f});')
    sfx.extend([("whoosh", s - 0.3), ("shimmer", s + 0.1)])

def example(cid, s, e, lines):
    rows = "".join(f'<div class="ln {kind}" id="{cid}l{k}">{esc(text)}</div>' for k, (t, kind, text) in enumerate(lines))
    card(cid, s, e, rows, "ex")
    for k, (t, kind, text) in enumerate(lines):
        js.append(f'lineIn("#{cid}l{k}",{max(t, s + 0.15):.3f});'); sfx.append(("tick", max(t, s + 0.15) - 0.02))

hero(1, h1 - 0.12, h1_tr, h1_e, "Let me think", "déjame pensarlo")
example("e1", e1 - 0.1, e1_e, [(e1, "q", "— What do you want to eat?"), (e1_tr, "t", "¿Qué querés comer?"), (e1_a, "a", "— Let me think…")])
hero(2, h2 - 0.12, h2_tr, h2_e, "That's a good question", "es una buena pregunta")
example("e2", e2 - 0.1, e2_e, [(e2, "q", "— Why are you learning English?"), (e2_a, "a", "— That's a good question."),
                               (e2_tr, "t", "¿Por qué estudiás inglés? Es una buena pregunta.")])
example("e2b", e2b - 0.1, e2b_e, [(e2b, "a", "— For my job, mostly."), (e2b_tr, "t", "por mi trabajo, principalmente")])
hero(3, h3 - 0.12, h3_tr, h3_e, "Give me a second", "dame un segundo")
example("e3", e3 - 0.1, e3_e, [(e3, "q", "— Your booking number?"), (e3_a, "a", "— Give me a second.")])

items = "".join(f'<div class="item" id="rci{k}"><span class="num">0{k+1}</span><span class="ph">{esc(t)}</span></div>'
                for k, t in enumerate(["Let me think", "That's a good question", "Give me a second"]))
card("rc", rc - 0.1, rc_e, f'{items}<div class="payoff" id="rcp">para ordenar tus ideas</div>', "rcp")
for k in range(3):
    js.append(f'lineIn("#rci{k}",{rc + 0.2 + 0.45*k:.3f});'); sfx.append(("tick", rc + 0.18 + 0.45 * k))
js.append(f'lineIn("#rcp",{max(rc_ord, rc + 1.7):.3f});'); sfx.append(("shimmer", max(rc_ord, rc + 1.7)))
sfx.append(("whoosh", rc - 0.35))

card("cta", cta, DUR, '<div class="ctarow"><svg class="bm" viewBox="0 0 48 64" width="46" height="62">'
     '<path id="bmp" d="M6 4 H42 V60 L24 46 L6 60 Z" pathLength="100"/></svg><span class="cbig">Guardá este video</span></div>'
     '<div class="csub">y usá estas 3 frases en tu próxima conversación</div>', "ctac")
js.append(f'ctaAnim({cta:.3f});')
sfx += [("whoosh", cta - 0.3), ("shimmer", cta + 0.3)]

# etiqueta de capítulo arriba (sutil, sobre la cabeza)
for n, (a, b) in enumerate([(c1, e1_e), (c2, e2b_e), (c3, e3_e)], 1):
    blocks.append(f'<div id="tag{n}" class="clip tag" data-start="{a:.3f}" data-duration="{b-a:.3f}" data-track-index="3">'
                  f'<span class="tagi">FRASE <b>0{n}</b> / 03</span></div>')
    js.append(f'tagIn("#tag{n} .tagi",{a:.3f},{b:.3f});')

json.dump(dict(dur=DUR, sfx=sfx), open(f"{P}/sfx.json", "w"))
CSS = open(f"{S}/lux3.css").read(); JS = open(f"{S}/lux3.js").read()
open(f"{P}/index.html", "w").write(f'''<!doctype html>
<html lang="es" data-resolution="portrait">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=1080, height=1920" />
<script src="assets/gsap.min.js"></script>
<style>
{CSS}
</style>
</head>
<body>
<div id="root" data-composition-id="main" data-start="0" data-duration="{DUR:.3f}" data-width="1080" data-height="1920">
<video id="base" class="clip" data-start="0" data-duration="{DUR:.3f}" data-track-index="0" src="assets/base.mp4" muted playsinline></video>
<div id="scrim"></div>
{chr(10).join(blocks)}
{chr(10).join(cap_html)}
</div>
<script>
{JS}
{chr(10).join(js)}
window.__timelines["main"] = tl;
</script>
</body>
</html>
''')
print(f"piezas {len(pieces)}  total {DUR:.2f}s  subtítulos {len(groups)}")
print({c: (round(a, 2), round(b, 2)) for c, a, b in CARDS})
