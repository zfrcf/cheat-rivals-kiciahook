# Win10 Lite FR - à chaque ouverture de session : place le menu Démarrer (Open-Shell) au centre,
# juste au-dessus de la barre des tâches, comme sous Windows 11. Le bouton Démarrer d'origine est
# masqué par TaskbarX (-hps=1) ; un bouton « Démarrer » est épinglé au centre de la barre.
$ErrorActionPreference = 'SilentlyContinue'
Add-Type -Namespace W10L -Name I -MemberDefinition @'
[DllImport("user32.dll")] public static extern System.IntPtr FindWindow(string c, string w);
[DllImport("user32.dll")] public static extern System.IntPtr FindWindowEx(System.IntPtr p, System.IntPtr a, string c, string w);
[DllImport("user32.dll")] public static extern bool SetProcessDPIAware();
[DllImport("user32.dll")] public static extern int GetSystemMetrics(int i);
[DllImport("user32.dll")] public static extern uint GetDpiForWindow(System.IntPtr h);
[DllImport("user32.dll")] public static extern bool GetWindowRect(System.IntPtr h, out RECT r);
public struct RECT { public int Left, Top, Right, Bottom; }
'@
[void][W10L.I]::SetProcessDPIAware()
$deadline = (Get-Date).AddMinutes(10)
do { $tray = [W10L.I]::FindWindow('Shell_TrayWnd', $null); if ($tray -eq [IntPtr]::Zero) { Start-Sleep 3 } }
while ($tray -eq [IntPtr]::Zero -and (Get-Date) -lt $deadline)
if ($tray -eq [IntPtr]::Zero) { exit 1 }

$scale = [Math]::Max(1.0, [W10L.I]::GetDpiForWindow($tray) / 96.0)
$screenW = [W10L.I]::GetSystemMetrics(0)
$startLeft = 0
$btn = [W10L.I]::FindWindowEx($tray, [IntPtr]::Zero, 'Start', $null)
if ($btn -ne [IntPtr]::Zero) { $r = New-Object W10L.I+RECT; if ([W10L.I]::GetWindowRect($btn, [ref]$r)) { $startLeft = $r.Left } }

$k = 'HKCU:\Software\OpenShell\StartMenu\Settings'
if (-not (Test-Path $k)) { New-Item -Path $k -Force | Out-Null }
$sm = "$env:ProgramFiles\Open-Shell\StartMenu.exe"
for ($i = 0; $i -lt 40 -and -not (Get-Process StartMenu); $i++) { Start-Sleep 3 }

# Largeur réelle du menu (mesurée une fois par compte : ouverture/fermeture éclair du menu)
$menuW96 = (Get-ItemProperty -Path $k -Name 'W10L_MenuWidth96').W10L_MenuWidth96
if (-not $menuW96 -and (Test-Path $sm)) {
    Start-Sleep 5
    Start-Process -FilePath $sm -ArgumentList '-open'
    for ($i = 0; $i -lt 20; $i++) {
        Start-Sleep -Milliseconds 500
        $m = [W10L.I]::FindWindow('OpenShell.CMenuContainer', $null)
        if ($m -ne [IntPtr]::Zero) {
            $r = New-Object W10L.I+RECT
            if ([W10L.I]::GetWindowRect($m, [ref]$r) -and ($r.Right - $r.Left) -gt 100) {
                $menuW96 = [int](($r.Right - $r.Left) / $scale); break
            }
        }
    }
    Start-Process -FilePath $sm -ArgumentList '-toggle'
    if ($menuW96) { Set-ItemProperty -Path $k -Name 'W10L_MenuWidth96' -Value $menuW96 -Type DWord }
}
if (-not $menuW96) { $menuW96 = 432 }   # valeur de secours (style Windows 7 à 100 %)
$offset = [int](($screenW - $menuW96 * $scale) / 2 - $startLeft)
Set-ItemProperty -Path $k -Name 'HorizontalMenuOffset' -Value ([Math]::Max(0, $offset)) -Type DWord
Set-ItemProperty -Path $k -Name 'VerticalMenuOffset' -Value ([int](-12 * $scale)) -Type DWord

# Open-Shell relit ses réglages sans redémarrer
if (Test-Path $sm) { Start-Process -FilePath $sm -ArgumentList '-reloadsettings' }
