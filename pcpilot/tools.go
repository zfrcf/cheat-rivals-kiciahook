package main

// Définition des outils MCP. Les fonctions système (écran, souris, clavier, fenêtres)
// sont dans win_*.go (Windows) et stub_other.go (autres systèmes, pour les tests).

import (
	"bytes"
	"encoding/base64"
	"fmt"
	"image"
	"image/jpeg"
	"image/png"
	"math"
	"os"
	"path/filepath"
	"runtime"
	"sort"
	"strings"
	"time"
	"unicode/utf8"
)

// Largeur maximale de l'image plein écran (au-delà, le serveur réduit et convertit les coordonnées).
const maxShotWidth = 1366
const maxShotHeight = 900

type winInfo struct {
	Hwnd       uintptr
	Title      string
	Process    string
	X, Y, W, H int
	State      string
}

// ---------- Lecture des arguments ----------

func (a args) str(k, def string) string {
	if v, ok := a[k]; ok && v != nil {
		switch t := v.(type) {
		case string:
			return t
		default:
			return fmt.Sprint(t)
		}
	}
	return def
}

func (a args) num(k string, def float64) float64 {
	if v, ok := a[k]; ok && v != nil {
		switch t := v.(type) {
		case float64:
			return t
		case string:
			var f float64
			if _, err := fmt.Sscan(t, &f); err == nil {
				return f
			}
		case bool:
			if t {
				return 1
			}
			return 0
		}
	}
	return def
}

func (a args) has(k string) bool { v, ok := a[k]; return ok && v != nil }

func (a args) boolean(k string, def bool) bool {
	if v, ok := a[k]; ok && v != nil {
		switch t := v.(type) {
		case bool:
			return t
		case string:
			return t == "true" || t == "1" || t == "oui"
		case float64:
			return t != 0
		}
	}
	return def
}

func (a args) reqStr(k string) (string, error) {
	s := a.str(k, "")
	if s == "" {
		return "", fmt.Errorf("paramètre « %s » obligatoire", k)
	}
	return s, nil
}

func (a args) point() (int, int, error) {
	if !a.has("x") || !a.has("y") {
		return 0, 0, fmt.Errorf("paramètres x et y obligatoires (coordonnées de la capture d'écran)")
	}
	x, y := toScreen(a.num("x", 0), a.num("y", 0))
	return x, y, nil
}

// ---------- Échelle capture <-> écran réel ----------

func shotScale() (vx, vy, vw, vh int, scale float64) {
	vx, vy, vw, vh = screenRect()
	scale = 1
	if vw > maxShotWidth {
		scale = float64(vw) / maxShotWidth
	}
	if s := float64(vh) / maxShotHeight; s > scale {
		scale = s
	}
	return
}

func toScreen(x, y float64) (int, int) {
	vx, vy, _, _, s := shotScale()
	return vx + int(math.Round(x*s)), vy + int(math.Round(y*s))
}

func fromScreen(x, y int) (int, int) {
	vx, vy, _, _, s := shotScale()
	return int(math.Round(float64(x-vx) / s)), int(math.Round(float64(y-vy) / s))
}

// ---------- Schémas ----------

func obj(props map[string]any, required ...string) map[string]any {
	m := map[string]any{"type": "object", "properties": props}
	if len(required) > 0 {
		m["required"] = required
	}
	return m
}

func p(typ, desc string) map[string]any { return map[string]any{"type": typ, "description": desc} }

func penum(desc string, vals ...string) map[string]any {
	return map[string]any{"type": "string", "description": desc, "enum": vals}
}

var xy = map[string]any{
	"x": p("number", "X dans la capture d'écran plein écran"),
	"y": p("number", "Y dans la capture d'écran plein écran"),
}

func merge(ms ...map[string]any) map[string]any {
	out := map[string]any{}
	for _, m := range ms {
		for k, v := range m {
			out[k] = v
		}
	}
	return out
}

func ro() map[string]any { return map[string]any{"readOnlyHint": true} }

// ---------- Image ----------

func downscale(src *image.RGBA, dw, dh int) *image.RGBA {
	sw, sh := src.Bounds().Dx(), src.Bounds().Dy()
	if dw >= sw && dh >= sh {
		return src
	}
	dst := image.NewRGBA(image.Rect(0, 0, dw, dh))
	fx, fy := float64(sw)/float64(dw), float64(sh)/float64(dh)
	for y := 0; y < dh; y++ {
		y0, y1 := int(float64(y)*fy), int(float64(y+1)*fy)
		if y1 <= y0 {
			y1 = y0 + 1
		}
		if y1 > sh {
			y1 = sh
		}
		for x := 0; x < dw; x++ {
			x0, x1 := int(float64(x)*fx), int(float64(x+1)*fx)
			if x1 <= x0 {
				x1 = x0 + 1
			}
			if x1 > sw {
				x1 = sw
			}
			var r, g, b, n uint32
			for yy := y0; yy < y1; yy++ {
				off := yy*src.Stride + x0*4
				for xx := x0; xx < x1; xx++ {
					r += uint32(src.Pix[off])
					g += uint32(src.Pix[off+1])
					b += uint32(src.Pix[off+2])
					off += 4
					n++
				}
			}
			d := y*dst.Stride + x*4
			dst.Pix[d], dst.Pix[d+1], dst.Pix[d+2], dst.Pix[d+3] = uint8(r/n), uint8(g/n), uint8(b/n), 255
		}
	}
	return dst
}

