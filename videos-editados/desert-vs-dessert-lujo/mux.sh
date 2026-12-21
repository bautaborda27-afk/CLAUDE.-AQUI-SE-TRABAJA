#!/bin/bash
# Une el render de HyperFrames con la mezcla de audio.
# -ss 0.030 en el audio compensa los ~30 ms de latencia del filtro de ruido (afftdn) de voice.wav;
# verificado por correlación cruzada contra el corte original: desfase final 0 ms.
S=/tmp/claude-0/s/412698039769/scratchpad
ffmpeg -v error -y -i "$S/render3.mp4" -ss 0.030 -i "$S/lux_mix.wav" -map 0:v -map 1:a \
  -c:v libx264 -crf 20 -preset slow -pix_fmt yuv420p -profile:v high -af apad -c:a aac -b:a 192k \
  -movflags +faststart -shortest "$(dirname "$0")/../desert-vs-dessert-lujo.mp4"
