"""Effets du moteur : aura, rayons, particules, pluie, éclairs, éclats, lignes de vitesse, onde de choc, finition."""
from base import *
from PIL import Image,ImageDraw,ImageFont
qw,qh=W//4,H//4; dw,dh=W//2,H//2; aw,ah=W//3,H//3
gy,gx=np.mgrid[0:ah,0:aw].astype(f32)

# ---------- aura : fumée d'énergie entraînée par un écoulement tourbillonnant, naît sur le contour du personnage ----------
def _rot(n):
    v=np.roll(n,-1,0)-np.roll(n,1,0); u=np.roll(n,-1,1)-np.roll(n,1,1); s=np.sqrt((u*u+v*v).mean()); return pave((v/s).astype(f32)),pave((-u/s).astype(f32))
U1,V1=_rot(bruit(1024,2.3,11,3)); U2,V2=_rot(bruit(1024,1.8,12,7)); TACHE=pave(bruit(1024,1.25,13,9))
def _fil():                                       # bruit étiré en hauteur : filaments
    r=np.random.default_rng(14); q=np.fft.fftfreq(1024)*1024; X,Y=np.meshgrid(q,q); R=np.hypot(X,Y*4.5); R[0,0]=1
    s=np.fft.ifft2(np.fft.fft2(r.standard_normal((1024,1024)))*np.where(R<9,0,R**-1.25)).real; a,b=np.percentile(s,[1,99]); return clip01((s-a)/(b-a)).astype(f32)
FIL=pave(_fil()); NUAGE=pave(bruit(1024,1.7,15,2))
class Aura:
    def __init__(s): s.S=np.zeros((ah,aw),f32); s.M=None
    def pas(s,a,M,t,force,vit):
        """a : silhouette à 1/3 ; M : px source -> px 1/3 (accroche la fumée au monde)."""
        if s.M is not None: s.S=cv2.warpAffine(s.S,comp(M,inv(s.M)),(aw,ah),flags=1,borderMode=cv2.BORDER_CONSTANT)
        s.M=M; o=t*60
        u=1.25*fen(U1,o*.5,o*1.5,aw,ah)+1.0*fen(U2,-o*.8,o*2.4,aw,ah); v=-vit*1.25+1.1*fen(V1,o*.5,o*1.5,aw,ah)+.8*fen(V2,-o*.8,o*2.4,aw,ah)
        S=cv2.remap(s.S,gx-u,gy-v,cv2.INTER_LINEAR,borderMode=cv2.BORDER_CONSTANT)
        b=cv2.GaussianBlur(a,(0,0),5.); src=np.minimum(b*(1-a)*3.4,1)*(.10+rampe(.46,.78,fen(TACHE,o*.35,o*1.6,aw,ah)))
        s.S=np.minimum(S*.970+src*force*.115,1.5)
    def image(s,t,ca,cb):
        S=cv2.resize(cv2.GaussianBlur(s.S,(0,0),.8),(dw,dh),interpolation=cv2.INTER_LINEAR); o=t*60; f=clip01(S*(.62+.85*fen(FIL,o*.3,o*4.2,dw,dh))-.05)*1.12
        f2=f*f; return (f*np.sqrt(f)*.85)[...,None]*ca+(f2*f*1.25)[...,None]*cb+(f2*f2*f2*.9)[...,None]

# ---------- rayons : la lumière derrière le personnage est étirée depuis sa source ----------
def rayons(src,cx,cy,longueur=.6,n=6):
    x=src; d=longueur/2**n
    for i in range(n): k=1/(1-d*2**i); x=.5*(x+cv2.warpAffine(x,f32([[k,0,cx*(1-k)],[0,k,cy*(1-k)]]),(x.shape[1],x.shape[0]),flags=1,borderMode=cv2.BORDER_CONSTANT))
    return x

# ---------- éclats lumineux (yeux) ----------
def _eclat(n=769):
    c=n//2; y,x=np.mgrid[-c:c+1,-c:c+1].astype(f32); r=np.hypot(x,y); e=np.exp(-r*r/(2*7**2))*1.3+.30*np.exp(-r/20)+.05*np.exp(-r/75)
    e+=1.0*np.exp(-np.abs(y)/1.5)*np.exp(-np.abs(x)/105)+.25*np.exp(-np.abs(y)/5.)*np.exp(-np.abs(x)/60)
    for an,g,l in((62,.30,34),(118,.30,34),(90,.22,26)): c1,s1=np.cos(np.radians(an)),np.sin(np.radians(an)); e+=g*np.exp(-np.abs(-x*s1+y*c1)/1.6)*np.exp(-np.abs(x*c1+y*s1)/l)
    b=rampe(c,c*.72,r); return (e*b).astype(f32)
