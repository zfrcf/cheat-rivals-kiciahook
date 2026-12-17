# Lancé par Lancer-serveur.bat : affiche l'IP locale du PC et la donne à MCXboxBroadcast (Switch).
param([string]$Dossier = (Split-Path -Parent $MyInvocation.MyCommand.Path))
$ip = (Get-NetIPConfiguration | Where-Object { $_.IPv4DefaultGateway -and $_.NetAdapter.Status -eq "Up" } |
	Select-Object -First 1).IPv4Address.IPAddress
if (-not $ip) { Write-Output "IP locale introuvable (PC connecté au réseau ?)"; exit 0 }
$cfg = Join-Path $Dossier "config\Geyser-Fabric\extensions\mcxboxbroadcast\config.yml"
if (Test-Path $cfg) {
	$t = [IO.File]::ReadAllText($cfg)
	$t = $t -replace "(?m)^  remote-address: .*$", "  remote-address: $ip" -replace "(?m)^  remote-port: .*$", "  remote-port: 19132"
	[IO.File]::WriteAllText($cfg, $t, (New-Object Text.UTF8Encoding $false))
}
Write-Output ""
Write-Output "=================================================================="
Write-Output "  Adresse du serveur sur ton réseau : $ip"
Write-Output "  PC Java (1.21.11) : $ip            Bedrock / appli téléphone : $ip  port 19132"
Write-Output "  Switch : onglet Amis (compte bot MCXboxBroadcast) ou Parties LAN (appli téléphone)"
Write-Output "=================================================================="
Write-Output ""
