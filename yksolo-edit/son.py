"""Bande-son phonk originale (synthèse pure, libre de droits) -> sortie/son.wav"""
import numpy as np
from scipy.io import wavfile
from scipy.signal import butter, sosfilt, fftconvolve
SR=44100; BPM=128; B=60/BPM; BAR=4*B; NB=12
N=int((NB*BAR+.6)*SR); rng=np.random.default_rng(7)
def f(x,fc,t='low',o=2): return sosfilt(butter(o,fc,t,fs=SR,output='sos'),x)
def T(d): return np.arange(int(d*SR))/SR
def add(bus,s,t,g=1.):
    i=int(t*SR)
    if i<0 or i>=N: return
    s=s[:N-i]; bus[i:i+len(s)]+=s*g
hz=lambda m:440*2**((m-69)/12)
def kick():
    t=T(.38); return np.tanh(3*np.sin(2*np.pi*(48*t+ 150/28*(1-np.exp(-28*t))))*np.exp(-7*t))
def bass(m,d):
    t=T(d); fr=hz(m); ph=2*np.pi*(fr*t+fr*.6/30*(1-np.exp(-30*t)))
    x=np.tanh(5*np.sin(ph)+.8*np.sin(2*ph))*np.exp(-1.6*t/d)
    return f(x*np.minimum(1,(d-t)/.02),1800)
def bell(m,d=.34):
    t=T(d); fr=hz(m); sq=lambda k:np.sign(np.sin(2*np.pi*fr*k*t))
    x=(sq(1)+.7*sq(1.482))*(.75*np.exp(-13*t)+.25*np.exp(-4*t))
    return np.tanh(1.7*f(f(x,350,'high'),5200))
def clap():
    t=T(.25); n=f(rng.standard_normal(len(t)),[900,6500],'band')
    e=sum(np.where(t>=o,np.exp(-(t-o)*k),0) for o,k in((0,150),(.011,150),(.022,22))); return np.tanh(2*n*e)
def hat(d=.05): t=T(d); return f(rng.standard_normal(len(t)),7500,'high')*np.exp(-t*90)
def crash(): t=T(2.6); return f(rng.standard_normal(len(t)),3500,'high')*np.exp(-t*1.9)
def boom(): t=T(1.8); return np.tanh(3*np.sin(2*np.pi*(32*t+90/9*(1-np.exp(-9*t))))*np.exp(-2.2*t))
dr=np.zeros(N); ba=np.zeros(N); me=np.zeros(N); fx=np.zeros(N); pad=np.zeros(N); duck=np.ones(N)
DROP=4
# --- intro : nappe, coeur, cloche filtrée, montée
for b,ch in enumerate([(38,45,50,53),(34,41,46,53),(36,43,48,51),(33,40,45,49)]*3):
    if b>=NB: break
    t=T(BAR*1.15); x=sum(np.sin(2*np.pi*hz(m)*t*(1+d))+.4*np.sin(4*np.pi*hz(m)*t*(1-d)) for m in ch for d in(-.003,.003))
    add(pad,x*np.minimum(1,t/.4)*np.minimum(1,(t[-1]-t)/.3+1e-3),b*BAR,.05 if b<DROP else .028)
for b in range(DROP-1):
    for o in(0,.34): add(dr,f(kick(),160),b*BAR+o,.75 if o==0 else .5)
# riff original (ré mineur harmonique), en doubles croches
R1=[(0,74),(3,74),(4,77),(6,73),(8,74),(10,69),(11,70),(14,69)]
R2=[(0,74),(3,74),(4,79),(6,77),(8,76),(10,73),(12,70),(14,73)]
S=B/4
for b in range(1,DROP):
    for s,m in(R1 if b%2 else R2): add(me,f(bell(m-12,.5),700+500*b),b*BAR+s*S,.35)
t=T(BAR); add(fx,f(rng.standard_normal(len(t)),1500,'high')*(t/BAR)**3,(DROP-1)*BAR,.35)
ph=2*np.pi*np.cumsum(120*2**(3*t/BAR))/SR; add(fx,np.sin(ph)*(t/BAR)**2,(DROP-1)*BAR,.16)
# --- drops
roots=[26,22,24,21]
for b in range(DROP,NB-1):
    t0=b*BAR; half=b>=8
    for s in((0,6,10) if not half else (0,3,6,10,13)):
        add(dr,kick(),t0+s*S,1.); i=int((t0+s*S)*SR); d=int(.16*SR); duck[i:i+d]=np.minimum(duck[i:i+d],np.linspace(.25,1,d)[:len(duck[i:i+d])])
        add(ba,bass(roots[b%4]+12,S*(3.5 if s<10 else 5)),t0+s*S,.62)
    for s in(4,12): add(dr,clap(),t0+s*S,.55)
    for s in range(16):
        add(dr,hat(),t0+s*S,.16 if s%2 else .26)
        if half and s in(7,15): add(dr,hat(),t0+(s+.5)*S,.2)
    for s,m in(R1 if b%2==0 else R2):
        add(me,bell(m),t0+s*S,.42)
        if half: add(me,bell(m+12,.2),t0+s*S,.13)
for b in(DROP,8): add(fx,crash(),b*BAR,.22); add(fx,boom(),b*BAR,.6)
add(fx,crash()[:int(BAR*SR)][::-1],7*BAR,.16)
add(fx,boom(),(NB-1)*BAR,.95); add(fx,crash(),(NB-1)*BAR,.2)
i0,i1=int((8*BAR-S*2)*SR),int(8*BAR*SR)         # silence juste avant le 2e drop
for x in(dr,ba,me,pad): x[i0:i1]*=np.linspace(1,0,i1-i0)**3
def verb(x,s):
    r=np.random.default_rng(s); t=T(1.6); return fftconvolve(x,f(r.standard_normal(len(t)),4500)*np.exp(-t*3.6))[:N]*.02
wet=me*.8+fx*.6+dr*.12
out=np.stack([np.tanh(1.25*(dr*.8+(ba+me*(1 if c else .94)+pad)*duck+fx+verb(wet,c)+pad*.5)) for c in(0,1)],1)
e=np.ones(N); k=int(.7*SR); e[-k:]=np.linspace(1,0,k)**1.5
out=out*e[:,None]; out*=.89/np.abs(out).max()
wavfile.write('sortie/son.wav',SR,(out*32767).astype(np.int16)); print(N/SR,'s')
