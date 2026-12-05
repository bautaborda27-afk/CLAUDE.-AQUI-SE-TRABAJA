"""Chayil promo posters (Instagram 4:5, 1080x1350 rendered at 2x).

Usage:  python3 chayil/src/promos/promos.py [slug ...]
Scenes come from scene.py (real product cutouts on a sage wall and a table);
the text is HTML, rendered with ../render.js into chayil/promos/.
"""
import json, os, subprocess, sys

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.dirname(HERE)
sys.path.insert(0, SRC)
sys.path.insert(0, HERE)
from build import font_faces, PIN          # noqa: E402
from scene import compose                  # noqa: E402

ROOT = os.path.dirname(SRC)
HTML = os.path.join(SRC, "html")
OUT = os.path.join(ROOT, "promos")
os.makedirs(HTML, exist_ok=True)
os.makedirs(OUT, exist_ok=True)

PROMOS = json.load(open(os.path.join(HERE, "promos.json")))


def page(p, scene_file):
    lay = p.get("layout", "hero")
    col_left = p.get("col_left", 430 if lay == "hero" else 250)
    col_right = p.get("col_right", 40)
    lines = []
    for i, ln in enumerate(p["title"]):
        size = p["title_sizes"][i]
        lines.append(f'<span style="font-size:{size}px">{ln}</span>')
    t = p.get("top", {})
    return f"""<!DOCTYPE html>
<html lang="es"><head><meta charset="utf-8"><title>Chayil · {p['kicker']}</title>
<style>
{font_faces()}
:root{{--sage-deep:#566A4E;--cream:#F5F1DE}}
*{{box-sizing:border-box;margin:0;padding:0}}
html,body{{width:1080px;height:1350px;overflow:hidden}}
.poster{{position:relative;width:1080px;height:1350px;overflow:hidden;
  background:url({scene_file}) 0 0/1080px 1350px no-repeat;color:var(--cream)}}
.col{{position:absolute;left:{col_left}px;right:{col_right}px;top:0;display:flex;flex-direction:column;align-items:center;text-align:center}}
.logo{{width:{p.get('logo_w', 300)}px;margin-top:{t.get('logo', 50)}px;filter:drop-shadow(0 2px 8px rgba(40,50,35,.22))}}
.kicker{{margin-top:{t.get('kicker', 34)}px;font-family:'Montserrat',sans-serif;font-weight:500;font-size:27px;
  letter-spacing:.42em;text-indent:.42em;text-shadow:0 1px 6px rgba(40,50,35,.25)}}
h1{{margin-top:{t.get('title', 6)}px;font-family:'Playfair Display',serif;font-style:italic;font-weight:500;
  line-height:1.02;letter-spacing:-.01em;text-shadow:0 3px 14px rgba(40,50,35,.30);display:flex;flex-direction:column;align-items:center}}
.pill{{margin-top:{t.get('price', 26)}px;background:var(--cream);color:var(--sage-deep);border-radius:999px;padding:4px 62px 12px;
  font-family:'Playfair Display',serif;font-style:italic;font-weight:500;font-size:{p.get('price_size', 104)}px;line-height:1.1;
  box-shadow:0 14px 34px rgba(30,40,26,.26), 0 2px 0 rgba(255,255,255,.6) inset;
  font-variant-numeric:lining-nums;font-feature-settings:'lnum' 1}}
.tag{{margin-top:{t.get('tag', 22)}px;border:2px solid var(--cream);border-radius:999px;padding:12px 38px 12px 30px;
  font-family:'Montserrat',sans-serif;font-weight:500;font-size:24px;letter-spacing:.24em;
  display:flex;align-items:center;gap:12px;background:rgba(86,106,78,.18);text-shadow:0 1px 4px rgba(0,0,0,.2)}}
.tag svg{{width:22px;height:22px}}
</style></head>
<body><div class="poster">
  <div class="col">
    <img class="logo" src="../../brand/logo_full_cream.png" alt="Chayil">
    <div class="kicker">{p['kicker']}</div>
    <h1>{''.join(lines)}</h1>
    <div class="pill">{p['price']}</div>
    <div class="tag">{PIN}<span>{p.get('tag', 'ITURRASPE 1963')}</span></div>
  </div>
</div></body></html>"""


def main():
    only = set(sys.argv[1:])
    todo = [p for p in PROMOS if not only or p["slug"] in only]
    for p in todo:
        scene = os.path.join(HTML, f"{p['slug']}-scene.png")
        compose(p["items"], scene, seed=p.get("seed", 7), table_y=p.get("table_y", 952))
        with open(os.path.join(HTML, f"{p['slug']}.html"), "w") as f:
            f.write(page(p, os.path.basename(scene)))
        print("scene", p["slug"])
    subprocess.run(["node", os.path.join(SRC, "render.js"), HTML, OUT] + [p["slug"] for p in todo], check=True)


if __name__ == "__main__":
    main()
