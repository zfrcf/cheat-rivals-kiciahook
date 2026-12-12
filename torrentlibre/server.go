package main

import (
	_ "embed"
	"encoding/json"
	"io"
	"net/http"
	"strconv"
	"strings"
)

//go:embed ui/index.html
var indexHTML string

type server struct {
	eng    *Engine
	token  string
	mux    *http.ServeMux
	onShow func()
}

func newServer(eng *Engine, token string) *server {
	s := &server{eng: eng, token: token, mux: http.NewServeMux()}
	s.mux.HandleFunc("/", s.index)
	s.mux.HandleFunc("/ping", func(w http.ResponseWriter, r *http.Request) { io.WriteString(w, appName) })
	s.mux.HandleFunc("/api/", s.api)
	return s
}

func (s *server) ServeHTTP(w http.ResponseWriter, r *http.Request) {
	// Refuse les requêtes venues d'autres sites (protection DNS rebinding).
	host := r.Host
	if !strings.HasPrefix(host, "127.0.0.1:") && !strings.HasPrefix(host, "localhost:") {
		http.Error(w, "interdit", http.StatusForbidden)
		return
	}
	s.mux.ServeHTTP(w, r)
}

func (s *server) index(w http.ResponseWriter, r *http.Request) {
	if r.URL.Path != "/" || r.URL.Query().Get("jeton") != s.token {
		http.Error(w, "Accès refusé : ouvrez TorrentLibre depuis son raccourci.", http.StatusForbidden)
		return
	}
	w.Header().Set("Content-Type", "text/html; charset=utf-8")
	w.Header().Set("Cache-Control", "no-store")
	io.WriteString(w, strings.Replace(indexHTML, "__JETON__", s.token, 1))
}

func writeJSON(w http.ResponseWriter, v any) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	json.NewEncoder(w).Encode(v)
}

func writeErr(w http.ResponseWriter, err error) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.WriteHeader(http.StatusBadRequest)
	json.NewEncoder(w).Encode(map[string]string{"error": err.Error()})
}

func (s *server) api(w http.ResponseWriter, r *http.Request) {
	tok := r.Header.Get("X-Jeton")
	if tok == "" {
		tok = r.URL.Query().Get("jeton")
	}
	if tok != s.token {
		http.Error(w, "jeton invalide", http.StatusForbidden)
		return
	}
	q := r.URL.Query()
	id := q.Get("id")
	switch strings.TrimPrefix(r.URL.Path, "/api/") {
	case "list":
		d, u, p := s.eng.Totals()
		writeJSON(w, map[string]any{"torrents": s.eng.List(q.Get("files")), "down": d, "up": u, "port": p, "version": appVer})
	case "magnet":
		b, _ := io.ReadAll(io.LimitReader(r.Body, 1<<20))
		ih, err := s.eng.AddMagnet(string(b))
		if err != nil && ih == "" {
			writeErr(w, err)
			return
		}
		writeJSON(w, map[string]any{"id": ih, "warning": errStr(err)})
	case "torrentfile":
		b, _ := io.ReadAll(io.LimitReader(r.Body, 50<<20))
		ih, err := s.eng.AddTorrentFile(b)
		if err != nil && ih == "" {
			writeErr(w, err)
			return
		}
		writeJSON(w, map[string]any{"id": ih, "warning": errStr(err)})
	case "pause", "resume":
		if err := s.eng.Pause(id, strings.HasSuffix(r.URL.Path, "pause")); err != nil {
			writeErr(w, err)
			return
		}
		writeJSON(w, map[string]bool{"ok": true})
	case "remove":
		if err := s.eng.Remove(id, q.Get("data") == "1"); err != nil {
			writeErr(w, err)
			return
		}
		writeJSON(w, map[string]bool{"ok": true})
	case "file":
		idx, _ := strconv.Atoi(q.Get("index"))
		if err := s.eng.SetFileWanted(id, idx, q.Get("wanted") == "1"); err != nil {
			writeErr(w, err)
			return
		}
		writeJSON(w, map[string]bool{"ok": true})
	case "open":
		p, err := s.eng.Path(id)
		if err == nil {
			err = openPath(p, q.Get("select") == "1")
		}
		if err != nil {
			writeErr(w, err)
			return
		}
		writeJSON(w, map[string]bool{"ok": true})
	case "opendir":
		openPath(s.eng.Settings().DownloadDir, false)
		writeJSON(w, map[string]bool{"ok": true})
	case "settings":
		if r.Method == http.MethodPost {
			var st Settings
			if err := json.NewDecoder(r.Body).Decode(&st); err != nil {
				writeErr(w, err)
				return
			}
			if err := s.eng.SetSettings(st); err != nil {
				writeErr(w, err)
				return
			}
		}
		writeJSON(w, map[string]any{"settings": s.eng.Settings(), "associated": isAssociated()})
	case "pickfolder":
		writeJSON(w, map[string]string{"path": pickFolder(s.eng.Settings().DownloadDir)})
	case "picktorrent":
		paths := pickTorrentFiles()
		added, errs := 0, []string{}
		for _, p := range paths {
			if b, err := readFileLimited(p); err == nil {
				if _, err := s.eng.AddTorrentFile(b); err != nil {
					errs = append(errs, err.Error())
				} else {
					added++
				}
			}
		}
		writeJSON(w, map[string]any{"added": added, "errors": errs})
	case "associate":
		if err := associate(); err != nil {
			writeErr(w, err)
			return
		}
		writeJSON(w, map[string]bool{"ok": true})
	case "show":
		if s.onShow != nil {
			s.onShow()
		}
		writeJSON(w, map[string]bool{"ok": true})
	default:
		http.NotFound(w, r)
	}
}

func errStr(err error) string {
	if err == nil {
		return ""
	}
	return err.Error()
}
