import sys, json, numpy as np, subprocess
from faster_whisper import WhisperModel
m = WhisperModel("medium", device="cpu", compute_type="int8")
for p in sys.argv[1:]:
    a = np.frombuffer(subprocess.run(["ffmpeg","-v","error","-i",p,"-f","f32le","-ac","1","-ar","16000","-"],capture_output=True).stdout, dtype=np.float32)
    segs, _ = m.transcribe(a, language="es", word_timestamps=True, vad_filter=False, beam_size=5)
    segs=list(segs)
    ws = [dict(w=w.word.strip(), s=round(w.start,2), e=round(w.end,2)) for s in segs for w in s.words]
    json.dump(ws, open(p.replace(".wav",".words.json"),"w"), ensure_ascii=False)
    for s in segs: print(f"[{s.start:6.2f}-{s.end:6.2f}] {s.text}")
