"""Edit vertical 60 i/s, monté sur medias/son.mp3. Aucune IA : images fournies, effets calculés.
Usage : python3 edit_v3.py                 rendu complet (environ 5 min)
        python3 edit_v3.py plans 4 5     refait seulement ces plans (numéros dans PLANS, à partir de 0)
        python3 edit_v3.py apercu <dossier> 1.2 3.4 ...   images isolées"""
import sys,math,time
from multiprocessing import Pool
from effets import *
from effets import _y,_fz
DUREE=14.237; NF=int(DUREE*FPS); exp=math.exp
# ---------- événements mesurés dans le son (secondes, force) ----------
COUPS=[(1.135,1.5),(2.772,1.7),(3.043,.95),(3.316,1.15),(3.862,.85),(4.406,.85),(4.952,.9),(5.500,1.25),(6.046,.8),(6.589,.85),(7.134,.95),(7.682,1.2),(8.227,.85),(8.770,.85),(9.316,.95),(9.864,1.2),(10.408,.9),(11.770,2.),(12.045,1.),(12.591,1.1),(13.134,.95),(13.679,1.1)]
NOTES=[(3.590,.6),(4.136,.6),(4.589,.5),(4.683,.5),(4.863,.5),(5.226,.5),(5.773,.45),(6.319,.45),(6.772,.5),(6.864,.5),(7.044,.5),(7.407,.55),(7.954,.55),(8.500,.55),(8.953,.5),(9.047,.5),(9.227,.5),(9.590,.55),(10.136,.55),(10.681,.55),(10.953,.5),(12.318,.55),(12.864,.55),(13.317,.5),(13.410,.5),(13.591,.5)]
def pouls(t,ev,tau): return sum(f*exp(-(t-a)/tau) for a,f in ev if 0<=t-a<7*tau)
def bosse(t,ev,tau): return sum(f*exp(-(t-a)/tau)*(1-exp(-(t-a)/.007)) for a,f in ev if 0<=t-a<7*tau)
def temps_scene(t): return .42*t+sum(.034*f*(1-exp(-(t-a)/.12)) for a,f in COUPS if t>a)*6      # pluie et étincelles : rafale sur le temps, ralenti ensuite

BLEU,CYAN,VIO,ROSE,OR=coul('2a5cff'),coul('7fe4ff'),coul('7a22ff'),coul('e07bff'),coul('ffb347')
class Plan:
    def __init__(s,t0,t1,nom,a,b,**k):
        s.t0,s.t1,s.nom,s.a,s.b=t0,t1,nom,a,b; s.ease='lin'; s.ref=None; s.par=.5; s.dec=(0,0); s.entre={}; s.te=.24; s.sort={}; s.ts=.10; s.flou=0.; s.etal='bleu'; s.etal2=None; s.mel=0.
        s.aura=None; s.rayons=None; s.grains=(1.,CYAN); s.pluie=0; s.eclair=0; s.yeux=1.; s.lignes=0; s.onde=None; s.vig=.55; s.secousse=1.; s.halo=1.; s.expo=1.; s.bg=1.; s.sp=None; s.foyer=None; s.dose=0.; s.__dict__.update(k)
        s.ref=s.ref or tuple((x+y)/2 for x,y in zip(a[:2],b[:2]))+(math.sqrt(a[2]*b[2]),)
def ease(n,u):
    if n=='lin': return u
    u=min(1,max(0,u)); return {'sortie':1-(1-u)**4.2,'douce':u*u*(3-2*u),'fond':.72*(1-(1-u)**5)+.28*u}[n]
PALIERS=[(1.43,.13),(1.80,.17),(2.35,.15)]                              # les trois phrases de la montée
def montee(t):
    p=.10*max(0,t-1.135); p+=sum(v*(1-exp(-(t-q)/.075)) for q,v in PALIERS if t>q); u=min(1,max(0,(t-2.49)/.165)); return p+(1.02-p)*u**2.6
def camera(P,t):
    p=P.ease(t) if callable(P.ease) else ease(P.ease,(t-P.t0)/(P.t1-P.t0)); a,b=P.a,P.b; cx,cy=a[0]+(b[0]-a[0])*p,a[1]+(b[1]-a[1])*p; w=exp(math.log(a[2])+(math.log(b[2])-math.log(a[2]))*p); th=a[3]+(b[3]-a[3])*p; ox=oy=0.; z=1.
    for D,g in((P.entre,(1-min(1,max(0,(t-P.t0)/P.te)))**4),(P.sort,min(1,max(0,(t-P.t1+P.ts)/P.ts))**3)):
        ox+=D.get('x',0)*W*g; oy+=D.get('y',0)*H*g; z*=exp(D.get('z',0)*g); th+=D.get('r',0)*g
    z*=1+.048*bosse(t,COUPS,.10)*P.secousse+.026*bosse(t,NOTES,.085)*P.secousse
    for i,(q,f) in enumerate(COUPS):
        d=t-q
        if 0<=d<.7: s=f*exp(-d/.115)*P.secousse; ox+=19*s*math.sin(59*d+i*2.1); oy+=25*s*math.sin(51*d+i*1.3+1.2); th+=.75*s*math.sin(44*d+i*3.7)
    ox+=3.4*math.sin(t*2.3+1)+1.8*math.sin(t*4.1); oy+=4.2*math.sin(t*1.9)+1.7*math.sin(t*3.6+2); th+=.20*math.sin(t*1.6)
    return cx,cy,W/w*z,th,ox,oy