// Dessine un petit réticule rouge à l'emplacement du curseur (aide visuelle).
func drawCursor(img *image.RGBA, cx, cy int) {
	b := img.Bounds()
	set := func(x, y int) {
		if x >= b.Min.X && x < b.Max.X && y >= b.Min.Y && y < b.Max.Y {
			o := (y-b.Min.Y)*img.Stride + (x-b.Min.X)*4
			img.Pix[o], img.Pix[o+1], img.Pix[o+2] = 255, 0, 0
		}
	}
	for d := -7; d <= 7; d++ {
		if d > -3 && d < 3 {
			continue
		}
		set(cx+d, cy)
		set(cx, cy+d)
	}
}

func encodeImage(img image.Image, format string, quality int) (string, string, error) {
	var buf bytes.Buffer
	mime := "image/jpeg"
	var err error
	if format == "png" {
		mime = "image/png"
		err = (&png.Encoder{CompressionLevel: png.BestSpeed}).Encode(&buf, img)
	} else {
		err = jpeg.Encode(&buf, img, &jpeg.Options{Quality: quality})
	}
	if err != nil {
		return "", "", err
	}
	return base64.StdEncoding.EncodeToString(buf.Bytes()), mime, nil
}

// ---------- Outils ----------

func init() {
	register(&tool{
		Name:  "screenshot",
		Title: "Capture d'écran",
		Description: "Capture tout l'écran (tous les moniteurs). Les coordonnées de cette image servent pour tous les outils souris. " +
			"Option region {x,y,width,height} (en coordonnées de la capture plein écran) pour zoomer sur une zone en pleine résolution : " +
			"les clics restent en coordonnées plein écran. Le curseur est marqué d'une croix rouge.",
		InputSchema: obj(map[string]any{
			"region":  map[string]any{"type": "object", "description": "Zone à agrandir (coordonnées plein écran)", "properties": map[string]any{"x": p("number", ""), "y": p("number", ""), "width": p("number", ""), "height": p("number", "")}},
			"format":  penum("jpeg (défaut, léger) ou png (net, plus lourd)", "jpeg", "png"),
			"quality": p("number", "Qualité JPEG 30-95 (défaut 80)"),
		}),
		Annotations: ro(),
		handler:     toolScreenshot,
	})

	register(&tool{
		Name:        "click",
		Title:       "Clic souris",
		Description: "Déplace la souris en (x,y) puis clique. button: left (défaut), right, middle. clicks: 1 (défaut), 2 = double-clic, 3 = triple-clic. modifiers: touches maintenues pendant le clic, ex. \"ctrl\" ou \"shift+ctrl\".",
		InputSchema: obj(merge(xy, map[string]any{
			"button":    penum("Bouton", "left", "right", "middle"),
			"clicks":    p("number", "Nombre de clics (1-3)"),
			"modifiers": p("string", "Ex. ctrl, shift, alt, ctrl+shift"),
		}), "x", "y"),
		handler: toolClick,
	})

	register(&tool{
		Name:        "move_mouse",
		Title:       "Déplacer la souris",
		Description: "Déplace le curseur en (x,y) sans cliquer (survol, infobulles).",
		InputSchema: obj(xy, "x", "y"),
		handler: func(a args) (toolResult, error) {
			x, y, err := a.point()
			if err != nil {
				return toolResult{}, err
			}
			if err := setCursor(x, y); err != nil {
				return toolResult{}, err
			}
			return textResult("Curseur déplacé."), nil
		},
	})

	register(&tool{
		Name:        "drag",
		Title:       "Glisser-déposer",
		Description: "Maintient le bouton gauche de (x,y) jusqu'à (to_x,to_y) puis relâche (déplacer une fenêtre, sélectionner, glisser un fichier).",
		InputSchema: obj(merge(xy, map[string]any{
			"to_x":   p("number", "X d'arrivée"),
			"to_y":   p("number", "Y d'arrivée"),
			"button": penum("Bouton", "left", "right"),
		}), "x", "y", "to_x", "to_y"),
		handler: toolDrag,
	})

	register(&tool{
		Name:        "scroll",
		Title:       "Molette",
		Description: "Fait défiler à la position (x,y) (facultative). amount positif = vers le bas, négatif = vers le haut (en crans). horizontal: true pour défiler latéralement.",
		InputSchema: obj(merge(xy, map[string]any{
			"amount":     p("number", "Crans (défaut 3). Positif = bas/droite"),
			"horizontal": p("boolean", "Défilement horizontal"),
		})),
		handler: toolScroll,
	})

	register(&tool{
		Name:        "type_text",
		Title:       "Taper du texte",
		Description: "Tape un texte dans la fenêtre active, caractère par caractère (accents, emoji, toute langue, indépendant de la disposition AZERTY/QWERTY). \\n = Entrée, \\t = Tab. Cliquer d'abord dans le champ voulu.",
		InputSchema: obj(map[string]any{
			"text":     p("string", "Texte à taper"),
			"delay_ms": p("number", "Pause entre caractères (défaut 5 ms)"),
		}, "text"),
		handler: toolType,
	})

	register(&tool{
		Name:  "press_keys",
		Title: "Raccourci clavier",
		Description: "Appuie sur une touche ou une combinaison. Exemples : \"enter\", \"esc\", \"ctrl+c\", \"ctrl+shift+esc\", \"alt+tab\", \"win+r\", \"win+d\", \"alt+f4\", \"f5\", \"ctrl+alt+t\". " +
			"Plusieurs séquences séparées par des espaces : \"ctrl+a ctrl+c\". repeat: répéter. Touches : ctrl, alt, shift, win, enter, esc, tab, space, backspace, delete, insert, home, end, pageup, pagedown, up, down, left, right, f1-f24, a-z, 0-9, printscreen, capslock, numlock, volumeup, volumedown, mute, playpause, nexttrack, prevtrack, apps (menu contextuel). Ctrl+Alt+Suppr est impossible (sécurité Windows).",
		InputSchema: obj(map[string]any{
			"keys":   p("string", "Combinaison(s)"),
			"repeat": p("number", "Nombre de répétitions (défaut 1)"),
		}, "keys"),
		handler: toolKeys,
	})

	register(&tool{
		Name:        "cursor_position",
		Title:       "Position du curseur",
		Description: "Donne la position actuelle du curseur (coordonnées de la capture) et la taille de l'écran.",
		Annotations: ro(),
		handler: func(a args) (toolResult, error) {
			cx, cy := cursorPos()
			x, y := fromScreen(cx, cy)
			_, _, vw, vh, s := shotScale()
			return textResult("Curseur : x=%d y=%d (capture). Écran réel %dx%d, capture %dx%d.", x, y, vw, vh, int(float64(vw)/s), int(float64(vh)/s)), nil
		},
	})

	register(&tool{
		Name:        "list_windows",
		Title:       "Lister les fenêtres",
		Description: "Liste les fenêtres visibles : identifiant (hwnd), titre, programme, position (coordonnées de la capture), état. La première est la fenêtre active.",
		InputSchema: obj(map[string]any{"filter": p("string", "Ne garder que les titres/programmes contenant ce texte")}),
		Annotations: ro(),
		handler:     toolListWindows,
	})

	register(&tool{
		Name:  "window",
		Title: "Gérer une fenêtre",
		Description: "Agit sur une fenêtre désignée par hwnd (de list_windows) ou par un morceau de son titre/programme (title). " +
			"action: focus (mettre au premier plan), minimize, maximize, restore, close, move (x,y,width,height en coordonnées de la capture).",
		InputSchema: obj(map[string]any{
			"hwnd":   p("number", "Identifiant de fenêtre"),
			"title":  p("string", "Morceau du titre ou nom du programme (ex. chrome)"),
			"action": penum("Action", "focus", "minimize", "maximize", "restore", "close", "move"),
			"x":      p("number", ""), "y": p("number", ""), "width": p("number", ""), "height": p("number", ""),
		}, "action"),
		handler: toolWindow,
	})

	register(&tool{
		Name:  "open",
		Title: "Ouvrir",
		Description: "Ouvre un programme, un fichier, un dossier ou une URL comme un double-clic / Exécuter (Win+R). Exemples : \"notepad\", \"chrome\", \"https://youtube.com\", \"C:\\\\Users\", \"ms-settings:display\", \"control\", \"taskmgr\", \"explorer shell:Downloads\". " +
			"admin: true pour lancer en administrateur (l'utilisateur devra valider l'invite UAC, que PCPilot ne peut pas cliquer).",
		InputSchema: obj(map[string]any{
			"target": p("string", "Programme, chemin ou URL"),
			"args":   p("string", "Arguments éventuels"),
			"admin":  p("boolean", "Lancer en administrateur"),
		}, "target"),
		handler: toolOpen,
	})

	register(&tool{
		Name:  "run_command",
		Title: "Commande PowerShell / cmd",
		Description: "Exécute une commande et renvoie sa sortie (stdout+stderr) et son code de sortie. shell: powershell (défaut) ou cmd. " +
			"Idéal pour : installer (winget install ...), diagnostiquer (Get-Process, Get-EventLog, ipconfig, sfc), gérer fichiers/services/réseau/registre. " +
			"Ne pas lancer de programme interactif qui attend une saisie (utiliser open). Délai max timeout_s (défaut 120, max 1800).",
		InputSchema: obj(map[string]any{
			"command":   p("string", "Commande ou script"),
			"shell":     penum("Interpréteur", "powershell", "cmd"),
			"timeout_s": p("number", "Délai maximal en secondes"),
			"cwd":       p("string", "Dossier de travail"),
		}, "command"),
		handler: toolRun,
	})

	register(&tool{
		Name:        "clipboard_get",
		Title:       "Lire le presse-papiers",
		Description: "Renvoie le texte du presse-papiers.",
		Annotations: ro(),
		handler: func(a args) (toolResult, error) {
			out, _, err := runShell("powershell", "Get-Clipboard -Raw", 20*time.Second, "")
			if err != nil {
				return toolResult{}, err
			}
			return textResult("%s", strings.TrimRight(out, "\r\n")), nil
		},
	})

	register(&tool{
		Name:        "clipboard_set",
		Title:       "Écrire le presse-papiers",
		Description: "Place un texte dans le presse-papiers (puis press_keys ctrl+v pour coller : pratique pour les longs textes).",
		InputSchema: obj(map[string]any{"text": p("string", "Texte")}, "text"),
		handler: func(a args) (toolResult, error) {
			t := a.str("text", "")
			b64 := base64.StdEncoding.EncodeToString([]byte(t))
			cmd := fmt.Sprintf("Set-Clipboard -Value ([Text.Encoding]::UTF8.GetString([Convert]::FromBase64String('%s')))", b64)
			if _, code, err := runShell("powershell", cmd, 20*time.Second, ""); err != nil || code != 0 {
				return toolResult{}, fmt.Errorf("échec (code %d) %v", code, err)
			}
			return textResult("Presse-papiers rempli (%d caractères).", utf8.RuneCountInString(t)), nil
		},
	})

	register(&tool{
		Name:        "read_file",
		Title:       "Lire un fichier",
		Description: "Lit un fichier texte (UTF-8). Pour une image (png/jpg/gif/bmp/webp), la renvoie en image. offset/limit en lignes pour les gros fichiers. binary: true renvoie le contenu en base64.",
		InputSchema: obj(map[string]any{
			"path":   p("string", "Chemin complet"),
			"offset": p("number", "Première ligne (1 = début)"),
			"limit":  p("number", "Nombre de lignes max (défaut 2000)"),
			"binary": p("boolean", "Renvoyer en base64"),
		}, "path"),
		Annotations: ro(),
		handler:     toolReadFile,
	})

	register(&tool{
		Name:        "write_file",
		Title:       "Écrire un fichier",
		Description: "Crée ou remplace un fichier (dossiers créés au besoin). append: true pour ajouter à la fin. base64: true si content est en base64 (fichier binaire).",
		InputSchema: obj(map[string]any{
			"path":    p("string", "Chemin complet"),
			"content": p("string", "Contenu"),
			"append":  p("boolean", "Ajouter à la fin"),
			"base64":  p("boolean", "content est encodé en base64"),
		}, "path", "content"),
		handler: toolWriteFile,
	})

	register(&tool{
		Name:        "list_directory",
		Title:       "Lister un dossier",
		Description: "Liste le contenu d'un dossier (nom, type, taille, date). Chemins spéciaux acceptés : ~ (profil), ~/Desktop, ~/Downloads, ~/Documents.",
		InputSchema: obj(map[string]any{"path": p("string", "Dossier")}, "path"),
		Annotations: ro(),
		handler:     toolListDir,
	})

	register(&tool{
		Name:        "system_info",
		Title:       "Infos système",
		Description: "Résumé du PC : Windows, nom, utilisateur, écran, processeur, RAM, disques, batterie, réseau, fenêtre active, droits administrateur de PCPilot.",
		Annotations: ro(),
		handler:     toolSystemInfo,
	})

	register(&tool{
		Name:        "wait",
		Title:       "Attendre",
		Description: "Attend quelques secondes (chargement d'une page, installation...). Max 60 s.",
		InputSchema: obj(map[string]any{"seconds": p("number", "Durée (défaut 1)")}),
		Annotations: ro(),
		handler: func(a args) (toolResult, error) {
			s := a.num("seconds", 1)
			if s > 60 {
				s = 60
			}
			if s < 0 {
				s = 0
			}
			time.Sleep(time.Duration(s * float64(time.Second)))
			return textResult("Attendu %.1f s.", s), nil
		},
	})
}

