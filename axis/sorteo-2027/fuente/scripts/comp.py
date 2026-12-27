import json,html
ed=json.load(open("work/edl.json")); FPS=30; E=ed["edl"]; TT=ed["total"]/FPS; SE=ed["speech"]/FPS
S=[e["t"]/FPS for e in E]
OFF={"A":1.0,"B":25.0,"C":.5,"D":14.0}; SRC={"A":1,"B":8,"C":2,"D":2}
FIX={"Poné":"Poné","crejas":"crezcas","videos":"videos"}
W=[]
for i,e in enumerate(E):
    for w in json.load(open(f"wav/c{SRC[e['c']]}.json")):
        a=w["s"]-OFF[e["c"]]; f=a*FPS
        if e["a"]-4<=f<e["b"]-3: W.append(dict(w=FIX.get(w["w"].strip(),w["w"].strip()),s=max(S[i],a-e["a"]/FPS+S[i]),e=w["e"]-OFF[e["c"]]-e["a"]/FPS+S[i],p=i))
W=[w for w in W if not (w["p"]==0 and w["w"]=="En") and not (w["p"]==1 and w["w"]=="5")]
json.dump(W,open("work/words.json","w"),ensure_ascii=False,indent=0)
def T(word,p,n=0): return [w for w in W if w["p"]==p and w["w"].lower().strip(".,")==word][n]["s"]
js=[];cap=[];sfx=[]
esc=lambda s:html.escape(s,quote=False)
GOLDW={"navidad","regalo","automáticamente","link","registrarte","regalar"}
def caps(p,t0,t1,gold=GOLDW,maxc=22):
    ws=[w for w in W if w["p"]==p and t0<=w["s"]<t1]; G=[];g=[]
    for w in ws:
        if g and (len(g)>=4 or len(" ".join(x["w"] for x in g))+len(w["w"])>maxc or g[-1]["w"][-1] in ".,"): G.append(g);g=[]
        g.append(w)
    if g: G.append(g)
    for k,g in enumerate(G):
        s=g[0]["s"]-.05; e=G[k+1][0]["s"]-.05 if k+1<len(G) else min(g[-1]["e"]+.12,t1)
        e=min(e,g[-1]["e"]+.45)
        n=len(cap); t=" ".join(f"<b>{esc(w['w'].strip('.,'))}</b>" if w["w"].lower().strip(".,") in gold else esc(w["w"].rstrip(".,")) for w in g)
        cap.append(f'<div class="clip cap" id="cp{n}" data-start="{s:.3f}" data-duration="{e-s-.01:.3f}" data-track-index="8" data-track-kind="captions"><span class="capi">{t}</span></div>')
        js.append(f'capIn("#cp{n} .capi",{s:.3f},{e-.01:.3f});')
blk=[]
def slot(id,s,e,inner,cls=""): blk.append(f'<div class="clip slot {cls}" id="{id}" data-start="{s:.3f}" data-duration="{e-s:.3f}" data-track-index="{3+len(blk)%4}"><div class="in">{inner}</div></div>')
PYR=('<svg viewBox="0 0 200 200" fill="none"><defs><linearGradient id="{id}" x1="20" y1="0" x2="180" y2="0" gradientUnits="userSpaceOnUse"><stop offset="0" stop-color="#FF8A3D"/><stop offset=".36" stop-color="#F0457A"/><stop offset=".68" stop-color="#A24BE8"/><stop offset="1" stop-color="#3F7BFF"/></linearGradient></defs>'
 '<g stroke="url(#{id})" stroke-width="{w}" stroke-linejoin="round" stroke-linecap="round"><path pathLength="1" d="M100 18 L84 50 H116 Z"/><path pathLength="1" d="M79 60 L63 92 H137 L121 60 Z"/><path pathLength="1" d="M58 102 L42 134 H158 L142 102 Z"/><path pathLength="1" d="M37 144 L21 176 H179 L163 144 Z"/></g></svg>')