def mats(P,t,ech=1.,tf=4,tb=4):
    cx,cy,k,th,ox,oy=camera(P,t); r=P.ref; q=2*(t-P.t0)/(P.t1-P.t0)-1; rel=min(1.32,max(.70,(k*r[2]/W)**-.40)); bx=r[0]+(cx-r[0])*P.par-P.dec[0]*q; by=r[1]+(cy-r[1])*P.par-P.dec[1]*q
    return matrice(cx,cy,k,th,ox,oy,ech,tf),matrice(bx,by,k*rel,th,ox,oy,ech,tb)
COINS=[(0,0),(W,0),(0,H),(W,H),(W/2,H/2)]
def couches(P,t,sc,rapide=False):
    sh=.85/FPS; m0,m1=mats(P,t-sh/2,1,1,1)[0],mats(P,t+sh/2,1,1,1)[0]; mm=inv(mats(P,t,1,1,1)[0]); d=0
    for c in COINS: p=pt(mm,*c); a,b=pt(m0,*p),pt(m1,*p); d=max(d,math.hypot(a[0]-b[0],a[1]-b[1]))
    plein=d<34 and not rapide; e=1. if plein else .5; w,h=int(W*e),int(H*e); n=1 if d<1.6 else int(min(30,max(2,math.ceil(d/(4.5 if plein else 9)))))
    k=np.hypot(*mats(P,t,1,1,1)[0][0,:2]); tx=4 if k*e/4>.52 else 2; fl=cv2.INTER_CUBIC if n==1 and k*e/tx>1.1 else cv2.INTER_LINEAR; B=F=A=0
    for j in range(n):
        tj=t+sh*((j+.5)/n-.5); mf,mb=mats(P,tj,e,tx,tx); f=cv2.warpAffine(sc.fg[tx],mf,(w,h),flags=fl,borderMode=cv2.BORDER_REFLECT)
        if P.flou<1: b=cv2.warpAffine(sc.bg[tx],mb,(w,h),flags=1,borderMode=cv2.BORDER_REFLECT)
        if P.flou>0:
            c=cv2.warpAffine(sc.fl,mats(P,tj,e,tx,2)[1],(w,h),flags=1,borderMode=cv2.BORDER_REFLECT); b=c if P.flou>=1 else cv2.addWeighted(b,1-P.flou,c,P.flou,0)
        a=np.clip(f[...,3:],0,1); B=B+b*(1-a); F=F+f[...,:3]; A=A+a
    if n>1: B/=n; F/=n; A/=n
    if not plein: B,F,A=(cv2.resize(v,(W,H),interpolation=cv2.INTER_LINEAR) for v in(B,F,A)); A=A[...,None]
    return B*P.bg,np.maximum(F,0),A,d
GR={'poudre':Grains(150,21,(.5,2.6),(10,-70),24,(1.,2.7)),'braise':Grains(170,22,(.5,2.4),(26,-170),40,(1.2,3.2)),'neige':Grains(170,23,(.45,2.6),(-16,90),30,(1.2,3.0))}; AV=Averse(230,31)
class Etat:
    def __init__(s): s.aura=Aura()
gqy,gqx=np.mgrid[0:qh,0:qw].astype(f32)
def avancer(P,t,et,sc):
    fo,vi,ca,cb=P.aura; M=mats(P,t,1/3,1,1)[0]; k=pouls(t,COUPS,.16); et.aura.pas(cv2.warpAffine(sc.a1,M,(aw,ah),flags=1,borderMode=cv2.BORDER_CONSTANT),M,t,(fo(t) if callable(fo) else fo)*(.95+1.*k),vi*(.7+.9*k))
def foyer(sc,Mf,k,t,mi,kk):
    """Lumière dirigée : claire autour des yeux, sombre ailleurs, vacillante comme éclairée par l'aura."""
    x,y,R,m=sc.foyer; m=m if mi is None else mi; X,Y=pt(Mf,x,y); d=((gqx*4-X)**2+((gqy*4-Y)*.86)**2)/(R*k)**2; e=m+(1-m)*np.exp(-d*1.25)*(1.06+.10*kk); e*=.80+.42*fen(NUAGE,-t*40,t*150,qw,qh); return cv2.resize(e,(W,H),interpolation=cv2.INTER_LINEAR)