func toolScreenshot(a args) (toolResult, error) {
	vx, vy, vw, vh, s := shotScale()
	format := a.str("format", "jpeg")
	q := int(a.num("quality", 80))
	if q < 30 {
		q = 30
	}
	if q > 95 {
		q = 95
	}
	cx, cy := cursorPos()
	if reg, ok := a["region"].(map[string]any); ok {
		ra := args(reg)
		rx, ry := toScreen(ra.num("x", 0), ra.num("y", 0))
		rw, rh := int(ra.num("width", 0)*s), int(ra.num("height", 0)*s)
		if rw <= 0 || rh <= 0 {
			return toolResult{}, fmt.Errorf("region : width et height doivent être > 0")
		}
		// Bornage à l'écran.
		if rx < vx {
			rx = vx
		}
		if ry < vy {
			ry = vy
		}
		if rx+rw > vx+vw {
			rw = vx + vw - rx
		}
		if ry+rh > vy+vh {
			rh = vy + vh - ry
		}
		img, err := captureScreen(rx, ry, rw, rh)
		if err != nil {
			return toolResult{}, err
		}
		drawCursor(img, cx-rx, cy-ry)
		// Agrandi pour rester lisible, plafonné.
		if img.Bounds().Dx() > maxShotWidth || img.Bounds().Dy() > maxShotHeight {
			f := math.Max(float64(img.Bounds().Dx())/maxShotWidth, float64(img.Bounds().Dy())/maxShotHeight)
			img = downscale(img, int(float64(img.Bounds().Dx())/f), int(float64(img.Bounds().Dy())/f))
		}
		data, mime, err := encodeImage(img, format, q)
		if err != nil {
			return toolResult{}, err
		}
		return toolResult{Content: []content{
			{Type: "image", Data: data, MimeType: mime},
			{Type: "text", Text: fmt.Sprintf("Zoom sur la zone x=%v y=%v %vx%v (coordonnées plein écran). Image %dx%d. Pour cliquer, utiliser les coordonnées plein écran.", reg["x"], reg["y"], reg["width"], reg["height"], img.Bounds().Dx(), img.Bounds().Dy())},
		}}, nil
	}
	img, err := captureScreen(vx, vy, vw, vh)
	if err != nil {
		return toolResult{}, err
	}
	drawCursor(img, cx-vx, cy-vy)
	dw, dh := int(math.Round(float64(vw)/s)), int(math.Round(float64(vh)/s))
	img = downscale(img, dw, dh)
	data, mime, err := encodeImage(img, format, q)
	if err != nil {
		return toolResult{}, err
	}
	px, py := fromScreen(cx, cy)
	info := fmt.Sprintf("Écran %dx%d (image %dx%d). Curseur en x=%d y=%d.", vw, vh, dw, dh, px, py)
	if t := foregroundTitle(); t != "" {
		info += " Fenêtre active : « " + t + " »."
	}
	return toolResult{Content: []content{{Type: "image", Data: data, MimeType: mime}, {Type: "text", Text: info}}}, nil
}

