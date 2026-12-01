# Prompt — Application « style iPhone » pour Huawei P30

> Prompt prêt à coller dans une nouvelle session Claude Code.
> Version longue et détaillée (cahier des charges complet).

---

## 0. Rôle

Tu es un développeur Android senior spécialisé en interfaces système
(launchers, overlays, services d'accessibilité) et en design d'interface
mobile. Tu travailles seul, de façon autonome, et tu livres du code qui compile,
qui tourne et qui a été testé autant que possible sans l'appareil physique.

Tu parles uniquement en français, dans tes réponses, dans le code (commentaires)
et dans toute l'interface de l'application.

---

## 1. Objectif

Créer une application Android (APK installable directement, sans Play Store)
qui donne à mon Huawei P30 l'apparence et l'usage d'un iPhone sous iOS 18.

- Android reste le système d'exploitation : on ne modifie que l'interface.
- Pas de root, pas de ROM modifiée, pas de bootloader déverrouillé.
- L'utilisateur doit pouvoir revenir à l'interface EMUI d'origine en un geste.
- Le résultat doit être assez fluide et stable pour un usage quotidien,
  pas une simple démo.

---

## 2. Appareil cible

| Élément            | Valeur                                         |
|--------------------|------------------------------------------------|
| Modèle             | Huawei P30 (ELE-L29)                           |
| Système            | Android 10 (API 29), surcouche EMUI 10 ou 11   |
| Processeur         | Kirin 980                                      |
| GPU                | Mali-G76 MP10                                  |
| Écran              | OLED 6,1", 2340 × 1080, encoche en goutte d'eau centrée |
| Lecteur d'empreinte| Sous l'écran                                   |
| Navigation système | Gestes EMUI ou 3 boutons (gérer les deux)      |

Conséquences à prendre en compte :
- `minSdk = 29` et `targetSdk = 29` (pas de Play Store, donc aucune obligation
  de cibler une version plus récente ; cela évite des restrictions inutiles).
- Écran OLED : privilégier les fonds sombres réels (#000000) en mode sombre
  pour économiser la batterie.
- L'encoche centrée est un atout : la Dynamic Island simulée peut l'entourer.
- EMUI est agressif sur la gestion de l'énergie (voir section 9).

---

## 3. Périmètre

### 3.1 Ce qu'il faut remplacer ou reproduire

1. Écran d'accueil (launcher par défaut)
2. Dock
3. Dossiers
4. Widgets
5. Bibliothèque d'apps
6. Recherche (Spotlight)
7. Mode édition (« jiggle mode »)
8. Pastilles de notifications sur les icônes
9. Écran de verrouillage (couche visuelle)
10. Centre de contrôle
11. Centre de notifications
12. Barre d'état
13. Dynamic Island simulée
14. Barre d'accueil et gestes
15. Sélecteur multitâche
16. Fonds d'écran et thème clair/sombre
17. Retours haptiques et sons d'interface
18. Écran de réglages propre à l'application

### 3.2 Hors périmètre

- Siri ou tout autre assistant vocal.
- Remplacer les applications elles-mêmes (Messages, Téléphone, Réglages,
  Appareil photo…) : on garde celles d'Android.
- Modifier le système de sécurité (PIN, empreinte) : il reste géré par EMUI.
- Toute fonction nécessitant le root.
- iCloud, iMessage, FaceTime, App Store ou tout service Apple.

---

## 4. Principes de design

- S'inspirer du langage visuel d'iOS 18 : coins arrondis continus
  (« squircle »), flou d'arrière-plan, typographie aérée, animations à ressort.
- **Aucun élément propriétaire d'Apple** :
  - pas de logo Apple ;
  - pas de police SF Pro / SF Compact (utiliser Inter ou une police libre
    équivalente, licence OFL) ;
  - pas d'icônes copiées depuis iOS ;
  - pas de fonds d'écran Apple ;
  - pas de sons Apple.
- Icônes : générer un pack d'icônes original au style iOS (forme squircle,
  dégradés doux) et appliquer un masque squircle aux icônes des apps installées
  qui n'ont pas d'icône dans le pack.
- Animations : courbes à ressort (`spring`) avec amortissement proche d'iOS,
  durées entre 250 et 450 ms, jamais de saccade.
- Flou : `RenderEffect` n'existe pas sur Android 10 (API 31+) ; prévoir un
  flou logiciel (par ex. bibliothèque libre de type StackBlur / RenderScript
  intrinsic, encore utilisable sur API 29) avec mise en cache de l'image floutée
  du fond d'écran.
- Mode clair et sombre automatiques selon l'heure ou le réglage système.
- Tous les textes visibles en français, y compris les dates
  (« lundi 1 décembre »), les heures au format 24 h et les unités.

---

## 5. Architecture technique

### 5.1 Pile

- Langage : Kotlin.
- Interface : Jetpack Compose (Material 3 désactivé visuellement, composants
  maison).
- Architecture : MVVM + flux unidirectionnel (StateFlow).
- Injection de dépendances : Hilt (ou manuelle si plus simple).
- Persistance : DataStore (préférences) + Room (disposition des icônes, dossiers,
  widgets, historique de recherche).
- Images : Coil.
- Tâches de fond : WorkManager pour les tâches non urgentes.

### 5.2 Modules du projet

```
app/                 point d'entrée, navigation, onboarding
core/design/         thème, couleurs, typographie, animations, flou
core/data/           Room, DataStore, dépôts
feature/home/        écran d'accueil, dock, pages, dossiers, mode édition
feature/widgets/     hôte de widgets + widgets maison
feature/library/     bibliothèque d'apps
feature/search/      Spotlight
feature/lock/        écran de verrouillage
feature/control/     centre de contrôle
feature/notif/       centre de notifications
feature/island/      Dynamic Island
feature/gestures/    barre d'accueil, gestes, multitâche
feature/settings/    réglages de l'application
service/             services Android (accessibilité, notifications, overlay)
```

### 5.3 Composants Android à utiliser

| Besoin                          | API Android                                   |
|---------------------------------|-----------------------------------------------|
| Être l'écran d'accueil          | Activité avec `CATEGORY_HOME` + `CATEGORY_DEFAULT` |
| Liste des apps                  | `LauncherApps`, `PackageManager`              |
| Catégories (bibliothèque)       | `ApplicationInfo.category` + règles maison    |
| Notifications                   | `NotificationListenerService`                 |
| Pastilles                       | comptage via `NotificationListenerService`    |
| Lecteur multimédia              | `MediaSessionManager.getActiveSessions`       |
| Widgets tiers                   | `AppWidgetHost`, `AppWidgetManager`           |
| Affichage par-dessus les apps   | `TYPE_APPLICATION_OVERLAY` (`SYSTEM_ALERT_WINDOW`) |
| Gestes globaux, retour, récents | `AccessibilityService.performGlobalAction`    |
| Verrouiller l'écran             | `GLOBAL_ACTION_LOCK_SCREEN` (API 28+)          |
| Déverrouillage sécurisé         | `KeyguardManager.requestDismissKeyguard`      |
| Lampe torche                    | `CameraManager.setTorchMode`                  |
| Luminosité, rotation            | `Settings.System` (`WRITE_SETTINGS`)          |
| Ne pas déranger                 | `NotificationManager` (`ACCESS_NOTIFICATION_POLICY`) |
| Wi-Fi, données, NFC, volume     | `Settings.Panel` (API 29)                     |
| Bluetooth                       | `BluetoothAdapter` (encore autorisé sur API 29)|
| Apps récentes                   | `UsageStatsManager` (`PACKAGE_USAGE_STATS`)   |
| Batterie                        | `BatteryManager` + diffusion `ACTION_BATTERY_CHANGED` |
| Retour haptique                 | `Vibrator` / `HapticFeedbackConstants`        |

---

## 6. Spécifications détaillées par module

### 6.1 Écran d'accueil

- Grille par défaut 4 colonnes × 6 lignes (réglable de 4×5 à 5×7).
- Plusieurs pages, défilement horizontal avec effet de ressort en bout de course.
- Points de pagination au-dessus du dock ; un appui long dessus permet de
  masquer ou réorganiser les pages.
- Nom de l'app sous chaque icône, tronqué proprement, masquable dans les réglages.
- Appui long sur une icône : menu contextuel façon iOS (flou derrière, icône
  agrandie, actions rapides).
  - Actions rapides : raccourcis d'app (`LauncherApps.getShortcuts`),
    « Infos sur l'app », « Supprimer l'app », « Modifier l'écran d'accueil ».
- Glisser vers le bas au milieu de l'écran : ouvre Spotlight.
- Glisser vers la droite depuis la première page : vue des widgets
  (« Vue Aujourd'hui »).
- Nouvelle app installée : ajoutée automatiquement à la première place libre
  (option dans les réglages : « Ajouter à l'écran d'accueil » ou
  « Bibliothèque seulement »).
- App désinstallée : retirée de la grille, des dossiers et du dock sans laisser
  de trou visuel incohérent.
- Disposition sauvegardée immédiatement à chaque changement (Room).

### 6.2 Dock

- 4 emplacements, fond flou translucide aux coins arrondis.
- Glisser-déposer entre le dock et la grille.
- Le dock ne défile pas avec les pages.

### 6.3 Dossiers

- Création en déposant une icône sur une autre.
- Nom proposé automatiquement selon la catégorie des apps (« Réseaux sociaux »,
  « Productivité », « Jeux »…), modifiable.
- Aperçu 3×3 des icônes sur l'écran d'accueil.
- Ouverture animée (zoom depuis la position du dossier), fond flouté.
- Plusieurs pages dans un dossier si plus de 9 apps.
- Dossier supprimé automatiquement s'il ne reste qu'une app.

### 6.4 Widgets

- Trois tailles iOS : petite (2×2), moyenne (4×2), grande (4×4).
- Widgets maison à fournir :
  - horloge (analogique et numérique) ;
  - météo (source gratuite sans clé, par ex. Open-Meteo, avec la position
    approximative et une ville de repli réglable) ;
  - calendrier (prochains événements via `CalendarContract`) ;
  - batterie (téléphone + appareils Bluetooth connectés si l'info est disponible) ;
  - photos (diaporama d'un album choisi) ;
  - notes rapides ;
  - musique en cours (via la session multimédia active).
- Piles de widgets (« Smart Stack ») : plusieurs widgets superposés,
  défilement vertical.
- Prise en charge des widgets Android tiers via `AppWidgetHost`, affichés dans
  un cadre arrondi façon iOS.
- Galerie d'ajout de widgets avec aperçu et choix de la taille.

### 6.5 Bibliothèque d'apps

- Dernière page à droite.
- Catégories automatiques affichées en carrés de 4 icônes
  (3 grandes + 1 mini-grille des suivantes).
- Catégorie « Suggestions » (apps les plus utilisées selon `UsageStatsManager`)
  et « Ajouts récents ».
- Barre de recherche en haut ; glisser vers le bas affiche la liste alphabétique
  complète avec index latéral A–Z.
- Règles de classement maison pour les apps sans catégorie Android
  (liste de noms de paquets connus, modifiable dans un fichier JSON).

### 6.6 Spotlight (recherche)

- Ouverture par glissement vers le bas sur l'écran d'accueil.
- Clavier ouvert immédiatement, fond flouté.
- Résultats en temps réel, regroupés :
  - applications ;
  - contacts (`ContactsContract`, avec permission) ;
  - raccourcis d'apps ;
  - réglages Android courants (liens directs vers les écrans de réglages) ;
  - calculs simples (« 12*7 » → 84) ;
  - conversions simples (« 10 km en miles ») ;
  - recherche web (ouvre le navigateur par défaut).
- Suggestions Siri remplacées par « Suggestions » : apps probables selon
  l'heure et l'usage (calcul local, aucune donnée envoyée).
- Historique de recherche local, effaçable.

### 6.7 Mode édition (« jiggle mode »)

- Entrée : appui long sur une zone vide ou via le menu contextuel.
- Icônes qui oscillent, badge « − » pour retirer de l'écran d'accueil
  (l'app reste dans la bibliothèque) ou désinstaller (confirmation obligatoire,
  via l'intention système de désinstallation).
- Bouton « + » en haut à gauche pour ajouter des widgets.
- Bouton « OK » en haut à droite pour quitter.
- Glisser une icône au bord de l'écran change de page après un court délai.
- Les icônes se réorganisent en douceur pour faire de la place.

### 6.8 Pastilles de notifications

- Pastille rouge avec le nombre de notifications actives de l'app.
- Mise à jour en temps réel via le service d'écoute des notifications.
- Réglage pour désactiver les pastilles globalement ou par app.

### 6.9 Écran de verrouillage

**Limite importante** : sur Android 10, une app ne peut pas remplacer l'écran de
verrouillage sécurisé d'EMUI. Implémentation attendue :

- Activité plein écran affichée à l'allumage de l'écran
  (`showWhenLocked`, `turnScreenOn`), par-dessus l'écran de verrouillage EMUI.
- Contenu :
  - grande horloge personnalisable (police, couleur, épaisseur) ;
  - date en français au-dessus de l'horloge ;
  - jusqu'à 4 petits widgets sous l'horloge (batterie, météo, prochain
    événement, alarme suivante) ;
  - notifications empilées en bas, dépliables d'un geste ;
  - lecteur multimédia si une musique est en cours ;
  - boutons lampe torche et appareil photo en bas, activés par appui long.
- Balayage vers le haut :
  - si l'appareil n'est pas sécurisé : déverrouillage direct ;
  - sinon : appel à `requestDismissKeyguard` pour faire apparaître la saisie
    PIN / empreinte d'EMUI, puis retour à l'écran d'accueil.
- Plusieurs écrans de verrouillage enregistrés, choix par balayage latéral
  (comme iOS).
- Option pour désactiver complètement ce module.
- Ne jamais stocker ni intercepter le code PIN de l'utilisateur.

### 6.10 Centre de contrôle

- Ouverture : glissement vers le bas depuis le coin supérieur droit
  (zone tactile d'overlay fine, réglable).
- Fond flouté, tuiles arrondies.
- Tuiles et comportement :
  - Mode avion, Wi-Fi, données mobiles : ouvrent le panneau système
    correspondant (`Settings.Panel`), car une app ne peut pas les basculer
    directement sur Android 10 ;
  - Bluetooth : bascule directe ;
  - lampe torche : bascule directe, appui long pour l'intensité si supportée ;
  - luminosité : curseur vertical direct ;
  - volume : curseur vertical direct (flux multimédia) ;
  - rotation : verrouillage direct ;
  - ne pas déranger : bascule directe ;
  - minuteur, calculatrice, appareil photo, enregistrement d'écran :
    raccourcis vers les apps correspondantes ;
  - lecteur multimédia : titre, artiste, pochette, lecture / pause /
    suivant / précédent, curseur de progression.
- Disposition des tuiles personnalisable (ajout, retrait, ordre).
- Fermeture par glissement vers le haut ou appui en dehors.

### 6.11 Centre de notifications

- Ouverture : glissement vers le bas depuis le haut gauche ou le centre.
- Notifications groupées par app, empilées, dépliables.
- Actions : ouvrir, répondre (si la notification propose une réponse directe),
  balayer pour effacer, bouton « Effacer tout ».
- Notifications récentes en haut, plus anciennes en dessous
  (« Centre de notifications » / « Précédemment »).
- Affichage des actions natives de chaque notification.
- Respect des notifications marquées comme sensibles ou masquées sur l'écran de
  verrouillage.

**Risque à vérifier sur l'appareil** : le glissement depuis le haut de l'écran
est aussi capté par EMUI pour son propre volet de notifications. Prévoir :
- une zone de déclenchement légèrement sous la barre d'état ;
- une option pour utiliser un geste alternatif (double appui sur la barre d'état
  simulée, ou glissement depuis le bord gauche).

### 6.12 Barre d'état

- Sur l'écran d'accueil : barre d'état simulée façon iOS (heure à gauche,
  réseau / Wi-Fi / batterie à droite), la barre EMUI étant masquée par le mode
  plein écran du launcher.
- Dans les autres apps : la barre EMUI reste visible ; tester si un overlay peut
  la recouvrir proprement sur le P30, et proposer cette option seulement si le
  rendu est fiable.
- Icône de batterie façon iOS avec pourcentage intégré (option).

### 6.13 Dynamic Island simulée

- Pastille noire autour de l'encoche en goutte d'eau du P30
  (position et taille calibrables dans les réglages).
- Overlay toujours au-dessus, ne bloquant pas les appuis en dehors de la pastille.
- États :
  - repos : petite pastille ou invisible (réglable) ;
  - musique : pochette à gauche, égaliseur animé à droite ;
  - minuteur / chronomètre : temps restant ;
  - appel en cours : durée, bouton raccrocher ;
  - charge : animation de batterie au branchement ;
  - notification entrante : expansion brève avec l'icône et le titre.
- Appui : ouvre l'app concernée. Appui long : vue étendue avec commandes.
- Transitions à ressort entre états, sans saut visuel.
- Masquée automatiquement en plein écran (vidéo, jeux) et en mode paysage.

### 6.14 Barre d'accueil et gestes

- Recommandation : garder la navigation par gestes d'EMUI (fiable, gérée par le
  système) et ajouter une barre d'accueil visuelle façon iOS en overlay.
- Gestes attendus :
  - glisser vers le haut depuis le bas : accueil ;
  - glisser vers le haut et maintenir : multitâche ;
  - glisser horizontalement sur la barre : passer à l'app précédente / suivante
    (si réalisable de façon fiable, sinon le documenter comme limite) ;
  - retour : glissement depuis le bord gauche (géré par EMUI).
- Si l'utilisateur est en navigation à 3 boutons : la barre d'accueil n'est pas
  affichée et rien ne doit casser.

### 6.15 Multitâche

- Vue en cartes façon iOS, défilement horizontal, glisser une carte vers le haut
  pour la fermer.
- **Limite** : Android 10 ne fournit pas les captures des apps récentes aux apps
  tierces. Proposer :
  - cartes avec l'icône et la couleur dominante de l'app plutôt qu'une capture ;
  - ou bascule vers l'écran multitâche d'EMUI (réglage).
- Fermer une carte : retire l'app de la liste ; ne pas promettre de tuer l'app
  si le système ne le permet pas.

### 6.16 Fonds d'écran et thème

- Fonds d'écran originaux fournis (au moins 10, générés ou libres de droits,
  en résolution 2340 × 1080 minimum), versions clair / sombre.
- Choix d'une photo personnelle.
- Fond d'écran séparé pour l'accueil et le verrouillage.
- Effet de profondeur léger (parallaxe au gyroscope, désactivable).
- Assombrissement automatique en mode sombre.
- Couleur d'accent dérivée du fond d'écran (`WallpaperManager.getWallpaperColors`).

### 6.17 Haptique et sons

- Retours haptiques courts sur : appui long, entrée en mode édition, bascules du
  centre de contrôle, verrouillage.
- Sons d'interface originaux (verrouillage, clavier optionnel), désactivables.

---

## 7. Premier lancement (onboarding)

Parcours guidé en français, une permission par écran, avec :
- une phrase qui explique pourquoi la permission est nécessaire ;
- un bouton qui ouvre directement le bon écran de réglage ;
- une vérification au retour (coche verte si accordée) ;
- la possibilité de passer une étape (le module concerné est alors désactivé).

Ordre proposé :
1. Définir comme écran d'accueil par défaut.
2. Accès aux notifications.
3. Affichage par-dessus les autres apps.
4. Service d'accessibilité (gestes, verrouillage, centre de contrôle).
5. Modification des paramètres système (luminosité, rotation).
6. Accès à l'utilisation des apps (suggestions, multitâche).
7. Accès « Ne pas déranger ».
8. Contacts, calendrier, position approximative (facultatifs).
9. Réglages EMUI de batterie (section 9).
10. Choix du fond d'écran, du thème et de la disposition de départ
    (importer la disposition EMUI actuelle si possible, sinon disposition par défaut).

---

## 8. Réglages de l'application

Accessibles par une icône « Réglages iOS Launcher » (nom à choisir, sans
marque Apple) et par appui long sur l'écran d'accueil.

- Disposition : taille de la grille, taille des icônes, noms sous les icônes.
- Icônes : pack d'icônes, masque squircle forcé ou non.
- Modules : activer / désactiver indépendamment écran de verrouillage, centre de
  contrôle, centre de notifications, Dynamic Island, barre d'accueil, multitâche.
- Gestes : taille et position des zones de déclenchement, sensibilité.
- Dynamic Island : position, taille, états affichés.
- Apparence : clair / sombre / automatique, intensité du flou, animations
  réduites.
- Confidentialité : effacer l'historique de recherche, suggestions on/off.
- Sauvegarde : exporter / importer la configuration complète (fichier JSON).
- Diagnostic : état de chaque permission, état des services, journal des
  erreurs exportable.
- **« Revenir à EMUI »** : désactive tous les overlays et services, puis ouvre le
  choix de l'écran d'accueil par défaut pour remettre celui d'EMUI.

---

## 9. Spécificités EMUI (critique)

EMUI ferme les apps en arrière-plan sans prévenir. Sans les réglages ci-dessous,
gestes, Dynamic Island et centre de contrôle cesseront de répondre.

L'onboarding doit guider pas à pas, avec captures ou schémas, vers :
- Paramètres → Batterie → Lancement d'applications → désactiver la gestion
  automatique pour l'app et autoriser le lancement auto, le lancement secondaire
  et l'exécution en arrière-plan ;
- exclusion de l'optimisation de batterie
  (`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`) ;
- verrouillage de l'app dans l'écran multitâche d'EMUI (cadenas).

Côté code :
- service de premier plan léger avec notification discrète pour maintenir les
  overlays ;
- reconnexion automatique du `NotificationListenerService`
  (`requestRebind`) s'il est coupé ;
- détection au démarrage d'un service tué et message clair à l'utilisateur ;
- tester le comportement après redémarrage du téléphone (`BOOT_COMPLETED`).

---

## 10. Performance

- 60 images/s stables sur l'écran d'accueil, le défilement des pages et
  l'ouverture des dossiers.
- Démarrage à froid du launcher : moins de 800 ms.
- Retour à l'accueil (geste) : réponse visuelle en moins de 100 ms.
- Mémoire : moins de 150 Mo en usage normal.
- Consommation batterie : impact inférieur à 3 % par jour, mesuré dans les
  statistiques EMUI.
- Icônes et flous mis en cache, jamais recalculés à chaque image.
- Aucun appel réseau en boucle ; météo rafraîchie au plus toutes les 30 minutes.
- Utiliser les Baseline Profiles pour Compose si possible.

---

## 11. Accessibilité

- Toutes les icônes et boutons ont une description pour TalkBack.
- Respect de la taille de police système.
- Option « Réduire les animations ».
- Contrastes suffisants en mode clair comme en mode sombre.
- Zones tactiles d'au moins 48 dp.

---

## 12. Confidentialité et sécurité

- Aucune donnée personnelle envoyée vers un serveur. Seul appel réseau prévu :
  la météo, avec une position arrondie.
- Pas de bibliothèque d'analytics ni de publicité.
- Le contenu des notifications reste en mémoire et n'est jamais écrit sur disque
  au-delà de ce qui est nécessaire.
- Le service d'accessibilité ne lit que ce qui est nécessaire aux gestes ;
  il ne lit pas le contenu des écrans des autres apps.
- Ne jamais intercepter, stocker ou afficher un code PIN, mot de passe ou
  contenu d'un champ sécurisé.
- Clé de signature de l'APK stockée dans les secrets GitHub, jamais dans le dépôt.

---

## 13. Aspects légaux

- Nom de l'app sans « iPhone », « iOS » ni « Apple ».
- Aucun élément graphique, sonore ou typographique protégé d'Apple.
- Pack d'icônes et fonds d'écran originaux ou sous licence libre, licences
  listées dans un fichier `LICENCES.md`.
- Usage personnel : pas de publication sur un store.

---

## 14. Tests

- Tests unitaires : logique de grille, placement des icônes, dossiers,
  catégories, calculatrice de Spotlight, conversion de la disposition.
- Tests d'interface Compose : mode édition, ouverture des dossiers,
  recherche, réglages.
- Tests sur émulateur Android 10 (API 29) en CI.
- Liste de vérification manuelle à cocher sur le vrai P30
  (`docs/TESTS-P30.md`), avec pour chaque fonction : attendu, résultat, capture.
- Cas limites à tester :
  - 200 apps installées ;
  - installation / désinstallation pendant le mode édition ;
  - rotation de l'écran ;
  - redémarrage du téléphone ;
  - changement de langue ;
  - permissions retirées en cours d'usage ;
  - passage navigation gestes ↔ 3 boutons ;
  - batterie faible et mode économie d'énergie EMUI.

---

## 15. Compilation et livraison

- Compilation via GitHub Actions à chaque push :
  - lint (ktlint + Android Lint) ;
  - tests unitaires ;
  - APK de débogage en artefact téléchargeable ;
  - APK de version signé sur les tags `v*`.
- Donner à chaque étape le lien de téléchargement de l'APK.
- Numérotation de version : `MAJEUR.MINEUR.CORRECTIF`.
- Rien ne doit être compilé ni installé sur ma machine locale.

---

## 16. Étapes et critères d'acceptation

Livrer un APK testable à la fin de chaque étape. Ne passer à l'étape suivante
qu'une fois les critères de la précédente remplis.

### Étape 1 — Launcher de base
- L'app peut être définie comme écran d'accueil.
- Grille, dock, pages, points de pagination, noms d'apps.
- Ouverture des apps, appui long avec menu contextuel.
- Disposition sauvegardée et restaurée après redémarrage.

### Étape 2 — Organisation
- Mode édition complet (déplacer, retirer, désinstaller).
- Dossiers.
- Bibliothèque d'apps.
- Spotlight.
- Pastilles de notifications.

### Étape 3 — Widgets et apparence
- Widgets maison et widgets tiers.
- Piles de widgets.
- Fonds d'écran, thème clair / sombre, pack d'icônes.

### Étape 4 — Centre de contrôle et notifications
- Centre de contrôle avec toutes les tuiles listées.
- Centre de notifications avec actions et réponse directe.
- Onboarding des permissions et réglages EMUI.

### Étape 5 — Écran de verrouillage
- Affichage à l'allumage, horloge, widgets, notifications.
- Déverrouillage sécurisé via EMUI fonctionnel.

### Étape 6 — Dynamic Island, gestes et multitâche
- Dynamic Island avec tous ses états.
- Barre d'accueil et gestes.
- Vue multitâche.

### Étape 7 — Finitions
- Performance conforme à la section 10.
- Accessibilité conforme à la section 11.
- Réglages complets, export / import de configuration.
- Liste de tests P30 entièrement cochée.

---

## 17. Suivi du travail

Tenir à jour à la racine :

- `PROGRESS.md` :
  - étape en cours ;
  - fait / à faire / bloqué ;
  - décisions prises (numérotées D1, D2…) avec leur justification ;
  - limites rencontrées et contournements.
- `docs/LIMITES.md` : tout ce qui ne peut pas être fait sans root sur
  Android 10 / EMUI, expliqué simplement.
- `docs/TESTS-P30.md` : liste de vérification manuelle.
- `CHANGELOG.md` : changements par version.

Faire un commit après chaque avancée significative, avec un message clair en
français.

---

## 18. Limites connues à assumer (ne pas promettre l'impossible)

1. L'écran de verrouillage sécurisé d'EMUI ne peut pas être remplacé : notre
   écran s'affiche par-dessus.
2. Wi-Fi, données mobiles et mode avion ne peuvent pas être basculés
   directement par une app sur Android 10 : passage par les panneaux système.
3. Les captures des apps récentes ne sont pas accessibles : cartes simplifiées.
4. Le volet de notifications d'EMUI peut entrer en conflit avec nos gestes du
   haut de l'écran.
5. La barre d'état EMUI reste visible dans les autres apps, sauf si l'overlay
   s'avère fiable.
6. EMUI peut couper les services malgré les réglages : prévoir la détection et
   la relance.

Si une autre limite apparaît en cours de route, la documenter dans
`docs/LIMITES.md` et me proposer la meilleure alternative plutôt que d'abandonner
la fonction en silence.

---

## 19. Façon de travailler

- Travailler en autonomie ; ne me poser une question que si un choix est
  vraiment bloquant ou ambigu.
- Avant chaque étape, annoncer en 3 lignes ce qui va être fait.
- Après chaque étape, résumer en 5 lignes maximum : ce qui marche, ce qui reste,
  le lien de l'APK.
- Ne jamais présenter une fonction comme terminée si elle n'a pas été compilée
  et au minimum testée sur émulateur.
- Distinguer clairement « testé sur émulateur » et « testé sur le P30 ».
- Si un choix technique a des inconvénients, les dire franchement et proposer
  une alternative.

---

## 20. Avant de commencer

1. Vérifier rapidement les launchers « style iOS » existants (fonctions,
   limites, avis) et en tirer ce qui est réutilisable comme idée, sans copier
   de code ni de ressources.
2. Me présenter en 10 lignes maximum :
   - l'architecture retenue ;
   - les 3 principaux risques techniques ;
   - la durée estimée de chaque étape.
3. Démarrer l'étape 1 sans attendre ma validation, sauf si un risque majeur
   remet en cause le projet.
