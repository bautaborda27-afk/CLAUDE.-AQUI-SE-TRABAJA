#!/usr/bin/env python3
"""Reels "¿Qué pasaría si...?" — motion graphics + AI voice (Kokoro, local).

Reads the scripts from ../guiones-que-pasaria-si/*.md and builds one vertical
reel per script: question -> hook -> 4 numbered scenes -> punchline. Every scene
is timed to its voiceover line. One HyperFrames project (proj/) is rewritten
and rendered per reel; finals land in output/QPS_<num>.mp4.

  python3 build_qps.py tts            # pre-generate all voice lines (parallel)
  python3 build_qps.py 1 2 3          # build + render the given reels
  python3 build_qps.py 1-50
"""
import html
import json
import re
import shutil
import subprocess
import sys
import textwrap
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path(__file__).resolve().parent
REPO = ROOT.parent
SH = REPO / "savinghub"
sys.path.insert(0, str(SH))
import build_vo  # noqa: E402  (tts cache + duration helpers)
import mg_assets  # noqa: E402  (beat synth)

build_vo.TTS = ROOT / "work" / "tts"
PROJ = ROOT / "proj"
WORK = ROOT / "work"
SFX = WORK / "sfx"
OUT = ROOT / "output"
GSAP = Path.home() / ".cache/hyperframes-vendor/gsap.min.js"

# hook emoji + one per scene
EMOJI = {
    1: "🌍🥖📧🚀🐕", 2: "📦🏍🐶🪜⭐", 3: "🎧☎🎂🤖📈", 4: "👴💵📊🙏🍔", 5: "🏢🌀🔗🧊⏳",
    6: "💻🌳⌨🙅☕", 7: "💸🧀🚌🛒🍝", 8: "🍞🎤💰🚶✨", 9: "🎬🏠📺⏰🛋", 10: "🥤🤝🥫🤷🎅",
    11: "🗳📋🎙🏡🌙", 12: "🤑🏔☕😂🐔", 13: "🏝🧺🍽🛏🥛", 14: "🏗📖🔧🔩🛗", 15: "🏦🧢🧸🍦🍟",
    16: "🏰🎟🐭🏥🎆", 17: "🔎😰🧓📚🧾", 18: "📢🚗🌸🏦😭", 19: "🧍📦⭐🗣🔁", 20: "✊👔🐌🕳📉",
    21: "🌕💡🕯🐺🌊", 22: "🎄🔌🧮📸✈", 23: "🧊📐🛒🕊📱", 24: "🧾🚚🗄🛣💎", 25: "☕✍🔐😱😉",
    26: "👔🪑📧🗓🏖", 27: "🚨🥐⛓⚖📬", 28: "😁🎭🥱👏😬", 29: "📅🌵🤔😤🙋", 30: "❄🧥📦🕵🕊",
    31: "✉🔓🚫🙈😶", 32: "🪑💦🤨🧐📞", 33: "🍖🔥🃏🍮🕔", 34: "💼👏🥖🎉🤝", 35: "🏆🦶🏊☎🔑",
    36: "🛸🚁🧉👵🍰", 37: "⚖🚇🍣🙅🎲", 38: "🧠💭😩😶🚽", 39: "🛋💻🍗🐕🚻", 40: "💪🥊👵🎟🎬",
    41: "💬🤫📉🚗🕸", 42: "💃📹🕺🌀🔢", 43: "🏖🕵🚽🕶🍹", 44: "☕🧟🫖👅📄", 45: "📄🔍🤷➕💸",
    46: "🎓🤣🎙📱🖨", 47: "🪑⭐👻🚚✊", 48: "💵✉🍻🤯🧮", 49: "🍸🌅🤗💌😴", 50: "🎤🟥🙏🆓😢",
}

