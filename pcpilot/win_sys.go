//go:build windows

package main

// Fonctions système Windows (Win32 via syscall, sans cgo ni dépendance).

import (
	"context"
	"encoding/base64"
	"fmt"
	"image"
	"os/exec"
	"path/filepath"
	"runtime"
	"strings"
	"syscall"
	"time"
	"unicode/utf16"
	"unsafe"
)

var (
	user32   = syscall.NewLazyDLL("user32.dll")
	gdi32    = syscall.NewLazyDLL("gdi32.dll")
	kernel32 = syscall.NewLazyDLL("kernel32.dll")
	shell32  = syscall.NewLazyDLL("shell32.dll")
	shcore   = syscall.NewLazyDLL("shcore.dll")

	pSetProcessDpiAwarenessContext = user32.NewProc("SetProcessDpiAwarenessContext")
	pSetProcessDPIAware            = user32.NewProc("SetProcessDPIAware")
	pSetProcessDpiAwareness        = shcore.NewProc("SetProcessDpiAwareness")
	pGetSystemMetrics              = user32.NewProc("GetSystemMetrics")
	pGetDC                         = user32.NewProc("GetDC")
	pReleaseDC                     = user32.NewProc("ReleaseDC")
	pSetCursorPos                  = user32.NewProc("SetCursorPos")
	pGetCursorPos                  = user32.NewProc("GetCursorPos")
	pSendInput                     = user32.NewProc("SendInput")
	pMapVirtualKeyW                = user32.NewProc("MapVirtualKeyW")
	pEnumWindows                   = user32.NewProc("EnumWindows")
	pIsWindowVisible               = user32.NewProc("IsWindowVisible")
	pIsIconic                      = user32.NewProc("IsIconic")
	pIsZoomed                      = user32.NewProc("IsZoomed")
	pGetWindowTextW                = user32.NewProc("GetWindowTextW")
	pGetWindowTextLengthW          = user32.NewProc("GetWindowTextLengthW")
	pGetWindowRect                 = user32.NewProc("GetWindowRect")
	pGetWindowThreadProcessId      = user32.NewProc("GetWindowThreadProcessId")
	pGetForegroundWindow           = user32.NewProc("GetForegroundWindow")
	pSetForegroundWindow           = user32.NewProc("SetForegroundWindow")
	pBringWindowToTop              = user32.NewProc("BringWindowToTop")
	pShowWindow                    = user32.NewProc("ShowWindow")
	pPostMessageW                  = user32.NewProc("PostMessageW")
	pMoveWindow                    = user32.NewProc("MoveWindow")
	pGetWindowLongW                = user32.NewProc("GetWindowLongW")
	pGetWindow                     = user32.NewProc("GetWindow")
	pAttachThreadInput             = user32.NewProc("AttachThreadInput")
	pRegisterHotKey                = user32.NewProc("RegisterHotKey")
	pGetMessageW                   = user32.NewProc("GetMessageW")
	pMessageBeep                   = user32.NewProc("MessageBeep")

	pCreateCompatibleDC     = gdi32.NewProc("CreateCompatibleDC")
	pCreateCompatibleBitmap = gdi32.NewProc("CreateCompatibleBitmap")
	pSelectObject           = gdi32.NewProc("SelectObject")
	pBitBlt                 = gdi32.NewProc("BitBlt")
	pGetDIBits              = gdi32.NewProc("GetDIBits")
	pDeleteObject           = gdi32.NewProc("DeleteObject")
	pDeleteDC               = gdi32.NewProc("DeleteDC")

	pOpenProcess                = kernel32.NewProc("OpenProcess")
	pCloseHandle                = kernel32.NewProc("CloseHandle")
	pQueryFullProcessImageNameW = kernel32.NewProc("QueryFullProcessImageNameW")
	pGetCurrentThreadId         = kernel32.NewProc("GetCurrentThreadId")
	pGetConsoleWindow           = kernel32.NewProc("GetConsoleWindow")

	pShellExecuteW = shell32.NewProc("ShellExecuteW")
	pIsUserAnAdmin = shell32.NewProc("IsUserAnAdmin")
)

