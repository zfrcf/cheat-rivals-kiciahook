# Win10 Lite FR - passe "specialize" (compte SYSTEM, avant la création du premier utilisateur)
# Retire les applis inutiles, Cortana, composants obsolètes, et applique les réglages registre.
$ErrorActionPreference = 'Continue'
$dir = 'C:\Windows\Setup\Scripts'
Start-Transcript -Path "$dir\Specialize.log" -Append | Out-Null

function Read-List($file) {
    Get-Content -LiteralPath "$dir\$file" -Encoding UTF8 |
        ForEach-Object { $_.Trim() } | Where-Object { $_ -and -not $_.StartsWith('#') }
}

# 1) Applications Store pré-provisionnées (dont Cortana)
$appx = Read-List 'appx-remove.txt'
Get-AppxProvisionedPackage -Online | Where-Object { $appx -contains $_.DisplayName } | ForEach-Object {
    Write-Output "Retrait appx : $($_.DisplayName)"
    try { Remove-AppxProvisionedPackage -Online -PackageName $_.PackageName -ErrorAction Stop | Out-Null }
    catch { Write-Output "  echec : $($_.Exception.Message)" }
}

# 2) Capacités Windows obsolètes (Internet Explorer, Assistance rapide, WordPad...)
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

Write-Output 'Specialize termine.'
Stop-Transcript | Out-Null
