import numpy as np
def s2l(c): return np.where(c<=.04045,c/12.92,((c+.055)/1.055)**2.4)
def l2s(c): c=np.clip(c,0,None); return np.where(c<=.0031308,c*12.92,1.055*c**(1/2.4)-.055)
M1=np.array([[.4122214708,.5363325363,.0514459929],[.2119034982,.6806995451,.1073969566],[.0883024619,.2817188376,.6299787005]])
M2=np.array([[.2104542553,.7936177850,-.0040720468],[1.9779984951,-2.4285922050,.4505937099],[.0259040371,.7827717662,-.8086757660]])
def bump(h,c,w):
    d=(h-c+180)%360-180; return np.exp(-(d/w)**2)
def look(rgb):  # rgb [0..1] display-referred -> final look
    lab=np.cbrt(s2l(rgb)@M1.T)@M2.T
    L,a,b=lab[...,0],lab[...,1],lab[...,2]
    C=np.hypot(a,b); h=np.degrees(np.arctan2(b,a))%360
    y=bump(h,106,20); g=bump(h,135,20); v=bump(h,305,35)
    act=np.clip((C-.03)/.06,0,1)            # neutrals untouched
    sk=bump(h,8,42)*np.clip((C-.02)/.03,0,1)*np.clip((L-.45)/.2,0,1)   # piel rosada -> durazno
    h2=h-26*y*act-6*g*act*(1-y)+24*sk
    k=1-.12*sk-.42*y*act-.38*g*act*(1-y)-.05*v*act
    C2=C*k; lim=.135; C2=np.where(C2>.09,.09+(lim-.09)*np.tanh((C2-.09)/(lim-.09)),C2)
    # exposure / filmic curve on L
    L2=L-.045*y*act
    L2=np.clip(L2,0,1)
    L2=L2**1.10
    L2=L2+.055*(L2-.5)*(1-(2*L2-1)**2)*2     # gentle S
    L2=np.minimum(L2,.965)
    r=np.radians(h2); a2=C2*np.cos(r)+.0025; b2=C2*np.sin(r)+.003
    lab2=np.stack([L2,a2,b2],-1)
    lms=(lab2@np.linalg.inv(M2).T)**3
    return np.clip(l2s(lms@np.linalg.inv(M1).T),0,1)
def cube(path,n=49):
    g=np.linspace(0,1,n); B,G,R=np.meshgrid(g,g,g,indexing='ij')
    out=look(np.stack([R,G,B],-1).reshape(-1,3))
    with open(path,'w') as f:
        f.write(f"LUT_3D_SIZE {n}\n"); np.savetxt(f,out,fmt='%.6f')
if __name__=="__main__": cube("axis.cube")
