"""Rendu rapide d'une construction, sans lancer le jeu : quelques secondes par planche.

    MIRAGE_TEXTURES=<dossier assets/minecraft/textures> python3 outils/apercu.py sortie.jpg colonnes vues nom…
    vues : a = depuis l'arrivée, h = vers le haut, b = en hauteur au milieu, c = retour du fond, p = plafond, g = de côté, m = resserrée sur le fond
Demande numpy, numba et Pillow. Les formes sont simplifiées (deux boîtes par bloc) : c'est un outil de composition, pas un rendu fidèle.
"""
import sys, gzip, struct, os, math, numpy as np
from numba import njit, prange
from PIL import Image
TEX=os.path.join(os.environ.get('MIRAGE_TEXTURES',''),'block','')
class L:
    def __init__(s,d): s.d=d; s.i=0
    def n(s,k): v=s.d[s.i:s.i+k]; s.i+=k; return v
    def u(s,f): return struct.unpack('>'+f,s.n(struct.calcsize(f)))[0]
    def s(s): return s.n(s.u('H')).decode()
    def t(s,t):
        if t==1: return s.u('b')
        if t==2: return s.u('h')
        if t==3: return s.u('i')
        if t==4: return s.u('q')
        if t==5: return s.u('f')
        if t==6: return s.u('d')
        if t==7: return s.n(s.u('i'))
        if t==8: return s.s()
        if t==9: k=s.u('b'); return [s.t(k) for _ in range(s.u('i'))]
        if t==11: return [s.u('i') for _ in range(s.u('i'))]
        if t==12: return [s.u('q') for _ in range(s.u('i'))]
        r={}
        while (k:=s.u('b')): c=s.s(); r[c]=s.t(k)
        return r
def lire(f):
    l=L(gzip.open(f).read()); l.u('b'); l.s(); return l.t(10)
TEINTE={'grass':(124,189,107),'leaves':(89,140,60),'vine':(89,140,60),'fern':(124,189,107),'water':(63,118,228)}
def tex(noms):
    for n in noms:
        p=TEX+n+'.png'
        if os.path.exists(p):
            a=np.array(Image.open(p).convert('RGBA'),float)[:16,:16]
            if a.shape!=(16,16,4): a=np.array(Image.open(p).convert('RGBA').crop((0,0,16,16)).resize((16,16)),float)
            return a
    return None
