# Correctif : rend le serveur visible par la Switch dans Amis > Parties LAN (réseau local uniquement).
param([string]$Dossier = "C:\MinecraftServeur")
$ErrorActionPreference = "Stop"
if (Get-Process java -ErrorAction SilentlyContinue | Where-Object { $_.Path -like "$Dossier*" }) {
	throw "Le serveur tourne encore : ferme sa fenêtre (tape stop) puis relance ce correctif."
}
$cfg = Join-Path $Dossier "config\Geyser-Fabric\config.yml"
$t = Get-Content $cfg -Raw -Encoding UTF8
$t = $t -replace "(?m)^  transport: \w+", "  transport: both" -replace "(?m)^  webrtc-port: \d+", "  webrtc-port: 19133" -replace "(?m)^  port: \d+", "  port: 19132"
[IO.File]::WriteAllText($cfg, $t, (New-Object Text.UTF8Encoding $false))
Write-Output "Geyser : RakNet (détection LAN) + NetherNet activés."
$prop = Join-Path $Dossier "server.properties"
(Get-Content $prop) -replace "^white-list=true", "white-list=false" -replace "^enforce-whitelist=true", "enforce-whitelist=false" | Set-Content $prop -Encoding ASCII
Write-Output "Liste blanche désactivée (inutile en local)."
$ext = Join-Path $Dossier "config\Geyser-Fabric\extensions\MCXboxBroadcastExtension.jar"
if (Test-Path $ext) { Remove-Item $ext -Force; Write-Output "Extension MCXboxBroadcast retirée (inutile en local)." }
