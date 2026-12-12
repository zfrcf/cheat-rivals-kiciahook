package main

// Installation : copie dans %LOCALAPPDATA%\Programs\PCPilot, raccourcis (menu Démarrer, bureau),
// enregistrement dans Claude Desktop (claude_desktop_config.json), entrée « Programmes et fonctionnalités ».

import (
	"encoding/json"
	"fmt"
	"io"
	"os"
	"path/filepath"
	"strings"
	"time"
)

func copyFile(src, dst string) error {
	in, err := os.Open(src)
	if err != nil {
		return err
	}
	defer in.Close()
	tmp := dst + ".new"
	out, err := os.Create(tmp)
	if err != nil {
		return err
	}
	if _, err := io.Copy(out, in); err != nil {
		out.Close()
		return err
	}
	out.Close()
	// Un PCPilot.exe en cours d'exécution ne peut pas être remplacé, mais il peut être renommé.
	if _, err := os.Stat(dst); err == nil {
		old := dst + ".old"
		os.Remove(old)
		if err := os.Rename(dst, old); err != nil {
			os.Remove(tmp)
			return fmt.Errorf("PCPilot est en cours d'utilisation (fermez Claude Desktop puis réessayez) : %v", err)
		}
	}
	return os.Rename(tmp, dst)
}

// Fichiers de configuration de Claude Desktop (version classique et version Microsoft Store).
func claudeConfigPaths(create bool) []string {
	var out []string
	if ad := os.Getenv("APPDATA"); ad != "" {
		d := filepath.Join(ad, "Claude")
		if _, err := os.Stat(d); err == nil || create {
			out = append(out, filepath.Join(d, "claude_desktop_config.json"))
		}
	}
	if la := os.Getenv("LOCALAPPDATA"); la != "" {
		ms, _ := filepath.Glob(filepath.Join(la, "Packages", "Claude_*", "LocalCache", "Roaming", "Claude"))
		for _, d := range ms {
			out = append(out, filepath.Join(d, "claude_desktop_config.json"))
		}
	}
	return out
}

func editClaudeConfig(pth string, add bool, exe string) error {
	cfg := map[string]any{}
	if b, err := os.ReadFile(pth); err == nil && len(strings.TrimSpace(string(b))) > 0 {
		if err := json.Unmarshal(b, &cfg); err != nil {
			return fmt.Errorf("%s illisible (JSON invalide), non modifié : %v", pth, err)
		}
		os.WriteFile(pth+".bak-pcpilot", b, 0o600)
	} else if !add {
		return nil
	}
	servers, _ := cfg["mcpServers"].(map[string]any)
	if servers == nil {
		servers = map[string]any{}
	}
	if add {
		servers["pcpilot"] = map[string]any{"command": exe, "args": []string{"mcp"}}
	} else {
		delete(servers, "pcpilot")
	}
	cfg["mcpServers"] = servers
	b, err := json.MarshalIndent(cfg, "", "  ")
	if err != nil {
		return err
	}
	os.MkdirAll(filepath.Dir(pth), 0o755)
	return os.WriteFile(pth, b, 0o600)
}

func psQuote(s string) string { return "'" + strings.ReplaceAll(s, "'", "''") + "'" }

func install(verbose bool) error {
	self, err := os.Executable()
	if err != nil {
		return err
	}
	dst := installedExe()
	if err := os.MkdirAll(installDir(), 0o755); err != nil {
		return err
	}
	if !strings.EqualFold(filepath.Clean(self), filepath.Clean(dst)) {
		if err := copyFile(self, dst); err != nil {
			return err
		}
	}
	fmt.Println("  ✔ Programme installé dans", installDir())
	loadConfig() // crée le jeton secret

	// Raccourcis + entrée de désinstallation.
	ps := fmt.Sprintf(`$exe=%s
$ws=New-Object -ComObject WScript.Shell
$sm=[Environment]::GetFolderPath('Programs')
$dk=[Environment]::GetFolderPath('Desktop')
$s=$ws.CreateShortcut((Join-Path $sm 'PCPilot.lnk')); $s.TargetPath=$exe; $s.Description='PCPilot - menu'; $s.Save()
$s=$ws.CreateShortcut((Join-Path $dk 'PCPilot - Accès à distance.lnk')); $s.TargetPath=$exe; $s.Arguments='serve'; $s.Description='Laisser Claude contrôler ce PC à distance'; $s.Save()
$k='HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\PCPilot'
New-Item -Path $k -Force | Out-Null
Set-ItemProperty $k DisplayName 'PCPilot'
Set-ItemProperty $k DisplayVersion %s
Set-ItemProperty $k Publisher 'PCPilot'
Set-ItemProperty $k DisplayIcon $exe
Set-ItemProperty $k UninstallString ('"'+$exe+'" uninstall')
Set-ItemProperty $k InstallLocation (Split-Path $exe)
Set-ItemProperty $k NoModify 1 -Type DWord
Set-ItemProperty $k NoRepair 1 -Type DWord
'ok'`, psQuote(dst), psQuote(version))
	if out, _, err := runShell("powershell", ps, 60*time.Second, ""); err != nil || !strings.Contains(out, "ok") {
		fmt.Println("  ⚠ Raccourcis non créés :", strings.TrimSpace(out), err)
	} else {
		fmt.Println("  ✔ Raccourcis créés (menu Démarrer + bureau « PCPilot - Accès à distance »)")
	}

	// Claude Desktop.
	paths := claudeConfigPaths(true)
	okCount := 0
	for _, pth := range paths {
		if err := editClaudeConfig(pth, true, dst); err != nil {
			fmt.Println("  ⚠", err)
		} else {
			okCount++
		}
	}
	if okCount > 0 {
		fmt.Println("  ✔ Ajouté à Claude Desktop : quittez complètement Claude Desktop (icône près de l'horloge › Quitter) puis rouvrez-le.")
	}
	if verbose {
		fmt.Println("  Installation terminée.")
	}
	return nil
}

func uninstall() {
	for _, pth := range claudeConfigPaths(false) {
		editClaudeConfig(pth, false, "")
	}
	stopTunnel()
	ps := `$sm=[Environment]::GetFolderPath('Programs'); $dk=[Environment]::GetFolderPath('Desktop')
Remove-Item (Join-Path $sm 'PCPilot.lnk') -ErrorAction SilentlyContinue
Remove-Item (Join-Path $dk 'PCPilot - Accès à distance.lnk') -ErrorAction SilentlyContinue
Remove-Item 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\PCPilot' -Recurse -ErrorAction SilentlyContinue`
	runShell("powershell", ps, 60*time.Second, "")
	// Le programme en cours ne peut pas s'effacer lui-même : suppression différée.
	del := fmt.Sprintf(`Start-Process -WindowStyle Hidden cmd.exe -ArgumentList '/c timeout /t 3 /nobreak >nul & rmdir /s /q "%s" & rmdir /s /q "%s"'`, installDir(), dataDir())
	runShell("powershell", del, 30*time.Second, "")
	fmt.Println("  ✔ PCPilot désinstallé (retiré de Claude Desktop, raccourcis et fichiers supprimés).")
}
