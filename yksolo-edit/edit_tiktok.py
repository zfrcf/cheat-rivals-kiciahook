"""Version TikTok : sans texte, drop immédiat, 15,65 s, boucle. Usage : python3 edit_tiktok.py
Musique : « Phonk Remix », HoliznaCC0, licence CC0 (Free Music Archive)."""
import sys,os,subprocess,cv2
from multiprocessing import Pool
import edit as e
N,V,F=e.N,e.V,e.F; B=60/92; BAR=4*B; S=B/4; DEBUT=104.355; NB=6
e.P=[(0,0,'violet',.40,.42,2.4,1.12,0,N),(0,6,'pluie',.66,.40,1.12,1.3,-3,N),(0,10,'dragon',.22,.40,1.25,1.4,3,N),(0,14,'portrait',.5,.33,1.3,1.4,0,N),
(1,0,'marche',.5,.45,1.0,1.12,0,N),(1,3,'dague',.55,.32,1.15,1.28,-4,N),(1,6,'chut',.5,.55,1.0,1.2,0,N),(1,10,'foudre1',.4,.5,1.1,1.25,3,F),(1,14,'or',.5,.46,1.3,1.4,-2,N),
(2,0,'ombres',.5,.42,1.0,1.14,0,N),(2,6,'regard',.53,.38,1.1,1.35,-3,N),(2,10,'dragon',.24,.42,1.05,1.15,0,N,.56),
(3,0,'ombres',.8,.38,1.35,1.55,0,V),(3,3,'violet',.45,.45,1.35,1.5,-4,V),(3,6,'portrait',.5,.31,1.6,1.8,3,V),(3,10,'pluie',.60,.37,1.8,2.0,-3,V),(3,14,'foudre3',.6,.45,1.2,1.3,0,V),
(4,0,'regard',.53,.37,1.5,1.7,2,V),(4,3,'marche',.5,.2,1.9,2.05,-3,V),(4,6,'dague',.68,.30,1.4,1.6,4,V),(4,10,'chut',.5,.50,1.7,1.85,0,V),(4,14,'ombres',.17,.30,1.7,1.8,-3,V),
(5,0,'dragon',.56,.33,1.35,1.5,0,V),(5,3,'or',.5,.45,1.5,1.6,3,V),(5,6,'foudre2',.45,.5,1.3,1.4,0,V),(5,8,'violet',.40,.42,1.12,2.4,0,N)]
e.TIKTOK=True; e.FONDU=False; e.TXT=[]; e.TL=[]; e.BAR=BAR; e.S=S; e.DUR=NB*BAR; e.NF=round(e.DUR*e.FPS)
e.T0=[b*BAR+s*S for b,s,*_ in e.P]+[e.DUR]; e.DROP=0; e.MONTEE=None; e.NOIR=[(3*BAR-1.5*S,3*BAR)]
e.KICK=sorted(b*BAR+s*S for b in range(NB) for s in(0,3,6,10,14)); e.COUPS=[3*BAR]; e.IMPACTS=[BAR,2*BAR,4*BAR,5*BAR]
O='sortie/yksolo-tiktok'

def son():   # extrait calé sur le drop, étouffé puis coupé juste avant le 2e drop
    a,b=3*BAR-B*2,3*BAR
    f=(f"[0:a]atrim={DEBUT}:{DEBUT+e.DUR},asetpts=PTS-STARTPTS,lowpass=f=420:enable='between(t,{a},{b})',volume=0:enable='between(t,{b-1.5*S},{b-.012})',"
       "acompressor=threshold=-16dB:ratio=3:attack=8:release=90:makeup=3,loudnorm=I=-10:TP=-1:LRA=7,aresample=44100,alimiter=limit=0.82:level=false,apad[a]")
    subprocess.run(['ffmpeg','-v','error','-y','-i','musique/holiznacc0-phonk-remix.mp3','-filter_complex',f,'-map','[a]','-t',str(e.DUR),f'{O}.wav'],check=True)

if __name__=='__main__':
    if len(sys.argv)>1:
        for a in sys.argv[2:]: cv2.imwrite(f'{sys.argv[1]}/f_{float(a):05.2f}.png',e.rendu(round(float(a)*e.FPS)))
        sys.exit()
    son(); n=16; l=[(e.NF*i//n,e.NF*(i+1)//n,i) for i in range(n)]
    with Pool(os.cpu_count()) as p: fs=p.map(e.bloc,l,chunksize=1)
    with open('sortie/_liste.txt','w') as g: g.write(''.join(f"file '{os.path.basename(x)}'\n" for x in fs))
    subprocess.run(f'ffmpeg -v error -y -f concat -i sortie/_liste.txt -i {O}.wav -map 0:v -map 1:a -c:v libx264 -preset medium -crf 19 -maxrate 16M -bufsize 24M -pix_fmt yuv420p -c:a aac -b:a 256k -shortest -movflags +faststart {O}.mp4'.split(),check=True)
    subprocess.run(f'ffmpeg -v error -y -i {O}.mp4 -c copy -an {O}-muet.mp4'.split(),check=True)
    for x in fs+['sortie/_liste.txt']: os.remove(x)
    print('RENDU_OK')