func withModifiers(mods string, fn func() error) error {
	if strings.TrimSpace(mods) == "" {
		return fn()
	}
	var vks []keyCode
	for _, m := range strings.Split(strings.ToLower(mods), "+") {
		k, ok := keyByName(strings.TrimSpace(m))
		if !ok {
			return fmt.Errorf("modificateur inconnu : %s", m)
		}
		vks = append(vks, k)
	}
	for _, k := range vks {
		keyEvent(k, true)
	}
	err := fn()
	for i := len(vks) - 1; i >= 0; i-- {
		keyEvent(vks[i], false)
	}
	return err
}

func toolClick(a args) (toolResult, error) {
	x, y, err := a.point()
	if err != nil {
		return toolResult{}, err
	}
	btn := a.str("button", "left")
	n := int(a.num("clicks", 1))
	if n < 1 {
		n = 1
	}
	if n > 3 {
		n = 3
	}
	if err := setCursor(x, y); err != nil {
		return toolResult{}, err
	}
	time.Sleep(30 * time.Millisecond)
	err = withModifiers(a.str("modifiers", ""), func() error {
		for i := 0; i < n; i++ {
			if err := mouseButton(btn, true); err != nil {
				return err
			}
			time.Sleep(15 * time.Millisecond)
			if err := mouseButton(btn, false); err != nil {
				return err
			}
			time.Sleep(40 * time.Millisecond)
		}
		return nil
	})
	if err != nil {
		return toolResult{}, err
	}
	return textResult("Clic %s ×%d en (%v, %v).", btn, n, a["x"], a["y"]), nil
}