func init() {
	// Coordonnées en vrais pixels, quelle que soit la mise à l'échelle (125 %, 150 %...).
	if pSetProcessDpiAwarenessContext.Find() == nil {
		if r, _, _ := pSetProcessDpiAwarenessContext.Call(^uintptr(3)); r != 0 { // -4 = PER_MONITOR_AWARE_V2
			return
		}
	}
	if pSetProcessDpiAwareness.Find() == nil {
		if r, _, _ := pSetProcessDpiAwareness.Call(2); r == 0 {
			return
		}
	}
	pSetProcessDPIAware.Call()
}

func u16(s string) *uint16 { p, _ := syscall.UTF16PtrFromString(s); return p }

func screenRect() (x, y, w, h int) {
	gm := func(i uintptr) int { r, _, _ := pGetSystemMetrics.Call(i); return int(int32(r)) }
	x, y, w, h = gm(76), gm(77), gm(78), gm(79)
	if w <= 0 || h <= 0 {
		x, y, w, h = 0, 0, gm(0), gm(1)
	}
	return
}

type bitmapInfoHeader struct {
	Size          uint32
	Width         int32
	Height        int32
	Planes        uint16
	BitCount      uint16
	Compression   uint32
	SizeImage     uint32
	XPelsPerMeter int32
	YPelsPerMeter int32
	ClrUsed       uint32
	ClrImportant  uint32
}

func captureScreen(x, y, w, h int) (*image.RGBA, error) {
	if w <= 0 || h <= 0 {
		return nil, fmt.Errorf("zone vide")
	}
	hdc, _, _ := pGetDC.Call(0)
	if hdc == 0 {
		return nil, fmt.Errorf("GetDC a échoué (session verrouillée ?)")
	}
	defer pReleaseDC.Call(0, hdc)
	mem, _, _ := pCreateCompatibleDC.Call(hdc)
	if mem == 0 {
		return nil, fmt.Errorf("CreateCompatibleDC a échoué")
	}
	defer pDeleteDC.Call(mem)
	bmp, _, _ := pCreateCompatibleBitmap.Call(hdc, uintptr(w), uintptr(h))
	if bmp == 0 {
		return nil, fmt.Errorf("CreateCompatibleBitmap a échoué")
	}
	defer pDeleteObject.Call(bmp)
	old, _, _ := pSelectObject.Call(mem, bmp)
	const SRCCOPY, CAPTUREBLT = 0x00CC0020, 0x40000000
	r, _, _ := pBitBlt.Call(mem, 0, 0, uintptr(w), uintptr(h), hdc, uintptr(int32(x)), uintptr(int32(y)), SRCCOPY|CAPTUREBLT)
	pSelectObject.Call(mem, old)
	if r == 0 {
		return nil, fmt.Errorf("BitBlt a échoué (écran verrouillé ou bureau sécurisé UAC ?)")
	}
	bi := bitmapInfoHeader{Width: int32(w), Height: -int32(h), Planes: 1, BitCount: 32}
	bi.Size = uint32(unsafe.Sizeof(bi))
	img := image.NewRGBA(image.Rect(0, 0, w, h))
	r, _, _ = pGetDIBits.Call(mem, bmp, 0, uintptr(h), uintptr(unsafe.Pointer(&img.Pix[0])), uintptr(unsafe.Pointer(&bi)), 0)
	if r == 0 {
		return nil, fmt.Errorf("GetDIBits a échoué")
	}
	// BGRA -> RGBA
	px := img.Pix
	for i := 0; i < len(px); i += 4 {
		px[i], px[i+2], px[i+3] = px[i+2], px[i], 255
	}
	return img, nil
}

type point struct{ X, Y int32 }

func cursorPos() (int, int) {
	var p point
	pGetCursorPos.Call(uintptr(unsafe.Pointer(&p)))
	return int(p.X), int(p.Y)
}

func setCursor(x, y int) error {
	r, _, err := pSetCursorPos.Call(uintptr(int32(x)), uintptr(int32(y)))
	if r == 0 {
		return fmt.Errorf("SetCursorPos : %v", err)
	}
	return nil
}

// Structures INPUT de SendInput (64 bits : 40 octets).
type mouseInput struct {
	Type      uint32
	_         uint32
	Dx, Dy    int32
	MouseData uint32
	Flags     uint32
	Time      uint32
	_         uint32
	ExtraInfo uintptr
}

