#!/bin/bash
# Final pass: loudness to -14 LUFS, bitrate cap, faststart -> output/<name>.mp4
set -euo pipefail
cd "$(dirname "$0")"
reel=${1:-reel-01}; name=${2:-Axis_Reel01_95porciento}
src=$(ls -t "$reel"/renders/*.mp4 | head -1)
mkdir -p output work
ffmpeg -v error -y -i "$src" -vf "format=yuv420p" -c:v libx264 -preset slow -b:v 9M -maxrate 11M -bufsize 18M -r 30 \
  -af "loudnorm=I=-14:TP=-1.5:LRA=9" -ar 48000 -c:a aac -b:a 192k -movflags +faststart "output/$name.mp4"
ffmpeg -v error -y -i "output/$name.mp4" -vf "fps=1/2,scale=216:-1,tile=9x2" -frames:v 1 "work/${name}_sheet.png"
ffprobe -v error -show_entries format=duration:stream=codec_name,width,height,r_frame_rate -of compact "output/$name.mp4"