ARROW='<svg viewBox="0 0 24 24"><path d="M12 20V5M5 11l7-7 7 7" fill="none" stroke="#fff" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"/></svg>'
CHECK='<svg class="ck" viewBox="0 0 24 24"><path pathLength="1" d="M5 12.5 L10 17.5 L19.5 7" fill="none" stroke="#fff" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"/></svg>'
# ---------- 1 · gancho
BOW=('<svg class="bow" viewBox="0 0 640 76" fill="none" stroke="#E9CB8C" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round">'
 '<path class="rb" pathLength="1" d="M296 38 H20"/><path class="rb" pathLength="1" d="M344 38 H620"/>'
 '<path class="lp" pathLength="1" d="M312 38 C284 6 236 2 238 24 C240 44 286 44 312 38 Z"/><path class="lp" pathLength="1" d="M328 38 C356 6 404 2 402 24 C400 44 354 44 328 38 Z"/>'
 '<path class="lp" pathLength="1" d="M314 43 C304 58 292 66 278 72"/><path class="lp" pathLength="1" d="M326 43 C336 58 348 66 362 72"/><path class="lp" pathLength="1" d="M312 33 H328 V45 H312 Z"/></svg>')
ab=T("y",0)-.04; y27=T("2027",0); roll=y27+.10
slot("hk",0,ab+.12,f'<div class="big"><span>Un</span> <span class="g">regalo</span></div>{BOW}<div class="mid">para tu negocio</div>',"low")
js.append(f'hook(0,{ab:.3f});'); sfx+=[("shimmer",.12,0)]
slot("yr",ab+.02,S[1],'<div class="lead">lo abrís cuando arranque el</div><div class="year"><span class="g">2</span><span class="g">0</span><span class="g">2</span><span class="dg"><i class="d6"><span class="g">6</span></i><i class="d7"><span class="g">7</span></i></span></div>',"low")
js.append(f'year({ab+.02:.3f},{T("cuando",0)-.05:.3f},{roll:.3f},{S[1]:.3f});'); sfx+=[("whoosh",roll-.28,-14),("shimmer",roll+.12,-7),("tick",roll+.02,-3)]
# ---------- 2 · sorteo
so=T("sorteo",1)-.12; do=T("donde",1)
caps(1,S[1],so-.05); caps(1,do-.01,S[2])
slot("so",so,S[2],'<div class="big"><span class="g">Sorteo</span></div><div class="rule"></div><div class="mid">de fin de año</div>',"up")
js.append(f'title("#so",{so:.3f},{T("fin",1)-.1:.3f},{S[2]:.3f});'); sfx+=[("whoosh",S[1]-.12,-4),("shimmer",so+.05,0)]
# ---------- 3 · premios
t5=S[2]+.03; tsc=T("sin",2); tm=T("mensualidades",2)-.06; tg=T("gratis",2); tgu=9.75; tv=10.32; ty=11.20
rows=(f'<div class="row r1"><span class="five g">5</span><span class="col"><span class="nm">páginas web</span><span class="pr" id="p1">sin costo</span></span></div><div class="hr" id="h1"></div>'
 f'<div class="row r2"><span class="nm">Mensualidades</span><span class="pr" id="p2">gratis</span></div><div class="hr" id="h2"></div>'
 f'<div class="row r3"><span class="nm" id="n3a">Guiones</span><span class="dot" id="n3d"></span><span class="nm" id="n3b">Videos</span></div><div class="hr" id="h3"></div>'
 f'<div class="row r4"><span class="nm g">y muchas cosas más</span></div>')
