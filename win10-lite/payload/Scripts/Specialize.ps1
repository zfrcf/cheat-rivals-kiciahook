# Win10 Lite FR - passe "specialize" (compte SYSTEM, avant la création du premier utilisateur)
# Retire les applis inutiles, Cortana, composants obsolètes, applique les réglages registre, installe les
# runtimes (toutes les applis fonctionnent), l'interface style Windows 11, puis libère disque et mémoire.
$ErrorActionPreference = 'Continue'
$dir = 'C:\Windows\Setup\Scripts'
Start-Transcript -Path "$dir\Specialize.log" -Append | Out-Null

function Invoke-Reg($argLine) {   # reg.exe écrit « L'opération a réussi » sur stderr : via cmd.exe, pas de fausse erreur rouge
    $o = (cmd.exe /d /c "reg.exe $argLine 2>&1") -join ' '
    Write-Output "reg $(($argLine -split ' ')[0]) -> code $LASTEXITCODE : $o"
}
function Read-List($file) {
    Get-Content -LiteralPath "$dir\$file" -Encoding UTF8 |
        ForEach-Object { $_.Trim() } | Where-Object { $_ -and -not $_.StartsWith('#') }
}

# Lance un installeur et attend au plus $min minutes (un installeur bloqué ne bloque pas Windows)
function Invoke-Setup($file, $argList, $min = 15) {
    if (-not (Test-Path -LiteralPath $file)) { Write-Output "absent : $file"; return }
    $pr = Start-Process -FilePath $file -ArgumentList $argList -PassThru -WindowStyle Hidden
    if ($pr.WaitForExit($min * 60000)) { Write-Output ("{0} -> code {1}" -f (Split-Path $file -Leaf), $pr.ExitCode) }
    else { Write-Output "$file : trop long, on continue" }
}

# 1) Applications Store pré-provisionnées (dont Cortana)
$appx = Read-List 'appx-remove.txt'
Get-AppxProvisionedPackage -Online | Where-Object { $appx -contains $_.DisplayName } | ForEach-Object {
    Write-Output "Retrait appx : $($_.DisplayName)"
    try { Remove-AppxProvisionedPackage -Online -PackageName $_.PackageName -ErrorAction Stop | Out-Null }
    catch { Write-Output "  echec : $($_.Exception.Message)" }
}

# 2) Capacités Windows obsolètes (Internet Explorer, Assistance rapide, Enregistreur d'actions...)
$caps = Read-List 'capabilities-remove.txt'
Get-WindowsCapability -Online | Where-Object {
    $n = $_.Name; $_.State -eq 'Installed' -and ($caps | Where-Object { $n -like "$_*" })
} | ForEach-Object {
    Write-Output "Retrait capacité : $($_.Name)"
    try { Remove-WindowsCapability -Online -Name $_.Name -ErrorAction Stop | Out-Null }
    catch { Write-Output "  echec : $($_.Exception.Message)" }
}

# 3) Fonctionnalité obsolète et risquée : PowerShell 2.0
foreach ($f in 'MicrosoftWindowsPowerShellV2Root', 'MicrosoftWindowsPowerShellV2') {
    Disable-WindowsOptionalFeature -Online -FeatureName $f -NoRestart -ErrorAction SilentlyContinue | Out-Null
}

# 4) Registre machine
Invoke-Reg "import `"$dir\machine.reg`""

# 4b) Thème appliqué à chaque nouveau compte : sombre (Windows applique sinon « light.theme »
#     à la première ouverture de session, ce qui écrase le mode sombre du profil par défaut)
$theme = "$env:SystemRoot\Resources\Themes\win10lite.theme"
if (Test-Path $theme) {
    $k = 'HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Themes'
    Set-ItemProperty -Path $k -Name 'InstallTheme' -Value $theme
    Set-ItemProperty -Path $k -Name 'InstallThemeLight' -Value $theme
    Write-Output "Theme par defaut : $theme"
}

# 5) Registre du profil par défaut (hérité par chaque nouveau compte)
Invoke-Reg 'load HKU\W10L_DEFAULT C:\Users\Default\NTUSER.DAT'
Invoke-Reg "import `"$dir\defaultuser.reg`""
[gc]::Collect(); Start-Sleep -Seconds 1
Invoke-Reg 'unload HKU\W10L_DEFAULT'

# 6) OneDrive : supprimer l'installeur (le réglage ci-dessus empêche son lancement)
foreach ($p in "$env:SystemRoot\SysWOW64\OneDriveSetup.exe", "$env:SystemRoot\System32\OneDriveSetup.exe") {
    if (Test-Path $p) {
        & takeown.exe /f $p | Out-Null
        & icacls.exe $p /grant '*S-1-5-32-544:F' | Out-Null
        Remove-Item -LiteralPath $p -Force -ErrorAction SilentlyContinue
    }
}