def rendre(P,t,et,rapide=False,trans=None):
    """Image linéaire d'un plan. trans(t,F,A) : remplace le personnage (silhouette-fenêtre)."""
    sc=SC[P.nom]; B,F,A,dep=couches(P,t,sc,rapide); cam=camera(P,t); Mf,Mb=mats(P,t,1,1,1); kk,kn=pouls(t,COUPS,.11),pouls(t,NOTES,.09); F=F*foyer(sc,Mf,cam[2],t,P.foyer,kk)[...,None]; u=(t-P.t0)/(P.t1-P.t0); AR=np.zeros((dh,dw,3),f32); AV_=np.zeros((dh,dw,3),f32)
    if P.aura: avancer(P,t,et,sc); AR+=et.aura.image(t,P.aura[2],P.aura[3])
    if P.rayons:
        I,c,l=P.rayons; I=I(t) if callable(I) else I; lx,ly=pt(Mb,*sc.lum); aq=cv2.resize(A,(qw,qh),interpolation=cv2.INTER_AREA); bq=lum(cv2.resize(B,(qw,qh),interpolation=cv2.INTER_AREA)); g=np.exp(-((gqx-lx/4)**2+(gqy-ly/4)**2)/(2*62.**2))
        R=rayons((np.minimum(bq,1.2)*.55+g*.75)*(1-aq)*(.55+.9*fen(NUAGE,t*26,t*13,qw,qh)),lx/4,ly/4,l)*I*(.8+.5*kk); R=cv2.resize(R,(dw,dh),interpolation=cv2.INTER_LINEAR)[...,None]*c; AR+=R; AV_+=R*.24
    st=temps_scene(t); dst=(temps_scene(t+.4/FPS)-temps_scene(t-.4/FPS)); r=P.ref; rel=lambda q:(lambda c:(c[2]*r[2]/W,c[4],c[5],c[3]))(camera(P,q)); c0,c1=rel(t-.4/FPS),rel(t+.4/FPS)
    if P.grains:
        I,c=P.grains[:2]; g=GR[P.grains[2] if len(P.grains)>2 else 'poudre']; ne,fl=np.zeros((dh,dw),np.uint8),np.zeros((dh,dw),np.uint8); g.dessine(ne,fl,st,dst,c0,c1,I*(.8+.5*kk),t); n=ne.astype(f32)/255; q=cv2.GaussianBlur(cv2.resize(ne,(qw,qh),interpolation=cv2.INTER_AREA).astype(f32)/255,(0,0),3)
        AV_+=(n*n*1.5+cv2.resize(q,(dw,dh))*1.3+cv2.GaussianBlur(fl,(0,0),6).astype(f32)/255*.55)[...,None]*c+(n*n*n*.7)[...,None]
    if P.pluie:
        ne,fl=np.zeros((dh,dw),np.uint8),np.zeros((dh,dw),np.uint8); AV.dessine(ne,fl,st*.62,dst*.62,c0,c1,P.pluie); AV_+=(ne.astype(f32)/255*.34+cv2.GaussianBlur(fl,(0,0),2.2).astype(f32)/255*.22)[...,None]*coul('cfe2ff')
    if P.eclair:
        I=P.eclair(t) if callable(P.eclair) else P.eclair
        if I>.03:
            b=np.zeros((dh,dw),np.uint8); s=int(t*24); p,q=(np.array(pt(Mb,*v))/2 for v in((158,262),(352,74)))
            for i in range(3): eclair(b,p+np.random.default_rng(s*7+i).normal(0,14,2),q+np.random.default_rng(s*7+i+3).normal(0,14,2),s*31+i,.13,2 if i==0 else 1,4,255 if i==0 else 170)
            L=b.astype(f32)/255; G=cv2.GaussianBlur(L,(0,0),16)[...,None]*CYAN*I; AR+=(L*1.9+cv2.GaussianBlur(L,(0,0),4)*2.4)[...,None]*CYAN*I+G*3+(L*I*1.2)[...,None]; AV_+=G*.8
    if P.yeux:
        I=P.yeux(t) if callable(P.yeux) else P.yeux; vac=.90+.10*math.sin(t*71)+.06*math.sin(t*113); k=cam[2]
        for x,y,ta,an in sc.yeux:
            X,Y=pt(Mf,x,y)
            if -300<X<W+300 and -300<Y<H+300: poser(AV_,X,Y,ta*min(2.6,.34*k**.62)*(1+.22*kk+.18*kn),cam[3]*.6,sc.cy,I*vac*(.42+.62*kk+.42*kn))
    if P.lignes:
        I=P.lignes(t) if callable(P.lignes) else P.lignes
        if I>.02: d=t-(2.47 if P.sp=='souffle' else P.t0); AV_+=(lignes(int(P.t0*10),dw/2,dh*.42,205+1500*d,130)*I)[...,None]*coul('dfeaff')
    up=lambda v:cv2.resize(v,(W,H),interpolation=cv2.INTER_LINEAR); D=up(AR); x=B+D*(1-A); aq=cv2.resize(A,(qw,qh),interpolation=cv2.INTER_AREA); lw=cv2.GaussianBlur(cv2.resize(x,(qw,qh),interpolation=cv2.INTER_AREA),(0,0),5)*((1-cv2.GaussianBlur(aq,(0,0),4.5))*.95)[...,None]
    if trans is not None: F=trans(t)*A
    x=x+F+up(lw)*A+up(AV_)
    for q,(X,Y),c,fo in(P.onde or []):
        d=t-q
        if 0<=d<.55: X,Y=(X,Y) if X>=0 else pt(Mf,*sc.foyer[:2]); gr=fo>=100; x,e=onde(x,X,Y,(90 if gr else 250)+2900*d**.72,(70 if gr else 46)+(240 if gr else 130)*d,fo*(1 if gr else .42)*exp(-d/.15)); x+=(e*(.16 if gr else .06)*exp(-d/.09))[...,None]*c
    return x,dict(cam=cam,A=A,dep=dep,Mf=Mf)

