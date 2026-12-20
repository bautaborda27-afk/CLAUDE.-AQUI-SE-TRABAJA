import sys, numpy as np, subprocess
from faster_whisper import WhisperModel
m = WhisperModel("medium", device="cpu", compute_type="int8")
for spec in sys.argv[1:]:
    p,ss,to,lang = spec.split(',')
    a = np.frombuffer(subprocess.run(["ffmpeg","-v","error","-ss",ss,"-to",to,"-i",p,"-f","f32le","-ac","1","-ar","16000","-"],capture_output=True).stdout, dtype=np.float32)
    segs,_ = m.transcribe(a, language=(None if lang=='auto' else lang), word_timestamps=True, beam_size=5)
    print(spec, ' '.join(f"{w.word.strip()}[{w.start+float(ss):.2f}-{w.end+float(ss):.2f}]" for s in segs for w in s.words))
