# Réglages Windows 10 pour la performance (FX-8300, RTX 2060, 16 Go, disque dur).
# Point de restauration d'abord. Choix volontairement sûrs : rien qui casse Windows Update, Defender ou le Store.
# SysMain (préchargement) et l'indexation sont GARDÉS : sur disque dur ils accélèrent. Journal : C:\ProgramData\PCPilotTmp\perf.log
$ErrorActionPreference = 'Continue'
$T = 'C:\ProgramData\PCPilotTmp'; New-Item -ItemType Directory $T -Force | Out-Null
Start-Transcript -Path "$T\perf.log" -Force | Out-Null
function Set-Reg($path, $name, $value, $type = 'DWord') {
    if (-not (Test-Path $path)) { New-Item -Path $path -Force | Out-Null }
    New-ItemProperty -Path $path -Name $name -Value $value -PropertyType $type -Force | Out-Null
}

# --- 0. Point de restauration ---
Enable-ComputerRestore -Drive 'C:\' -ErrorAction SilentlyContinue
Set-Reg 'HKLM:\SOFTWARE\Microsoft\Windows NT\CurrentVersion\SystemRestore' 'SystemRestorePointCreationFrequency' 0
Checkpoint-Computer -Description 'Avant réglages performance' -RestorePointType MODIFY_SETTINGS -ErrorAction SilentlyContinue
Write-Output 'Point de restauration créé (ou déjà présent)'

# --- 1. Alimentation : Performances optimales ---
$out = powercfg -duplicatescheme e9a42b02-d5df-448d-aa00-03f14749eb61 2>&1
$guid = ([regex]'[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}').Match("$out").Value
if ($guid) { powercfg -setactive $guid; powercfg -changename $guid 'Performances optimales' | Out-Null }
else { powercfg -setactive 8c5e7fda-e8bf-4a96-9a85-a6e23a8c635c }   # repli : Performances élevées
powercfg -change -monitor-timeout-ac 15
powercfg -change -standby-timeout-ac 0
powercfg -change -disk-timeout-ac 0
Write-Output ('Plan actif : ' + (powercfg -getactivescheme))

# --- 2. Jeu et carte graphique ---
Set-Reg 'HKLM:\SYSTEM\CurrentControlSet\Control\GraphicsDrivers' 'HwSchMode' 2          # planification GPU matérielle (RTX)
Set-Reg 'HKCU:\Software\Microsoft\GameBar' 'AutoGameModeEnabled' 1                       # Mode Jeu
Set-Reg 'HKCU:\Software\Microsoft\GameBar' 'AllowAutoGameMode' 1
Set-Reg 'HKCU:\Software\Microsoft\Windows\CurrentVersion\GameDVR' 'AppCaptureEnabled' 0  # enregistrement en fond coupé
Set-Reg 'HKCU:\System\GameConfigStore' 'GameDVR_Enabled' 0
Set-Reg 'HKLM:\SOFTWARE\Policies\Microsoft\Windows\GameDVR' 'AllowGameDVR' 0
$mm = 'HKLM:\SOFTWARE\Microsoft\Windows NT\CurrentVersion\Multimedia\SystemProfile'
Set-Reg $mm 'SystemResponsiveness' 10
Set-Reg $mm 'NetworkThrottlingIndex' 0xffffffff
Set-Reg "$mm\Tasks\Games" 'GPU Priority' 8
Set-Reg "$mm\Tasks\Games" 'Priority' 6
Set-Reg "$mm\Tasks\Games" 'Scheduling Category' 'High' 'String'
Set-Reg "$mm\Tasks\Games" 'SFIO Priority' 'High' 'String'

# --- 3. Effets visuels : rapides mais lisibles (lissage des polices, miniatures, glisser le contenu gardés) ---
Set-Reg 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Explorer\VisualEffects' 'VisualFXSetting' 3
Set-Reg 'HKCU:\Control Panel\Desktop' 'UserPreferencesMask' ([byte[]](0x90, 0x12, 0x03, 0x80, 0x12, 0x00, 0x00, 0x00)) 'Binary'
Set-Reg 'HKCU:\Control Panel\Desktop' 'FontSmoothing' '2' 'String'
Set-Reg 'HKCU:\Control Panel\Desktop' 'DragFullWindows' '1' 'String'
Set-Reg 'HKCU:\Control Panel\Desktop' 'MenuShowDelay' '100' 'String'
Set-Reg 'HKCU:\Control Panel\Desktop\WindowMetrics' 'MinAnimate' '0' 'String'
Set-Reg 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Explorer\Advanced' 'ListviewShadow' 1
Set-Reg 'HKCU:\Software\Microsoft\Windows\DWM' 'EnableAeroPeek' 0

