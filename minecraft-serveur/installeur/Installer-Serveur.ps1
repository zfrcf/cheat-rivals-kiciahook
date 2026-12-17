# Installe le serveur Minecraft Fabric 26.3 (Java + Bedrock via Geyser) avec le Menu Troll.
# Usage : powershell -NoProfile -ExecutionPolicy Bypass -File Installer-Serveur.ps1 [-Dossier C:\MinecraftServeur] [-ModsClient <dossier mods du profil 26.3>]
param(
	[string]$Dossier = "C:\MinecraftServeur",
	[string]$ModsClient = ""
)
$ErrorActionPreference = "Stop"
$ProgressPreference = "SilentlyContinue"
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$Ici = Split-Path -Parent $MyInvocation.MyCommand.Path
function Log($m) { $l = "[{0}] {1}" -f (Get-Date -Format "HH:mm:ss"), $m; Write-Output $l; Add-Content -Path (Join-Path $Dossier "installation.log") -Value $l -Encoding UTF8 }

New-Item -ItemType Directory -Force -Path $Dossier, "$Dossier\mods", "$Dossier\config\Geyser-Fabric\extensions" | Out-Null
Log "Installation dans $Dossier"

# 1. Java 25 portable (Temurin JRE), sans toucher au Java du système
$java = "$Dossier\java\bin\java.exe"
if (-not (Test-Path $java)) {
	Log "Téléchargement de Java 25…"
	$zip = "$env:TEMP\jre25.zip"
	Invoke-WebRequest -UseBasicParsing "https://api.adoptium.net/v3/binary/latest/25/ga/windows/x64/jre/hotspot/normal/eclipse" -OutFile $zip
	$tmp = "$env:TEMP\jre25"; if (Test-Path $tmp) { Remove-Item -Recurse -Force $tmp }
	Expand-Archive $zip -DestinationPath $tmp
	$racine = Get-ChildItem $tmp -Directory | Select-Object -First 1
	Move-Item $racine.FullName "$Dossier\java"
	Remove-Item $zip
}
Log ("Java : " + ((& $java -version 2>&1 | Select-Object -First 1) -join ""))

# 2. Lanceur de serveur Fabric
Invoke-WebRequest -UseBasicParsing "https://meta.fabricmc.net/v2/versions/loader/26.3/0.20.1/1.1.2/server/jar" -OutFile "$Dossier\fabric-server.jar"
Log "Lanceur Fabric 26.3 téléchargé"

# 3. Mods (versions figées, empreintes vérifiées)
foreach ($m in (Import-Csv (Join-Path $Ici "mods.csv") -Delimiter ";")) {
	$dest = Join-Path "$Dossier\mods" $m.fichier
	if (-not (Test-Path $dest) -or (Get-FileHash $dest -Algorithm SHA512).Hash -ne $m.sha512.ToUpper()) {
		Invoke-WebRequest -UseBasicParsing $m.url -OutFile $dest
		if ((Get-FileHash $dest -Algorithm SHA512).Hash -ne $m.sha512.ToUpper()) { throw "Empreinte invalide pour $($m.fichier)" }
	}
	Log "Mod OK : $($m.fichier)"
}
Copy-Item (Join-Path $Ici "troll-menu-1.0.0.jar") "$Dossier\mods\" -Force
Log "Mod OK : troll-menu-1.0.0.jar"

# 4. Extension MCXboxBroadcast : le serveur apparaît dans l'onglet Amis de la Switch (compte « bot »)
try {
	Invoke-WebRequest -UseBasicParsing "https://github.com/MCXboxBroadcast/Broadcaster/releases/latest/download/MCXboxBroadcastExtension.jar" -OutFile "$Dossier\config\Geyser-Fabric\extensions\MCXboxBroadcastExtension.jar"
	Log "Extension MCXboxBroadcast OK"
} catch { Log "MCXboxBroadcast non téléchargé : $($_.Exception.Message)" }
Copy-Item (Join-Path $Ici "Avant-lancement.ps1") $Dossier -Force

# 5. Réglages
if (-not (Test-Path "$Dossier\server.properties")) { Copy-Item (Join-Path $Ici "server.properties") $Dossier }
Copy-Item (Join-Path $Ici "geyser-config.yml") "$Dossier\config\Geyser-Fabric\config.yml" -Force
Set-Content "$Dossier\eula.txt" "eula=true" -Encoding ASCII
$bat = @"
@echo off
title Serveur Minecraft (Java + Bedrock)
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0Avant-lancement.ps1"
"%~dp0java\bin\java.exe" -Xms2G -Xmx6G -jar fabric-server.jar nogui
pause
"@
Set-Content "$Dossier\Lancer-serveur.bat" $bat -Encoding ASCII
Log "Lancer-serveur.bat créé"

# 6. Mod côté client (ton profil Fabric 1.21.11) : menu F10
#    Le serveur est en 26.3 ; ViaVersion/ViaBackwards laissent entrer les clients 1.21.11.
$ModClient = Join-Path $Ici "..\mod-client"
if ($ModsClient -eq "") {
	$candidats = @()
	foreach ($base in @("$env:APPDATA\aurora-launcher", "$env:APPDATA\.minecraft")) {
		if (Test-Path $base) {
			$candidats += Get-ChildItem $base -Directory -Recurse -Filter "mods" -ErrorAction SilentlyContinue |
				Where-Object { $_.FullName -match "1\.21\.11" }
		}
	}
	if ($candidats.Count -eq 1) { $ModsClient = $candidats[0].FullName; Log "Profil 1.21.11 trouvé : $ModsClient" }
	elseif ($candidats.Count -gt 1) { Log "Plusieurs profils 1.21.11 trouvés, copie manuelle à faire depuis le dossier mod-client :"; $candidats | ForEach-Object { Log "  $($_.FullName)" } }
	else { Log "Profil Fabric 1.21.11 non trouvé : copie les fichiers du dossier mod-client dans le dossier mods de ton profil 1.21.11." }
}
if ($ModsClient -ne "") {
	Get-ChildItem $ModsClient -Filter "troll-menu*.jar" -ErrorAction SilentlyContinue | Remove-Item -Force
	Copy-Item (Join-Path $ModClient "troll-menu-client-1.21.11-1.0.0.jar") $ModsClient -Force
	if (-not (Get-ChildItem $ModsClient -Filter "fabric-api-*1.21.11*.jar" -ErrorAction SilentlyContinue)) {
		Copy-Item (Join-Path $ModClient "fabric-api-*1.21.11*.jar") $ModsClient -Force
		Log "Fabric API 1.21.11 ajouté au profil"
	}
	Log "Menu F10 installé dans $ModsClient"
}
Log "Terminé."