# 6b) Microsoft Edge : pas de raccourci sur le bureau à la création de chaque compte (préférences
#     initiales officielles d'Edge ; la mise à jour d'Edge est déjà réglée par la stratégie EdgeUpdate)
$edge = "${env:ProgramFiles(x86)}\Microsoft\Edge\Application"
if (Test-Path -LiteralPath $edge) {
    $pref = Join-Path $edge 'initial_preferences'
    $j = $null
    if (Test-Path -LiteralPath $pref) { try { $j = Get-Content -LiteralPath $pref -Raw | ConvertFrom-Json } catch { $j = $null } }
    if (-not $j) { $j = [pscustomobject]@{} }
    if (-not $j.distribution) { $j | Add-Member -NotePropertyName distribution -NotePropertyValue ([pscustomobject]@{}) -Force }
    $j.distribution | Add-Member -NotePropertyName do_not_create_desktop_shortcut -NotePropertyValue $true -Force
    $j.distribution | Add-Member -NotePropertyName do_not_create_quick_launch_shortcut -NotePropertyValue $true -Force
    [IO.File]::WriteAllText($pref, ($j | ConvertTo-Json -Depth 8), (New-Object Text.UTF8Encoding $false))
    Write-Output "Edge : preferences initiales -> $pref"
}