type keybdInput struct {
	Type      uint32
	_         uint32
	Vk, Scan  uint16
	Flags     uint32
	Time      uint32
	_         uint32
	ExtraInfo uintptr
	_         [8]byte
}

func sendInput(ptr unsafe.Pointer, n int, size uintptr) error {
	r, _, err := pSendInput.Call(uintptr(n), uintptr(ptr), size)
	if int(r) != n {
		return fmt.Errorf("SendInput bloqué (%v) — fenêtre administrateur ou bureau sécurisé ? Relancer PCPilot en administrateur", err)
	}
	return nil
}

func sendMouse(flags uint32, data int32) error {
	in := mouseInput{Type: 0, Flags: flags, MouseData: uint32(data)}
	return sendInput(unsafe.Pointer(&in), 1, unsafe.Sizeof(in))
}

func mouseButton(btn string, down bool) error {
	var f uint32
	switch btn {
	case "left", "":
		f = 0x0002
	case "right":
		f = 0x0008
	case "middle":
		f = 0x0020
	default:
		return fmt.Errorf("bouton inconnu : %s", btn)
	}
	if !down {
		f <<= 1
	}
	return sendMouse(f, 0)
}

func mouseWheel(n int, horizontal bool) error {
	if horizontal {
		return sendMouse(0x1000, int32(n*120))
	}
	return sendMouse(0x0800, int32(-n*120))
}

func keyEvent(k keyCode, down bool) error {
	scan, _, _ := pMapVirtualKeyW.Call(uintptr(k.vk), 0)
	in := keybdInput{Type: 1, Vk: k.vk, Scan: uint16(scan)}
	if k.ext {
		in.Flags |= 0x1
	}
	if !down {
		in.Flags |= 0x2
	}
	return sendInput(unsafe.Pointer(&in), 1, unsafe.Sizeof(in))
}

func typeText(s string, delay time.Duration) error {
	s = strings.ReplaceAll(s, "\r\n", "\n")
	for _, r := range s {
		switch r {
		case '\n':
			keyEvent(keyCode{0x0D, false}, true)
			if err := keyEvent(keyCode{0x0D, false}, false); err != nil {
				return err
			}
		case '\t':
			keyEvent(keyCode{0x09, false}, true)
			if err := keyEvent(keyCode{0x09, false}, false); err != nil {
				return err
			}
		default:
			units := utf16.Encode([]rune{r})
			ins := make([]keybdInput, 0, len(units)*2)
			for _, u := range units {
				ins = append(ins, keybdInput{Type: 1, Scan: u, Flags: 0x4})
			}
			for _, u := range units {
				ins = append(ins, keybdInput{Type: 1, Scan: u, Flags: 0x4 | 0x2})
			}
			if err := sendInput(unsafe.Pointer(&ins[0]), len(ins), unsafe.Sizeof(ins[0])); err != nil {
				return err
			}
		}
		if delay > 0 {
			time.Sleep(delay)
		}
	}
	return nil
}

// ---------- Fenêtres ----------

type rect struct{ L, T, R, B int32 }

func windowText(h uintptr) string {
	n, _, _ := pGetWindowTextLengthW.Call(h)
	if n == 0 {
		return ""
	}
	buf := make([]uint16, n+1)
	pGetWindowTextW.Call(h, uintptr(unsafe.Pointer(&buf[0])), n+1)
	return syscall.UTF16ToString(buf)
}

func processName(h uintptr) string {
	var pid uint32
	pGetWindowThreadProcessId.Call(h, uintptr(unsafe.Pointer(&pid)))
	ph, _, _ := pOpenProcess.Call(0x1000, 0, uintptr(pid))
	if ph == 0 {
		return fmt.Sprintf("pid %d", pid)
	}
	defer pCloseHandle.Call(ph)
	buf := make([]uint16, 1024)
	n := uint32(len(buf))
	if r, _, _ := pQueryFullProcessImageNameW.Call(ph, 0, uintptr(unsafe.Pointer(&buf[0])), uintptr(unsafe.Pointer(&n))); r == 0 {
		return fmt.Sprintf("pid %d", pid)
	}
	return filepath.Base(syscall.UTF16ToString(buf[:n]))
}

