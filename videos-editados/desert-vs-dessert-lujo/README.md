# Desert vs Dessert — versión "de lujo"

Fuente (Drive › "Videos sin editar", subidos juntos el 20/12):
- `IMG_5507.MOV` — gancho "¿Sabías que no se pronuncian igual?" (2,2 s, 4:3 → recortado a 9:16)
- `IMG_5538.MOV` — intro "Hoy te voy a enseñar…" (4K HLG HDR → SDR)
- `IMG_5570.MOV` — explicación completa (4K HLG HDR → SDR)

Salida: `../desert-vs-dessert-lujo.mp4` (1080x1920, ~71 s, -14 LUFS).

El video se ve SIEMPRE a pantalla completa (la primera versión lo achicaba a un marco en los
momentos clave y se pidió que no). Lo importante va grande en la mitad inferior, sobre la remera
negra, con un velo oscuro suave (Cormorant Garamond + dorado champán); el resto lleva subtítulos
sutiles (Manrope).

Momentos llamativos:
1. Portada/gancho: *Desert vs Dessert* (la S extra en dorado); al decir "significados" aparecen desierto / postre.
2. "Se escriben casi igual": De**s**ert (1 S) / De**ss**ert (2 S), sincronizado con "sola" y "doble".
3. DEZ·ert y di·ZERT con IPA: la sílaba tónica se pone dorada cuando dice "primera/segunda sílaba"
   y late cada vez que pronuncia la palabra.
4. Repaso final + CTA "Guardá este video".

Cortes: silencios > 0,4 s eliminados; se mantienen las 7 repeticiones de "dessert".
Los cortes caen en la grilla de cuadros (30 fps) y cada pieza tiene audio de la misma duración
exacta, así no se acumula desfase al concatenar (la v1 terminaba con el audio ~0,18 s corrido).
Las palabras principales (Desert / Dessert) van centradas; la traducción cuelga a la derecha.

Regenerar (scripts esperan `work/`, `lux/` y `sfx/` en el scratchpad de la sesión):
tono HDR→SDR de los clips a `work/n55xx.mov`, `python3 build.py`, `hyperframes render -q delivery`
dentro de `lux/`, `python3 mix.py` y `bash mux.sh`.
Fuentes, GSAP y SFX: los mismos de `3-frases-lujo` (rama claude/dreamy-cerf-bl3x1o).