# real people -> generic characters (per reel, plain string replacements)
GENERIC = {
    1: [("Elon Musk comprara", "un solo magnate comprara"),
        ("en Dogecoin", "en una criptomoneda con cara de perro"), ("Musk se da", "El magnate se da")],
    2: [("Jeff Bezos repartiera", "el dueño de la tienda online más grande del mundo repartiera"),
        ("el dueño de Amazon", "el dueño de la tienda"), ("Bezos en moto", "El magnate en moto")],
    3: [("Mark Zuckerberg tuviera que atender el soporte de Instagram",
         "el dueño de una red social tuviera que atender el soporte"),
        ("soy Mark", "soy el dueño"), ("Zuckerberg con vincha", "El dueño con vincha")],
    4: [("Warren Buffett fuera", "el inversor más famoso del mundo fuera"),
        ("Buffett saca", "Tu viejo saca")],
    6: [("Bill Gates volviera", "el fundador de un gigante del software volviera"),
        ("Gates escribe en BASIC", "El fundador escribe en un lenguaje de 1975")],
}

# what the voice says (Kokoro reads Spanish; loanwords spelled phonetically)
PHON = [
    (r"(\d+) AM\b", r"\1 de la mañana"), (r"8:59", "ocho cincuenta y nueve"), (r"(\d+) hs\b\.?", r"\1 horas."),
    (r"4°", "cuarto"), (r"-15%", "menos quince por ciento"), (r"%", " por ciento"), (r"→", ", o sea: "),
    (r"[—–]", ", "), (r"[\"“”'‘’]", ""), (r"\bCEOs\b", "ceos"), (r"\bCEO\b", "ceo"), (r"\bCV\b", "currículum"),
    (r"Netflix", "Nétflix"), (r"Starbucks", "Estárbacs"), (r"LinkedIn", "Línkedin"),
    (r"McDonald's|McDonalds", "Mac Dónals"), (r"Google", "Gúgol"), (r"Apple", "Ápel"), (r"IKEA", "Ikéa"),
    (r"Amazon", "Ámazon"), (r"Disney", "Dísney"), (r"iPan", "ái pan"), (r"WhatsApp", "guatsap"),
    (r"[Hh]ome office", "jóum ófis"), (r"after office", "áfter ófis"), (r"Before office", "Bifór ófis"),
    (r"PowerPoint", "páuer póint"), (r"Excel", "excél"), (r"\bTED\b", "ted"), (r"frameworks", "fréimuorks"),
    (r"\bPrime\b", "práim"), (r"\bmails\b", "méils"), (r"\bmail\b", "méil"), (r"X Pan", "Equis Pan"),
    (r"\bcall\b", "col"), (r"ÅSKENSOR", "Áskensor"), (r"Allen", "álen"), (r"reality", "riáliti"),
    (r"stickers", "estíkers"), (r"\bEnter\b", "énter"), (r"MegaCorp", "Mega Corp"), (r"wifi", "uái fái"),
    (r"Pepsi", "Pepsi"), (r"\s+", " "),
]


def parse():
    reels = {}
    for md in sorted((REPO / "guiones-que-pasaria-si").glob("*.md")):
        cur = None
        for line in md.read_text().splitlines():
            m = re.match(r"\*\*(\d{3})\. (.+)\*\*$", line)
            if m:
                cur = reels[int(m.group(1))] = {"q": m.group(2)}
            elif cur is not None and line.startswith("- Gancho: "):
                cur["hook"] = line[10:].strip()
            elif cur is not None and line.startswith("- Escenas: "):
                cur["scenes"] = [s.strip() for s in re.split(r"\(\d\)", line[11:]) if s.strip()]
            elif cur is not None and line.startswith("- Remate: "):
                cur["end"] = line[10:].strip()
    for n, r in reels.items():
        for a, b in GENERIC.get(n, []):
            for k in ("q", "hook", "end"):
                r[k] = r[k].replace(a, b)
            r["scenes"] = [s.replace(a, b) for s in r["scenes"]]
    return reels


def say(text):
    for pat, rep in PHON:
        text = re.sub(pat, rep, text)
    return text.strip()


def lines_of(r):
    """Voice lines in order: question, hook, 4 scenes, punchline."""
    return [say(x) for x in [r["q"], r["hook"], *r["scenes"], r["end"]]]


