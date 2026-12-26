package app.craftlibre.android.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.craftlibre.android.*
import app.craftlibre.core.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OngletReglages(v: Vue, onPlayit: () -> Unit) {
    val id = v.s.id
    var tour by remember { mutableIntStateOf(0) }
    fun lire(cle: String, defaut: String) = tour.let { Gestionnaire.reglage(id, cle)?.ifEmpty { null } ?: defaut }
    fun ecrire(cle: String, valeur: String) { Gestionnaire.regler(id, cle, valeur); tour++ }
    var question by remember { mutableStateOf<Pair<Pair<String, String>, () -> Unit>?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        if (v.tourne) Encart("Ces réglages s'appliquent au prochain redémarrage. Pour changer la partie en direct, passe par Commandes.", "horloge", C.pierre)

        Titre("Adresse")
        ChoixAcces(v.s.acces) { a -> if (a != v.s.acces) Gestionnaire.changerAcces(id, a); if (a == Acces.PLAYIT && Gestionnaire.clePlayit == null) onPlayit() }

        Titre("Partie")
        var nom by remember(id) { mutableStateOf(v.s.nom) }
        Saisie(nom, { nom = it.take(32); if (nom.isNotBlank()) Gestionnaire.modifier(id) { s -> s.copy(nom = nom.trim()) } }, "Nom du serveur")
        Spacer(Modifier.height(8.dp))
        var motd by remember(id) { mutableStateOf(lire("motd", v.s.nom)) }
        Saisie(motd, { motd = it.take(118); ecrire("motd", motd) }, "Phrase affichée dans la liste du jeu")
        Aide("Mode de jeu", Modifier.padding(top = 14.dp, bottom = 8.dp))
        Choix(listOf("survival" to "Survie", "creative" to "Créatif", "adventure" to "Aventure", "spectator" to "Spectateur"), lire("gamemode", "survival"), { ecrire("gamemode", it) })
        Aide("Difficulté", Modifier.padding(top = 14.dp, bottom = 8.dp))
        Choix(listOf("peaceful" to "Paisible", "easy" to "Facile", "normal" to "Normal", "hard" to "Difficile"), lire("difficulty", "easy"), { ecrire("difficulty", it) })
        Aide("Places", Modifier.padding(top = 14.dp, bottom = 8.dp))
        Choix(listOf(2, 5, 10, 15, 20, 30).map { "$it" to "$it" }, lire("max-players", "10"), { ecrire("max-players", it) })
        Aide("Distance de vue, en tronçons. Plus c'est loin, plus le téléphone chauffe.", Modifier.padding(top = 14.dp, bottom = 8.dp))
        Choix(listOf(4, 5, 6, 7, 8, 10, 12).map { "$it" to "$it" }, lire("view-distance", "7"), { ecrire("view-distance", it); ecrire("simulation-distance", minOf(it.toInt(), 5).toString()) })
        Spacer(Modifier.height(8.dp))
        listOf(
            Triple("pvp", "Combats entre joueurs", "true"), Triple("hardcore", "Extrême : une seule vie", "false"), Triple("allow-flight", "Autoriser le vol (utile avec des mods)", "false"),
            Triple("enable-command-block", "Blocs de commande", "false"), Triple("force-gamemode", "Remettre le mode de jeu à chaque connexion", "false"),
        ).forEach { (cle, titre, defaut) -> Interrupteur(titre, null, lire(cle, defaut) == "true", { ecrire(cle, "$it") }) }

        Titre("Qui peut entrer")
        Interrupteur("Comptes officiels seulement", "Sans ça, n'importe qui peut prendre ton pseudo, chef compris.", lire("online-mode", "true") == "true", { ecrire("online-mode", "$it") })
        Interrupteur("Liste d'invités", "Ajoute les pseudos avec Commandes > Inviter.", lire("white-list", "false") == "true", { ecrire("white-list", "$it"); ecrire("enforce-whitelist", "$it") })

        Titre("Mémoire", valeur = go(v.s.ramMo))
        ReglageRam(v.s.ramMo) { r -> if (r != v.s.ramMo) Gestionnaire.modifier(id) { it.copy(ramMo = r) } }
        Interrupteur("Relancer après un plantage", null, v.s.relanceAuto, { o -> Gestionnaire.modifier(id) { it.copy(relanceAuto = o) } })
        if (!v.tourne) {
            var port by remember(id) { mutableStateOf("${v.s.port}") }
            Saisie(port, { port = it.filter(Char::isDigit).take(5); port.toIntOrNull()?.takeIf { p -> p in 1024..65535 }?.let { p -> Gestionnaire.modifier(id) { it.copy(port = p, adressePublique = "") } } }, "Port sur le téléphone", clavier = KeyboardOptions(keyboardType = KeyboardType.Number))
        }

        Titre("Monde")
        Mondes(v) { t, texte, action -> question = (t to texte) to action }

        Titre("Entretien")
        val libre = !v.tourne && v.travail == null
        if (!libre && v.tourne) Aide("Arrête le serveur pour accéder à ces actions.", Modifier.padding(bottom = 10.dp))
        Bouton("Mettre à jour ${v.s.loader.nom}", { Gestionnaire.mettreAJourLoader(id) }, Modifier.fillMaxWidth(), couleur = C.pierreClaire, actif = libre && v.s.loader != Loader.VANILLA)
        Spacer(Modifier.height(8.dp))
        Bouton("Réparer l'installation", { Gestionnaire.installer(id) }, Modifier.fillMaxWidth(), couleur = C.pierreClaire, actif = libre)
        Spacer(Modifier.height(8.dp))
        Bouton("Supprimer le serveur", { question = ("Supprimer ${v.s.nom} ?" to "Le monde, les mods et les sauvegardes seront effacés du téléphone. Exporte une sauvegarde avant si tu veux la garder.") to { Gestionnaire.supprimer(id) } }, Modifier.fillMaxWidth(), "poubelle", C.redstone, actif = v.travail == null)
        Spacer(Modifier.height(28.dp))
    }
    question?.let { (q, action) -> Confirmer(q.first, q.second, "Oui", { question = null; action() }) { question = null } }
}

