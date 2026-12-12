import json, os, shutil, sys
from PIL import Image, ImageDraw, ImageFont
SRC, DST = sys.argv[1], sys.argv[2]
STAGES = {'stage':'mainStage','spooky':'spookyMansion','philly':'phillyTrain','limo':'limoRide','mall':'mallXmas','tank':'tankmanBattlefield','mallEvil':'mallEvil'}
ARTISTS = {'sherrif-la-drogue':'ykc'}
DIFFS = {'easy':'-easy','normal':'','hard':'-hard'}
if os.path.exists(DST): shutil.rmtree(DST)
os.makedirs(DST)
songs = sorted(os.listdir(os.path.join(SRC,'data')))
for sid in songs:
    charts = {d: json.load(open(os.path.join(SRC,'data',sid,f'{sid}{s}.json')))['song'] for d,s in DIFFS.items()}
    base = charts['normal']
    meta = {
      "version":"2.2.4","songName":base['song'],"artist":ARTISTS.get(sid,"Mixtape Funkin'"),"charter":"Auto",
      "offsets":{},"timeFormat":"ms",
      "playData":{"songVariations":[],"difficulties":list(DIFFS),
        "characters":{"player":base['player1'],"girlfriend":base['gfVersion'],"opponent":base['player2']},
        "stage":STAGES[base['stage']],"noteStyle":"funkin","ratings":{"easy":1,"normal":2,"hard":3}},
      "generatedBy":"Mixtape Funkin converter",
      "timeChanges":[{"t":0,"b":0,"bpm":base['bpm'],"bt":[4,4,4,4]}]}
    chart = {"version":"2.0.0","scrollSpeed":{},"events":[],"notes":{},"generatedBy":"Mixtape Funkin converter"}
    for d,c in charts.items():
        chart['scrollSpeed'][d] = c['speed']
        notes=[]
        for sec in c['notes']:
            for n in sec['sectionNotes']:
                t,lane,l = n[0],int(n[1]),n[2]
                if lane < 0: continue
                lane %= 8
                if not sec['mustHitSection']: lane = lane-4 if lane>=4 else lane+4
                e={"t":round(t,2),"d":lane}
                if l and l>0: e["l"]=round(l,2)
                notes.append(e)
        notes.sort(key=lambda x:(x['t'],x['d']))
        chart['notes'][d]=notes
    # caméra : à chaque changement de chanteur
    seclen = 4*60000/base['bpm']; last=None
    for i,sec in enumerate(base['notes']):
        if sec['mustHitSection']!=last:
            chart['events'].append({"t":round(i*seclen,2),"e":"FocusCamera","v":{"char":0 if sec['mustHitSection'] else 1}})
            last=sec['mustHitSection']
    os.makedirs(os.path.join(DST,'data','songs',sid))
    json.dump(meta,open(os.path.join(DST,'data','songs',sid,f'{sid}-metadata.json'),'w'),indent=2,ensure_ascii=False)
    json.dump(chart,open(os.path.join(DST,'data','songs',sid,f'{sid}-chart.json'),'w'),ensure_ascii=False)
    os.makedirs(os.path.join(DST,'songs',sid))
    for f in ('Inst.ogg','Voices.ogg'):
        if os.path.exists(os.path.join(SRC,'songs',sid,f)): shutil.copy(os.path.join(SRC,'songs',sid,f),os.path.join(DST,'songs',sid,f))
    print(sid, {d:len(v) for d,v in chart['notes'].items()}, meta['playData']['stage'])
def prop(name,offs,gf=False):
    if gf: return {"assetPath":"storymenu/props/gf","scale":1.0,"offsets":[200,80],"animations":[
        {"name":"danceLeft","prefix":"idle0","frameIndices":[30]+list(range(15))},
        {"name":"danceRight","prefix":"idle0","frameIndices":list(range(15,30))}]}
    a=[{"name":"idle","prefix":"idle0","frameRate":24}]
    if name=='bf': a.append({"name":"confirm","prefix":"confirm0","frameRate":24})
    return {"assetPath":f"storymenu/props/{name}","scale":0.9 if name=='mom' else 1.0,"offsets":offs,"animations":a}
LEVELS=[("mixtape-vol1","MIXTAPE VOL. 1 - RAP FR","dad",[100,60],["freestyle-uhq-skarla","tes-juste-un-random","nomei-riba","sherrif-la-drogue"],"#AA00FF"),
        ("mixtape-vol2","MIXTAPE VOL. 2","mom",[120,50],["mercedes","ahegao","my-ordinary-life"],"#F9CF51"),
        ("mixtape-bonus","MIXTAPE BONUS","dad",[100,60],["bonus"],"#AA00FF")]
os.makedirs(os.path.join(DST,'data','levels')); os.makedirs(os.path.join(DST,'images','storymenu','titles'))
try: font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',56)
except Exception: font=ImageFont.load_default()
for lid,name,opp,offs,sl,bg in LEVELS:
    json.dump({"version":"1.0.0","name":name,"titleAsset":f"storymenu/titles/{lid}","props":[prop(opp,offs),prop('bf',[150,80]),prop('gf',None,True)],
               "visible":lid!="mixtape-bonus","background":bg,"songs":sl},open(os.path.join(DST,'data','levels',f'{lid}.json'),'w'),indent=2,ensure_ascii=False)
    label=lid.replace('mixtape-vol','MIXTAPE VOL. ')
    img=Image.new('RGBA',(520,80),(0,0,0,0)); dr=ImageDraw.Draw(img)
    w=dr.textlength(label,font=font); dr.text(((520-w)/2,8),label,font=font,fill=(255,255,255,255),stroke_width=3,stroke_fill=(0,0,0,255))
    img.save(os.path.join(DST,'images','storymenu','titles',f'{lid}.png'))
Image.open(os.path.join(SRC,'pack.png')).save(os.path.join(DST,'_polymod_icon.png'))
json.dump({"title":"Mixtape Funkin'","description":"8 sons : Skarla, Tes Juste Un Random, Nomei Riba, Sherrif La Drogue, Mercedes, Ahegao, My Ordinary Life + Bonus.",
  "contributors":[{"name":"Antoine"}],"api_version":"0.8.0","mod_version":"1.2.0","license":"CC-BY-4.0"},
  open(os.path.join(DST,'_polymod_meta.json'),'w'),indent=2,ensure_ascii=False)
