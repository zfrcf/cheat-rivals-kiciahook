# Barre des tâches de Windows 10 réglée comme Windows 11 : épurée (sans recherche, Cortana, Vue des tâches,
# Actualités, Contacts, Meet Now, Windows Ink), grandes icônes regroupées, sans couleur d'accent.
# Le centrage des icônes est fait par le mod Windhawk (04-windhawk.ps1). Journal : C:\ProgramData\PCPilotTmp\barre.log
$ErrorActionPreference = 'Continue'
$T = 'C:\ProgramData\PCPilotTmp'; New-Item -ItemType Directory $T -Force | Out-Null
Start-Transcript -Path "$T\barre.log" -Force | Out-Null

function Set-Reg($path, $name, $value, $type = 'DWord') {
    if (-not (Test-Path $path)) { New-Item -Path $path -Force | Out-Null }
    New-ItemProperty -Path $path -Name $name -Value $value -PropertyType $type -Force | Out-Null
}
$adv = 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Explorer\Advanced'
Set-Reg 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Search' 'SearchboxTaskbarMode' 0   # recherche masquée
Set-Reg $adv 'ShowTaskViewButton' 0          # Vue des tâches
Set-Reg $adv 'ShowCortanaButton' 0           # Cortana
Set-Reg $adv 'TaskbarSmallIcons' 0           # grandes icônes (taille Windows 11)
Set-Reg $adv 'TaskbarGlomLevel' 0            # toujours regrouper, masquer les étiquettes
Set-Reg $adv 'MMTaskbarGlomLevel' 0          # idem sur les autres écrans
Set-Reg $adv 'MMTaskbarMode' 2               # boutons sur l'écran où la fenêtre est ouverte
Set-Reg $adv 'TaskbarAnimations' 1
Set-Reg $adv 'ShowSecondsInSystemClock' 0
Set-Reg 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Explorer\Advanced\People' 'PeopleBand' 0
Set-Reg 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Feeds' 'ShellFeedsTaskbarViewMode' 2   # Actualités et centres d'intérêt
Set-Reg 'HKCU:\Software\Microsoft\Windows\CurrentVersion\PenWorkspace' 'PenWorkspaceButtonDesiredVisibility' 0
Set-Reg 'HKCU:\Software\Microsoft\TabletTip\1.7' 'TipbandDesiredVisibility' 0                   # clavier tactile
# Apparence Windows 11 : barre sans couleur d'accent, transparence active
$pers = 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Themes\Personalize'
Set-Reg $pers 'ColorPrevalence' 0
Set-Reg $pers 'EnableTransparency' 1
# Stratégies machine (admin) : Actualités, Meet Now et Contacts coupés pour de bon
Set-Reg 'HKLM:\SOFTWARE\Policies\Microsoft\Windows\Windows Feeds' 'EnableFeeds' 0
Set-Reg 'HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Policies\Explorer' 'HideSCAMeetNow' 1
Set-Reg 'HKCU:\Software\Policies\Microsoft\Windows\Explorer' 'HidePeopleBar' 1

Write-Output 'Redémarrage de l''Explorateur...'
Stop-Process -Name explorer -Force -ErrorAction SilentlyContinue
Start-Sleep -Seconds 3
if (-not (Get-Process explorer -ErrorAction SilentlyContinue)) { Start-Process explorer.exe }
Write-Output 'FIN barre'
Stop-Transcript | Out-Null