var enumResult []uintptr
var enumCB = syscall.NewCallback(func(h, _ uintptr) uintptr {
	enumResult = append(enumResult, h)
	return 1
})

func listWindows() ([]winInfo, error) {
	enumResult = nil
	pEnumWindows.Call(enumCB, 0)
	fg, _, _ := pGetForegroundWindow.Call()
	var out []winInfo
	for _, h := range enumResult {
		if v, _, _ := pIsWindowVisible.Call(h); v == 0 {
			continue
		}
		t := windowText(h)
		if t == "" {
			continue
		}
		// Ignorer les fenêtres outils / possédées et les fenêtres invisibles (cloaked) les plus courantes.
		ex, _, _ := pGetWindowLongW.Call(h, ^uintptr(19)) // GWL_EXSTYLE = -20
		if ex&0x80 != 0 {                                 // WS_EX_TOOLWINDOW
			continue
		}
		if owner, _, _ := pGetWindow.Call(h, 4); owner != 0 { // GW_OWNER
			continue
		}
		var r rect
		pGetWindowRect.Call(h, uintptr(unsafe.Pointer(&r)))
		st := "normale"
		if ic, _, _ := pIsIconic.Call(h); ic != 0 {
			st = "réduite"
		} else if z, _, _ := pIsZoomed.Call(h); z != 0 {
			st = "agrandie"
		}
		w := winInfo{Hwnd: h, Title: t, Process: processName(h), X: int(r.L), Y: int(r.T), W: int(r.R - r.L), H: int(r.B - r.T), State: st}
		if h == fg {
			w.State += ", ACTIVE"
			out = append([]winInfo{w}, out...)
		} else {
			out = append(out, w)
		}
	}
	return out, nil
}

func foregroundTitle() string {
	h, _, _ := pGetForegroundWindow.Call()
	if h == 0 {
		return ""
	}
	return windowText(h)
}

func focusWindow(h uintptr) error {
	if ic, _, _ := pIsIconic.Call(h); ic != 0 {
		pShowWindow.Call(h, 9) // SW_RESTORE
	}
	fg, _, _ := pGetForegroundWindow.Call()
	fgThread, _, _ := pGetWindowThreadProcessId.Call(fg, 0)
	me, _, _ := pGetCurrentThreadId.Call()
	if fgThread != 0 && fgThread != me {
		pAttachThreadInput.Call(me, fgThread, 1)
		defer pAttachThreadInput.Call(me, fgThread, 0)
	}
	// Un appui sur Alt débloque la règle Windows qui empêche de voler le premier plan.
	keyEvent(keyCode{0x12, false}, true)
	keyEvent(keyCode{0x12, false}, false)
	pBringWindowToTop.Call(h)
	r, _, _ := pSetForegroundWindow.Call(h)
	time.Sleep(100 * time.Millisecond)
	if now, _, _ := pGetForegroundWindow.Call(); now != h && r == 0 {
		return fmt.Errorf("Windows a refusé de mettre la fenêtre au premier plan (cliquer dessus à la place)")
	}
	return nil
}

func windowAction(h uintptr, act string, x, y, w, ht int) error {
	switch act {
	case "focus":
		return focusWindow(h)
	case "minimize":
		pShowWindow.Call(h, 6)
	case "maximize":
		pShowWindow.Call(h, 3)
	case "restore":
		pShowWindow.Call(h, 9)
	case "close":
		pPostMessageW.Call(h, 0x0010, 0, 0) // WM_CLOSE
	case "move":
		if w <= 0 || ht <= 0 {
			var r rect
			pGetWindowRect.Call(h, uintptr(unsafe.Pointer(&r)))
			if w <= 0 {
				w = int(r.R - r.L)
			}
			if ht <= 0 {
				ht = int(r.B - r.T)
			}
		}
		pShowWindow.Call(h, 9)
		if r, _, err := pMoveWindow.Call(h, uintptr(int32(x)), uintptr(int32(y)), uintptr(int32(w)), uintptr(int32(ht)), 1); r == 0 {
			return fmt.Errorf("MoveWindow : %v", err)
		}
	default:
		return fmt.Errorf("action inconnue : %s", act)
	}
	return nil
}

