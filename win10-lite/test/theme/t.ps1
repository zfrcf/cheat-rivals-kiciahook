# Essai dans la VM : thème visuel de Windows 11 (aero.msstyles signé Microsoft) et icônes de Windows 11
# (mod Windhawk Resource Redirect). Captures avant / après demandées à l'hôte (lignes SHOT sur COM1).
$ErrorActionPreference = 'Continue'
$src = Split-Path -Parent $MyInvocation.MyCommand.Path
$log = 'C:\W10LKeys\theme.txt'
Add-Type -AssemblyName System.Windows.Forms
Add-Type @"
using System; using System.Text; using System.Runtime.InteropServices; using System.Collections.Generic;
public static class W {
  [DllImport("user32.dll", CharSet=CharSet.Unicode)] static extern int GetClassName(IntPtr h, StringBuilder s, int n);
  [DllImport("user32.dll", CharSet=CharSet.Unicode)] static extern int GetWindowText(IntPtr h, StringBuilder s, int n);
  [DllImport("user32.dll")] public static extern bool IsWindowVisible(IntPtr h);
  [DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr h, int c);
  [DllImport("user32.dll")] public static extern bool MoveWindow(IntPtr h, int x, int y, int w, int hh, bool r);
  [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr h);
  [DllImport("user32.dll")] public static extern IntPtr GetForegroundWindow();
  [StructLayout(LayoutKind.Sequential)] public struct RECT { public int L, T, R, B; }
  [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr h, out RECT r);
  [DllImport("user32.dll")] public static extern bool PostMessage(IntPtr h, uint m, IntPtr w, IntPtr l);
  [DllImport("uxtheme.dll", CharSet=CharSet.Unicode)] static extern int GetCurrentThemeName(StringBuilder f, int nf, StringBuilder c, int nc, StringBuilder s, int ns);
  [DllImport("user32.dll")] static extern bool SetWindowPos(IntPtr h, IntPtr a, int x, int y, int cx, int cy, uint f);
  [DllImport("user32.dll")] static extern bool SetCursorPos(int x, int y);
  [DllImport("user32.dll")] static extern void mouse_event(uint f, uint dx, uint dy, uint d, UIntPtr e);
  public static bool Click(IntPtr h){
    RECT r; GetWindowRect(h, out r);
    SetWindowPos(h, new IntPtr(-1), 0,0,0,0, 0x0003); SetWindowPos(h, new IntPtr(-2), 0,0,0,0, 0x0003);
    SetCursorPos((r.L + r.R) / 2, r.T + 12); System.Threading.Thread.Sleep(150);
    mouse_event(0x0002, 0,0,0, UIntPtr.Zero); mouse_event(0x0004, 0,0,0, UIntPtr.Zero);
    System.Threading.Thread.Sleep(400); SetCursorPos(1270, 300);
    return GetForegroundWindow() == h;
  }
  delegate bool EnumProc(IntPtr h, IntPtr l);
  [DllImport("user32.dll")] static extern bool EnumWindows(EnumProc f, IntPtr l);
  public static string Cls(IntPtr h){ var s=new StringBuilder(256); GetClassName(h,s,256); return s.ToString(); }
  public static string Txt(IntPtr h){ var s=new StringBuilder(512); GetWindowText(h,s,512); return s.ToString(); }
  public static List<IntPtr> Top(){ var l=new List<IntPtr>(); EnumWindows((h,x)=>{ if(IsWindowVisible(h)) l.Add(h); return true; }, IntPtr.Zero); return l; }
  public static string Theme(){ var f=new StringBuilder(260); var c=new StringBuilder(260); var s=new StringBuilder(260); GetCurrentThemeName(f,260,c,260,s,260); return f.ToString(); }
}
"@
function Com($s) {
    Add-Content -Path $log -Value $s -Encoding UTF8
    try { $p = New-Object System.IO.Ports.SerialPort 'COM1', 115200; $p.Encoding = [Text.Encoding]::UTF8; $p.Open(); $p.WriteLine("W10L| $s"); $p.Close() } catch {}
}
function Key($k, [int]$apres = 1500) { Com "KEY $k"; Start-Sleep -Milliseconds $apres }
function Shot($n) { Com "SHOT $n"; Start-Sleep 6 }
function Win($cls, $like) { @([W]::Top() | Where-Object { [W]::Cls($_) -eq $cls -and [W]::Txt($_) -like $like }) }
function WaitWin($cls, $like, $sec = 30) { $t = (Get-Date).AddSeconds($sec); while ((Get-Date) -lt $t) { $w = Win $cls $like; if ($w.Count) { return $w[0] }; Start-Sleep 1 }; [IntPtr]::Zero }
function CloseAll {
    foreach ($h in [W]::Top()) { $c = [W]::Cls($h); if ($c -eq 'CabinetWClass' -or ($c -eq '#32770' -and [W]::Txt($h) -in 'Propriétés système', 'Exécuter', 'Enregistrer sous') -or $c -eq 'Notepad') { [void][W]::PostMessage($h, 0x10, [IntPtr]::Zero, [IntPtr]::Zero) } }
    Start-Sleep 3
}
function Vues($tag) {
    CloseAll
    Start-Process explorer.exe 'shell:MyComputerFolder'
    $w = WaitWin 'CabinetWClass' '*' 40; if ($w -ne [IntPtr]::Zero) { [void][W]::MoveWindow($w, 60, 30, 1000, 640, $true); [void][W]::Click($w) }
    Start-Sleep 8; Shot "$tag-explorateur"
    CloseAll
    Start-Process control.exe 'sysdm.cpl'
    $w = WaitWin '#32770' 'Propriétés système' 40
    Start-Sleep 5; Shot "$tag-proprietes-systeme"
    CloseAll
    Start-Process control.exe
    $w = WaitWin 'CabinetWClass' '*' 40; if ($w -ne [IntPtr]::Zero) { [void][W]::MoveWindow($w, 60, 30, 1000, 640, $true) }
    Start-Sleep 8; Shot "$tag-panneau-config"
    CloseAll
    Start-Process notepad.exe; $n = WaitWin 'Notepad' '*' 30; if ($n -ne [IntPtr]::Zero) { [void][W]::Click($n) }; Start-Sleep 2; Key 'ctrl-s' 6000; Shot "$tag-enregistrer-sous"
    Key 'esc' 2000; CloseAll
    Key 'meta_l-d' 3000; Key 'shift-f10' 3000; Shot "$tag-menu-bureau"; Key 'esc' 1500; Key 'meta_l-d' 2000
}