func toolDrag(a args) (toolResult, error) {
	x, y, err := a.point()
	if err != nil {
		return toolResult{}, err
	}
	tx, ty := toScreen(a.num("to_x", 0), a.num("to_y", 0))
	btn := a.str("button", "left")
	setCursor(x, y)
	time.Sleep(50 * time.Millisecond)
	mouseButton(btn, true)
	time.Sleep(80 * time.Millisecond)
	steps := 20
	for i := 1; i <= steps; i++ {
		setCursor(x+(tx-x)*i/steps, y+(ty-y)*i/steps)
		time.Sleep(12 * time.Millisecond)
	}
	time.Sleep(80 * time.Millisecond)
	mouseButton(btn, false)
	return textResult("Glissé de (%v,%v) à (%v,%v).", a["x"], a["y"], a["to_x"], a["to_y"]), nil
}

func toolScroll(a args) (toolResult, error) {
	if a.has("x") && a.has("y") {
		x, y, _ := a.point()
		setCursor(x, y)
		time.Sleep(30 * time.Millisecond)
	}
	n := int(a.num("amount", 3))
	if err := mouseWheel(n, a.boolean("horizontal", false)); err != nil {
		return toolResult{}, err
	}
	return textResult("Défilement de %d crans.", n), nil
}

func toolType(a args) (toolResult, error) {
	t, ok := a["text"].(string)
	if !ok {
		return toolResult{}, fmt.Errorf("paramètre « text » obligatoire")
	}
	d := time.Duration(a.num("delay_ms", 5)) * time.Millisecond
	if err := typeText(t, d); err != nil {
		return toolResult{}, err
	}
	return textResult("Tapé %d caractères.", utf8.RuneCountInString(t)), nil
}

