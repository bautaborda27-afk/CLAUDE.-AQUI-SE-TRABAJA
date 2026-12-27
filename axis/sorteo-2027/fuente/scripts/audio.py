"""Voz cortada por muestra exacta + cama musical sintetizada (sin derechos) + SFX suaves."""
import json,subprocess,wave,numpy as np
SR=48000; ed=json.load(open("work/edl.json")); FPS=30
def rd(p):
    w=wave.open(p); x=np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float64)/32768
    return x.reshape(-1,w.getnchannels()).mean(1)
def wr(p,x):
    x=np.clip(x,-1,1); w=wave.open(p,"w"); w.setnchannels(x.shape[1]); w.setsampwidth(2); w.setframerate(SR); w.writeframes((x*32767).astype(np.int16).tobytes()); w.close()
TOT=ed["total"]*SR//FPS; v=np.zeros(TOT)
E=ed["edl"]; TAILS=[0,.06,0,0,0,0]
for i,e in enumerate(E):
    x=rd(f"work/{e['c']}.wav"); a=e["a"]*SR//FPS; b=e["b"]*SR//FPS; t=e["t"]*SR//FPS
    s=x[a:b].copy()
    cont=lambda p,q:p["c"]==q["c"] and p["b"]==q["a"]
    fi=0 if i and cont(E[i-1],e) else int(.012*SR); fo=0 if i+1<len(E) and cont(e,E[i+1]) else int(.030*SR)
    if fi: s[:fi]*=np.linspace(0,1,fi)
    if fo: s[-fo:]*=np.linspace(1,0,fo)
    v[t:t+len(s)]+=s
wr("work/voz_cruda.wav",np.stack([v,v],1))
subprocess.run(["ffmpeg","-v","error","-y","-i","work/voz_cruda.wav","-af","highpass=f=85,afftdn=nr=10:nf=-52,equalizer=f=260:t=q:w=1.1:g=-2.5,equalizer=f=3400:t=q:w=1.2:g=2.2,equalizer=f=9500:t=h:w=3000:g=1.5,acompressor=threshold=-24dB:ratio=3:attack=8:release=160:makeup=2,deesser=i=0.25,loudnorm=I=-15:TP=-2:LRA=8,aresample=48000","-ac","2","work/voz.wav"],check=True)
# --- cama: pad cálido + notas de piano suaves, 72 bpm aprox. alineada a los cortes
rng=np.random.default_rng(5); T=np.arange(TOT)/SR
f=lambda m:440*2**((m-69)/12)
S=[0]+[e["t"]/FPS for e in E[1:]]+[ed["speech"]/FPS,TOT/SR]
CH=[(50,[57,62,66,69,73]),(47,[54,59,62,66,69]),(43,[55,59,62,66,69]),(45,[52,57,61,64,71]),(47,[54,59,62,66,73]),(45,[52,57,62,64,69]),(50,[57,62,66,69,76])]
L=np.zeros(TOT);R=np.zeros(TOT)
for k,(bass,ns) in enumerate(CH):
    a,b=S[k],S[k+1]; e=np.clip((T-a+.5)/.9,0,1)*np.clip((b+.55-T)/.9,0,1); e=np.sin(e*np.pi/2)**2
    for j,n in enumerate([bass]+ns):
        g=.9 if j==0 else .42
        for det,pan in((-.11,.25),(.12,.75),(0,.5)):
            ph=2*np.pi*f(n+det)*T+rng.uniform(0,6.28); w=np.sin(ph)+.28*np.sin(2*ph)*(.6+.4*np.sin(2*np.pi*.13*T+j))+.08*np.sin(3*ph)
            L+=g*e*w*(1-pan); R+=g*e*w*pan
pad=np.stack([L,R],1); pad/=np.abs(pad).max()
beat=60/72; pk=np.zeros((TOT,2)); seq=[0,2,4,3,1,3,4,2]
t0=0.0;n=0
while t0<TOT/SR-.2:
    k=max(i for i in range(len(CH)) if S[i]<=t0+.02); m=CH[k][1][seq[n%8]]+12; d=int(min(2.6*SR,TOT-int(t0*SR))); u=np.arange(d)/SR
    w=sum(a*np.sin(2*np.pi*f(m)*h*(1+.0004*h*h)*u)*np.exp(-u*(1.7+.9*h)) for h,a in((1,1),(2,.38),(3,.16),(4,.06)))*np.clip(u/.006,0,1)
    pan=.35+.3*((n*5)%7)/6; i0=int(t0*SR); vel=.55+.25*(n%4==0)
    pk[i0:i0+d,0]+=vel*w*(1-pan); pk[i0:i0+d,1]+=vel*w*pan
    t0+=beat/ (1 if t0<S[2] else 1); n+=1
pk/=np.abs(pk).max()
mus=.55*pad+.62*pk
ir=rng.normal(0,1,(int(2.4*SR),2))*np.exp(-np.arange(int(2.4*SR))/SR*2.6)[:,None]
N=2**int(np.ceil(np.log2(TOT+len(ir)))); wet=np.stack([np.fft.irfft(np.fft.rfft(mus[:,c],N)*np.fft.rfft(ir[:,c],N),N)[:TOT] for c in(0,1)],1); wet/=np.abs(wet).max()
F=np.fft.rfftfreq(N,1/SR); lp=1/(1+(F/3200)**4)
mus=.7*mus+.55*wet; mus=np.stack([np.fft.irfft(np.fft.rfft(mus[:,c],N)*lp,N)[:TOT] for c in(0,1)],1); mus/=np.abs(mus).max()
mus*=np.clip(T/.25,0,1)[:,None]*np.clip((TOT/SR-T)/1.1,0,1)[:,None]
# ducking: baja con la voz, respira en el cierre
vz=rd("work/voz.wav")[:TOT]; vz=np.pad(vz,(0,TOT-len(vz))); h=int(.05*SR); en=np.sqrt(np.convolve(vz**2,np.ones(h)/h,"same")); act=(en>.018).astype(float); w=int(.45*SR); act=np.convolve(act,np.hanning(w)/np.hanning(w).sum(),"same")
duck=10**((-3.0-7.0*np.clip(act*1.6,0,1))/20)
wr("work/musica.wav",mus*duck[:,None]*.36)