// ---------- Programmes ----------

func shellOpen(target, params, verb string) error {
	var pp *uint16
	if params != "" {
		pp = u16(params)
	}
	r, _, _ := pShellExecuteW.Call(0, uintptr(unsafe.Pointer(u16(verb))), uintptr(unsafe.Pointer(u16(target))), uintptr(unsafe.Pointer(pp)), 0, 1)
	if r <= 32 {
		msgs := map[uintptr]string{2: "fichier introuvable", 3: "chemin introuvable", 5: "accès refusé ou UAC refusée", 31: "aucune application associée"}
		m := msgs[r]
		if m == "" {
			m = fmt.Sprintf("code %d", r)
		}
		return fmt.Errorf("impossible d'ouvrir « %s » : %s", target, m)
	}
	return nil
}

func runShell(shell, command string, timeout time.Duration, cwd string) (string, int, error) {
	ctx, cancel := context.WithTimeout(context.Background(), timeout)
	defer cancel()
	var cmd *exec.Cmd
	if shell == "cmd" {
		cmd = exec.CommandContext(ctx, "cmd.exe")
		cmd.SysProcAttr = &syscall.SysProcAttr{HideWindow: true, CreationFlags: 0x08000000, CmdLine: `cmd.exe /d /s /c "chcp 65001>nul & ` + command + `"`}
	} else {
		script := "$ProgressPreference='SilentlyContinue'; [Console]::OutputEncoding=[Text.Encoding]::UTF8; $OutputEncoding=[Text.Encoding]::UTF8\n" + command
		enc := utf16.Encode([]rune(script))
		b := make([]byte, len(enc)*2)
		for i, v := range enc {
			b[2*i], b[2*i+1] = byte(v), byte(v>>8)
		}
		cmd = exec.CommandContext(ctx, "powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass",
			"-EncodedCommand", base64.StdEncoding.EncodeToString(b))
		cmd.SysProcAttr = &syscall.SysProcAttr{HideWindow: true, CreationFlags: 0x08000000}
	}
	if cwd != "" {
		cmd.Dir = cwd
	}
	out, err := cmd.CombinedOutput()
	code := 0
	if cmd.ProcessState != nil {
		code = cmd.ProcessState.ExitCode()
	}
	if ctx.Err() == context.DeadlineExceeded {
		return string(out), code, fmt.Errorf("délai de %v dépassé, commande arrêtée", timeout)
	}
	if err != nil {
		if _, ok := err.(*exec.ExitError); ok {
			return string(out), code, nil // code non nul : pas une erreur de PCPilot
		}
		return string(out), code, err
	}
	return string(out), code, nil
}

func isAdmin() bool { r, _, _ := pIsUserAnAdmin.Call(); return r != 0 }

func relaunchAsAdmin(exe, params string) error { return shellOpen(exe, params, "runas") }

// ---------- Arrêt d'urgence : Ctrl+Alt+Fin ----------

type msg struct {
	Hwnd    uintptr
	Message uint32
	WParam  uintptr
	LParam  uintptr
	Time    uint32
	Pt      point
	_       uint32
}

func startKillSwitch(onKill func()) bool {
	ok := make(chan bool, 1)
	go func() {
		runtime.LockOSThread()
		// MOD_ALT|MOD_CONTROL|MOD_NOREPEAT, VK_END
		r, _, _ := pRegisterHotKey.Call(0, 0xB0B, 0x1|0x2|0x4000, 0x23)
		ok <- r != 0
		if r == 0 {
			return
		}
		var m msg
		for {
			g, _, _ := pGetMessageW.Call(uintptr(unsafe.Pointer(&m)), 0, 0, 0)
			if int32(g) <= 0 {
				return
			}
			if m.Message == 0x0312 { // WM_HOTKEY
				pMessageBeep.Call(0x10)
				onKill()
			}
		}
	}()
	return <-ok
}

var pSetConsoleTitleW = kernel32.NewProc("SetConsoleTitleW")

func setConsoleTitle(t string) { pSetConsoleTitleW.Call(uintptr(unsafe.Pointer(u16(t)))) }