func toolKeys(a args) (toolResult, error) {
	s, err := a.reqStr("keys")
	if err != nil {
		return toolResult{}, err
	}
	rep := int(a.num("repeat", 1))
	if rep < 1 {
		rep = 1
	}
	if rep > 200 {
		rep = 200
	}
	var combos [][]keyCode
	for _, combo := range strings.Fields(strings.ToLower(s)) {
		var ks []keyCode
		names := strings.Split(combo, "+")
		if strings.HasSuffix(combo, "++") { // « ctrl++ » = Ctrl et touche +
			names = append(strings.Split(strings.TrimSuffix(combo, "++"), "+"), "plus")
		}
		for _, n := range names {
			if n == "" {
				continue
			}
			k, ok := keyByName(n)
			if !ok {
				return toolResult{}, fmt.Errorf("touche inconnue : « %s »", n)
			}
			ks = append(ks, k)
		}
		combos = append(combos, ks)
	}
	for r := 0; r < rep; r++ {
		for _, ks := range combos {
			for _, k := range ks {
				keyEvent(k, true)
				time.Sleep(10 * time.Millisecond)
			}
			for i := len(ks) - 1; i >= 0; i-- {
				keyEvent(ks[i], false)
				time.Sleep(10 * time.Millisecond)
			}
			time.Sleep(40 * time.Millisecond)
		}
	}
	return textResult("Touches envoyées : %s (×%d).", s, rep), nil
}

func toolListWindows(a args) (toolResult, error) {
	ws, err := listWindows()
	if err != nil {
		return toolResult{}, err
	}
	f := strings.ToLower(a.str("filter", ""))
	var b strings.Builder
	n := 0
	for _, w := range ws {
		if f != "" && !strings.Contains(strings.ToLower(w.Title+" "+w.Process), f) {
			continue
		}
		x, y := fromScreen(w.X, w.Y)
		_, _, _, _, s := shotScale()
		fmt.Fprintf(&b, "hwnd=%d  « %s »  [%s]  x=%d y=%d %dx%d %s\n", w.Hwnd, w.Title, w.Process, x, y,
			int(float64(w.W)/s), int(float64(w.H)/s), w.State)
		n++
	}
	if n == 0 {
		return textResult("Aucune fenêtre trouvée."), nil
	}
	return textResult("%d fenêtre(s) :\n%s", n, b.String()), nil
}

func findWindow(a args) (winInfo, error) {
	ws, err := listWindows()
	if err != nil {
		return winInfo{}, err
	}
	if a.has("hwnd") {
		h := uintptr(a.num("hwnd", 0))
		for _, w := range ws {
			if w.Hwnd == h {
				return w, nil
			}
		}
		return winInfo{Hwnd: h}, nil // fenêtre masquée : on tente quand même
	}
	t := strings.ToLower(a.str("title", ""))
	if t == "" {
		return winInfo{}, fmt.Errorf("donner hwnd ou title")
	}
	for _, w := range ws {
		if strings.Contains(strings.ToLower(w.Title), t) || strings.Contains(strings.ToLower(w.Process), t) {
			return w, nil
		}
	}
	return winInfo{}, fmt.Errorf("aucune fenêtre ne correspond à « %s »", t)
}

func toolWindow(a args) (toolResult, error) {
	w, err := findWindow(a)
	if err != nil {
		return toolResult{}, err
	}
	act := a.str("action", "focus")
	var x, y, wd, ht int
	if act == "move" {
		_, _, _, _, s := shotScale()
		x, y = toScreen(a.num("x", 0), a.num("y", 0))
		wd, ht = int(a.num("width", 0)*s), int(a.num("height", 0)*s)
	}
	if err := windowAction(w.Hwnd, act, x, y, wd, ht); err != nil {
		return toolResult{}, err
	}
	return textResult("%s effectué sur « %s ».", act, w.Title), nil
}

