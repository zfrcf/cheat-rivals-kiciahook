# PCPilot — Claude prend les commandes du PC Windows

Un seul fichier `PCPilot.exe` (Go, sans dépendance) qui expose le PC à Claude par **MCP** :
voir l'écran, cliquer, taper, raccourcis clavier, gérer les fenêtres, ouvrir des programmes,
lancer PowerShell, lire/écrire des fichiers, presse-papiers.

## Installation

1. Double-cliquer sur `PCPilot.exe` (SmartScreen : « Informations complémentaires » › « Exécuter quand même » — l'exe n'est pas signé).
2. Il s'installe tout seul dans `%LOCALAPPDATA%\Programs\PCPilot` (pas besoin de droits admin), crée les raccourcis
   et s'ajoute à **Claude Desktop**.

## Deux façons de l'utiliser

| Mode | Pour | Comment |
|---|---|---|
| **Local** | Claude Desktop sur ce PC | Automatique après l'installation : quitter Claude Desktop (icône près de l'horloge › Quitter) et le rouvrir. L'outil « pcpilot » apparaît. |
| **À distance** | claude.ai, appli Claude mobile, Claude Code (cloud ou autre PC) | Raccourci bureau **« PCPilot - Accès à distance »**. Une adresse `https://….trycloudflare.com/<jeton>/mcp` s'affiche et est copiée : claude.ai › Paramètres › Connecteurs › Ajouter un connecteur personnalisé › coller. Claude Code : `claude mcp add --transport http pcpilot <adresse>`. |

L'adresse à distance change à chaque démarrage (tunnel Cloudflare gratuit sans compte) : mettre à jour le connecteur.

## Outils MCP

`screenshot` (plein écran ou zoom sur une zone) · `click` (gauche/droit/milieu, double, avec Ctrl/Maj) · `move_mouse` · `drag` ·
`scroll` · `type_text` (Unicode, indépendant d'AZERTY/QWERTY) · `press_keys` (`ctrl+c`, `win+r`, `alt+f4`…) · `cursor_position` ·
`list_windows` · `window` (focus, réduire, agrandir, fermer, déplacer) · `open` (programme, fichier, URL, `ms-settings:`, en admin) ·
`run_command` (PowerShell ou cmd) · `clipboard_get` / `clipboard_set` · `read_file` / `write_file` / `list_directory` · `system_info` · `wait`.

Les coordonnées sont celles de la capture renvoyée (réduite à 1366 px de large max) : PCPilot convertit en vrais pixels,
gère le multi-écran et la mise à l'échelle Windows (125 %, 150 %…).

## Sécurité

- **Ctrl+Alt+Fin** coupe PCPilot immédiatement (les deux modes). Fermer la fenêtre « Accès à distance » coupe aussi tout.
- Accès à distance protégé par un jeton secret aléatoire de 192 bits (dans l'adresse). Menu › 4 pour le changer (révoque l'ancienne adresse).
- Toutes les actions sont affichées dans la fenêtre et écrites dans `%LOCALAPPDATA%\PCPilot\pcpilot.log`.
- Rien n'est caché : pas de démarrage automatique, pas de service, fenêtre visible en mode distant.

## Limites (imposées par Windows)

- **Invites UAC** (bureau sécurisé) et **Ctrl+Alt+Suppr** : impossibles à voir ou cliquer. Vous validez l'UAC vous-même.
- **Fenêtres administrateur** (Gestionnaire des tâches, installeurs…) : contrôlables seulement si PCPilot tourne en administrateur
  (menu › 2). En mode Claude Desktop, PCPilot a les droits de Claude Desktop.
- **Écran verrouillé** : la capture et les clics ne fonctionnent pas tant que la session est verrouillée.
- Certains jeux / applis anti-triche ignorent les entrées simulées.

## Commandes

```
PCPilot.exe                 menu (installe au premier lancement)
PCPilot.exe serve           accès à distance [--no-tunnel] [--lan] [--port 8765]
PCPilot.exe mcp             serveur MCP stdio (utilisé par Claude Desktop)
PCPilot.exe install | uninstall | new-token | version
```

Désinstallation : Paramètres Windows › Applications › PCPilot, ou menu › 6.

## Construire

```
go run github.com/tc-hib/go-winres@latest make --in winres/winres.json --arch amd64   # icône + manifeste
GOOS=windows GOARCH=amd64 CGO_ENABLED=0 go build -trimpath -ldflags "-s -w" -o dist/PCPilot.exe .
```
