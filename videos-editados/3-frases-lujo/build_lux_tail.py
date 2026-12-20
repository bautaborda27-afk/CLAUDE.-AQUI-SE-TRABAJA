
# ================= overlays (modo editorial + modo pantalla completa) =================
if not os.path.exists(f"{A}/bg.mp4") or os.environ.get("REBASE") == "1":
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", f"{A}/base.mp4",
                    "-vf", "scale=270:480,boxblur=18:3,eq=brightness=-0.10:saturation=0.75,scale=1080:1920,format=yuv420p",
                    "-c:v", "libx264", "-crf", "24", "-preset", "fast", "-g", "30", f"{A}/bg.mp4"], check=True)

def norm(x):
    return x.lower().strip(",.?¿!¡…")

def find(seq, after=0.0):
    seq = [norm(x) for x in seq]
    for i in range(len(tl) - len(seq) + 1):
        if tl[i]["s"] >= after - 1e-3 and all(norm(tl[i + k]["w"]) == seq[k] for k in range(len(seq))):
            return i
    raise SystemExit(f"no encontrado: {seq} después de {after}")

def T(seq, after=0.0): return tl[find(seq, after)]["s"]
def Tend(seq, after=0.0): return tl[find(seq, after) + len(seq) - 1]["e"]

intro_end = pieces[[p["src"] for p in pieces].index("n5389.mov")]["t0"]
h1 = T(["let", "me", "think"]); h1_tr = T(["déjame"])
e1 = T(["what", "do", "you"]); e1_tr = T(["¿qué", "querés"]); e1_a = T(["let", "me", "think"], e1)
e1_end = T(["y", "le", "agregas"])
h2 = T(["that's", "a", "good"]); h2_tr = T(["es", "una", "buena"], h2)
e2 = T(["why", "are", "you"]); e2_a = T(["that's", "a", "good"], e2); e2_tr = T(["¿por", "qué"], e2)
e2b = T(["for", "my", "job"]); e2b_tr = T(["por", "mi", "trabajo"])
e2b_end = min(Tend(["principalmente"]) + 0.6, T(["y", "la", "tercera"]) - 0.05)
h3 = T(["give", "me", "a"]); h3_tr = T(["dame", "un"])
e3 = T(["your", "booking"]); e3_a = T(["give", "me", "a"], e3); e3_end = T(["y", "recordás"], e3)
rc = T(["estas", "tres", "frases"]); rc_ord = T(["ordenar", "las"]); rc_end = T(["darte", "minutos"])
cta = SPEECH + 0.05

# palabras que ya se leen en los bloques de arriba -> sin subtítulo
COVER = [(0, intro_end),
         (h1, Tend(["pensarlo"])), (e1, Tend(["comer"])), (e1_a, Tend(["let", "me", "think"], e1_a)),
         (h2, Tend(["pregunta"], h2)), (e2, Tend(["pregunta"], e2_tr)), (e2b, Tend(["principalmente"])),
         (h3, Tend(["segundo"], h3)), (e3, Tend(["number"], e3)), (e3_a, Tend(["second"], e3_a)),
         (rc, rc_end), (cta, DUR)]
def covered(w):
    return any(a - 0.02 <= w["s"] and w["e"] <= b + 0.05 for a, b in COVER)

# intervalos en modo editorial (video en marco, texto grande arriba)
MODES = [(0, intro_end), (h1 - 0.12, e1_end), (h2 - 0.12, e2b_end), (h3 - 0.12, e3_end), (rc - 0.1, rc_end)]

# ---- subtítulos (sutiles)
EN = {"let", "me", "think", "that's", "good", "question", "what", "do", "you", "want", "to", "eat", "why", "are",
      "learning", "english", "for", "my", "job", "mostly", "give", "second", "your", "booking", "number", "a"}
STRONG_EN = EN - {"a", "me", "to", "my", "do", "you", "for", "your"}
def is_en(i):
    w = norm(tl[i]["w"])
    if w not in EN: return False
    if w in STRONG_EN: return True
    return any(norm(tl[j]["w"]) in STRONG_EN for j in (i - 1, i + 1) if 0 <= j < len(tl))

GOLD = {"tres", "frases", "ganar", "tiempo", "guardá", "muchísimo", "nativo", "respuesta", "ordenar", "idea", "bien"}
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
        cls = "en" if is_en(j) else ("gold" if norm(w) in GOLD else "")
        spans.append(f'<span class="{cls}">{esc(txt)}</span>' if cls else esc(txt))
    ed = " ed" if any(a <= s and s < b for a, b in MODES) else ""
    cap_html.append(f'<div id="cap{k}" class="clip cap{ed}" data-start="{s:.3f}" data-duration="{e-s:.3f}" data-track-index="9">'
                    f'<span class="capi">{" ".join(spans)}</span></div>')
    cap_js.append(f'capIn("#cap{k} .capi",{s:.3f},{e:.3f});')

blocks, js, sfx = [], [], []
def gold_last(text):
    ws = text.split()
    return " ".join(f'<span class="w"><span class="g">{esc(w)}</span></span>' if i == len(ws) - 1
                    else f'<span class="w">{esc(w)}</span>' for i, w in enumerate(ws))

