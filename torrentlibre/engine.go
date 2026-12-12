package main

import (
	"encoding/json"
	"errors"
	"fmt"
	"os"
	"path/filepath"
	"sort"
	"strings"
	"sync"
	"time"

	"github.com/anacrolix/torrent"
	"github.com/anacrolix/torrent/metainfo"
	"github.com/anacrolix/torrent/storage"
	"github.com/anacrolix/torrent/types"
	"golang.org/x/time/rate"
)

// Settings : réglages de l'utilisateur, enregistrés dans settings.json.
type Settings struct {
	DownloadDir string `json:"downloadDir"`
	ListenPort  int    `json:"listenPort"`
	MaxDownKBs  int    `json:"maxDownKBs"` // 0 = illimité
	MaxUpKBs    int    `json:"maxUpKBs"`   // 0 = illimité
	SeedAfter   bool   `json:"seedAfter"`  // continuer à partager une fois fini
}

// savedTorrent : ce qu'il faut pour retrouver un torrent au redémarrage.
type savedTorrent struct {
	InfoHash string    `json:"infoHash"`
	Magnet   string    `json:"magnet,omitempty"`
	Dir      string    `json:"dir"`
	Paused   bool      `json:"paused"`
	Added    time.Time `json:"added"`
	Skipped  []int     `json:"skipped,omitempty"` // fichiers non voulus
}

type item struct {
	t        *torrent.Torrent
	saved    *savedTorrent
	lastRead int64
	lastSent int64
	downRate float64
	upRate   float64
	err      string
}

type Engine struct {
	mu         sync.Mutex
	appDir     string
	settings   Settings
	client     *torrent.Client
	completion storage.PieceCompletion
	storages   map[string]storage.ClientImplCloser
	items      map[string]*item
	downLim    *rate.Limiter
	upLim      *rate.Limiter
}

func limiterFor(kbs int) rate.Limit {
	if kbs <= 0 {
		return rate.Inf
	}
	return rate.Limit(kbs * 1024)
}

func NewEngine(appDir string) (*Engine, error) {
	e := &Engine{appDir: appDir, storages: map[string]storage.ClientImplCloser{}, items: map[string]*item{}}
	e.settings = Settings{DownloadDir: defaultDownloadDir(), ListenPort: 42070, SeedAfter: true}
	if b, err := os.ReadFile(filepath.Join(appDir, "settings.json")); err == nil {
		_ = json.Unmarshal(b, &e.settings)
	}
	if e.settings.DownloadDir == "" {
		e.settings.DownloadDir = defaultDownloadDir()
	}
	_ = os.MkdirAll(e.settings.DownloadDir, 0o755)
	_ = os.MkdirAll(filepath.Join(appDir, "torrents"), 0o755)

	pc, err := storage.NewDefaultPieceCompletionForDir(appDir)
	if err != nil {
		pc = storage.NewMapPieceCompletion()
	}
	e.completion = pc

	e.downLim = rate.NewLimiter(limiterFor(e.settings.MaxDownKBs), 1<<20)
	e.upLim = rate.NewLimiter(limiterFor(e.settings.MaxUpKBs), 1<<20)

	cfg := torrent.NewDefaultClientConfig()
	cfg.DataDir = e.settings.DownloadDir
	cfg.DefaultStorage = e.storageFor(e.settings.DownloadDir)
	cfg.Seed = true
	cfg.DownloadRateLimiter = e.downLim
	cfg.UploadRateLimiter = e.upLim
	cfg.ListenPort = e.settings.ListenPort
	cfg.Bep20 = "-TL0100-"
	cfg.HTTPUserAgent = "TorrentLibre/1.0"
	cl, err := torrent.NewClient(cfg)
	if err != nil {
		// Port occupé : on réessaie sur un port libre au hasard.
		cfg.ListenPort = 0
		cl, err = torrent.NewClient(cfg)
		if err != nil {
			return nil, fmt.Errorf("démarrage du moteur BitTorrent : %w", err)
		}
	}
	e.client = cl
	e.restore()
	go e.loop()
	return e, nil
}

func (e *Engine) storageFor(dir string) storage.ClientImplCloser {
	if s, ok := e.storages[dir]; ok {
		return s
	}
	s := storage.NewFileOpts(storage.NewFileClientOpts{ClientBaseDir: dir, PieceCompletion: e.completion})
	e.storages[dir] = s
	return s
}

func (e *Engine) Settings() Settings {
	e.mu.Lock()
	defer e.mu.Unlock()
	return e.settings
}

