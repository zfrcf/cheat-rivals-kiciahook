//go:build windows

package main

import (
	"fmt"
	"io"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"strings"
	"syscall"
	"time"
	"unsafe"

	webview2 "github.com/jchv/go-webview2"
	"golang.org/x/sys/windows"
	"golang.org/x/sys/windows/registry"
)

var (
	user32   = windows.NewLazySystemDLL("user32.dll")
	comdlg32 = windows.NewLazySystemDLL("comdlg32.dll")
	shell32  = windows.NewLazySystemDLL("shell32.dll")
	ole32    = windows.NewLazySystemDLL("ole32.dll")

	pMessageBoxW         = user32.NewProc("MessageBoxW")
	pShowWindow          = user32.NewProc("ShowWindow")
	pSetForegroundWindow = user32.NewProc("SetForegroundWindow")
	pIsIconic            = user32.NewProc("IsIconic")
	pGetOpenFileNameW    = comdlg32.NewProc("GetOpenFileNameW")
	pSHBrowseForFolderW  = shell32.NewProc("SHBrowseForFolderW")
	pSHGetPathFromIDList = shell32.NewProc("SHGetPathFromIDListW")
	pSHChangeNotify      = shell32.NewProc("SHChangeNotify")
	pCoInitializeEx      = ole32.NewProc("CoInitializeEx")
	pCoTaskMemFree       = ole32.NewProc("CoTaskMemFree")

	mainHwnd uintptr
)

func u16(s string) *uint16 { p, _ := windows.UTF16PtrFromString(s); return p }

func msgBox(text string, flags uintptr) int {
	r, _, _ := pMessageBoxW.Call(mainHwnd, uintptr(unsafe.Pointer(u16(text))), uintptr(unsafe.Pointer(u16(appName))), flags)
	return int(r)
}

func fatal(f string, a ...any) {
	msgBox(fmt.Sprintf(f, a...), 0x10) // MB_ICONERROR
	os.Exit(1)
}

// ---------- Installation ----------

func installDir() string {
	return filepath.Join(os.Getenv("LOCALAPPDATA"), "Programs", appName)
}

func selfPath() string {
	p, _ := os.Executable()
	if r, err := filepath.EvalSymlinks(p); err == nil {
		p = r
	}
	return p
}

func hidden(cmd *exec.Cmd) *exec.Cmd {
	cmd.SysProcAttr = &syscall.SysProcAttr{HideWindow: true, CreationFlags: 0x08000000}
	return cmd
}

func psQuote(s string) string { return "'" + strings.ReplaceAll(s, "'", "''") + "'" }

func makeShortcut(lnk, target string) {
	script := fmt.Sprintf(`$s=(New-Object -ComObject WScript.Shell).CreateShortcut(%s);$s.TargetPath=%s;$s.WorkingDirectory=%s;$s.IconLocation=%s;$s.Description='Télécharger des torrents';$s.Save()`,
		psQuote(lnk), psQuote(target), psQuote(filepath.Dir(target)), psQuote(target+",0"))
	_ = hidden(exec.Command("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-Command", script)).Run()
}

func shortcutPaths() (desk, menu string) {
	home, _ := os.UserHomeDir()
	desk = filepath.Join(home, "Desktop", appName+".lnk")
	if d, err := windows.KnownFolderPath(windows.FOLDERID_Desktop, 0); err == nil {
		desk = filepath.Join(d, appName+".lnk")
	}
	menu = filepath.Join(os.Getenv("APPDATA"), `Microsoft\Windows\Start Menu\Programs`, appName+".lnk")
	return
}

func copyFile(src, dst string) error {
	in, err := os.Open(src)
	if err != nil {
		return err
	}
	defer in.Close()
	tmp := dst + ".nouveau"
	out, err := os.Create(tmp)
	if err != nil {
		return err
	}
	if _, err := io.Copy(out, in); err != nil {
		out.Close()
		return err
	}
	out.Close()
	_ = os.Remove(dst + ".ancien")
	if _, err := os.Stat(dst); err == nil {
		if err := os.Rename(dst, dst+".ancien"); err != nil {
			os.Remove(tmp)
			return err
		}
	}
	return os.Rename(tmp, dst)
}

