# CraftLibre

Appli Android qui héberge de vrais serveurs Minecraft Java sur le téléphone.

| Dossier | Rôle |
|---|---|
| `core/` | Logique sans Android : catalogue des versions, installation des loaders, Modrinth, processus serveur, tunnels, sauvegardes, commandes |
| `app/` | Interface (Compose), service en arrière-plan, agent playit.gg |
| `agent/` | Petit programme Rust basé sur la bibliothèque officielle de playit.gg ; `compiler.sh` le range dans `app/src/main/jniLibs` |
| `moteurs/` | Fabrique les OpenJDK 17, 21 et 25 pour Android, publiés dans la release `craftlibre-moteurs-1` |

## Comment ça marche

- **Java** : OpenJDK compilé par Termux pour Android, réduit avec `jlink`, téléchargé à la demande (environ 37 Mo) et vérifié par SHA-256. `targetSdk` reste à 28, sinon Android interdit de lancer un programme téléchargé.
- **Adresse permanente** : playit.gg. Le téléphone est lié une fois, puis chaque serveur reçoit son tunnel.
- **Adresse immédiate** : relais public bore.pub, protocole réécrit en Kotlin (`ClientBore.kt`). Sans compte ; l'appli redemande le même port à chaque fois, sans garantie.
- **Icônes** : dessinées en texte 12×12 dans `app/src/main/assets/icones.txt`.

## Compiler et tester

```
./gradlew :core:test                        # tests rapides
CRAFTLIBRE_BORE=/chemin/bore ./gradlew :core:test   # + tunnel contre un vrai relais local
./gradlew :core:test -Preel                 # installe et démarre 8 vrais serveurs (JDK 17, 21, 25 requis)
./gradlew :app:connectedDebugAndroidTest    # parcours complet sur un appareil ou un émulateur
```

Un commit contenant `[publier vX.Y]` publie la release `craftlibre-vX.Y` si l'essai sur Android 10 passe.
