package main

import (
	"bytes"
	"crypto/rand"
	"encoding/hex"
	"fmt"
	"io"
	"log"
	"net"
	"net/http"
	"os"
	"path/filepath"
	"strings"
	"time"
)

const (
	appName   = "TorrentLibre"
	appVer    = "1.0.1"
	localPort = 47821 // interface locale (127.0.0.1 uniquement)
)

func appDataDir() string {
	base, err := os.UserConfigDir()
	if err != nil {
		base = os.TempDir()
	}
	d := filepath.Join(base, appName)
	_ = os.MkdirAll(d, 0o755)
	return d
}

func defaultDownloadDir() string {
	h, err := os.UserHomeDir()
	if err != nil {
		return filepath.Join(appDataDir(), "Téléchargements")
	}
	return filepath.Join(h, "Downloads", appName)
}

func loadToken(dir string) string {
	p := filepath.Join(dir, "jeton.txt")
	if b, err := os.ReadFile(p); err == nil && len(strings.TrimSpace(string(b))) >= 32 {
		return strings.TrimSpace(string(b))
	}
	buf := make([]byte, 24)
	_, _ = rand.Read(buf)
	t := hex.EncodeToString(buf)
	_ = os.WriteFile(p, []byte(t), 0o600)
	return t
}

// sendToRunning transmet les liens/fichiers à une instance déjà ouverte.
func sendToRunning(token string, args []string) bool {
	c := &http.Client{Timeout: 3 * time.Second}
	resp, err := c.Get(fmt.Sprintf("http://127.0.0.1:%d/ping", localPort))
	if err != nil {
		return false
	}
	resp.Body.Close()
	for _, a := range args {
		var req *http.Request
		if strings.HasPrefix(strings.ToLower(a), "magnet:") {
			req, _ = http.NewRequest("POST", fmt.Sprintf("http://127.0.0.1:%d/api/magnet", localPort), strings.NewReader(a))
		} else if data, err := os.ReadFile(a); err == nil {
			req, _ = http.NewRequest("POST", fmt.Sprintf("http://127.0.0.1:%d/api/torrentfile", localPort), bytes.NewReader(data))
		} else {
			continue
		}
		req.Header.Set("X-Jeton", token)
		if r, err := c.Do(req); err == nil {
			io.Copy(io.Discard, r.Body)
			r.Body.Close()
		}
	}
	c.Post(fmt.Sprintf("http://127.0.0.1:%d/api/show?jeton=%s", localPort, token), "text/plain", nil)
	return true
}

func main() {
	args := os.Args[1:]
	if handled := platformPreStart(args); handled {
		return
	}
	dir := appDataDir()
	jp := filepath.Join(dir, "journal.log")
	if fi, err := os.Stat(jp); err == nil && fi.Size() > 5<<20 {
		_ = os.Rename(jp, jp+".ancien") // garde le journal léger
	}
	lf, err := os.OpenFile(jp, os.O_CREATE|os.O_APPEND|os.O_WRONLY, 0o644)
	if err == nil {
		log.SetOutput(lf)
		redirectStderr(lf) // les plantages Go sont écrits dans le journal
	}
	token := loadToken(dir)

	ln, err := net.Listen("tcp", fmt.Sprintf("127.0.0.1:%d", localPort))
	if err != nil {
		// Déjà ouvert : on lui passe les liens et on s'arrête.
		if sendToRunning(token, args) {
			return
		}
		fatal("Le port local %d est occupé par un autre programme.\n%v", localPort, err)
	}

	eng, err := NewEngine(dir)
	if err != nil {
		fatal("%v", err)
	}
	for _, a := range args {
		if strings.HasPrefix(strings.ToLower(a), "magnet:") {
			eng.AddMagnet(a)
		} else if data, err := os.ReadFile(a); err == nil {
			eng.AddTorrentFile(data)
		}
	}
	srv := newServer(eng, token)
	go http.Serve(ln, srv)

	url := fmt.Sprintf("http://127.0.0.1:%d/?jeton=%s", localPort, token)
	log.Printf("%s %s démarré, interface %s", appName, appVer, strings.Split(url, "?")[0])
	runUI(url, srv) // bloque jusqu'à la fermeture de la fenêtre
	eng.Close()
}
