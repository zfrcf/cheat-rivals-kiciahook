package main

// PCPilot — laisse Claude contrôler ce PC Windows via MCP.
//   PCPilot.exe            menu (installation au premier lancement)
//   PCPilot.exe mcp        serveur MCP stdio (lancé par Claude Desktop)
//   PCPilot.exe serve      accès à distance (claude.ai, Claude Code) via un tunnel HTTPS Cloudflare
//   PCPilot.exe install | uninstall | new-token

import (
	"bufio"
	"crypto/rand"
	"encoding/hex"
	"encoding/json"
	"flag"
	"fmt"
	"io"
	"net"
	"net/http"
	"os"
	"os/exec"
	"os/signal"
	"path/filepath"
	"regexp"
	"strings"
	"time"
)

type config struct {
	Token string `json:"token"`
	Port  int    `json:"port"`
}

func dataDir() string {
	d := os.Getenv("LOCALAPPDATA")
	if d == "" {
		d, _ = os.UserConfigDir()
	}
	return filepath.Join(d, "PCPilot")
}

func installDir() string {
	d := os.Getenv("LOCALAPPDATA")
	if d == "" {
		d, _ = os.UserConfigDir()
	}
	return filepath.Join(d, "Programs", "PCPilot")
}

func installedExe() string { return filepath.Join(installDir(), "PCPilot.exe") }

func newToken() string {
	b := make([]byte, 24)
	rand.Read(b)
	return hex.EncodeToString(b)
}

func loadConfig() config {
	var c config
	b, err := os.ReadFile(filepath.Join(dataDir(), "config.json"))
	if err == nil {
		json.Unmarshal(b, &c)
	}
	changed := false
	if len(c.Token) < 32 {
		c.Token = newToken()
		changed = true
	}
	if c.Port == 0 {
		c.Port = 8765
		changed = true
	}
	if changed {
		saveConfig(c)
	}
	return c
}

func saveConfig(c config) {
	os.MkdirAll(dataDir(), 0o700)
	b, _ := json.MarshalIndent(c, "", "  ")
	os.WriteFile(filepath.Join(dataDir(), "config.json"), b, 0o600)
}

func openLogFile() io.Writer {
	os.MkdirAll(dataDir(), 0o700)
	pth := filepath.Join(dataDir(), "pcpilot.log")
	if st, err := os.Stat(pth); err == nil && st.Size() > 5<<20 {
		os.Rename(pth, pth+".old")
	}
	f, err := os.OpenFile(pth, os.O_CREATE|os.O_WRONLY|os.O_APPEND, 0o600)
	if err != nil {
		return io.Discard
	}
	return f
}

func main() {
	cmd := ""
	if len(os.Args) > 1 {
		cmd = strings.TrimLeft(strings.ToLower(os.Args[1]), "-/")
	}
	switch cmd {
	case "mcp", "stdio":
		runStdio()
	case "serve", "remote":
		fs := flag.NewFlagSet("serve", flag.ExitOnError)
		noTunnel := fs.Bool("no-tunnel", false, "pas de tunnel Cloudflare (réseau local uniquement)")
		port := fs.Int("port", 0, "port local")
		lan := fs.Bool("lan", false, "écouter sur toutes les interfaces (réseau local)")
		fs.Parse(os.Args[2:])
		runServe(*noTunnel, *port, *lan)
	case "install":
		if err := install(true); err != nil {
			fmt.Println("Échec :", err)
			pause()
			os.Exit(1)
		}
		pause()
	case "uninstall":
		uninstall()
		pause()
	case "new-token":
		c := loadConfig()
		c.Token = newToken()
		saveConfig(c)
		fmt.Println("Nouveau jeton créé. L'ancienne adresse ne fonctionne plus.")
	case "version":
		fmt.Println("PCPilot", version)
	case "help", "h", "?":
		fmt.Println("PCPilot.exe [mcp | serve [--no-tunnel] [--lan] [--port N] | install | uninstall | new-token | version]")
	default:
		menu()
	}
}

func banner() {
	setConsoleTitle("PCPilot — contrôle du PC par Claude")
	fmt.Println()
	fmt.Println("  ╔══════════════════════════════════════════════════════╗")
	fmt.Printf("  ║   PCPilot %-6s — Claude prend les commandes du PC   ║\n", version)
	fmt.Println("  ╚══════════════════════════════════════════════════════╝")
	fmt.Println()
}

var stdin = bufio.NewReader(os.Stdin)

func ask(prompt string) string {
	fmt.Print(prompt)
	s, _ := stdin.ReadString('\n')
	return strings.TrimSpace(s)
}

func pause() { ask("\nAppuyez sur Entrée pour fermer…") }

