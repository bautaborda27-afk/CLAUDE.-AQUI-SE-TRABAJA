"""Chayil: price cards for each menu item.

Usage:  python3 chayil/src/build.py [slug ...]
Reads products.json, crops/grades each photo, writes HTML into chayil/src/html/
and renders PNGs (1080x1350 @2x) into chayil/precios/ with render.js.
"""
import json, os, sys, subprocess
from PIL import Image, ImageEnhance, ImageOps

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from illustrations import ILLUSTRATIONS

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "src")
PHOTOS = os.environ.get("CHAYIL_PHOTOS", os.path.join(ROOT, "fotos"))
HTML = os.path.join(SRC, "html")
OUT = os.path.join(ROOT, "precios")
os.makedirs(HTML, exist_ok=True)
os.makedirs(OUT, exist_ok=True)

W, H = 1080, 1350          # Instagram 4:5 (rendered at 2x)
PHOTO_TOP = 560            # photo occupies y = PHOTO_TOP .. H
PH_W, PH_H = W * 2, (H - PHOTO_TOP) * 2


def prep_photo(p):
    if p.get("illus"):
        return None
    """Crop the photo to the photo window and give it the house grade."""
    im = ImageOps.exif_transpose(Image.open(os.path.join(PHOTOS, p["photo"]))).convert("RGB")
    iw, ih = im.size
    ratio = PH_W / PH_H
    # crop: centre (cx, cy) as 0..1 of the image, zoom >= 1
    cx, cy = p.get("cx", 0.5), p.get("cy", 0.5)
    zoom = p.get("zoom", 1.0)
    cw = min(iw, ih * ratio) / zoom
    ch = cw / ratio
    x0 = min(max(cx * iw - cw / 2, 0), iw - cw)
    y0 = min(max(cy * ih - ch / 2, 0), ih - ch)
    im = im.crop((int(x0), int(y0), int(x0 + cw), int(y0 + ch))).resize((PH_W, PH_H), Image.LANCZOS)
    g = p.get("grade", {})
    im = ImageEnhance.Brightness(im).enhance(g.get("bright", 1.05))
    im = ImageEnhance.Contrast(im).enhance(g.get("contrast", 1.1))
    im = ImageEnhance.Color(im).enhance(g.get("sat", 1.12))
    # gentle warm tone, like the brand posters
    r, gg, b = im.split()
    warm = g.get("warm", 1.03)
    if warm != 1.0:
        r = r.point(lambda v: min(255, int(v * warm)))
        b = b.point(lambda v: int(v / warm))
        im = Image.merge("RGB", (r, gg, b))
    path = os.path.join(HTML, f"{p['slug']}.jpg")
    im.save(path, quality=93)
    return os.path.basename(path)


def font_faces():
    fonts = "../../fonts"
    faces = []
    for w in (400, 500, 600, 700):
        for s in ("normal", "italic"):
            faces.append(f"@font-face{{font-family:'Cormorant Garamond';font-weight:{w};font-style:{s};"
                         f"src:url({fonts}/cormorant-garamond-latin-{w}-{s}.woff2) format('woff2');}}")
    for w in (400, 500, 600):
        faces.append(f"@font-face{{font-family:'Montserrat';font-weight:{w};font-style:normal;"
                     f"src:url({fonts}/montserrat-latin-{w}-normal.woff2) format('woff2');}}")
        faces.append(f"@font-face{{font-family:'Playfair Display';font-weight:{w};font-style:italic;"
                     f"src:url({fonts}/playfair-display-latin-{w}-italic.woff2) format('woff2');}}")
    return "\n".join(faces)


PIN = ('<svg viewBox="0 0 24 24" width="26" height="26" aria-hidden="true">'
       '<path fill="currentColor" d="M12 2a7 7 0 0 0-7 7c0 5.2 7 13 7 13s7-7.8 7-13a7 7 0 0 0-7-7Zm0 9.6A2.6 2.6 0 1 1 12 6.4a2.6 2.6 0 0 1 0 5.2Z"/></svg>')


