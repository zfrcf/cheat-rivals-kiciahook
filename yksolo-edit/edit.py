"""Edit vertical 1080x1920 calé sur son.py. Usage : python3 edit.py
Mets tes propres clips/images dans clips/ (triés par nom) : ils remplacent les photos automatiquement."""
import cv2,numpy as np,glob,os,sys,subprocess,re
from multiprocessing import Pool
from PIL import Image,ImageDraw,ImageFont
os.chdir(os.path.dirname(os.path.abspath(__file__))); cv2.setNumThreads(1)
W,H,FPS=1080,1920,30; BPM=128; B=60/BPM; BAR=4*B; S=B/4; DUR=12*BAR+.6; NF=int(DUR*FPS)
WATERMARK="ykSolo"

def police(sz,st="Black"):
    p=subprocess.run(["fc-match","-f","%{file}|%{index}",f"Inter Display:style={st}"],capture_output=True,text=True).stdout.split("|")
    return ImageFont.truetype(p[0],sz,index=int(p[1])&0xffff)

# (mesure, double-croche, image, centre x, centre y, zoom départ, zoom fin, rotation, teinte)
F,R='froid','rouge'
P=[(0,0,'brume',.5,.60,1.25,1.6,0,F),(1,0,'nef',.52,.55,1.05,1.5,0,F),(2,0,'cape',.47,.62,1.25,1.65,1,F),(3,0,'oeil',.52,.46,1.0,1.5,-2,F),
(4,0,'lune',.5,.45,1.0,1.10,0,F),(4,6,'foudre1',.4,.5,1.1,1.2,3,F),(4,12,'casque',.5,.28,1.35,1.5,-3,F),
(5,0,'templier',.5,.35,1.1,1.25,2,F),(5,6,'statues',.6,.7,1.2,1.35,-4,F),(5,10,'foudre3',.6,.45,1.1,1.2,0,F),(5,12,'chevalier',.6,.3,1.25,1.4,3,F),
(6,0,'cavalier',.55,.6,1.15,1.35,0,F),(6,6,'eglise',.5,.3,1.1,1.25,-3,F),(6,10,'foudre2',.45,.5,1.1,1.25,2,F),(6,12,'armure',.5,.2,1.5,1.7,-2,F),
(7,0,'oeil',.54,.47,1.25,1.4,0,F),(7,4,'cape',.47,.65,1.9,2.1,3,F),(7,8,'nef',.52,.5,1.2,1.9,0,F),
(8,0,'eclipse',.5,.5,1.1,1.3,0,R),(8,6,'templier',.53,.15,2.0,2.2,-3,R),(8,10,'foudre1',.5,.8,1.3,1.45,4,R),(8,13,'casque',.5,.28,1.7,1.8,0,R),
(9,0,'lune',.52,.45,1.5,1.7,3,R),(9,3,'chevalier',.6,.2,1.9,2.,-3,R),(9,6,'statues',.8,.6,1.6,1.75,4,R),(9,10,'foudre3',.6,.5,1.3,1.4,-5,R),(9,13,'cavalier',.55,.45,1.9,2.,0,R),
(10,0,'armure',.5,.2,2.,2.2,3,R),(10,3,'eglise',.5,.25,1.5,1.6,-3,R),(10,6,'foudre2',.45,.5,1.4,1.5,0,R),(10,8,'oeil',.54,.47,1.5,1.7,0,R),(10,12,'eclipse',.5,.5,1.4,2.3,0,R),
(11,0,'lune',.5,.45,1.12,1.0,0,F)]
N,V='natif','violet'
# Plan utilisé quand images/ contient les images du personnage ; dernier champ facultatif : centre x d'arrivée (panoramique)
PJ=[(0,0,'marche',.5,.45,1.0,1.18,0,N),(1,0,'pluie',.68,.42,1.0,1.18,0,N),(2,0,'chut',.5,.85,1.3,1.42,0,N),(3,0,'regard',.53,.38,1.0,1.75,-2,N),
(4,0,'dragon',.24,.42,1.05,1.12,0,N,.56),(4,10,'foudre1',.4,.5,1.1,1.2,3,F),(4,12,'or',.5,.45,1.05,1.2,-3,F),
(5,0,'ombres',.5,.4,1.0,1.12,2,N),(5,6,'dague',.55,.35,1.05,1.2,-4,N),(5,10,'foudre3',.6,.45,1.1,1.2,0,F),(5,12,'portrait',.5,.34,1.15,1.3,3,N),
(6,0,'violet',.5,.5,1.0,1.12,0,N),(6,6,'pluie',.66,.40,1.45,1.6,-3,N),(6,10,'foudre2',.45,.5,1.1,1.25,2,F),(6,12,'marche',.5,.2,1.9,2.1,-2,N),
(7,0,'regard',.53,.45,1.25,1.4,0,N),(7,4,'or',.5,.5,1.35,1.5,3,F),(7,8,'chut',.5,.8,1.35,1.6,0,N),
(8,0,'violet',.5,.5,1.05,1.2,0,V),(8,6,'dragon',.22,.40,1.5,1.7,-3,V),(8,10,'foudre1',.5,.8,1.3,1.45,4,V),(8,13,'chut',.5,.50,1.7,1.8,0,V),
(9,0,'pluie',.66,.40,1.2,1.35,3,V),(9,3,'dague',.6,.3,1.6,1.7,-3,V),(9,6,'ombres',.8,.4,1.5,1.65,4,V),(9,10,'foudre3',.6,.5,1.3,1.4,-5,V),(9,13,'portrait',.5,.32,1.7,1.8,0,V),
(10,0,'or',.5,.47,1.3,1.45,3,V),(10,3,'marche',.5,.22,1.6,1.7,-3,V),(10,6,'foudre2',.45,.5,1.4,1.5,0,V),(10,8,'regard',.53,.38,1.5,1.7,0,V),(10,12,'violet',.45,.45,1.2,2.3,0,V),
(11,0,'ombres',.5,.45,1.16,1.0,0,N)]
PERSO=all(os.path.exists(f'images/{p[2]}.jpg') or os.path.exists(f'assets/{p[2]}.jpg') for p in PJ)
if PERSO: P=PJ
SORTIE='sortie/yksolo-jinwoo' if PERSO else 'sortie/yksolo-edit'
T0=[b*BAR+s*S for b,s,*_ in P]+[DUR]
TXT=[(.25,1.75,"ILS M'ONT","LAISSÉ SEUL"),(BAR+.1,2*BAR-.1,"DANS","LE NOIR"),(2*BAR+.1,3*BAR-.1,"MAUVAISE","IDÉE."),
(7*BAR,7*BAR+4*S,"","PLUS"),(7*BAR+4*S,7*BAR+8*S,"","JAMAIS"),(7*BAR+8*S,8*BAR-2*S,"","À GENOUX"),(11*BAR+.15,DUR,"LA NUIT","EST À MOI")]
KICK=sorted([b*BAR+s*S for b in range(4,11) for s in((0,6,10) if b<8 else(0,3,6,10,13))]+[11*BAR]+[b*BAR+o for b in range(3) for o in(0,.34)])
COUPS=[4*BAR,8*BAR,11*BAR]           # grands flashs (espacés : pas de stroboscope)
CLIPS=sorted(f for f in glob.glob('clips/*') if re.search(r'\.(mp4|mov|webm|mkv|jpe?g|png|webp)$',f,re.I))
VID=re.compile(r'\.(mp4|mov|webm|mkv)$',re.I)
_c={}

