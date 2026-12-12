import json, sys, numpy as np, librosa
src, outdir, title = sys.argv[1], sys.argv[2], sys.argv[3]
y, sr = librosa.load(src, sr=22050)
tempo, beats = librosa.beat.beat_track(y=y, sr=sr, units='time')
bpm = float(np.atleast_1d(tempo)[0]); beat = 60.0/bpm
# phase : première pulsation détectée ramenée vers 0
off = float(beats[0]) % beat if len(beats) else 0.0
env = librosa.onset.onset_strength(y=y, sr=sr)
times = librosa.times_like(env, sr=sr)
chroma = librosa.feature.chroma_stft(y=y, sr=sr)
dur = len(y)/sr
def gen(step, thr_pct):
    grid = np.arange(off, dur-0.2, beat*step)
    vals = np.interp(grid, times, env)
    thr = np.percentile(vals, thr_pct)
    notes, last = [], -1
    rng = np.random.default_rng(7)
    for g, v in zip(grid, vals):
        if v < thr: continue
        fi = min(int(np.searchsorted(times, g)), chroma.shape[1]-1)
        lane = int(np.argmax(chroma[:, fi])) % 4
        if lane == last: lane = (lane + 1 + rng.integers(0, 3)) % 4
        last = lane
        notes.append((float(g)*1000, int(lane)))
    return notes
sec_ms = 4*beat*1000
def psych(notes, speed):
    nsec = int(np.ceil(dur*1000/sec_ms)) + 1
    secs = [{"sectionNotes": [], "lengthInSteps": 16, "sectionBeats": 4, "typeOfSection": 0,
             "mustHitSection": (i//2) % 2 == 1, "gfSection": False, "bpm": round(bpm,3),
             "changeBPM": False, "altAnim": False} for i in range(nsec)]
    for t, lane in notes:
        secs[int(t//sec_ms)]["sectionNotes"].append([round(t,2), lane, 0.0])
    return {"song": {"song": title, "notes": secs, "events": [], "bpm": round(bpm,3), "needsVoices": False,
            "speed": speed, "player1": "bf", "player2": "dad", "gfVersion": "gf", "stage": "stage",
            "arrowSkin": "", "splashSkin": "noteSplashes", "validScore": True}}
sid = title.lower().replace(' ', '-')
for suf, step, pct, sp in (("-easy",1.0,40,2.0),("",0.5,45,2.6),("-hard",0.25,55,3.1)):
    n = gen(step, pct)
    json.dump(psych(n, sp), open(f"{outdir}/{sid}{suf}.json","w"))
    print(suf or "-normal", len(n), "notes, bpm", round(bpm,2))
