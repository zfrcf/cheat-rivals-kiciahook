"""Outils du moteur : textures, bruit, caméra, étalonnage. Tout est calculé, aucune IA."""
import cv2,numpy as np,os,subprocess
cv2.setNumThreads(1)
W,H,FPS=1080,1920,60; ICI=os.path.dirname(os.path.abspath(__file__)); MED=ICI+'/medias'
f32=np.float32
def clip01(x): return np.clip(x,0,1)
def rampe(a,b,x): x=clip01((x-a)/(b-a)); return x*x*(3-2*x)
def coul(h): return f32([int(h[4:6],16),int(h[2:4],16),int(h[0:2],16)])/255      # hexa RVB -> BGR
def lum(x): return x@f32([.114,.587,.299])

# ---------- images : décor et personnage, en lumière linéaire ----------
SCENES={ # lumière décor, lumière perso, point lumineux (x,y px source), couleur de base des yeux, yeux [(x,y,taille,angle)]
'marche':  dict(foyer=(172,200,200,.45),bg=.30,fg=.95,lum=(168,120),yeux=[(161,114,.35,0),(177,113,.35,0)],cy='9fd8ff'),
'ombres':  dict(foyer=(258,190,260,.75),bg=.95,fg=1.15,lum=(255,90),yeux=[(259,162,.7,0),(380,188,1.1,20),(428,190,1.1,-20),(97,133,1.5,0)],cy='e6a0ff'),
'pluie':   dict(foyer=(338,232,150,.20),dose=.24,bg=.26,fg=1.0,lum=(330,120),yeux=[(306,222,1.35,24),(401,238,.55,8)],cy='7cc4ff'),
'chut':    dict(foyer=(297,250,140,.17),dose=.06,bg=1.0,fg=.80,lum=(296,200),yeux=[(247,263,.75,0),(347,263,.75,0)],cy='9fdcff'),
'dague':   dict(foyer=(255,185,150,.30),dose=.16,bg=.20,fg=.70,lum=(255,170),yeux=[(251,150,.35,0)],cy='7fe9ff'),
'portrait':dict(foyer=(172,195,125,.22),bg=.68,fg=1.0,lum=(180,170),yeux=[(131,191,.8,8),(211,203,.8,8)],cy='6fe6ff'),
'or':      dict(foyer=(206,215,175,.35),bg=.80,fg=.95,lum=(205,120),yeux=[(172,218,.8,0),(240,217,.8,0)],cy='9fd0ff'),
'violet':  dict(foyer=(200,195,135,.30),bg=.90,fg=1.25,lum=(205,110),yeux=[(170,180,1.4,29),(248,186,.5,0)],cy='d58cff'),
'regard':  dict(foyer=(222,165,118,.10),dose=.04,bg=1.1,fg=.88,lum=(222,120),yeux=[(157,164,.9,0),(286,164,.9,0)],cy='7fc0ff')}
ZONES={'dague':[([120,205,150,190,240,125,300,60,365,40,365,120,300,175,250,205,205,265,165,290,140,285],1.25,6)]}   # épée : reste lumineuse
class Scene:
    def __init__(s,n):
        d=SCENES[n]; x=cv2.imread(f'{MED}/x4/{n}.png'); a=cv2.imread(f'{MED}/calques/{n}_alpha.png',0).astype(f32)/255; b=cv2.imread(f'{MED}/calques/{n}_decor.jpg')
        s.n=n; s.h,s.w=x.shape[0]/4,x.shape[1]/4; s.yeux=d['yeux']; s.cy=coul(d['cy']); s.lum=d['lum']; s.foyer=d['foyer']; s.dose=d.get('dose',0.)
        g=np.full(a.shape,d['bg'],f32)
        for pts,k,fl in ZONES.get(n,[]):
            m=np.zeros(a.shape,f32); cv2.fillPoly(m,[np.int32(np.array(pts).reshape(-1,2)*4)],1.); m=cv2.GaussianBlur(cv2.resize(m,None,fx=.25,fy=.25),(0,0),fl); g*=1+(k-1)*cv2.resize(m,(a.shape[1],a.shape[0]))
        if n in('dague','marche'):               # braises jaunes -> cyan, pour rester dans l'ambiance
            def froid(v): v=v.astype(f32); j=clip01((np.minimum(v[...,1],v[...,2])-v[...,0]-26)/60)[...,None]; return v*(1-j)+(lum(v)[...,None]*f32([1.12,1.0,.78]))*j
            x,b=froid(x),froid(b)
        L=lambda v:(clip01(v.astype(f32)/255))**2; bg=L(b)*g[...,None]; fg=L(x)*(d['fg']*a)[...,None]
        dm=lambda v:cv2.resize(v,None,fx=.5,fy=.5,interpolation=cv2.INTER_AREA)
        F=np.dstack([fg,a]); s.bg={4:bg,2:dm(bg)}; s.fg={4:F,2:dm(F)}; s.fl=cv2.GaussianBlur(s.bg[2],(0,0),6); s.a1=cv2.resize(a,None,fx=.25,fy=.25,interpolation=cv2.INTER_AREA)

