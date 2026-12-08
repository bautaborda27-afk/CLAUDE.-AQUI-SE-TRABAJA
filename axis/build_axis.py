#!/usr/bin/env python3
"""Axis — reel 01: "El 95% de los pilotos de IA no da resultados".

Motion-graphics reel (1080x1920, 30 fps) driven by an AI voiceover (Kokoro,
local). Each scene has one VO line and lasts as long as the line needs.
Format: dato shock -> giro -> 3 errores -> qué funciona -> CTA por comentario.

  python3 build_axis.py            # TTS + audio + reel-01/index.html
  (cd reel-01 && hyperframes render)
  ./finalize.sh
"""
import json
import shutil
import subprocess
import wave
from pathlib import Path

import numpy as np

ROOT = Path(__file__).resolve().parent
OUT = ROOT / "reel-01"
WORK = ROOT / "work"
GSAP = Path.home() / ".cache/hyperframes-vendor/gsap.min.js"
VOICE, SPEED = "em_alex", 1.16
LEAD, TAIL = 0.2, 0.3     # silence before / after each line inside its scene
SR = 48000

# One VO line per scene (spelled for the TTS; the screen carries the real copy).
VO = [
    "El noventa y cinco por ciento de los pilotos de inteligencia artificial en empresas, no da ningún resultado.",
    "Y más de la mitad de los directores generales, todavía no vio retorno.",
    "Pero el problema no es la tecnología. Es cómo la implementan.",
    "Error uno: compran la herramienta, y nadie cambia el proceso.",
    "Error dos: empiezan por lo vistoso, y no por lo que les come horas.",
    "Error tres: lo hacen solos. Con un socio especializado, funciona tres veces más.",
    "¿Qué sí funciona? Un solo proceso, automatizado de punta a punta, y medido.",
    "En Axis hacemos eso. Comentá automatizar, y te decimos por dónde empezar.",
]
END_HOLD = 1.3