# ---------- découpage ----------
ONDE=lambda q,c,f=95:[(q,(-1,-1),c,f)]
mont=lambda t:.10+sum(v*(1+1.4*exp(-(t-q)/.10)) for q,v in((1.43,.55),(1.80,.6),(2.35,.7)) if t>q)     # l'aura s'allume par paliers
phrase=lambda t,a,b:a+sum(b*(.45+.9*exp(-(t-q)/.14)) for q in(1.43,1.80,2.35,2.50) if t>q)
PLANS=[
 # entrée : trois regards raccordés au même endroit, un par à-coup
 Plan(0,.300,'pluie',(306,221,136,0),(306,221,122,0),etal='nuit',yeux=1.15,grains=(.5,CYAN),vig=.85,secousse=0,sp='ouverture'),
 Plan(.300,.592,'violet',(171,181,166,-4),(171,181,148,-4),etal='nuit',etal2='violet',mel=.55,yeux=1.1,grains=(.5,ROSE),vig=.85,secousse=0,sp='ouverture'),
 Plan(.592,1.127,'regard',(157,165,190,24),(157,165,168,24),etal='nuit',yeux=1.2,grains=(.5,CYAN),vig=.85,secousse=0,sp='ouverture'),
 # la basse : plan large, montée
 Plan(1.127,2.772,'marche',(170,240,306,-1.5),(169,117,70,2),ease=montee,ref=(170,236,300),par=.55,dec=(4,0),entre={'z':1.0},te=.30,flou=.25,etal='nuit',etal2='bleu',mel=.5,aura=(mont,3.4,BLEU*.8,CYAN),rayons=(lambda t:phrase(t,.40,.34),coul('6fa8ff'),.62),grains=(1.1,CYAN),onde=ONDE(1.135,BLEU)+ONDE(1.43,BLEU,70)+ONDE(1.80,BLEU,70)+ONDE(2.35,CYAN,80),yeux=lambda t:phrase(t,.25,.75),vig=.7,lignes=lambda t:.9*max(0,(t-2.47)/.18)**1.5 if t<2.66 else 0,sp='souffle'),
 # DROP
 Plan(2.772,3.316,'pluie',(309,224,92,7),(336,280,336,0),ease='sortie',ref=(336,280,336),sort={'x':-.66},ts=.09,pluie=1.,rayons=(.55,coul('5f9bff'),.5),onde=ONDE(2.772,CYAN,130)+ONDE(3.043,BLEU,60),yeux=1.6,lignes=lambda t:1.1*exp(-(t-2.772)/.10),expo=1.05),
 # mesure 1
 Plan(3.316,3.862,'portrait',(172,246,300,1.5),(166,254,272,-1),entre={'x':.66,'r':5},sort={'y':-.55},ts=.09,dec=(3,0),aura=(.7,2.6,BLEU*.7,CYAN),rayons=(.5,coul('4f8dff'),.55),grains=(1.2,CYAN),yeux=1.3),
 Plan(3.862,4.406,'dague',(232,254,282,-3),(246,222,244,1),entre={'y':.55,'r':-4},sort={'z':.95},ts=.10,dec=(4,3),flou=.2,aura=(.55,2.6,BLEU*.6,CYAN),rayons=(.26,coul('5fb4ff'),.5),eclair=lambda t:.30+1.0*exp(-(t-3.862)/.10)+1.2*(exp(-(t-4.136)/.12) if t>=4.136 else 0),grains=(1.1,CYAN),yeux=.8),
 Plan(4.406,4.589,'regard',(222,203,262,0),(222,203,248,0),entre={'z':-.42},te=.16,yeux=1.4,grains=(.8,CYAN)),
 Plan(4.589,4.683,'violet',(209,205,154,-4.4),(209,205,149,-4.4),yeux=1.3,etal2='violet',mel=.6,grains=(.8,ROSE)),
 Plan(4.683,4.863,'portrait',(171,221,160,-8.5),(171,221,152,-8.5),yeux=1.4,grains=(.8,CYAN)),
 Plan(4.863,4.952,'pluie',(353,258,190,-9.6),(353,258,184,-9.6),yeux=1.3,pluie=.8,sort={'r':-9,'z':.35},ts=.06,grains=(.8,CYAN)),
 Plan(4.952,5.500,'marche',(188,196,214,4),(158,190,196,-3),entre={'r':16,'z':.5},ref=(172,196,204),par=.35,dec=(7,0),flou=.35,aura=(1.,3.4,BLEU*.8,CYAN),rayons=(.75,coul('6fa8ff'),.6),grains=(1.3,CYAN),yeux=1.2,sp='fenetre'),
 # mesure 2
 Plan(5.500,6.046,'chut',(296,266,300,0),(296,260,264,0),ease='fond',par=.7,etal='bleu',etal2='indigo',mel=.35,aura=(.5,2.0,coul('2438ff')*.8,coul('8f9dff')),rayons=(.55,coul('4a6bff'),.6),grains=(1.5,coul('cfe0ff'),'neige'),onde=ONDE(5.500,BLEU,100)),
 Plan(6.046,6.589,'chut',(297,262,196,-5),(297,262,176,-1.5),ease='fond',par=.7,entre={'z':-.30,'r':4},te=.20,etal='bleu',etal2='indigo',mel=.6,aura=(.5,2.0,coul('2438ff')*.8,coul('8f9dff')),rayons=(.5,coul('4a6bff'),.6),grains=(1.5,coul('cfe0ff'),'neige'),yeux=lambda t:1.2+1.6*exp(-(t-6.046)/.13)),
 Plan(6.589,7.134,'chut',(297,262,176,-1.5),(297,262,166,0),par=.7,etal='indigo',grains=(1.,coul('cfe0ff'),'neige'),yeux=.6,bg=.5,expo=.5,sp='triptyque'),
 Plan(7.134,7.682,'violet',(206,214,206,0),(205,206,186,-1.5),entre={'z':.42},sort={'x':.66},ts=.09,par=.4,etal='indigo',etal2='violet',mel=.6,aura=(.9,3.0,VIO*.8,ROSE),rayons=(.6,coul('8a4dff'),.6),grains=(1.3,ROSE),yeux=1.3,onde=ONDE(7.134,VIO,80)),
 # mesure 3
 Plan(7.682,8.227,'regard',(222,214,250,-2),(222,204,214,1.5),entre={'x':-.66,'r':-5},sort={'y':.55},ts=.09,etal='indigo',aura=(1.0,3.0,coul('2f3cff')*.8,coul('88b4ff')),rayons=(.6,coul('5a6dff'),.6),grains=(1.2,CYAN),yeux=1.4,onde=ONDE(7.682,BLEU,70)),
 Plan(8.227,8.770,'dague',(214,196,214,5),(236,172,184,-1),entre={'y':-.55,'r':4},sort={'z':.95},ts=.10,dec=(5,4),flou=.25,etal='indigo',etal2='violet',mel=.45,aura=(.6,2.6,VIO*.7,CYAN),rayons=(.28,coul('7f8bff'),.5),eclair=lambda t:.35+1.1*exp(-(t-8.227)/.10)+1.3*(exp(-(t-8.5)/.12) if t>=8.5 else 0),grains=(1.1,CYAN),yeux=.8),
 Plan(8.770,8.953,'pluie',(338,272,330,0),(337,268,316,0),entre={'z':-.42},te=.16,pluie=1.,etal='violet',yeux=1.2,rayons=(.4,coul('8f7bff'),.5)),
 Plan(8.953,9.047,'pluie',(328,250,214,-3),(327,249,208,-3),entre={'z':-.25},te=.08,pluie=1.,etal='violet',yeux=1.3),
 Plan(9.047,9.227,'pluie',(316,234,144,4),(315,233,134,4),entre={'z':-.25},te=.09,pluie=1.,etal='violet',yeux=1.4),
 Plan(9.227,9.316,'pluie',(307,223,96,-2),(306,222,86,-2),entre={'z':-.25},te=.08,pluie=1.,etal='violet',yeux=1.6,sort={'z':.5},ts=.05),
 Plan(9.316,9.864,'portrait',(170,250,304,-3),(168,240,268,2),entre={'z':1.55,'r':-8},te=.30,sort={'r':14,'z':-.35},ts=.09,dec=(3,0),etal='violet',aura=(.9,3.,VIO*.8,ROSE),rayons=(.6,coul('7a5cff'),.6),grains=(1.3,ROSE),yeux=1.4),
 # mesure 4, coupée net
 Plan(9.864,10.408,'marche',(174,268,306,-7),(166,236,256,-3),entre={'r':-16,'z':.4},sort={'x':-.66},ts=.09,ref=(170,250,290),par=.4,dec=(7,2),flou=.2,etal='violet',aura=(1.3,3.8,VIO*.9,ROSE),rayons=(.9,coul('8a5cff'),.62),grains=(1.4,ROSE),onde=ONDE(9.864,VIO,80)),
 Plan(10.408,10.953,'chut',(296,262,214,3),(296,262,172,0),entre={'x':.66},par=.7,etal='violet',aura=(.6,2.4,VIO*.8,ROSE),rayons=(.5,coul('7a5cff'),.6),grains=(1.3,ROSE,'neige'),yeux=1.5),
 Plan(10.953,11.500,'or',(206,252,282,0),(206,238,260,0),par=.5,flou=.4,secousse=.25,etal='or',rayons=(.34,coul('ff9d2e'),.62),grains=(1.7,OR,'braise'),yeux=.6,sp='silence',vig=.72,bg=.42,expo=.95),
 # réveil des ombres, second drop
 Plan(11.500,11.770,'ombres',(250,300,338,0),(250,290,322,0),secousse=.3,etal='violet',yeux=0,grains=(.6,ROSE),sp='reveil',vig=.6),
 Plan(11.770,12.591,'ombres',(250,301,341,0),(249,270,302,0),ease='fond',par=.55,entre={'z':1.15},te=.30,etal='violet',etal2='magenta',mel=.6,aura=(1.5,4.0,VIO,ROSE),rayons=(.95,coul('b05cff'),.62),grains=(1.7,ROSE),yeux=1.3,onde=ONDE(11.770,ROSE,150)+ONDE(12.045,VIO,70),lignes=lambda t:1.2*exp(-(t-11.77)/.12),expo=1.05,sp='fenetre'),
 # mesure 5
 Plan(12.591,13.134,'or',(206,246,272,-2),(206,228,226,1.5),ease='fond',sort={'z':.95},ts=.10,par=.5,etal='magenta',dose=.50,bg=.34,aura=(lambda t:0. if t<12.585 else 2.3,3.8,VIO,ROSE),rayons=(lambda t:0. if t<12.585 else .85,coul('a04cff'),.62),grains=(1.8,ROSE,'braise'),yeux=1.9,onde=ONDE(12.591,ROSE,70)),
 Plan(13.134,13.317,'ombres',(404,205,196,0),(404,203,182,0),entre={'z':-.42},te=.16,etal='magenta',yeux=1.2,grains=(1.,ROSE)),
 Plan(13.317,13.410,'ombres',(98,150,176,0),(98,149,170,0),etal='magenta',yeux=1.2,grains=(1.,ROSE)),
 Plan(13.410,13.591,'pluie',(353,258,196,-9.6),(353,258,184,-9.6),etal='magenta',yeux=1.5,pluie=.8,grains=(1.,ROSE)),
 Plan(13.591,13.679,'regard',(222,203,256,0),(222,203,250,0),etal='magenta',yeux=1.5,grains=(1.,ROSE)),
 Plan(13.679,14.30,'violet',(200,200,214,0),(171,181,150,-4),ease='fond',par=.4,entre={'z':.8},te=.26,etal='magenta',aura=(1.,3.,VIO*.9,ROSE),rayons=(.7,coul('a05cff'),.6),grains=(1.3,ROSE),yeux=1.5,onde=ONDE(13.679,ROSE,80),sp='fermeture')]
