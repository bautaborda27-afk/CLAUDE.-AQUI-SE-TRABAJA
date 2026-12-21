"""Edición "de lujo": Desert vs Dessert (IMG_5507 + IMG_5538 + IMG_5570).

Jerarquía (misma línea que "3 frases ... de lujo"):
  * Llamativo (modo editorial: video en marco con filete dorado, texto grande arriba):
    gancho/portada, cómo se escriben (1 S / 2 S), DEZ-ert, di-ZERT, repaso final y CTA.
  * Sutil: el resto a pantalla completa con subtítulos chicos (Manrope), palabras clave en dorado.
Paleta: marfil #F4EEE4, dorado champán #DDBF86, negro cálido #0E0C0A.
"""
import json, subprocess, os, html

S = os.path.dirname(os.path.abspath(__file__))
W = f"{S}/work"
P = f"{S}/lux"
A = f"{P}/assets"
os.makedirs(A, exist_ok=True)
TAIL = 2.6
GAP, PRE, POST = 0.40, 0.10, 0.18

def load(name, src, t0, t1):
    ws = json.load(open(f"{W}/{name}.words.json"))
    return [dict(x, src=src) for x in ws if x["s"] >= t0 - 1e-6 and x["e"] <= t1 + 1e-6]

words = (load("IMG_5507", "n5507.mov", 0, 2.2) + load("IMG_5538", "n5538.mov", 0, 9.5)
         + load("IMG_5570", "n5570.mov", 1.3, 63.2))

chunks, cur = [], [words[0]]
for a, b in zip(words, words[1:]):
    if b["src"] != a["src"] or b["s"] - a["e"] > GAP:
        chunks.append(cur); cur = []
    cur.append(b)
chunks.append(cur)
pieces = []
for c in chunks:
    pieces.append(dict(src=c[0]["src"], a=max(0, c[0]["s"] - PRE), b=c[-1]["e"] + POST, words=c))
for x, y in zip(pieces, pieces[1:]):
    if x["src"] == y["src"] and x["b"] > y["a"]:
        x["b"] = y["a"] = (x["b"] + y["a"]) / 2
# el clip del gancho termina en 2.2 s
for p in pieces:
    if p["src"] == "n5507.mov": p["b"] = min(p["b"], 2.19)
# cortes en la grilla de cuadros (30 fps): cada pieza tiene un número entero de cuadros
# y su audio dura exactamente lo mismo -> sin deriva de sincronía al concatenar
FPS = 30
for p in pieces:
    p["a"] = round(p["a"] * FPS) / FPS
    p["b"] = round(p["b"] * FPS) / FPS

# zoom alterno en cada corte (anclado abajo: la cara sube y queda lugar arriba)
for i, p in enumerate(pieces):
    p["z"] = [1.0, 1.07][i % 2]

GRADE = ("eq=contrast=1.06:saturation=1.04:gamma=0.98,"
         "colorbalance=rs=0.02:bs=-0.03:rm=0.025:bm=-0.025:rh=0.015:bh=-0.02,"
         "vignette=angle=0.42")
SKIP = os.path.exists(f"{A}/base.mp4") and os.environ.get("REBASE") != "1"
parts = []
for i, p in enumerate(pieces):
    if SKIP: continue
    z, d = p["z"], p["b"] - p["a"]
    if z > 1:
        w2 = int(round(1080 * z / 2) * 2); h2 = int(round(1920 * z / 2) * 2)
        fr = f"scale={w2}:{h2},crop=1080:1920:{(w2-1080)//2}:{h2-1920},"
    else:
        fr = ""
    out = f"{W}/lx{i:02d}.mov"
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-ss", f"{p['a']:.3f}", "-i", f"{W}/{p['src']}", "-t", f"{d:.3f}",
                    "-vf", fr + GRADE + ",format=yuv420p",
                    "-frames:v", str(round(d * FPS)),
                    "-af", f"apad=whole_dur={d:.6f},atrim=0:{d:.6f},afade=t=in:d=0.012,afade=t=out:st={max(0, d-0.02):.3f}:d=0.02",
                    "-c:v", "libx264", "-crf", "14", "-preset", "fast", "-r", "30",
                    "-c:a", "pcm_s16le", "-ar", "48000", "-ac", "2", out], check=True)
    parts.append(out)
