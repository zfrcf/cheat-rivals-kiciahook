# Installe Windhawk 1.7.3 (installeur hors ligne officiel, compilateur inclus) puis compile et active le mod
# « Barre des tâches façon Windows 11 » (mods\taskbar-w11-centre.wh.cpp) avec le compilateur de Windhawk.
# Journal : C:\ProgramData\PCPilotTmp\windhawk.log
param([string]$Source = $PSScriptRoot)
$ErrorActionPreference = 'Continue'
$T = 'C:\ProgramData\PCPilotTmp'; New-Item -ItemType Directory $T -Force | Out-Null
Start-Transcript -Path "$T\windhawk.log" -Force | Out-Null
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$ProgressPreference = 'SilentlyContinue'
$WH = "$env:ProgramFiles\Windhawk"

# --- 1. Windhawk ---
if (-not (Test-Path "$WH\windhawk.exe")) {
    $f = "$T\windhawk_setup_offline.exe"; $sha = '4D93016570F982326EEBDFC9068E924FF21F6448534EA32672BB4C1D52A8193B'
    if (-not (Test-Path $f) -or (Get-FileHash $f).Hash -ne $sha) {
        Write-Output 'Téléchargement de Windhawk 1.7.3...'
        Invoke-WebRequest 'https://github.com/ramensoftware/windhawk/releases/download/v1.7.3/windhawk_setup_offline.exe' -OutFile $f -UseBasicParsing
    }
    if ((Get-FileHash $f).Hash -ne $sha) { Write-Output 'ERREUR empreinte Windhawk'; Stop-Transcript; exit 1 }
    Write-Output 'Installation de Windhawk...'
    $p = Start-Process $f -ArgumentList '/S' -PassThru; $null = $p.Handle
    if (-not $p.WaitForExit(900000)) { Write-Output 'Installeur trop long' }
}
if (-not (Test-Path "$WH\windhawk.exe")) { Write-Output 'ERREUR : Windhawk absent'; Stop-Transcript; exit 1 }
Write-Output 'Windhawk présent'

# --- 2. Compilation du mod avec le compilateur de Windhawk ---
$id = 'taskbar-w11-centre'
$cpp = Join-Path $Source "mods\$id.wh.cpp"
if (-not (Test-Path $cpp)) { Write-Output "ERREUR : $cpp introuvable"; Stop-Transcript; exit 1 }
$ver = ((Select-String -Path $cpp -Pattern '^// @version\s+(\S+)').Matches[0].Groups[1].Value)
$cxx = Get-ChildItem "$WH\Compiler" -Recurse -Filter 'x86_64-w64-mingw32-clang++.exe' -ErrorAction SilentlyContinue | Select-Object -First 1
if (-not $cxx) { $cxx = Get-ChildItem "$WH\Compiler" -Recurse -Filter 'clang++.exe' -ErrorAction SilentlyContinue | Select-Object -First 1 }
$inc = Get-ChildItem "$WH\Compiler" -Recurse -Filter 'windhawk_api.h' -ErrorAction SilentlyContinue | Select-Object -First 1
$lib = Get-ChildItem "$WH\Engine" -Recurse -Filter 'windhawk.lib' -ErrorAction SilentlyContinue | Where-Object { $_.Directory.Name -eq '64' } | Select-Object -First 1
Write-Output "Compilateur : $($cxx.FullName)"; Write-Output "En-têtes : $($inc.DirectoryName)"; Write-Output "Bibliothèque : $($lib.FullName)"
if (-not ($cxx -and $inc -and $lib)) { Write-Output 'ERREUR : compilateur Windhawk incomplet'; Stop-Transcript; exit 1 }

