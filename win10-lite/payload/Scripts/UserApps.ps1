# Win10 Lite FR - applis par utilisateur, installées SANS droits administrateur (Spotify et Spicetify le
# refusent), par la tâche planifiée « \Win10Lite\Applis utilisateur » créée par FirstLogon.ps1.
# Spotify (installeur officiel complet) + Spicetify et son Marketplace (compilés depuis les sources) + Claude Code.
# Sans Internet. Relancée à chaque ouverture de session tant qu'elle n'a pas réussi (la tâche expire en 7 jours).
$ErrorActionPreference = 'Continue'
$base = "$env:LOCALAPPDATA\Win10Lite"
$src = "$base\Installation"
$pend = "$base\claude-setup.exe"   # installation native de Claude Code en attente d'Internet
$utf8 = New-Object System.Text.UTF8Encoding $false
$okAll = $true

function Add-UserPath($entry) {   # comme les installeurs officiels : PATH de l'utilisateur (REG_EXPAND_SZ)
    $k = [Microsoft.Win32.Registry]::CurrentUser.CreateSubKey('Environment')
    $cur = [string]$k.GetValue('Path', '', 'DoNotExpandEnvironmentNames')
    if (($cur -split ';') -notcontains $entry) { $k.SetValue('Path', ($cur.TrimEnd(';') + ';' + $entry).TrimStart(';'), 'ExpandString') }
    $k.Close()
}
function Wait-Setup($file, $argList, $min) {   # attend au plus $min minutes ; renvoie le code de sortie
    $pr = Start-Process -FilePath $file -ArgumentList $argList -PassThru -WindowStyle Hidden
    $null = $pr.Handle   # garde le processus ouvert : sinon ExitCode peut être vide une fois le processus fini
    if ($pr.WaitForExit($min * 60000)) { return $pr.ExitCode }
    $pr | Stop-Process -Force -ErrorAction SilentlyContinue; return 'trop long'
}
function Install-ClaudeNative($exe) {   # « claude install » officiel : télécharge la version stable (Internet requis)
    $pr = Start-Process -FilePath $exe -ArgumentList 'install', '--force' -PassThru `
        -RedirectStandardOutput "$base\claude-install.log" -RedirectStandardError "$base\claude-install.err"
    # Avec une redirection, Windows PowerShell rend un processus sans handle : ExitCode serait vide à la fin
    # (vu en VM : « -> code » sans valeur). Lire Handle tout de suite le garde ouvert.
    $null = $pr.Handle
    if ($pr.WaitForExit(600000)) { return $pr.ExitCode }
    $pr | Stop-Process -Force -ErrorAction SilentlyContinue; return 'trop long'
}
function Get-Pref($prefs, $key) {
    if (-not (Test-Path -LiteralPath $prefs)) { return $null }
    $l = Select-String -LiteralPath $prefs -Pattern ('^' + [regex]::Escape($key) + '=') | Select-Object -First 1
    if ($l) { return $l.Line.Substring($key.Length + 1).Trim('"') }
}
function Set-Pref($prefs, $key, $value) {   # fichier « prefs » de Spotify : lignes clé=valeur
    $lines = @(); if (Test-Path -LiteralPath $prefs) { $lines = [IO.File]::ReadAllText($prefs) -split '\r?\n' }
    $lines = @($lines | Where-Object { $_ -and -not $_.StartsWith("$key=") }) + "$key=$value"
    [IO.File]::WriteAllText($prefs, (($lines -join "`n") + "`n"), $utf8)   # fins de ligne de Spotify (LF)
}

# Déjà fait : seulement le nouvel essai de l'installation native de Claude Code (mises à jour automatiques)
if (Test-Path -LiteralPath "$base\UserApps.ok") {
    if (Test-Path -LiteralPath $pend) {
        $c = Install-ClaudeNative $pend
        Add-Content -LiteralPath "$base\UserApps.log" -Value "$(Get-Date -Format s) Claude Code : claude install (nouvel essai) -> code $c"
        if ($c -eq 0 -or (Get-Item -LiteralPath $pend).CreationTime -lt (Get-Date).AddDays(-8)) {
            Remove-Item -LiteralPath $pend -Force -ErrorAction SilentlyContinue
        }
    }
    exit 0
}
New-Item -ItemType Directory -Path $base -Force | Out-Null
Remove-Item -LiteralPath "$base\UserApps.fin" -Force -ErrorAction SilentlyContinue
Start-Transcript -Path "$base\UserApps.log" -Append | Out-Null

# --- 1) Spotify : installeur officiel complet, par utilisateur (%APPDATA%\Spotify) ---
$sp = "$env:APPDATA\Spotify\Spotify.exe"
$prefs = "$env:APPDATA\Spotify\prefs"
$setup = Get-ChildItem -LiteralPath $src -Filter 'SpotifyFullSetup*.exe' -ErrorAction SilentlyContinue | Select-Object -First 1
if (-not (Test-Path -LiteralPath $sp) -and $setup) {
    Write-Output ("Spotify : installeur -> code " + (Wait-Setup $setup.FullName '/silent /skip-app-launch' 15))
}
Remove-Item -LiteralPath (Join-Path ([Environment]::GetFolderPath('Desktop')) 'Spotify.lnk') -Force -ErrorAction SilentlyContinue   # bureau épuré
Write-Output ("Spotify present : " + (Test-Path -LiteralPath $sp))
if (Test-Path -LiteralPath $sp) {
    # Spicetify lit la version de Spotify dans « prefs », écrit au premier lancement : lancement bref
    if (-not (Get-Pref $prefs 'app.last-launched-version')) {
        Start-Process -FilePath $sp -ArgumentList '--minimized'
        $end = (Get-Date).AddMinutes(4)
        while ((Get-Date) -lt $end -and -not (Get-Pref $prefs 'app.last-launched-version')) { Start-Sleep 5 }
        Start-Sleep 5
        Get-Process Spotify -ErrorAction SilentlyContinue | Stop-Process -Force
        Start-Sleep 3
    }
    if (-not (Get-Pref $prefs 'app.last-launched-version')) {   # filet : version lue dans Spotify.exe
        $v = [regex]::Match((Get-Item -LiteralPath $sp).VersionInfo.ProductVersion, '^\d+(\.\d+){1,3}').Value
        if ($v) { Set-Pref $prefs 'app.last-launched-version' "`"$v`"" }
    }
    Write-Output ("Spotify version : " + (Get-Pref $prefs 'app.last-launched-version'))
    # Pas de lancement au démarrage de Windows (RAM) : réactivable dans Spotify > Paramètres
    Set-Pref $prefs 'app.autostart-configured' 'true'
    Set-Pref $prefs 'app.autostart-mode' '"off"'
    Remove-ItemProperty -Path 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Run' -Name 'Spotify' -ErrorAction SilentlyContinue
} else { $okAll = $false }