CSS = """
@font-face { font-family: "Anton"; src: url("fonts/Anton.woff2") format("woff2"); font-display: block; }
@font-face { font-family: "Emo"; src: url("fonts/NotoColorEmoji.ttf") format("truetype"); font-display: block; }
@font-face { font-family: "JBM"; src: url("fonts/JetBrainsMono-Bold.woff2") format("woff2"); font-weight: 700; font-display: block; }
:root { --acc: #FFD60A; --white: #FFFFFF; --ink: #0b0b0d; --ink2: #18181c; --mute: #8d8d95; }
* { margin: 0; padding: 0; box-sizing: border-box; }
html, body { width: 1080px; height: 1920px; overflow: hidden; background: var(--ink); }
#root { position: relative; width: 1080px; height: 1920px; overflow: hidden; container-type: size;
  font-family: "Anton"; color: var(--white); background: var(--ink); }
.scene { position: absolute; inset: 0; overflow: hidden; }
.inner { position: absolute; inset: 0; }
.grid { position: absolute; inset: 0;
  background: linear-gradient(rgba(255,255,255,.055) 1px, transparent 1px) 0 0 / 6cqw 6cqw,
              linear-gradient(90deg, rgba(255,255,255,.055) 1px, transparent 1px) 0 0 / 6cqw 6cqw, var(--ink); }
.grid.acc { background: linear-gradient(rgba(0,0,0,.09) 1px, transparent 1px) 0 0 / 6cqw 6cqw,
              linear-gradient(90deg, rgba(0,0,0,.09) 1px, transparent 1px) 0 0 / 6cqw 6cqw, var(--acc); }
.mono { font-family: "JBM"; font-weight: 700; text-transform: uppercase; letter-spacing: .3cqw; }
.chip { display: inline-block; padding: 1.2cqw 2.6cqw; font-size: 3.3cqw; background: var(--acc); color: var(--ink); }
.chip.k { background: var(--ink); color: var(--acc); }
.mask { display: block; overflow: hidden; padding: 4cqw 1cqw 0; margin-top: -4cqw; }
.ln { display: block; will-change: transform; white-space: nowrap; }
.acc { color: var(--acc); }
.emo { position: absolute; left: 0; right: 0; text-align: center; font-family: "Emo"; line-height: 1; }
.emo span { display: inline-block; will-change: transform; }
.ghost { position: absolute; font-family: "Emo"; font-size: 90cqw; line-height: 1; opacity: .07; right: -22cqw; bottom: 2cqh; }
/* question */
.q-chip { position: absolute; left: 8cqw; top: 12cqh; }
.q-title { position: absolute; left: 7cqw; right: 6cqw; top: 18cqh; text-transform: uppercase; }
.q-title .ln { line-height: .98; }
.q-emo { top: 66cqh; font-size: 30cqw; }
/* hook */
.h-quote { position: absolute; left: 8cqw; top: 15cqh; font-size: 40cqw; line-height: 1; color: var(--acc); height: 20cqw; }
.h-card { position: absolute; left: 7cqw; right: 7cqw; top: 31cqh; background: var(--white); color: var(--ink);
  border-radius: 4cqw; padding: 5cqw 5cqw 6cqw; box-shadow: 0 3cqw 0 var(--acc); text-transform: uppercase; }
.h-card .ln { line-height: 1.02; }
.h-emo { top: 12cqh; font-size: 22cqw; text-align: right; right: 9cqw; }
/* numbered scene */
.segs { position: absolute; left: 8cqw; right: 8cqw; top: 10cqh; display: flex; gap: 2cqw; }
.seg { flex: 1; height: 1.2cqw; background: #34343a; overflow: hidden; }
.seg i { display: block; height: 100%; background: var(--acc); transform-origin: left center; }
.num { position: absolute; left: 7cqw; top: 13cqh; font-size: 30cqw; line-height: 1; color: transparent; -webkit-text-stroke: .5cqw var(--acc); }
.s-emo { top: 25cqh; font-size: 40cqw; }
.s-cap { position: absolute; left: 7cqw; right: 6cqw; top: 52cqh; text-transform: uppercase; }
.s-cap .ln { line-height: 1.04; }
.s-bar { position: absolute; left: 8cqw; top: 49.5cqh; width: 22cqw; height: 1.3cqw; background: var(--acc); transform-origin: left center; }
/* punchline */
.e-chip { position: absolute; left: 8cqw; top: 17cqh; }
.e-cap { position: absolute; left: 7cqw; right: 6cqw; top: 23cqh; text-transform: uppercase; color: var(--ink); }
.e-cap .ln { line-height: 1.02; }
.e-emo { top: 11cqh; font-size: 20cqw; text-align: right; right: 9cqw; }
.e-cta { position: absolute; left: 0; right: 0; top: 76cqh; text-align: center; }
.e-cta span { display: inline-block; background: var(--ink); color: var(--acc); font-size: 5.6cqw; padding: 1.8cqw 5cqw 2.2cqw; border-radius: 99cqw; }
/* HUD + wipes */
.hud { position: absolute; left: 8cqw; right: 8cqw; top: 6cqh; display: flex; justify-content: space-between; font-size: 2.6cqw; z-index: 50; color: var(--mute); }
.hud .dot { display: inline-block; width: 1.8cqw; height: 1.8cqw; background: var(--acc); margin-right: 1.4cqw; vertical-align: -.1cqw; }
.prog { position: absolute; left: 0; bottom: 0; height: .9cqw; width: 100%; background: var(--acc); transform-origin: left center; z-index: 50; }
.wipe { position: absolute; left: 0; right: 0; top: 0; height: 100%; background: var(--acc); z-index: 60; }
.wipe2 { position: absolute; left: 0; right: 0; top: 0; height: 100%; background: var(--white); z-index: 59; }
"""


