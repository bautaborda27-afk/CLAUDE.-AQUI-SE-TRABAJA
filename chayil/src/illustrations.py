"""Cream line illustrations in the style of the Chayil cup logo (520x520 viewBox).

Used for menu items that have no photo in the Drive yet.
"""

def _svg(body):
    return ('<svg viewBox="0 0 520 520" width="520" height="520" fill="none" stroke="currentColor" '
            'stroke-width="5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">'
            + body + '</svg>')


def _leaf(x, y, rot, s=1.0):
    return (f'<g transform="translate({x} {y}) rotate({rot}) scale({s})">'
            '<path d="M0 0 C 14 -22, 40 -30, 62 -26 C 52 -6, 30 10, 0 0 Z"/>'
            '<path d="M4 -2 C 22 -10, 38 -16, 54 -22" stroke-width="3"/></g>')


def _wheel(x, y, r):
    spokes = "".join(
        f'<line x1="{x}" y1="{y}" x2="{x + (r - 7) * c:.1f}" y2="{y + (r - 7) * s:.1f}" stroke-width="3"/>'
        for c, s in [(1, 0), (.5, .866), (-.5, .866), (-1, 0), (-.5, -.866), (.5, -.866)])
    return f'<circle cx="{x}" cy="{y}" r="{r}"/><circle cx="{x}" cy="{y}" r="{r - 7}" stroke-width="3"/>{spokes}'


def _cube(x, y, rot, s=34):
    return (f'<rect x="{x - s / 2}" y="{y - s / 2}" width="{s}" height="{s}" rx="7" '
            f'transform="rotate({rot} {x} {y})" stroke-width="4"/>')


def _bubbles(pts):
    return "".join(f'<circle cx="{x}" cy="{y}" r="{r}" stroke-width="3"/>' for x, y, r in pts)


LICUADO = _svg(
    # tall glass
    '<ellipse cx="260" cy="150" rx="74" ry="13"/>'
    '<path d="M186 150 C 190 260, 198 360, 206 424 Q 260 436 314 424 C 322 360, 330 260, 334 150"/>'
    # thick smoothie with a foamy top
    '<path d="M192 196 C 210 186, 226 204, 244 194 S 278 186, 296 196 S 320 192, 329 190" stroke-width="4"/>'
    + _bubbles([(222, 230, 5), (284, 252, 4), (246, 300, 6), (300, 330, 4), (230, 372, 4)]) +
    # straw
    '<path d="M286 184 L 336 66 L 372 60" stroke-width="6"/>'
    # strawberry on the rim
    '<g transform="translate(186 146) rotate(-24)">'
    '<path d="M0 -26 C 24 -28, 30 -4, 20 16 C 12 30, 0 38, 0 38 C 0 38, -12 30, -20 16 C -30 -4, -24 -28, 0 -26 Z"/>'
    '<path d="M-14 -24 L -4 -34 L 0 -24 L 6 -36 L 12 -22" stroke-width="3.5"/>'
    '<circle cx="-6" cy="0" r="1.5" stroke-width="3"/><circle cx="8" cy="6" r="1.5" stroke-width="3"/>'
    '<circle cx="0" cy="18" r="1.5" stroke-width="3"/><circle cx="-12" cy="14" r="1.5" stroke-width="3"/></g>'
)

