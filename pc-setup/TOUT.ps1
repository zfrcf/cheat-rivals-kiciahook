# Lance tout dans l'ordre, en administrateur (une seule invite UAC à valider sur le PC).
# Journal général : C:\ProgramData\PCPilotTmp\tout.log (et un journal par étape).
$id = [Security.Principal.WindowsIdentity]::GetCurrent()
if (-not (New-Object Security.Principal.WindowsPrincipal $id).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) {
    Start-Process powershell.exe -Verb RunAs -ArgumentList "-NoProfile -ExecutionPolicy Bypass -File `"$PSCommandPath`""
    exit
}
$T = 'C:\ProgramData\PCPilotTmp'; New-Item -ItemType Directory $T -Force | Out-Null
$log = "$T\tout.log"
"=== Début $(Get-Date -Format 'dd/MM HH:mm:ss') ===" | Out-File $log -Encoding utf8
foreach ($s in '03-performance.ps1', '02-barre-taches.ps1', '04-windhawk.ps1', '01-dev.ps1') {
    "--- $s $(Get-Date -Format HH:mm:ss)" | Out-File $log -Append -Encoding utf8
    & powershell.exe -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot $s) *>&1 | Out-File $log -Append -Encoding utf8
}
"=== FIN TOUT $(Get-Date -Format 'dd/MM HH:mm:ss') ===" | Out-File $log -Append -Encoding utf8