$mods = "$env:ProgramData\Windhawk\Engine\Mods\64"
New-Item -ItemType Directory $mods -Force | Out-Null
$dll = "$id`_$ver`_$(Get-Random -Minimum 100000 -Maximum 999999).dll"
$argsC = @('-std=c++23', '-O2', '-shared', '-DUNICODE', '-D_UNICODE', '-DWINVER=0x0A00', '-D_WIN32_WINNT=0x0A00',
    '-D_WIN32_IE=0x0A00', '-DNTDDI_VERSION=0x0A000008', '-D__USE_MINGW_ANSI_STDIO=0', '-DWH_MOD',
    "-DWH_MOD_ID=L\`"$id\`"", "-DWH_MOD_VERSION=L\`"$ver\`"", "`"$($lib.FullName)`"",
    '-x', 'c++', "`"$cpp`"", '-include', 'windhawk_api.h', '-I', "`"$($inc.DirectoryName)`"",
    '-target', 'x86_64-w64-mingw32', '-static-libstdc++', '-static-libgcc', '-Wl,--export-all-symbols',
    '-lole32', '-loleaut32', '-luuid', '-o', "`"$mods\$dll`"")
$p = Start-Process $cxx.FullName -ArgumentList $argsC -NoNewWindow -PassThru -Wait `
    -RedirectStandardError "$T\wh-compile.err" -RedirectStandardOutput "$T\wh-compile.out"
Get-Content "$T\wh-compile.err" -ErrorAction SilentlyContinue | Select-Object -First 40
if (-not (Test-Path "$mods\$dll")) { Write-Output 'ERREUR : compilation du mod échouée'; Stop-Transcript; exit 1 }
Get-ChildItem $mods -Filter "$id`_*.dll" | Where-Object Name -ne $dll | Remove-Item -Force -ErrorAction SilentlyContinue
Write-Output "Mod compilé : $dll"

# --- 3. Enregistrement dans Windhawk (même méthode que le kit Win10 Lite, vérifiée en VM) ---
New-Item -ItemType Directory "$env:ProgramData\Windhawk\ModsSource" -Force | Out-Null
Copy-Item $cpp "$env:ProgramData\Windhawk\ModsSource\" -Force
$k = "HKLM:\SOFTWARE\Windhawk\Engine\Mods\$id"
New-Item -Path "$k\Settings" -Force | Out-Null
New-ItemProperty $k -Name LibraryFileName -Value $dll -PropertyType String -Force | Out-Null
New-ItemProperty $k -Name Disabled -Value 0 -PropertyType DWord -Force | Out-Null
New-ItemProperty $k -Name LoggingEnabled -Value 0 -PropertyType DWord -Force | Out-Null
New-ItemProperty $k -Name Include -Value 'explorer.exe' -PropertyType String -Force | Out-Null
New-ItemProperty $k -Name Architecture -Value 'x86-64' -PropertyType String -Force | Out-Null
New-ItemProperty $k -Name Version -Value $ver -PropertyType String -Force | Out-Null
New-ItemProperty "$k\Settings" -Name masquerStart -Value 1 -PropertyType DWord -Force | Out-Null
New-ItemProperty "$k\Settings" -Name startAvecIcones -Value 1 -PropertyType DWord -Force | Out-Null
New-ItemProperty "$k\Settings" -Name intervalle -Value 400 -PropertyType DWord -Force | Out-Null
New-ItemProperty $k -Name SettingsChangeTime -Value ([int][DateTimeOffset]::UtcNow.ToUnixTimeSeconds()) -PropertyType DWord -Force | Out-Null

# --- 3b. TaskbarX (Win10 Lite) mis hors service : le mod le remplace. Réversible : renommer TaskbarX.exe.off en TaskbarX.exe ---
$tbx = "$env:ProgramFiles\TaskbarX\TaskbarX.exe"
if (Test-Path $tbx) {
    Start-Process $tbx -ArgumentList '-stop' -WorkingDirectory (Split-Path $tbx) -ErrorAction SilentlyContinue
    Start-Sleep -Seconds 4
    Stop-Process -Name TaskbarX -Force -ErrorAction SilentlyContinue
    Start-Sleep -Seconds 1
    Rename-Item $tbx 'TaskbarX.exe.off' -Force
    Disable-ScheduledTask -TaskPath '\Win10Lite\' -TaskName 'TaskbarX' -ErrorAction SilentlyContinue | Out-Null
    Write-Output 'TaskbarX mis hors service (TaskbarX.exe.off)'
}

# --- 4. Redémarrage de Windhawk pour charger le mod dans explorer.exe ---
Restart-Service Windhawk -Force -ErrorAction SilentlyContinue
Start-Sleep -Seconds 5
if (-not (Get-Process windhawk -ErrorAction SilentlyContinue)) { Start-Process "$WH\windhawk.exe" -ArgumentList '-tray-only' }
Start-Sleep -Seconds 5
$charge = (Get-Process explorer -ErrorAction SilentlyContinue | ForEach-Object { $_.Modules } | Where-Object ModuleName -like "$id*")
Write-Output ("Mod chargé dans explorer : " + [bool]$charge)
Write-Output 'FIN windhawk'
Stop-Transcript | Out-Null
