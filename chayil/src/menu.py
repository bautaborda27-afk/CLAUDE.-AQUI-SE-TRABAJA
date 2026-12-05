"""Chayil: full price list as an Instagram story (1080x1920 @2x)."""
import os, subprocess, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from build import font_faces, PIN, HTML, OUT, SRC

COMIDAS = [("Pizza muzzarella", "", "$13.000"), ("Pizza especial", "", "$15.000"),
           ("Tostado", "jamón y queso", "$11.000"), ("Bicilíndrico", "c/u", "$3.000")]
BEBIDAS = [("Coca-Cola", "", "$8.000"), ("Coca-Cola chica", "", "$5.000"),
           ("Cerveza", "litro o Corona", "$7.000"), ("Licuado", "", "$10.000"),
           ("Jarra de limonada", "menta y jengibre", "$12.000"), ("Granadina", "", "$1.000")]


def rows(items):
    out = []
    for name, note, price in items:
        n = f'<span class="note">{note}</span>' if note else ""
        out.append(f'<li><span class="name">{name}{n}</span><span class="dots"></span><span class="price">{price}</span></li>')
    return "\n".join(out)


html = f"""<!DOCTYPE html><html lang="es"><head><meta charset="utf-8"><title>Chayil · Lista de precios</title>
<style>
{font_faces()}
*{{box-sizing:border-box;margin:0;padding:0}}
html,body{{width:1080px;height:1920px;overflow:hidden}}
.story{{position:relative;width:1080px;height:1920px;background:#8FA286;color:#F5F1DE;font-family:'Cormorant Garamond',serif;overflow:hidden}}
.story:before{{content:"";position:absolute;inset:0;opacity:.07;mix-blend-mode:multiply;
  background-image:radial-gradient(rgba(0,0,0,.9) .6px, transparent .7px);background-size:5px 5px}}
.frame{{position:absolute;inset:30px;border:1.5px solid rgba(245,241,222,.55);border-radius:6px}}
.logo{{display:block;margin:150px auto 0;width:262px}}
.kicker{{margin-top:34px;text-align:center;font-family:'Montserrat',sans-serif;font-weight:500;font-size:26px;
  letter-spacing:.42em;text-indent:.42em}}
.kicker:before,.kicker:after{{content:"";display:inline-block;width:56px;height:1.5px;background:#F5F1DE;opacity:.7;
  vertical-align:middle;margin:0 24px}}
.card{{margin:40px 84px 0;background:#F5F1DE;color:#4F6348;border-radius:28px;padding:44px 56px 40px;
  box-shadow:0 18px 40px rgba(30,40,26,.25)}}
h2{{font-family:'Playfair Display',serif;font-style:italic;font-weight:500;font-size:58px;color:#566A4E;line-height:1;
  display:flex;align-items:center;gap:22px;margin-bottom:14px}}
h2:after{{content:"";flex:1;height:1.5px;background:#A8B59D}}
h2.second{{margin-top:36px}}
ul{{list-style:none}}
li{{display:flex;align-items:baseline;gap:14px;padding:10px 0}}
.name{{font-weight:600;font-size:40px;line-height:1.05;color:#3F5139}}
.note{{display:block;font-weight:500;font-style:italic;font-size:28px;color:#7A8C70;margin-top:2px}}
.dots{{flex:1;border-bottom:3px dotted #A8B59D;transform:translateY(-10px);min-width:30px}}
.price{{font-family:'Playfair Display',serif;font-style:italic;font-weight:500;font-size:44px;color:#566A4E;
  font-variant-numeric:lining-nums;white-space:nowrap}}
.address{{margin-top:40px;width:100%;display:flex;justify-content:center;align-items:center;gap:12px;
  font-weight:600;font-size:44px}}
</style></head><body><div class="story"><div class="frame"></div>
<img class="logo" src="../../brand/logo_full_cream.png" alt="Chayil">
<div class="kicker">LISTA DE PRECIOS</div>
<div class="card">
  <h2>Para comer</h2><ul>{rows(COMIDAS)}</ul>
  <h2 class="second">Para tomar</h2><ul>{rows(BEBIDAS)}</ul>
</div>
<div class="address">{PIN.replace('26', '30')}<span>Iturraspe 1963</span></div>
</div></body></html>"""

with open(os.path.join(HTML, "00-lista-de-precios.html"), "w") as f:
    f.write(html)
subprocess.run(["node", "-e", f"""
const {{chromium}}=require('playwright');(async()=>{{const b=await chromium.launch();
const p=await b.newPage({{viewport:{{width:1080,height:1920}},deviceScaleFactor:2}});
await p.goto('file://{os.path.join(HTML, "00-lista-de-precios.html")}');await p.evaluate(()=>document.fonts.ready);
await p.waitForTimeout(150);await p.screenshot({{path:'{os.path.join(OUT, "00-lista-de-precios-story.png")}'}});await b.close();}})();
"""], check=True)
print("rendered 00-lista-de-precios-story")