FIXE={'chest':(150,104,42),'trapped_chest':(150,104,42),'ender_chest':(38,58,62),'copper_chest':(192,107,79),'skeleton_skull':(200,200,196),'skeleton_wall_skull':(200,200,196),'wither_skeleton_skull':(50,50,50),'wither_skeleton_wall_skull':(50,50,50),'dragon_head':(40,36,44),'dragon_wall_head':(40,36,44),'creeper_head':(90,170,80),'creeper_wall_head':(90,170,80),'piglin_head':(220,150,120),'piglin_wall_head':(220,150,120),'lava':(212,96,20),'bubble_column':(63,118,228)}
COUL={'white':(233,236,236),'light_gray':(142,142,134),'gray':(62,68,71),'black':(21,21,26),'red':(161,39,34),'orange':(240,118,19),'yellow':(248,198,39),'lime':(112,185,25),'green':(84,109,27),'cyan':(21,137,145),'light_blue':(58,175,217),'blue':(53,57,157),'purple':(121,42,172),'magenta':(189,68,179),'pink':(237,141,172),'brown':(114,71,40)}
def textures(i):
    b=i.replace('waxed_','')
    if b in FIXE: a=np.ones((16,16,4))*255; a[:,:,:3]=FIXE[b]; a[::5,:,:3]*=.8; return a,a,a
    for c,v in COUL.items():
        if b in (c+'_banner',c+'_wall_banner',c+'_bed'): a=np.ones((16,16,4))*255; a[:,:,:3]=v; return a,a,a
    if b.endswith('shulker_box'): t=tex([b]); return t,t,t
    base=b
    for s in ('_stairs','_slab','_wall','_fence_gate','_fence','_wall_sign','_wall_hanging_sign','_hanging_sign','_sign','_button','_pressure_plate','_pane'):
        if b.endswith(s) and not os.path.exists(TEX+b+'.png'): base=b[:-len(s)]; break
    base={'smooth_quartz':'quartz_block_bottom','quartz_block':'quartz_block_side','quartz':'quartz_block_side','smooth_stone':'smooth_stone','smooth_sandstone':'sandstone_top','smooth_red_sandstone':'red_sandstone_top','snow':'snow','snow_block':'snow','magma_block':'magma','iron_chain':'iron_chain','heavy_weighted':'iron_block','light_weighted':'gold_block'}.get(base,base)
    base=base.replace('_wood','_log').replace('hyphae','stem')
    c=[base,base+'s',base+'_planks',base+'_block',base+'_side',base+'_front',base+'_plant',base+'_top',base+'_0',base+'_still',base+'_stage0','potted_'+base, base.replace('potted_','')]
    side=tex(['%s_front'%base,'%s_side'%base]+c) if base in('dispenser','furnace','observer','barrel') else tex(c)
    top=tex([base+'_top',base+'_end']+c); bas=tex([base+'_bottom',base+'_top',base+'_end']+c)
    if side is None: a=np.ones((16,16,4))*255; a[:,:,:3]=(200,60,200); print('  texture ?',i); return a,a,a
    out=[]
    for a in (top if top is not None else side, side, bas if bas is not None else side):
        a=a.copy()
        for k,v in TEINTE.items():
            if k in i and 'azalea' not in i and 'cherry' not in i and 'pale' not in i and 'sea' not in i and 'water_c' not in i: a[:,:,:3]*=np.array(v)/255.
        out.append(a)
    return out
