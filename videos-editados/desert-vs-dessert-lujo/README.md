# Desert vs Dessert — versión "de lujo"

Fuente (Drive › "Videos sin editar", subidos juntos el 20/12):
- `IMG_5507.MOV` — gancho "¿Sabías que no se pronuncian igual?" (2,2 s, 4:3 → recortado a 9:16)
- `IMG_5538.MOV` — intro "Hoy te voy a enseñar…" (4K HLG HDR → SDR)
- `IMG_5570.MOV` — explicación completa (4K HLG HDR → SDR)

Salida: `../desert-vs-dessert-lujo.mp4` (1080x1920, ~68 s, -14 LUFS).

Misma línea visual que "3 frases … de lujo": lo importante en modo editorial (video en marco con
filete dorado sobre fondo desenfocado y texto grande arriba, Cormorant Garamond + dorado champán),
el resto a pantalla completa con subtítulos sutiles (Manrope).

Momentos llamativos:
1. Portada/gancho: *Desert vs Dessert* (la S extra en dorado); al decir "significados" aparecen desierto / postre.
2. "Se escriben casi igual": De**s**ert (1 S) / De**ss**ert (2 S), sincronizado con "sola" y "doble".
3. DEZ·ert y di·ZERT con IPA: la sílaba tónica se pone dorada cuando dice "primera/segunda sílaba"
   y late cada vez que pronuncia la palabra.
4. Repaso final + CTA "Guardá este video".

Cortes: silencios > 0,4 s eliminados; de las 7 repeticiones de "dessert" quedan las 4 primeras.

Regenerar (scripts esperan `work/`, `lux/` y `sfx/` en el scratchpad de la sesión):
tono HDR→SDR de los clips a `work/n55xx.mov`, `python3 build.py`, `hyperframes render -q delivery`
dentro de `lux/`, `python3 mix.py`, y mux de video + `lux_mix.wav`.
Fuentes, GSAP y SFX: los mismos de `3-frases-lujo` (rama claude/dreamy-cerf-bl3x1o).
