# Win10 Lite FR - première ouverture de session (compte administrateur créé à l'installation)
# Installe Windhawk, Open-Shell (menu Démarrer) et TaskbarX (icônes centrées), désactive
# les tâches planifiées de télémétrie, puis lance l'interface style Windows 11.
$ErrorActionPreference = 'Continue'
$dir = 'C:\Windows\Setup\Scripts'
Start-Transcript -Path "$dir\FirstLogon.log" -Append | Out-Null

# --- Windhawk : installeur hors ligne officiel (compilateur de mods inclus, aucune connexion requise) ---
# Aucune exclusion Defender ajoutée par défaut.
if (-not (Test-Path "$env:ProgramFiles\Windhawk\windhawk.exe")) {
    Write-Output 'Installation de Windhawk...'
    $pr = Start-Process -FilePath "$dir\Apps\windhawk_setup_offline.exe" -ArgumentList '/S' -PassThru
    if (-not $pr.WaitForExit(900000)) { Write-Output 'Windhawk : installeur trop long, on continue' }
}
Write-Output ("Windhawk present : " + (Test-Path "$env:ProgramFiles\Windhawk\windhawk.exe"))

# --- Open-Shell (uniquement le menu Démarrer) ---
if (-not (Test-Path "$env:ProgramFiles\Open-Shell\StartMenu.exe")) {
    Write-Output 'Installation de Open-Shell...'
    $pr = Start-Process -FilePath "$dir\Apps\OpenShellSetup.exe" -ArgumentList '/qn', 'ADDLOCAL=StartMenu' -PassThru
    if (-not $pr.WaitForExit(900000)) { Write-Output 'Open-Shell : installeur trop long, on continue' }
}
Write-Output ("Open-Shell present : " + (Test-Path "$env:ProgramFiles\Open-Shell\StartMenu.exe"))

# --- TaskbarX (portable) : icônes de la barre des tâches centrées ---
$tbx = "$env:ProgramFiles\TaskbarX"
if (-not (Test-Path "$tbx\TaskbarX.exe")) {
    Expand-Archive -LiteralPath "$dir\Apps\TaskbarX_x64.zip" -DestinationPath $tbx -Force
}
$tbxArgs = Get-Content -LiteralPath "$dir\taskbarx-args.txt" -Raw
Set-ItemProperty -Path 'HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Run' -Name 'TaskbarX' `
    -Value ("`"$tbx\TaskbarX.exe`" " + $tbxArgs.Trim())
$sm = "$env:ProgramData\Microsoft\Windows\Start Menu\Programs\TaskbarX"
New-Item -ItemType Directory -Path $sm -Force | Out-Null
$ws = New-Object -ComObject WScript.Shell
$lnk = $ws.CreateShortcut("$sm\Réglages TaskbarX.lnk")
$lnk.TargetPath = "$tbx\TaskbarX Configurator.exe"; $lnk.WorkingDirectory = $tbx; $lnk.Save()
Write-Output ("TaskbarX present : " + (Test-Path "$tbx\TaskbarX.exe"))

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

Write-Output 'FirstLogon termine.'
Stop-Transcript | Out-Null