if not SKIP:
    open(f"{W}/lxlist.txt", "w").writelines(f"file '{x}'\n" for x in parts)
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "concat", "-safe", "0", "-i", f"{W}/lxlist.txt",
                    "-c", "copy", f"{W}/lxcut.mov"], check=True)

tl, off = [], 0.0
for p in pieces:
    for w in p["words"]:
        tl.append(dict(w=w["w"], s=round(off + w["s"] - p["a"], 3), e=round(off + w["e"] - p["a"], 3), src=p["src"]))
    p["t0"] = off
    off += p["b"] - p["a"]
SPEECH = off
DUR = round(SPEECH + TAIL, 3)

if not SKIP:
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", f"{W}/lxcut.mov", "-an",
                    "-vf", f"tpad=stop_mode=clone:stop_duration={TAIL}",
                    "-c:v", "libx264", "-crf", "15", "-preset", "medium", "-g", "30", "-pix_fmt", "yuv420p",
                    f"{A}/base.mp4"], check=True)
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", f"{W}/lxcut.mov", "-vn",
                    "-af", "highpass=f=90,afftdn=nr=10,acompressor=threshold=-20dB:ratio=2.5:attack=10:release=200,"
                           f"loudnorm=I=-15:TP=-2:LRA=9,aresample=48000,apad=pad_dur={TAIL}",
                    "-ar", "48000", "-ac", "2", f"{A}/voice.wav"], check=True)
if not os.path.exists(f"{A}/bg.mp4") or not SKIP:
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", f"{A}/base.mp4",
                    "-vf", "scale=270:480,boxblur=18:3,eq=brightness=-0.10:saturation=0.75,scale=1080:1920,format=yuv420p",
                    "-c:v", "libx264", "-crf", "24", "-preset", "fast", "-g", "30", f"{A}/bg.mp4"], check=True)

def norm(x): return x.lower().strip(",.?¿!¡…")
def find(seq, after=0.0):
    seq = [norm(x) for x in seq]
    for i in range(len(tl) - len(seq) + 1):
        if tl[i]["s"] >= after - 1e-3 and all(norm(tl[i + k]["w"]) == seq[k] for k in range(len(seq))):
            return i
    raise SystemExit(f"no encontrado: {seq} después de {after}")
def T(seq, after=0.0): return tl[find(seq, after)]["s"]
def Tend(seq, after=0.0): return tl[find(seq, after) + len(seq) - 1]["e"]
def reps(word, after):
    return [w["s"] for w in tl if norm(w["w"]) == word and w["s"] >= after]

intro_end = pieces[[p["src"] for p in pieces].index("n5570.mov")]["t0"]
mean_t = T(["significados"])
sp = T(["en", "el", "caso", "de", "desierto"]); sp1 = T(["sola"]); sp2 = T(["doble"]); sp_end = Tend(["doble", "s"])
d1 = T(["en", "la", "primer", "palabra"]); d1_st = T(["primera", "sílaba"]); d1_end = Tend(["eso", "es", "desierto"])
d1_reps = reps("desert", d1)
d2 = T(["ahora", "si", "querés"]); d2_st = T(["segunda", "sílaba"]); d2_reps = reps("dessert", d2)
d2_end = tl[find(["dessert"], d2_reps[-1])]["e"] + 0.35
rc = T(["si", "te", "gustó"]); rc_g = T(["guardalo"]); rc_p = T(["practicá"]); rc_end = Tend(["aprender", "más"])
cta = SPEECH + 0.05

COVER = [(0, T(["hoy"])), (sp, sp_end), *[(t, t + 0.9) for t in d1_reps + d2_reps], (cta, DUR)]
def covered(w): return any(a - 0.02 <= w["s"] and w["e"] <= b + 0.05 for a, b in COVER)

MODES = [(0, intro_end), (sp - 0.12, sp_end + 0.25), (d1 - 0.12, d2_end), (rc - 0.1, rc_end + 0.2)]