# Mémoire : RAM libre et somme des octets privés de tous les processus (Mo)
function Mem($tag) {
    Start-Sleep 20
    $os = Get-CimInstance Win32_OperatingSystem
    $priv = [math]::Round(((Get-Process | Measure-Object PrivateMemorySize64 -Sum).Sum) / 1MB)
    Com ("MEM {0} : RAM libre {1} Mo, privé total {2} Mo, {3} processus" -f $tag, [math]::Round($os.FreePhysicalMemory / 1024), $priv, @(Get-Process).Count)
}
Com "THEME debut : thème actuel $([W]::Theme())"
Mem 'avant'

Vues 'avant'

# 1) Thème visuel de Windows 11
$td = "$env:WINDIR\Resources\Themes\aero11"
Copy-Item "$src\aero11" $td -Recurse -Force
$t = Get-Content "$env:WINDIR\Resources\Themes\win10lite.theme" -Raw
$t = $t -replace 'DisplayName=[^\r\n]*', 'DisplayName=Win10 Lite 11 (sombre)'
$t = $t -replace '(?i)Path=%ResourceDir%\\Themes\\Aero\\Aero\.msstyles', 'Path=%ResourceDir%\Themes\aero11\aero11.msstyles'
Set-Content "$env:WINDIR\Resources\Themes\win10lite11.theme" $t -Encoding ASCII
Start-Process "$env:WINDIR\Resources\Themes\win10lite11.theme"
Start-Sleep 40
Get-Process SystemSettings -ea 0 | Stop-Process -Force
$dll = (Get-ItemProperty 'HKCU:\Software\Microsoft\Windows\CurrentVersion\ThemeManager' -ea 0).DllName
Com "THEME applique : ThemeManager=$dll ; uxtheme=$([W]::Theme())"
Vues 'theme11'