def photo(k):
    if k not in _c: _c[k]=cv2.imread(k)
    return _c[k]

def source(i,t):
    if not CLIPS: a=f'images/{P[i][2]}.jpg'; return photo(a if os.path.exists(a) else f'assets/{P[i][2]}.jpg')
    k=CLIPS[i%len(CLIPS)]
    if not VID.search(k): return photo(k)
    if k not in _c: c=cv2.VideoCapture(k); _c[k]=(c,c.get(7)/max(c.get(5),1),c.get(5) or 30)
    c,d,f=_c[k]; pos=((i//len(CLIPS))*2.3+t-T0[i])%max(d-.1,.1)
    c.set(cv2.CAP_PROP_POS_FRAMES,int(pos*f)); ok,im=c.read()
    return im if ok else np.zeros((H,W,3),np.uint8)

def cadre(im,cx,cy,z,rot,dx,dy,vite=False):
    h,w=im.shape[:2]; s=max(W/w,H/h)*z; hw,hh=W/2/s,H/2/s
    x=np.clip(cx*w,min(hw,w/2),max(w-hw,w/2)); y=np.clip(cy*h,min(hh,h/2),max(h-hh,h/2))
    M=cv2.getRotationMatrix2D((float(x),float(y)),rot,s); M[:,2]+=(W/2-x+dx,H/2-y+dy)
    return cv2.warpAffine(im,M,(W,H),flags=cv2.INTER_CUBIC if s>1 and not vite else cv2.INTER_LINEAR,borderMode=cv2.BORDER_REFLECT)

def teinte(x,mode):
    g=(x@np.float32([.114,.587,.299]))[...,None]; c=np.clip((g-.045)*1.22,0,1); c=c*c*(3-2*c)*.55+c*.45
    if mode==F: lo,mi,hi=(.055,.022,.018),(.62,.40,.34),(1,.97,.93)
    else: lo,mi,hi=(.03,.008,.03),(.20,.10,.74),(.88,.92,1)
    lo,mi,hi=map(np.float32,(lo,mi,hi)); d=np.where(c<.5,lo+(mi-lo)*c*2,mi+(hi-mi)*(c*2-1))
    return d*.74+x*(c/(g+.05))*.26

def teinte_perso(x,mode):                        # garde les couleurs d'origine, contraste + dominante
    g=(x@np.float32([.114,.587,.299]))[...,None]; c=x*x*(3-2*x)*.45+x*.55
    lo,mi,hi=map(np.float32,((.07,.01,.03),(.95,.22,.52),(1,.93,.97))); d=np.where(g<.5,lo+(mi-lo)*g*2,mi+(hi-mi)*(g*2-1))
    c=c*.93; return c*.92+d*.08 if mode==N else c*.4+d*.6

yy,xx=np.mgrid[0:H,0:W].astype(np.float32)
VIG=np.clip(1.12-.62*(((xx/W-.5)/.62)**2+((yy/H-.5)/.68)**2),.12,1)[...,None]
_r=np.random.default_rng(3); GR=_r.normal(0,.030,(H+64,W+64,1)).astype(np.float32); PA=_r.random((90,6))

def braises(x,t,mode,force):
    l=np.zeros((H//2,W//2),np.float32)
    for a,b,c,d,e,f in PA[:int(90*force)]:
        px=(a*W+60*np.sin(t*(1+c*2)+f*6))%W; py=H-((b*H+t*(120+420*c))%H); al=.35+.65*abs(np.sin(t*4*d+e*6))
        cv2.circle(l,(int(px/2),int(py/2)),1+int(d*2.4),float(al),-1,cv2.LINE_AA)
    l=l+cv2.GaussianBlur(l,(0,0),5)*2.2; l=cv2.resize(l,(W,H))[...,None]
    return x+l*np.float32((1,.85,.7) if mode in(F,N) else (1,.45,.8) if mode==V else (.25,.4,1))*.8

def calque(lignes):
    im=Image.new('L',(W,H)); d=ImageDraw.Draw(im)
    for txt,f,y,tr in lignes:
        ws=[d.textlength(c,font=f)+tr for c in txt]; x=(W-sum(ws)+tr)/2
        for c,w in zip(txt,ws): d.text((x,y),c,font=f,fill=255,anchor='lm'); x+=w
    return np.asarray(im,np.float32)/255

def taille(t,m,st,tr):
    f=police(200,st); s=m
    while sum(f.getlength(c)*s/200+tr for c in t)>W*.84: s-=4
    return police(s,st)

def titre(a,b):
    f=taille(b,250,'Black',-4); y=1270 if a or PERSO else 960      # titres d'histoire en bas, mots du drop au centre
    return calque(([(a,taille(a,84,'Bold',20),y-int(f.size*.5)-62,20)] if a else [])+[(b,f,y,-4)])
TL=[titre(a,b) for _,_,a,b in TXT]
WM=calque([(WATERMARK,police(58,'Bold'),1555,3)]); WO=cv2.GaussianBlur(WM,(0,0),5)

# Réglages de structure, redéfinis par edit_tiktok.py
DROP=4*BAR; MONTEE=(3*BAR,4*BAR); NOIR=[(8*BAR-2*S,8*BAR)]; FONDU=True; IMPACTS=[]; TIKTOK=False

_h={}
def _haut(l):
    if id(l) not in _h: _h[id(l)]=bool(l[1200:1300].any() and not l[900:1000].any())
    return _h[id(l)]

def rendu(n):
    t=n/FPS; i=max(k for k in range(len(P)) if T0[k]<=t+1e-6); _,_,nom,cx,cy,z0,z1,rot,mode=P[i][:9]
    u=t-T0[i]; L=T0[i+1]-T0[i]; p=u/L; drop=t>=DROP-1e-6; fin=i==len(P)-1 and not TIKTOK
    k=min([t-q for q in KICK if q<=t+1e-6],default=9); imp=np.exp(-k*(11 if drop else 7))*(1 if drop else .28)
    if MONTEE and MONTEE[0]<=t<MONTEE[1]: imp=max(imp,.5*((t-MONTEE[0])/BAR)**2)
    ent=np.exp(-u*13) if drop and not(TIKTOK and i==0) else 0; ez=1-(1-p)**2 if fin else p
    z=z0+(z1-z0)*ez+.20*ent+.055*imp; r=np.random.default_rng(n); am=26*imp*(0 if fin and u>.6 else 1)
    if len(P[i])>9: e=np.clip((p-.12)/.6,0,1); cx+=(P[i][9]-cx)*e*e*(3-2*e)
    dx,dy=r.uniform(-1,1,2)*am; ang=i*2.4; src=source(i,t)
    if ent>.09:                                  # entrée fouettée : vrai flou de mouvement
        a=0
        for q in np.linspace(0,1,15):
            e=np.exp(-(u+q/FPS)*13); rad=TIKTOK and i%3==1        # un plan sur trois : flou de zoom au lieu du fouetté
            a=a+cadre(src,cx,cy,z+(.75 if rad else .10)*e,rot*(1+e),dx+(0 if rad else np.cos(ang)*420*e),dy+(0 if rad else np.sin(ang)*420*e),True).astype(np.float32)
        x=a/15/255
    else: x=cadre(src,cx,cy,z,rot*(1-.4*p),dx,dy).astype(np.float32)/255
    if nom=='brume' and not CLIPS: x=x*.62           # ciel trop clair
    x=teinte_perso(x,mode) if mode in(N,V) else teinte(x,mode)
    if drop and not CLIPS and nom not in('foudre1','foudre2','foudre3','eclipse','oeil') and u<.30 and i%2==0:
        a=i*1.7; e=cadre(photo('assets/foudre3.jpg'),.6,.45,1.3+.2*np.sin(a),40*np.sin(a*3),260*np.cos(a),0).astype(np.float32)/255
        e=np.clip((e.mean(2,keepdims=True)-.52)*2.3,0,1)*np.exp(-u*7); x=x+e*np.float32((1,.8,.75) if mode in(F,N) else (1,.6,.85) if mode==V else (.55,.5,1))
    gl=cv2.GaussianBlur(cv2.resize(np.clip(x-(.74 if PERSO else .55),0,1),(W//4,H//4)),(0,0),14); x=x+cv2.resize(gl,(W,H))*(.75+.8*imp)
    x=braises(x*VIG,t,mode,1 if drop else .35)
    sh=int(4+26*max(imp*.6,ent)) if drop else int(14*imp)
    if sh>1: x=np.stack([np.roll(x[...,0],sh,1),x[...,1],np.roll(x[...,2],-sh,1)],2)
    for (a,b,_,_),l in zip(TXT,TL):
        if a<=t<b:
            v=t-a; w=b-a; al=min(1,v/.12)*(min(1,(b-t)/.18) if b<DUR-.1 else 1); s=(1+.55*np.exp(-v*16))*(1+.05*v/w)
            q=cv2.warpAffine(l,np.float32([[s,0,W/2*(1-s)+dx*.5],[0,s,(1270 if l is not None and _haut(l) else H/2)*(1-s)+dy*.5]]),(W,H))
            hal=cv2.resize(cv2.GaussianBlur(cv2.resize(q,(W//4,H//4)),(0,0),9),(W,H))
            x=x*(1-.8*al*np.clip(hal*1.8,0,1)[...,None]); q=q*al; o=int(3+14*np.exp(-v*9))
            x=x*(1-q[...,None])+q[...,None]*.98
            x[...,0]+=np.clip(np.roll(q,o,1)-q,0,1)*.8; x[...,2]+=np.clip(np.roll(q,-o,1)-q,0,1)*.8
    for c in IMPACTS:                            # image d'impact noir/blanc, 2 images
        if 0<=t-c<2/FPS-1e-4: g=x.mean(2,keepdims=True); x=np.repeat(1-np.clip((g-.30)*9,0,1) if t-c<.5/FPS else np.clip((g-.30)*9,0,1),3,2).astype(np.float32)
    for c in COUPS:
        if 0<=t-c<.35: x=x+(1-x)*.85*np.exp(-(t-c)*13)
    if any(a<=t<b for a,b in NOIR): x=x*.06
    if FONDU and t<.5: x=x*t/.5
    if FONDU and t>DUR-.55: x=x*max(0,(DUR-t)/.55)
    ox,oy=r.integers(0,64,2); x=x+GR[oy:oy+H,ox:ox+W]
    x=x*(1-.7*WO[...,None]); x=x*(1-.5*WM[...,None])+.5*WM[...,None]   # watermark transparent
    return (np.clip(x,0,1)*255).astype(np.uint8)

def bloc(a):
    d,j,q=a; o=f'sortie/_{q:02d}.mp4'
    p=subprocess.Popen(f'ffmpeg -v error -y -f rawvideo -pix_fmt bgr24 -s {W}x{H} -r {FPS} -i - -c:v libx264 -threads 1 -preset fast -crf 17 -pix_fmt yuv420p {o}'.split(),stdin=subprocess.PIPE)
    for n in range(d,j): p.stdin.write(rendu(n).tobytes())
    p.stdin.close(); assert p.wait()==0
    return o

if __name__=='__main__':
    if len(sys.argv)>1:                          # aperçu : python3 edit.py <dossier> 1.0 5.2 ...
        for a in sys.argv[2:]: cv2.imwrite(f'{sys.argv[1]}/f_{float(a):05.2f}.png',rendu(int(float(a)*FPS)))
        sys.exit()
    n=16; l=[(NF*i//n,NF*(i+1)//n,i) for i in range(n)]
    with Pool(os.cpu_count()) as pool: fs=pool.map(bloc,l,chunksize=1)
    with open('sortie/_liste.txt','w') as g: g.write(''.join(f"file '{os.path.basename(f)}'\n" for f in fs))
    subprocess.run(f'ffmpeg -v error -y -f concat -i sortie/_liste.txt -i sortie/son.wav -map 0:v -map 1:a -c:v libx264 -preset medium -crf 20 -maxrate 14M -bufsize 20M -pix_fmt yuv420p -c:a aac -b:a 256k -af loudnorm=I=-11:TP=-1:LRA=9 -ar 44100 -shortest -movflags +faststart {SORTIE}.mp4'.split(),check=True)
    subprocess.run(f'ffmpeg -v error -y -i {SORTIE}.mp4 -c copy -an {SORTIE}-muet.mp4'.split(),check=True)
    for f in fs+['sortie/_liste.txt']: os.remove(f)