EN = {"desert", "dessert"}
GOLD = {"pronunciación", "diferencia", "desierto", "postre", "acento", "primera", "segunda", "sílaba", "guardalo",
        "practicá", "seguime", "distintos", "importante"}
groups, g = [], []
for i, w in enumerate(tl):
    if covered(w):
        if g: groups.append(g); g = []
        continue
    if g:
        prev = tl[g[-1]]
        txt = " ".join(tl[j]["w"] for j in g)
        if len(g) >= 4 or len(txt) + len(w["w"]) > 24 or w["s"] - prev["e"] > 0.3 or prev["w"][-1] in ".,?!":
            groups.append(g); g = []
    g.append(i)
if g: groups.append(g)

def esc(s): return html.escape(s, quote=False)
cap_html, cap_js = [], []
for k, g in enumerate(groups):
    s = tl[g[0]]["s"] - 0.04
    e = tl[g[-1]]["e"] + 0.12
    if k + 1 < len(groups):
        e = min(max(e, s + 0.5), tl[groups[k + 1][0]]["s"] - 0.04)
    spans = []
    for j in g:
        w = tl[j]["w"]; txt = w.rstrip(",.") if w[-1] in ",." else w
        cls = "en" if norm(w) in EN else ("gold" if norm(w) in GOLD else "")
        spans.append(f'<span class="{cls}">{esc(txt)}</span>' if cls else esc(txt))
    ed = " ed" if any(a <= s and s < b for a, b in MODES) else ""
    cap_html.append(f'<div id="cap{k}" class="clip cap{ed}" data-start="{s:.3f}" data-duration="{e-s:.3f}" data-track-index="9">'
                    f'<span class="capi">{" ".join(spans)}</span></div>')
    cap_js.append(f'capIn("#cap{k} .capi",{s:.3f},{e:.3f});')

blocks, js, sfx = [], [], []
def block(bid, s, e, inner, track):
    blocks.append(f'<div id="{bid}" class="clip top" data-start="{s:.3f}" data-duration="{e-s:.3f}" data-track-index="{track}">'
                  f'<div class="tb">{inner}</div></div>')
    js.append(f'blockIn("#{bid}",{s:.3f},{e:.3f});')
KICK = lambda t: f'<div class="kick"><span class="rule-s"></span>{t}<span class="rule-s"></span></div>'

# ---- portada / gancho
block("hook", 0, intro_end,
      KICK("PRONUNCIACIÓN") +
      '<div class="hw" id="hw1">Desert<span class="hm" id="hm1">desierto</span></div>'
      '<div class="hv">vs</div>'
      '<div class="hw" id="hw2">Des<span class="g gl">s</span>ert<span class="hm" id="hm2">postre</span></div>'
      '<div class="hq">¿Sabías que no se pronuncian igual?</div>', 1)
js.append(f'hookAnim({mean_t:.3f});')
sfx += [("shimmer", 0.3), ("tick", mean_t - 0.02), ("tick", mean_t + 0.33)]

# ---- cómo se escriben
block("sp", sp - 0.12, sp_end + 0.25,
      KICK("SE ESCRIBEN CASI IGUAL") +
      '<div class="spr" id="spr1"><span class="spw">De<span class="g gl">s</span>ert</span><span class="spn">1 S · desierto</span></div>'
      '<div class="spr" id="spr2"><span class="spw">De<span class="g gl">ss</span>ert</span><span class="spn">2 S · postre</span></div>', 2)
js.append(f'lineIn("#spr1",{sp:.3f}); lineIn("#spr2",{sp2 - 0.25:.3f}); sweep("#spr1 .g",{sp1:.3f}); sweep("#spr2 .g",{sp2:.3f});')
sfx += [("tick", sp - 0.02), ("tick", sp2 - 0.27), ("shimmer", sp2)]