def boites(i,p):
    """Jusqu'à deux boîtes, plus un drapeau : 0 opaque, 1 vitre, 2 lumineux, 3 croix/ajouré (alpha)."""
    d=dict(c.split('=') for c in p.split(',')) if p else {}
    P=(0,0,0,1,1,1); lum=any(k in i for k in('lantern','froglight','glowstone','shroomlight','candle','torch','end_rod','beacon','fire','lava','jack_o','campfire','amethyst_cluster','bulb','redstone_lamp','sea_pickle')) and 'lit=false' not in p
    f=2 if lum else 0
    if i in('air','cave_air','void_air','light','barrier','structure_void'): return None
    if i.endswith('_slab'): t=d.get('type','bottom'); return ([(0,0,0,1,.5,1)] if t=='bottom' else [(0,.5,0,1,1,1)] if t=='top' else [P]),f
    if i.endswith('_stairs'):
        h=d.get('half','bottom')=='top'; q={'north':(0,0,0,1,1,.5),'south':(0,0,.5,1,1,1),'west':(0,0,0,.5,1,1),'east':(.5,0,0,1,1,1)}[d.get('facing','north')]
        return [(0,.5,0,1,1,1) if h else (0,0,0,1,.5,1),q],f
    if i.endswith('_wall') : return [(.25,0,.25,.75,1,.75)],f
    if i.endswith('_fence') or i.endswith('_pane') or i=='iron_bars':
        r=[(.375,0,.375,.625,1,.625)]
        if d.get('east')=='true' or d.get('west')=='true': r=[(0 if d.get('west')=='true' else .4,.3,.44,1 if d.get('east')=='true' else .6,.95,.56)]+r
        elif d.get('north')=='true' or d.get('south')=='true': r=[(.44,.3,0 if d.get('north')=='true' else .4,.56,.95,1 if d.get('south')=='true' else .6)]+r
        return r[:2],3 if i=='iron_bars' else f
    if 'chain' in i: return [(.44,0,.44,.56,1,.56)],f
    if i in('lantern','soul_lantern') or i.endswith('copper_lantern'): return [(.31,.0625 if d.get('hanging')=='true' else 0,.31,.69,.6,.69)],2
    if 'candle' in i and 'cake' not in i: n=int(d.get('candles','1')); return ([(.44,0,.44,.56,.4,.56)] if n==1 else [(.3,0,.42,.45,.38,.57),(.55,0,.4,.7,.32,.56)]),2
    if i=='end_rod' or 'lightning_rod' in i: return [(.44,0,.44,.56,1,.56)],2 if i=='end_rod' else 0
    if 'skull' in i or i.endswith('_head'):
        if 'wall' in i: q={'north':(.25,.25,.5,.75,.75,1),'south':(.25,.25,0,.75,.75,.5),'west':(.5,.25,.25,1,.75,.75),'east':(0,.25,.25,.5,.75,.75)}[d.get('facing','north')]; return [q],0
        return [(.25,0,.25,.75,.5,.75)],0
    if 'sign' in i or 'banner' in i or i=='ladder' or i=='lever' or 'button' in i or 'shelf' in i and 'book' not in i:
        e=.3 if 'shelf' in i else .12; b0=0 if 'banner' in i or i=='ladder' or 'shelf' in i else .28; b1=1 if b0==0 else .78
        m={'north':(0,b0,1-e,1,b1,1),'south':(0,b0,0,1,b1,e),'west':(1-e,b0,0,1,b1,1),'east':(0,b0,0,e,b1,1)}
        q=m.get(d.get('facing','north'),P); 
        if i=='lever' or 'button' in i: q=tuple(v if (v not in(0,1)) else v for v in q)
        return [q],0
    if 'chest' in i: return [(.06,0,.06,.94,.88,.94)],0
    if 'carpet' in i: return [(0,0,0,1,.0625,1)],0
    if i=='snow': return [(0,0,0,1,.125*int(d.get('layers','1')),1)],0
    if 'trapdoor' in i:
        if d.get('open')=='true': q={'north':(0,0,.81,1,1,1),'south':(0,0,0,1,1,.19),'west':(.81,0,0,1,1,1),'east':(0,0,0,.19,1,1)}[d.get('facing','north')]
        else: q=(0,.81,0,1,1,1) if d.get('half')=='top' else (0,0,0,1,.19,1)
        return [q],3
    if '_door' in i: return [{'north':(0,0,.81,1,1,1),'south':(0,0,0,1,1,.19),'west':(.81,0,0,1,1,1),'east':(0,0,0,.19,1,1)}[d.get('facing','north')]],3
    if 'glass' in i or i in('water','ice','slime_block','honey_block','nether_portal','bubble_column') : return [P],1
    if any(k in i for k in('potted','sapling','azalea_bush','flower','petals','grass','fern','roots','fungus','mushroom','coral','kelp','vine','torch','cluster','bud','dripstone','bush','sprouts','allium','eyeblossom','tulip','moss_carpet','sculk_vein','lichen','rail','wire','seagrass','pickle','resin_clump','hanging_moss','fire','wheat','berr')) and 'block' not in i: return [(.2,0,.2,.8,.8,.8) if 'petals' not in i and 'vein' not in i and 'litter' not in i and 'rail' not in i else (0,0,0,1,.06,1)],3
    if i in('spawner',) or 'grate' in i or 'leaves' in i: return [P],3
    if i=='anvil': return [(.12,0,0,.88,1,1)],0
    if i=='enchanting_table': return [(0,0,0,1,.75,1)],0
    if i in('brewing_stand','lectern','grindstone','bell','decorated_pot','flower_pot','conduit','dragon_egg'): return [(.2,0,.2,.8,.85,.8)],0
    return [P],f
