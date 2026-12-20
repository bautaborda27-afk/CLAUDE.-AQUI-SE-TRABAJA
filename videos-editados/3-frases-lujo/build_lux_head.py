"""Edición "de lujo": 3 frases para ganar tiempo (IMG_5359 + IMG_5389).

Jerarquía:
  * Llamativo: gancho inicial, las 3 frases (tarjeta grande serif + punch-in),
    ejemplos de diálogo, repaso final y CTA.
  * Sutil: subtítulos corridos (Manrope chica, palabras clave en dorado).
Paleta: marfil #F4EEE4, dorado champán #D9B77A, negro cálido #0E0C0A.

Salida: lux/assets/base.mp4 (video graduado, sin audio), lux/assets/voice.wav,
lux/index.html (HyperFrames), lux/sfx.json (tiempos de SFX).
"""
import json, subprocess, os, html

S = "/tmp/claude-0/s/232476780556/scratchpad"
W = f"{S}/work"
P = f"{S}/lux"
A = f"{P}/assets"
os.makedirs(A, exist_ok=True)
TAIL = 2.6  # segundos de cierre con CTA sobre el último cuadro

GAP, PRE, POST = 0.40, 0.10, 0.18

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
segs = []
for c in chunks:
    segs.append([c[0]["src"], max(0, c[0]["s"] - PRE), c[-1]["e"] + POST, c])
for a, b in zip(segs, segs[1:]):
    if a[0] == b[0] and a[2] > b[1]:
        a[2] = b[1] = (a[2] + b[1]) / 2

# ---- punch-ins: dividir en los momentos clave (tiempos del clip original 5389)
HERO = [(6.78, 10.32), (25.24, 29.62), (47.72, 51.42)]
pieces = []
for src, t0, t1, ws in segs:
    cuts = [t0, t1]
    if src == "n5389.mov":
        for h0, h1 in HERO:
            for x in (h0, h1):
                if t0 + 0.05 < x < t1 - 0.05:
                    cuts.append(x)
    cuts = sorted(cuts)
    for a, b in zip(cuts, cuts[1:]):
        hero = src == "n5389.mov" and any(h0 - 0.06 <= a and b <= h1 + 0.06 for h0, h1 in HERO)
        pieces.append(dict(src=src, a=a, b=b, hero=hero,
                           words=[w for w in ws if a - 0.02 <= w["s"] < b]))

alt = 0
for p in pieces:
    if p["hero"]:
        p["z"] = 1.16; alt = 0
    else:
        p["z"] = [1.0, 1.07][alt % 2]; alt += 1

GRADE = ("eq=contrast=1.07:saturation=1.07:gamma=0.98,"
         "colorbalance=rs=0.02:bs=-0.03:rm=0.025:bm=-0.025:rh=0.015:bh=-0.02,"
         "vignette=angle=0.42")
SKIP = os.path.exists(f"{A}/base.mp4") and os.environ.get("REBASE") != "1"
parts = []
for i, p in enumerate(pieces):
    if SKIP: continue
    z, d = p["z"], p["b"] - p["a"]
    if z > 1:
        w2 = int(round(1080 * z / 2) * 2); h2 = int(round(1920 * z / 2) * 2)
        # anclado abajo: la cara sube y libera la zona de las tarjetas
        fr = f"scale={w2}:{h2},crop=1080:1920:{(w2-1080)//2}:{h2-1920},"
    else:
        fr = ""
    out = f"{W}/lx{i:02d}.mov"
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-ss", f"{p['a']:.3f}", "-i", f"{W}/{p['src']}", "-t", f"{d:.3f}",
                    "-vf", fr + GRADE + ",format=yuv420p",
                    "-af", f"afade=t=in:d=0.012,afade=t=out:st={max(0, d-0.02):.3f}:d=0.02",
                    "-c:v", "libx264", "-crf", "14", "-preset", "fast", "-r", "30",
                    "-c:a", "pcm_s16le", "-ar", "48000", "-ac", "2", out], check=True)
    parts.append(out)
if not SKIP: open(f"{W}/lxlist.txt", "w").writelines(f"file '{x}'\n" for x in parts)
if not SKIP: subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "concat", "-safe", "0", "-i", f"{W}/lxlist.txt",
                "-c", "copy", f"{W}/lxcut.mov"], check=True)

# ---- timeline editado
tl, off = [], 0.0
for p in pieces:
    for w in p["words"]:
        tl.append(dict(w=w["w"], s=round(off + w["s"] - p["a"], 3), e=round(off + w["e"] - p["a"], 3)))
    p["t0"] = off
    off += p["b"] - p["a"]
SPEECH = off
DUR = round(SPEECH + TAIL, 3)

if not SKIP: subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", f"{W}/lxcut.mov", "-an",
                "-vf", f"tpad=stop_mode=clone:stop_duration={TAIL}",
                "-c:v", "libx264", "-crf", "15", "-preset", "medium", "-g", "30", "-pix_fmt", "yuv420p",
                f"{A}/base.mp4"], check=True)
if not SKIP: subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", f"{W}/lxcut.mov", "-vn",
                "-af", f"highpass=f=80,afftdn=nr=8,acompressor=threshold=-20dB:ratio=2.5:attack=10:release=200,"
                       f"loudnorm=I=-15:TP=-2:LRA=9,aresample=48000,apad=pad_dur={TAIL}",
                "-ar", "48000", "-ac", "2", f"{A}/voice.wav"], check=True)

def norm(x):
    return x.lower().strip(",.?¿!¡…")

def find(seq, after=0.0):
    seq = [norm(x) for x in seq]
    for i in range(len(tl) - len(seq) + 1):
        if tl[i]["s"] >= after - 1e-3 and all(norm(tl[i + k]["w"]) == seq[k] for k in range(len(seq))):
            return i
    raise SystemExit(f"no encontrado: {seq} después de {after}")

def T(seq, after=0.0):
    return tl[find(seq, after)]["s"]

def Tend(seq, after=0.0):
    return tl[find(seq, after) + len(seq) - 1]["e"]