ECLAT=_eclat(); CE=ECLAT.shape[0]//2
def poser(buf,x,y,t,an,c,I):
    """buf : demi-résolution, 3 canaux ; x,y en px écran."""
    k=t*.5; c1,s1=np.cos(np.radians(an))*k,np.sin(np.radians(an))*k; M=f32([[c1,-s1,x*.5-c1*CE+s1*CE],[s1,c1,y*.5-s1*CE-c1*CE]])
    e=cv2.warpAffine(ECLAT,M,(dw,dh),flags=1,borderMode=cv2.BORDER_CONSTANT); buf+=(e*I)[...,None]*c+(np.maximum(e-.45,0)*I*1.3)[...,None]

# ---------- particules avec profondeur ; la vitesse et la caméra les étirent ----------
class Grains:
    def __init__(s,n,seed,z=(.55,2.6),v=(0,-60),turb=26,taille=(1.,2.6)):
        r=np.random.default_rng(seed); s.n=n; s.z=np.exp(r.uniform(np.log(z[0]),np.log(z[1]),n)); s.x=r.uniform(-.3,1.3,n)*W; s.y=r.uniform(-.2,1.2,n)*H
        s.vx=v[0]*r.uniform(.5,1.5,n)+r.normal(0,14,n); s.vy=v[1]*r.uniform(.5,1.6,n); s.t=turb; s.w=r.uniform(.7,2.4,(2,n)); s.p=r.uniform(0,6.28,(3,n)); s.s=r.uniform(*taille,n); s.l=r.uniform(.35,1,n)
    def pos(s,st,dst,cam):
        k,ox,oy,th=cam; X=s.x+(s.vx*st+s.t*np.sin(s.w[0]*st+s.p[0]))/s.z; Y=s.y+(s.vy*st+s.t*np.cos(s.w[1]*st+s.p[1]))/s.z
        X=(X+.3*W)%(1.6*W)-.3*W+s.vx*dst/s.z; Y=(Y+.2*H)%(1.4*H)-.2*H+s.vy*dst/s.z; g=k**(1/s.z); X=(X-W/2)*g; Y=(Y-H/2)*g
        c,q=np.cos(np.radians(th)),np.sin(np.radians(th)); return X*c-Y*q+W/2+ox/s.z**.6,X*q+Y*c+H/2+oy/s.z**.6
    def dessine(s,net,flou,st,dst,c0,c1,gain,t):
        x0,y0=s.pos(st,-dst/2,c0); x1,y1=s.pos(st,dst/2,c1); r=s.s/s.z*(c0[0]**.5); sc=s.l*gain*(.55+.45*np.sin(t*9*s.w[0]+s.p[2])); L=np.hypot(x1-x0,y1-y0)*.5
        for i in range(s.n):
            if not(-200<x1[i]<W+200 and -200<y1[i]<H+200): continue
            if s.z[i]<.8: b=flou; ep=max(2,int(r[i]*3.2)); v=sc[i]*70/(1+L[i]/(ep*2.5))
            else: b=net; ep=max(1,int(round(r[i]))); v=sc[i]*255*min(1,r[i])/(1+L[i]/(ep*7))
            if v>2: cv2.line(b,(int(x0[i]*4),int(y0[i]*4)),(int(x1[i]*4),int(y1[i]*4)),int(min(v,255)),ep,cv2.LINE_AA,3)