def sh(*cmd):
    subprocess.run(cmd, check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


def duration(path):
    out = subprocess.run(["ffprobe", "-v", "error", "-show_entries", "format=duration",
                          "-of", "csv=p=0", str(path)], capture_output=True, text=True, check=True)
    return float(out.stdout.strip())


def tts(i, text):
    (WORK / "tts").mkdir(parents=True, exist_ok=True)
    out = WORK / "tts" / f"line{i}.wav"
    stamp = WORK / "tts" / f"line{i}.txt"
    key = f"{VOICE}|{SPEED}|{text}"
    if not out.exists() or not stamp.exists() or stamp.read_text() != key:
        raw = WORK / "tts" / f"line{i}.raw.wav"
        sh("hyperframes", "tts", text, "-v", VOICE, "-s", str(SPEED), "-o", str(raw))
        sh("ffmpeg", "-v", "error", "-y", "-i", str(raw), "-af",
           "silenceremove=start_periods=1:start_threshold=-45dB,areverse,"
           "silenceremove=start_periods=1:start_threshold=-45dB,areverse,aresample=48000",
           "-ac", "1", str(out))
        raw.unlink()
        stamp.write_text(key)
    return out


# ------------------------------------------------------------------ audio
def write_wav(path, sig):
    sig = np.clip(sig, -1, 1)
    st = np.stack([sig, sig], axis=1)
    with wave.open(str(path), "wb") as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((st * 32767).astype("<i2").tobytes())


def lowpass(x, k):
    return np.convolve(x, np.ones(k) / k, mode="same")


def synth_bed(seconds, events):
    """Minimal 100 BPM bed (sub pulse + soft hat + pad) with SFX baked in."""
    rng = np.random.default_rng(11)
    n = int(seconds * SR)
    out = np.zeros(n)

    def put(sig, t, gain):
        i = max(0, int(t * SR))
        j = min(n, i + len(sig))
        if j > i:
            out[i:j] += sig[: j - i] * gain

    def env(ln, a, d):
        t = np.arange(ln) / SR
        e = np.exp(-t / d)
        k = int(a * SR)
        if k:
            e[:k] *= np.linspace(0, 1, k)
        return e

    beat = 0.6
    notes = [55.0, 55.0, 43.65, 49.0]            # A1 A1 F1 G1, one per bar
    for s in range(int(seconds / (beat / 2)) + 1):
        t0 = s * beat / 2
        f = notes[int(t0 // (beat * 4)) % 4]
        ln = int(0.26 * SR)
        tt = np.arange(ln) / SR
        put((np.sin(2 * np.pi * f * tt) + 0.25 * np.sin(4 * np.pi * f * tt)) * env(ln, 0.006, 0.09), t0, 0.30)
        if s % 2 == 0:                            # soft kick on the beat
            kn = int(0.3 * SR)
            kt = np.arange(kn) / SR
            fr = 42 + 70 * np.exp(-kt / 0.035)
            put(np.sin(2 * np.pi * np.cumsum(fr) / SR) * env(kn, 0.002, 0.1), t0, 0.55)
        hn = int(0.05 * SR)
        h = rng.standard_normal(hn)
        put((h - lowpass(h, 5)) * env(hn, 0.0005, 0.012), t0 + beat / 4, 0.05)
    # pad: slow fifth, very quiet
    t = np.arange(n) / SR
    out += 0.035 * (np.sin(2 * np.pi * 220 * t) + np.sin(2 * np.pi * 329.63 * t)) * (0.6 + 0.4 * np.sin(2 * np.pi * t / 4.8))

    sfx = np.zeros(n)

    def puts(sig, t0, gain):
        i = max(0, int(t0 * SR))
        j = min(n, i + len(sig))
        if j > i:
            sfx[i:j] += sig[: j - i] * gain

    for kind, t0 in events:
        if kind == "whoosh":
            ln = int(0.42 * SR)
            x = lowpass(rng.standard_normal(ln), 24)
            puts(x * np.sin(np.linspace(0, np.pi, ln)) ** 2 * 6, t0, 0.20)
        elif kind == "impact":
            ln = int(0.7 * SR)
            tt = np.arange(ln) / SR
            fr = 38 + 60 * np.exp(-tt / 0.05)
            x = np.sin(2 * np.pi * np.cumsum(fr) / SR) * env(ln, 0.002, 0.22)
            x[: int(0.03 * SR)] += rng.standard_normal(int(0.03 * SR)) * 0.25
            puts(x, t0, 0.75)
        elif kind == "tick":
            ln = int(0.03 * SR)
            tt = np.arange(ln) / SR
            puts(np.sin(2 * np.pi * 2100 * tt) * env(ln, 0.0005, 0.006), t0, 0.14)
        elif kind == "pop":
            ln = int(0.12 * SR)
            tt = np.arange(ln) / SR
            fr = 520 + 380 * np.exp(-tt / 0.02)
            puts(np.sin(2 * np.pi * np.cumsum(fr) / SR) * env(ln, 0.001, 0.035), t0, 0.26)
        elif kind == "ding":
            ln = int(0.9 * SR)
            tt = np.arange(ln) / SR
            puts((np.sin(2 * np.pi * 880 * tt) + 0.5 * np.sin(2 * np.pi * 1320 * tt)) * env(ln, 0.002, 0.25), t0, 0.16)
    bed = out / (np.max(np.abs(out)) + 1e-9)
    write_wav(WORK / "bed.wav", bed * 0.5)
    write_wav(WORK / "sfx.wav", sfx)


def mix(vo_events, dur):
    inputs, chains, labels = [], [], []
    for k, (wav, t) in enumerate(vo_events):
        inputs += ["-i", str(wav)]
        chains.append(f"[{k}]aresample=48000,adelay={int(round(t * 1000))}[v{k}]")
        labels.append(f"[v{k}]")
    nv = len(vo_events)
    inputs += ["-i", str(WORK / "bed.wav"), "-i", str(WORK / "sfx.wav")]
    chains.append("".join(labels) + f"amix=inputs={nv}:normalize=0,highpass=f=80,"
                  "acompressor=threshold=-20dB:ratio=3:attack=5:release=80,loudnorm=I=-15:TP=-2,"
                  "aresample=48000,aformat=channel_layouts=stereo[vo]")
    chains.append(f"[{nv}]volume=0.20,afade=t=in:d=0.05,afade=t=out:st={dur - 0.9:.2f}:d=0.9[bed]")
    chains.append(f"[{nv + 1}]volume=0.75[fx]")
    fc = ";".join(chains) + f";[vo][bed][fx]amix=inputs=3:duration=longest:normalize=0," \
        f"alimiter=limit=0.95,apad,atrim=0:{dur}[mix]"
    sh("ffmpeg", "-v", "error", "-y", *inputs, "-filter_complex", fc, "-map", "[mix]",
       "-ar", "48000", "-ac", "2", "-c:a", "aac", "-b:a", "192k", str(OUT / "master.m4a"))


# ------------------------------------------------------------------ page
CSS = """
@font-face { font-family: "CG"; src: url("fonts/Cormorant-Medium.woff2") format("woff2"); font-weight: 500; font-style: normal; font-display: block; }
@font-face { font-family: "CG"; src: url("fonts/Cormorant-MediumItalic.woff2") format("woff2"); font-weight: 500; font-style: italic; font-display: block; }
@font-face { font-family: "MS"; src: url("fonts/Montserrat-Medium.woff2") format("woff2"); font-weight: 500; font-display: block; }
@font-face { font-family: "MS"; src: url("fonts/Montserrat-SemiBold.woff2") format("woff2"); font-weight: 600; font-display: block; }
:root { --bg: #0D0D10; --card: #15151A; --line: #2A2A31; --text: #EEE9E0; --mute: #8B8A90;
  --grad: linear-gradient(90deg, #FF8A3D 0%, #F0457A 36%, #A24BE8 68%, #3F7BFF 100%); }
* { margin: 0; padding: 0; box-sizing: border-box; }
html, body { width: 1080px; height: 1920px; overflow: hidden; background: var(--bg); }
#root { position: relative; width: 1080px; height: 1920px; overflow: hidden; background: var(--bg); color: var(--text);
  font-family: "CG"; font-weight: 500; font-variant-numeric: lining-nums; font-feature-settings: "lnum" 1; }
.scene { position: absolute; inset: 0; overflow: hidden; visibility: hidden;
  background: radial-gradient(900px 700px at 100% 0%, rgba(162,75,232,.13), transparent 70%),
              radial-gradient(900px 800px at 0% 100%, rgba(63,123,255,.10), transparent 70%), var(--bg); }
.abs { position: absolute; }
.mono { font-family: "MS"; font-weight: 500; text-transform: uppercase; letter-spacing: 7px; font-size: 22px; }
.serif { font-style: italic; }
.mask { display: block; overflow: hidden; padding: 30px 30px 26px 8px; margin: -30px -30px -26px -8px; }
.ln { display: block; will-change: transform; white-space: nowrap; }
.g, .g .ln { background: var(--grad); -webkit-background-clip: text; background-clip: text; color: transparent; }
.g .ln, .ln.g { display: inline-block; padding-right: .14em; }
.mute { color: var(--mute); }
.kick { left: 70px; top: 322px; color: var(--mute); }
.kick i { display: inline-block; width: 12px; height: 12px; border-radius: 50%; background: #F0457A; margin-right: 18px; vertical-align: 2px; }
.src { left: 70px; right: 70px; font-size: 18px; letter-spacing: 4px; color: #66656b; }
.rule { height: 4px; width: 130px; background: var(--grad); transform-origin: left center; }
.big { left: 58px; top: 318px; font-size: 520px; line-height: 1; letter-spacing: -14px; transform-origin: left center; white-space: nowrap; }
.big sup { font-size: 250px; letter-spacing: 0; vertical-align: top; position: relative; top: 66px; margin-left: 14px;
  background: var(--grad); -webkit-background-clip: text; background-clip: text; color: transparent; padding-right: 10px; }
.body { left: 70px; right: 60px; font-size: 72px; line-height: 1.1; }
.punch { left: 70px; right: 40px; font-size: 150px; line-height: 1; }
/* scene 1 grid */
.dots { left: 70px; top: 870px; width: 940px; display: grid; grid-template-columns: repeat(20, 1fr); gap: 11px; }
.dots b { display: block; aspect-ratio: 1; border-radius: 50%; }
/* scene 2 pills */
.pill { left: 70px; width: 940px; height: 128px; border-radius: 22px; background: var(--card); border: 1.5px solid var(--line);
  display: flex; align-items: center; justify-content: space-between; padding: 0 40px; font-size: 66px; }
.pill .x { width: 68px; height: 68px; border-radius: 50%; background: var(--grad); display: flex; align-items: center; justify-content: center; }
.pill .x svg { width: 32px; height: 32px; }
.pill .strike { position: absolute; left: 34px; top: 54%; height: 4px; width: 372px; background: var(--text); transform-origin: left center; }
/* scene 3 */
.t3 { left: 70px; right: 60px; font-size: 138px; line-height: 1.04; }
.t3 .st { position: relative; display: inline-block; }
.t3 .st u { position: absolute; left: -10px; right: -10px; top: 56%; height: 9px; background: var(--grad); transform-origin: left center; }
.p3 { left: 64px; right: 30px; top: 930px; font-size: 200px; line-height: .98; }
/* error scenes */
.echip { left: 70px; top: 322px; display: flex; align-items: center; gap: 22px; }
.echip span { background: var(--grad); -webkit-background-clip: text; background-clip: text; color: transparent; }
.enum { left: 62px; top: 352px; font-size: 330px; line-height: 1; letter-spacing: -6px; font-style: italic;
  background: var(--grad); -webkit-background-clip: text; background-clip: text; color: transparent; padding-right: 50px; }
.etitle { left: 70px; right: 50px; top: 690px; font-size: 132px; line-height: 1; letter-spacing: -1px; }
.esub { left: 70px; right: 40px; top: 996px; font-size: 84px; line-height: 1; }
.panel { left: 70px; top: 1126px; width: 940px; height: 400px; border-radius: 26px; background: var(--card); border: 1.5px solid var(--line); overflow: hidden; }
.plabel { position: absolute; font-size: 18px; letter-spacing: 4px; color: var(--mute); white-space: nowrap; }
.node { position: absolute; top: 236px; width: 190px; height: 92px; border-radius: 16px; border: 1.5px solid #3a3a43; background: #1b1b21;
  display: flex; align-items: center; justify-content: center; font-size: 17px; letter-spacing: 3px; color: #b9b7bd; }
.wire { position: absolute; top: 281px; height: 2px; background: #3a3a43; transform-origin: left center; }
.tool { position: absolute; left: 372px; top: 52px; width: 196px; height: 118px; border-radius: 20px; background: var(--grad); color: #fff;
  display: flex; align-items: center; justify-content: center; font-family: "MS"; font-weight: 600; font-size: 54px; letter-spacing: 6px; padding-left: 6px;
  box-shadow: 0 18px 60px rgba(196,70,190,.45); }
.dash { position: absolute; left: 469px; top: 176px; width: 0; height: 52px; border-left: 3px dashed #5d5c66; transform-origin: top center; }
.nox { position: absolute; left: 446px; top: 178px; width: 50px; height: 50px; border-radius: 50%; background: var(--text); display: flex; align-items: center; justify-content: center; }
.nox svg { width: 24px; height: 24px; }
.bar-l { position: absolute; left: 40px; font-size: 18px; letter-spacing: 4px; color: var(--mute); white-space: nowrap; }
.bar { position: absolute; left: 40px; height: 84px; border-radius: 12px; transform-origin: left center; display: flex; align-items: center; padding-left: 28px;
  font-size: 48px; white-space: nowrap; }
.bar.gr { background: #2c2c34; color: var(--text); }
.bar.a { background: var(--grad); color: #fff; }
.bar-v { position: absolute; font-size: 96px; line-height: 84px; white-space: nowrap; }
/* scene 7 */
.t7 { left: 70px; right: 60px; top: 372px; font-size: 170px; line-height: .98; }
.row7 { left: 70px; right: 40px; display: flex; align-items: center; gap: 36px; }
.row7 .ck { flex: 0 0 104px; height: 104px; border-radius: 50%; background: var(--grad); display: flex; align-items: center; justify-content: center; }
.row7 .ck svg { width: 52px; height: 52px; }
.row7 .tx { font-size: 104px; line-height: 1; white-space: nowrap; }
.rule7 { left: 70px; width: 940px; height: 1.5px; background: #34343c; transform-origin: left center; }
/* end */
#s7 { background: radial-gradient(1000px 900px at 0% 8%, rgba(162,75,232,.30), transparent 68%),
                  radial-gradient(1000px 900px at 100% 12%, rgba(47,170,190,.20), transparent 68%),
                  radial-gradient(900px 700px at 50% 100%, rgba(240,69,122,.14), transparent 70%), var(--bg); }
.logo { left: 390px; top: 318px; width: 300px; height: 300px; }
.logo svg { width: 100%; height: 100%; overflow: visible; }
.wm { left: 0; right: 0; top: 640px; text-align: center; font-family: "MS"; font-weight: 600; font-size: 170px; line-height: 1; }
.wm span { display: inline-block; margin: 0 16px; }
.agency { left: 0; right: 0; top: 836px; text-align: center; font-size: 34px; letter-spacing: 44px; padding-left: 44px; }
.agency span { background: var(--grad); -webkit-background-clip: text; background-clip: text; color: transparent; }
.tag { left: 0; right: 0; top: 930px; text-align: center; font-size: 68px; }
.tag .mask { display: inline-block; }
.cta-l { left: 0; right: 0; top: 1096px; text-align: center; font-size: 24px; letter-spacing: 9px; color: var(--mute); }
.cbox { left: 80px; top: 1156px; width: 920px; height: 160px; border-radius: 80px; background: var(--text); color: var(--bg);
  display: flex; align-items: center; padding: 0 24px 0 28px; gap: 26px; box-shadow: 0 30px 90px rgba(162,75,232,.35); }
.cbox .av { flex: 0 0 104px; height: 104px; border-radius: 50%; background: var(--bg); display: flex; align-items: center; justify-content: center; }
.cbox .av svg { width: 62px; height: 62px; }
.cbox .ty { flex: 1; font-family: "MS"; font-weight: 600; font-size: 58px; letter-spacing: 3px; white-space: nowrap; }
.cbox .ty i { display: inline-block; width: 5px; height: 62px; background: #A24BE8; vertical-align: -12px; margin-left: 6px; }
.cbox .send { flex: 0 0 108px; height: 108px; border-radius: 50%; background: var(--grad); display: flex; align-items: center; justify-content: center; }
.cbox .send svg { width: 52px; height: 52px; }
.cta-s { left: 0; right: 0; top: 1360px; text-align: center; font-size: 60px; font-style: italic; }
.handle { left: 0; right: 0; top: 1462px; text-align: center; font-size: 22px; letter-spacing: 8px; color: var(--mute); }
/* chrome */
.segs { position: absolute; left: 70px; right: 70px; top: 232px; display: flex; gap: 10px; z-index: 50; }
.seg { flex: 1; height: 5px; border-radius: 3px; background: rgba(140,138,146,.28); overflow: hidden; }
.seg i { display: block; height: 100%; background: var(--grad); transform-origin: left center; }
.hud { position: absolute; left: 70px; right: 70px; top: 262px; display: flex; justify-content: space-between; font-size: 18px; z-index: 50; color: var(--mute); }
.hud em { font-style: normal; color: #F0457A; margin-right: 12px; }
.wipe { position: absolute; inset: 0; background: linear-gradient(180deg, #FF8A3D, #F0457A 36%, #A24BE8 68%, #3F7BFF); z-index: 60; }
.wipe2 { position: absolute; inset: 0; background: #1b1b21; z-index: 59; }
"""

X = '<svg viewBox="0 0 24 24"><path d="M5 5l14 14M19 5L5 19" fill="none" stroke="{c}" stroke-width="3.6" stroke-linecap="round"/></svg>'
CK = '<svg viewBox="0 0 24 24"><path d="M4 12.5l5.2 5.2L20 6.8" fill="none" stroke="#ffffff" stroke-width="3.2" stroke-linecap="round" stroke-linejoin="round"/></svg>'
ARROW = '<svg viewBox="0 0 24 24"><path d="M12 20V5M5 11l7-7 7 7" fill="none" stroke="#ffffff" stroke-width="3.2" stroke-linecap="round" stroke-linejoin="round"/></svg>'


PYR = ('<svg viewBox="0 0 200 200" fill="none"><defs><linearGradient id="{id}" x1="20" y1="0" x2="180" y2="0" gradientUnits="userSpaceOnUse">'
       '<stop offset="0" stop-color="#FF8A3D"/><stop offset=".36" stop-color="#F0457A"/><stop offset=".68" stop-color="#A24BE8"/><stop offset="1" stop-color="#3F7BFF"/>'
       '</linearGradient></defs><g stroke="url(#{id})" stroke-width="{w}" stroke-linejoin="round" stroke-linecap="round">'
       '<path pathLength="1" d="M100 18 L84 50 H116 Z"/><path pathLength="1" d="M79 60 L63 92 H137 L121 60 Z"/>'
       '<path pathLength="1" d="M58 102 L42 134 H158 L142 102 Z"/><path pathLength="1" d="M37 144 L21 176 H179 L163 144 Z"/></g></svg>')
STOPS = [(0, (255, 138, 61)), (.36, (240, 69, 122)), (.68, (162, 75, 232)), (1, (63, 123, 255))]


def grad(f):
    for (f0, c0), (f1, c1) in zip(STOPS, STOPS[1:]):
        if f <= f1:
            k = (f - f0) / (f1 - f0)
            return "#%02x%02x%02x" % tuple(round(a + (b - a) * k) for a, b in zip(c0, c1))
    return "#3f7bff"


DOTS = "".join(f'<b style="background:{grad((k % 20) / 19)}"></b>' for k in range(100))


def ml(*lines, cls=""):
    return "".join(f'<span class="mask"><span class="ln {cls}">{ln}</span></span>' for ln in lines)


def error_scene(i, num, title, sub, panel):
    return f"""
<div class="scene" id="s{i}">
  <div class="abs echip mono"><span>Error</span><em class="mute" style="font-style:normal">{num} / 03</em></div>
  <div class="abs enum">{num}</div>
  <div class="abs etitle">{ml(*title)}</div>
  <div class="abs esub serif">{ml(sub, cls="g")}</div>
  <div class="abs panel">{panel}</div>
</div>"""


HTML = f"""
<div class="scene" id="s0" style="visibility: visible">
  <div class="abs kick mono"><i></i>Dato · MIT, 2025</div>
  <div class="abs big"><span id="n0">95</span><sup>%</sup></div>
  <div class="abs dots" id="dots">{DOTS}</div>
  <div class="abs body" style="top: 1150px">{ml("de los pilotos de IA en empresas")}</div>
  <div class="abs punch serif" style="top: 1238px">{ml("no da resultados.", cls="g")}</div>
  <div class="abs rule" style="left: 70px; top: 1420px"></div>
  <div class="abs src mono" style="top: 1456px">Fuente: MIT NANDA · The GenAI Divide (2025)</div>
</div>

<div class="scene" id="s1">
  <div class="abs kick mono"><i></i>Dato · PwC, 2026</div>
  <div class="abs big"><span id="n1">0</span><sup>%</sup></div>
  <div class="abs body" style="top: 850px">{ml("de los CEO todavía")}</div>
  <div class="abs punch serif" style="top: 938px">{ml("no vio retorno.", cls="g")}</div>
  <div class="abs pill" style="top: 1140px"><span>Más ingresos</span><span class="x">{X.format(c="#ffffff")}</span><u class="strike"></u></div>
  <div class="abs pill" style="top: 1288px"><span>Menos costos</span><span class="x">{X.format(c="#ffffff")}</span><u class="strike"></u></div>
  <div class="abs src mono" style="top: 1456px">Fuente: PwC · 29th Global CEO Survey (2026)</div>
</div>

<div class="scene" id="s2">
  <div class="abs kick mono"><i></i>El giro</div>
  <div class="abs t3" style="top: 520px">{ml("El problema", 'no es <span class="st">la IA.<u></u></span>')}</div>
  <div class="abs p3 serif">{ml("Es cómo la", "implementan.", cls="g")}</div>
</div>
{error_scene(3, "01", ["Compran la", "herramienta."], "Nadie cambia el proceso.", """
    <div class="plabel mono" style="left:40px; top:34px">La herramienta nueva</div>
    <div class="plabel mono" style="left:40px; top:348px">El proceso · igual que antes</div>
    <div class="tool">IA</div><div class="dash"></div><div class="nox">""" + X.format(c="#0D0D10") + """</div>
    <div class="node mono" style="left:40px">Pedido</div><div class="wire" style="left:230px; width:34px"></div>
    <div class="node mono" style="left:264px">Planilla</div><div class="wire" style="left:454px; width:34px"></div>
    <div class="node mono" style="left:488px">WhatsApp</div><div class="wire" style="left:678px; width:34px"></div>
    <div class="node mono" style="left:712px">Factura</div>""")}
{error_scene(4, "02", ["Empiezan por", "lo vistoso."], "No por lo que come horas.", """
    <div class="bar-l mono" style="top:38px">Dónde va el presupuesto</div>
    <div class="bar gr" style="top:76px; width:820px">Ventas y marketing · +50%</div>
    <div class="bar-l mono" style="top:210px">Dónde está el mayor retorno</div>
    <div class="bar a" style="top:248px; width:860px">Tareas internas y operación</div>
    <div class="plabel mono" style="left:40px; top:358px; font-size:15px">Fuente: MIT NANDA (2025)</div>""")}
{error_scene(5, "03", ["Lo hacen", "solos."], "Con un socio: 3 veces más.", """
    <div class="bar-l mono" style="top:38px">Solos · desarrollo interno</div>
    <div class="bar gr" style="top:76px; width:220px"></div>
    <div class="bar-v mute" style="left:284px; top:76px">≈ 1 de 5</div>
    <div class="bar-l mono" style="top:210px">Con un socio especializado</div>
    <div class="bar a" style="top:248px; width:640px"></div>
    <div class="bar-v" style="left:704px; top:248px"><span id="n5">0</span>%</div>
    <div class="plabel mono" style="left:40px; top:358px; font-size:15px">Tasa de éxito · Fuente: MIT NANDA (2025)</div>""")}

<div class="scene" id="s6">
  <div class="abs kick mono"><i></i>La salida</div>
  <div class="abs t7 serif">{ml("Lo que sí", "funciona:", cls="g")}</div>
  <div class="abs rule7" style="top: 790px"></div>
  <div class="abs row7" style="top: 838px"><span class="ck">{CK}</span><span class="tx">Un solo proceso.</span></div>
  <div class="abs rule7" style="top: 990px"></div>
  <div class="abs row7" style="top: 1038px"><span class="ck">{CK}</span><span class="tx">De punta a punta.</span></div>
  <div class="abs rule7" style="top: 1190px"></div>
  <div class="abs row7" style="top: 1238px"><span class="ck">{CK}</span><span class="tx">Y medido.</span></div>
  <div class="abs rule7" style="top: 1390px"></div>
</div>

<div class="scene" id="s7">
  <div class="abs logo" id="logo">{PYR.format(id="lg", w="3.2")}</div>
  <div class="abs wm"><span>A</span><span>X</span><span>I</span><span>S</span></div>
  <div class="abs agency mono" id="agency"><span>Agency</span></div>
  <div class="abs tag serif">{ml("Transformamos negocios con tecnología.")}</div>
  <div class="abs cta-l mono" id="ctal">Comentá esta palabra</div>
  <div class="abs cbox" id="cbox"><span class="av">{PYR.format(id="lg2", w="9")}</span><span class="ty"><span id="typed"></span><i id="caret"></i></span><span class="send" id="send">{ARROW}</span></div>
  <div class="abs cta-s" id="ctas">y te decimos por dónde empezar.</div>
  <div class="abs handle mono" id="handle">@axis.cba · Córdoba</div>
</div>
"""

JS = r"""
const tl = gsap.timeline({ paused: true });
const E = "expo.out", P = "power3.out";
const q = (s, sel) => "#s" + s + " " + sel;
const count = (id, from, to, at, dur) => {
  const o = { v: from }, el = document.getElementById(id);
  tl.to(o, { v: to, duration: dur, ease: "power2.out", onUpdate: () => { el.textContent = Math.round(o.v); } }, at);
};
const rise = (sel, at, stagger) => tl.fromTo(sel, { yPercent: 160 }, { yPercent: 0, duration: 0.55, ease: E, stagger: stagger || 0.09, immediateRender: true }, at);

// scene visibility + chrome
T.forEach((t, i) => {
  if (i > 0) {
    tl.set("#s" + i, { autoAlpha: 1 }, t);
    tl.set("#s" + (i - 1), { autoAlpha: 0 }, t);
    tl.fromTo(".wipe2", { yPercent: 100 }, { yPercent: -100, duration: 0.4, ease: "power3.inOut", immediateRender: true }, t - 0.24);
    tl.fromTo(".wipe", { yPercent: 100 }, { yPercent: -100, duration: 0.4, ease: "power3.inOut", immediateRender: true }, t - 0.2);
  }
  tl.fromTo("#seg" + i, { scaleX: 0 }, { scaleX: 1, duration: D[i], ease: "none", immediateRender: true }, t);
});
tl.set(".wipe, .wipe2", { yPercent: 100 }, 0);
// 0 — hook: 95%
{
  const t = T[0], v = V[0];
  tl.fromTo(q(0, ".big"), { scale: 1.16 }, { scale: 1, duration: 0.9, ease: E, immediateRender: true }, t);
  tl.fromTo(q(0, ".dots b"), { scale: 0.2, opacity: 0 }, { scale: 1, opacity: 1, duration: 0.3, ease: "back.out(2)", stagger: { each: 0.006, from: "start" }, immediateRender: true }, t + 0.05);
  rise(q(0, ".body .ln"), t + 0.9);
  const off = gsap.utils.toArray(q(0, ".dots b")).filter((_, k) => ![27, 41, 58, 73, 96].includes(k));
  tl.to(off, { backgroundColor: "#1F1F26", scale: 0.8, duration: 0.25, ease: "power2.in", stagger: { each: 0.012, from: "random" } }, t + v * 0.52);
  rise(q(0, ".punch .ln"), t + v * 0.68);
  tl.fromTo(q(0, ".rule"), { scaleX: 0 }, { scaleX: 1, duration: 0.5, ease: P, immediateRender: true }, t + v * 0.68 + 0.3);
  tl.fromTo(q(0, ".src"), { opacity: 0 }, { opacity: 1, duration: 0.4, immediateRender: true }, t + 1.2);
  tl.to(q(0, ".big"), { scale: 1.03, duration: D[0] - 1, ease: "none" }, t + 0.95);
}
// 1 — 56%
{
  const t = T[1], v = V[1];
  count("n1", 0, 56, t + 0.1, 0.8);
  tl.fromTo(q(1, ".big"), { xPercent: -8, opacity: 0 }, { xPercent: 0, opacity: 1, duration: 0.5, ease: E, immediateRender: true }, t + 0.05);
  rise(q(1, ".body .ln"), t + 0.45);
  rise(q(1, ".punch .ln"), t + v * 0.6);
  tl.fromTo(q(1, ".pill"), { y: 70, opacity: 0 }, { y: 0, opacity: 1, duration: 0.5, ease: E, stagger: 0.14, immediateRender: true }, t + 0.8);
  tl.fromTo(q(1, ".strike"), { scaleX: 0 }, { scaleX: 1, duration: 0.3, ease: "power3.inOut", stagger: 0.16, immediateRender: true }, t + v * 0.62);
  tl.fromTo(q(1, ".x"), { scale: 0 }, { scale: 1, duration: 0.35, ease: "back.out(2.5)", stagger: 0.16, immediateRender: true }, t + v * 0.62 + 0.12);
  tl.to(q(1, ".pill span:first-child"), { color: "#6f6e75", duration: 0.25, stagger: 0.16 }, t + v * 0.62 + 0.1);
  tl.fromTo(q(1, ".src"), { opacity: 0 }, { opacity: 1, duration: 0.4, immediateRender: true }, t + 1.0);
}
// 2 — the turn
{
  const t = T[2], v = V[2];
  tl.fromTo(q(2, ".kick"), { opacity: 0 }, { opacity: 1, duration: 0.3, immediateRender: true }, t + 0.1);
  rise(q(2, ".t3 .ln"), t + 0.1, 0.12);
  tl.fromTo(q(2, ".st u"), { scaleX: 0 }, { scaleX: 1, duration: 0.32, ease: "power3.inOut", immediateRender: true }, t + v * 0.4);
  tl.to(q(2, ".t3"), { opacity: 0.38, duration: 0.3 }, t + v * 0.52);
  rise(q(2, ".p3 .ln"), t + v * 0.54, 0.1);
  tl.fromTo(q(2, ".p3"), { scale: 0.96 }, { scale: 1, duration: 1.6, ease: "power1.out", transformOrigin: "left center", immediateRender: true }, t + v * 0.54);
}
// 3-5 — errors (shared entrance)
[3, 4, 5].forEach((i) => {
  const t = T[i], v = V[i];
  tl.fromTo(q(i, ".echip"), { x: -40, opacity: 0 }, { x: 0, opacity: 1, duration: 0.4, ease: E, immediateRender: true }, t + 0.08);
  tl.fromTo(q(i, ".enum"), { xPercent: -30, opacity: 0 }, { xPercent: 0, opacity: 1, duration: 0.6, ease: E, immediateRender: true }, t + 0.1);
  rise(q(i, ".etitle .ln"), t + 0.32, 0.1);
  tl.fromTo(q(i, ".panel"), { y: 120, opacity: 0 }, { y: 0, opacity: 1, duration: 0.6, ease: E, immediateRender: true }, t + 0.55);
  rise(q(i, ".esub .ln"), t + v * 0.56);
});
{ // 3 — tool that never connects
  const t = T[3], v = V[3];
  tl.fromTo(q(3, ".node"), { scale: 0.7, opacity: 0 }, { scale: 1, opacity: 1, duration: 0.35, ease: "back.out(1.8)", stagger: 0.09, immediateRender: true }, t + 0.8);
  tl.fromTo(q(3, ".wire"), { scaleX: 0 }, { scaleX: 1, duration: 0.2, ease: "none", stagger: 0.09, immediateRender: true }, t + 0.95);
  tl.fromTo(q(3, ".tool"), { y: -190, rotation: -8 }, { y: 0, rotation: 0, duration: 0.6, ease: "bounce.out", immediateRender: true }, t + 1.15);
  tl.fromTo(q(3, ".dash"), { scaleY: 0 }, { scaleY: 1, duration: 0.3, ease: "power2.out", immediateRender: true }, t + v * 0.5);
  tl.fromTo(q(3, ".nox"), { scale: 0 }, { scale: 1, duration: 0.4, ease: "back.out(3)", immediateRender: true }, t + v * 0.62);
  tl.to(q(3, ".tool"), { y: -10, duration: 0.9, ease: "sine.inOut", yoyo: true, repeat: 1 }, t + v * 0.62);
  tl.fromTo(q(3, ".plabel"), { opacity: 0 }, { opacity: 1, duration: 0.4, stagger: 0.2, immediateRender: true }, t + 0.9);
}
{ // 4 — budget vs. return
  const t = T[4], v = V[4];
  tl.fromTo(q(4, ".bar-l"), { opacity: 0 }, { opacity: 1, duration: 0.3, stagger: v * 0.42, immediateRender: true }, t + 0.8);
  tl.fromTo(q(4, ".bar.gr"), { scaleX: 0 }, { scaleX: 1, duration: 0.7, ease: E, immediateRender: true }, t + 0.9);
  tl.fromTo(q(4, ".bar.a"), { scaleX: 0 }, { scaleX: 1, duration: 0.7, ease: E, immediateRender: true }, t + v * 0.5);
  tl.to(q(4, ".bar.gr"), { opacity: 0.45, duration: 0.3 }, t + v * 0.5);
  tl.fromTo(q(4, ".plabel"), { opacity: 0 }, { opacity: 1, duration: 0.4, immediateRender: true }, t + 1.2);
}
{ // 5 — alone vs. partner
  const t = T[5], v = V[5];
  tl.fromTo(q(5, ".bar-l"), { opacity: 0 }, { opacity: 1, duration: 0.3, stagger: v * 0.36, immediateRender: true }, t + 0.8);
  tl.fromTo(q(5, ".bar.gr"), { scaleX: 0 }, { scaleX: 1, duration: 0.5, ease: E, immediateRender: true }, t + 0.9);
  tl.fromTo(q(5, ".bar-v.mute"), { opacity: 0, x: -20 }, { opacity: 1, x: 0, duration: 0.3, immediateRender: true }, t + 1.15);
  tl.fromTo(q(5, ".bar.a"), { scaleX: 0 }, { scaleX: 1, duration: 0.9, ease: E, immediateRender: true }, t + v * 0.44);
  tl.fromTo(q(5, ".bar-v:not(.mute)"), { opacity: 0 }, { opacity: 1, duration: 0.2, immediateRender: true }, t + v * 0.44);
  count("n5", 0, 67, t + v * 0.44, 0.9);
  tl.fromTo(q(5, ".plabel"), { opacity: 0 }, { opacity: 1, duration: 0.4, immediateRender: true }, t + 1.2);
}
// 6 — what works
{
  const t = T[6], v = V[6];
  tl.fromTo(q(6, ".kick"), { opacity: 0 }, { opacity: 1, duration: 0.3, immediateRender: true }, t + 0.1);
  rise(q(6, ".t7 .ln"), t + 0.12, 0.1);
  [0.3, 0.52, 0.8].forEach((f, k) => {
    const at = t + v * f, row = gsap.utils.toArray(q(6, ".row7"))[k], rule = gsap.utils.toArray(q(6, ".rule7"))[k];
    tl.fromTo(rule, { scaleX: 0 }, { scaleX: 1, duration: 0.4, ease: P, immediateRender: true }, at - 0.1);
    tl.fromTo(row.querySelector(".tx"), { x: 60, opacity: 0 }, { x: 0, opacity: 1, duration: 0.45, ease: E, immediateRender: true }, at);
    tl.fromTo(row.querySelector(".ck"), { scale: 0, rotation: -90 }, { scale: 1, rotation: 0, duration: 0.5, ease: "back.out(2.2)", immediateRender: true }, at);
  });
}
// 7 — end card + comment CTA
{
  const t = T[7], v = V[7];
  tl.fromTo("#logo path", { strokeDasharray: 1, strokeDashoffset: 1 }, { strokeDashoffset: 0, duration: 0.7, ease: "power2.inOut", stagger: { each: 0.1, from: "end" }, immediateRender: true }, t + 0.08);
  tl.fromTo("#logo", { scale: 0.86 }, { scale: 1, duration: 1.4, ease: E, immediateRender: true }, t + 0.08);
  tl.fromTo(q(7, ".wm span"), { yPercent: 40, opacity: 0 }, { yPercent: 0, opacity: 1, duration: 0.6, ease: E, stagger: 0.07, immediateRender: true }, t + 0.35);
  tl.fromTo("#agency", { opacity: 0, y: 14 }, { opacity: 1, y: 0, duration: 0.6, ease: P, immediateRender: true }, t + 0.7);
  tl.fromTo("#handle", { opacity: 0 }, { opacity: 1, duration: 0.5, immediateRender: true }, t + v * 0.7);
  rise(q(7, ".tag .ln"), t + 0.9);
  tl.fromTo("#ctal", { opacity: 0, y: 20 }, { opacity: 1, y: 0, duration: 0.35, immediateRender: true }, t + v * 0.36);
  tl.fromTo("#cbox", { y: 140, opacity: 0, scale: 0.9 }, { y: 0, opacity: 1, scale: 1, duration: 0.6, ease: "back.out(1.5)", immediateRender: true }, t + v * 0.36);
  const word = "AUTOMATIZAR", typed = document.getElementById("typed"), o = { n: 0 };
  tl.to(o, { n: word.length, duration: 0.75, ease: "none", onUpdate: () => { typed.textContent = word.slice(0, Math.round(o.n)); } }, t + v * 0.44);
  tl.to("#caret", { opacity: 0, duration: 0.01 }, t + v * 0.44 + 1.0);
  tl.fromTo("#send", { scale: 1 }, { scale: 1.22, duration: 0.16, ease: "power2.out", yoyo: true, repeat: 1, immediateRender: false }, t + v * 0.44 + 1.0);
  tl.fromTo("#ctas", { opacity: 0, y: 24 }, { opacity: 1, y: 0, duration: 0.45, ease: P, immediateRender: true }, t + v * 0.66);
  tl.to("#cbox", { scale: 1.035, duration: 0.7, ease: "sine.inOut", yoyo: true, repeat: 1 }, t + v * 0.9);
}
window.__timelines["main"] = tl;
tl.seek(0);
"""


def build():
    if not (OUT / "index.html").exists():
        subprocess.run(["hyperframes", "init", OUT.name, "--non-interactive", "--example", "blank",
                        "--resolution", "portrait"], cwd=ROOT, check=True, stdin=subprocess.DEVNULL,
                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    for sub in ("fonts", "vendor"):
        (OUT / sub).mkdir(exist_ok=True)
    for f in (ROOT / "fonts").glob("*.woff2"):
        shutil.copy(f, OUT / "fonts" / f.name)
    shutil.copy(GSAP, OUT / "vendor/gsap.min.js")

    T, D, V, vo_events = [], [], [], []
    t = 0.0
    for i, line in enumerate(VO):
        wav = tts(i, line)
        v = duration(wav)
        d = LEAD + v + TAIL + (END_HOLD if i == len(VO) - 1 else 0)
        d = round(d * 30) / 30
        T.append(round(t, 3)); D.append(round(d, 3)); V.append(round(v, 3))
        vo_events.append((wav, t + LEAD))
        t += d
    dur = round(t, 3)

    ev = [("impact", 0.0), ("tick", 0.15), ("tick", 0.3), ("tick", 0.45), ("tick", 0.6)]
    for i, s in enumerate(T[1:], 1):
        ev.append(("whoosh", s - 0.26))
    ev += [("tick", T[1] + 0.2), ("tick", T[1] + 0.4), ("tick", T[1] + 0.6),
           ("pop", T[1] + V[1] * 0.62 + 0.12), ("pop", T[1] + V[1] * 0.62 + 0.28),
           ("impact", T[2] + V[2] * 0.54),
           ("pop", T[3] + 1.35), ("pop", T[3] + V[3] * 0.62),
           ("pop", T[4] + V[4] * 0.5), ("pop", T[5] + V[5] * 0.44), ("ding", T[5] + V[5] * 0.44 + 0.85)]
    ev += [("pop", T[6] + V[6] * f) for f in (0.3, 0.52, 0.8)]
    ev += [("impact", T[7] + 0.1), ("pop", T[7] + V[7] * 0.36)]
    ev += [("tick", T[7] + V[7] * 0.44 + k * 0.068) for k in range(11)]
    ev += [("ding", T[7] + V[7] * 0.44 + 1.0)]
    WORK.mkdir(exist_ok=True)
    synth_bed(dur + 0.5, ev)
    mix(vo_events, dur)

    segs = "".join(f'<div class="seg"><i id="seg{i}"></i></div>' for i in range(len(VO)))
    doc = f"""<!doctype html>
<html lang="es" data-resolution="portrait">
  <head>
    <meta charset="UTF-8" />
    <meta name="viewport" content="width=1080, height=1920" />
    <script src="vendor/gsap.min.js"></script>
    <style>{CSS}</style>
  </head>
  <body>
    <div id="root" data-composition-id="main" data-start="0" data-duration="{dur}" data-width="1080" data-height="1920">
{HTML}
      <div class="segs">{segs}</div>
      <div class="hud mono"><span><em>•</em>Axis · Córdoba</span><span>IA en empresas</span></div>
      <div class="wipe2"></div><div class="wipe"></div>
      <audio id="master" class="clip" src="master.m4a" data-start="0" data-duration="{dur}" data-track-index="9" data-volume="1"></audio>
    </div>
    <script>
      const T = {json.dumps(T)}, D = {json.dumps(D)}, V = {json.dumps(V)};
{JS}
    </script>
  </body>
</html>
"""
    (OUT / "index.html").write_text(doc)
    (OUT / "timeline.json").write_text(json.dumps({"duration": dur, "T": T, "D": D, "V": V}, indent=1))
    print(f"reel-01: {dur}s · scenes at {T}")


if __name__ == "__main__":
    build()
