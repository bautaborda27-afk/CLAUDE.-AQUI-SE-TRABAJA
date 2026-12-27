"""Base del reel: corte, reencuadre, etalonado, separación de fondo y brillo dorado."""
import sys,json,subprocess,numpy as np,cv2
cv2.setNumThreads(1)
FPS=30; W,H=1080,1920
# pieza: clip, f0, f1 (cuadros locales), zoom ini->fin, centro x, y del mentón deseado
EDL=[dict(c="A",a=10,b=110,z=(1.13,1.17),cx=560,chin=885),
     dict(c="A",a=127,b=224,z=(1.27,1.32),cx=575,chin=850),
     dict(c="B",a=16,b=188,z=(1.42,1.50),cx=572,chin=775),
     dict(c="C",a=5,b=94,z=(1.15,1.20),cx=570,chin=890),
     dict(c="C",a=94,b=248,z=(1.38,1.46),cx=578,chin=775),
     dict(c="D",a=6,b=58,z=(1.15,1.20),cx=570,chin=900)]
END=90
t=0
for e in EDL: e["t"]=t; t+=e["b"]-e["a"]
SPEECH=t; TOTAL=t+END
json.dump(dict(edl=[dict(e) for e in EDL],speech=SPEECH,total=TOTAL,fps=FPS),open("work/edl.json","w"))
CHIN=1012
def ease(x): return 1-np.exp(-4*x)
def params(i,k):
    e=EDL[i]; n=e["b"]-e["a"]+(END if i==len(EDL)-1 else 0)
    u=k/n; z=e["z"][0]+(e["z"][1]-e["z"][0])*u+.018*(ease(k/14)-1)   # asienta el corte y deriva lento
    y0=CHIN-e["chin"]/z; y0=min(max(y0,0),H-H/z)
    x0=min(max(e["cx"]-W/2/z,0),W-W/z)
    return z,x0,y0
rng=np.random.default_rng(27)
N=54
P=dict(x=rng.uniform(0,W,N),y=rng.uniform(0,H,N),vy=rng.uniform(10,34,N),vx=rng.uniform(-9,9,N),r=np.where(rng.random(N)<.22,rng.uniform(9,20,N),rng.uniform(1.6,4.2,N)),
       ph=rng.uniform(0,6.28,N),w=rng.uniform(.8,2.2,N),front=rng.random(N)<.18)
GOLD=np.array([1.0,.80,.48],np.float32)
def sprite(r):
    s=int(np.ceil(r*3)); y,x=np.mgrid[-s:s+1,-s:s+1]; d=np.hypot(x,y)
    if r>7: a=np.clip((r-d)/2.2+.5,0,1)*(.55+.45*np.clip(d/r,0,1)**3)*.30   # bokeh con borde
    else: a=np.exp(-(d/r)**2)*1.0
    return a.astype(np.float32),s
SP=[sprite(r) for r in P["r"]]
def dust(T,amt):
    b=np.zeros((H,W),np.float32); f=np.zeros((H,W),np.float32)
    if amt<=.003: return b,f
    for j in range(N):
        x=(P["x"][j]+P["vx"][j]*T+12*np.sin(T*.7+P["ph"][j]))%W; y=(P["y"][j]-P["vy"][j]*T)%H
        a=amt*(.35+.65*(.5+.5*np.sin(P["w"][j]*T*2+P["ph"][j]))**2)
        sp,s=SP[j]; xi,yi=int(x),int(y); x0,x1,y0,y1=max(xi-s,0),min(xi+s+1,W),max(yi-s,0),min(yi+s+1,H)
        if x1<=x0 or y1<=y0: continue
        (f if P["front"][j] else b)[y0:y1,x0:x1]+=a*sp[y0-yi+s:y1-yi+s,x0-xi+s:x1-xi+s]
    return b,f