func menu() {
	banner()
	exe, _ := os.Executable()
	if !strings.EqualFold(filepath.Clean(exe), filepath.Clean(installedExe())) {
		fmt.Println("  Première étape : installation sur ce PC.")
		if err := install(false); err != nil {
			fmt.Println("  Échec de l'installation :", err)
		}
		fmt.Println()
	}
	for {
		fmt.Println("  1. Démarrer l'accès à distance (claude.ai, appli Claude mobile, Claude Code)")
		fmt.Println("  2. Démarrer l'accès à distance en ADMINISTRATEUR (contrôle aussi les fenêtres admin)")
		fmt.Println("  3. Réinstaller / réparer (Claude Desktop, raccourcis)")
		fmt.Println("  4. Créer un nouveau jeton secret (révoque l'ancienne adresse)")
		fmt.Println("  5. Ouvrir le journal des actions")
		fmt.Println("  6. Désinstaller")
		fmt.Println("  0. Quitter")
		switch ask("\n  Votre choix : ") {
		case "1":
			runServe(false, 0, false)
			return
		case "2":
			if err := relaunchAsAdmin(installedExe(), "serve"); err != nil {
				fmt.Println("  ", err)
			} else {
				fmt.Println("  Une nouvelle fenêtre administrateur s'ouvre (validez l'invite Windows).")
				time.Sleep(2 * time.Second)
				return
			}
		case "3":
			install(true)
		case "4":
			c := loadConfig()
			c.Token = newToken()
			saveConfig(c)
			fmt.Println("  Nouveau jeton créé : l'ancienne adresse ne fonctionne plus.")
		case "5":
			shellOpen(filepath.Join(dataDir(), "pcpilot.log"), "", "open")
		case "6":
			if strings.ToLower(ask("  Confirmer la désinstallation ? (o/n) ")) == "o" {
				uninstall()
				pause()
				return
			}
		case "0", "q":
			return
		}
		fmt.Println()
	}
}

// ---------- Mode stdio (Claude Desktop) ----------

func runStdio() {
	logger.SetOutputs(os.Stderr, openLogFile())
	logger.Printf("PCPilot %s démarré en mode Claude Desktop (stdio), admin=%v", version, isAdmin())
	startKillSwitch(func() {
		logger.Printf("ARRÊT D'URGENCE (Ctrl+Alt+Fin)")
		os.Exit(0)
	})
	if err := serveStdio(os.Stdin, os.Stdout); err != nil {
		logger.Printf("fin : %v", err)
	}
}

// ---------- Mode accès à distance ----------

func runServe(noTunnel bool, port int, lan bool) {
	banner()
	c := loadConfig()
	if port == 0 {
		port = c.Port
	}
	logger.SetOutputs(os.Stdout, openLogFile())
	host := "127.0.0.1"
	if lan {
		host = "0.0.0.0"
	}
	ln, err := net.Listen("tcp", fmt.Sprintf("%s:%d", host, port))
	if err != nil {
		ln, err = net.Listen("tcp", host+":0")
		if err != nil {
			fmt.Println("Impossible d'ouvrir un port local :", err)
			pause()
			return
		}
	}
	port = ln.Addr().(*net.TCPAddr).Port
	srv := &http.Server{Handler: mcpHTTPHandler(c.Token), ReadHeaderTimeout: 15 * time.Second}
	go srv.Serve(ln)

	killOK := startKillSwitch(func() {
		logger.Printf("ARRÊT D'URGENCE (Ctrl+Alt+Fin) : PCPilot s'arrête.")
		stopTunnel()
		os.Exit(0)
	})

	url := fmt.Sprintf("http://127.0.0.1:%d/%s/mcp", port, c.Token)
	if lan {
		url = fmt.Sprintf("http://%s:%d/%s/mcp", localIP(), port, c.Token)
	}
	if !noTunnel {
		fmt.Println("  Ouverture du tunnel HTTPS sécurisé (Cloudflare)…")
		pub, err := startTunnel(port)
		if err != nil {
			fmt.Println("  ⚠ Tunnel indisponible :", err)
			fmt.Println("    Seul l'accès local fonctionne.")
		} else {
			url = pub + "/" + c.Token + "/mcp"
		}
	}
	copyToClipboard(url)
	fmt.Println()
	fmt.Println("  ✅ PCPilot est prêt. Adresse du connecteur (déjà copiée dans le presse-papiers) :")
	fmt.Println()
	fmt.Println("    " + url)
	fmt.Println()
	fmt.Println("  ➜ claude.ai : Paramètres › Connecteurs › Ajouter un connecteur personnalisé › coller l'adresse.")
	fmt.Println("    (le connecteur est ensuite aussi disponible dans l'appli Claude sur téléphone)")
	fmt.Println("  ➜ Claude Code : claude mcp add --transport http pcpilot " + url)
	fmt.Println()
	fmt.Println("  ⚠ Cette adresse donne le contrôle TOTAL du PC : ne la partagez avec personne.")
	if !noTunnel {
		fmt.Println("    Elle change à chaque démarrage : mettez à jour le connecteur à chaque fois.")
	}
	if killOK {
		fmt.Println("  ⛔ Arrêt immédiat : Ctrl+Alt+Fin, ou fermez cette fenêtre.")
	} else {
		fmt.Println("  ⛔ Arrêt : fermez cette fenêtre.")
	}
	if isAdmin() {
		fmt.Println("  🔑 Mode administrateur : les fenêtres admin sont aussi contrôlables.")
	}
	fmt.Println()
	fmt.Println("  Journal des actions de Claude :")
	fmt.Println("  ─────────────────────────────────────────────────────────")

	sig := make(chan os.Signal, 1)
	signal.Notify(sig, os.Interrupt)
	<-sig
	stopTunnel()
}

