import sys, json, numpy as np
from faster_whisper import WhisperModel
m = WhisperModel("medium", device="cpu", compute_type="int8")
for p in sys.argv[1:]:
    a = np.fromfile(p, dtype=np.float32)
    segs, _ = m.transcribe(a, language="es", word_timestamps=True, vad_filter=False, beam_size=5)
    ws = [dict(w=w.word.strip(), s=round(w.start,2), e=round(w.end,2)) for s in segs for w in s.words]
    json.dump(ws, open(p.replace(".f32",".words.json"),"w"), ensure_ascii=False)
    print(p.split('/')[-1], " ".join(f"{x['w']}[{x['s']}-{x['e']}]" for x in ws))