# --- 4. Souris : sans accélération (précision en jeu) ---
Set-Reg 'HKCU:\Control Panel\Mouse' 'MouseSpeed' '0' 'String'
Set-Reg 'HKCU:\Control Panel\Mouse' 'MouseThreshold1' '0' 'String'
Set-Reg 'HKCU:\Control Panel\Mouse' 'MouseThreshold2' '0' 'String'

# --- 5. Démarrage et arrière-plan ---
Set-Reg 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Explorer\Serialize' 'StartupDelayInMSec' 0
Set-Reg 'HKCU:\Software\Microsoft\Windows\CurrentVersion\BackgroundAccessApplications' 'GlobalUserDisabled' 1
Set-Reg 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Search' 'BackgroundAppGlobalToggle' 0
$cdm = 'HKCU:\Software\Microsoft\Windows\CurrentVersion\ContentDeliveryManager'
foreach ($v in 'SilentInstalledAppsEnabled', 'SystemPaneSuggestionsEnabled', 'SoftLandingEnabled', 'SubscribedContent-338388Enabled',
    'SubscribedContent-338389Enabled', 'SubscribedContent-310093Enabled', 'SubscribedContent-353698Enabled', 'PreInstalledAppsEnabled', 'OemPreInstalledAppsEnabled') {
    Set-Reg $cdm $v 0
}
Set-Reg 'HKLM:\SOFTWARE\Policies\Microsoft\Windows\CloudContent' 'DisableWindowsConsumerFeatures' 1

# --- 6. Télémétrie au minimum ---
Set-Reg 'HKLM:\SOFTWARE\Policies\Microsoft\Windows\DataCollection' 'AllowTelemetry' 0
Set-Reg 'HKLM:\SOFTWARE\Policies\Microsoft\Windows\DataCollection' 'DoNotShowFeedbackNotifications' 1
Set-Reg 'HKCU:\Software\Microsoft\Siuf\Rules' 'NumberOfSIUFInPeriod' 0
Set-Reg 'HKLM:\SOFTWARE\Policies\Microsoft\Windows\AdvertisingInfo' 'DisabledByGroupPolicy' 1
foreach ($s in 'DiagTrack', 'dmwappushservice', 'MapsBroker', 'RetailDemo', 'WerSvc') {
    Stop-Service $s -Force -ErrorAction SilentlyContinue
    Set-Service $s -StartupType Disabled -ErrorAction SilentlyContinue
    Write-Output "Service $s désactivé"
}
foreach ($t in '\Microsoft\Windows\Application Experience\Microsoft Compatibility Appraiser',
    '\Microsoft\Windows\Application Experience\ProgramDataUpdater',
    '\Microsoft\Windows\Customer Experience Improvement Program\Consolidator',
    '\Microsoft\Windows\Customer Experience Improvement Program\UsbCeip',
    '\Microsoft\Windows\DiskDiagnostic\Microsoft-Windows-DiskDiagnosticDataCollector',
    '\Microsoft\Windows\Feedback\Siuf\DmClient',
    '\Microsoft\Windows\Windows Error Reporting\QueueReporting') {
    $p = $t.Substring(0, $t.LastIndexOf('\') + 1); $n = $t.Substring($t.LastIndexOf('\') + 1)
    Disable-ScheduledTask -TaskPath $p -TaskName $n -ErrorAction SilentlyContinue | Out-Null
}

# --- 7. Disque dur : défragmentation hebdomadaire gardée, pas de dernier accès NTFS ---
fsutil behavior set disablelastaccess 1 | Out-Null

# --- 8. Nettoyage des fichiers temporaires ---
Remove-Item "$env:TEMP\*" -Recurse -Force -ErrorAction SilentlyContinue
Remove-Item "$env:SystemRoot\Temp\*" -Recurse -Force -ErrorAction SilentlyContinue

Write-Output 'FIN perf (certains réglages demandent un redémarrage : planification GPU, télémétrie)'
Stop-Transcript | Out-Null
