import json, subprocess
S = "/tmp/claude-0/s/232476780556/scratchpad"
d = json.load(open(f"{S}/lux3/sfx.json"))
GAIN = {"whoosh": 3.5, "shimmer": 13.0, "tick": 3.0}
ins, fl, labels = ["-i", f"{S}/lux3/assets/voice.wav"], [], []
for k, (name, t) in enumerate(sorted(d["sfx"], key=lambda x: x[1])):
    t = max(0.0, t)
    ins += ["-i", f"{S}/sfx/{name}.wav"]
    fl.append(f"[{k+1}]volume={GAIN[name]}dB,adelay={int(t*1000)}|{int(t*1000)}[s{k}]")
    labels.append(f"[s{k}]")
fl.append(f"{''.join(labels)}amix=inputs={len(labels)}:normalize=0[sfx]")
fl.append("[0][sfx]amix=inputs=2:normalize=0,alimiter=limit=0.89,"
          f"loudnorm=I=-14:TP=-1.5:LRA=9,aresample=48000,atrim=0:{d['dur']},afade=t=out:st={d['dur']-0.6}:d=0.6[out]")
subprocess.run(["ffmpeg", "-v", "error", "-y", *ins, "-filter_complex", ";".join(fl), "-map", "[out]",
                "-ar", "48000", "-ac", "2", f"{S}/lux3_mix.wav"], check=True)
print(len(labels), "sfx")