SC={}
def charger():
    for n in sorted({p.nom for p in PLANS}): SC[n]=Scene(n)

# ---------- séquences spéciales ----------
def suivant(P): return PLANS[PLANS.index(P)+1]
PAN=[ # triptyque : arrivée, image, cadrage, polygone (px écran), sens
 (6.589,Plan(6.589,7.134,'pluie',(306,224,252,0),(306,224,226,0),etal='indigo',pluie=.7,yeux=1.3,grains=None),[(-40,-40),(424,-40),(322,1960),(-40,1960)],-1,(-368,-60)),
 (6.772,Plan(6.589,7.134,'violet',(200,196,226,0),(203,205,196,0),etal='violet',yeux=1.3,grains=None),[(432,-40),(784,-40),(682,1960),(330,1960)],1,(16,-60)),
 (6.864,Plan(6.589,7.134,'portrait',(170,206,250,0),(170,206,226,0),etal='indigo',yeux=1.3,grains=None),[(792,-40),(1120,-40),(1120,1960),(690,1960)],-1,(384,-60))]
def triptyque(P,t,et):
    x,i=rendre(P,t,et,rapide=True); x*=.35
    for q,p,pol,s,(cx,cy) in PAN:
        if t<q-.045: continue
        e=1-min(1,max(0,(t-q+.045)/.20)); dy=s*H*1.05*e**3.5; fin=min(1,max(0,(t-7.030)/.10))**2.2; mil=cx==16; ox=cx*(1-fin) if mil else cx+np.sign(cx)*620*fin; oy=cy*(1-fin) if mil else cy
        m=np.zeros((dh,dw),np.uint8); Q=np.array(pol,np.float64)
        if mil: Q[[0,3],0]-=560*fin; Q[[1,2],0]+=520*fin
        else: Q[:,0]+=np.sign(cx)*600*fin
        Q[:,1]+=dy; Q32=np.int32(Q*4); cv2.fillPoly(m,[Q32],255,cv2.LINE_AA,3); m=cv2.resize(m,(W,H)).astype(f32)[...,None]/255
        y,_=rendre(p,t,et,rapide=e>.15); y=cv2.warpAffine(y,f32([[1,0,ox],[0,1,oy+dy]]),(W,H),flags=1,borderMode=cv2.BORDER_REFLECT); x=x*(1-m)+y*m*(1+.8*exp(-max(0,t-q)/.05))
        l=np.zeros((dh,dw),np.uint8); cv2.polylines(l,[Q32],True,255,2,cv2.LINE_AA,3); l=l.astype(f32)/255; x+=cv2.resize(l*1.1+cv2.GaussianBlur(l,(0,0),5)*1.6,(W,H))[...,None]*coul('b9b4ff')
    return x,i
