# 3 frases para ganar tiempo — versión "de lujo"

Fuente: IMG_5359.MOV (intro) + IMG_5389.MOV (clip largo, HLG HDR → SDR), carpeta "Videos sin editar".
Salida: `../3-frases-ganar-tiempo-lujo.mp4` (1080x1920, 73.8 s, -14 LUFS).

Jerarquía: lo importante llama la atención (gancho, las 3 frases, ejemplos, repaso, CTA) en modo
"editorial" (el video se achica a un marco con filete dorado sobre fondo desenfocado y la frase va grande arriba,
Cormorant Garamond itálica + dorado champán); el resto va a pantalla completa con subtítulos sutiles (Manrope).
Todo el texto queda dentro de la zona segura de Reels (`hyperframes check --safe-zone reels`).

Regenerar (desde el scratchpad de la sesión): `cat build_lux_head.py build_lux_tail.py > build_lux2.py && python3 build_lux2.py`,
`hyperframes render -q delivery`, `python3 mix.py`, y mux de video + `lux_mix.wav`.
`base.mp4`/`bg.mp4`/`voice.wav` no se suben (pesados); se regeneran con el script.