class Averse:
    def __init__(s,n,seed): r=np.random.default_rng(seed); s.n=n; s.z=np.exp(r.uniform(np.log(.5),np.log(2.4),n)); s.x=r.uniform(-.3,1.3,n)*W; s.y=r.uniform(0,1,n)*H*1.4; s.l=r.uniform(.4,1,n); s.v=r.uniform(.85,1.15,n)
    def dessine(s,net,flou,st,dst,c0,c1,gain):
        for c,sg in((c0,-1),(c1,1)):
            k,ox,oy,th=c; v=3400*s.v/s.z; Y=(s.y+v*st)%(1.4*H)-.2*H; X=(s.x-.13*v*st+.3*W)%(1.6*W)-.3*W; d=np.maximum(v*dst,46/s.z)*sg/2; Y=Y+d; X=X-.13*d; g=k**(1/s.z); X=(X-W/2)*g; Y=(Y-H/2)*g
            q,p=np.cos(np.radians(th)),np.sin(np.radians(th)); P=(X*q-Y*p+W/2+ox/s.z**.6,X*p+Y*q+H/2+oy/s.z**.6)
            if sg<0: A=P
        L=np.hypot(P[0]-A[0],P[1]-A[1])
        for i in range(s.n):
            pr=s.z[i]<.75; b=flou if pr else net; e=3 if pr else 1; v=min(255,s.l[i]*gain*(90 if pr else 215/s.z[i]**.5)/(1+L[i]/700))
            if v>2: cv2.line(b,(int(A[0][i]*4),int(A[1][i]*4)),(int(P[0][i]*4),int(P[1][i]*4)),int(v),e,cv2.LINE_AA,3)

# ---------- éclairs : brisure récursive ----------
def _brise(p,q,am,r,n=6):
    P=np.array([p,q],np.float64)
    for _ in range(n):
        m=(P[1:]+P[:-1])/2; d=P[1:]-P[:-1]; m+=np.stack([-d[:,1],d[:,0]],1)*r.normal(0,am,len(m))[:,None]; N=np.empty((len(P)+len(m),2)); N[::2]=P; N[1::2]=m; P=N
    return P
def eclair(b,p,q,seed,am=.16,ep=2,branches=3,v=255):      # p,q en demi-résolution
    r=np.random.default_rng(seed); P=_brise(p,q,am,r); d=np.hypot(q[0]-p[0],q[1]-p[1]); cv2.polylines(b,[np.int32(P*8)],False,int(v),ep,cv2.LINE_AA,3)
    for _ in range(branches):
        i=r.integers(6,len(P)-6); a=r.uniform(0,6.28); l=d*r.uniform(.12,.34); B=_brise(P[i],P[i]+l*np.array([np.cos(a),np.sin(a)]),am*1.2,r,5); cv2.polylines(b,[np.int32(B*8)],False,int(v*.6),max(1,ep-1),cv2.LINE_AA,3)

# ---------- lignes de vitesse façon manga ----------
def lignes(seed,cx,cy,r0,n=110,ep=1.):
    b=np.zeros((dh,dw),np.uint8); r=np.random.default_rng(seed); R=1500
    for a in r.uniform(0,2*np.pi,n):
        e=r.uniform(.002,.013)*ep; ri=r0*r.uniform(.85,1.9); P=[(cx+ri*np.cos(a),cy+ri*np.sin(a)*1.35),(cx+R*np.cos(a-e),cy+R*np.sin(a-e)*1.35),(cx+R*np.cos(a+e),cy+R*np.sin(a+e)*1.35)]
        cv2.fillPoly(b,[np.int32(np.array(P)*8)],int(r.integers(120,255)),cv2.LINE_AA,3)
    return b.astype(f32)/255

# ---------- onde de choc (déforme l'image) ----------
hy,hx=np.mgrid[0:dh,0:dw].astype(f32)
def onde(img,cx,cy,rayon,larg,force):
    dx,dy=hx-cx/2,hy-cy/2; r=np.sqrt(dx*dx+dy*dy)+1e-3; e=np.exp(-((r-rayon/2)/(larg/2))**2)*force; mx=cv2.resize((hx-dx/r*e/2)*2,(W,H)); my=cv2.resize((hy-dy/r*e/2)*2,(W,H))
    return cv2.remap(img,mx,my,cv2.INTER_LINEAR,borderMode=cv2.BORDER_REFLECT),cv2.resize(e/max(force,1e-3),(W,H))