func (e *Engine) SetSettings(s Settings) error {
	e.mu.Lock()
	defer e.mu.Unlock()
	if s.DownloadDir == "" {
		s.DownloadDir = e.settings.DownloadDir
	}
	if err := os.MkdirAll(s.DownloadDir, 0o755); err != nil {
		return fmt.Errorf("dossier inutilisable : %w", err)
	}
	if s.ListenPort <= 0 || s.ListenPort > 65535 {
		s.ListenPort = e.settings.ListenPort
	}
	e.settings = s
	e.downLim.SetLimit(limiterFor(s.MaxDownKBs))
	e.upLim.SetLimit(limiterFor(s.MaxUpKBs))
	for _, it := range e.items {
		e.applySeedPolicy(it)
	}
	return e.saveLocked()
}

func (e *Engine) saveLocked() error {
	b, _ := json.MarshalIndent(e.settings, "", "  ")
	if err := os.WriteFile(filepath.Join(e.appDir, "settings.json"), b, 0o644); err != nil {
		return err
	}
	list := make([]*savedTorrent, 0, len(e.items))
	for _, it := range e.items {
		list = append(list, it.saved)
	}
	b, _ = json.MarshalIndent(list, "", "  ")
	return os.WriteFile(filepath.Join(e.appDir, "torrents.json"), b, 0o644)
}

func (e *Engine) restore() {
	b, err := os.ReadFile(filepath.Join(e.appDir, "torrents.json"))
	if err != nil {
		return
	}
	var list []*savedTorrent
	if json.Unmarshal(b, &list) != nil {
		return
	}
	e.mu.Lock()
	defer e.mu.Unlock()
	for _, s := range list {
		var spec *torrent.TorrentSpec
		tf := filepath.Join(e.appDir, "torrents", s.InfoHash+".torrent")
		if mi, err := metainfo.LoadFromFile(tf); err == nil {
			spec, _ = torrent.TorrentSpecFromMetaInfoErr(mi)
		}
		if spec == nil && s.Magnet != "" {
			spec, _ = torrent.TorrentSpecFromMagnetUri(s.Magnet)
		}
		if spec == nil {
			continue
		}
		_, _ = e.addSpecLocked(spec, s)
	}
}

// AddMagnet ajoute un lien magnet.
func (e *Engine) AddMagnet(uri string) (string, error) {
	uri = strings.TrimSpace(uri)
	if len(uri) == 40 || len(uri) == 32 { // simple empreinte collée
		uri = "magnet:?xt=urn:btih:" + uri
	}
	if !strings.HasPrefix(strings.ToLower(uri), "magnet:") {
		return "", errors.New("ce n'est pas un lien magnet (il doit commencer par « magnet: »)")
	}
	spec, err := torrent.TorrentSpecFromMagnetUri(uri)
	if err != nil {
		return "", fmt.Errorf("lien magnet invalide : %w", err)
	}
	e.mu.Lock()
	defer e.mu.Unlock()
	s := &savedTorrent{InfoHash: spec.InfoHash.HexString(), Magnet: uri, Dir: e.settings.DownloadDir, Added: time.Now()}
	return e.addSpecLocked(spec, s)
}

// AddTorrentFile ajoute un fichier .torrent (son contenu).
func (e *Engine) AddTorrentFile(data []byte) (string, error) {
	mi, err := metainfo.Load(strings.NewReader(string(data)))
	if err != nil {
		return "", fmt.Errorf("fichier .torrent illisible : %w", err)
	}
	spec, err := torrent.TorrentSpecFromMetaInfoErr(mi)
	if err != nil {
		return "", fmt.Errorf("fichier .torrent invalide : %w", err)
	}
	e.mu.Lock()
	defer e.mu.Unlock()
	ih := spec.InfoHash.HexString()
	_ = os.WriteFile(filepath.Join(e.appDir, "torrents", ih+".torrent"), data, 0o644)
	s := &savedTorrent{InfoHash: ih, Dir: e.settings.DownloadDir, Added: time.Now()}
	return e.addSpecLocked(spec, s)
}