def fit(text, options, max_lines, avail=85):
    """Pick the biggest font (cqw) whose wrap fits max_lines; Anton caps average ~0.48em."""
    for size, _ in options:
        width = int(avail / (size * 0.48))
        lines = textwrap.wrap(text, width, break_long_words=False)
        if len(lines) <= max_lines:
            return size, lines
    return size, lines


def masked(lines, size, accent_last=False):
    out = []
    for i, l in enumerate(lines):
        cls = "ln acc" if accent_last and i == len(lines) - 1 else "ln"
        out.append(f'<span class="mask"><span class="{cls}" style="font-size:{size}cqw">{html.escape(l)}</span></span>')
    return "".join(out)


class Comp:
    def __init__(self):
        self.html, self.js, self.sfx, self.n = [], [], [], 0

    def scene(self, t, d, inner, bg="grid"):
        self.n += 1
        sid = f"s{self.n}"
        self.html.append(f'<div id="{sid}" class="clip scene" data-start="{t:.2f}" data-duration="{d:.2f}" '
                         f'data-track-index="{1 + self.n % 2}"><div class="{bg}"></div><div class="inner">{inner}</div></div>')
        self.js.append(f'tl.fromTo("#{sid} .inner", {{ scale: 1 }}, {{ scale: 1.035, duration: {d:.2f}, ease: "none", immediateRender: true }}, {t:.2f});')
        return sid

    def reveal(self, sel, t, stagger=0.09):
        self.js.append(f'tl.fromTo("{sel} .ln", {{ yPercent: 115 }}, {{ yPercent: 0, duration: 0.5, ease: "power4.out", '
                       f'stagger: {stagger}, immediateRender: true }}, {t:.2f});')

    def pop(self, sel, t, frm="scale: 0", dur=0.4, ease="back.out(2)"):
        self.js.append(f'tl.fromTo("{sel}", {{ {frm}, opacity: 0 }}, {{ scale: 1, x: 0, y: 0, rotation: 0, opacity: 1, '
                       f'duration: {dur}, ease: "{ease}", immediateRender: true }}, {t:.2f});')

    def emoji(self, sel, t, d, rot=6):
        self.pop(sel, t, frm="scale: 0, rotation: -30", dur=0.55, ease="back.out(2.2)")
        self.js.append(f'tl.to("{sel}", {{ y: -26, rotation: {rot}, duration: {max(d - 0.7, 0.4):.2f}, ease: "sine.inOut" }}, {t + 0.6:.2f});')
        self.sfx.append(("impact", t + 0.05, 0.3))

    def question(self, t, d, text, emo):
        size, lines = fit(text.upper(), [(13.5, 15), (12, 17), (10.5, 20), (9.2, 23), (8.2, 26)], 6)
        inner = (f'<div class="ghost">{emo}</div><div class="q-chip"><span class="chip mono">Escenario hipotético</span></div>'
                 f'<div class="q-title">{masked(lines, size, accent_last=True)}</div>'
                 f'<div class="emo q-emo"><span>{emo}</span></div>')
        sid = self.scene(t, d, inner)
        self.pop(f"#{sid} .chip", t + 0.05, frm="x: -80")
        self.reveal(f"#{sid} .q-title", t + 0.12, stagger=0.11)
        self.emoji(f"#{sid} .q-emo span", t + 0.75, d - 0.75)
        self.sfx += [("click", t + 0.05, 0.2), ("whoosh", t + 0.12, 0.2)]

    def hook(self, t, d, text, emo):
        size, lines = fit(text.upper(), [(10.5, 18), (9.2, 21), (8.2, 24), (7.2, 27), (6.4, 30)], 7, avail=74)
        inner = (f'<div class="h-quote">“</div><div class="emo h-emo"><span>{emo}</span></div>'
                 f'<div class="h-card">{masked(lines, size)}</div>')
        sid = self.scene(t, d, inner)
        self.pop(f"#{sid} .h-quote", t + 0.05, frm="scale: 0, rotation: -40")
        self.js.append(f'tl.fromTo("#{sid} .h-card", {{ y: 900, rotation: 6 }}, {{ y: 0, rotation: -1.5, duration: 0.6, '
                       f'ease: "back.out(1.3)", immediateRender: true }}, {t + 0.05:.2f});')
        self.reveal(f"#{sid} .h-card", t + 0.4, stagger=0.08)
        self.emoji(f"#{sid} .h-emo span", t + 0.6, d - 0.6, rot=-8)
        self.sfx.append(("whoosh", t + 0.05, 0.22))

    def numbered(self, t, d, k, total, text, emo):
        size, lines = fit(text.upper(), [(9.4, 21), (8.4, 23), (7.5, 26), (6.7, 29)], 7)
        segs = "".join(f'<div class="seg"><i class="g{j}"></i></div>' for j in range(total))
        inner = (f'<div class="segs">{segs}</div><div class="num">0{k}</div>'
                 f'<div class="emo s-emo"><span>{emo}</span></div><div class="s-bar"></div>'
                 f'<div class="s-cap">{masked(lines, size)}</div>')
        sid = self.scene(t, d, inner)
        for j in range(total):
            if j < k - 1:
                self.js.append(f'tl.set("#{sid} .g{j}", {{ scaleX: 1 }}, {t:.2f});')
            elif j == k - 1:
                self.js.append(f'tl.fromTo("#{sid} .g{j}", {{ scaleX: 0 }}, {{ scaleX: 1, duration: {d - 0.2:.2f}, ease: "none", immediateRender: true }}, {t:.2f});')
            else:
                self.js.append(f'tl.set("#{sid} .g{j}", {{ scaleX: 0 }}, {t:.2f});')
        self.js.append(f'tl.fromTo("#{sid} .num", {{ x: -500, opacity: 0 }}, {{ x: 0, opacity: 1, duration: 0.5, ease: "power4.out", immediateRender: true }}, {t + 0.05:.2f});')
        self.emoji(f"#{sid} .s-emo span", t + 0.15, d - 0.15, rot=7 if k % 2 else -7)
        self.js.append(f'tl.fromTo("#{sid} .s-bar", {{ scaleX: 0 }}, {{ scaleX: 1, duration: 0.4, ease: "power3.inOut", immediateRender: true }}, {t + 0.3:.2f});')
        self.reveal(f"#{sid} .s-cap", t + 0.35, stagger=0.08)
        self.sfx += [("click", t + 0.35, 0.2)]

    def punch(self, t, d, text, emo):
        size, lines = fit(text.upper(), [(11, 18), (9.8, 20), (8.6, 23), (7.6, 26), (6.8, 29)], 7)
        inner = (f'<div class="e-chip"><span class="chip k mono">Remate</span></div>'
                 f'<div class="e-cap">{masked(lines, size)}</div>'
                 f'<div class="emo e-emo"><span>{emo}</span></div>'
                 f'<div class="e-cta"><span>SEGUINOS PARA MÁS</span></div>')
        sid = self.scene(t, d, inner, bg="grid acc")
        self.pop(f"#{sid} .chip", t + 0.05, frm="x: -80")
        self.reveal(f"#{sid} .e-cap", t + 0.15, stagger=0.1)
        self.emoji(f"#{sid} .e-emo span", t + 0.8, d - 0.8)
        self.pop(f"#{sid} .e-cta span", t + d - 1.6, frm="scale: 0")
        self.js.append(f'tl.to("#{sid} .e-cta span", {{ scale: 1.07, duration: 0.25, ease: "power2.out", yoyo: true, repeat: 3 }}, {t + d - 1.1:.2f});')
        self.sfx += [("riser", t - 0.8, 0.2), ("impact", t + 0.1, 0.45), ("click", t + d - 1.6, 0.25)]