# ---------- finition : halo, traînées, aberration, étalonnage, grain, filigrane ----------
_y,_x=np.mgrid[0:H,0:W].astype(f32); _r2=((_x/W-.5)/.60)**2+((_y/H-.47)/.66)**2
_g=np.random.default_rng(5); GRAIN=[cv2.GaussianBlur(_g.normal(0,1,(H+96,W+96)).astype(f32),(0,0),.75)*1.5 for _ in range(3)]
def police(sz,st):
    p=subprocess.run(['fc-match','-f','%{file}|%{index}',f'Inter Display:style={st}'],capture_output=True,text=True).stdout.split('|'); return ImageFont.truetype(p[0],sz,index=int(p[1])&0xffff)
def _filigrane(txt='ykSolo',y=1556,tr=3):
    im=Image.new('L',(W,H)); d=ImageDraw.Draw(im); f=police(58,'Bold'); w=[d.textlength(c,font=f)+tr for c in txt]; x=(W-sum(w)+tr)/2
    for c,l in zip(txt,w): d.text((x,y),c,font=f,fill=255,anchor='lm'); x+=l
    return np.asarray(im,f32)/255
FI=_filigrane(); _fz=slice(1490,1625); FI=FI[_fz,:,None]; FO=cv2.GaussianBlur(FI,(0,0),6)[...,None]
def finition(x,t,etal,etal2=None,mel=0.,halo=1.,trait=1.,aberr=0.,vig=.55,expo=1.,grain=1.,teinte=None,fil=.5,dose=0.):
    if aberr>.4:                                                    # le rouge et le bleu s'écartent du centre
        k=aberr/(W/2)
        for c,sg in((0,1),(2,-1)): s=1+sg*k; x[...,c]=cv2.warpAffine(np.ascontiguousarray(x[...,c]),f32([[s,0,W/2*(1-s)],[0,s,H/2*(1-s)]]),(W,H),flags=1,borderMode=cv2.BORDER_REFLECT)
    q=cv2.resize(x,(qw,qh),interpolation=cv2.INTER_AREA); l=lum(q); hp=np.minimum(q*rampe(.30,1.05,l)[...,None],3.); p=cv2.resize(hp,(qw//2,qh//2),interpolation=cv2.INTER_AREA)
    b=.42*cv2.GaussianBlur(hp,(0,0),2.4)+.34*cv2.GaussianBlur(hp,(0,0),8); g=cv2.GaussianBlur(p,(0,0),17); b=b+.55*cv2.resize(g,(qw,qh)); b*=halo
    if trait>0: tr=cv2.GaussianBlur(np.maximum(hp-1.0,0),(0,0),sigmaX=46,sigmaY=.8); b+=tr*trait*.9*(teinte if teinte is not None else f32([1.25,.8,.75]))
    x=x+np.maximum(cv2.resize(b,(W,H),interpolation=cv2.INTER_CUBIC),0); x*=(expo*np.maximum(1-vig*_r2*np.sqrt(_r2),.04))[...,None]
    d=cv2.sqrt(np.maximum(x,0)); mm,pal,sat,gain=palette(etal); l=lum(d)[...,None]; idx=np.minimum(l[...,0]*820,1023).astype(np.int32)
    if isinstance(mel,np.ndarray):                                  # deux étalonnages dans la même image, séparés par un masque
        m2,p2,s2,g2=palette(etal2); mm=min(.9,mm+dose)*(1-mel)+m2*mel; q=pal[idx]*(1-mel)+p2[idx]*mel; sat=sat*(1-mel)+s2*mel; gain=gain*(1-mel)+g2*mel
    else:
        if etal2 and mel>0: m2,p2,s2,g2=palette(etal2); mm=mm*(1-mel)+m2*mel; pal=pal*(1-mel)+p2*mel; sat=sat*(1-mel)+s2*mel; gain=gain*(1-mel)+g2*mel
        mm=min(.9,mm+dose); q=pal[idx]
    d=(l+(d-l)*sat)*(1-mm)+q*mm
    d=COURBE[np.clip(d*gain*1024,0,4095).astype(np.int32)]
    if grain>0: o=int(t*30)*7919; g=GRAIN[int(t*30)%3][o%96:o%96+H,(o//96)%96:(o//96)%96+W]; y=lum(d); d=d+(g*(.018*grain*(.30+2.8*y*(1-y))))[...,None]
    if fil>0: z=d[_fz]; z=z*(1-.55*FO); d[_fz]=z*(1-fil*FI)+fil*FI
    return (clip01(d)*255+.5).astype(np.uint8)