LIMONADA = _svg(
    # pitcher with spout and handle
    '<path d="M170 132 Q 260 116 340 132" />'
    '<path d="M170 132 L 140 118 Q 150 140 176 150"/>'
    '<path d="M176 150 C 150 230, 146 330, 178 432 L 328 432 C 360 330, 356 230, 336 134"/>'
    '<path d="M342 170 C 420 168, 428 330, 350 364" stroke-width="7"/>'
    # liquid line
    '<path d="M178 186 C 200 178, 220 194, 244 186 S 290 178, 312 188 S 338 184, 342 184" stroke-width="4"/>'
    # lemon wheels and ice inside
    + _wheel(222, 300, 32) + _wheel(292, 372, 27) + _cube(292, 244, 14) + _cube(212, 384, -12, 30) +
    _bubbles([(256, 222, 4), (262, 340, 5), (318, 300, 4)]) +
    # mint leaves out of the top
    _leaf(262, 128, -70, 1.4) + _leaf(272, 132, -122, 1.2) + _leaf(248, 130, -36, 1.1) +
    # mint sprig beside the jug
    '<path d="M400 478 C 404 452, 412 430, 428 410" stroke-width="4"/>' +
    _leaf(404, 456, -40, .8) + _leaf(408, 448, -150, .7) + _leaf(420, 424, -60, .7) + _leaf(422, 420, -130, .6) +
    # half lemon on the other side
    '<path d="M86 470 A 40 40 0 0 1 166 470 Z" stroke-width="4"/>'
    '<path d="M126 470 L 100 446 M 126 470 L 126 436 M 126 470 L 152 446" stroke-width="3"/>'
)

GRANADINA = _svg(
    # tumbler
    '<ellipse cx="260" cy="196" rx="88" ry="14"/>'
    '<path d="M172 196 L 190 420 Q 260 432 330 420 L 348 196"/>'
    '<path d="M194 404 Q 260 414 326 404" stroke-width="3.5"/>'
    # grenadine settling at the bottom, ice on top
    '<path d="M180 252 C 206 244, 226 258, 254 250 S 300 244, 340 252" stroke-width="4"/>'
    '<path d="M186 336 C 214 328, 236 344, 262 336 S 306 330, 334 338" stroke-width="3.5" stroke-dasharray="2 10"/>'
    + _cube(224, 238, -16, 40) + _cube(290, 232, 12, 38) +
    _bubbles([(230, 300, 5), (282, 290, 4), (256, 366, 5), (300, 380, 4), (214, 372, 3)]) +
    # cherry with stem
    '<circle cx="312" cy="176" r="20"/>'
    '<path d="M316 158 C 322 132, 336 112, 360 100" stroke-width="4"/>'
    + _leaf(352, 104, -20, .7) +
    # straw
    '<path d="M228 210 L 196 96 L 166 90" stroke-width="6"/>'
)

COCA_CHICA = _svg(
    # small glass bottle with crown cap
    '<path d="M200 98 L 236 98 L 234 112 L 202 112 Z" stroke-width="4"/>'
    '<path d="M206 104 L 206 110 M 214 104 L 214 110 M 222 104 L 222 110 M 230 104 L 230 110" stroke-width="2.5"/>'
    '<path d="M204 112 C 204 160, 206 176, 190 214 C 176 248, 176 270, 178 300 L 178 436 Q 218 446 258 436 '
    'L 258 300 C 260 270, 260 248, 246 214 C 230 176, 232 160, 232 112"/>'
    # label band with a ribbon swash
    '<path d="M178 318 L 258 318 M 178 384 L 258 384" stroke-width="3.5"/>'
    '<path d="M186 360 C 206 336, 226 372, 250 344" stroke-width="3.5"/>'
    + _bubbles([(206, 236, 3), (226, 262, 4), (212, 290, 3), (236, 412, 3)]) +
    # glass with ice and a lemon wedge
    '<ellipse cx="350" cy="276" rx="62" ry="11"/>'
    '<path d="M288 276 L 302 436 Q 350 446 398 436 L 412 276"/>'
    '<path d="M294 320 C 316 312, 334 326, 352 318 S 392 312, 408 320" stroke-width="4"/>'
    + _cube(330, 312, -14, 32) + _cube(378, 306, 16, 30) +
    _bubbles([(332, 366, 4), (366, 392, 5), (380, 350, 3), (320, 410, 3)]) +
    '<path d="M396 270 A 34 34 0 0 1 430 236 L 410 270 Z" stroke-width="4"/>'
)

ILLUSTRATIONS = {"licuado": LICUADO, "limonada": LIMONADA, "granadina": GRANADINA, "coca-chica": COCA_CHICA}
