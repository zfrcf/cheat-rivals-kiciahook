# Test des raccourcis clavier Windows (VM). Les touches sont envoyées par l'hôte (QEMU sendkey, chemin
# matériel, comme un vrai clavier) à la demande de ce script : ligne « KEY <touches> » sur COM1.
$Seulement = ''; $passe = ''
$ErrorActionPreference = 'Continue'
$dir = 'C:\W10LKeys'; New-Item -ItemType Directory -Path $dir -Force | Out-Null
$log = "$dir\resultats.txt"
Add-Type -AssemblyName System.Windows.Forms
Add-Type @"
using System; using System.Text; using System.Runtime.InteropServices; using System.Collections.Generic;
public static class W {
  [DllImport("user32.dll")] public static extern IntPtr GetForegroundWindow();
  [DllImport("user32.dll", CharSet=CharSet.Unicode)] static extern int GetClassName(IntPtr h, StringBuilder s, int n);
  [DllImport("user32.dll", CharSet=CharSet.Unicode)] static extern int GetWindowText(IntPtr h, StringBuilder s, int n);
  [DllImport("user32.dll")] static extern uint GetWindowThreadProcessId(IntPtr h, out uint pid);
  [DllImport("user32.dll")] public static extern bool IsWindowVisible(IntPtr h);
  [DllImport("user32.dll")] public static extern bool IsIconic(IntPtr h);
  [DllImport("user32.dll")] public static extern bool IsZoomed(IntPtr h);
  [DllImport("user32.dll")] public static extern bool IsWindow(IntPtr h);
  [DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr h, int c);
  [DllImport("user32.dll")] public static extern bool MoveWindow(IntPtr h, int x, int y, int w, int hh, bool r);
  [DllImport("user32.dll")] static extern void SwitchToThisWindow(IntPtr h, bool f);
  [DllImport("user32.dll")] static extern bool SetForegroundWindow(IntPtr h);
  [DllImport("user32.dll")] static extern bool BringWindowToTop(IntPtr h);
  [DllImport("user32.dll")] static extern bool AttachThreadInput(uint a, uint b, bool f);
  [DllImport("kernel32.dll")] static extern uint GetCurrentThreadId();
  [DllImport("kernel32.dll")] public static extern IntPtr GetConsoleWindow();
  [DllImport("user32.dll")] public static extern bool PostMessage(IntPtr h, uint m, IntPtr w, IntPtr l);
  [DllImport("user32.dll", CharSet=CharSet.Unicode)] public static extern IntPtr SendMessage(IntPtr h, uint m, IntPtr w, string l);
  [DllImport("user32.dll")] public static extern IntPtr SendMessage(IntPtr h, uint m, IntPtr w, IntPtr l);
  [DllImport("user32.dll", CharSet=CharSet.Unicode)] public static extern IntPtr SendMessage(IntPtr h, uint m, IntPtr w, StringBuilder l);
  [DllImport("user32.dll", CharSet=CharSet.Unicode)] public static extern IntPtr FindWindowEx(IntPtr p, IntPtr a, string c, IntPtr t);
  [DllImport("user32.dll", CharSet=CharSet.Unicode)] public static extern IntPtr FindWindow(string c, IntPtr t);
  [StructLayout(LayoutKind.Sequential)] public struct RECT { public int L, T, R, B; }
  [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr h, out RECT r);
  [DllImport("user32.dll")] static extern IntPtr OpenInputDesktop(uint f, bool i, uint a);
  [DllImport("user32.dll")] static extern bool CloseDesktop(IntPtr h);
  [DllImport("user32.dll", CharSet=CharSet.Unicode)] static extern bool GetUserObjectInformation(IntPtr h, int i, StringBuilder b, int n, out int need);
  [DllImport("user32.dll")] static extern bool SetWindowPos(IntPtr h, IntPtr a, int x, int y, int cx, int cy, uint f);
  [DllImport("user32.dll")] static extern bool SetCursorPos(int x, int y);
  [DllImport("user32.dll")] static extern void mouse_event(uint f, uint dx, uint dy, uint d, UIntPtr e);
  [StructLayout(LayoutKind.Sequential)] struct GTI { public int cb, flags; public IntPtr act, focus, cap, menu, move, caret; public RECT rc; }
  [DllImport("user32.dll")] static extern bool GetGUIThreadInfo(uint t, ref GTI g);
  public static IntPtr FocusOf(IntPtr h){ uint p; uint t = GetWindowThreadProcessId(h, out p); var g = new GTI(); g.cb = Marshal.SizeOf(g); return GetGUIThreadInfo(t, ref g) ? g.focus : IntPtr.Zero; }
  public static void ClickIn(IntPtr h, int dx, int dy){
    RECT r; GetWindowRect(h, out r);
    SetCursorPos(r.L + dx, r.T + dy); System.Threading.Thread.Sleep(150);
    mouse_event(0x0002, 0,0,0, UIntPtr.Zero); mouse_event(0x0004, 0,0,0, UIntPtr.Zero);
    System.Threading.Thread.Sleep(400); SetCursorPos(1270, 300);
  }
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
  [DllImport("dwmapi.dll")] static extern int DwmGetWindowAttribute(IntPtr h, int a, out int v, int n);
  public static bool Cloaked(IntPtr h){ int v; return DwmGetWindowAttribute(h, 14, out v, 4) == 0 && v != 0; }
  public static string Cls(IntPtr h){ var s=new StringBuilder(256); GetClassName(h,s,256); return s.ToString(); }
  public static string Txt(IntPtr h){ var s=new StringBuilder(512); GetWindowText(h,s,512); return s.ToString(); }
  public static uint Pid(IntPtr h){ uint p; GetWindowThreadProcessId(h,out p); return p; }
  public static List<IntPtr> Top(){ var l=new List<IntPtr>(); EnumWindows((h,x)=>{ if(IsWindowVisible(h)) l.Add(h); return true; }, IntPtr.Zero); return l; }
  public static string InputDesk(){ IntPtr d=OpenInputDesktop(0,false,1); if(d==IntPtr.Zero) return "(inaccessible)"; var b=new StringBuilder(256); int n; GetUserObjectInformation(d,2,b,512,out n); CloseDesktop(d); return b.ToString(); }
  public static bool ForceFg(IntPtr h){
    if (IsIconic(h)) ShowWindow(h, 9);
    IntPtr fg = GetForegroundWindow(); uint d; uint ft = GetWindowThreadProcessId(fg, out d); uint me = GetCurrentThreadId();
    bool a = ft != 0 && ft != me && AttachThreadInput(me, ft, true);
    BringWindowToTop(h); SetForegroundWindow(h);
    if (a) AttachThreadInput(me, ft, false);
    if (GetForegroundWindow() != h) SwitchToThisWindow(h, true);
    if (GetForegroundWindow() != h) Click(h);
    return GetForegroundWindow() == h;
  }
}
"@
# Panneaux qui ne créent pas de fenêtre repérable (presse-papiers, emoji, dictée) : l'écran est comparé
# avant / après sur une grille de points (pas de 20 px, barre des tâches exclue à cause de l'horloge)
Add-Type @"
using System; using System.Drawing;
public static class Ecran {
  public static int[] Grab() {
    int w = System.Windows.Forms.Screen.PrimaryScreen.Bounds.Width, h = System.Windows.Forms.Screen.PrimaryScreen.Bounds.Height - 48;
    using (var b = new Bitmap(w, h)) {
      using (var g = Graphics.FromImage(b)) g.CopyFromScreen(0, 0, 0, 0, b.Size);
      int nx = w / 20, ny = h / 20; var r = new int[nx * ny];
      for (int y = 0; y < ny; y++) for (int x = 0; x < nx; x++) r[y * nx + x] = b.GetPixel(x * 20 + 10, y * 20 + 10).ToArgb();
      return r;
    }
  }
  public static int Diff(int[] a, int[] b) {
    int n = 0;
    for (int i = 0; i < Math.Min(a.Length, b.Length); i++) {
      int d = Math.Abs(((a[i] >> 16) & 255) - ((b[i] >> 16) & 255)) + Math.Abs(((a[i] >> 8) & 255) - ((b[i] >> 8) & 255)) + Math.Abs((a[i] & 255) - (b[i] & 255));
      if (d > 40) n++;
    }
    return n;
  }
}
"@ -ReferencedAssemblies System.Drawing, System.Windows.Forms
function Com($s) {
    Add-Content -Path $log -Value $s -Encoding UTF8
    try { $p = New-Object System.IO.Ports.SerialPort 'COM1', 115200; $p.Encoding = [Text.Encoding]::UTF8; $p.Open(); $p.WriteLine("W10L| $s"); $p.Close() } catch {}
}
function Key($k, [int]$apres = 1500) { Com "KEY $k"; Start-Sleep -Milliseconds $apres }
function Z { [IntPtr]::Zero }
function Fg { [W]::GetForegroundWindow() }
function Desc($h) {
    if ($h -eq (Z)) { return '(aucune)' }
    $p = (Get-Process -Id ([W]::Pid($h)) -ea 0).ProcessName
    $q = if ($h -eq $script:A) { '=A' } elseif ($h -eq $script:B) { '=B' } else { '' }
    "[{0}{3}] '{1}' ({2})" -f [W]::Cls($h), [W]::Txt($h), $p, $q
}
function FgProc { (Get-Process -Id ([W]::Pid((Fg))) -ea 0).ProcessName }
function WaitFor([scriptblock]$c, [int]$sec = 10) {
    $t = (Get-Date).AddSeconds($sec)
    do { if (& $c) { return $true }; Start-Sleep -Milliseconds 300 } while ((Get-Date) -lt $t)
    return [bool](& $c)
}
function Menu { $m = [W]::FindWindow('LiteStartMenu', (Z)); ($m -ne (Z)) -and [W]::IsWindowVisible($m) }
function TopBy($cls, $txt) { [W]::Top() | Where-Object { [W]::Cls($_) -eq $cls -and ($null -eq $txt -or [W]::Txt($_) -like $txt) } }
function Proc($n) { [bool](Get-Process $n -ea 0) }
function ClipImg { [System.Windows.Forms.Clipboard]::ContainsImage() }
function ClipTxt { [System.Windows.Forms.Clipboard]::GetText() }
function EditTxt { $b = New-Object Text.StringBuilder 1024; [void][W]::SendMessage($script:edit, 0x0D, [IntPtr]1024, $b); $b.ToString() }
function VDCount { $v = (Get-ItemProperty 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Explorer\VirtualDesktops' -ea 0).VirtualDesktopIDs; if ($v) { $v.Length / 16 } else { 1 } }
function VDCur {
    $c = (Get-ItemProperty 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Explorer\VirtualDesktops' -ea 0).CurrentVirtualDesktop
    if (-not $c) { $c = Get-ChildItem 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Explorer\SessionInfo' -ea 0 | ForEach-Object { (Get-ItemProperty "$($_.PSPath)\VirtualDesktops" -ea 0).CurrentVirtualDesktop } | Where-Object { $_ } | Select-Object -Last 1 }
    if ($c) { [BitConverter]::ToString($c) } else { '' }
}
function Rect($h) { $r = New-Object W+RECT; [void][W]::GetWindowRect($h, [ref]$r); $r }
function RectS($h) { $r = Rect $h; "{0},{1} -> {2},{3}" -f $r.L, $r.T, $r.R, $r.B }
function Shots { Join-Path ([Environment]::GetFolderPath('MyPictures')) 'Screenshots' }
function NbShots { @(Get-ChildItem (Shots) -Filter *.png -ea 0).Count }
function NewNotepad {
    $before = @(TopBy 'Notepad' $null)
    Start-Process notepad.exe
    $h = Z
    [void](WaitFor { $script:nn = @(TopBy 'Notepad' $null | Where-Object { $before -notcontains $_ }); $script:nn.Count -gt 0 } 20)
    if ($script:nn.Count) { $h = $script:nn[0] }
    $h
}
function Normal($h) { [void][W]::ShowWindow($h, 9); Start-Sleep -Milliseconds 300; [void][W]::MoveWindow($h, 240, 140, 640, 420, $true) }

foreach ($pr in Get-CimInstance Win32_Process -Filter "Name='powershell.exe' OR Name='cmd.exe' OR Name='conhost.exe'") {
    $par = Get-CimInstance Win32_Process -Filter "ProcessId=$($pr.ParentProcessId)" -ea 0
    Com ("DIAG processus {0} pid={1} parent={2} ({3}) : {4}" -f $pr.Name, $pr.ProcessId, $pr.ParentProcessId, $par.Name, $pr.CommandLine)
}
foreach ($t in Get-ScheduledTask -ea 0 | Where-Object { $_.TaskPath -notlike '\Microsoft\*' }) { Com ("DIAG tâche {0}{1} : {2} {3}" -f $t.TaskPath, $t.TaskName, $t.Actions.Execute, $t.Actions.Arguments) }
# Fenêtres d'essai : deux Bloc-notes
$con = [W]::GetConsoleWindow(); [void][W]::ShowWindow($con, 6)
$B = NewNotepad; Normal $B
$A = NewNotepad; Normal $A; [void][W]::MoveWindow($A, 300, 180, 640, 420, $true)
$script:edit = [W]::FindWindowEx($A, (Z), 'Edit', (Z))
$keep = New-Object System.Collections.Generic.List[IntPtr]
[System.Windows.Forms.Clipboard]::Clear()
$lsh = [string](Get-FileHash "$env:ProgramFiles\LiteStart\LiteStart.exe" -ea 0).Hash; if ($lsh.Length -gt 16) { $lsh = $lsh.Substring(0, 16) }
Com ("AGENT debut {0} admin={1} LiteStart={2} (SHA-256 {5}) A={3} B={4}" -f (Get-Date -Format s), ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator), (Proc LiteStart), (Desc $A), (Desc $B), $lsh)

function Cleanup {
    StopAT
    foreach ($n in 'SystemSettings', 'Taskmgr', 'osk', 'OpenWith', 'WinStore.App', 'ScreenClippingHost', 'GameBar') { Get-Process $n -ea 0 | Stop-Process -Force -ea 0 }
    if ([W]::InputDesk() -ne 'Default') { Key 'esc' 3000 }
    if (Menu) { Key 'esc' }
    foreach ($h in [W]::Top()) {
        $c = [W]::Cls($h); $t = [W]::Txt($h)
        if (($c -eq '#32770' -and $t -in 'Exécuter', 'Rechercher', 'Enregistrer sous', 'Arrêt de Windows', 'Arrêter Windows', 'Système', 'Narrateur', 'Loupe') -or ($c -eq 'CabinetWClass' -and -not $keep.Contains($h))) { [void][W]::PostMessage($h, 0x10, (Z), (Z)) }
    }
    for ($i = 0; $i -lt 3 -and @(Shown 'ShellExperienceHost', 'StartMenuExperienceHost', 'SearchApp', 'TextInputHost', 'ScreenClippingHost').Count; $i++) { Key 'esc' 2500 }
    $f = Fg
    if ($f -ne $A -and $f -ne $B -and $f -ne $con -and [W]::Cls($f) -notin 'Notepad', 'CabinetWClass') { Key 'esc' 1000 }
    if (-not [W]::IsWindow($B)) { $script:B = NewNotepad; Normal $script:B }
    Normal $A; [void][W]::MoveWindow($A, 300, 180, 640, 420, $true)
    [void][W]::ForceFg($B); Start-Sleep -Milliseconds 300; [void][W]::ForceFg($A); Start-Sleep -Milliseconds 500
    for ($i = 0; $i -lt 3 -and ((Fg) -ne $A -or [W]::FocusOf($A) -ne $script:edit); $i++) { [W]::ClickIn($A, 320, 200); Start-Sleep -Milliseconds 700 }
    if ((Fg) -ne $A -or [W]::FocusOf($A) -ne $script:edit) { Com "NOTE contexte : premier plan $(Desc (Fg)), focus A=$([W]::FocusOf($A)) edit=$($script:edit)" }
}

$res = New-Object System.Collections.Generic.List[object]
function T($nom, $touches, [scriptblock]$corps) {
    if ($Seulement -and ($Seulement -split ';') -notcontains $nom) { return }
    Cleanup
    $avant = Desc (Fg)
    $r = $null
    try { $r = & $corps } catch { $r = @($false, "exception : $($_.Exception.Message)") }
    $ok = [bool]$r[0]; $det = [string]$r[1]
    $etat = if ($ok) { 'OK' } else { 'ECHEC' }
    $res.Add([pscustomobject]@{ Nom = $nom; Touches = $touches; Etat = $etat; Detail = $det })
    Com ("RES{6} {0} | {1} | {2} | {3} | avant {4} | après {5}" -f $etat, $nom, $touches, $det, $avant, (Desc (Fg)), $passe)
    if (-not $ok) { $n = ($nom -replace '[^A-Za-z0-9]+', '-').Trim('-'); Com "SHOT echec-$n" ; Start-Sleep 2 }
}
# Raccourci qui ouvre un volet : premier plan changé vers un des processus attendus
# Fenêtres affichées (visibles, non masquées par DWM, plus de 50 px de large) des processus donnés
# '*' : tout processus (panneaux de saisie dont l'hôte varie selon la version de Windows)
function Shown([string[]]$procs) { @([W]::Top() | Where-Object { $_ -ne $script:A -and $_ -ne $script:B -and -not [W]::Cloaked($_) -and ($procs -contains '*' -or (Get-Process -Id ([W]::Pid($_)) -ea 0).ProcessName -in $procs) -and ((Rect $_).R - (Rect $_).L) -gt 50 }) }
# Volet du shell : il prend le premier plan, ou (emoji, presse-papiers) s'affiche sans l'activer
function Volet($k, [string[]]$procs, [int]$sec = 12, [string]$titre = '*') {
    $avant = Shown $procs
    $ecran = if ($procs -contains '*') { [Ecran]::Grab() } else { $null }
    Key $k
    $script:diff = 0
    $ok = WaitFor { ((Fg) -ne $A -and (FgProc) -in $procs -and [W]::Txt((Fg)) -like $titre) -or @(Shown $procs | Where-Object { $avant -notcontains $_ -and [W]::Txt($_) -like $titre }).Count -gt 0 -or ($ecran -and ($script:diff = [Ecran]::Diff($ecran, [Ecran]::Grab())) -gt 60) } $sec
    $neuves = @(Shown $procs | Where-Object { $avant -notcontains $_ } | ForEach-Object { Desc $_ }) -join ' ; '
    $e = if ($ecran) { " ; écran modifié : $($script:diff) points sur $($ecran.Length)" } else { '' }
    @($ok, "premier plan : $(Desc (Fg)) ; affichées : $neuves$e")
}
# Narrateur et Loupe : fermés pour de bon (sinon le courtier d'accessibilité les relance au test suivant)
function StopAT {
    foreach ($n in 'Narrator', 'Magnify') { Get-Process $n -ea 0 | Stop-Process -Force -ea 0 }
    Set-ItemProperty 'HKCU:\Software\Microsoft\Windows NT\CurrentVersion\Accessibility' -Name Configuration -Value '' -ea 0
    [void](WaitFor { -not (Proc Narrator) -and -not (Proc Magnify) } 10)
}
# Raccourci d'une fonction retirée : pas de dialogue « il vous faut une application »
function Retire($k) {
    $avant = [W]::Top()
    Key $k 6000
    $neuves = @([W]::Top() | Where-Object { $avant -notcontains $_ })
    $mauvais = @($neuves | Where-Object { (Get-Process -Id ([W]::Pid($_)) -ea 0).ProcessName -in 'OpenWith', 'WinStore.App' })
    $d = if ($neuves.Count) { ($neuves | ForEach-Object { Desc $_ }) -join ' ; ' } else { 'aucune fenêtre ouverte' }
    @(($mauvais.Count -eq 0), $d)
}

function Suite {
# ---------------------------------------------------------------- menu Démarrer
# Le menu Démarrer d'origine (ou la recherche) ne doit jamais s'ouvrir en plus de LiteStart
function Natif { Start-Sleep -Milliseconds 1500; @(Shown 'StartMenuExperienceHost', 'SearchApp').Count -gt 0 }
T 'Windows seule ouvre le menu Demarrer' 'Win' { Key 'meta_l'; $o = WaitFor { Menu } 8; $n = Natif; Key 'esc'; $f = WaitFor { -not (Menu) } 5; @(($o -and $f -and -not $n), "ouvert=$o, menu d'origine ou recherche affiché=$n, fermé par Échap=$f") }
T 'Windows 2e appui ferme le menu' 'Win, Win' { Key 'meta_l'; $o = WaitFor { Menu } 8; Key 'meta_l'; $f = WaitFor { -not (Menu) } 5; $n = Natif; @(($o -and $f -and -not $n), "ouvert=$o, fermé=$f, menu d'origine ou recherche affiché=$n") }
T 'Ctrl+Echap ouvre le menu Demarrer' 'Ctrl+Échap' { Key 'ctrl-esc'; $o = WaitFor { Menu } 8; $n = Natif; @(($o -and -not $n), "ouvert=$o, menu d'origine ou recherche affiché=$n") }
T 'Windows+1 (bouton Demarrer epingle)' 'Win+1' { Key 'meta_l-1'; $o = WaitFor { Menu } 15; $n = Natif; @(($o -and -not $n), "menu ouvert=$o, menu d'origine ou recherche affiché=$n") }
# ---------------------------------------------------------------- lanceurs
T 'Windows+R Executer' 'Win+R' { Key 'meta_l-r'; $o = WaitFor { @(TopBy '#32770' 'Exécuter').Count -gt 0 } 10; @($o, "Exécuter ouvert=$o") }
T 'Windows+E Explorateur' 'Win+E' { $n0 = @(TopBy 'CabinetWClass' $null).Count; Key 'meta_l-e'; $o = WaitFor { @(TopBy 'CabinetWClass' $null).Count -gt $n0 } 20; @($o, "fenêtres Explorateur $n0 -> $(@(TopBy 'CabinetWClass' $null).Count)") }
T 'Windows+I Parametres' 'Win+I' { Key 'meta_l-i'; $o = WaitFor { Proc SystemSettings } 40; @($o, "SystemSettings lancé=$o") }
T 'Windows+Pause Systeme' 'Win+Pause' { Key 'meta_l-pause'; $o = WaitFor { (Proc SystemSettings) -or @(TopBy 'CabinetWClass' 'Système*').Count } 40; @($o, "page Système ouverte=$o") }
T 'Windows+U Options d ergonomie' 'Win+U' { Key 'meta_l-u'; $o = WaitFor { Proc SystemSettings } 40; @($o, "SystemSettings lancé=$o") }
T 'Ctrl+Maj+Echap Gestionnaire des taches' 'Ctrl+Maj+Échap' { Key 'ctrl-shift-esc'; $o = WaitFor { @(TopBy 'TaskManagerWindow' $null).Count -gt 0 } 40; @($o, "fenêtre du Gestionnaire des tâches=$o") }
T 'Windows+X menu Lien rapide' 'Win+X' { Key 'meta_l-x'; $o = WaitFor { @(TopBy '#32768' $null).Count -gt 0 -or ((Fg) -ne $A -and (FgProc) -eq 'explorer') } 10; @($o, "menu visible=$o ; premier plan : $(Desc (Fg))") }
# osk.exe tourne avec UIAccess (intégrité au-dessus de la session) : Stop-Process ne peut pas le fermer, et resté ouvert
# il prend le focus sur l'écran de verrouillage (Win+L) et revient au premier plan (Win+D). Il se referme par le même raccourci.
T 'Windows+Ctrl+O clavier visuel' 'Win+Ctrl+O' { Key 'meta_l-ctrl-o'; $o = WaitFor { Proc osk } 25; Start-Sleep 2; Key 'meta_l-ctrl-o'; $f = WaitFor { -not (Proc osk) } 15; @(($o -and $f), "osk lancé=$o, refermé par Win+Ctrl+O=$f") }
# Les outils d'accessibilité n'écoutent leurs touches qu'une fois initialisés (lent en émulation) : fenêtre
# visible + 6 s, puis jusqu'à 3 essais de la touche de fermeture
T 'Windows+Ctrl+Entree Narrateur' 'Win+Ctrl+Entrée' {
    Key 'meta_l-ctrl-ret'; $o = WaitFor { Proc Narrator } 30; [void](WaitFor { @(Shown 'Narrator').Count -gt 0 } 30); Start-Sleep 6
    $f = $false; $i = 0
    while ($i -lt 3 -and -not $f) { $i++; Key 'meta_l-ctrl-ret' 3000; $f = WaitFor { -not (Proc Narrator) } 12 }
    StopAT; @(($o -and $f), "Narrateur lancé=$o, refermé par Win+Ctrl+Entrée=$f (essais : $i)")
}
T 'Windows++ Loupe puis Windows+Echap' 'Win++, Win+Échap' {
    Key 'meta_l-equal'; $o = WaitFor { Proc Magnify } 25; [void](WaitFor { @(Shown 'Magnify').Count -gt 0 } 30); Start-Sleep 6
    $f = $false; $i = 0
    while ($i -lt 3 -and -not $f) { $i++; Key 'meta_l-esc' 3000; $f = WaitFor { -not (Proc Magnify) } 12 }
    StopAT; @(($o -and $f), "Loupe ouverte=$o, fermée par Win+Échap=$f (essais : $i)")
}
# ---------------------------------------------------------------- volets du shell
T 'Windows+A Centre de notifications' 'Win+A' { Volet 'meta_l-q' 'ShellExperienceHost' 15 }
T 'Windows+S Recherche' 'Win+S' { Volet 'meta_l-s' 'SearchApp', 'SearchHost', 'SearchUI' 20 }
T 'Windows+Q Recherche' 'Win+Q' { Volet 'meta_l-a' 'SearchApp', 'SearchHost', 'SearchUI' 20 }
T 'Windows+Tab Affichage des taches' 'Win+Tab' { Volet 'meta_l-tab' 'explorer' 15 }
T 'Windows+P Projeter' 'Win+P' { Volet 'meta_l-p' 'ShellExperienceHost', 'explorer', 'DisplaySwitch' 15 'Projeter' }
T 'Windows+K Connecter' 'Win+K' { Volet 'meta_l-k' 'ShellExperienceHost', 'explorer' 15 'Connect*' }
T 'Windows+V Historique du presse-papiers' 'Win+V' { Volet 'meta_l-v' '*' 15 }
T 'Windows+point Emoji' 'Win+.' { Volet 'meta_l-comma' '*' 15 }
T 'Windows+H Dictee' 'Win+H' { $r = Volet 'meta_l-h' '*' 15; Key 'meta_l-h' 3000; Start-Sleep 2; if (@(Shown 'TextInputHost').Count) { Get-Process TextInputHost -ea 0 | Stop-Process -Force -ea 0; Start-Sleep 2 }; $r }
T 'Windows+T barre des taches' 'Win+T' { Key 'meta_l-t'; $o = WaitFor { [W]::Cls((Fg)) -eq 'Shell_TrayWnd' } 8; @($o, "premier plan : $(Desc (Fg))") }
T 'Windows+B zone de notification' 'Win+B' { Key 'meta_l-b'; $o = WaitFor { [W]::Cls((Fg)) -eq 'Shell_TrayWnd' } 8; @($o, "premier plan : $(Desc (Fg))") }
T 'Windows+2 2e bouton de la barre' 'Win+2' { Key 'meta_l-2'; $o = WaitFor { (Fg) -ne $A } 10; @($o, "premier plan : $(Desc (Fg))") }
# ---------------------------------------------------------------- captures d'écran
T 'Windows+Maj+S Capture et croquis' 'Win+Maj+S' { Key 'meta_l-shift-s'; $o = WaitFor { (Proc ScreenClippingHost) -or ((Fg) -ne $A -and (FgProc) -ne 'notepad') } 20; @($o, "outil de capture=$(Proc ScreenClippingHost) ; premier plan : $(Desc (Fg))") }
T 'Impr ecran presse-papiers' 'Impr. écran' { [System.Windows.Forms.Clipboard]::Clear(); Key 'print'; $o = WaitFor { ClipImg } 8; @($o, "image dans le presse-papiers=$o") }
T 'Alt+Impr ecran fenetre active' 'Alt+Impr. écran' { [System.Windows.Forms.Clipboard]::Clear(); Key 'alt-print'; $o = WaitFor { ClipImg } 8; $s = if ($o) { $i = [System.Windows.Forms.Clipboard]::GetImage(); "$($i.Width)x$($i.Height)" } else { '' }; @($o, "image=$o $s") }
T 'Windows+Impr ecran fichier' 'Win+Impr. écran' { $n0 = NbShots; Key 'meta_l-print'; $o = WaitFor { (NbShots) -gt $n0 } 15; @($o, "captures dans $(Shots) : $n0 -> $(NbShots)") }
# ---------------------------------------------------------------- fenêtres
T 'Windows+D affiche le bureau' 'Win+D' { Key 'meta_l-d'; $o = WaitFor { [W]::IsIconic($A) -or [W]::Cls((Fg)) -in 'WorkerW', 'Progman' } 8; Key 'meta_l-d'; $r = WaitFor { -not [W]::IsIconic($A) -and (Fg) -eq $A } 8; @(($o -and $r), "bureau affiché=$o, 2e appui restaure=$r") }
T 'Windows+M reduit tout, Windows+Maj+M restaure' 'Win+M, Win+Maj+M' { Key 'meta_l-semicolon'; $o = WaitFor { [W]::IsIconic($A) -and [W]::IsIconic($B) } 8; Key 'meta_l-shift-semicolon'; $r = WaitFor { -not [W]::IsIconic($A) } 8; @(($o -and $r), "réduites=$o, restaurées=$r") }
T 'Windows+Debut reduit les autres' 'Win+Début' { Key 'meta_l-home'; $o = WaitFor { [W]::IsIconic($B) -and -not [W]::IsIconic($A) } 8; Key 'meta_l-home'; $r = WaitFor { -not [W]::IsIconic($B) } 8; @(($o -and $r), "autres réduites=$o, 2e appui restaure=$r") }
T 'Windows+Gauche ancre a gauche' 'Win+Gauche' { Key 'meta_l-left'; $o = WaitFor { $r = Rect $A; $r.L -lt 20 -and [Math]::Abs($r.R - 640) -lt 40 -and $r.T -le 2 } 8; $s = RectS $A; Key 'esc' 800; @($o, "fenêtre $s") }
T 'Windows+Droite ancre a droite' 'Win+Droite' { Key 'meta_l-right'; $o = WaitFor { $r = Rect $A; [Math]::Abs($r.L - 640) -lt 40 -and $r.R -gt 1260 } 8; $s = RectS $A; Key 'esc' 800; @($o, "fenêtre $s") }
T 'Windows+Haut agrandit, Windows+Bas restaure puis reduit' 'Win+Haut, Win+Bas, Win+Bas' { Key 'meta_l-up'; $z = WaitFor { [W]::IsZoomed($A) } 8; Key 'meta_l-down'; $n = WaitFor { -not [W]::IsZoomed($A) -and -not [W]::IsIconic($A) } 8; Key 'meta_l-down'; $m = WaitFor { [W]::IsIconic($A) } 8; @(($z -and $n -and $m), "agrandie=$z, restaurée=$n, réduite=$m") }
T 'Windows+Maj+Haut etire en hauteur' 'Win+Maj+Haut' { Key 'meta_l-shift-up'; $o = WaitFor { $r = Rect $A; $r.T -le 2 -and $r.B -ge 750 } 8; $s = RectS $A; @($o, "fenêtre $s") }
T 'Alt+Tab change de fenetre' 'Alt+Tab' { Key 'alt-tab'; $o = WaitFor { (Fg) -eq $B } 8; @($o, "premier plan : $(Desc (Fg))") }
T 'Alt+Espace menu systeme' 'Alt+Espace' { Key 'alt-spc'; $o = WaitFor { @(TopBy '#32768' $null).Count -gt 0 } 8; Key 'esc' 800; @($o, "menu système visible=$o") }
# ---------------------------------------------------------------- bureaux virtuels
T 'Bureaux virtuels Win+Ctrl+D, Gauche, Droite, F4' 'Win+Ctrl+D/Gauche/Droite/F4' {
    $n0 = VDCount; $c0 = VDCur
    Key 'meta_l-ctrl-d' 3000; $nouv = WaitFor { (VDCount) -gt $n0 } 10; $c1 = VDCur
    Key 'meta_l-ctrl-left' 3000; $g = WaitFor { (VDCur) -ne $c1 } 8
    Key 'meta_l-ctrl-right' 3000; $d = WaitFor { (VDCur) -eq $c1 } 8
    Key 'meta_l-ctrl-f4' 3000; $f = WaitFor { (VDCount) -eq $n0 } 10
    @(($nouv -and $g -and $d -and $f), "créé=$nouv ($n0 -> $(VDCount)), gauche=$g, droite=$d, fermé=$f")
}
# ---------------------------------------------------------------- édition (Bloc-notes)
T 'Ctrl+A puis Ctrl+C copie' 'Ctrl+A, Ctrl+C' { [void][W]::SendMessage($script:edit, 0x0C, (Z), 'W10L test'); [System.Windows.Forms.Clipboard]::Clear(); Key 'ctrl-q'; Key 'ctrl-c'; $o = WaitFor { (ClipTxt) -eq 'W10L test' } 5; @($o, "presse-papiers='$(ClipTxt)'") }
T 'Ctrl+X coupe, Ctrl+V colle, Ctrl+Z annule' 'Ctrl+X, Ctrl+V, Ctrl+Z' {
    [void][W]::SendMessage($script:edit, 0x0C, (Z), 'W10L test'); Key 'ctrl-q'
    Key 'ctrl-x'; $x = WaitFor { (EditTxt) -eq '' -and (ClipTxt) -eq 'W10L test' } 5
    Key 'ctrl-v'; $v = WaitFor { (EditTxt) -eq 'W10L test' } 5
    # Couper puis coller ne forment qu'une seule étape d'annulation (le texte d'origine revient) : Ctrl+Z est
    # vérifié sur un collage seul dans un champ vide
    [void][W]::SendMessage($script:edit, 0x0C, (Z), ''); [void][W]::SendMessage($script:edit, 0xCD, (Z), (Z))
    Key 'ctrl-v'; [void](WaitFor { (EditTxt) -eq 'W10L test' } 5)
    Key 'ctrl-w'; $z = WaitFor { (EditTxt) -eq '' } 5
    [void][W]::SendMessage($script:edit, 0x0C, (Z), ''); [void][W]::SendMessage($script:edit, 0xB9, (Z), (Z))
    @(($x -and $v -and $z), "couper=$x, coller=$v, annuler=$z")
}
T 'Ctrl+F Rechercher (Bloc-notes)' 'Ctrl+F' { [void][W]::SendMessage($script:edit, 0x0C, (Z), 'W10L test'); Key 'ctrl-f'; $o = WaitFor { @(TopBy '#32770' 'Rechercher').Count -gt 0 } 8; @($o, "dialogue Rechercher=$o") }
T 'Ctrl+S Enregistrer sous (Bloc-notes)' 'Ctrl+S' { [void][W]::SendMessage($script:edit, 0x0C, (Z), 'x'); Key 'ctrl-s' 3000; $o = WaitFor { @(TopBy '#32770' 'Enregistrer sous').Count -gt 0 } 15; [void][W]::SendMessage($script:edit, 0x0C, (Z), ''); [void][W]::SendMessage($script:edit, 0xB9, (Z), (Z)); @($o, "dialogue Enregistrer sous=$o") }
T 'Alt+F4 ferme la fenetre' 'Alt+F4' { [void][W]::ForceFg($B); Start-Sleep -Milliseconds 500; $b = $B; Key 'alt-f4'; $o = WaitFor { -not [W]::IsWindow($b) } 8; @($o, "Bloc-notes fermé=$o") }
# ---------------------------------------------------------------- Explorateur
T 'Explorateur Ctrl+Maj+N, Ctrl+N, Alt+Haut' 'Ctrl+Maj+N, Ctrl+N, Alt+Haut' {
    $ex = "$dir\ex"; Remove-Item $ex -Recurse -Force -ea 0; New-Item -ItemType Directory $ex -Force | Out-Null
    $n0 = @(TopBy 'CabinetWClass' $null).Count
    Start-Process explorer.exe $ex
    [void](WaitFor { @(TopBy 'CabinetWClass' 'ex').Count -gt 0 } 25); Start-Sleep 3
    $w = @(TopBy 'CabinetWClass' 'ex')[0]; [void][W]::ForceFg($w); Start-Sleep 1
    Key 'ctrl-shift-n' 3000; $nd = WaitFor { @(Get-ChildItem $ex -Directory).Count -gt 0 } 8; Key 'ret'
    Start-Sleep 1; [void][W]::ForceFg($w); Start-Sleep -Milliseconds 500
    $n1 = @(TopBy 'CabinetWClass' $null).Count
    Key 'ctrl-n' 3000; $nw = WaitFor { @(TopBy 'CabinetWClass' $null).Count -gt $n1 } 15
    [void][W]::ForceFg($w); Start-Sleep -Milliseconds 500
    Key 'alt-up' 2000; $up = WaitFor { [W]::Txt($w) -eq 'W10LKeys' } 8
    @(($nd -and $nw -and $up), "nouveau dossier=$nd ($(@(Get-ChildItem $ex -Directory).Name)), nouvelle fenêtre=$nw, dossier parent=$up ('$([W]::Txt($w))')")
}
# ---------------------------------------------------------------- fonctions retirées : aucun dialogue d'erreur
T 'Windows+G (Game Bar)' 'Win+G' { Retire 'meta_l-g' }
T 'Windows+C (Cortana retiree)' 'Win+C' { Retire 'meta_l-c' }
T 'Windows+F (Hub de commentaires retire)' 'Win+F' { Retire 'meta_l-f' }
T 'Windows+W (Windows Ink)' 'Win+W' { Retire 'meta_l-z' }
T 'Windows+Ctrl+Q (Assistance rapide retiree)' 'Win+Ctrl+Q' { Retire 'meta_l-ctrl-a' }
# ---------------------------------------------------------------- session
T 'Alt+F4 sur le bureau (Arreter Windows)' 'Win+D, Alt+F4' { Key 'meta_l-d' 2500; Key 'alt-f4' 2500; $o = WaitFor { @(TopBy '#32770' 'Arrêt* Windows').Count -gt 0 } 10; Key 'esc' 1500; $f = WaitFor { @(TopBy '#32770' 'Arrêt* Windows').Count -eq 0 } 5; Key 'meta_l-d' 2000; @(($o -and $f), "dialogue=$o, annulé par Échap=$f") }
T 'Ctrl+Alt+Suppr ecran de securite' 'Ctrl+Alt+Suppr' { Key 'ctrl-alt-delete' 3000; $o = WaitFor { [W]::InputDesk() -ne 'Default' } 15; Key 'esc' 3000; $f = WaitFor { [W]::InputDesk() -eq 'Default' } 20; @(($o -and $f), "écran de sécurité=$o, retour par Échap=$f") }
T 'Windows+L verrouille' 'Win+L' {
    # Verrouillée tant que LogonUI tourne ou qu'aucune fenêtre n'a le premier plan (l'écran de verrouillage
    # peut laisser le bureau d'entrée sur « Default ») ; jusqu'à 3 essais de mot de passe
    Key 'meta_l-l' 3000; $o = WaitFor { [W]::InputDesk() -ne 'Default' -or (Proc LogonUI) } 15
    $u = $false; $i = 0
    while ($i -lt 3 -and -not $u) {
        $i++; Key 'spc' 4000; Key 'ctrl-q' 800; Com 'TYPE Test1234!{ENTER}'; Start-Sleep 5
        $u = WaitFor { [W]::InputDesk() -eq 'Default' -and -not (Proc LogonUI) -and (Fg) -ne (Z) } 40
    }
    @(($o -and $u), "verrouillé=$o, déverrouillé avec le mot de passe=$u (essais : $i)")
}

}

Suite
$ko = @($res | Where-Object Etat -ne 'OK')
Com ("BILAN {0} raccourcis testés, {1} OK, {2} en échec" -f $res.Count, ($res.Count - $ko.Count), $ko.Count)
if ($ko.Count) {
    Com ("ECHECS : " + (($ko | ForEach-Object Nom) -join ';'))
    # 2e passage des échecs sans LiteStart : l'échec vient-il du menu maison ou de Windows ?
    $Seulement = (@($ko | Where-Object { $_.Nom -notmatch 'menu Demarrer|Windows\+1|2e appui' } | ForEach-Object Nom) -join ';')
    if ($Seulement) {
        & 'C:\Program Files\LiteStart\LiteStart.exe' -quit; Start-Sleep 3
        if (Get-Process LiteStart -ea 0) { Get-Process LiteStart -ea 0 | Stop-Process -Force -ea 0; Start-Sleep 2 }
        $passe = ' [sans LiteStart]'; $res.Clear()
        Com "2e PASSAGE sans LiteStart (processus présent : $(Proc LiteStart))"
        Suite
        Com ("BILAN sans LiteStart : {0} testés, {1} OK" -f $res.Count, @($res | Where-Object Etat -eq 'OK').Count)
        schtasks.exe /Run /TN '\Win10Lite\LiteStart' | Out-Null; Start-Sleep 5
        Com "LiteStart relancé : $(Proc LiteStart)"
    }
}
Com 'KEYSDONE'