slot("ls",t5,S[3],rows,"list")
js.append(f'list({t5:.3f},{tsc:.3f},{tm:.3f},{tg:.3f},{tgu:.3f},{tv:.3f},{ty:.3f},{S[3]:.3f});'); sfx+=[("shimmer",t5+.05,1),("tick",tsc,0),("tick",tm,0),("tick",tg,0),("tick",tgu,0),("tick",tv,0),("shimmer",ty,0)]
# ---------- 4 · Navidad
ev=T("esta",3); caps(3,S[3],ev-.02)
slot("ev",ev-.06,S[4],'<div class="mid2"><span class="g">esta vez</span></div>',"low"); js.append(f'simple("#ev",{ev-.06:.3f},{S[4]:.3f});'); sfx+=[("whoosh",S[3]-.22,0)]
# ---------- 5 · participar
rg=T("regalo",4); ll=T("y",4); lk=T("un",4); rt=T("registrarte",4); pp=T("participar",4)
caps(4,S[4],S[5])
slot("cb",S[4]+.06,ll+.42,f'<div class="kick">Comentá la palabra</div><div class="cbox"><span class="av">{PYR.format(id="g1",w=9)}</span><span class="ty"><span id="typed"></span><i id="caret"></i></span><span class="send">{ARROW}</span></div>',"ui")
js.append(f'comment({S[4]+.06:.3f},{rg:.3f},{ll:.3f},{ll+.42:.3f});'); sfx+=[("whoosh",S[4]-.1,-2)]+[("tick",rg+k*.075,-3) for k in range(6)]+[("ding",ll+.02,0)]
nt=ll+.5
slot("dm",nt,S[5],f'<div class="dm"><div class="dh"><span class="av2">{PYR.format(id="g2",w=9)}</span><span class="dn">Axis</span><span class="dt">ahora</span></div><div class="dmsg">Acá tenés tu link para participar</div><div class="btn"><span class="bg"></span><span class="b1">Registrarme</span><span class="b2">{CHECK}¡Ya estás participando!</span></div></div>',"ui")
js.append(f'dm({nt:.3f},{lk:.3f},{rt+.18:.3f},{pp-.1:.3f},{S[5]:.3f});'); sfx+=[("ding",nt+.05,3),("tick",rt+.2,2),("shimmer",pp-.05,2)]
# ---------- 6 · cierre
cz=T("crezcas",5); caps(5,S[5],cz-.05,gold=set())
slot("cz",cz-.08,SE+.05,'<div class="big s"><span class="g">crezcas</span></div><div class="mid">con Axis</div>',"low")
js.append(f'title("#cz",{cz-.08:.3f},{T("con",5)-.05:.3f},{SE+.05:.3f});'); sfx+=[("shimmer",cz,0),("whoosh",SE-.15,0)]
def burst(cx,cy,r,n,k):
    import math
    out=""
    for j in range(n):
        a=2*math.pi*j/n+k*.13; r0=r*(.30 if j%2 else .42); r1=r*(1 if j%2==0 else .74)
        out+=f'<path pathLength="1" d="M{cx+r0*math.cos(a):.1f} {cy+r0*math.sin(a):.1f} L{cx+r1*math.cos(a):.1f} {cy+r1*math.sin(a):.1f}"/>'
        if j%2==0: out+=f'<circle cx="{cx+r1*1.09*math.cos(a):.1f}" cy="{cy+r1*1.09*math.sin(a):.1f}" r="2.6"/>'
    return f'<g class="fw" id="fw{k}">{out}</g>'
en=SE+.12
FW='<svg class="fws" viewBox="0 0 1080 1920">'+burst(205,470,150,28,1)+burst(880,410,120,24,2)+burst(938,668,62,20,3)+burst(138,694,54,18,4)+'</svg>'
blk.append(f'<div class="clip end" id="en" data-start="{en:.3f}" data-duration="{TT-en:.3f}" data-track-index="7"><div class="in">{FW}<div class="logo">{PYR.format(id="g3",w="3.4")}</div><div class="wm"><span>A</span><span>X</span><span>I</span><span>S</span></div><div class="tag">Sorteo de <span class="g">fin de año</span></div><div class="kick k2">Comentá</div><div class="cbox"><span class="av">{PYR.format(id="g4",w=9)}</span><span class="ty">REGALO</span><span class="send">{ARROW}</span></div><div class="hd">@axis.cba</div></div></div>')
js.append(f'end({en:.3f},{TT:.3f});'); sfx+=[("shimmer",en+.25,4),("pop1",en+.35,0),("pop1",en+.62,-2),("pop1",en+.95,-4),("tick",en+1.0,0)]
json.dump(dict(sfx=sfx,dur=TT),open("work/sfx.json","w"))
page=open("tpl.html").read().replace("%DUR%",f"{TT:.3f}").replace("%BLOCKS%","\n".join(blk)).replace("%CAPS%","\n".join(cap)).replace("%JS%","\n".join(js)).replace("%SCRIM%",f"{S[2]:.3f},{S[3]:.3f},{S[4]:.3f},{S[5]:.3f}")
open("edit/index.html","w").write(page); print(len(cap),"subtítulos"); print([(w["w"],round(w["s"],2)) for w in W])