# --- 2) Spicetify + Marketplace, installés comme leurs installeurs officiels (sans téléchargement) ---
$sd = "$env:LOCALAPPDATA\spicetify"
$ud = "$env:APPDATA\spicetify"
$cli = Get-ChildItem -LiteralPath $src -Filter 'spicetify-*-windows-x64.zip' -ErrorAction SilentlyContinue | Select-Object -First 1
$mkt = Get-ChildItem -LiteralPath $src -Filter 'spicetify-marketplace-*.zip' -ErrorAction SilentlyContinue | Select-Object -First 1
if ($cli) { Expand-Archive -LiteralPath $cli.FullName -DestinationPath $sd -Force }
$exe = "$sd\spicetify.exe"
if ((Test-Path -LiteralPath $exe) -and (Test-Path -LiteralPath $sp)) {
    Add-UserPath $sd
    $env:Path = $env:Path.TrimEnd(';') + ';' + $sd
    & $exe --version 2>&1 | Write-Output
    & $exe config 2>&1 | Select-Object -First 3 | Write-Output   # crée config-xpui.ini (chemins de Spotify)
    if ($mkt) {
        $tmp = "$env:TEMP\w10l-marketplace"
        Remove-Item -LiteralPath $tmp -Recurse -Force -ErrorAction SilentlyContinue
        Expand-Archive -LiteralPath $mkt.FullName -DestinationPath $tmp -Force
        foreach ($d in "$ud\CustomApps\marketplace", "$ud\Themes\marketplace") { New-Item -ItemType Directory -Path $d -Force | Out-Null }
        Copy-Item -Path "$tmp\marketplace\*" -Destination "$ud\CustomApps\marketplace" -Recurse -Force
        Copy-Item -LiteralPath "$tmp\theme\color.ini" -Destination "$ud\Themes\marketplace\color.ini" -Force
        Remove-Item -LiteralPath $tmp -Recurse -Force -ErrorAction SilentlyContinue
        & $exe config custom_apps marketplace 2>&1 | Write-Output
        & $exe config inject_css 1 replace_colors 1 current_theme marketplace 2>&1 | Write-Output
    }
    # -n : ne pas relancer Spotify ; seules les lignes de bilan sont gardées (pas les animations de progression)
    & $exe -n backup apply 2>&1 | ForEach-Object { "$_" } | Where-Object { $_ -match 'success|error|warning' } | Write-Output
    Write-Output "spicetify backup apply -> code $LASTEXITCODE"
    if (-not (Test-Path -LiteralPath "$env:APPDATA\Spotify\Apps\xpui\spicetify-config.json")) { $okAll = $false }
} else { Write-Output 'Spicetify non installe (Spotify ou paquet absent)'; $okAll = $false }