# 2) Icônes de Windows 11 (Resource Redirect, en mémoire)
$id = "$env:WINDIR\Resources\W11Icons"
Copy-Item "$src\W11Icons" $id -Recurse -Force
foreach ($b in '64', '32') {
    $md = "$env:ProgramData\Windhawk\Engine\Mods\$b"; New-Item -ItemType Directory $md -Force | Out-Null
    Copy-Item "$src\mod\$b\icon-resource-redirect_1.3_100001.dll" $md -Force
}
New-Item -ItemType Directory "$env:ProgramData\Windhawk\ModsSource" -Force | Out-Null
Copy-Item "$src\mod\icon-resource-redirect.wh.cpp" "$env:ProgramData\Windhawk\ModsSource\" -Force
$k = 'HKLM:\SOFTWARE\Windhawk\Engine\Mods\icon-resource-redirect'
New-Item -Path "$k\Settings" -Force | Out-Null
New-ItemProperty $k -Name LibraryFileName -Value 'icon-resource-redirect_1.3_100001.dll' -PropertyType String -Force | Out-Null
New-ItemProperty $k -Name Disabled -Value 0 -PropertyType DWord -Force | Out-Null
New-ItemProperty $k -Name LoggingEnabled -Value 0 -PropertyType DWord -Force | Out-Null
New-ItemProperty $k -Name Include -Value @('*') -PropertyType MultiString -Force | Out-Null
New-ItemProperty $k -Name Architecture -Value @('x86', 'x86-64') -PropertyType MultiString -Force | Out-Null
New-ItemProperty $k -Name Version -Value '1.3' -PropertyType String -Force | Out-Null
New-ItemProperty "$k\Settings" -Name 'themePaths[0]' -Value $id -PropertyType String -Force | Out-Null
New-ItemProperty "$k\Settings" -Name 'disableThumbnails' -Value 0 -PropertyType DWord -Force | Out-Null
New-ItemProperty "$k\Settings" -Name 'allResourceRedirect' -Value 0 -PropertyType DWord -Force | Out-Null
New-ItemProperty $k -Name SettingsChangeTime -Value ([int][DateTimeOffset]::UtcNow.ToUnixTimeSeconds()) -PropertyType DWord -Force | Out-Null
& "$env:ProgramFiles\Windhawk\windhawk.exe" -restart -tray-only
Start-Sleep 30
Stop-Process -Name explorer -Force
Remove-Item "$env:LOCALAPPDATA\IconCache.db" -Force -ea 0
Remove-Item "$env:LOCALAPPDATA\Microsoft\Windows\Explorer\iconcache_*.db" -Force -ea 0
Start-Sleep 15
if (-not (Get-Process explorer -ea 0)) { Start-Process explorer.exe; Start-Sleep 15 }
$mods = (Get-Process explorer -ea 0 | ForEach-Object { $_.Modules } | Where-Object ModuleName -like 'icon-resource*' | Select-Object -First 1).FileName
Com "ICONES : mod chargé dans explorer = $([bool]$mods)"
$n = @(Get-Process | Where-Object { try { $_.Modules.ModuleName -like 'icon-resource*' } catch { $false } }).Count
Com "ICONES : mod chargé dans $n processus"
Mem 'apres-icones'

Vues 'icones11'
Com "THEME fin"
Com 'KEYSDONE'
