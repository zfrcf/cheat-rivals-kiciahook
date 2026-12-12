# TorrentLibre

Client BitTorrent pour Windows 10/11, interface en français.

- Un seul `TorrentLibre.exe` (Go, moteur anacrolix/torrent, fenêtre Edge WebView2).
- Au premier lancement : s'installe dans `%LOCALAPPDATA%\Programs\TorrentLibre`, raccourcis Bureau + menu Démarrer, ouvre les liens magnet et les `.torrent`, entrée de désinstallation dans « Applications et fonctionnalités ».
- Réglages, liste des torrents, journal : `%APPDATA%\TorrentLibre`. Téléchargements par défaut : `Téléchargements\TorrentLibre`.
- Interface locale sur `127.0.0.1:47821`, protégée par un jeton (`jeton.txt`).

Compilation (depuis Linux) :

    go install github.com/tc-hib/go-winres@latest
    go-winres make --arch amd64
    GOOS=windows GOARCH=amd64 CGO_ENABLED=0 go build -trimpath -ldflags "-s -w -H=windowsgui" -o dist/TorrentLibre.exe .