@njit(parallel=True,fastmath=True,cache=True)
def tracer(M,TX,BX,NB,FL,LU,W,H,cam,R,U,F,fx,fy,out,DEP,ciel):
    nx,ny,nz=M.shape
    for py in prange(H):
        for px in range(W):
            a=(2*(px+.5)/W-1)*fx; b=(1-2*(py+.5)/H)*fy
            dx=F[0]+a*R[0]+b*U[0]; dy=F[1]+a*R[1]+b*U[1]; dz=F[2]+a*R[2]+b*U[2]
            n=math.sqrt(dx*dx+dy*dy+dz*dz); dx/=n; dy/=n; dz/=n
            ox,oy,oz=cam[0],cam[1],cam[2]
            x=int(math.floor(ox)); y=int(math.floor(oy)); z=int(math.floor(oz))
            sx=1 if dx>0 else -1; sy=1 if dy>0 else -1; sz=1 if dz>0 else -1
            ix=1/abs(dx) if dx!=0 else 1e9; iy=1/abs(dy) if dy!=0 else 1e9; iz=1/abs(dz) if dz!=0 else 1e9
            tx=((x+1-ox) if dx>0 else (ox-x))*ix; ty=((y+1-oy) if dy>0 else (oy-y))*iy; tz=((z+1-oz) if dz>0 else (oz-z))*iz
            r=0.;g=0.;bl=0.;T=1.; fini=False; verre=-1
            for _ in range(400):
                if 0<=x<nx and 0<=y<ny and 0<=z<nz:
                    m=M[x,y,z]
                    if m>0 and not (FL[m]==1 and m==verre):
                        best=1e9; face=-1
                        for k in range(NB[m]):
                            x0=x+BX[m,k,0];y0=y+BX[m,k,1];z0=z+BX[m,k,2];x1=x+BX[m,k,3];y1=y+BX[m,k,4];z1=z+BX[m,k,5]
                            t0=-1e9;t1=1e9;fa=-1
                            if dx!=0:
                                u=(x0-ox)/dx;v=(x1-ox)/dx
                                if u>v: u,v=v,u
                                if u>t0: t0=u;fa=0
                                if v<t1: t1=v
                            elif ox<x0 or ox>x1: continue
                            if dy!=0:
                                u=(y0-oy)/dy;v=(y1-oy)/dy
                                if u>v: u,v=v,u
                                if u>t0: t0=u;fa=1
                                if v<t1: t1=v
                            elif oy<y0 or oy>y1: continue
                            if dz!=0:
                                u=(z0-oz)/dz;v=(z1-oz)/dz
                                if u>v: u,v=v,u
                                if u>t0: t0=u;fa=2
                                if v<t1: t1=v
                            elif oz<z0 or oz>z1: continue
                            if t1>=t0 and t0>1e-4 and t0<best: best=t0;face=fa
                        if face>=0:
                            hx=ox+dx*best;hy=oy+dy*best;hz=oz+dz*best
                            fxr=hx-math.floor(hx+(1e-6 if dx>0 else -1e-6)*0);fyr=hy-math.floor(hy);fzr=hz-math.floor(hz)
                            if face==1: tu=fxr;tv=fzr;q=0 if dy<0 else 2;om=1. if dy<0 else .55
                            elif face==0: tu=fzr;tv=1-fyr;q=1;om=.66
                            else: tu=fxr;tv=1-fyr;q=1;om=.82
                            i=min(15,max(0,int(tv*16)));j=min(15,max(0,int(tu*16)))
                            al=TX[m,q,i,j,3]/255.
                            if FL[m]==1: al=max(.22,al*.75)
                            if al>.08:
                                if FL[m]!=1: al=1.
                                # occultation : cases pleines autour du point touché
                                ao=1.
                                if FL[m]!=2:
                                    ex=x-(sx if face==0 else 0);ey=y-(sy if face==1 else 0);ez=z-(sz if face==2 else 0); c=0
                                    for di in (-1,0,1):
                                        for dj in (-1,0,1):
                                            if di==0 and dj==0: continue
                                            if face==0: X,Y,Z=ex,ey+di,ez+dj
                                            elif face==1: X,Y,Z=ex+di,ey,ez+dj
                                            else: X,Y,Z=ex+di,ey+dj,ez
                                            if 0<=X<nx and 0<=Y<ny and 0<=Z<nz and FL[M[X,Y,Z]]==0 and M[X,Y,Z]>0 and NB[M[X,Y,Z]]==1 and BX[M[X,Y,Z],0,0]==0 and BX[M[X,Y,Z],0,4]==1: c+=1
                                    ao=1-.055*c
                                    X,Y,Z=min(nx-1,max(0,ex)),min(ny-1,max(0,ey)),min(nz-1,max(0,ez)); ao*=.62+.38*LU[X,Y,Z]
                                else: om=1.12
                                k=om*ao*al*T
                                r+=TX[m,q,i,j,0]*k;g+=TX[m,q,i,j,1]*k;bl+=TX[m,q,i,j,2]*k;T*=1-al
                                if DEP[py,px]==0: DEP[py,px]=best
                                if T<.05: fini=True;break
                    verre=m if (m>0 and FL[m]==1) else -1
                if tx<ty and tx<tz: x+=sx;tx+=ix
                elif ty<tz: y+=sy;ty+=iy
                else: z+=sz;tz+=iz
                if (x<-60 and sx<0) or (x>nx+60 and sx>0) or (y<-60 and sy<0) or (y>ny+60 and sy>0) or (z<-60 and sz<0) or (z>nz+60 and sz>0): break
            if not fini: r+=ciel[0]*T;g+=ciel[1]*T;bl+=ciel[2]*T
            out[py,px,0]=r;out[py,px,1]=g;out[py,px,2]=bl