func (e *Engine) addSpecLocked(spec *torrent.TorrentSpec, s *savedTorrent) (string, error) {
	ih := spec.InfoHash.HexString()
	if _, ok := e.items[ih]; ok {
		return ih, errors.New("ce torrent est déjà dans la liste")
	}
	if s.Dir == "" {
		s.Dir = e.settings.DownloadDir
	}
	_ = os.MkdirAll(s.Dir, 0o755)
	spec.Storage = e.storageFor(s.Dir)
	t, _, err := e.client.AddTorrentSpec(spec)
	if err != nil {
		return "", err
	}
	it := &item{t: t, saved: s}
	e.items[ih] = it
	if s.Paused {
		t.DisallowDataDownload()
		t.DisallowDataUpload()
	}
	go func() {
		select {
		case <-t.GotInfo():
		case <-t.Closed():
			return
		}
		// Sauvegarde des métadonnées : plus besoin du réseau pour les retrouver.
		tf := filepath.Join(e.appDir, "torrents", ih+".torrent")
		if _, err := os.Stat(tf); err != nil {
			mi := t.Metainfo()
			if f, err := os.Create(tf); err == nil {
				_ = mi.Write(f)
				f.Close()
			}
		}
		e.mu.Lock()
		skipped := map[int]bool{}
		for _, i := range s.Skipped {
			skipped[i] = true
		}
		e.mu.Unlock()
		for i, f := range t.Files() {
			if skipped[i] {
				f.SetPriority(types.PiecePriorityNone)
			} else {
				f.SetPriority(types.PiecePriorityNormal)
			}
		}
	}()
	_ = e.saveLocked()
	return ih, nil
}

func (e *Engine) applySeedPolicy(it *item) {
	if it.saved.Paused {
		return
	}
	if it.t.Info() != nil && it.t.BytesMissing() == 0 && !e.settings.SeedAfter {
		it.t.DisallowDataUpload()
	} else {
		it.t.AllowDataUpload()
	}
}

func (e *Engine) loop() {
	tick := time.NewTicker(time.Second)
	last := time.Now()
	for now := range tick.C {
		dt := now.Sub(last).Seconds()
		last = now
		e.mu.Lock()
		for _, it := range e.items {
			st := it.t.Stats()
			r := st.BytesReadUsefulData.Int64()
			w := st.BytesWrittenData.Int64()
			if dt > 0 {
				it.downRate = 0.6*it.downRate + 0.4*float64(r-it.lastRead)/dt
				it.upRate = 0.6*it.upRate + 0.4*float64(w-it.lastSent)/dt
			}
			it.lastRead, it.lastSent = r, w
			e.applySeedPolicy(it)
		}
		e.mu.Unlock()
	}
}

type FileView struct {
	Index    int     `json:"index"`
	Path     string  `json:"path"`
	Size     int64   `json:"size"`
	Progress float64 `json:"progress"`
	Wanted   bool    `json:"wanted"`
}

type TorrentView struct {
	ID         string     `json:"id"`
	Name       string     `json:"name"`
	Size       int64      `json:"size"`
	Done       int64      `json:"done"`
	Progress   float64    `json:"progress"`
	DownRate   float64    `json:"downRate"`
	UpRate     float64    `json:"upRate"`
	Uploaded   int64      `json:"uploaded"`
	Peers      int        `json:"peers"`
	Seeders    int        `json:"seeders"`
	KnownPeers int        `json:"knownPeers"`
	ETA        int64      `json:"eta"` // secondes, -1 inconnu
	Status     string     `json:"status"`
	Dir        string     `json:"dir"`
	Added      time.Time  `json:"added"`
	Magnet     string     `json:"magnet"`
	Files      []FileView `json:"files,omitempty"`
}

func (e *Engine) List(withFiles string) []TorrentView {
	e.mu.Lock()
	defer e.mu.Unlock()
	out := make([]TorrentView, 0, len(e.items))
	for ih, it := range e.items {
		t := it.t
		v := TorrentView{ID: ih, Name: t.Name(), Dir: it.saved.Dir, Added: it.saved.Added,
			DownRate: it.downRate, UpRate: it.upRate, ETA: -1}
		st := t.Stats()
		v.Peers = st.ActivePeers
		v.Seeders = st.ConnectedSeeders
		v.KnownPeers = st.TotalPeers
		v.Uploaded = st.BytesWrittenData.Int64()
		if mi := t.Metainfo(); true {
			if m, err := mi.MagnetV2(); err == nil {
				v.Magnet = m.String()
			} else if it.saved.Magnet != "" {
				v.Magnet = it.saved.Magnet
			}
		}
		switch {
		case t.Info() == nil:
			v.Status = "Recherche des métadonnées…"
			if it.saved.Paused {
				v.Status = "En pause"
			}
		default:
			var wanted, have int64
			for _, f := range t.Files() {
				if f.Priority() != types.PiecePriorityNone {
					wanted += f.Length()
					have += f.BytesCompleted()
				}
			}
			v.Size, v.Done = wanted, have
			if wanted > 0 {
				v.Progress = float64(have) / float64(wanted)
			} else {
				v.Progress = 1
			}
			switch {
			case it.saved.Paused:
				v.Status = "En pause"
			case st.PiecesHashing > 0 || st.PiecesQueuedForHash > 0:
				v.Status = "Vérification…"
			case have >= wanted:
				v.Progress = 1
				if e.settings.SeedAfter {
					v.Status = "Terminé · partage"
				} else {
					v.Status = "Terminé"
				}
			case v.Peers == 0:
				v.Status = "Recherche de sources…"
			default:
				v.Status = "Téléchargement"
				if it.downRate > 512 {
					v.ETA = int64(float64(wanted-have) / it.downRate)
				}
			}
			if withFiles == ih {
				for i, f := range t.Files() {
					fv := FileView{Index: i, Path: f.DisplayPath(), Size: f.Length(), Wanted: f.Priority() != types.PiecePriorityNone}
					if f.Length() > 0 {
						fv.Progress = float64(f.BytesCompleted()) / float64(f.Length())
					}
					v.Files = append(v.Files, fv)
				}
			}
		}
		out = append(out, v)
	}
	sort.Slice(out, func(i, j int) bool { return out[i].Added.After(out[j].Added) })
	return out
}