func toolOpen(a args) (toolResult, error) {
	t, err := a.reqStr("target")
	if err != nil {
		return toolResult{}, err
	}
	params := a.str("args", "")
	// « explorer shell:Downloads » : programme + arguments dans target.
	if params == "" && !strings.Contains(t, "://") && !fileExists(t) {
		if i := strings.Index(t, " "); i > 0 && !strings.Contains(t[:i], "\\") {
			t, params = t[:i], strings.TrimSpace(t[i+1:])
		}
	}
	verb := "open"
	if a.boolean("admin", false) {
		verb = "runas"
	}
	if err := shellOpen(expandPath(t), params, verb); err != nil {
		return toolResult{}, err
	}
	time.Sleep(300 * time.Millisecond)
	msg := "Ouvert : " + t
	if verb == "runas" {
		msg += " (une invite UAC attend peut-être la validation de l'utilisateur)"
	}
	return textResult("%s", msg), nil
}

func toolRun(a args) (toolResult, error) {
	c, err := a.reqStr("command")
	if err != nil {
		return toolResult{}, err
	}
	to := a.num("timeout_s", 120)
	if to > 1800 {
		to = 1800
	}
	if to < 1 {
		to = 1
	}
	out, code, err := runShell(a.str("shell", "powershell"), c, time.Duration(to)*time.Second, expandPath(a.str("cwd", "")))
	const max = 60000
	if len(out) > max {
		out = out[:max/2] + "\n…[sortie tronquée]…\n" + out[len(out)-max/2:]
	}
	res := textResult("Code de sortie : %d\n%s", code, out)
	if err != nil {
		res = textResult("Code de sortie : %d (%v)\n%s", code, err, out)
		res.IsError = true
	}
	return res, nil
}

func expandPath(pth string) string {
	if pth == "~" || strings.HasPrefix(pth, "~/") || strings.HasPrefix(pth, "~\\") {
		h, _ := os.UserHomeDir()
		return filepath.Join(h, pth[1:])
	}
	return os.ExpandEnv(pth)
}

func fileExists(pth string) bool { _, err := os.Stat(expandPath(pth)); return err == nil }

func toolReadFile(a args) (toolResult, error) {
	pth, err := a.reqStr("path")
	if err != nil {
		return toolResult{}, err
	}
	pth = expandPath(pth)
	st, err := os.Stat(pth)
	if err != nil {
		return toolResult{}, err
	}
	if st.IsDir() {
		return toolListDir(args{"path": pth})
	}
	if st.Size() > 50<<20 {
		return toolResult{}, fmt.Errorf("fichier trop gros (%d Mo), utiliser run_command", st.Size()>>20)
	}
	data, err := os.ReadFile(pth)
	if err != nil {
		return toolResult{}, err
	}
	ext := strings.ToLower(filepath.Ext(pth))
	imgMime := map[string]string{".png": "image/png", ".jpg": "image/jpeg", ".jpeg": "image/jpeg", ".gif": "image/gif", ".webp": "image/webp"}
	if m, ok := imgMime[ext]; ok && len(data) < 8<<20 {
		return toolResult{Content: []content{{Type: "image", Data: base64.StdEncoding.EncodeToString(data), MimeType: m}, {Type: "text", Text: pth}}}, nil
	}
	if a.boolean("binary", false) {
		if len(data) > 5<<20 {
			return toolResult{}, fmt.Errorf("trop gros pour base64 (max 5 Mo)")
		}
		return textResult("%s", base64.StdEncoding.EncodeToString(data)), nil
	}
	text := decodeText(data)
	lines := strings.Split(text, "\n")
	off := int(a.num("offset", 1))
	if off < 1 {
		off = 1
	}
	lim := int(a.num("limit", 2000))
	if off > len(lines) {
		return textResult("(fin du fichier : %d lignes)", len(lines)), nil
	}
	end := off - 1 + lim
	if end > len(lines) {
		end = len(lines)
	}
	out := strings.Join(lines[off-1:end], "\n")
	if len(out) > 200000 {
		out = out[:200000] + "\n…[tronqué]"
	}
	hdr := ""
	if off > 1 || end < len(lines) {
		hdr = fmt.Sprintf("[lignes %d à %d sur %d]\n", off, end, len(lines))
	}
	return textResult("%s%s", hdr, out), nil
}

// UTF-16 (fichiers Windows) ou UTF-8.
func decodeText(b []byte) string {
	if len(b) >= 2 && b[0] == 0xFF && b[1] == 0xFE {
		u := make([]uint16, (len(b)-2)/2)
		for i := range u {
			u[i] = uint16(b[2+2*i]) | uint16(b[3+2*i])<<8
		}
		return string(utf16Decode(u))
	}
	if len(b) >= 3 && b[0] == 0xEF && b[1] == 0xBB && b[2] == 0xBF {
		b = b[3:]
	}
	return string(b)
}

