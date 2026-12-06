"""Chayil promo posters on the original photos (Instagram 4:5, 1080x1350 rendered at 2x).

Usage:  python3 chayil/src/promos/promos.py [slug ...]
Each poster is one original Drive photo, cropped to 4:5 with its own background.
The text sits on the part of the photo that is background, over a soft sage
shadow that fades into the picture (no cut-outs, no hard edges).
Photos are read from CHAYIL_PHOTOS (default: chayil/fotos/).
"""
import json, os, subprocess, sys
from PIL import Image, ImageEnhance, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.dirname(HERE)
ROOT = os.path.dirname(SRC)
sys.path.insert(0, SRC)
from build import font_faces, PIN  # noqa: E402

PHOTOS = os.environ.get("CHAYIL_PHOTOS", os.path.join(ROOT, "fotos"))
HTML = os.path.join(SRC, "html")
OUT = os.path.join(ROOT, "promos")
os.makedirs(HTML, exist_ok=True)
os.makedirs(OUT, exist_ok=True)

PW, PH = 2160, 2700
PROMOS = json.load(open(os.path.join(HERE, "promos.json")))


def prep_photo(p):
    """4:5 crop of the photo: x0/y0 = top-left as 0..1 of the photo, zoom >= 1."""
    c = p["crop"]
    im = Image.open(os.path.join(PHOTOS, c["photo"])).convert("RGB")
    W, H = im.size
    ratio = PW / PH
    cw, ch = (H * ratio, H) if W / H > ratio else (W, W / ratio)   # largest 4:5 window
    cw, ch = cw / c.get("zoom", 1), ch / c.get("zoom", 1)
    x0 = min(max(c["x0"] * W, 0), W - cw)
    y0 = min(max(c.get("y0", 0) * H, 0), H - ch)
    im = im.crop((round(x0), round(y0), round(x0 + cw), round(y0 + ch))).resize((PW, PH), Image.LANCZOS)
    im = im.filter(ImageFilter.UnsharpMask(radius=2, percent=60, threshold=2))
    g = p.get("grade", {})
    im = ImageEnhance.Brightness(im).enhance(g.get("bright", 1.04))
    im = ImageEnhance.Contrast(im).enhance(g.get("contrast", 1.08))
    im = ImageEnhance.Color(im).enhance(g.get("sat", 1.10))
    warm = g.get("warm", 1.03)
    if warm != 1:
        r, gg, b = im.split()
        r = r.point(lambda v: min(255, int(v * warm)))
        b = b.point(lambda v: int(v / warm))
        im = Image.merge("RGB", (r, gg, b))
    path = os.path.join(HTML, f"{p['slug']}-photo.jpg")
    im.save(path, quality=94)
    return os.path.basename(path)


def page(p, photo):
    side = p.get("side", "right")
    col = p.get("col", [470, 30] if side == "right" else [30, 470])  # left, right margins
    lines = "".join(f'<span style="font-size:{s}px">{t}</span>' for t, s in zip(p["title"], p["title_sizes"]))
    t = p.get("top", {})
    sx, sy = p.get("shade_at", [75 if side == "right" else 25, 24])
    sw, sh = p.get("shade_size", [62, 46])
    so = p.get("shade", .80)
    tag = p.get("tag", "ITURRASPE 1963")
    return f"""<!DOCTYPE html>
<html lang="es"><head><meta charset="utf-8"><title>Chayil · {p['kicker']}</title>
<style>
{font_faces()}
:root{{--sage-deep:#566A4E;--cream:#F5F1DE}}
*{{box-sizing:border-box;margin:0;padding:0}}
html,body{{width:1080px;height:1350px;overflow:hidden}}
.poster{{position:relative;width:1080px;height:1350px;overflow:hidden;color:var(--cream);
  background:url({photo}) 0 0/1080px 1350px no-repeat}}
/* soft sage shadow behind the text, melting into the photo */
.shade{{position:absolute;inset:0;background:
  radial-gradient(ellipse {sw}% {sh}% at {sx}% {sy}%, rgba(46,58,41,{so}) 0%, rgba(46,58,41,{so * .78:.2f}) 38%,
    rgba(46,58,41,{so * .38:.2f}) 66%, rgba(46,58,41,0) 100%),
  linear-gradient(to bottom, rgba(46,58,41,{p.get('top_shade', .35)}) 0%, rgba(46,58,41,0) 34%)}}
.foot{{position:absolute;left:0;right:0;bottom:0;height:260px;
  background:linear-gradient(to top, rgba(30,37,27,.62) 0%, rgba(30,37,27,.30) 45%, rgba(30,37,27,0) 100%)}}
.col{{position:absolute;left:{col[0]}px;right:{col[1]}px;top:0;display:flex;flex-direction:column;align-items:center;text-align:center}}
.logo{{width:{p.get('logo_w', 220)}px;margin-top:{t.get('logo', 46)}px;filter:drop-shadow(0 2px 10px rgba(20,26,18,.45))}}
.kicker{{margin-top:{t.get('kicker', 20)}px;font-family:'Montserrat',sans-serif;font-weight:500;font-size:24px;
  letter-spacing:.42em;text-indent:.42em;text-shadow:0 1px 8px rgba(20,26,18,.55)}}
h1{{margin-top:{t.get('title', 4)}px;font-family:'Playfair Display',serif;font-style:italic;font-weight:500;
  line-height:1.02;letter-spacing:-.01em;text-shadow:0 3px 16px rgba(20,26,18,.55);display:flex;flex-direction:column;align-items:center}}
.pill{{margin-top:{t.get('price', 22)}px;background:var(--cream);color:var(--sage-deep);border-radius:999px;padding:2px 52px 10px;
  font-family:'Playfair Display',serif;font-style:italic;font-weight:500;font-size:{p.get('price_size', 90)}px;line-height:1.1;
  box-shadow:0 14px 34px rgba(15,20,12,.40), 0 2px 0 rgba(255,255,255,.6) inset;
  font-variant-numeric:lining-nums;font-feature-settings:'lnum' 1}}
.tag{{position:absolute;bottom:44px;left:50%;transform:translateX(-50%);border:2px solid var(--cream);border-radius:999px;
  padding:11px 34px 11px 26px;font-family:'Montserrat',sans-serif;font-weight:500;font-size:23px;letter-spacing:.24em;
  display:flex;align-items:center;gap:12px;white-space:nowrap;background:rgba(46,58,41,.38);backdrop-filter:blur(3px);
  text-shadow:0 1px 4px rgba(0,0,0,.3)}}
.tag svg{{width:22px;height:22px}}
</style></head>
<body><div class="poster">
  <div class="shade"></div><div class="foot"></div>
  <div class="col">
    <img class="logo" src="../../brand/logo_full_cream.png" alt="Chayil">
    <div class="kicker">{p['kicker']}</div>
    <h1>{lines}</h1>
    {f'<div class="pill">{p["price"]}</div>' if p.get("price") else ''}
  </div>
  <div class="tag">{PIN}<span>{tag}</span></div>
</div></body></html>"""


def main():
    only = set(sys.argv[1:])
    todo = [p for p in PROMOS if not only or p["slug"] in only]
    for p in todo:
        photo = prep_photo(p)
        with open(os.path.join(HTML, f"{p['slug']}.html"), "w") as f:
            f.write(page(p, photo))
    subprocess.run(["node", os.path.join(SRC, "render.js"), HTML, OUT] + [p["slug"] for p in todo], check=True)


if __name__ == "__main__":
    main()