func install() (string, error) {
	dir := installDir()
	if err := os.MkdirAll(dir, 0o755); err != nil {
		return "", err
	}
	dst := filepath.Join(dir, appName+".exe")
	if err := copyFile(selfPath(), dst); err != nil {
		return "", err
	}
	desk, menu := shortcutPaths()
	makeShortcut(desk, dst)
	makeShortcut(menu, dst)
	registerAssoc(dst)
	// Entrée « Applications et fonctionnalités » pour pouvoir désinstaller.
	if k, _, err := registry.CreateKey(registry.CURRENT_USER, `Software\Microsoft\Windows\CurrentVersion\Uninstall\`+appName, registry.ALL_ACCESS); err == nil {
		k.SetStringValue("DisplayName", appName)
		k.SetStringValue("DisplayVersion", appVer)
		k.SetStringValue("Publisher", appName)
		k.SetStringValue("DisplayIcon", dst)
		k.SetStringValue("InstallLocation", dir)
		k.SetStringValue("UninstallString", `"`+dst+`" --desinstaller`)
		k.SetDWordValue("NoModify", 1)
		k.SetDWordValue("NoRepair", 1)
		k.Close()
	}
	return dst, nil
}

func uninstall() {
	if msgBox("Désinstaller TorrentLibre ?\n\nVos fichiers téléchargés sont conservés.", 0x24) != 6 { // MB_YESNO|MB_ICONQUESTION, IDYES
		return
	}
	exe := filepath.Join(installDir(), appName+".exe")
	if isOurs() {
		for _, k := range []string{`Software\Classes\magnet\shell\open\command`, `Software\Classes\magnet\shell\open`, `Software\Classes\magnet\shell`, `Software\Classes\magnet\DefaultIcon`, `Software\Classes\magnet`} {
			registry.DeleteKey(registry.CURRENT_USER, k)
		}
	}
	for _, k := range []string{`Software\Classes\TorrentLibre.torrent\shell\open\command`, `Software\Classes\TorrentLibre.torrent\shell\open`, `Software\Classes\TorrentLibre.torrent\shell`, `Software\Classes\TorrentLibre.torrent\DefaultIcon`, `Software\Classes\TorrentLibre.torrent`, `Software\Microsoft\Windows\CurrentVersion\Uninstall\` + appName} {
		registry.DeleteKey(registry.CURRENT_USER, k)
	}
	if k, err := registry.OpenKey(registry.CURRENT_USER, `Software\Classes\.torrent`, registry.ALL_ACCESS); err == nil {
		if v, _, _ := k.GetStringValue(""); v == "TorrentLibre.torrent" {
			k.DeleteValue("")
		}
		k.Close()
	}
	pSHChangeNotify.Call(0x08000000, 0, 0, 0)
	desk, menu := shortcutPaths()
	os.Remove(desk)
	os.Remove(menu)
	// Suppression du dossier une fois ce programme fermé.
	_ = hidden(exec.Command("cmd.exe", "/c", fmt.Sprintf(`ping -n 3 127.0.0.1 >nul & rmdir /s /q "%s"`, filepath.Dir(exe)))).Start()
	msgBox("TorrentLibre a été désinstallé.\nVos réglages restent dans %APPDATA%\\TorrentLibre.", 0x40)
}

func platformPreStart(args []string) bool {
	for _, a := range args {
		switch strings.ToLower(a) {
		case "--desinstaller", "--uninstall":
			uninstall()
			return true
		}
	}
	for _, a := range args {
		if strings.EqualFold(a, "--portable") {
			return false
		}
	}
	me := selfPath()
	if strings.EqualFold(filepath.Dir(me), installDir()) {
		return false
	}
	// Lancé hors du dossier d'installation : on s'installe (ou met à jour) puis on relance.
	dst, err := install()
	if err != nil {
		dst = filepath.Join(installDir(), appName+".exe")
		if _, serr := os.Stat(dst); serr != nil {
			return false // installation impossible : on tourne sur place
		}
	}
	cmd := exec.Command(dst, args...)
	cmd.Dir = filepath.Dir(dst)
	if cmd.Start() != nil {
		return false
	}
	return true
}

// ---------- Associations magnet / .torrent ----------

func setKey(path, name, val string) {
	k, _, err := registry.CreateKey(registry.CURRENT_USER, path, registry.ALL_ACCESS)
	if err != nil {
		return
	}
	k.SetStringValue(name, val)
	k.Close()
}

func registerAssoc(exe string) {
	cmd := `"` + exe + `" "%1"`
	setKey(`Software\Classes\magnet`, "", "URL:Lien magnet")
	setKey(`Software\Classes\magnet`, "URL Protocol", "")
	setKey(`Software\Classes\magnet\DefaultIcon`, "", exe+",0")
	setKey(`Software\Classes\magnet\shell\open\command`, "", cmd)
	setKey(`Software\Classes\TorrentLibre.torrent`, "", "Fichier torrent")
	setKey(`Software\Classes\TorrentLibre.torrent\DefaultIcon`, "", exe+",0")
	setKey(`Software\Classes\TorrentLibre.torrent\shell\open\command`, "", cmd)
	setKey(`Software\Classes\.torrent`, "", "TorrentLibre.torrent")
	setKey(`Software\Classes\.torrent\OpenWithProgids`, "TorrentLibre.torrent", "")
	pSHChangeNotify.Call(0x08000000, 0, 0, 0) // SHCNE_ASSOCCHANGED
}

func isOurs() bool {
	k, err := registry.OpenKey(registry.CURRENT_USER, `Software\Classes\magnet\shell\open\command`, registry.QUERY_VALUE)
	if err != nil {
		return false
	}
	defer k.Close()
	v, _, _ := k.GetStringValue("")
	return strings.Contains(strings.ToLower(v), strings.ToLower(appName+".exe"))
}

func isAssociated() bool { return isOurs() }

func associate() error {
	registerAssoc(selfPath())
	if !isOurs() {
		return fmt.Errorf("impossible d'écrire dans le registre")
	}
	// Ouvre le choix des applications par défaut (Windows peut garder une autre appli prioritaire).
	_ = exec.Command("explorer.exe", "ms-settings:defaultapps").Start()
	return nil
}

// ---------- Ouvrir dans l'Explorateur ----------

func openPath(p string, sel bool) error {
	if sel {
		return exec.Command("explorer.exe", "/select,", p).Start()
	}
	return exec.Command("explorer.exe", p).Start()
}

// ---------- Boîtes de dialogue natives ----------

func onUIThreadCOM(f func()) {
	done := make(chan struct{})
	go func() {
		runtime.LockOSThread()
		defer runtime.UnlockOSThread()
		pCoInitializeEx.Call(0, 0x2|0x4) // COINIT_APARTMENTTHREADED | DISABLE_OLE1DDE
		f()
		close(done)
	}()
	<-done
}

type browseInfo struct {
	Owner        uintptr
	Root         uintptr
	DisplayName  *uint16
	Title        *uint16
	Flags        uint32
	Fn           uintptr
	LParam       uintptr
	Image        int32
}

func pickFolder(start string) string {
	var out string
	onUIThreadCOM(func() {
		name := make([]uint16, windows.MAX_PATH)
		bi := browseInfo{Owner: mainHwnd, DisplayName: &name[0], Title: u16("Dossier où enregistrer les téléchargements"),
			Flags: 0x0001 | 0x0040} // BIF_RETURNONLYFSDIRS | BIF_NEWDIALOGSTYLE
		pidl, _, _ := pSHBrowseForFolderW.Call(uintptr(unsafe.Pointer(&bi)))
		if pidl == 0 {
			return
		}
		buf := make([]uint16, 32768)
		pSHGetPathFromIDList.Call(pidl, uintptr(unsafe.Pointer(&buf[0])))
		pCoTaskMemFree.Call(pidl)
		out = windows.UTF16ToString(buf)
	})
	return out
}

type openFileName struct {
	StructSize    uint32
	Owner         uintptr
	Instance      uintptr
	Filter        *uint16
	CustomFilter  *uint16
	MaxCustFilter uint32
	FilterIndex   uint32
	File          *uint16
	MaxFile       uint32
	FileTitle     *uint16
	MaxFileTitle  uint32
	InitialDir    *uint16
	Title         *uint16
	Flags         uint32
	FileOffset    uint16
	FileExtension uint16
	DefExt        *uint16
	CustData      uintptr
	FnHook        uintptr
	TemplateName  *uint16
	PvReserved    uintptr
	DwReserved    uint32
	FlagsEx       uint32
}

func pickTorrentFiles() []string {
	var out []string
	onUIThreadCOM(func() {
		buf := make([]uint16, 65536)
		filter := windows.StringToUTF16("Fichiers torrent (*.torrent)\x00*.torrent\x00Tous les fichiers\x00*.*\x00\x00")
		home, _ := os.UserHomeDir()
		ofn := openFileName{Owner: mainHwnd, Filter: &filter[0], File: &buf[0], MaxFile: uint32(len(buf)),
			InitialDir: u16(filepath.Join(home, "Downloads")), Title: u16("Ajouter des fichiers .torrent"),
			Flags: 0x00080000 | 0x00000200 | 0x00001000 | 0x00000800} // EXPLORER|ALLOWMULTISELECT|FILEMUSTEXIST|PATHMUSTEXIST
		ofn.StructSize = uint32(unsafe.Sizeof(ofn))
		r, _, _ := pGetOpenFileNameW.Call(uintptr(unsafe.Pointer(&ofn)))
		if r == 0 {
			return
		}
		// Format : dossier\0fichier1\0fichier2\0\0  ou  chemin complet\0\0
		var parts []string
		start := 0
		for i := 0; i < len(buf); i++ {
			if buf[i] == 0 {
				if i == start {
					break
				}
				parts = append(parts, windows.UTF16ToString(buf[start:i]))
				start = i + 1
			}
		}
		if len(parts) == 1 {
			out = parts
		} else if len(parts) > 1 {
			for _, f := range parts[1:] {
				out = append(out, filepath.Join(parts[0], f))
			}
		}
	})
	return out
}

// ---------- Fenêtre ----------

func runUI(url string, s *server) {
	w := webview2.NewWithOptions(webview2.WebViewOptions{
		DataPath:  filepath.Join(appDataDir(), "WebView2"),
		AutoFocus: true,
		WindowOptions: webview2.WindowOptions{
			Title: appName, Width: 1180, Height: 760, IconId: 1, Center: true,
		},
	})
	if w == nil {
		// WebView2 absent : on utilise le navigateur par défaut.
		exec.Command("rundll32.exe", "url.dll,FileProtocolHandler", url).Start()
		s.onShow = func() { exec.Command("rundll32.exe", "url.dll,FileProtocolHandler", url).Start() }
		msgBox("TorrentLibre s'est ouvert dans votre navigateur (le composant Microsoft Edge WebView2 est absent).\n\nLaissez ce message ouvert : cliquer sur OK arrête TorrentLibre.", 0x40)
		return
	}
	defer w.Destroy()
	mainHwnd = uintptr(w.Window())
	w.SetSize(900, 560, webview2.HintMin)
	s.onShow = func() {
		w.Dispatch(func() {
			if r, _, _ := pIsIconic.Call(mainHwnd); r != 0 {
				pShowWindow.Call(mainHwnd, 9) // SW_RESTORE
			}
			pSetForegroundWindow.Call(mainHwnd)
		})
	}
	w.Navigate(url)
	go func() { time.Sleep(1500 * time.Millisecond); s.onShow() }()
	w.Run()
}

func redirectStderr(f *os.File) {
	_ = windows.SetStdHandle(windows.STD_ERROR_HANDLE, windows.Handle(f.Fd()))
	os.Stderr = f
}