@njit(cache=True)
def eclairer(SRC,PLEIN,it):
    A=SRC.copy()
    for _ in range(it):
        B=A.copy()
        for x in range(1,A.shape[0]-1):
            for y in range(1,A.shape[1]-1):
                for z in range(1,A.shape[2]-1):
                    if PLEIN[x,y,z]: continue
                    m=max(A[x+1,y,z],A[x-1,y,z],A[x,y+1,z],A[x,y-1,z],A[x,y,z+1],A[x,y,z-1])-.07
                    if m>B[x,y,z]: B[x,y,z]=m
        A=B
    return A
class Scene:
    def __init__(s,f,clair=.35):
        t=lire(f); W,H,Lg=t['Width'],t['Height'],t['Length']; pal=t['Palette']; d=t['BlockData']; n=max(pal.values())+1
        ids=[None]*n
        for k,v in pal.items(): ids[v]=k
        a=np.empty(W*H*Lg,np.int32); i=0
        for k in range(a.size):
            v=0;sh=0
            while True:
                c=d[i];i+=1;v|=(c&127)<<sh;sh+=7
                if c<128:break
            a[k]=v
        a=a.reshape(H,Lg,W).transpose(2,0,1)
        TX=[np.zeros((3,16,16,4))];BX=[np.zeros((2,6))];NB=[0];FL=[0];M=np.zeros(n,np.int32)
        for v,k in enumerate(ids):
            if k is None: continue
            i,_,p=k.replace('minecraft:','').partition('['); q=boites(i,p.rstrip(']'))
            if q is None: continue
            b=np.zeros((2,6)); 
            for j,c in enumerate(q[0][:2]): b[j]=c
            M[v]=len(TX);TX.append(np.array(textures(i)));BX.append(b);NB.append(min(2,len(q[0])));FL.append(q[1])
        # armures et cadres
        s.M=M[a].astype(np.int32); s.sol=t.get('Sol',0); e0=len(TX)
        for c in ((74,68,78),(150,110,60)): x=np.ones((3,16,16,4))*255; x[:,:,:,:3]=c; x[:,::4,:,:3]*=.7; TX.append(x);FL.append(0);NB.append(1)
        BX.append(np.array([(.28,0,.28,.72,1,.72),(0,)*6])); BX.append(np.array([(.12,.12,.12,.88,.88,.88),(0,)*6]))
        for e in t.get('Entities',[]):
            x,y,z=(int(math.floor(v)) for v in e['Pos'])
            if e['Id'].startswith('mirage'): s.arrivee=(e['Pos'],e['Rotation'][0]); continue
            if 'armor' in e['Id']:
                for h in (0,1):
                    if y+h<H and s.M[x,y+h,z]==0: s.M[x,y+h,z]=e0
        s.TX=np.array(TX);s.BX=np.array(BX);s.NB=np.array(NB,np.int32);s.FL=np.array(FL,np.int32)
        P=(s.FL[s.M]==0)&(s.M>0)&(s.NB[s.M]==1)&(s.BX[s.M][...,0,4]==1)&(s.BX[s.M][...,0,0]==0); src=np.where(s.FL[s.M]==2,1.,clair); s.LU=eclairer(src,P,12)
        s.orig=(-(min(0,0)),0,0); s.W=W;s.H=H;s.L=Lg;s.ids=ids
    def vue(s,x,y,z,lacet,tangage,fov=70,w=960,h=570,ciel=(150,180,235)):
        a,b=math.radians(lacet),math.radians(tangage); F=np.array([-math.sin(a)*math.cos(b),-math.sin(b),math.cos(a)*math.cos(b)]); R=np.array([-math.cos(a),0,-math.sin(a)]); U=np.cross(F,R)*-1
        if U[1]<0: U=-U
        fy=math.tan(math.radians(fov)/2); fx=fy*w/h; out=np.zeros((h,w,3)); dep=np.zeros((h,w))
        tracer(s.M,s.TX,s.BX,s.NB,s.FL,s.LU,w,h,np.array([x,y,z],float),R,U,F,fx,fy,out,dep,np.array(ciel,float))
        k=np.exp(-dep/220)[...,None]; out=out*k+np.array(ciel)*.6*(1-k)
        return Image.fromarray(np.clip(out*1.12,0,255).astype(np.uint8))
