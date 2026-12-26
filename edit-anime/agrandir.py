#!/usr/bin/env python3
"""Agrandit x4 les images d'un dossier (modèle anime Real-ESRGAN, processeur) dans hd/.

  pip install ncnn
  pip download --no-deps --only-binary=:all: --python-version 3.12 --platform manylinux1_x86_64 realesrgan-ncnn-py
  unzip -j realesrgan_ncnn_py-*.whl '*/realesr-animevideov3-x4*' -d modele
  python3 agrandir.py modele/realesr-animevideov3-x4 medias/gojo        (-f pour tout refaire)
"""
import sys,time
from pathlib import Path
import cv2,ncnn,numpy as np
m=Path(sys.argv[1]);d=Path(sys.argv[2]);(d/'hd').mkdir(exist_ok=True)
n=ncnn.Net();n.opt.num_threads=2;n.opt.use_fp16_packed=n.opt.use_fp16_storage=n.opt.use_fp16_arithmetic=n.opt.use_bf16_storage=False;n.load_param(str(m)+'.param');n.load_model(str(m)+'.bin')
ent,sor=n.input_names()[0],n.output_names()[-1]
def x4(im,T=200,P=10):
    h,w=im.shape[:2];o=np.zeros((h*4,w*4,3),np.float32);g=cv2.copyMakeBorder(im,P,P,P,P,cv2.BORDER_REFLECT)
    for y in range(0,h,T):
        for x in range(0,w,T):
            b=g[y:min(y+T,h)+2*P,x:min(x+T,w)+2*P]
            a=np.ascontiguousarray(b[...,::-1].transpose(2,0,1).astype(np.float32)/255);M=ncnn.Mat(a).clone();e=n.create_extractor();e.input(ent,M)
            _,R=e.extract(sor);r=np.array(R,copy=True).transpose(1,2,0)[4*P:-4*P,4*P:-4*P,::-1]
            assert np.isfinite(r).all(),'NaN'
            o[4*y:4*y+r.shape[0],4*x:4*x+r.shape[1]]=r
    return (o.clip(0,1)*255).round().astype(np.uint8)
for f in sorted(d.glob('*.jpg')):
    t=time.time();im=cv2.imread(str(f));
    if (d/'hd'/(f.stem+'.png')).exists() and '-f' not in sys.argv: continue
    r=x4(im);cv2.imwrite(str(d/'hd'/(f.stem+'.png')),r);print(f.name,r.shape,round(time.time()-t,1),flush=True)
