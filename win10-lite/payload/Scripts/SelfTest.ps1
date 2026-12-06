# Win10 Lite FR - auto-diagnostic. Lancer : powershell -ExecutionPolicy Bypass -File C:\Windows\Setup\Scripts\SelfTest.ps1
param([string]$Tag = 'manuel', [switch]$Serial, [switch]$ExpectTestMod)
$ErrorActionPreference = 'SilentlyContinue'
$admin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
if (-not $admin) {  # les vérifications Appx/capacités exigent les droits administrateur
    $a = @('-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', "`"$PSCommandPath`"", '-Tag', $Tag)
    if ($Serial) { $a += '-Serial' }; if ($ExpectTestMod) { $a += '-ExpectTestMod' }
    Start-Process powershell.exe -Verb RunAs -ArgumentList $a; exit
}
$dir = 'C:\Windows\Setup\Scripts'
$out = "$dir\SelfTest-$Tag.txt"
$port = $null
if ($Serial) { try { $port = New-Object System.IO.Ports.SerialPort 'COM1', 115200; $port.Encoding = [Text.Encoding]::UTF8; $port.Open() } catch { $port = $null } }
$script:fails = 0
function Say($s) { Add-Content -LiteralPath $out -Value $s -Encoding UTF8; if ($port) { $port.WriteLine("W10L| $s") } }
function Check($name, [bool]$ok, $detail = '') {
    if (-not $ok) { $script:fails++ }
    Say ("{0} {1} {2}" -f ($(if ($ok) { '[OK]  ' } else { '[ECHEC]' })), $name, $detail)
}
Remove-Item -LiteralPath $out -ErrorAction SilentlyContinue
$os = Get-CimInstance Win32_OperatingSystem
Say "=== Win10 Lite FR - auto-test '$Tag' - $(Get-Date -Format s) ==="
Say ("Systeme : {0} build {1} ({2})" -f $os.Caption, $os.BuildNumber, ($os.MUILanguages -join ','))
Check 'Windows 10 22H2 (build 19045)' ($os.BuildNumber -eq '19045')

# Applications retirées
$appx = Get-Content "$dir\appx-remove.txt" -Encoding UTF8 | ForEach-Object { $_.Trim() } | Where-Object { $_ -and -not $_.StartsWith('#') }
$prov = (Get-AppxProvisionedPackage -Online).DisplayName
$inst = (Get-AppxPackage -AllUsers).Name
Check 'Inventaire des applications lisible' ($inst.Count -gt 10) ("$($inst.Count) paquets")
$left = $appx | Where-Object { $prov -contains $_ -or $inst -contains $_ }
Check 'Applications inutiles retirees' (-not $left) ($left -join ', ')
Check 'Cortana absente' (-not ($inst -contains 'Microsoft.549981C3F5F10'))
Say ("  Applis Store restantes : " + (($inst | Where-Object { $_ -notmatch '^(Microsoft\.(VCLibs|NET|UI\.Xaml|Services)|windows\.|Windows\.|Microsoft\.Windows\.|Microsoft\.AAD|Microsoft\.AccountsControl|Microsoft\.LockApp|Microsoft\.ECApp|Microsoft\.CredDialogHost|Microsoft\.Win32WebViewHost|Microsoft\.BioEnrollment|MicrosoftWindows\.|c5e2524a|E2A4F912|F46D4000|1527c705|Microsoft\.Advertising|InputApp|NcsiUwpApp|Microsoft\.MicrosoftEdgeDevTools|Microsoft\.AsyncTextService)' } | Sort-Object -Unique) -join ', '))

# Politiques IA / pub / télémétrie
$p = 'HKLM:\SOFTWARE\Policies\Microsoft\Windows'
Check 'Cortana desactivee (strategie)' ((Get-ItemProperty "$p\Windows Search").AllowCortana -eq 0)
Check 'Recherche web/Bing desactivee' ((Get-ItemProperty "$p\Windows Search").DisableWebSearch -eq 1)
Check 'Copilot desactive (machine)' ((Get-ItemProperty "$p\WindowsCopilot").TurnOffWindowsCopilot -eq 1)
Check 'Copilot desactive (utilisateur)' ((Get-ItemProperty 'HKCU:\Software\Policies\Microsoft\Windows\WindowsCopilot').TurnOffWindowsCopilot -eq 1)
Check 'Copilot/Sidebar Edge desactives' ((Get-ItemProperty 'HKLM:\SOFTWARE\Policies\Microsoft\Edge').HubsSidebarEnabled -eq 0)
Check 'Applis sponsorisees bloquees' ((Get-ItemProperty "$p\CloudContent").DisableWindowsConsumerFeatures -eq 1)
Check 'Actualites/meteo barre des taches off' ((Get-ItemProperty "$p\Windows Feeds").EnableFeeds -eq 0)
Check 'Reste sur Windows 10 (pas de bascule W11)' ((Get-ItemProperty "$p\WindowsUpdate").ProductVersion -eq 'Windows 10')
Check 'Service DiagTrack desactive' ((Get-Service DiagTrack).StartType -eq 'Disabled')
Check 'OneDrive non installe' (-not (Test-Path "$env:LOCALAPPDATA\Microsoft\OneDrive\OneDrive.exe") -and -not (Test-Path "$env:SystemRoot\SysWOW64\OneDriveSetup.exe"))
Check 'Fichier hosts intact (symboles Windhawk joignables)' (-not (Select-String -Path "$env:SystemRoot\System32\drivers\etc\hosts" -Pattern 'msdl\.microsoft\.com' -Quiet))
$ie = Get-WindowsCapability -Online | Where-Object { $_.Name -like 'Browser.InternetExplorer*' -and $_.State -eq 'Installed' }
Check 'Internet Explorer retire' (-not $ie)

# Interface style Windows 11
$ex = Get-Process explorer
Check 'Explorateur actif' ([bool]$ex)
Check 'Theme sombre' ((Get-ItemProperty 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Themes\Personalize').SystemUsesLightTheme -eq 0)
Check 'TaskbarX en cours (icones centrees)' ([bool](Get-Process TaskbarX))
Check 'TaskbarX au demarrage' ([bool](Get-ItemProperty 'HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Run').TaskbarX)
Check 'Open-Shell en cours (menu Demarrer)' ([bool](Get-Process StartMenu))
$skins = (Get-ChildItem "$env:ProgramFiles\Open-Shell\Skins" -Filter *.skin7).BaseName
Say ("  Skins Open-Shell : " + ($skins -join ', '))
Check 'Fond d ecran Win10 Lite en place' ((Get-Item "$env:SystemRoot\Web\Wallpaper\Windows\img0.jpg").Length -lt 2MB)

# Windhawk
Check 'Windhawk installe' (Test-Path "$env:ProgramFiles\Windhawk\windhawk.exe")
Check 'Windhawk en cours' ([bool](Get-Process windhawk))
$whMods = @(); foreach ($e in $ex) { $whMods += $e.Modules | Where-Object { $_.ModuleName -like 'windhawk*' } }
Say ("  Modules Windhawk dans explorer : " + (($whMods.ModuleName | Sort-Object -Unique) -join ', '))
Check 'Moteur Windhawk injecte dans explorer.exe' ($whMods.Count -gt 0)
if ($ExpectTestMod) {
    Check 'Mod de test Windhawk charge dans explorer' (Test-Path 'C:\Windows\Temp\w10lite-windhawk-mod-ok.txt') ((Get-Content 'C:\Windows\Temp\w10lite-windhawk-mod-ok.txt' -Raw) -replace '\s+', ' ')
}
$crash = Get-WinEvent -FilterHashtable @{LogName = 'Application'; Id = 1000; StartTime = $os.LastBootUpTime } | Where-Object { $_.Message -match 'explorer\.exe|StartMenu|TaskbarX|windhawk' }
Check 'Aucun plantage explorer/Open-Shell/TaskbarX/Windhawk' (-not $crash) ($crash | Select-Object -First 1 | ForEach-Object { $_.Message.Split("`n")[0] })

# Légèreté
$c = Get-CimInstance Win32_LogicalDisk -Filter "DeviceID='C:'"
Say ("Mesures : disque C: utilise {0:N1} Go | RAM utilisee {1:N2} Go | {2} processus | {3} services actifs" -f (($c.Size - $c.FreeSpace) / 1GB), (($os.TotalVisibleMemorySize - $os.FreePhysicalMemory) / 1MB), (Get-Process).Count, (Get-Service | Where-Object Status -eq 'Running').Count)
Say ("RESULTAT {0} : {1} echec(s)" -f $Tag, $script:fails)
if ($port) { $port.Close() }