def ensure_assets():
    if not (PROJ / "index.html").exists():
        subprocess.run(["hyperframes", "init", PROJ.name, "--non-interactive", "--example", "blank",
                        "--resolution", "portrait"], cwd=ROOT, check=True, stdin=subprocess.DEVNULL,
                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    for sub in ("fonts", "vendor"):
        (PROJ / sub).mkdir(exist_ok=True)
    for f in ("Anton.woff2", "JetBrainsMono-Bold.woff2"):
        shutil.copy(SH / "fonts" / f, PROJ / "fonts" / f)
    shutil.copy(GSAP, PROJ / "vendor/gsap.min.js")
    shutil.copy("/usr/share/fonts/truetype/noto/NotoColorEmoji.ttf", PROJ / "fonts/NotoColorEmoji.ttf")
    if not (SFX / "riser.wav").exists():
        import build_audio
        build_audio.SFX = SFX
        SFX.mkdir(parents=True, exist_ok=True)
        build_audio.make_sfx()
    if not (WORK / "beat.wav").exists():
        mg_assets.MG = WORK
        mg_assets.synth_beat(90.0)


def mix(sfx, dur, vo_events):
    inputs = ["-i", str(WORK / "beat.wav")]
    chains = [f"[0]atrim=0:{dur},volume=0.10,afade=t=in:d=0.3,afade=t=out:st={dur - 1.0:.2f}:d=1.0[beat]"]
    labels, vo_labels, k = ["[beat]"], [], 1
    for wav, t in vo_events:
        inputs += ["-i", str(wav)]
        chains.append(f"[{k}]aresample=48000,adelay={int(round(t * 1000))}[v{k}]")
        vo_labels.append(f"[v{k}]")
        k += 1
    chains.append("".join(vo_labels) + f"amix=inputs={len(vo_labels)}:normalize=0,highpass=f=80,"
                  "acompressor=threshold=-20dB:ratio=3:attack=5:release=80,loudnorm=I=-15:TP=-2,"
                  "aresample=48000,aformat=channel_layouts=stereo[vo]")
    labels.append("[vo]")
    for f, t, vol in sfx:
        inputs += ["-i", str(SFX / f"{f}.wav")]
        ms = max(0, int(round(t * 1000)))
        chains.append(f"[{k}]aresample=48000,aformat=channel_layouts=stereo,adelay={ms}|{ms},volume={vol * 0.7:.2f}[e{k}]")
        labels.append(f"[e{k}]")
        k += 1
    fc = ";".join(chains) + ";" + "".join(labels) + \
        f"amix=inputs={len(labels)}:duration=first:normalize=0,alimiter=limit=0.95,apad,atrim=0:{dur}[mix]"
    subprocess.run(["ffmpeg", "-v", "error", "-y", *inputs, "-filter_complex", fc, "-map", "[mix]",
                    "-ar", "48000", "-ac", "2", "-c:a", "aac", "-b:a", "192k", str(PROJ / "master.m4a")], check=True)


def build(n, r, render=True):
    ensure_assets()
    emo = EMOJI[n]
    c, t, bounds, vo_events = Comp(), 0.0, [], []
    vo = lines_of(r)
    kinds = ["question", "hook"] + ["numbered"] * 4 + ["punch"]
    texts = [r["q"], r["hook"], *r["scenes"], r["end"]]
    for i, (kind, text, line) in enumerate(zip(kinds, texts, vo)):
        wav = build_vo.tts(line)
        lead = 0.25
        tail = 2.0 if kind == "punch" else 0.3
        d = round(lead + build_vo.duration(wav) + tail + 0.049, 1)
        vo_events.append((wav, t + lead))
        if kind == "question":
            c.question(t, d, text, emo[0])
        elif kind == "hook":
            c.hook(t, d, text, emo[0])
        elif kind == "numbered":
            c.numbered(t, d, i - 1, 4, text, emo[i - 1])
        else:
            c.punch(t, d, text, emo[0])
        t = round(t + d, 2)
        bounds.append(t)
    dur = t
    for b in bounds[:-1]:
        c.js.append(f'tl.fromTo(".wipe2", {{ yPercent: 100 }}, {{ yPercent: -100, duration: 0.42, ease: "power3.inOut", immediateRender: true }}, {b - 0.24:.2f});')
        c.js.append(f'tl.fromTo(".wipe", {{ yPercent: 100 }}, {{ yPercent: -100, duration: 0.42, ease: "power3.inOut", immediateRender: true }}, {b - 0.2:.2f});')
        c.sfx.append(("whoosh", b - 0.2, 0.26))
    c.js.insert(0, 'tl.set(".wipe, .wipe2", { yPercent: 100 }, 0);')
    c.js.append(f'tl.fromTo(".prog", {{ scaleX: 0 }}, {{ scaleX: 1, duration: {dur}, ease: "none", immediateRender: true }}, 0);')
    hud = (f'<div class="hud mono"><span><i class="dot"></i>¿Qué pasaría si…?</span><span>N.º {n:03d}</span></div>'
           f'<div class="prog"></div><div class="wipe2"></div><div class="wipe"></div>')
    nl = "\n"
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
{nl.join("      " + h for h in c.html)}
      {hud}
      <audio id="master" class="clip" src="master.m4a" data-start="0" data-duration="{dur}" data-track-index="9" data-volume="1"></audio>
    </div>
    <script>
      const tl = gsap.timeline({{ paused: true }});
{nl.join("      " + j for j in c.js)}
      window.__timelines["main"] = tl;
      tl.seek(0);
    </script>
  </body>
</html>
"""
    (PROJ / "index.html").write_text(doc)
    mix(c.sfx, dur, vo_events)
    print(f"{n:03d}: {dur:.1f}s", flush=True)
    if not render:
        return
    raw = WORK / f"raw_{n:03d}.mp4"
    subprocess.run(["hyperframes", "render", "-o", str(raw), "--quiet"], cwd=PROJ, check=True,
                   stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL, stderr=subprocess.STDOUT)
    OUT.mkdir(exist_ok=True)
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", str(raw), "-vf", "format=yuv420p", "-c:v", "libx264",
                    "-preset", "slow", "-crf", "21", "-r", "30", "-af", "loudnorm=I=-14:TP=-1.5:LRA=9",
                    "-ar", "48000", "-c:a", "aac", "-b:a", "160k", "-movflags", "+faststart",
                    str(OUT / f"QPS_{n:03d}.mp4")], check=True)
    raw.unlink()


def ids(args):
    out = []
    for a in args:
        if "-" in a:
            lo, hi = a.split("-")
            out += range(int(lo), int(hi) + 1)
        else:
            out.append(int(a))
    return out


if __name__ == "__main__":
    reels = parse()
    if sys.argv[1] == "tts":
        todo = sorted({l for n in ids(sys.argv[2:] or ["1-50"]) for l in lines_of(reels[n])})
        with ThreadPoolExecutor(4) as ex:
            list(ex.map(build_vo.tts, todo))
        print("tts lines:", len(todo))
    else:
        norender = "--no-render" in sys.argv
        for n in ids([a for a in sys.argv[1:] if not a.startswith("--")]):
            build(n, reels[n], render=not norender)
