# À lancer en administrateur : ouvre les ports du serveur dans le pare-feu Windows.
$regles = @(
	@{ Nom = "Minecraft Java (TCP 25565)"; Proto = "TCP"; Port = 25565 },
	@{ Nom = "Minecraft Bedrock / Geyser (TCP 19132)"; Proto = "TCP"; Port = 19132 },
	@{ Nom = "Minecraft Bedrock / Geyser (UDP 19132)"; Proto = "UDP"; Port = 19132 }
)
foreach ($r in $regles) {
	netsh advfirewall firewall delete rule name="$($r.Nom)" | Out-Null
	netsh advfirewall firewall add rule name="$($r.Nom)" dir=in action=allow protocol=$($r.Proto) localport=$($r.Port) | Out-Null
	Write-Output "Règle ajoutée : $($r.Nom)"
}