# --- 3) Claude Code : installation native officielle (%USERPROFILE%\.local\bin, mises à jour automatiques) ---
$cc = Get-ChildItem -LiteralPath $src -Filter 'claude-*-win32-x64.exe' -ErrorAction SilentlyContinue | Select-Object -First 1
$cl = "$env:USERPROFILE\.local\bin\claude.exe"
if ($cc -and -not (Test-Path -LiteralPath $cl)) {
    $c = Install-ClaudeNative $cc.FullName
    Write-Output "Claude Code : claude install -> code $c"
    Get-Content -LiteralPath "$base\claude-install.log", "$base\claude-install.err" -Encoding UTF8 -ErrorAction SilentlyContinue |
        Select-Object -Last 6 | ForEach-Object { "  | $_" } | Write-Output
    if ($c -ne 0) { Copy-Item -LiteralPath $cc.FullName -Destination $pend -Force }   # nouvel essai aux sessions suivantes
}
if ($cc -and -not (Test-Path -LiteralPath $cl)) {   # filet hors ligne : même emplacement que l'installation native
    New-Item -ItemType Directory -Path (Split-Path $cl) -Force | Out-Null
    Copy-Item -LiteralPath $cc.FullName -Destination $cl -Force
    Write-Output 'Claude Code : copie directe en attendant Internet (installation native retentee a chaque session)'
}
if (Test-Path -LiteralPath $cl) { Add-UserPath '%USERPROFILE%\.local\bin' } else { $okAll = $false }
Write-Output ("Claude Code present : " + (Test-Path -LiteralPath $cl))

Get-Process Spotify -ErrorAction SilentlyContinue | Stop-Process -Force
if ($okAll) {
    Remove-Item -LiteralPath $src -Recurse -Force -ErrorAction SilentlyContinue   # installeurs : place libérée
    Set-Content -LiteralPath "$base\UserApps.ok" -Value (Get-Date -Format s)
}
Write-Output ("Applis utilisateur terminees : " + $(if ($okAll) { 'OK' } else { 'incomplet (nouvel essai a la prochaine session)' }))
Set-Content -LiteralPath "$base\UserApps.fin" -Value (Get-Date -Format s)
Stop-Transcript | Out-Null