# 7) Compatibilité des applications : Visual C++ 2005 à 2022 (x86 + x64) et DirectX 9 (d3dx9, xinput...)
#    pour les jeux et vieux logiciels. .NET Framework 3.5 est activé à la première session (FirstLogon.ps1) :
#    activé ici, sa finalisation au démarrage suivant tombe pendant la création des comptes (OOBE), échoue
#    (0x800f0922) et Windows annule alors TOUTES les modifications en attente (dont le retrait d'IE).
$rt = "$dir\Apps\Runtimes"
foreach ($v in '2005', '2008') { foreach ($a in 'x86', 'x64') { Invoke-Setup "$rt\vc${v}_$a.exe" '/q' } }
foreach ($a in 'x86', 'x64') { Invoke-Setup "$rt\vc2010_$a.exe" '/q /norestart' }
foreach ($v in '2012', '2013', '2022') { foreach ($a in 'x86', 'x64') { Invoke-Setup "$rt\vc${v}_$a.exe" '/install /quiet /norestart' } }
$dx = "$env:SystemRoot\Temp\dxredist"
Invoke-Setup "$rt\directx_jun2010.exe" "/Q /T:`"$dx`" /C"
Invoke-Setup "$dx\DXSETUP.exe" '/silent'
Remove-Item -LiteralPath $dx, $rt -Recurse -Force

# 7b) Pilotes à jour du PC cible (NVIDIA RTX 2060, Intel Wi-Fi 6E AX210 + Bluetooth, PhysX) :
#     pack Drivers\drivers.wim du support d'installation (clé USB / DVD encore branché à ce stade)
$media = Get-PSDrive -PSProvider FileSystem -ErrorAction SilentlyContinue |
    Where-Object { Test-Path -LiteralPath "$($_.Root)Drivers\win10lite-drivers.txt" } | Select-Object -First 1
if ($media) {
    $drv = "$env:SystemRoot\Temp\W10L-Drivers"
    New-Item -ItemType Directory -Path $drv -Force | Out-Null
    & dism.exe /Apply-Image /ImageFile:"$($media.Root)Drivers\drivers.wim" /Index:1 /ApplyDir:"$drv" /Quiet 2>&1 | Write-Output
    Write-Output "Extraction pilotes ($($media.Root)) -> code $LASTEXITCODE"
    & pnputil.exe /add-driver "$drv\*.inf" /subdirs /install 2>&1 | Select-Object -Last 12 | Write-Output
    Write-Output "pnputil -> code $LASTEXITCODE (3010 = redémarrage, fait de toute façon par l'installation)"
    Invoke-Setup "$drv\Apps\PhysX_SystemSoftware.exe" '/s' 10
    Remove-Item -LiteralPath $drv -Recurse -Force
} else { Write-Output 'Pack de pilotes introuvable (support retiré ?) : Windows Update installera les pilotes.' }

# 7c) Outils de développement et applis : dossier Apps du support (hors install.esd, qui frôle la limite
#     FAT32 de 4 Gio). Pour tous les comptes : Python, JDK 21 et JDK 25 (Java par défaut), Gradle, Steam.
#     Spotify (+ Spicetify) et Claude Code s'installent par utilisateur et SANS droits administrateur :
#     copiés ici, installés à la première session (FirstLogon.ps1 -> UserApps.ps1).
function Add-MachinePath($entry) {   # garde les %VARIABLES% du PATH système (REG_EXPAND_SZ)
    $k = [Microsoft.Win32.Registry]::LocalMachine.OpenSubKey('SYSTEM\CurrentControlSet\Control\Session Manager\Environment', $true)
    $cur = [string]$k.GetValue('Path', '', 'DoNotExpandEnvironmentNames')
    if (($cur -split ';') -notcontains $entry) { $k.SetValue('Path', ($cur.TrimEnd(';') + ';' + $entry), 'ExpandString') }
    $k.Close()
}
$am = Get-PSDrive -PSProvider FileSystem -ErrorAction SilentlyContinue |
    Where-Object { Test-Path -LiteralPath "$($_.Root)Apps\win10lite-apps.txt" } | Select-Object -First 1
if ($am) {
    $A = "$($am.Root)Apps"
    function Find-App($pattern) {
        Get-ChildItem -LiteralPath $A -Filter $pattern -ErrorAction SilentlyContinue | Sort-Object Name |
            Select-Object -Last 1 -ExpandProperty FullName
    }
    $py = Find-App 'python-*-amd64.exe'
    if ($py) { Invoke-Setup $py '/quiet InstallAllUsers=1 PrependPath=1 Include_launcher=1 InstallLauncherAllUsers=1 Include_test=0 AssociateFiles=1 Shortcuts=1' 25 }
    $msi = "$env:SystemRoot\System32\msiexec.exe"
    $j21 = Find-App 'microsoft-jdk-21*-windows-x64.msi'
    $j25 = Find-App 'microsoft-jdk-25*-windows-x64.msi'
    # JDK 21 sans PATH ni JAVA_HOME, puis JDK 25 avec : « java » et JAVA_HOME = Java 25
    if ($j21) { Invoke-Setup $msi "/i `"$j21`" ADDLOCAL=FeatureMain /quiet /norestart /le `"$dir\jdk21-msi.log`"" 25 }
    if ($j25) { Invoke-Setup $msi "/i `"$j25`" ADDLOCAL=FeatureMain,FeatureEnvironment,FeatureJarFileRunWith,FeatureJavaHome /quiet /norestart /le `"$dir\jdk25-msi.log`"" 25 }
    foreach ($m in '21', '25') {   # JAVA21_HOME / JAVA25_HOME : passer de l'un à l'autre facilement
        $jd = Get-ChildItem "$env:ProgramFiles\Microsoft" -Directory -Filter "jdk-$m.*" -ErrorAction SilentlyContinue |
            Sort-Object Name | Select-Object -Last 1
        if ($jd) { [Environment]::SetEnvironmentVariable("JAVA${m}_HOME", $jd.FullName, 'Machine') }
        Write-Output ("JDK $m : " + $(if ($jd) { $jd.FullName } else { 'absent' }))
    }
    $gz = Find-App 'gradle-*-bin.zip'
    if ($gz) {
        $gd = "$env:ProgramFiles\Gradle"
        New-Item -ItemType Directory -Path $gd -Force | Out-Null
        & "$env:SystemRoot\System32\tar.exe" -xf $gz -C $gd 2>&1 | Write-Output
        $gh = Get-ChildItem $gd -Directory -Filter 'gradle-*' | Sort-Object Name | Select-Object -Last 1
        if ($gh) {
            [Environment]::SetEnvironmentVariable('GRADLE_HOME', $gh.FullName, 'Machine')
            Add-MachinePath '%GRADLE_HOME%\bin'
        }
        Write-Output ("Gradle : " + $(if ($gh) { $gh.FullName } else { 'echec extraction' }))
    }
    $st = Find-App 'SteamSetup.exe'
    if ($st) {
        Invoke-Setup $st '/S' 15
        Get-Process steam -ErrorAction SilentlyContinue | Stop-Process -Force   # jamais lancé en SYSTEM
        Remove-Item -LiteralPath "$env:PUBLIC\Desktop\Steam.lnk" -Force -ErrorAction SilentlyContinue   # bureau épuré
        Write-Output ("Steam present : " + (Test-Path "${env:ProgramFiles(x86)}\Steam\steam.exe"))
    }
    $ua = "$dir\Apps\User"
    New-Item -ItemType Directory -Path $ua -Force | Out-Null
    foreach ($p in 'SpotifyFullSetup*.exe', 'spicetify-*.zip', 'claude-*-win32-x64.exe') {
        Get-ChildItem -LiteralPath $A -Filter $p -ErrorAction SilentlyContinue | Copy-Item -Destination $ua -Force
    }
    Write-Output ("Applis par utilisateur preparees : " + ((Get-ChildItem $ua).Name -join ', '))
} else { Write-Output 'Dossier Apps introuvable sur le support : outils de developpement non installes.' }