def env(T,pts): return float(np.interp(T,[p[0] for p in pts],[p[1] for p in pts]))
S1=EDL[1]["t"]/FPS;S2=EDL[2]["t"]/FPS;S3=EDL[3]["t"]/FPS;S4=EDL[4]["t"]/FPS;S5=EDL[5]["t"]/FPS;SE=SPEECH/FPS;TT=TOTAL/FPS
DUST=[(0,.75),(2.45,.75),(2.85,1.25),(S1,.9),(S1+.6,.28),(S2,.28),(S2+.2,.55),(S3-.4,.45),(S3+.3,.12),(S5,.12),(S5+.6,.5),(SE,.8),(SE+.5,1.15),(TT,1.1)]
yy,xx=np.mgrid[0:H,0:W].astype(np.float32)
def leak(T):
    out=None
    for c,side,amp in((S1,0,.42),(S3,1,.34),(SE+.12,0,.40)):
        u=(T-c)/.30
        if abs(u)<2.2:
            a=amp*np.exp(-u*u*1.6); cx=(-.1+.38*(u+1)) if side==0 else (1.1-.38*(u+1))
            g=np.exp(-(((xx/W-cx)/.42)**2+((yy/H-.32)/.62)**2)); l=(a*g)[...,None]*np.array([1.,.62,.28],np.float32)
            out=l if out is None else out+l
    return out
rad=np.sqrt(((xx-W/2)/(W*.78))**2+((yy-H*.47)/(H*.66))**2); VIG=(1-.34*np.clip(rad-.45,0,1)**1.5)[...,None]
TOPG=(1-.20*np.clip(1-yy/620,0,1))[...,None]
WALL=np.array([.907,.788,.640],np.float32)
def reader(c,a,n):
    v=subprocess.Popen(["ffmpeg","-v","error","-threads","1","-i",f"work/{c}.mkv","-vf",f"trim=start_frame={a}:end_frame={a+n},setpts=PTS-STARTPTS,format=gbrp10le,lut3d=axis.cube:interp=tetrahedral,format=rgb24","-fps_mode","passthrough","-f","rawvideo","-"],stdout=subprocess.PIPE)
    m=subprocess.Popen(["ffmpeg","-v","error","-threads","1","-i",f"work/{c}_a.mkv","-vf",f"trim=start_frame={a}:end_frame={a+n},setpts=PTS-STARTPTS","-fps_mode","passthrough","-f","rawvideo","-pix_fmt","gray","-"],stdout=subprocess.PIPE)
    while True:
        b=v.stdout.read(1620*2880*3); q=m.stdout.read(720*1280)
        if len(b)<1620*2880*3 or len(q)<720*1280: break
        yield np.frombuffer(b,np.uint8).reshape(2880,1620,3),np.frombuffer(q,np.uint8).reshape(1280,720)
