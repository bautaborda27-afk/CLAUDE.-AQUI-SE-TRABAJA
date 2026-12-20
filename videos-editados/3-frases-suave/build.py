"""Edit suave: 3 frases para ganar tiempo (IMG_5359 + IMG_5389).

Cortes de silencios con márgenes amplios (ritmo natural), subtítulos chicos
en Inter sobre banda translúcida, etiqueta discreta por frase, sin zooms,
sin grano, sin SFX. Audio limpio a -14 LUFS.
"""
import json, subprocess, os

S = "/tmp/claude-0/s/232476780556/scratchpad"
W = f"{S}/work"
OUT = f"{S}/out"
os.makedirs(OUT, exist_ok=True)

GAP, PRE, POST = 0.40, 0.10, 0.18

def load(name, src, t0, t1):
    ws = json.load(open(f"{W}/{name}.words.json"))
    return [dict(x, src=src) for x in ws if x["s"] >= t0 - 1e-6 and x["e"] <= t1 + 1e-6]

words = load("IMG_5359", "n5359.mov", 0, 7.25) + load("IMG_5389", "n5389.mov", 3.2, 99)

# correcciones de transcripción
FIX = {"dan": "dame"}
for w in words:
    w["w"] = FIX.get(w["w"], w["w"])

# ---- chunks: cortar donde hay silencio > GAP o cambia el clip
chunks, cur = [], [words[0]]
for a, b in zip(words, words[1:]):
    if b["src"] != a["src"] or b["s"] - a["e"] > GAP:
        chunks.append(cur); cur = []
    cur.append(b)
chunks.append(cur)

segs = []  # (src, in, out, words)
for c in chunks:
    t0 = max(0, c[0]["s"] - PRE)
    t1 = c[-1]["e"] + POST
    segs.append([c[0]["src"], t0, t1, c])
# evitar solapamientos dentro del mismo clip
for a, b in zip(segs, segs[1:]):
    if a[0] == b[0] and a[2] > b[1]:
        mid = (a[2] + b[1]) / 2
        a[2] = b[1] = mid

# ---- recortar y unir (audio con micro-fundidos para que no haya clicks)
parts = []
for i, (src, t0, t1, _) in enumerate(segs):
    p = f"{W}/seg{i:02d}.mov"
    d = t1 - t0
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-ss", f"{t0:.3f}", "-i", f"{W}/{src}", "-t", f"{d:.3f}",
                    "-vf", "eq=contrast=1.02:saturation=1.04,format=yuv420p",
                    "-af", f"afade=t=in:d=0.015,afade=t=out:st={max(0,d-0.025):.3f}:d=0.025",
                    "-c:v", "libx264", "-crf", "15", "-preset", "fast", "-r", "30",
                    "-c:a", "pcm_s16le", "-ar", "48000", "-ac", "2", p], check=True)
    parts.append(p)
with open(f"{W}/list.txt", "w") as f:
    f.writelines(f"file '{p}'\n" for p in parts)
subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "concat", "-safe", "0", "-i", f"{W}/list.txt",
                "-c", "copy", f"{W}/cut.mov"], check=True)

# ---- timeline de palabras en el video editado
tl, off = [], 0.0
for src, t0, t1, ws in segs:
    for w in ws:
        tl.append(dict(w=w["w"], s=off + w["s"] - t0, e=off + w["e"] - t0))
    off += t1 - t0
DUR = off

EN = {"let", "me", "think,", "think", "that's", "a", "good", "question,", "question.", "question", "what", "do",
      "you", "want", "to", "eat?", "why", "are", "learning", "english?", "for", "my", "job", "mostly,", "give",
      "second,", "second", "your", "booking", "number,", "number"}
# palabras inglesas dentro de frases en español que NO van en cursiva
ES_CTX_A = set()

def is_en(i):
    w = tl[i]["w"].lower()
    if w not in EN:
        return False
    if w in ("a", "me", "to", "my", "do", "you", "for", "your"):
        # sólo si un vecino es inglés "fuerte"
        nb = [tl[j]["w"].lower() for j in (i - 1, i + 1) if 0 <= j < len(tl)]
        return any(n in EN and n not in ("a", "me", "to", "my", "do", "you", "for", "your") for n in nb)
    return True

