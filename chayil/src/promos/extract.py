"""Cut each product out of the rembg cutouts of the original Drive photos.

Usage: python3 extract.py <cutouts_dir> [item ...]
<cutouts_dir> holds hi_XXXX.png: full-resolution rembg (isnet-general-use) cutouts
of DSC_XXXX.jpg, alpha cleaned with a = clip((a - .3) / .6, 0, 1).
Writes tight RGBA crops into items/. Nothing is drawn or generated: every pixel
comes from the photo; this only removes neighbours and keeps the main object.
"""
import os, sys
import numpy as np
from PIL import Image
from scipy import ndimage

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "items")
MAX = 1800  # longest side kept in the repo
MAX_ITEM = {"coca": 2400}  # the hero bottle is shown larger

# name: (photo, keep box x0,y0,x1,y1 as fractions, [erase boxes], keep_largest)
ITEMS = {
    "coca":        ("0085", (.30, 0, .64, .935), [(0, .84, .375, 1)], True),  # base hidden by food
    "corona":      ("0063", (.08, 0, .27, .87), [], True),
    "lata":        ("0097", (.33, .02, .51, .492), [], True),
    "lata2":       ("0099", (.40, .13, .55, .515), [], True),
    "pizza-esp":   ("0086", (.08, .28, .88, .98), [], True),
    "pizza-esp2":  ("0099", (.04, .45, .76, .95), [(.40, 0, .56, .52)], True),
    "pizza-muzza": ("0081", (.24, .30, .84, .78), [(.55, 0, .72, .36)], True),
    "tostado":     ("0075", (.04, .30, .72, .87), [(.66, 0, 1, .60)], True),
    "tostado2":    ("0077", (.02, .30, .95, 1), [(.52, 0, 1, .40)], True),
    "rolls-jar":   ("0063", (.25, .22, .68, .89), [], False),
    "rolls":       ("0064", (.32, .36, .82, .94), [], True),
    "rolls2":      ("0072", (.14, .16, .70, .78), [], True),
}
# semi-transparent ghosts of things behind the food: drop pixels under an alpha threshold
SOFT_ERASE = {"tostado": [(.38, .25, .53, .42, 240)]}
# right of x_cut keep only the plate ellipse (cx, cy, a, b): removes the glasses behind it
PLATE = {"rolls-jar": (.62, .465, .772, .203, .103)}


def extract(src_dir, name):
    photo, box, erase, largest = ITEMS[name]
    im = Image.open(os.path.join(src_dir, f"hi_{photo}.png")).convert("RGBA")
    a = np.array(im).astype(np.float32)
    H, W = a.shape[:2]
    alpha = a[..., 3]
    keep = np.zeros_like(alpha, bool)
    x0, y0, x1, y1 = box
    keep[int(y0 * H):int(y1 * H), int(x0 * W):int(x1 * W)] = True
    for ex0, ey0, ex1, ey1 in erase:
        keep[int(ey0 * H):int(ey1 * H), int(ex0 * W):int(ex1 * W)] = False
    for ex0, ey0, ex1, ey1, thr in SOFT_ERASE.get(name, []):
        sl = np.s_[int(ey0 * H):int(ey1 * H), int(ex0 * W):int(ex1 * W)]
        keep[sl] &= alpha[sl] >= thr
    if name in PLATE:
        xc, pcx, pcy, pa, pb = PLATE[name]
        yy, xx = np.mgrid[0:H, 0:W]
        inside = ((xx / W - pcx) / pa) ** 2 + ((yy / H - pcy) / pb) ** 2 <= 1
        keep &= (xx / W <= xc) | inside
    alpha = np.where(keep, alpha, 0)
    if largest:
        lab, n = ndimage.label(alpha > 40)
        if n > 1:
            sizes = ndimage.sum(np.ones_like(alpha), lab, range(1, n + 1))
            main = lab == (int(np.argmax(sizes)) + 1)
            # keep soft edge pixels that touch the main object
            main = ndimage.binary_dilation(main, iterations=4)
            alpha = np.where(main, alpha, 0)
    # defringe: edge pixels still carry the tray/wall colour behind them, so give
    # them the colour of the nearest solid pixel of the product, then choke 1 px
    solid = alpha > 235
    if solid.any():
        iy, ix = ndimage.distance_transform_edt(~solid, return_distances=False, return_indices=True)
        edge = ~solid & (alpha > 0)
        a[..., :3][edge] = a[..., :3][iy[edge], ix[edge]]
    alpha = (alpha + ndimage.minimum_filter(alpha, 3)) / 2
    a[..., 3] = alpha
    out = Image.fromarray(a.astype(np.uint8), "RGBA")
    out = out.crop(out.getbbox())
    bleed_top = y0 == 0 and (np.array(out)[0, :, 3] > 128).sum() > 20
    mx = MAX_ITEM.get(name, MAX)
    if max(out.size) > mx:
        s = mx / max(out.size)
        out = out.resize((round(out.width * s), round(out.height * s)), Image.LANCZOS)
    os.makedirs(OUT, exist_ok=True)
    out.save(os.path.join(OUT, f"{name}.png"), optimize=True)
    print(f"{name:12s} {out.size}  {'cut at top of photo' if bleed_top else ''}")


if __name__ == "__main__":
    src = sys.argv[1]
    for n in sys.argv[2:] or ITEMS:
        extract(src, n)
