# Axis — reels

Reels verticales (9:16) de motion graphics con voz IA para Axis (implementación de automatización e IA en empresas).

- `output/Axis_Reel01_95porciento.mp4` — reel final (36 s, 1080×1920).
- `GUION.md` — investigación (10 preocupaciones), tema elegido, formato y guion.
- `build_axis.py` — genera voz, audio y la composición `reel-01/`.

## Regenerar

```sh
pip install kokoro-onnx soundfile      # voz IA local
python3 build_axis.py
(cd reel-01 && hyperframes render)
./finalize.sh
```

Copy, colores y tiempos se editan en `build_axis.py` (`VO`, `HTML`, `CSS`).