# 8) Interface style Windows 11 (installée avant la première session : prête dès le premier bureau)
#    LiteStart : menu Démarrer façon Windows 11 ; TaskbarX : icônes centrées + bouton Démarrer d'origine masqué
$ls = "$env:ProgramFiles\LiteStart"
New-Item -ItemType Directory -Path $ls -Force | Out-Null
Copy-Item -LiteralPath "$dir\Apps\LiteStart.exe" -Destination "$ls\LiteStart.exe" -Force
# Tâche « à l'ouverture de session » avec les droits les plus élevés : la touche Windows est captée même
# quand une fenêtre administrateur a le focus (les applis, elles, sont lancées sans droits admin)
$act = New-ScheduledTaskAction -Execute "$ls\LiteStart.exe" -Argument '-autorun'
$trg = New-ScheduledTaskTrigger -AtLogOn
$pri = New-ScheduledTaskPrincipal -GroupId 'S-1-5-32-545' -RunLevel Highest   # tous les utilisateurs
$set = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -ExecutionTimeLimit ([TimeSpan]::Zero) -MultipleInstances IgnoreNew -Priority 4
Register-ScheduledTask -TaskName 'LiteStart' -TaskPath '\Win10Lite\' -Action $act -Trigger $trg -Principal $pri -Settings $set -Description 'Menu Démarrer Win10 Lite' -Force | Out-Null
Write-Output ("LiteStart present : " + (Test-Path "$ls\LiteStart.exe") + " ; tache : " + [bool](Get-ScheduledTask -TaskPath '\Win10Lite\' -TaskName 'LiteStart' -ErrorAction SilentlyContinue))
$tbx = "$env:ProgramFiles\TaskbarX"
Expand-Archive -LiteralPath "$dir\Apps\TaskbarX_x64.zip" -DestinationPath $tbx -Force
$tbxArgs = (Get-Content -LiteralPath "$dir\taskbarx-args.txt" -Raw).Trim()
$run = 'HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Run'
Set-ItemProperty -Path $run -Name 'TaskbarX' -Value ("`"$tbx\TaskbarX.exe`" " + $tbxArgs)
# Tâche « à la demande » : si l'Explorateur redémarre, LiteStart relance TaskbarX par elle (sans droits admin)
$act = New-ScheduledTaskAction -Execute "$tbx\TaskbarX.exe" -Argument $tbxArgs -WorkingDirectory $tbx
$pri = New-ScheduledTaskPrincipal -GroupId 'S-1-5-32-545' -RunLevel Limited
Register-ScheduledTask -TaskName 'TaskbarX' -TaskPath '\Win10Lite\' -Action $act -Principal $pri -Settings $set -Description 'TaskbarX (relance après redémarrage de l Explorateur)' -Force | Out-Null
Write-Output ("TaskbarX present : " + (Test-Path "$tbx\TaskbarX.exe") + " ; tache : " + [bool](Get-ScheduledTask -TaskPath '\Win10Lite\' -TaskName 'TaskbarX' -ErrorAction SilentlyContinue))
$progs = "$env:ProgramData\Microsoft\Windows\Start Menu\Programs"
$ws = New-Object -ComObject WScript.Shell
$lnk = $ws.CreateShortcut("$progs\Démarrer.lnk")   # épinglé au centre de la barre (LayoutModification.xml)
$lnk.TargetPath = "$ls\LiteStart.exe"; $lnk.Arguments = '-toggle'
$lnk.IconLocation = "$ls\LiteStart.exe,0"; $lnk.Description = 'Menu Démarrer'; $lnk.Save()
New-Item -ItemType Directory -Path "$progs\TaskbarX" -Force | Out-Null
$lnk = $ws.CreateShortcut("$progs\TaskbarX\Réglages TaskbarX.lnk")
$lnk.TargetPath = "$tbx\TaskbarX Configurator.exe"; $lnk.WorkingDirectory = $tbx; $lnk.Save()
Remove-Item -LiteralPath "$dir\Apps\LiteStart.exe", "$dir\Apps\TaskbarX_x64.zip" -Force

# 9) Plus de stockage : pas de fichier d'hibernation, système compressé (Compact OS, 2 à 4 Go gagnés ;
#    sur disque dur, moins de lectures = démarrage aussi rapide). Le stockage réservé est coupé par
#    machine.reg (ShippedWithReserves=0) puis par DISM à la première session (Windows le réactive pendant l'OOBE).
& powercfg.exe /hibernate off 2>&1 | Write-Output
& compact.exe /CompactOS:always 2>&1 | Select-Object -Last 3 | Write-Output

Write-Output 'Specialize termine.'
# Témoin de fin : sans lui, le fichier de réponses relance ce script une fois (plantage de PowerShell au démarrage)
Set-Content -LiteralPath "$dir\Specialize.ok" -Value (Get-Date -Format s)
Stop-Transcript | Out-Null
