# Win10 Lite FR - première ouverture de session (compte administrateur créé à l'installation)
# Coupe le stockage réservé, active .NET 3.5, installe Windhawk (le menu Démarrer LiteStart et TaskbarX
# sont déjà installés pendant la passe specialize), désactive les tâches planifiées de télémétrie,
# installe les applis par utilisateur (Spotify + Spicetify, Claude Code), puis lance les outils d'interface.
$ErrorActionPreference = 'Continue'
$dir = 'C:\Windows\Setup\Scripts'
Start-Transcript -Path "$dir\FirstLogon.log" -Append | Out-Null

# --- Plus de stockage : stockage réservé désactivé (~7 Go ; Windows le réactive pendant l'OOBE).
#     Avant .NET 3.5 : DISM refuse ce réglage tant qu'une opération de maintenance est en cours. ---
& dism.exe /Online /Set-ReservedStorageState /State:Disabled /Quiet 2>&1 | Write-Output
Write-Output "Stockage reserve desactive -> code $LASTEXITCODE"

# --- .NET Framework 3.5 (vieux logiciels et jeux) depuis les sources officielles du support, sans Internet.
#     Ici et pas pendant l'installation : tous les profils utilisateurs existent, la finalisation réussit. ---
if (Test-Path "$dir\sxs") {
    & dism.exe /Online /Enable-Feature /FeatureName:NetFx3 /All /Source:"$dir\sxs" /LimitAccess /NoRestart /Quiet 2>&1 | Write-Output
    Write-Output "NetFx3 -> code $LASTEXITCODE (3010 = finalisé au prochain redémarrage)"
    Remove-Item -LiteralPath "$dir\sxs" -Recurse -Force -ErrorAction SilentlyContinue
}

# --- Windhawk : installeur hors ligne officiel (compilateur de mods inclus, aucune connexion requise) ---
# Aucune exclusion Defender ajoutée par défaut.
if (-not (Test-Path "$env:ProgramFiles\Windhawk\windhawk.exe")) {
    Write-Output 'Installation de Windhawk...'
    $pr = Start-Process -FilePath "$dir\Apps\windhawk_setup_offline.exe" -ArgumentList '/S' -PassThru
    if (-not $pr.WaitForExit(900000)) { Write-Output 'Windhawk : installeur trop long, on continue' }
}
Write-Output ("Windhawk present : " + (Test-Path "$env:ProgramFiles\Windhawk\windhawk.exe"))

# --- Icônes de Windows 11 : mod Windhawk « Resource Redirect » (GPL-3.0, m417z) préinstallé, compilé au build.
#     Il affiche les icônes de %SystemRoot%\Resources\W11Icons à la place de celles de Windows 10, en mémoire
#     seulement (aucun fichier système modifié) ; désactivable dans Windhawk. 64 et 32 bits. ---
$mod = 'icon-resource-redirect'
$src = Get-ChildItem "$dir\Mods\64\$($mod)_*.dll" -ErrorAction SilentlyContinue | Select-Object -First 1
if ($src -and (Test-Path "$env:ProgramFiles\Windhawk\windhawk.exe")) {
    $wd = "$env:ProgramData\Windhawk"
    foreach ($b in '64', '32') {
        New-Item -ItemType Directory "$wd\Engine\Mods\$b" -Force | Out-Null
        Copy-Item "$dir\Mods\$b\$($src.Name)" "$wd\Engine\Mods\$b\" -Force
    }
    New-Item -ItemType Directory "$wd\ModsSource" -Force | Out-Null
    Copy-Item "$dir\Mods\$mod.wh.cpp" "$wd\ModsSource\" -Force
    $k = "HKLM:\SOFTWARE\Windhawk\Engine\Mods\$mod"
    New-Item -Path "$k\Settings" -Force | Out-Null
    $ver = ($src.BaseName -split '_')[1]
    New-ItemProperty $k -Name LibraryFileName -Value $src.Name -PropertyType String -Force | Out-Null
    New-ItemProperty $k -Name Disabled -Value 0 -PropertyType DWord -Force | Out-Null
    New-ItemProperty $k -Name LoggingEnabled -Value 0 -PropertyType DWord -Force | Out-Null
    New-ItemProperty $k -Name Include -Value '*' -PropertyType String -Force | Out-Null
    New-ItemProperty $k -Name Architecture -Value 'x86|x86-64' -PropertyType String -Force | Out-Null
    New-ItemProperty $k -Name Version -Value $ver -PropertyType String -Force | Out-Null
    New-ItemProperty "$k\Settings" -Name 'themePaths[0]' -Value "$env:SystemRoot\Resources\W11Icons" -PropertyType String -Force | Out-Null
    New-ItemProperty $k -Name SettingsChangeTime -Value ([int][DateTimeOffset]::UtcNow.ToUnixTimeSeconds()) -PropertyType DWord -Force | Out-Null
    Write-Output "Mod $mod $ver installe (icones Windows 11)"
}
Remove-Item -LiteralPath "$dir\Mods" -Recurse -Force -ErrorAction SilentlyContinue