# ---- las dos pronunciaciones
def pron(bid, s, e, n, meaning, word, syl, stress, ipa, rule, st_t, rep_ts, track):
    sy = []
    for k, x in enumerate(syl):
        if k: sy.append('<span class="sdot">·</span>')
        if k == stress:
            sy.append(f'<span class="syl st"><span class="iv">{esc(x)}</span><span class="gd g">{esc(x)}</span></span>')
        else:
            sy.append(f'<span class="syl un">{esc(x)}</span>')
    block(bid, s, e, KICK(f"PALABRA 0{n} · {meaning}") +
          f'<div class="word">{esc(word)}</div><div class="syls">{"".join(sy)}</div><div class="rule"></div>'
          f'<div class="tr"><span class="ipa">{esc(ipa)}</span> &nbsp;·&nbsp; {rule}</div>', track)
    js.append(f'pronAnim("#{bid}",{s:.3f},{st_t:.3f},[{",".join(f"{t:.3f}" for t in rep_ts)}]);')
    sfx.append(("shimmer", st_t + 0.05))
    for t in rep_ts: sfx.append(("tick", t - 0.03))

pron("d1", d1 - 0.12, d2 - 0.1, 1, "DESIERTO", "Desert", ["DEZ", "ert"], 0, "/ˈdez.ərt/",
     'acento en la <b>1ª</b> sílaba', d1_st, d1_reps, 3)
pron("d2", d2 - 0.1, d2_end, 2, "POSTRE", "Dessert", ["di", "ZERT"], 1, "/dɪˈzɜːrt/",
     'acento en la <b>2ª</b> sílaba', d2_st, d2_reps, 4)

# ---- repaso
items = "".join(f'<div class="item" id="rci{k}"><div class="ph">{w}</div><div class="pr">{p} <span class="mn">· {m}</span></div></div>'
                for k, (w, p, m) in enumerate([("Desert", "DEZ-ert", "desierto"), ("Dessert", "di-ZERT", "postre")]))
block("rc", rc - 0.1, rc_end + 0.2, KICK("TU REPASO") + items +
      '<div class="payoff" id="rcp">guardalo y practicá</div>', 5)
js.append(f'lineIn("#rci0",{rc + 0.25:.3f}); lineIn("#rci1",{rc + 0.7:.3f}); lineIn("#rcp",{max(rc_g, rc + 1.3):.3f});')
sfx += [("tick", rc + 0.23), ("tick", rc + 0.68), ("shimmer", max(rc_g, rc + 1.3))]

for k, (a, b) in enumerate(MODES):
    js.append(f'modeIn({a:.3f},{1 if k == 0 else 0});')  # ahora: solo velo inferior, video siempre completo
    js.append(f'modeOut({b:.3f});')
    if k: sfx.append(("whoosh", a - 0.45))
    sfx.append(("whoosh", b - 0.3))

blocks.append(f'''<div id="cta" class="clip layer" data-start="{cta:.3f}" data-duration="{DUR-cta:.3f}" data-track-index="6">
  <div class="dim"></div>
  <div class="ctabox">
    <svg class="bm" viewBox="0 0 48 64" width="84" height="112"><path id="bmp" d="M6 4 H42 V60 L24 46 L6 60 Z" pathLength="100"/></svg>
    <div class="cbig">Guardá este video</div>
    <div class="csub">y no pidas un <i>desert</i><br/>cuando querés un <i>dessert</i></div>
  </div>
</div>''')
js.append(f'ctaAnim({cta:.3f});')
sfx += [("whoosh", cta - 0.1), ("shimmer", cta + 0.35)]

json.dump(dict(dur=DUR, sfx=sfx), open(f"{P}/sfx.json", "w"))
CSS = open(f"{S}/lux.css").read(); JS = open(f"{S}/lux.js").read()
page = f'''<!doctype html>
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
<div id="cam"><video id="base" class="clip" data-start="0" data-duration="{DUR:.3f}" data-track-index="1" src="assets/base.mp4" muted playsinline></video></div>
<div id="scrim"></div>
{chr(10).join(blocks)}
{chr(10).join(cap_html)}
</div>
<script>
{JS}
{chr(10).join(js)}
{chr(10).join(cap_js)}
window.__timelines["main"] = tl;
</script>
</body>
</html>
'''
open(f"{P}/index.html", "w").write(page)
print(f"voz {SPEECH:.2f}s  total {DUR:.2f}s  piezas {len(pieces)}  subtítulos {len(groups)}")
print("modos", [(round(a, 2), round(b, 2)) for a, b in MODES])
print("d1 reps", d1_reps, "d2 reps", d2_reps)