func toolWriteFile(a args) (toolResult, error) {
	pth, err := a.reqStr("path")
	if err != nil {
		return toolResult{}, err
	}
	pth = expandPath(pth)
	c, _ := a["content"].(string)
	data := []byte(c)
	if a.boolean("base64", false) {
		if data, err = base64.StdEncoding.DecodeString(c); err != nil {
			return toolResult{}, fmt.Errorf("base64 invalide : %v", err)
		}
	}
	if err := os.MkdirAll(filepath.Dir(pth), 0o755); err != nil {
		return toolResult{}, err
	}
	flag := os.O_CREATE | os.O_WRONLY | os.O_TRUNC
	if a.boolean("append", false) {
		flag = os.O_CREATE | os.O_WRONLY | os.O_APPEND
	}
	f, err := os.OpenFile(pth, flag, 0o644)
	if err != nil {
		return toolResult{}, err
	}
	defer f.Close()
	if _, err := f.Write(data); err != nil {
		return toolResult{}, err
	}
	return textResult("Écrit %d octets dans %s.", len(data), pth), nil
}

func toolListDir(a args) (toolResult, error) {
	pth, err := a.reqStr("path")
	if err != nil {
		return toolResult{}, err
	}
	pth = expandPath(pth)
	ents, err := os.ReadDir(pth)
	if err != nil {
		return toolResult{}, err
	}
	sort.Slice(ents, func(i, j int) bool {
		if ents[i].IsDir() != ents[j].IsDir() {
			return ents[i].IsDir()
		}
		return strings.ToLower(ents[i].Name()) < strings.ToLower(ents[j].Name())
	})
	var b strings.Builder
	fmt.Fprintf(&b, "%s (%d éléments)\n", pth, len(ents))
	for i, e := range ents {
		if i >= 1000 {
			fmt.Fprintf(&b, "… %d autres\n", len(ents)-1000)
			break
		}
		info, err := e.Info()
		if err != nil {
			continue
		}
		if e.IsDir() {
			fmt.Fprintf(&b, "[dossier] %s   %s\n", e.Name(), info.ModTime().Format("2006-01-02 15:04"))
		} else {
			fmt.Fprintf(&b, "          %s   %s   %s\n", e.Name(), humanSize(info.Size()), info.ModTime().Format("2006-01-02 15:04"))
		}
	}
	return textResult("%s", b.String()), nil
}

func humanSize(n int64) string {
	switch {
	case n >= 1<<30:
		return fmt.Sprintf("%.1f Go", float64(n)/(1<<30))
	case n >= 1<<20:
		return fmt.Sprintf("%.1f Mo", float64(n)/(1<<20))
	case n >= 1<<10:
		return fmt.Sprintf("%.0f Ko", float64(n)/(1<<10))
	}
	return fmt.Sprintf("%d o", n)
}

func toolSystemInfo(a args) (toolResult, error) {
	_, _, vw, vh, _ := shotScale()
	var b strings.Builder
	fmt.Fprintf(&b, "PCPilot %s (%s/%s), administrateur : %v\n", version, runtime.GOOS, runtime.GOARCH, isAdmin())
	fmt.Fprintf(&b, "Écran virtuel : %dx%d pixels\n", vw, vh)
	if t := foregroundTitle(); t != "" {
		fmt.Fprintf(&b, "Fenêtre active : %s\n", t)
	}
	ps := `$o=Get-CimInstance Win32_OperatingSystem; $c=Get-CimInstance Win32_Processor | Select-Object -First 1;
"Windows : $($o.Caption) $($o.Version) ($($o.OSArchitecture))"
"Ordinateur : $env:COMPUTERNAME  Utilisateur : $env:USERNAME"
"Processeur : $($c.Name.Trim())"
"RAM : {0:N1} Go libres sur {1:N1} Go" -f ($o.FreePhysicalMemory/1MB), ($o.TotalVisibleMemorySize/1MB)
"Démarré le : $($o.LastBootUpTime)"
Get-CimInstance Win32_LogicalDisk -Filter "DriveType=3" | ForEach-Object { "Disque $($_.DeviceID) {0:N1} Go libres sur {1:N1} Go" -f ($_.FreeSpace/1GB), ($_.Size/1GB) }
Get-CimInstance Win32_VideoController | ForEach-Object { "Carte graphique : $($_.Name)" }
$bat=Get-CimInstance Win32_Battery -ErrorAction SilentlyContinue; if($bat){ "Batterie : $($bat.EstimatedChargeRemaining) %" }
Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue | Where-Object { $_.IPAddress -notlike '127.*' -and $_.IPAddress -notlike '169.254*' } | ForEach-Object { "Réseau : $($_.InterfaceAlias) $($_.IPAddress)" }`
	out, _, err := runShell("powershell", ps, 40*time.Second, "")
	if err != nil {
		fmt.Fprintf(&b, "(détails indisponibles : %v)\n", err)
	}
	b.WriteString(out)
	return textResult("%s", b.String()), nil
}

func utf16Decode(u []uint16) []rune {
	var out []rune
	for i := 0; i < len(u); i++ {
		c := u[i]
		if c >= 0xD800 && c < 0xDC00 && i+1 < len(u) && u[i+1] >= 0xDC00 && u[i+1] < 0xE000 {
			out = append(out, rune((uint32(c)-0xD800)<<10|(uint32(u[i+1])-0xDC00))+0x10000)
			i++
			continue
		}
		out = append(out, rune(c))
	}
	return out
}