func (e *Engine) get(id string) (*item, error) {
	it, ok := e.items[id]
	if !ok {
		return nil, errors.New("torrent introuvable")
	}
	return it, nil
}

func (e *Engine) Pause(id string, pause bool) error {
	e.mu.Lock()
	defer e.mu.Unlock()
	it, err := e.get(id)
	if err != nil {
		return err
	}
	it.saved.Paused = pause
	if pause {
		it.t.DisallowDataDownload()
		it.t.DisallowDataUpload()
	} else {
		it.t.AllowDataDownload()
		it.t.AllowDataUpload()
		e.applySeedPolicy(it)
	}
	return e.saveLocked()
}

func (e *Engine) SetFileWanted(id string, index int, wanted bool) error {
	e.mu.Lock()
	defer e.mu.Unlock()
	it, err := e.get(id)
	if err != nil {
		return err
	}
	if it.t.Info() == nil {
		return errors.New("métadonnées pas encore reçues")
	}
	files := it.t.Files()
	if index < 0 || index >= len(files) {
		return errors.New("fichier introuvable")
	}
	sk := []int{}
	for _, i := range it.saved.Skipped {
		if i != index {
			sk = append(sk, i)
		}
	}
	if wanted {
		files[index].SetPriority(types.PiecePriorityNormal)
	} else {
		files[index].SetPriority(types.PiecePriorityNone)
		sk = append(sk, index)
	}
	it.saved.Skipped = sk
	return e.saveLocked()
}

// Remove retire un torrent ; deleteData efface aussi les fichiers téléchargés.
func (e *Engine) Remove(id string, deleteData bool) error {
	e.mu.Lock()
	it, err := e.get(id)
	if err != nil {
		e.mu.Unlock()
		return err
	}
	var target string
	if deleteData && it.t.Info() != nil {
		name := it.t.Info().BestName()
		if name != "" && name != "." && name != ".." && !strings.ContainsAny(name, `/\`) {
			target = filepath.Join(it.saved.Dir, name)
		}
	}
	it.t.Drop()
	delete(e.items, id)
	_ = os.Remove(filepath.Join(e.appDir, "torrents", id+".torrent"))
	err = e.saveLocked()
	e.mu.Unlock()
	if target != "" {
		// Laisse le temps aux fichiers d'être fermés.
		for i := 0; i < 10; i++ {
			if rerr := os.RemoveAll(target); rerr == nil {
				break
			}
			time.Sleep(300 * time.Millisecond)
		}
	}
	return err
}

func (e *Engine) Path(id string) (string, error) {
	e.mu.Lock()
	defer e.mu.Unlock()
	it, err := e.get(id)
	if err != nil {
		return "", err
	}
	if it.t.Info() != nil {
		p := filepath.Join(it.saved.Dir, it.t.Info().BestName())
		if _, err := os.Stat(p); err == nil {
			return p, nil
		}
	}
	return it.saved.Dir, nil
}

func (e *Engine) Totals() (down, up float64, port int) {
	e.mu.Lock()
	defer e.mu.Unlock()
	for _, it := range e.items {
		down += it.downRate
		up += it.upRate
	}
	if a := e.client.LocalPort(); a != 0 {
		port = a
	}
	return
}

func (e *Engine) Close() {
	e.mu.Lock()
	_ = e.saveLocked()
	e.mu.Unlock()
	e.client.Close()
	for _, s := range e.storages {
		s.Close()
	}
	e.completion.Close()
}