func localIP() string {
	conn, err := net.Dial("udp", "192.0.2.1:80")
	if err != nil {
		return "127.0.0.1"
	}
	defer conn.Close()
	return conn.LocalAddr().(*net.UDPAddr).IP.String()
}

func copyToClipboard(s string) {
	runShell("powershell", "Set-Clipboard -Value '"+strings.ReplaceAll(s, "'", "''")+"'", 15*time.Second, "")
}

// ---------- Tunnel Cloudflare (gratuit, sans compte) ----------

var tunnelCmd *exec.Cmd

const cloudflaredURL = "https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-windows-amd64.exe"

func cloudflaredPath() string { return filepath.Join(dataDir(), "cloudflared.exe") }

func ensureCloudflared() (string, error) {
	pth := cloudflaredPath()
	if st, err := os.Stat(pth); err == nil && st.Size() > 1<<20 {
		return pth, nil
	}
	fmt.Println("  Téléchargement de cloudflared (une seule fois, ~60 Mo)…")
	os.MkdirAll(dataDir(), 0o700)
	client := &http.Client{Timeout: 10 * time.Minute}
	resp, err := client.Get(cloudflaredURL)
	if err != nil {
		return "", err
	}
	defer resp.Body.Close()
	if resp.StatusCode != 200 {
		return "", fmt.Errorf("téléchargement : HTTP %d", resp.StatusCode)
	}
	tmp := pth + ".part"
	f, err := os.Create(tmp)
	if err != nil {
		return "", err
	}
	n, err := io.Copy(f, &progressReader{r: resp.Body, total: resp.ContentLength})
	f.Close()
	fmt.Println()
	if err != nil || n < 1<<20 {
		os.Remove(tmp)
		return "", fmt.Errorf("téléchargement incomplet : %v", err)
	}
	if err := os.Rename(tmp, pth); err != nil {
		return "", err
	}
	return pth, nil
}

type progressReader struct {
	r          io.Reader
	total, got int64
	last       time.Time
}

func (p *progressReader) Read(b []byte) (int, error) {
	n, err := p.r.Read(b)
	p.got += int64(n)
	if time.Since(p.last) > 300*time.Millisecond || err == io.EOF {
		p.last = time.Now()
		if p.total > 0 {
			fmt.Printf("\r    %d %%  (%s / %s)   ", p.got*100/p.total, humanSize(p.got), humanSize(p.total))
		} else {
			fmt.Printf("\r    %s   ", humanSize(p.got))
		}
	}
	return n, err
}

var tunnelRe = regexp.MustCompile(`https://[a-z0-9-]+\.trycloudflare\.com`)

func startTunnel(port int) (string, error) {
	exe, err := ensureCloudflared()
	if err != nil {
		return "", err
	}
	cmd := exec.Command(exe, "tunnel", "--no-autoupdate", "--url", fmt.Sprintf("http://127.0.0.1:%d", port))
	stderr, err := cmd.StderrPipe()
	if err != nil {
		return "", err
	}
	cmd.Stdout = io.Discard
	if err := cmd.Start(); err != nil {
		return "", err
	}
	tunnelCmd = cmd
	found := make(chan string, 1)
	tlog := openLogFile()
	go func() {
		sc := bufio.NewScanner(stderr)
		sent := false
		for sc.Scan() {
			line := sc.Text()
			fmt.Fprintln(tlog, "[cloudflared] "+line)
			if !sent {
				if m := tunnelRe.FindString(line); m != "" {
					found <- m
					sent = true
				}
			}
		}
	}()
	select {
	case u := <-found:
		// Laisse le temps au tunnel d'être enregistré côté Cloudflare.
		waitTunnel(u)
		return u, nil
	case <-time.After(45 * time.Second):
		stopTunnel()
		return "", fmt.Errorf("pas de réponse de Cloudflare en 45 s (pare-feu, proxy ou pas d'Internet ?)")
	}
}

func waitTunnel(u string) {
	client := &http.Client{Timeout: 5 * time.Second}
	for i := 0; i < 20; i++ {
		resp, err := client.Get(u + "/")
		if err == nil {
			resp.Body.Close()
			if resp.StatusCode == 200 {
				return
			}
		}
		time.Sleep(time.Second)
	}
}

func stopTunnel() {
	if tunnelCmd != nil && tunnelCmd.Process != nil {
		tunnelCmd.Process.Kill()
	}
}