def block(bid, s, e, inner, track):
    blocks.append(f'<div id="{bid}" class="clip top" data-start="{s:.3f}" data-duration="{e-s:.3f}" data-track-index="{track}">'
                  f'<div class="tb">{inner}</div></div>')
    js.append(f'blockIn("#{bid}",{s:.3f},{e:.3f});')

def hero(n, s, tr_t, e, phrase, tr):
    block(f"h{n}", s, e, f'<div class="kick"><span class="rule-s"></span>FRASE 0{n}<span class="rule-s"></span></div>'
          f'<div class="phrase">{gold_last(phrase)}</div><div class="rule"></div><div class="tr">{esc(tr)}</div>', 2)
    js.append(f'heroAnim("#h{n}",{s:.3f},{tr_t:.3f});')
    sfx.append(("shimmer", s + 0.1))

def example(i, s, e, lines):
    rows = "".join(f'<div class="ln {kind}" id="{i}l{k}">{esc(text)}</div>' for k, (t, kind, text) in enumerate(lines))
    block(i, s, e, f'<div class="kick"><span class="rule-s"></span>EJEMPLO<span class="rule-s"></span></div>{rows}', 3)
    for k, (t, kind, text) in enumerate(lines):
        js.append(f'lineIn("#{i}l{k}",{max(t, s + 0.2):.3f});')
        sfx.append(("tick", max(t, s + 0.2) - 0.02))

# gancho (visible desde el cuadro 0: es la portada)
block("hook", 0, intro_end,
      '<div class="kick"><span class="rule-s"></span>INGLÉS PARA LA VIDA REAL<span class="rule-s"></span></div>'
      '<div class="big"><span class="g3">3</span> frases</div><div class="it">para ganar tiempo</div>', 1)
sfx.append(("shimmer", 0.3))

hero(1, h1 - 0.12, h1_tr, e1 - 0.1, "Let me think", "déjame pensarlo")
example("e1", e1 - 0.1, e1_end, [(e1, "q", "— What do you want to eat?"), (e1_tr, "t", "¿Qué querés comer?"),
                                 (e1_a, "a", "— Let me think…")])
hero(2, h2 - 0.12, h2_tr, e2 - 0.1, "That's a good question", "es una buena pregunta")
example("e2", e2 - 0.1, e2b - 0.1, [(e2, "q", "— Why are you learning English?"), (e2_a, "a", "— That's a good question."),
                                    (e2_tr, "t", "¿Por qué estudiás inglés? Es una buena pregunta.")])
example("e2b", e2b - 0.1, e2b_end, [(e2b, "a", "— For my job, mostly."), (e2b_tr, "t", "por mi trabajo, principalmente")])
hero(3, h3 - 0.12, h3_tr, e3 - 0.1, "Give me a second", "dame un segundo")
example("e3", e3 - 0.1, e3_end, [(e3, "q", "— Your booking number?"), (e3_a, "a", "— Give me a second.")])

items = "".join(f'<div class="item" id="rci{k}"><span class="num">0{k+1}</span><span class="ph">{esc(t)}</span></div>'
                for k, t in enumerate(["Let me think", "That's a good question", "Give me a second"]))
block("rc", rc - 0.1, rc_end, '<div class="kick"><span class="rule-s"></span>TUS 3 FRASES<span class="rule-s"></span></div>'
      f'{items}<div class="payoff" id="rcp">para ordenar tus ideas</div>', 4)
for k in range(3):
    js.append(f'lineIn("#rci{k}",{rc + 0.3 + 0.5*k:.3f});'); sfx.append(("tick", rc + 0.28 + 0.5 * k))
js.append(f'lineIn("#rcp",{max(rc_ord, rc + 1.9):.3f});'); sfx.append(("shimmer", max(rc_ord, rc + 1.9)))

for k, (a, b) in enumerate(MODES):
    js.append(f'modeIn({a:.3f},{1 if k == 0 else 0});')
    js.append(f'modeOut({b:.3f});')
    if k: sfx.append(("whoosh", a - 0.45))
    sfx.append(("whoosh", b - 0.3))

blocks.append(f'''<div id="cta" class="clip layer" data-start="{cta:.3f}" data-duration="{DUR-cta:.3f}" data-track-index="6">
  <div class="dim"></div>
  <div class="ctabox">
    <svg class="bm" viewBox="0 0 48 64" width="84" height="112"><path id="bmp" d="M6 4 H42 V60 L24 46 L6 60 Z" pathLength="100"/></svg>
    <div class="cbig">Guardá este video</div>
    <div class="csub">y usá estas 3 frases<br/>en tu próxima conversación</div>
  </div>
</div>''')
js.append(f'ctaAnim({cta:.3f});')
sfx.append(("whoosh", cta - 0.1)); sfx.append(("shimmer", cta + 0.35))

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
<video id="bgv" class="clip" data-start="0" data-duration="{DUR:.3f}" data-track-index="0" src="assets/bg.mp4" muted playsinline></video>
<div id="bgdim"></div>
<div id="cam"><video id="base" class="clip" data-start="0" data-duration="{DUR:.3f}" data-track-index="1" src="assets/base.mp4" muted playsinline></video></div>
<div id="frame"></div>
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
print(f"voz {SPEECH:.2f}s  total {DUR:.2f}s  subtítulos {len(groups)}  modos {[(round(a,2), round(b,2)) for a,b in MODES]}")
