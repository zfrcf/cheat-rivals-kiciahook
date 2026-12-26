"""Agrandissement x4 SANS IA : débruitage, Lanczos, filtre de choc cohérent, resserrage des contours.
Usage : python3 agrandir.py <dossier source> <dossier sortie> [nom ...]"""
import cv2,numpy as np,sys,os,glob

REGLAGES={'ombres':(24,.95),'marche':(34,.8,.42),'dague':(34,.8,.62)}      # qualité JPEG simulée, lissage, durcissement des traits

def gris(x): return x@np.float32([.114,.587,.299])

def rampe(v,a,b): v=np.clip((v-a)/(b-a),0,1); return v*v*(3-2*v)

def choc(x,it,sig,flou,mel,bas,haut):
    """Filtre de choc orienté (Weickert) : affûte à travers le trait, lisse le long du trait."""
    for _ in range(it):
        g=cv2.GaussianBlur(gris(x),(0,0),.8); gx=cv2.Sobel(g,5,1,0,ksize=3)/8; gy=cv2.Sobel(g,5,0,1,ksize=3)/8
        a=cv2.GaussianBlur(gx*gx,(0,0),flou); b=cv2.GaussianBlur(gx*gy,(0,0),flou); c=cv2.GaussianBlur(gy*gy,(0,0),flou)
        t=.5*np.arctan2(2*b,a-c); u,v=np.cos(t),np.sin(t)              # direction perpendiculaire au trait
        coh=np.sqrt((a-c)**2+4*b*b)/(a+c+1e-6); force=(rampe(np.sqrt(a+c),bas,haut)*np.clip(coh*1.25,0,1))[...,None]   # vrais contours seulement : les lueurs restent douces
        s=cv2.GaussianBlur(g,(0,0),sig); gxx=cv2.Sobel(s,5,2,0,ksize=3); gxy=cv2.Sobel(s,5,1,1,ksize=3); gyy=cv2.Sobel(s,5,0,2,ksize=3)
        w=u*u*gxx+2*u*v*gxy+v*v*gyy                                    # >0 : creux (sombre) ; <0 : crête (clair)
        k=np.ones((3,3),np.uint8); er,di=cv2.erode(x,k),cv2.dilate(x,k); p=np.clip(w/.006,-1,1)[...,None]
        x=x+force*mel*np.where(p>0,(er-x)*p,(di-x)*-p)
        # lissage le long du trait : supprime l'escalier
        h,l=g.shape; yy,xx=np.mgrid[0:h,0:l].astype(np.float32); tx,ty=(-v).astype(np.float32),u.astype(np.float32); acc=x*2
        for d in(-1.6,-.8,.8,1.6): acc=acc+cv2.remap(x,xx+tx*d,yy+ty*d,cv2.INTER_LINEAR,borderMode=cv2.BORDER_REFLECT)
        x=x*(1-force*.6)+acc/6*force*.6
    return x

def resserrer(x,prof,flou,bas,haut):
    """Rapproche les pixels du coeur du contour (principe « warpsharp »)."""
    g=gris(x); e=np.sqrt(cv2.Sobel(g,5,1,0,ksize=3)**2+cv2.Sobel(g,5,0,1,ksize=3)**2)/4; e=rampe(e,bas,haut)
    e=cv2.GaussianBlur(e,(0,0),flou); dx=cv2.Sobel(e,5,1,0,ksize=3); dy=cv2.Sobel(e,5,0,1,ksize=3)
    h,l=g.shape; yy,xx=np.mgrid[0:h,0:l].astype(np.float32)
    return cv2.remap(x,xx-dx*prof,yy-dy*prof,cv2.INTER_CUBIC,borderMode=cv2.BORDER_REFLECT)

def nettoyer_jpeg(im8,q):
    """Efface blocs et moustiques : moyenne de 64 recompressions JPEG décalées (Nosratinia)."""
    h,w=im8.shape[:2]; p=cv2.copyMakeBorder(im8,8,16,8,16,cv2.BORDER_REFLECT); acc=np.zeros(p.shape,np.float32)
    for j in range(8):
        for i in range(8):
            d=np.roll(p,(-j,-i),(0,1)); d=cv2.imdecode(cv2.imencode('.jpg',d,[1,q])[1],1); acc+=np.roll(d,(j,i),(0,1))
    return acc[8:8+h,8:8+w]/64

def lisser_plats(x,fort,sc,sp):
    """Bilatéral appuyé partout sauf sur les contours francs (bruit résiduel des aplats et des lueurs)."""
    g=cv2.GaussianBlur(gris(x),(0,0),1.); e=np.sqrt(cv2.Sobel(g,5,1,0,ksize=3)**2+cv2.Sobel(g,5,0,1,ksize=3)**2)/8
    k=(fort*(1-rampe(e,.03,.09)))[...,None]; return x*(1-k)+cv2.bilateralFilter(cv2.bilateralFilter(x,0,sc,sp),0,sc,sp)*k

def agrandir(im8,q=38,fort=.75,dur=1.):
    x=nettoyer_jpeg(im8,q); x=.8*x+.2*im8; x=cv2.fastNlMeansDenoisingColored(np.clip(x+.5,0,255).astype(np.uint8),None,2.,8,5,15)
    x=lisser_plats(x.astype(np.float32)/255,fort,.055,1.6); L=cv2.INTER_LANCZOS4
    x=np.clip(cv2.resize(x,None,fx=2,fy=2,interpolation=L),0,1); x=choc(x,2,1.0,1.2,.30*dur,.030,.085); x=resserrer(x,1.6*dur,1.1,.10,.34)
    x=np.clip(cv2.resize(x,None,fx=2,fy=2,interpolation=L),0,1); x=choc(x,4,1.5,2.0,.34*dur,.020,.055); x=resserrer(x,2.6*dur,1.7,.07,.22)
    x=lisser_plats(x,fort,.05,3.2)                                      # aplats propres
    b=cv2.GaussianBlur(x,(0,0),1.2); x=x+.40*(x-b); b=cv2.GaussianBlur(x,(0,0),16); x=x+.06*(x-b)   # piqué + contraste local
    return (np.clip(x,0,1)*255+.5).astype(np.uint8)

if __name__=='__main__':
    src,out=sys.argv[1:3]; os.makedirs(out,exist_ok=True); cv2.setNumThreads(1)
    for f in sorted(glob.glob(src+'/*.jpg')):
        n=os.path.splitext(os.path.basename(f))[0]
        if len(sys.argv)>3 and n not in sys.argv[3:]: continue
        im=cv2.imread(f)
        if n=='violet': im=im[:,:385]                                  # barre de défilement de la capture d'écran
        cv2.imwrite(f'{out}/{n}.png',agrandir(im,*REGLAGES.get(n,()))); print(n,im.shape[1::-1],flush=True)