def planche(o,col,vues,noms,ciel=(20,20,26)):
    from PIL import ImageDraw
    R=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','src','main','resources','schematics'); w,h=(960,570) if col<3 else (640,380); L=[]
    for n in noms:
        s=Scene(n if os.path.exists(n) else os.path.join(R,n+'.schem')); (x,y,z),cap=s.arrivee; a=math.radians(cap); dx,dz=-math.sin(a),math.cos(a); loin=0
        while loin<70:
            X,Z=int(x+dx*(loin+1)),int(z+dz*(loin+1))
            if not(0<=X<s.W and 0<=Z<s.L): break
            m=s.M[X,min(s.H-1,int(y+2.2)),Z]
            if m>0 and s.NB[m]==1 and s.BX[m,0,0]==0: break
            loin+=1
        for v in vues:
            q={'a':(0,1.62,0,-4,80),'h':(0,1.62,0,-30,90),'b':(.33,6,0,12,80),'c':(1,4,180,2,80),'p':(.4,2,0,-65,95),'g':(.3,1.62,62,0,75),'m':(0,3,0,-14,62)}[v]; e=max(0,loin-2)*q[0]
            m=s.vue(x+dx*e,y+q[1],z+dz*e,cap+q[2],q[3],q[4],w=w,h=h,ciel=ciel); d=ImageDraw.Draw(m); d.rectangle((0,0,190,13),fill=(0,0,0)); d.text((3,1),f'{v} {n}',fill=(255,255,0)); L.append(m)
    P=Image.new('RGB',(col*w,(len(L)+col-1)//col*h))
    for i,m in enumerate(L): P.paste(m,(i%col*w,i//col*h))
    P.save(o,quality=88); print(P.size)
if __name__=='__main__': planche(sys.argv[1],int(sys.argv[2]),sys.argv[3],sys.argv[4:])
