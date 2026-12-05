"""Product scene for the promo posters: sage wall, warm table, real product cutouts.

compose(items, path) writes a 2160x2700 PNG (the 1080x1350 poster at 2x).
Coordinates in the item specs are poster (CSS) pixels.
Only the wall, the table and the shadows are drawn; every product is a cutout
of an original photo from the Drive (see extract.py).
"""
import os
import numpy as np
from PIL import Image, ImageEnhance, ImageFilter
from scipy import ndimage

HERE = os.path.dirname(os.path.abspath(__file__))
ITEMS = os.path.join(HERE, "items")
S = 2                      # render scale
W, H = 1080 * S, 1350 * S
TABLE_Y = 952              # poster px where the table starts

SAGE_LIGHT = np.array([156, 173, 147], np.float32)
SAGE_DARK = np.array([118, 137, 111], np.float32)
TABLE_BACK = np.array([229, 212, 190], np.float32)
TABLE_FRONT = np.array([192, 167, 142], np.float32)


def _noise(shape, sigma, seed):
    rng = np.random.default_rng(seed)
    n = ndimage.gaussian_filter(rng.standard_normal(shape).astype(np.float32), sigma)
    return (n - n.min()) / (n.max() - n.min() + 1e-6)


def background(seed=7, table_y=TABLE_Y):
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    ty = table_y * S
    # wall: soft light from the upper right of the text area, darker corners
    d = np.sqrt(((xx - .66 * W) / (1.05 * W)) ** 2 + ((yy - .30 * H) / (.95 * H)) ** 2)
    t = np.clip(d, 0, 1)[..., None] ** 1.4
    wall = SAGE_LIGHT * (1 - t) + SAGE_DARK * t
    # window light falling across the wall: two soft slanted beams, upper right
    beams = np.zeros((H // 4, W // 4), np.float32)
    by, bx = np.mgrid[0:H // 4, 0:W // 4].astype(np.float32)
    for x0, wd in ((.50, .13), (.70, .09)):
        u = (bx / (W // 4)) - x0 - (by / (H // 4)) * .55
        beams += ((u > 0) & (u < wd)).astype(np.float32)
    beams *= np.clip(1 - by / (H // 4 * .62), 0, 1)
    beams = ndimage.gaussian_filter(beams, 22)
    beams = np.array(Image.fromarray((beams * 255).clip(0, 255).astype(np.uint8)).resize((W, H), Image.BICUBIC)) / 255.0
    wall = wall + beams[..., None] * np.array([11, 10, 7], np.float32)
    # ambient occlusion where the wall meets the table
    ao = np.clip(1 - (ty - yy) / (70 * S), 0, 1)[..., None] ** 2
    wall = wall * (1 - .10 * ao)
    # table: lighter at the back edge, warmer and darker toward the camera
    u = np.clip((yy - ty) / (H - ty), 0, 1)[..., None]
    table = TABLE_BACK * (1 - u ** .8) + TABLE_FRONT * u ** .8
    # broad soft sheen across the table, like window light
    sheen = np.exp(-(((xx - .58 * W) / (.55 * W)) ** 2 + ((yy - (ty + .30 * (H - ty))) / (.22 * (H - ty))) ** 2))
    table = table + 16 * sheen[..., None]
    # darker toward the lower corners
    vig = (np.clip(np.abs(xx / W - .5) * 2, 0, 1) ** 2)[..., None] * u
    table = table - 22 * vig
    # marble veins (stretched in perspective) and soft clouds
    small = (H // 8, W // 8)
    f1 = _noise(small, (3, 14), seed)
    f2 = _noise(small, (6, 22), seed + 1)
    v = np.abs(np.sin(f1 * 26 + f2 * 9))
    veins = ((1 - v) ** 12 * 255).astype(np.uint8)
    veins = np.array(Image.fromarray(veins).resize((W, H), Image.BICUBIC).filter(ImageFilter.GaussianBlur(2))) / 255.0
    clouds = np.array(Image.fromarray((_noise(small, (5, 16), seed + 3) * 255).astype(np.uint8)).resize((W, H), Image.BICUBIC)) / 255.0
    table = table - 16 * veins[..., None] * np.array([1, 1.06, 1.18]) - 8 * (clouds[..., None] - .5)
    img = np.where((yy < ty)[..., None], wall, table)
    # crisp but soft edge of the table top
    edge = np.exp(-((yy - ty) / (2.2 * S)) ** 2)[..., None]
    img = img + 14 * edge * (yy >= ty - 2 * S)[..., None]
    # paper grain
    rng = np.random.default_rng(seed + 2)
    img = img + rng.normal(0, 2.2, (H, W, 1)).astype(np.float32)
    return np.clip(img, 0, 255)


def grade(im, bright=1.04, contrast=1.08, sat=1.12, warm=1.04):
    a = im.split()[-1]
    rgb = im.convert("RGB")
    rgb = ImageEnhance.Brightness(rgb).enhance(bright)
    rgb = ImageEnhance.Contrast(rgb).enhance(contrast)
    rgb = ImageEnhance.Color(rgb).enhance(sat)
    if warm != 1:
        r, g, b = rgb.split()
        r = r.point(lambda v: min(255, int(v * warm)))
        b = b.point(lambda v: int(v / warm))
        rgb = Image.merge("RGB", (r, g, b))
    rgb.putalpha(a)
    return rgb


def _blur(a, r):
    return ndimage.gaussian_filter(a, r) if r > 0 else a


def _paste_layer(canvas_shape, arr, x, y):
    """Place arr (h,w[,c]) at x,y on an empty canvas-sized layer, clipping."""
    Hc, Wc = canvas_shape
    layer = np.zeros((Hc, Wc) + arr.shape[2:], np.float32)
    h, w = arr.shape[:2]
    x0, y0 = max(x, 0), max(y, 0)
    x1, y1 = min(x + w, Wc), min(y + h, Hc)
    if x1 > x0 and y1 > y0:
        layer[y0:y1, x0:x1] = arr[y0 - y:y1 - y, x0 - x:x1 - x]
    return layer


def compose(items, path, seed=7, table_y=TABLE_Y):
    img = background(seed, table_y)
    for spec in sorted(items, key=lambda s: s.get("z", 0)):
        im = Image.open(os.path.join(ITEMS, spec["item"] + ".png")).convert("RGBA")
        if spec.get("flip"):
            im = im.transpose(Image.FLIP_LEFT_RIGHT)
        im = grade(im, **spec.get("grade", {}))
        if "h" in spec:
            s = spec["h"] * S / im.height
        else:
            s = spec["w"] * S / im.width
        im = im.resize((max(1, round(im.width * s)), max(1, round(im.height * s))), Image.LANCZOS)
        if spec.get("rot"):
            im = im.rotate(spec["rot"], resample=Image.BICUBIC, expand=True)
        arr = np.array(im).astype(np.float32)
        h, w = arr.shape[:2]
        alpha = arr[..., 3] / 255
        x = round(spec["cx"] * S - w / 2)
        y = round(spec["base"] * S - h) if "base" in spec else round(spec["top"] * S)

        # ---- shadows
        kind = spec.get("shadow", "stand")
        dark = np.zeros((H, W), np.float32)
        rows = np.where(alpha.max(1) > .5)[0]
        bottom = rows[-1] if len(rows) else h - 1
        foot = alpha[max(0, bottom - int(.03 * h)):bottom + 1].max(0) > .5
        cols = np.where(foot)[0]
        fx0, fx1 = (cols[0], cols[-1]) if len(cols) else (0, w)
        fw = fx1 - fx0
        fcx = x + (fx0 + fx1) / 2
        fy = y + bottom
        yy, xx = np.ogrid[0:H, 0:W]
        if kind == "stand":
            # tight contact shadow and a wide soft one falling back-right
            e1 = (((xx - fcx) / (fw * .55)) ** 2 + ((yy - fy) / (fw * .055 + 2)) ** 2) <= 1
            dark = np.maximum(dark, _blur(e1.astype(np.float32), fw * .03) * .75)
            e2 = (((xx - fcx - fw * .18) / (fw * .85)) ** 2 + ((yy - fy + fw * .02) / (fw * .16)) ** 2) <= 1
            dark = np.maximum(dark, _blur(e2.astype(np.float32), fw * .14) * .38)
        else:
            # flat things (plates, pizzas): their own silhouette, pushed down and blurred
            m = _paste_layer((H, W), alpha, x, y)
            near = ndimage.shift(m, (h * .025, w * .01), order=1)
            dark = np.maximum(dark, _blur(near, max(3, h * .02)) * .55)
            far = ndimage.shift(m, (h * .06, w * .04), order=1)
            dark = np.maximum(dark, _blur(far, h * .07) * .30)
        dark *= spec.get("shadow_k", 1.0)
        tint = np.array([62, 52, 40], np.float32)
        img = img * (1 - dark[..., None]) + tint * dark[..., None]

        # ---- the product
        layer = _paste_layer((H, W), arr, x, y)
        a = layer[..., 3:4] / 255
        img = img * (1 - a) + layer[..., :3] * a
    Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)).save(path, optimize=False)
    return path