@Composable
private fun Mondes(v: Vue, demander: (String, String, () -> Unit) -> Unit) {
    val id = v.s.id
    val libre = v.travail == null
    var tour by remember { mutableIntStateOf(0) }
    val copies = remember(id, libre, tour) { Gestionnaire.sauvegardes(id).liste() }
    var aExporter by remember { mutableStateOf<File?>(null) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val f = aExporter
        if (uri != null && f != null) Gestionnaire.chantier(id, "Export de la sauvegarde") { _, _ -> Gestionnaire.exporter(f, uri) }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) Gestionnaire.chantier(id, "Import du monde") { suivi, _ ->
            val temp = Gestionnaire.temporaire("import-$id.zip")
            try {
                Gestionnaire.copierVers(uri, temp)
                suivi(Avancement("Mise en place du monde"))
                Gestionnaire.sauvegardes(id).restaurer(temp)
            } finally { temp.delete() }
        }
    }
    Bouton("Sauvegarder maintenant", { Gestionnaire.chantier(id, "Sauvegarde") { suivi, _ -> Gestionnaire.sauvegardes(id).creer(Gestionnaire.processus(id), suivi) } }, Modifier.fillMaxWidth(), "disquette", C.pierreClaire, libre)
    v.travail?.let { Spacer(Modifier.height(10.dp)); Aide(it.texte); Spacer(Modifier.height(6.dp)); BarreProgres(it.fraction) }
    v.erreur?.takeIf { !v.tourne || it.contains("monde") }?.let { Spacer(Modifier.height(10.dp)); Aide(it, couleur = C.or) }
    Spacer(Modifier.height(10.dp))
    copies.forEach { c ->
        Column(Modifier.fillMaxWidth().padding(bottom = 8.dp).panneau().padding(12.dp)) {
            Text(SimpleDateFormat("EEEE d MMMM, HH:mm", Locale.FRANCE).format(Date(c.date)).replaceFirstChar { it.uppercase() }, fontSize = 15.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Aide(octets(c.taille), Modifier.weight(1f))
                TextButton({ demander("Revenir à cette sauvegarde ?", "Le monde actuel sera remplacé.") { Gestionnaire.chantier(id, "Retour en arrière") { _, _ -> Gestionnaire.sauvegardes(id).restaurer(c.fichier) } } }, enabled = libre && !v.tourne) { Text("Restaurer") }
                TextButton({ aExporter = c.fichier; exporter.launch("${v.s.nom}-${c.fichier.name}") }, enabled = libre) { Text("Exporter") }
                BoutonIcone("poubelle", "Supprimer la sauvegarde", { demander("Supprimer cette sauvegarde ?", "Elle ne pourra pas être récupérée.") { c.fichier.delete(); tour++ } }, taille = 40.dp)
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Bouton("Importer un monde", { importer.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }, Modifier.weight(1f), couleur = C.pierreClaire, actif = libre && !v.tourne)
        Bouton("Nouveau monde", { demander("Repartir d'un monde neuf ?", "Le monde actuel sera effacé. Les sauvegardes restent.") { Gestionnaire.chantier(id, "Effacement") { _, _ -> Gestionnaire.sauvegardes(id).effacerMonde() } } }, Modifier.weight(1f), couleur = C.pierreClaire, actif = libre && !v.tourne)
    }
}

// ---- playit.gg ----------------------------------------------------------------------------

@Composable
fun EcranPlayit(onRetour: () -> Unit) {
    val ctx = LocalContext.current
    val p by Gestionnaire.playit.collectAsStateWithLifecycle()
    var delier by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        BarreHaut("Adresse permanente", onRetour)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(24.dp))
            Icone("planete", 96.dp)
            Spacer(Modifier.height(24.dp))
            when {
                p.lie -> {
                    Text("Téléphone relié", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(10.dp))
                    Text("Chaque serveur en « adresse à toi » reçoit son adresse au premier démarrage, et la garde.", textAlign = TextAlign.Center, color = C.discret, fontSize = 16.sp, lineHeight = 23.sp)
                    Spacer(Modifier.height(24.dp))
                    Bouton("Terminé", onRetour, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Bouton("Gérer sur playit.gg", { ctx.ouvrirLien("https://playit.gg/account/tunnels") }, Modifier.fillMaxWidth(), couleur = C.pierreClaire)
                    TextButton({ delier = true }, Modifier.padding(top = 8.dp)) { Text("Délier ce téléphone", color = C.redstoneVive) }
                }
                p.code != null -> {
                    Text("Accepte dans ton navigateur", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    Text("Connecte-toi ou crée un compte gratuit sur playit.gg, puis accepte « CraftLibre ». Reviens ici ensuite.", textAlign = TextAlign.Center, color = C.discret, fontSize = 16.sp, lineHeight = 23.sp)
                    Spacer(Modifier.height(22.dp))
                    Bouton("Ouvrir playit.gg", { ctx.ouvrirLien(ApiPlayit.lienLiaison(p.code!!)) }, Modifier.fillMaxWidth(), "planete")
                    TextButton({ ctx.copier(ApiPlayit.lienLiaison(p.code!!), "Lien copié") }) { Text("Copier le lien", color = C.lapis) }
                    Spacer(Modifier.height(14.dp))
                    BarreProgres(-1f)
                    Aide(p.etape.orEmpty(), Modifier.padding(top = 10.dp))
                    TextButton({ Gestionnaire.annulerLiaison() }) { Text("Annuler", color = C.discret) }
                }
                else -> {
                    Text("Une adresse rien qu'à toi", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    Text("Le service gratuit playit.gg fait suivre les joueurs jusqu'à ton téléphone, en Wi-Fi comme en 4G, sans toucher à ta box. La liaison se fait une seule fois.", textAlign = TextAlign.Center, color = C.discret, fontSize = 16.sp, lineHeight = 23.sp)
                    p.erreur?.let { Encart(it, "nuage", modifier = Modifier.padding(top = 18.dp)) }
                    Spacer(Modifier.height(24.dp))
                    Bouton("Relier mon téléphone", { Gestionnaire.lierPlayit() }, Modifier.fillMaxWidth())
                }
            }
        }
    }
    if (delier) Confirmer("Délier ce téléphone ?", "Les adresses permanentes de tes serveurs s'arrêteront.", "Délier", { delier = false; Gestionnaire.delierPlayit() }) { delier = false }
}

// ---- Aide ---------------------------------------------------------------------------------

@Composable
fun EcranAide(onRetour: () -> Unit, onPlayit: () -> Unit) {
    val ctx = LocalContext.current
    val p by Gestionnaire.playit.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        BarreHaut("Aide et réglages", onRetour)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Titre("Garder le serveur allumé")
            Aide("Branche le téléphone, laisse-le à l'air, et autorise CraftLibre à rester actif écran éteint.")
            Spacer(Modifier.height(10.dp))
            Bouton(if (ctx.batterieLibre()) "Batterie : c'est réglé" else "Autoriser en arrière-plan", { ctx.demanderBatterie() }, Modifier.fillMaxWidth(), couleur = C.pierreClaire, actif = !ctx.batterieLibre())
            if (estHuawei) {
                Spacer(Modifier.height(14.dp))
                Aide("Sur Huawei et Honor, il y a un second réglage : dans « Lancement d'applications », passe CraftLibre en gestion manuelle et coche les trois cases.")
                Spacer(Modifier.height(10.dp))
                Bouton("Ouvrir ce réglage", { ctx.ouvrirLancementHuawei() }, Modifier.fillMaxWidth(), couleur = C.pierreClaire)
            }
            Titre("Adresse permanente")
            Aide(if (p.lie) "Ce téléphone est relié à playit.gg." else "Ce téléphone n'est pas encore relié à playit.gg.")
            Spacer(Modifier.height(10.dp))
            Bouton(if (p.lie) "Gérer la liaison" else "Relier à playit.gg", onPlayit, Modifier.fillMaxWidth(), "planete", C.pierreClaire)
            Titre("Bon à savoir")
            listOf(
                "Avec Paper ou Purpur, tes amis en Java entrent avec n'importe quelle version depuis la 1.8. Avec Fabric ou Quilt, à partir de la 1.21.",
                "Switch, consoles et mobiles entrent aussi, avec Paper ou Purpur à partir de la 1.20.5, et avec Fabric ou NeoForge en 26.4. Sur la Switch, le serveur apparaît comme un monde local : il faut le même Wi-Fi que le téléphone.",
                "Si la Switch ne voit rien : vérifie qu'elle n'est pas sur un Wi-Fi « invité », et que Minecraft est à jour des deux côtés. Un mod qui ajoute des blocs ne peut pas marcher sur Switch.",
                "Le premier démarrage est long : le téléphone fabrique le monde. Les suivants sont bien plus rapides.",
                "Avec une adresse publique, tous les joueurs semblent venir du même endroit : bannis par pseudo, jamais par adresse IP.",
                "Paper est le choix le plus fluide pour un téléphone. Forge et NeoForge demandent beaucoup de mémoire.",
            ).forEach { Aide("▪ $it", Modifier.padding(bottom = 10.dp)) }
            Titre("À propos")
            Aide("CraftLibre ${BuildConfig.VERSION_NAME}. Application indépendante, ni approuvée par Mojang ou Microsoft, ni associée à eux. Minecraft est une marque de Mojang Synergies AB.")
            Aide("Composants : OpenJDK (GPL v2 + exception Classpath) compilé par Termux, agent playit.gg (BSD), Geyser modifié et Floodgate (MIT), libdatachannel (MPL 2.0), famille ViaVersion (GPL v3), protocole bore (MIT), police Pixelify Sans (OFL), mods fournis par Modrinth.", Modifier.padding(top = 10.dp))
            Spacer(Modifier.height(28.dp))
        }
    }
}