def comp(im,al,i,k,F,gain):
    T=F/FPS; z,x0,y0=params(i,k); s=z*1080/1620; sa=z*1080/720
    v=cv2.warpAffine(im,np.float32([[s,0,-x0*z],[0,s,-y0*z]]),(W,H),flags=cv2.INTER_CUBIC,borderMode=cv2.BORDER_REPLICATE).astype(np.float32)/255
    a=cv2.warpAffine(al,np.float32([[sa,0,-x0*z],[0,sa,-y0*z]]),(W,H),flags=cv2.INTER_LINEAR,borderMode=cv2.BORDER_REPLICATE).astype(np.float32)/255
    v*=gain
    # fondo: leve profundidad de campo + menos luz en la pared
    ib=1-np.clip(a*1.15,0,1); num=cv2.GaussianBlur(v*ib[...,None],(0,0),2.2); den=cv2.GaussianBlur(ib,(0,0),2.2)[...,None]
    bg=num/np.maximum(den,1e-3)
    lum=bg@np.array([.3,.59,.11],np.float32)
    bg=np.power(np.clip(bg,1e-4,1),1.38)*(.97-.09*np.clip(lum-.6,0,1)/.4)[...,None]*TOPG
    db,df=dust(T,env(T,DUST))
    bg=1-(1-np.clip(bg,0,1))*(1-np.clip(db[...,None]*GOLD*.85,0,1))
    # sujeto: nitidez suave
    fg=v+.35*(v-cv2.GaussianBlur(v,(0,0),1.6)); A=a[...,None]
    o=np.clip(bg,0,1)*(1-A)+np.clip(fg,0,1)*A
    o*=VIG
    q=env(T,[(SE-.25,0),(SE+.55,1)])
    if q>0:
        q=q*q*(3-2*q); sm=cv2.resize(o,(W//4,H//4),interpolation=cv2.INTER_AREA); bl=cv2.resize(cv2.GaussianBlur(sm,(0,0),.5+11*q),(W,H),interpolation=cv2.INTER_CUBIC)
        w=min(1,q*3); o=(o*(1-w)+bl*w)*(1-.80*q)
        o=1-(1-np.clip(o,0,1))*(1-np.clip((db*q)[...,None]*GOLD*.8,0,1))
    o=1-(1-np.clip(o,0,1))*(1-np.clip(df[...,None]*GOLD*.75,0,1))
    l=leak(T)
    if l is not None: o=1-(1-o)*(1-np.clip(l,0,1))
    n=np.random.default_rng(F).normal(0,.0065,(H//1,W//1,1)).astype(np.float32)
    return (np.clip(o+n,0,1)*255+.5).astype(np.uint8)
def run(i,only=None):
    e=EDL[i]; n=e["b"]-e["a"]; last=i==len(EDL)-1; ex=END if last else 0
    # balance por cuadro suavizado
    b=subprocess.run(["ffmpeg","-v","error","-i",f"work/{e['c']}.mkv","-vf",f"trim=start_frame={e['a']}:end_frame={e['b']},scale=54:96:flags=area,format=gbrp10le,lut3d=axis.cube,format=rgb48le","-fps_mode","passthrough","-f","rawvideo","-"],capture_output=True).stdout
    w=(np.frombuffer(b,np.uint16).reshape(-1,96,54,3)/65535)[:,8:18,3:16].mean((1,2)); x=np.arange(len(w))
    fit=np.stack([np.polyval(np.polyfit(x,w[:,c],2),x) for c in range(3)],1); G=np.clip(WALL/fit,.85,1.30).astype(np.float32)
    out=None
    if only is None: out=subprocess.Popen(["ffmpeg","-v","error","-y","-f","rawvideo","-pix_fmt","rgb24","-s",f"{W}x{H}","-r","30","-i","-","-vf","scale=out_color_matrix=bt709:out_range=tv,format=yuv420p","-c:v","libx264","-preset","veryfast","-crf","12","-threads","1","-colorspace","bt709","-color_primaries","bt709","-color_trc","bt709",f"work/p{i}.mp4"],stdin=subprocess.PIPE)
    avail=n+(min(ex,34) if last else 0); hold=None
    def gen():
        nonlocal hold
        pre=5 if i==0 else 0   # arranque: evita el parpadeo del primer cuadro (cara de portada con ojos abiertos)
        for k,(im,al) in enumerate(reader(e["c"],e["a"],avail)):
            hold=(im,al)
            if k<pre: continue
            if k==pre:
                for j in range(pre): yield j,im,al
            yield k,im,al
        for k in range(avail,n+ex): yield k,*hold
    for k,im,al in gen():
        F=e["t"]+k
        if only is not None and F not in only: continue
        r=comp(im,al,i,k,F,G[min(k,len(G)-1)])
        if out: out.stdin.write(r.tobytes())
        else: cv2.imwrite(f"col/f{F:04d}.png",r[...,::-1])
    if out: out.stdin.close(); out.wait()
    print("pieza",i,n+ex,flush=True)
if __name__=="__main__":
    if sys.argv[1]=="info": print(SPEECH,TOTAL,[(e["t"]/30) for e in EDL])
    elif sys.argv[1]=="still": run(int(sys.argv[2]),set(map(int,sys.argv[3:])))
    else:
        for i in sys.argv[1:]: run(int(i))