def matrice(cx,cy,k,th,ox,oy,ech=1.,tex=4):
    """px de texture -> px écran ; k = px écran par px source."""
    c,s=np.cos(np.radians(th))*k*ech/tex,np.sin(np.radians(th))*k*ech/tex; X=(W/2+ox)*ech; Y=(H/2+oy)*ech
    return f32([[c,-s,X-c*cx*tex+s*cy*tex],[s,c,Y-s*cx*tex-c*cy*tex]])
def comp(A,B): A=np.vstack([A,[0,0,1]]); B=np.vstack([B,[0,0,1]]); return (A@B)[:2].astype(f32)
def inv(A): return cv2.invertAffineTransform(A)
def pt(M,x,y): return M[0,0]*x+M[0,1]*y+M[0,2],M[1,0]*x+M[1,1]*y+M[1,2]

# ---------- bruit périodique ----------
def bruit(n,beta,seed,lo=2.):
    r=np.random.default_rng(seed); q=np.fft.fftfreq(n)*n; R=np.hypot(*np.meshgrid(q,q)); R[0,0]=1
    s=np.fft.ifft2(np.fft.fft2(r.standard_normal((n,n)))*np.where(R<lo,0,R**-beta)).real; a,b=np.percentile(s,[1,99]); return clip01((s-a)/(b-a)).astype(f32)
def pave(x): return np.tile(x,(2,2))
def fen(x2,ox,oy,w,h): n=x2.shape[0]//2; ox,oy=int(ox)%n,int(oy)%n; return x2[oy:oy+h,ox:ox+w]

# ---------- étalonnage ----------
ETAL={ # dosage, ombres, milieux, hautes, saturation, gain
'nuit':   (.62,'010208','1a46a8','e4f4ff',1.0,1.05),
'bleu':   (.30,'02030b','1f55d8','f0f9ff',1.12,1.05),
'indigo': (.34,'04020e','4436d6','f3f1ff',1.12,1.05),
'violet': (.40,'060210','7d2ce8','fcf0ff',1.14,1.06),
'magenta':(.36,'08010f','a42cf0','fff0ff',1.16,1.08),
'or':     (.34,'0c0402','d07a18','ffe9b8',1.12,1.0)}
_pal={}
def palette(n):
    if n not in _pal:
        m,o,mi,h,sat,g=ETAL[n]; t=np.linspace(0,1,1024)[:,None]; o,mi,h=coul(o),coul(mi),coul(h)
        _pal[n]=(m,np.where(t<.46,o+(mi-o)*(t/.46)**1.15,mi+(h-mi)*(np.maximum(t-.46,0)/.54)**.9).astype(f32),sat,g)
    return _pal[n]
_c=np.linspace(0,4,4096); _s=np.where(_c<.78,_c,.78+.22*(1-np.exp(-(_c-.78)/.30)))        # épaule douce des hautes lumières
_s=_s+.55*_s*(1-_s)*(_s-.42)*1.6; COURBE=clip01(_s-.012*(1-_s)**6).astype(f32)              # contraste en S, noirs denses