def page(p, photo):
    name_lines = "<br>".join(p["name"])
    unit = f'<span class="unit">{p["unit"]}</span>' if p.get("unit") else ""
    tag = f'<div class="tag">{p["tag"]}</div>' if p.get("tag") else ""
    size = p.get("name_size", 118)
    if p.get("illus"):
        visual = (f'<div class="halo"></div><div class="ring"></div>'
                  f'<div class="illus">{ILLUSTRATIONS[p["illus"]]}</div>')
    else:
        visual = '<div class="photo"></div><div class="fade"></div><div class="foot-shade"></div>'
    return f"""<!DOCTYPE html>
<html lang="es"><head><meta charset="utf-8"><title>{' '.join(p['name'])}</title>
<style>
{font_faces()}
:root{{
  --sage:#8FA286; --sage-soft:#A8B59D; --sage-deep:#566A4E;
  --cream:#F5F1DE; --gold:#C9A96A;
}}
*{{box-sizing:border-box;margin:0;padding:0}}
html,body{{width:{W}px;height:{H}px;overflow:hidden;background:var(--sage)}}
.poster{{position:relative;width:{W}px;height:{H}px;overflow:hidden;background:var(--sage);
  font-family:'Cormorant Garamond',serif;color:var(--cream)}}
.photo{{position:absolute;left:0;right:0;top:{PHOTO_TOP}px;bottom:0;
  background:url({photo}) center/cover no-repeat}}
/* sage wall melting into the photo, as in the brand posters */
.fade{{position:absolute;left:0;right:0;top:{PHOTO_TOP - 2}px;height:{p.get('fade', 340)}px;
  background:linear-gradient(to bottom,
    rgba(143,162,134,1) 0%, rgba(143,162,134,.97) 26%, rgba(143,162,134,.8) 44%,
    rgba(143,162,134,.45) 64%, rgba(143,162,134,.16) 84%, rgba(143,162,134,0) 100%)}}
.foot-shade{{position:absolute;left:0;right:0;bottom:0;height:200px;
  background:linear-gradient(to top, rgba(28,34,24,.62), rgba(28,34,24,0))}}
/* soft paper grain over the sage */
.grain{{position:absolute;inset:0 0 auto 0;height:{PHOTO_TOP + 120}px;opacity:.07;mix-blend-mode:multiply;
  background-image:radial-gradient(rgba(0,0,0,.9) .6px, transparent .7px);background-size:5px 5px}}
.frame{{position:absolute;inset:26px;border:1.5px solid rgba(245,241,222,.55);border-radius:6px;pointer-events:none}}
.logo{{position:absolute;top:58px;left:50%;transform:translateX(-50%);width:236px;
  filter:drop-shadow(0 2px 6px rgba(40,50,35,.18))}}
.kicker{{position:absolute;top:304px;width:100%;text-align:center;font-family:'Montserrat',sans-serif;
  font-weight:500;font-size:23px;letter-spacing:.42em;text-indent:.42em;color:var(--cream);opacity:.95}}
.kicker:before,.kicker:after{{content:"";display:inline-block;width:46px;height:1.5px;background:var(--cream);
  opacity:.7;vertical-align:middle;margin:0 22px}}
h1{{position:absolute;top:{p.get('name_top', 344)}px;width:100%;text-align:center;font-family:'Playfair Display',serif;
  font-style:italic;font-weight:500;font-size:{size}px;line-height:.98;letter-spacing:-.01em;
  color:var(--cream);text-shadow:0 3px 14px rgba(50,62,44,.28)}}
.price-wrap{{position:absolute;top:{p.get('price_top', 600)}px;width:100%;display:flex;flex-direction:column;align-items:center;gap:18px}}
.pill{{background:var(--cream);color:var(--sage-deep);border-radius:999px;padding:6px 64px 14px;
  font-family:'Playfair Display',serif;font-style:italic;font-weight:500;font-size:112px;line-height:1.1;
  box-shadow:0 14px 34px rgba(30,40,26,.28), 0 2px 0 rgba(255,255,255,.6) inset;display:flex;align-items:baseline;gap:14px;
  font-variant-numeric:lining-nums;font-feature-settings:'lnum' 1}}
.unit{{font-family:'Montserrat',sans-serif;font-style:normal;font-weight:600;font-size:30px;letter-spacing:.12em;color:var(--sage-deep)}}
.tag{{border:2px solid var(--cream);border-radius:999px;padding:12px 40px;font-family:'Montserrat',sans-serif;
  font-weight:500;font-size:24px;letter-spacing:.24em;text-indent:.24em;color:var(--cream);
  background:rgba(86,106,78,.35);backdrop-filter:blur(6px);text-shadow:0 1px 4px rgba(0,0,0,.25)}}
/* illustrated variant (items without a photo yet) */
.halo{{position:absolute;left:50%;top:{p.get('illus_cy', 990)}px;width:500px;height:500px;transform:translate(-50%,-50%);
  border-radius:50%;background:radial-gradient(circle, rgba(245,241,222,.16) 0%, rgba(245,241,222,.07) 60%, rgba(245,241,222,0) 72%)}}
.ring{{position:absolute;left:50%;top:{p.get('illus_cy', 990)}px;width:470px;height:470px;transform:translate(-50%,-50%);
  border-radius:50%;border:2.5px solid rgba(245,241,222,.75)}}
.illus{{position:absolute;left:50%;top:{p.get('illus_cy', 990)}px;transform:translate(-50%,-50%) scale(.84);color:var(--cream);
  filter:drop-shadow(0 2px 6px rgba(40,50,35,.15))}}
.address{{position:absolute;bottom:56px;width:100%;display:flex;justify-content:center;align-items:center;gap:12px;
  font-family:'Cormorant Garamond',serif;font-weight:600;font-size:40px;color:var(--cream);letter-spacing:.01em;
  text-shadow:0 2px 10px rgba(0,0,0,.45)}}
</style></head>
<body><div class="poster">
  {visual}
  <div class="grain"></div>
  <div class="frame"></div>
  <img class="logo" src="../../brand/logo_full_cream.png" alt="Chayil">
  <div class="kicker">{p['kicker']}</div>
  <h1>{name_lines}</h1>
  <div class="price-wrap"><div class="pill">{p['price']}{unit}</div>{tag}</div>
  <div class="address">{PIN}<span>Iturraspe 1963</span></div>
</div></body></html>"""


def main():
    products = json.load(open(os.path.join(SRC, "products.json")))
    only = set(sys.argv[1:])
    todo = [p for p in products if not only or p["slug"] in only]
    for p in todo:
        photo = prep_photo(p)
        with open(os.path.join(HTML, f"{p['slug']}.html"), "w") as f:
            f.write(page(p, photo))
    subprocess.run(["node", os.path.join(SRC, "render.js"), HTML, OUT] + [p["slug"] for p in todo], check=True)


if __name__ == "__main__":
    main()
