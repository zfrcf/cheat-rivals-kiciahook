# À lancer en administrateur : autorise le serveur sur le réseau local (pare-feu Windows).
param([string]$Dossier = "C:\MinecraftServeur")
$java = Join-Path $Dossier "java\bin\java.exe"
# Si Windows a créé des règles « Bloquer » pour ce Java (fenêtre « Autoriser l'accès » refusée), on les retire : elles passent avant les autorisations.
Get-NetFirewallApplicationFilter -Program $java -ErrorAction SilentlyContinue | Get-NetFirewallRule -ErrorAction SilentlyContinue |
	Where-Object { $_.Action -eq "Block" } | ForEach-Object { Write-Output "Règle de blocage retirée : $($_.DisplayName)"; Remove-NetFirewallRule -Name $_.Name }
$regles = @(
	@{ Nom = "Minecraft Java (TCP 25565)"; Proto = "TCP"; Port = 25565 },
	@{ Nom = "Minecraft Bedrock / Geyser (TCP 19132)"; Proto = "TCP"; Port = 19132 },
	@{ Nom = "Minecraft Bedrock / Geyser (UDP 19132)"; Proto = "UDP"; Port = 19132 },
	@{ Nom = "Minecraft Bedrock / Geyser NetherNet (UDP 19133)"; Proto = "UDP"; Port = 19133 }
)
foreach ($r in $regles) {
	Remove-NetFirewallRule -DisplayName $r.Nom -ErrorAction SilentlyContinue
	New-NetFirewallRule -DisplayName $r.Nom -Direction Inbound -Action Allow -Protocol $r.Proto -LocalPort $r.Port -Profile Any | Out-Null
	Write-Output "Règle ajoutée : $($r.Nom)"
}
Remove-NetFirewallRule -DisplayName "Minecraft serveur (Java)" -ErrorAction SilentlyContinue
New-NetFirewallRule -DisplayName "Minecraft serveur (Java)" -Direction Inbound -Action Allow -Program $java -Profile Any | Out-Null
Write-Output "Programme autorisé : $java"