def fenetre(P,t,et):
    """Fin du plan : la silhouette devient une fenêtre sur le plan suivant, puis la caméra la traverse."""
    N=suivant(P); d=.26 if P.nom=='marche' else .235; s=(t-(P.t1-d))/d
    if s<=0: return rendre(P,t,et)
    k=min(1,s); Z=Plan(P.t0,P.t1,P.nom,P.a,P.b,**{q:v for q,v in P.__dict__.items() if q not in('t0','t1','nom','a','b','sort','ts')}); cible=(171,250) if P.nom=='marche' else (250,330); g=k**3.3
    if not hasattr(et,'n'): et.n=Etat()
    a,b=P.a,P.b; p=ease(P.ease,(t-P.t0)/(P.t1-P.t0)); cx,cy=a[0]+(b[0]-a[0])*p,a[1]+(b[1]-a[1])*p; w=exp(math.log(a[2])+(math.log(b[2])-math.log(a[2]))*p); f=(cx+(cible[0]-cx)*min(1,g*1.7),cy+(cible[1]-cy)*min(1,g*1.7),w*exp(-g*1.85),b[3])
    Z.sort={}; Z.ref=P.ref; o=min(1,k*3.2)
    vit=1.85*3.3*k**2.3/d/FPS; Z.a=(f[0],f[1],f[2]*exp(vit*(t-P.t0)*FPS),f[3]); Z.b=(f[0],f[1],f[2]*exp(-vit*(P.t1-t)*FPS),f[3])      # même vitesse : flou de zoom correct
    y,_=rendre(N,t,et.n)
    x,i=rendre(Z,t,et,trans=lambda q:y); A=i['A']; aq=cv2.resize(A,(qw,qh),interpolation=cv2.INTER_AREA); bord=cv2.resize(cv2.GaussianBlur(aq,(0,0),1.3)*(1-aq)*3+cv2.GaussianBlur(aq,(0,0),5)*(1-aq)*1.2,(W,H))[...,None]
    if N.nom=='or': i['masque']=A*o                              # vu à travers la silhouette, le plan suivant garde son or
    x0,_=rendre(P,t,et) if o<1 else (x,0); x=x0*(1-o)+x*o; return x+bord*(BLEU*1.4+.25 if P.nom=='marche' else ROSE*1.4+.25)*o*(1-k**3),i