# --- Tâches planifiées de télémétrie ---
$tasks = @(
    '\Microsoft\Windows\Application Experience\Microsoft Compatibility Appraiser',
    '\Microsoft\Windows\Application Experience\ProgramDataUpdater',
    '\Microsoft\Windows\Autochk\Proxy',
    '\Microsoft\Windows\Customer Experience Improvement Program\Consolidator',
    '\Microsoft\Windows\Customer Experience Improvement Program\UsbCeip',
    '\Microsoft\Windows\DiskDiagnostic\Microsoft-Windows-DiskDiagnosticDataCollector',
    '\Microsoft\Windows\Feedback\Siuf\DmClient',
    '\Microsoft\Windows\Feedback\Siuf\DmClientOnScenarioDownload',
    '\Microsoft\Windows\Windows Error Reporting\QueueReporting',
    '\Microsoft\Windows\Maps\MapsUpdateTask',
    '\Microsoft\Windows\Maps\MapsToastTask')
foreach ($t in $tasks) {
    $path = ($t.Substring(0, $t.LastIndexOf('\') + 1)); $name = $t.Substring($t.LastIndexOf('\') + 1)
    Disable-ScheduledTask -TaskPath $path -TaskName $name -ErrorAction SilentlyContinue | Out-Null
}

# --- Applis par utilisateur : Spotify + Spicetify (+ Marketplace) et Claude Code. Installées SANS droits
#     administrateur (Spotify et Spicetify le refusent) par une tâche planifiée au nom de ce compte, qui se
#     relance à chaque ouverture de session tant qu'elle n'a pas réussi, puis expire et s'efface (7 jours). ---
$ua = "$dir\Apps\User"
if (Test-Path -Path "$ua\*") {
    $dst = "$env:LOCALAPPDATA\Win10Lite\Installation"   # copie (pas déplacement) : droits hérités du profil
    New-Item -ItemType Directory -Path $dst -Force | Out-Null
    Copy-Item -Path "$ua\*" -Destination $dst -Force
    $fin = "$env:LOCALAPPDATA\Win10Lite\UserApps.fin"
    Remove-Item -LiteralPath $fin -Force -ErrorAction SilentlyContinue
    $act = New-ScheduledTaskAction -Execute 'powershell.exe' -Argument "-NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File `"$dir\UserApps.ps1`""
    $trg = New-ScheduledTaskTrigger -AtLogOn -User $env:USERNAME
    $trg.EndBoundary = (Get-Date).AddDays(7).ToString('s')
    $pri = New-ScheduledTaskPrincipal -UserId $env:USERNAME -LogonType Interactive -RunLevel Limited
    $set = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -MultipleInstances IgnoreNew `
        -ExecutionTimeLimit (New-TimeSpan -Hours 2) -DeleteExpiredTaskAfter (New-TimeSpan -Seconds 0)
    Register-ScheduledTask -TaskName 'Applis utilisateur' -TaskPath '\Win10Lite\' -Action $act -Trigger $trg -Principal $pri -Settings $set `
        -Description 'Win10 Lite : Spotify, Spicetify et Claude Code pour ce compte (sans droits administrateur)' -Force | Out-Null
    Start-ScheduledTask -TaskPath '\Win10Lite\' -TaskName 'Applis utilisateur'
    $end = (Get-Date).AddMinutes(30)   # quelques minutes sur un vrai PC
    while ((Get-Date) -lt $end -and -not (Test-Path -LiteralPath $fin)) { Start-Sleep 5 }
    Write-Output ("Applis utilisateur : " + $(if (Test-Path -LiteralPath $fin) { 'terminees' } else { 'toujours en cours, on continue' }))
    Get-Content -LiteralPath "$env:LOCALAPPDATA\Win10Lite\UserApps.log" -Tail 40 -ErrorAction SilentlyContinue | Write-Output
}

# --- Lancer l'interface dès que le bureau est prêt (sans attendre la prochaine session) ---
Start-Process -FilePath powershell.exe -WindowStyle Hidden -ArgumentList @(
    '-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', "$dir\StartShellTools.ps1")

# --- Bureau épuré : pas de raccourci Edge (déjà évité par ses préférences initiales ; filet de sécurité) ---
foreach ($d in [Environment]::GetFolderPath('Desktop'), [Environment]::GetFolderPath('CommonDesktopDirectory')) {
    Remove-Item -LiteralPath (Join-Path $d 'Microsoft Edge.lnk') -Force -ErrorAction SilentlyContinue
}

Remove-Item -LiteralPath "$dir\Apps" -Recurse -Force -ErrorAction SilentlyContinue   # installeurs : place libérée
Write-Output 'FirstLogon termine.'
Set-Content -LiteralPath "$dir\FirstLogon.ok" -Value (Get-Date -Format s)   # témoin de fin (sinon seconde tentative)
Stop-Transcript | Out-Null
