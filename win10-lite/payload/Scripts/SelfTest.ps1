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
$langs = [string]::Join(',', [string[]]$os.MUILanguages)
Say ("Systeme : {0} build {1} ({2})" -f $os.Caption, $os.BuildNumber, $langs)
Check 'Windows 10 22H2 (build 19045)' ($os.BuildNumber -eq '19045')
Check 'Scripts d installation termines (specialize + 1re session)' ((Test-Path 'C:\Windows\Setup\Scripts\Specialize.ok') -and (Test-Path 'C:\Windows\Setup\Scripts\FirstLogon.ok')) ((Get-ChildItem 'C:\Windows\Setup\Scripts' -Filter *.ok -ErrorAction SilentlyContinue).Name -join ', ')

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
Check 'TaskbarX relancable apres redemarrage de l Explorateur (tache)' ([bool](Get-ScheduledTask -TaskPath '\Win10Lite\' -TaskName 'TaskbarX' -ErrorAction SilentlyContinue))
# Menu Démarrer LiteStart (style Windows 11)
$lsp = Get-Process LiteStart
Check 'LiteStart en cours (menu Demarrer)' ([bool]$lsp) ("{0:N1} Mo en memoire" -f (($lsp | Measure-Object WorkingSet64 -Sum).Sum / 1MB))
$lsTask = Get-ScheduledTask -TaskPath '\Win10Lite\' -TaskName 'LiteStart'
Check 'LiteStart lance a l ouverture de session (tache, droits eleves)' ($lsTask -and [string]$lsTask.Principal.RunLevel -eq 'Highest')
$lsLog = (Get-Content -LiteralPath "$env:TEMP\LiteStart.log" -Encoding UTF8 -Raw) -replace '\s+', ' '
Say ("  Journal LiteStart : " + $lsLog)
$nApps = if ($lsLog -match '(\d+) applications') { [int]$Matches[1] } else { 0 }
Check 'LiteStart : applications listees + touche Windows captee + mode administrateur' (($nApps -ge 20) -and ($lsLog -match 'crochet actif') -and ($lsLog -match 'mode administrateur')) ("$nApps applications")
Add-Type -Namespace W10L -Name LS -MemberDefinition @'
[DllImport("user32.dll", CharSet = CharSet.Unicode)] public static extern System.IntPtr FindWindow(string c, System.IntPtr w);
[DllImport("user32.dll")] public static extern bool PostMessage(System.IntPtr h, uint m, System.IntPtr w, System.IntPtr l);
[DllImport("user32.dll")] public static extern bool IsWindowVisible(System.IntPtr h);
[DllImport("user32.dll")] public static extern bool GetWindowRect(System.IntPtr h, out RECT r);
[DllImport("user32.dll")] public static extern void keybd_event(byte vk, byte scan, uint flags, System.UIntPtr extra);
public static void WinKey() { keybd_event(0x5B, 0, 0, System.UIntPtr.Zero); System.Threading.Thread.Sleep(60); keybd_event(0x5B, 0, 2, System.UIntPtr.Zero); }
[DllImport("user32.dll", CharSet = CharSet.Unicode, EntryPoint = "FindWindowW")] public static extern System.IntPtr FindTitled(string c, string t);
[DllImport("dwmapi.dll")] static extern int DwmGetWindowAttribute(System.IntPtr h, int a, out int v, int s);
// Fenêtre du menu Démarrer d'origine ou de la recherche réellement affichée (ni cachée ni « cloaked »)
public static bool Shown(string title) { var h = FindTitled("Windows.UI.Core.CoreWindow", title); int c = 0; return h != System.IntPtr.Zero && IsWindowVisible(h) && (DwmGetWindowAttribute(h, 14, out c, 4) != 0 || c == 0); }
public struct RECT { public int Left, Top, Right, Bottom; }
'@
$lsw = [W10L.LS]::FindWindow('LiteStartMenu', [IntPtr]::Zero)   # $null deviendrait "" (titre vide) : passer un pointeur nul
$shown = $false; $hidden = $false; $geo = ''; $seq = ''; $stays = $false; $native = $false
if ($lsw -ne [IntPtr]::Zero) {
    [W10L.LS]::WinKey()   # vrai appui sur la touche Windows (crochet clavier de LiteStart), comme un utilisateur
    for ($i = 0; $i -lt 20 -and -not $shown; $i++) { Start-Sleep -Milliseconds 500; $shown = [W10L.LS]::IsWindowVisible($lsw) }
    if ($Serial) { Say '  MENU-OUVERT (capture)' }
    # Le menu doit rester ouvert (12 s, relevé toutes les 0,5 s) et finir son animation d'ouverture
    for ($i = 0; $i -lt 24; $i++) { Start-Sleep -Milliseconds 500; $seq += [string][int][W10L.LS]::IsWindowVisible($lsw) }
    $stays = $shown -and ($seq -notmatch '0')
    $native = [W10L.LS]::Shown('Démarrer') -or [W10L.LS]::Shown('Recherche')   # la touche ne doit ouvrir que LiteStart
    $r = New-Object W10L.LS+RECT; if ([W10L.LS]::GetWindowRect($lsw, [ref]$r)) { $geo = "{0}x{1} en ({2},{3})" -f ($r.Right - $r.Left), ($r.Bottom - $r.Top), $r.Left, $r.Top }
    [W10L.LS]::WinKey()   # second appui : referme le menu
    for ($i = 0; $i -lt 10 -and -not $hidden; $i++) { Start-Sleep -Milliseconds 500; $hidden = -not [W10L.LS]::IsWindowVisible($lsw) }
}
Check 'Menu Demarrer s ouvre, reste ouvert et se ferme (touche Windows)' ($shown -and $stays -and $hidden -and -not $native) ("$geo, visible : $seq, menu d'origine ou recherche : $native")
if (-not ($shown -and $stays -and $hidden -and -not $native)) { Say ('  Journal LiteStart (fin) : ' + ((Get-Content -LiteralPath "$env:TEMP\LiteStart.log" -Encoding UTF8 -Tail 8) -join ' | ')) }
$lnkT = (New-Object -ComObject WScript.Shell).CreateShortcut("$env:ProgramData\Microsoft\Windows\Start Menu\Programs\Démarrer.lnk")
Check 'Bouton Demarrer centre epingle (ouvre LiteStart)' ($lnkT.TargetPath -like '*\LiteStart\LiteStart.exe' -and $lnkT.Arguments -eq '-toggle') ($lnkT.TargetPath + ' ' + $lnkT.Arguments)
# Épingle réellement posée par LayoutModification.xml (copie du raccourci et/ou liste Taskband de l'utilisateur)
$tbDir = "$env:APPDATA\Microsoft\Internet Explorer\Quick Launch\User Pinned\TaskBar"
$tbLnk = @(Get-ChildItem $tbDir -Filter *.lnk -ea 0 | ForEach-Object { (New-Object -ComObject WScript.Shell).CreateShortcut($_.FullName).TargetPath })
$tbFav = (Get-ItemProperty 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Explorer\Taskband' -ea 0).Favorites
$tbTxt = if ($tbFav) { [Text.Encoding]::Unicode.GetString($tbFav) } else { '' }
Check 'Bouton Demarrer present dans la barre des taches' ((@($tbLnk | Where-Object { $_ -like '*\LiteStart\LiteStart.exe' }).Count -gt 0) -or ($tbTxt -match 'LiteStart|D.marrer\.lnk')) ((Get-ChildItem $tbDir -Filter *.lnk -ea 0).Name -join ', ')
Check 'Open-Shell absent (remplace par LiteStart)' (-not (Test-Path "$env:ProgramFiles\Open-Shell"))
Check 'Bouton Demarrer d origine masque (TaskbarX -hps=1)' ((Get-ItemProperty 'HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Run').TaskbarX -match '-hps=1')

# --- Compatibilité des applications ---
$nfx = Get-WindowsOptionalFeature -Online -FeatureName NetFx3
# Activé à la première session : juste après, il peut rester « EnablePending » jusqu'au redémarrage suivant
$nfxOk = ($nfx.State -eq 'Enabled') -or ($Tag -eq 'phase1' -and [string]$nfx.State -eq 'EnablePending')
Check '.NET Framework 3.5 active' $nfxOk ([string]$nfx.State)
$vc = @{ '2005' = 'msvcr80.dll'; '2008' = 'msvcr90.dll'; '2010' = 'msvcr100.dll'; '2012' = 'msvcr110.dll'; '2013' = 'msvcr120.dll'; '2015-2022' = 'vcruntime140.dll' }
$sxs = Get-ChildItem "$env:SystemRoot\WinSxS" -Directory -Filter '*microsoft.vc*crt*' -ErrorAction SilentlyContinue
foreach ($v in $vc.Keys | Sort-Object) {
    $f = $vc[$v]
    $ok = if ($v -in '2005', '2008') { [bool]($sxs | Where-Object { $_.Name -like ('*vc' + ('80', '90')[[int]($v -eq '2008')] + '.crt*') }) }
          else { (Test-Path "$env:SystemRoot\System32\$f") -and (Test-Path "$env:SystemRoot\SysWOW64\$f") }
    Check "Visual C++ $v (x86 + x64)" $ok
}
Check 'DirectX 9 (d3dx9_43, xinput1_3)' ((Test-Path "$env:SystemRoot\System32\d3dx9_43.dll") -and (Test-Path "$env:SystemRoot\SysWOW64\xinput1_3.dll"))
$s32 = "$env:SystemRoot\System32"; $s64 = "$env:SystemRoot\SysWOW64"
Check 'DirectX 11 natif (d3d11, dxgi) + D3DX11/D3DCompiler 43' ((Test-Path "$s32\d3d11.dll") -and (Test-Path "$s32\dxgi.dll") -and (Test-Path "$s32\d3dx11_43.dll") -and (Test-Path "$s64\d3dx11_43.dll") -and (Test-Path "$s32\D3DCompiler_43.dll"))
$drvList = (& pnputil.exe /enum-drivers) -join "`n"
foreach ($inf in 'nv_dispi.inf', 'nvhda.inf', 'nvppc.inf', 'netwtw6e.inf', 'ibtusb.inf') {
    Check "Pilote en magasin : $inf" ($drvList -match [regex]::Escape($inf))
}
$physx = Get-ItemProperty 'HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Uninstall\*', 'HKLM:\SOFTWARE\WOW6432Node\Microsoft\Windows\CurrentVersion\Uninstall\*' -ErrorAction SilentlyContinue | Where-Object { $_.DisplayName -like '*PhysX*' }
Check 'NVIDIA PhysX installe' ([bool]$physx) ($physx.DisplayName -join ', ')
Check 'Dossier temporaire des pilotes supprime' (-not (Test-Path "$env:SystemRoot\Temp\W10L-Drivers"))
Check 'Microsoft Store present' ($inst -contains 'Microsoft.WindowsStore')

# --- Plus de stockage et de RAM ---
Check 'Hibernation desactivee (pas de hiberfil.sys)' (-not (Test-Path "$env:SystemDrive\hiberfil.sys" -ErrorAction SilentlyContinue))
$compact = (& compact.exe /CompactOS:query) -join ' '
Check 'Systeme compresse (Compact OS)' (($compact -match 'compact') -and ($compact -notmatch 'n.est pas|is not')) ($compact.Substring(0, [Math]::Min(160, $compact.Length)))
$rs = (& dism.exe /Online /Get-ReservedStorageState) -join ' '
Check 'Stockage reserve desactive' ($rs -match 'd.sactiv|disabled') ($rs -replace '.*(Reserved|stockage)', '$1')
Check 'Service SysMain actif (disque dur)' ((Get-Service SysMain).StartType -eq 'Automatic')
Check 'Fond d ecran Win10 Lite en place' ((Get-Item "$env:SystemRoot\Web\Wallpaper\Windows\img0.jpg").Length -lt 2MB)
# Bureau épuré : ni corbeille ni raccourci Edge
$hide = (Get-ItemProperty 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Explorer\HideDesktopIcons\NewStartPanel' -ErrorAction SilentlyContinue).'{645FF040-5081-101B-9F08-00AA002F954E}'
Check 'Corbeille masquee sur le bureau' ($hide -eq 1)
$deskLnk = @(foreach ($d in [Environment]::GetFolderPath('Desktop'), [Environment]::GetFolderPath('CommonDesktopDirectory')) {
    foreach ($n in 'Microsoft Edge.lnk', 'Spotify.lnk', 'Steam.lnk') { Join-Path $d $n } }) | Where-Object { Test-Path -LiteralPath $_ }
Check 'Pas de raccourci Edge, Spotify ou Steam sur le bureau' (@($deskLnk).Count -eq 0) ($deskLnk -join ', ')
$rtu = (Get-ItemProperty 'HKLM:\SYSTEM\CurrentControlSet\Control\TimeZoneInformation' -ErrorAction SilentlyContinue).RealTimeIsUniversal
Check 'Horloge materielle en UTC (double demarrage Linux)' ($rtu -eq 1) ("fuseau : " + (Get-TimeZone).Id)
$svcOff = @('TrkWks', 'MapsBroker' | Where-Object { (Get-Service $_ -ErrorAction SilentlyContinue).StartType -ne 'Disabled' })
Check 'Services inutiles coupes (TrkWks, MapsBroker)' ($svcOff.Count -eq 0) ($svcOff -join ', ')

# --- Outils de développement et applis (dossier Apps du support) ---
# PATH et variables relus dans le registre : ceux de ce processus datent d'avant les installations par utilisateur
foreach ($v in 'JAVA_HOME', 'JAVA21_HOME', 'JAVA25_HOME', 'GRADLE_HOME') { Set-Item "env:$v" ([Environment]::GetEnvironmentVariable($v, 'Machine')) }
$env:Path = [Environment]::ExpandEnvironmentVariables([Environment]::GetEnvironmentVariable('Path', 'Machine') + ';' + [Environment]::GetEnvironmentVariable('Path', 'User'))
function Ver($cmdLine) { ((& cmd.exe /d /c "$cmdLine 2>&1") | Out-String).Trim() -replace '\s+', ' ' }
$pyV = Ver 'python --version'; $pyL = Ver 'py --version'
Check 'Python (python + lanceur py, PATH systeme)' (($pyV -match '^Python 3\.\d+') -and ($pyL -match '^Python 3\.\d+')) "$pyV / py : $pyL"
$jv = Ver 'java -version'; $jc = Ver 'javac -version'
Check 'Java 25 par defaut (java, javac, JAVA_HOME)' (($jv -match 'version "25') -and ($jc -match '^javac 25') -and ($env:JAVA_HOME -like '*jdk-25*')) "$($jv.Substring(0, [Math]::Min(70, $jv.Length))) ; JAVA_HOME=$env:JAVA_HOME"
# java -version écrit sur la sortie d'erreur, que ce script ignore (SilentlyContinue) : passer par cmd.exe
$j21 = Ver 'set PATH=%JAVA21_HOME%\bin;%PATH%&& java -version'
Check 'JDK 21 installe (JAVA21_HOME)' ($j21 -match 'version "21') "$($j21.Substring(0, [Math]::Min(40, $j21.Length))) ; $env:JAVA21_HOME"
$gv = Ver 'gradle --version'
Check 'Gradle (PATH systeme, GRADLE_HOME)' ($gv -match 'Gradle \d+\.\d+') ([regex]::Match($gv, 'Gradle [\d.]+').Value + " ; $env:GRADLE_HOME")
$steam = "${env:ProgramFiles(x86)}\Steam\steam.exe"
Check 'Steam installe (menu Demarrer, pas sur le bureau)' ((Test-Path -LiteralPath $steam) -and -not (Test-Path "$env:PUBLIC\Desktop\Steam.lnk")) $steam
Check 'Steam en francais au premier lancement' ((Get-ItemProperty 'HKCU:\Software\Valve\Steam' -ErrorAction SilentlyContinue).Language -eq 'french')
$uaOk = Test-Path "$env:LOCALAPPDATA\Win10Lite\UserApps.ok"
Check 'Applis par utilisateur installees sans droits admin (tache)' $uaOk (Get-Content "$env:LOCALAPPDATA\Win10Lite\UserApps.ok" -ErrorAction SilentlyContinue)
if (-not $uaOk) { Get-Content "$env:LOCALAPPDATA\Win10Lite\UserApps.log" -Tail 25 -ErrorAction SilentlyContinue | ForEach-Object { Say "  | $_" } }
Check 'Spotify installe (par utilisateur, pas de lancement au demarrage)' ((Test-Path "$env:APPDATA\Spotify\Spotify.exe") -and -not (Get-ItemProperty 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Run' -ErrorAction SilentlyContinue).Spotify) ([regex]::Match((Get-Content "$env:APPDATA\Spotify\prefs" -Raw -ErrorAction SilentlyContinue), 'app\.last-launched-version="?[\d.]+').Value)
$spCfg = Get-Content "$env:APPDATA\spicetify\config-xpui.ini" -Raw -ErrorAction SilentlyContinue
Check 'Spicetify applique a Spotify (commande dans le PATH)' ((Test-Path "$env:APPDATA\Spotify\Apps\xpui\spicetify-config.json") -and ((Get-Command spicetify -ErrorAction SilentlyContinue).Source -like '*\spicetify\spicetify.exe')) ([regex]::Match($spCfg, 'version\s*=\s*\S+').Value)
Check 'Marketplace Spicetify active' (($spCfg -match 'custom_apps\s*=.*marketplace') -and (Test-Path "$env:APPDATA\spicetify\CustomApps\marketplace\index.js")) ([regex]::Match($spCfg, 'current_theme\s*=\s*\S+').Value)
$cv = Ver 'claude --version'
$ccNat = $(if (Test-Path "$env:LOCALAPPDATA\Win10Lite\claude-setup.exe") { 'installation native en attente d Internet' } else { 'installation native faite' })
Check 'Claude Code (commande claude dans le PATH)' ($cv -match '\d+\.\d+\.\d+.*Claude Code') "$cv ; $((Get-Command claude -ErrorAction SilentlyContinue).Source) ; $ccNat"
$ccCodes = @(Get-Content "$env:LOCALAPPDATA\Win10Lite\UserApps.log" -ErrorAction SilentlyContinue | Where-Object { $_ -match 'claude install.*-> code' })
Check 'Code de retour de claude install releve' ($ccCodes.Count -gt 0 -and -not ($ccCodes | Where-Object { $_ -notmatch '-> code (-?\d+|trop long)\s*$' })) (($ccCodes | ForEach-Object { ($_ -split '-> ')[-1] }) -join ', ')
if (Test-Path "$env:LOCALAPPDATA\Win10Lite\claude-install.err") { Get-Content "$env:LOCALAPPDATA\Win10Lite\claude-install.log", "$env:LOCALAPPDATA\Win10Lite\claude-install.err" -Encoding UTF8 -ErrorAction SilentlyContinue | Select-Object -Last 4 | ForEach-Object { Say "  claude install | $_" } }
Check 'Installeurs supprimes apres usage' (-not (Test-Path "$dir\Apps") -and -not (Test-Path "$env:LOCALAPPDATA\Win10Lite\Installation"))

# Windhawk
Check 'Windhawk installe' (Test-Path "$env:ProgramFiles\Windhawk\windhawk.exe")
Check 'Windhawk en cours' ([bool](Get-Process windhawk))
$whMods = @(); foreach ($e in $ex) { $whMods += $e.Modules | Where-Object { $_.ModuleName -like 'windhawk*' } }
Say ("  Modules Windhawk dans explorer : " + (($whMods.ModuleName | Sort-Object -Unique) -join ', '))
Check 'Moteur Windhawk injecte dans explorer.exe' ($whMods.Count -gt 0)
# Apparence Windows 11 : style visuel aero11, sons et icônes (mod Resource Redirect chargé dans explorer)
$vs = (Get-ItemProperty 'HKCU:\Software\Microsoft\Windows\CurrentVersion\ThemeManager' -ErrorAction SilentlyContinue).DllName
Check 'Style visuel Windows 11 actif (aero11)' ($vs -like '*aero11*') $vs
Add-Type -Namespace W10L -Name Dwm -MemberDefinition '[DllImport("dwmapi.dll", EntryPoint = "#127")] public static extern int Get(uint[] p);'
$cp = New-Object uint32[] 7; [void][W10L.Dwm]::Get($cp)
Check 'Barres de titre neutres facon Windows 11 (LiteStart)' ($cp[0] -eq [uint32]4280295456 -or $cp[0] -eq [uint32]4294177779) ('colorisation {0:X8}' -f $cp[0])
$wav = (Get-Item "$env:SystemRoot\Media\Windows Background.wav" -ErrorAction SilentlyContinue).Length
Check 'Sons de Windows 11 en place' ($wav -ne 213624 -and $wav -gt 0) "Windows Background.wav : $wav octets (Windows 10 : 213624)"
$rr = @(); foreach ($e in $ex) { $rr += $e.Modules | Where-Object { $_.ModuleName -like 'icon-resource-redirect*' } }
Check 'Icones Windows 11 (mod Resource Redirect charge dans explorer)' ($rr.Count -gt 0) ((Get-ChildItem "$env:SystemRoot\Resources\W11Icons" -Filter *.dll -ErrorAction SilentlyContinue).Name -join ', ')
if ($ExpectTestMod) {
    Check 'Mod de test Windhawk charge dans explorer' (Test-Path 'C:\Windows\Temp\w10lite-windhawk-mod-ok.txt') ((Get-Content 'C:\Windows\Temp\w10lite-windhawk-mod-ok.txt' -Raw) -replace '\s+', ' ')
}
$crash = Get-WinEvent -FilterHashtable @{LogName = 'Application'; Id = 1000; StartTime = $os.LastBootUpTime } | Where-Object { $_.Message -match 'explorer\.exe|LiteStart|TaskbarX|windhawk' }
Check 'Aucun plantage explorer/LiteStart/TaskbarX/Windhawk' (-not $crash) ($crash | Select-Object -First 1 | ForEach-Object { $_.Message.Split("`n")[0] })

# Légèreté
$c = Get-CimInstance Win32_LogicalDisk -Filter "DeviceID='C:'"
Say ("Mesures : disque C: utilise {0:N1} Go | RAM utilisee {1:N2} Go | {2} processus | {3} services actifs" -f (($c.Size - $c.FreeSpace) / 1GB), (($os.TotalVisibleMemorySize - $os.FreePhysicalMemory) / 1MB), (Get-Process).Count, (Get-Service | Where-Object Status -eq 'Running').Count)
$top = Get-Process | Sort-Object WorkingSet64 -Descending | Select-Object -First 12 | ForEach-Object { '{0} {1:N0}' -f $_.ProcessName, ($_.WorkingSet64 / 1MB) }
Say ("  Plus gros en RAM (Mo) : " + ($top -join ', '))
Say ("  Services actifs : " + ((Get-Service | Where-Object Status -eq 'Running' | Sort-Object Name).Name -join ' '))
Say ("RESULTAT {0} : {1} echec(s)" -f $Tag, $script:fails)
if ($port) { $port.Close() }