def reveil(P,t,et):
    """Noir ; un trait de lumière descend avec le balayage du son et allume les ombres."""
    x,i=rendre(P,t,et); d=t-P.t0; y=H*(-.05+1.15*(1-(1-min(1,d/.15))**1.8)); l=lum(x); e=rampe(.10,.42,l)[...,None]; vu=rampe(-10,60,y-_y)[...,None]; tr=np.exp(-np.abs(_y-y)/5)+.35*np.exp(-np.abs(_y-y)/60)
    et_=.30+.9*exp(-max(0,d-.05)/.09); x=x*e*vu*et_*1.6+(tr*(1.6 if d<.16 else 1.6*exp(-(d-.16)/.02)))[...,None]*coul('d9a8ff')
    b=np.zeros((dh,dw,3),f32)
    for j,(q,s) in enumerate(((.05,SC['ombres'].yeux[3]),(.09,SC['ombres'].yeux[1]),(.10,SC['ombres'].yeux[2]),(.18,SC['ombres'].yeux[0]))):
        if d>q: X,Y=pt(i['Mf'],*s[:2]); poser(b,X,Y,s[2]*(.9+.5*exp(-(d-q)/.05)),0,SC['ombres'].cy,.55+1.3*exp(-(d-q)/.05))
    return x+cv2.resize(b,(W,H)),i
def niveau(t):
    for a,b,c in((0,.232,.024),(.305,.500,.026),(.596,.872,.055)):
        if t<b: return 1.
        if t<(.300 if a==0 else .592 if a<.4 else 1.127): return exp(-(t-b)/c)
    return 1.
FLASH=[(5.500,.05),(7.682,.035),(9.864,.04),(11.815,.07),(12.591,.04)]
def image(P,t,et):
    f=dict(ouverture=rendre,fenetre=fenetre,triptyque=triptyque,reveil=reveil).get(P.sp,rendre); x,i=f(P,t,et); expo=P.expo*1.14*(1+.10*pouls(t,COUPS,.09)); etal2,mel=P.etal2,P.mel
    if P.sp=='ouverture':
        n=niveau(t); x*=n
        if n<.98:                                                 # l'oeil reste allumé un instant dans le noir
            b=np.zeros((dh,dw,3),f32); sc=SC[P.nom]; X,Y=pt(i['Mf'],*sc.yeux[0][:2]); m=n**.38; poser(b,X,Y,2.1*(.55+.45*m),0,sc.cy,.9*m*(1-n)); x+=cv2.resize(b,(W,H))
    if P.sp=='silence': d=t-P.t0; x*=1+.22*exp(-d/.06); s=rampe(.36,.545,d); x*=(1-.94*s)
    if P.sp=='fermeture':
        n=1. if t<13.93 else exp(-(t-13.93)/.075); x*=n
        if n<.98: b=np.zeros((dh,dw,3),f32); sc=SC[P.nom]; X,Y=pt(i['Mf'],*sc.yeux[0][:2]); m=n**.38; poser(b,X,Y,2.1*(.55+.45*m),0,sc.cy,.9*m*(1-n)); x+=cv2.resize(b,(W,H))
    if P.sp=='souffle' and t>2.645:                                # silence avant le drop : noir, seuls les yeux restent
        n=exp(-(t-2.645)/.012); x=x*n; b=np.zeros((dh,dw,3),f32); m=1-n; g=1.25*exp(-(t-2.645)/.16)
        for sx in(-1,1): poser(b,W/2+sx*122,H*.455,1.05+.5*exp(-(t-2.645)/.03),0,coul('9fd8ff'),g*m)
        x+=cv2.resize(b,(W,H))
    x0=x
    for q,v in FLASH:
        if 0<=t-q<.3: x+=v*exp(-(t-q)/.045)*(coul('cfe0ff') if q<7 else coul('e2c8ff'))
    ab=1.1+7.5*pouls(t,COUPS,.075)*P.secousse+3*pouls(t,NOTES,.05)*P.secousse+(9*exp(-(t-2.772)/.09) if t>=2.772 and t<3.3 else 0)+(10*exp(-(t-11.77)/.10) if 11.77<=t<12.4 else 0)
    if 'masque' in i: etal2,mel='or',i['masque']
    for q in GLITCH:
        if 0<=t-q<2.2/FPS: x=bandes(x,int(q*1000)+int((t-q)*FPS),1-.45*(t-q)*FPS)
    d=finition(x,t,P.etal,etal2,mel,halo=P.halo,aberr=ab,vig=P.vig,expo=expo,dose=P.dose+(SC[P.nom].dose if P.etal!='or' else 0.))
    for q,cl,cs in((2.772,'eef5ff','1c4fd6'),(11.770,'f6e6ff','6a1fd0')):     # trois images d'impact : encre et lignes de vitesse
        j=int(round((t-q)*FPS-.3))
        if 0<=t-q and j<3:
            l=lum(cv2.resize(x0,(dw,dh),interpolation=cv2.INTER_AREA)); s=np.quantile(l[::6,::6],.66); m=cv2.resize(rampe(s*.82,s*1.18,l).astype(f32),(W,H),interpolation=cv2.INTER_CUBIC); L=cv2.resize(lignes(int(q*10),dw/2,dh*.42,205+16*j,150,1.5),(W,H)); m=clip01(np.maximum(m,L))
            a,b=coul('05040c'),coul(cs if j==0 else cl); d=((a+(b-a)*m[...,None])*255).astype(np.uint8); z=d[_fz].astype(f32)/255; d[_fz]=((z*(1-.55*FO)*(1-.5*FI)+.5*FI)*255).astype(np.uint8)
    return d
