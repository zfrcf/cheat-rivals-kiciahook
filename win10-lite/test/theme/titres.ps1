# Essai dans la VM : thème visuel de Windows 11 (aero.msstyles signé Microsoft) et icônes de Windows 11
# (mod Windhawk Resource Redirect). Captures avant / après demandées à l'hôte (lignes SHOT sur COM1).
$ErrorActionPreference = 'Continue'
$src = Split-Path -Parent $MyInvocation.MyCommand.Path
$log = 'C:\W10LKeys\titre6.txt'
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
Get-Process osk, Magnify, Narrator -ea 0 | Stop-Process -Force
Remove-ItemProperty 'HKCU:\Software\Microsoft\Windows NT\CurrentVersion\Accessibility' -Name Configuration -ea 0
Get-Process osk, Magnify, Narrator -ea 0 | Stop-Process -Force
Add-Type @"
using System; using System.Runtime.InteropServices;
public static class Dwm {
  [StructLayout(LayoutKind.Sequential)] public struct P { public uint Color, Afterglow, ColorBalance, AfterglowBalance, BlurBalance, GlassReflection, OpaqueBlend; }
  [DllImport("dwmapi.dll", EntryPoint="#131")] static extern int Set(ref P p, uint u);
  [DllImport("dwmapi.dll", EntryPoint="#127")] static extern int Get(out P p);
  public static int Blue(){ P p; Get(out p); p.Color = 0xC40078D7; p.Afterglow = 0xC40078D7; p.ColorBalance = 89; p.AfterglowBalance = 10; p.BlurBalance = 1; return Set(ref p, 0); }
  public static string Now(){ P p; Get(out p); return string.Format("{0:X8} {1}/{2}/{3}", p.Color, p.ColorBalance, p.AfterglowBalance, p.BlurBalance); }
}
"@
# Tâche TaskbarX à la demande (comme Specialize.ps1)
$tbx = "$env:ProgramFiles\TaskbarX"; $a = (Get-Content 'C:\Windows\Setup\Scripts\taskbarx-args.txt' -Raw -ea 0); if (-not $a) { $a = '-tbs=0 -as=cubiceaseinout -asp=300 -lr=400 -oblr=400 -ptbo=0 -stbo=0 -cib=0 -sr=0 -hps=1 -hss=1' }
$set = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -ExecutionTimeLimit ([TimeSpan]::Zero) -MultipleInstances IgnoreNew -Priority 4
$act = New-ScheduledTaskAction -Execute "$tbx\TaskbarX.exe" -Argument $a.Trim() -WorkingDirectory $tbx
$pri = New-ScheduledTaskPrincipal -GroupId 'S-1-5-32-545' -RunLevel Limited
Register-ScheduledTask -TaskName 'TaskbarX' -TaskPath '\Win10Lite\' -Action $act -Principal $pri -Settings $set -Force | Out-Null
Com ("Tache TaskbarX : " + [bool](Get-ScheduledTask -TaskPath '\Win10Lite\' -TaskName 'TaskbarX' -ea 0))
# Nouveau LiteStart
& cmd.exe /c "$src\s.cmd"
Com ("Bleu force : " + [Dwm]::Blue() + " -> " + [Dwm]::Now())
Start-Process explorer.exe 'shell:MyComputerFolder'; $e = WaitWin 'CabinetWClass' '*' 40; if ($e -ne [IntPtr]::Zero) { [void][W]::MoveWindow($e, 40, 30, 700, 420, $true); [void][W]::Click($e) }
Start-Sleep 5; Shot 'n0-bleu-sans-litestart'
Start-ScheduledTask -TaskPath '\Win10Lite\' -TaskName 'LiteStart'; Start-Sleep 20
Com ("Apres demarrage LiteStart : " + [Dwm]::Now())
[void][W]::Click($e); Start-Sleep 3; Shot 'n1-litestart-demarre'
Com ("Bleu force 2 : " + [Dwm]::Blue()); Start-Sleep 8
Com ("8 s plus tard : " + [Dwm]::Now())
[void][W]::Click($e); Start-Sleep 3; Shot 'n2-apres-changement'
CloseAll
$tb0 = (Get-Process TaskbarX -ea 0).Id
Stop-Process -Name explorer -Force; Start-Sleep 15
if (-not (Get-Process explorer -ea 0)) { Start-Process explorer.exe }
Start-Sleep 75
Com ("TaskbarX avant $tb0 apres $((Get-Process TaskbarX -ea 0).Id)")
Shot 'n3-explorer-relance'
Get-Content "$env:TEMP\LiteStart.log" -ea 0 | Select-Object -Last 8 | ForEach-Object { Com "LOG $_" }
Com 'KEYSDONE'
