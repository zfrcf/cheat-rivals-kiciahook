import json, sys, numpy as np, librosa
mix, voc, inst, outdir, title = sys.argv[1:6]
opp, p1, gf, stage = sys.argv[6:10]
sr = 22050
y, _ = librosa.load(mix, sr=sr); v, _ = librosa.load(voc, sr=sr); d, _ = librosa.load(inst, sr=sr)
tempo, beats = librosa.beat.beat_track(y=y, sr=sr, units='time')
bpm = float(np.atleast_1d(tempo)[0]); beat = 60.0/bpm
off = float(beats[0]) % (beat/4) if len(beats) else 0.0
dur = len(y)/sr
hop = 512
vrms = librosa.feature.rms(y=v, hop_length=hop)[0]; vt = librosa.times_like(vrms, sr=sr, hop_length=hop)
gate = np.percentile(vrms, 35)
von = librosa.onset.onset_detect(y=v, sr=sr, units='time', hop_length=hop, backtrack=True, delta=0.07)
denv = librosa.onset.onset_strength(y=d, sr=sr, hop_length=hop); dt = librosa.times_like(denv, sr=sr, hop_length=hop)
cent = librosa.feature.spectral_centroid(y=v, sr=sr, hop_length=hop)[0]
def q(t, step): return off + round((t-off)/(beat*step))*beat*step
def lane_at(t, ref, rng, last):
    i = min(np.searchsorted(vt, t), len(cent)-1)
    r = np.searchsorted(ref, cent[i]); lane = int(min(3, r*4//len(ref)))
    if lane == last and rng.random() < 0.6: lane = (lane + rng.integers(1, 4)) % 4
    return lane
def gen(step, min_gap_steps, fill, seed):
    rng = np.random.default_rng(seed)
    ref = np.sort(cent[vrms > gate])
    times = []
    for t in von:
        i = min(np.searchsorted(vt, t+0.03), len(vrms)-1)
        if vrms[i] < gate: continue
        times.append(q(t, step))
    times = sorted(set(round(t, 4) for t in times))
    out, lastt = [], -9
    for t in times:
        if t - lastt < beat*step*min_gap_steps - 1e-6: continue
        out.append(t); lastt = t
    if fill:  # percussions dans les trous sans voix (> 2 temps)
        grid = np.arange(off, dur-0.3, beat*fill); vals = np.interp(grid, dt, denv); thr = np.percentile(vals, 75)
        s = np.array(out)
        for g, val in zip(grid, vals):
            if val >= thr and (len(s)==0 or np.min(np.abs(s-g)) > beat*2):
                out.append(float(g))
        out.sort()
    notes, last = [], -1
    for k, t in enumerate(out):
        lane = lane_at(t, ref, rng, last); last = lane
        nxt = out[k+1] if k+1 < len(out) else dur
        # tenue si la voix reste forte plus d'un temps
        i0 = np.searchsorted(vt, t); i1 = np.searchsorted(vt, min(nxt, t+beat*4))
        seg = vrms[i0:i1] > gate*1.5
        l = 0.0
        if len(seg) and seg.all() and (nxt - t) > beat*1.5: l = (min(nxt, t+beat*4) - t - beat*0.5)*1000
        notes.append((float(t)*1000, int(lane), round(max(0.0,l),2)))
    return notes
sec_ms = 4*beat*1000
def psych(notes, speed):
    nsec = int(np.ceil(dur*1000/sec_ms)) + 1
    secs = [{"sectionNotes": [], "lengthInSteps": 16, "sectionBeats": 4, "typeOfSection": 0,
             "mustHitSection": (i//2) % 2 == 1, "gfSection": False, "bpm": round(bpm,3),
             "changeBPM": False, "altAnim": False} for i in range(nsec)]
    for t, lane, l in notes:
        if t < 0: continue
        secs[int(t//sec_ms)]["sectionNotes"].append([round(t,2), lane, l])
    return {"song": {"song": title, "notes": secs, "events": [], "bpm": round(bpm,3), "needsVoices": True,
            "speed": speed, "player1": p1, "player2": opp, "gfVersion": gf, "stage": stage,
            "arrowSkin": "", "splashSkin": "noteSplashes", "validScore": True}}
sid = title.lower().replace(' ', '-')
for suf, step, gap, fill, sp in (("-easy",0.5,2,None,2.0),("",0.25,2,None,2.6),("-hard",0.25,1,1.0,3.1)):
    n = gen(step, gap, fill, 11)
    json.dump(psych(n, sp), open(f"{outdir}/{sid}{suf}.json","w"))
    print(suf or "-normal", len(n), "notes", sum(1 for x in n if x[2]>0), "tenues, bpm", round(bpm,2))