GLITCH=[4.406,4.589,4.683,4.863,8.953,9.047,9.227,13.134,13.317,13.410,13.591]
def bandes(x,seed,f):
    """Bandes horizontales décalées pendant deux images."""
    r=np.random.default_rng(seed); x=x.copy(); y=0
    while y<H:
        h=int(r.integers(24,240))
        if r.random()<.46: d=int(r.normal(0,62)*f); b=np.roll(x[y:y+h],d,1); b[...,2]=np.roll(b[...,2],int(16*f),1); b[...,0]=np.roll(b[...,0],-int(16*f),1); x[y:y+h]=b
        y+=h
    return x
def plan_de(t):
    for p in PLANS:
        if p.t0<=t<p.t1: return p
    return PLANS[-1]
def suite(f0,f1,sortie):
    """Rend les images f0..f1 ; reprend la simulation au début du plan si besoin."""
    et=None; cur=None
    for n in range(f0,f1):
        t=(n+.5)/FPS; P=plan_de(t)
        if P is not cur:
            cur=P; et=Etat()
            if P.aura:
                m=int(math.ceil(P.t0*FPS-.5)); deb=max(m-14,n-70)          # l'aura existe déjà quand le plan arrive
                for q in range(deb,n): avancer(P,(q+.5)/FPS,et,SC[P.nom])
        sortie(n,image(P,t,et))
if __name__=='__main__':
    charger()
    if len(sys.argv)>1 and sys.argv[1]=='apercu':
        os.makedirs(sys.argv[2],exist_ok=True)
        for a in sys.argv[3:]: n=int(float(a)*FPS); suite(n,n+1,lambda i,d:cv2.imwrite(f'{sys.argv[2]}/f_{i:04d}.jpg',d,[1,93]))
        sys.exit()
    os.makedirs(ICI+'/sortie',exist_ok=True); O=ICI+'/sortie'
    def bloc(a):
        q,f0,f1=a; p=subprocess.Popen(f'ffmpeg -nostdin -v error -y -f rawvideo -pix_fmt bgr24 -s {W}x{H} -r {FPS} -i pipe:0 -c:v libx264 -threads 1 -preset ultrafast -crf 6 -pix_fmt yuv420p {O}/_{q}.mp4'.replace('-nostdin ','').split(),stdin=subprocess.PIPE)
        suite(f0,f1,lambda i,d:p.stdin.write(d.tobytes())); p.stdin.close(); assert p.wait()==0; print(q,flush=True); return q
    B=[]; refaire=set(map(int,sys.argv[2:])) if len(sys.argv)>1 and sys.argv[1]=='plans' else None
    for k,p in enumerate(PLANS):
        a,b=max(0,math.ceil(p.t0*FPS-.5)),min(NF,math.ceil(p.t1*FPS-.5)); n=max(1,round((b-a)/24)); B+=[(f'{k:02d}{i}',a+(b-a)*i//n,a+(b-a)*(i+1)//n) for i in range(n)]
    B=[q for q in B if q[2]>q[1]]; tous=B; t=time.time()
    if refaire is not None: B=[q for q in B if int(q[0][:2]) in refaire or not os.path.exists(f'{O}/_{q[0]}.mp4')]
    with Pool(os.cpu_count()) as pool: pool.map(bloc,B,chunksize=1)
    open(O+'/_l.txt','w').write(''.join(f"file '_{i}.mp4'\n" for i,_,_ in tous))
    subprocess.run(f'ffmpeg -nostdin -v error -y -f concat -i {O}/_l.txt -i {MED}/son.mp3 -map 0:v -map 1:a -c:v libx264 -preset slow -crf 17 -maxrate 34M -bufsize 50M -profile:v high -pix_fmt yuv420p -color_primaries bt709 -color_trc bt709 -colorspace bt709 -c:a aac -b:a 256k -t {NF/FPS} -movflags +faststart {O}/yksolo-v3.mp4'.split(),check=True)
    os.remove(O+'/_l.txt'); print('RENDU_OK %.0f s'%(time.time()-t))
