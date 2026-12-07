# Win10 Lite FR - passe "specialize" (compte SYSTEM, avant la création du premier utilisateur)
# Retire les applis inutiles, Cortana, composants obsolètes, applique les réglages registre, installe les
# runtimes (toutes les applis fonctionnent), l'interface style Windows 11, puis libère disque et mémoire.
$ErrorActionPreference = 'Continue'
$dir = 'C:\Windows\Setup\Scripts'
Start-Transcript -Path "$dir\Specialize.log" -Append | Out-Null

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
& reg.exe import "$dir\machine.reg" 2>&1 | Write-Output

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
& reg.exe load 'HKU\W10L_DEFAULT' 'C:\Users\Default\NTUSER.DAT' 2>&1 | Write-Output
& reg.exe import "$dir\defaultuser.reg" 2>&1 | Write-Output
[gc]::Collect(); Start-Sleep -Seconds 1
& reg.exe unload 'HKU\W10L_DEFAULT' 2>&1 | Write-Output

# 6) OneDrive : supprimer l'installeur (le réglage ci-dessus empêche son lancement)
foreach ($p in "$env:SystemRoot\SysWOW64\OneDriveSetup.exe", "$env:SystemRoot\System32\OneDriveSetup.exe") {
    if (Test-Path $p) {
        & takeown.exe /f $p | Out-Null
        & icacls.exe $p /grant '*S-1-5-32-544:F' | Out-Null
        Remove-Item -LiteralPath $p -Force -ErrorAction SilentlyContinue
    }
}

# 7) Compatibilité des applications : .NET Framework 3.5 (sources officielles du support),
#    Visual C++ 2005 à 2022 (x86 + x64) et DirectX 9 (d3dx9, xinput...) pour les jeux et vieux logiciels
if (Test-Path "$dir\sxs") {
    & dism.exe /Online /Enable-Feature /FeatureName:NetFx3 /All /Source:"$dir\sxs" /LimitAccess /NoRestart /Quiet 2>&1 | Write-Output
    Write-Output "NetFx3 -> code $LASTEXITCODE"
    Remove-Item -LiteralPath "$dir\sxs" -Recurse -Force
}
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

# 8) Interface style Windows 11 (installée avant la première session : prête dès le premier bureau)
#    Open-Shell : menu Démarrer ; TaskbarX : icônes centrées + bouton Démarrer d'origine masqué
Invoke-Setup "$dir\Apps\OpenShellSetup.exe" '/qn ADDLOCAL=StartMenu'
Write-Output ("Open-Shell present : " + (Test-Path "$env:ProgramFiles\Open-Shell\StartMenu.exe"))
Copy-Item -LiteralPath "$dir\Apps\Win10 Lite 11.skin7" -Destination "$env:ProgramFiles\Open-Shell\Skins\" -Force   # skin sombre arrondi
$tbx = "$env:ProgramFiles\TaskbarX"
Expand-Archive -LiteralPath "$dir\Apps\TaskbarX_x64.zip" -DestinationPath $tbx -Force
$tbxArgs = (Get-Content -LiteralPath "$dir\taskbarx-args.txt" -Raw).Trim()
$run = 'HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Run'
Set-ItemProperty -Path $run -Name 'TaskbarX' -Value ("`"$tbx\TaskbarX.exe`" " + $tbxArgs)
Set-ItemProperty -Path $run -Name 'Win10Lite-Interface' -Value ("powershell.exe -NoProfile -WindowStyle Hidden " +
    "-ExecutionPolicy Bypass -File `"$dir\Win11Look.ps1`"")
Write-Output ("TaskbarX present : " + (Test-Path "$tbx\TaskbarX.exe"))
$w10l = "$env:ProgramData\Win10Lite"
New-Item -ItemType Directory -Path $w10l -Force | Out-Null
Copy-Item -LiteralPath "$dir\demarrer.ico" -Destination "$w10l\demarrer.ico" -Force
$progs = "$env:ProgramData\Microsoft\Windows\Start Menu\Programs"
$ws = New-Object -ComObject WScript.Shell
$lnk = $ws.CreateShortcut("$progs\Démarrer.lnk")   # épinglé au centre de la barre (LayoutModification.xml)
$lnk.TargetPath = "$env:ProgramFiles\Open-Shell\StartMenu.exe"; $lnk.Arguments = '-toggle'
$lnk.IconLocation = "$w10l\demarrer.ico,0"; $lnk.Description = 'Menu Démarrer'; $lnk.Save()
New-Item -ItemType Directory -Path "$progs\TaskbarX" -Force | Out-Null
$lnk = $ws.CreateShortcut("$progs\TaskbarX\Réglages TaskbarX.lnk")
$lnk.TargetPath = "$tbx\TaskbarX Configurator.exe"; $lnk.WorkingDirectory = $tbx; $lnk.Save()
Remove-Item -LiteralPath "$dir\Apps\OpenShellSetup.exe", "$dir\Apps\TaskbarX_x64.zip" -Force

# 9) Plus de stockage : pas de fichier d'hibernation, pas de stockage réservé (~7 Go),
#    système compressé (Compact OS, 2 à 4 Go gagnés ; sur disque dur, moins de lectures = démarrage aussi rapide)
& powercfg.exe /hibernate off 2>&1 | Write-Output
& dism.exe /Online /Set-ReservedStorageState /State:Disabled /Quiet 2>&1 | Write-Output
Write-Output "Stockage reserve desactive -> code $LASTEXITCODE"
& compact.exe /CompactOS:always 2>&1 | Select-Object -Last 3 | Write-Output

Write-Output 'Specialize termine.'
Stop-Transcript | Out-Null
