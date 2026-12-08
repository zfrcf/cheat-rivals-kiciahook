# Win10 Lite FR - première ouverture de session (compte administrateur créé à l'installation)
# Coupe le stockage réservé, active .NET 3.5, installe Windhawk (le menu Démarrer LiteStart et TaskbarX
# sont déjà installés pendant la passe specialize),
# désactive les tâches planifiées de télémétrie, puis lance les outils d'interface.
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

# --- Lancer l'interface dès que le bureau est prêt (sans attendre la prochaine session) ---
Start-Process -FilePath powershell.exe -WindowStyle Hidden -ArgumentList @(
    '-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', "$dir\StartShellTools.ps1")

Remove-Item -LiteralPath "$dir\Apps" -Recurse -Force -ErrorAction SilentlyContinue   # installeurs : place libérée
Write-Output 'FirstLogon termine.'
Stop-Transcript | Out-Null