# ---- agrupar subtítulos: máx 4 palabras / 22 caracteres, cortar en puntuación o pausa
groups, g = [], []
for i, w in enumerate(tl):
    if g:
        prev = tl[g[-1]]
        txt = " ".join(tl[j]["w"] for j in g)
        if (len(g) >= 4 or len(txt) + len(w["w"]) > 22 or w["s"] - prev["e"] > 0.35
                or prev["w"][-1] in ".,?!" or is_en(i) != is_en(g[-1])):
            groups.append(g); g = []
    g.append(i)
groups.append(g)

def ts(t):
    t = max(0, t)
    return f"{int(t//3600)}:{int(t%3600//60):02d}:{int(t%60):02d}.{int(round(t*100))%100:02d}"

def clean(w):
    return w.rstrip(",.") if w[-1] in ",." else w

ev = []
for k, g in enumerate(groups):
    s = tl[g[0]]["s"]
    e = tl[g[-1]]["e"] + 0.12
    if k + 1 < len(groups):
        e = min(max(e, s + 0.45), tl[groups[k + 1][0]]["s"])
    txt = " ".join(clean(tl[j]["w"]) for j in g)
    if is_en(g[0]):
        txt = "{\\i1\\c&HC7E6F5&}" + txt
    ev.append(f"Dialogue: 0,{ts(s)},{ts(e)},Sub,,0,0,0,,{{\\fad(70,70)}}{txt}")

# ---- etiquetas discretas arriba
def find(seq, after=0.0):
    seq = [x.lower() for x in seq]
    for i in range(len(tl) - len(seq) + 1):
        if tl[i]["s"] >= after and all(tl[i + k]["w"].lower().strip(",.?¿") == seq[k] for k in range(len(seq))):
            return tl[i]["s"]
    raise SystemExit(f"no encontrado: {seq}")

t_p1 = find(["la", "primera"])
t_p2 = find(["el", "segundo"])
t_p3 = find(["y", "la", "tercera"])
t_end = find(["estas", "tres", "frases"])
labels = [
    (0.0, t_p1 - 0.05, "3 frases para ganar tiempo"),
    (t_p1, t_p2 - 0.05, "1 · Let me think"),
    (t_p2, t_p3 - 0.05, "2 · That's a good question"),
    (t_p3, t_end - 0.05, "3 · Give me a second"),
    (t_end, DUR, "Guardalo para tu próxima conversación"),
]
for s, e, txt in labels:
    ev.append(f"Dialogue: 1,{ts(s)},{ts(e)},Tag,,0,0,0,,{{\\fad(350,300)}}{txt}")

ass = f"""[Script Info]
ScriptType: v4.00+
PlayResX: 1080
PlayResY: 1920
WrapStyle: 2
ScaledBorderAndShadow: yes

[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Sub,Inter Medium,50,&H00FFFFFF,&H00FFFFFF,&H58141414,&H00000000,0,0,0,0,100,100,0.5,0,3,16,0,2,120,120,470,1
Style: Tag,Inter SemiBold,36,&H00FFFFFF,&H00FFFFFF,&H80141414,&H00000000,0,0,0,0,100,100,1.5,0,3,14,0,8,120,120,250,1

[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
""" + "\n".join(ev) + "\n"
open(f"{W}/subs.ass", "w").write(ass)

# ---- render final: subtítulos + audio limpio a -14 LUFS
final = f"{OUT}/3-frases-ganar-tiempo-suave.mp4"
subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", f"{W}/cut.mov",
                "-vf", f"ass={W}/subs.ass,fade=t=in:d=0.25,fade=t=out:st={DUR-0.4:.2f}:d=0.4,format=yuv420p",
                "-af", f"highpass=f=80,afftdn=nr=8,acompressor=threshold=-20dB:ratio=2.5:attack=10:release=200,"
                       f"loudnorm=I=-14:TP=-1.5:LRA=9,aresample=48000,afade=t=out:st={DUR-0.4:.2f}:d=0.4",
                "-c:v", "libx264", "-crf", "18", "-preset", "slow", "-profile:v", "high", "-pix_fmt", "yuv420p",
                "-maxrate", "10M", "-bufsize", "20M", "-c:a", "aac", "-b:a", "192k", "-ac", "2",
                "-movflags", "+faststart", final], check=True)
print(f"{len(segs)} segmentos, duración {DUR:.2f}s ->", final)
for k, g in enumerate(groups[:6]):
    print(" ", " ".join(tl[j]["w"] for j in g))
