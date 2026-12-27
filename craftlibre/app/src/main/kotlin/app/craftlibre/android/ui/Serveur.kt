package app.craftlibre.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.craftlibre.android.*
import app.craftlibre.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Onglet(val nom: String, val icone: String) {
    ACCUEIL("Serveur", "bloc"), COMMANDES("Commandes", "eclair"), CONSOLE("Console", "terminal"), MODS("Mods", "piece"), REGLAGES("Réglages", "engrenage")
}

@Composable
fun EcranServeur(v: Vue, onRetour: () -> Unit, onPlayit: () -> Unit) {
    var onglet by rememberSaveable { mutableStateOf(Onglet.ACCUEIL) }
    Column(Modifier.fillMaxSize().imePadding()) {
        BarreHaut(v.s.nom, onRetour) { if (v.travail == null) Voyant(v.etat) }
        Box(Modifier.weight(1f)) {
            when (onglet) {
                Onglet.ACCUEIL -> OngletAccueil(v, onPlayit)
                Onglet.COMMANDES -> OngletCommandes(v)
                Onglet.CONSOLE -> OngletConsole(v)
                Onglet.MODS -> OngletMods(v)
                Onglet.REGLAGES -> OngletReglages(v, onPlayit)
            }
        }
        Row(Modifier.fillMaxWidth().background(C.pierre)) {
            Onglet.entries.filter { it != Onglet.MODS || v.s.loader.accepteMods }.forEach { o ->
                val choisi = o == onglet
                Column(
                    Modifier.weight(1f).clickable(role = Role.Tab) { onglet = o }.background(if (choisi) C.pierreClaire else Color.Transparent).padding(vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icone(o.icone, 26.dp, Modifier.alpha(if (choisi) 1f else .6f))
                    Text(if (o == Onglet.MODS && v.s.loader.motExtension == "plugin") "Plugins" else o.nom, Modifier.padding(top = 4.dp), fontSize = 11.sp, maxLines = 1, color = if (choisi) C.texte else C.discret)
                }
            }
        }
    }
}

// ---- Serveur ------------------------------------------------------------------------------

@Composable
private fun OngletAccueil(v: Vue, onPlayit: () -> Unit) {
    val ctx = LocalContext.current
    var joueur by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        if (v.erreur != null) Encart(v.erreur, modifier = Modifier.padding(bottom = 14.dp)) {
            if (!v.s.installe) Bouton("Réessayer l'installation", { Gestionnaire.installer(v.s.id) }, couleur = C.pierreClaire)
        }
        if (v.travail != null) {
            Column(Modifier.fillMaxWidth().relief(C.pierre).padding(18.dp)) {
                Text(v.travail.texte, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(14.dp))
                BarreProgres(v.travail.fraction)
                Spacer(Modifier.height(14.dp))
                Aide("Tu peux quitter l'écran, le travail continue.")
                TextButton({ Gestionnaire.annuler(v.s.id) }) { Text("Annuler", color = C.redstoneVive) }
            }
            return@Column
        }

        CarteAdresse(v, onPlayit)
        Spacer(Modifier.height(14.dp))

        if (v.tourne) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Bouton(if (v.etat == Etat.ARRET) "Forcer l'arrêt" else "Arrêter", { Gestionnaire.arreter(v.s.id) }, Modifier.weight(1f), "arreter", C.redstone)
            if (v.etat == Etat.EN_LIGNE) Bouton("Redémarrer", { Gestionnaire.redemarrer(v.s.id) }, Modifier.weight(1f), couleur = C.pierreClaire)
        } else Bouton(if (v.s.installe) "Démarrer" else "Installer", { Gestionnaire.demarrer(v.s.id) }, Modifier.fillMaxWidth(), "demarrer")

        AlertesTelephone()

        if (!ctx.batterieLibre()) {
            Spacer(Modifier.height(14.dp))
            Encart("Android peut couper le serveur quand l'écran s'éteint. Autorise CraftLibre à rester actif.", "horloge", Color(0xFF3B3218)) {
                Bouton("Autoriser", { ctx.demanderBatterie() }, couleur = C.pierreClaire)
            }
        }

        if (v.bedrock) { Spacer(Modifier.height(14.dp)); CarteBedrock(v) }

        Titre("Joueurs", valeur = v.joueurs.size.takeIf { it > 0 }?.toString())
        if (v.joueurs.isEmpty()) Aide(if (v.etat == Etat.EN_LIGNE) "Personne pour l'instant. Envoie l'adresse à tes amis." else "Les joueurs connectés s'afficheront ici.")
        v.joueurs.forEach { j ->
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).relief(C.pierre).clickable { joueur = j }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icone("tetes", 32.dp)
                Text(j, Modifier.weight(1f).padding(start = 12.dp), fontSize = 17.sp)
                Text("Agir", color = C.herbeVive, fontSize = 15.sp)
            }
        }

        Titre("État")
        val depuis = if (v.tourne && v.demarreA > 0) (System.currentTimeMillis() - v.demarreA) / 60_000 else -1
        listOf(
            "Loader" to "${v.s.loader.nom} ${v.s.version}" + if (v.s.loader != Loader.VANILLA && v.s.versionLoader.isNotEmpty()) " (${v.s.versionLoader})" else "",
            "Versions admises" to (Compatibilite.depuis(v.s.loader)?.takeIf { v.s.toutesVersions }?.let { "Java $it et plus, sauf si un mod en impose une" } ?: "Java ${v.s.version} seulement"),
            "Mémoire" to if (v.memoireMo > 0) "${go(v.memoireMo)} utilisés, ${go(v.s.ramMo)} pour le jeu" else "${go(v.s.ramMo)} réservés",
            "En marche depuis" to when { depuis < 0 -> "–"; depuis < 60 -> "$depuis min"; else -> "${depuis / 60} h ${depuis % 60} min" },
        ).forEach { (a, b) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                Text(a, Modifier.width(140.dp), color = C.discret, fontSize = 15.sp)
                Text(b, Modifier.weight(1f), fontSize = 15.sp)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
    joueur?.let { j -> FeuilleJoueur(v, j) { joueur = null } }
}

/** Ce qui fait tomber les joueurs dès qu'on ouvre une autre appli, un jeu par exemple. */
@Composable
private fun AlertesTelephone() {
    val ctx = LocalContext.current
    val gel by Gestionnaire.gel.collectAsStateWithLifecycle()
    var economie by remember { mutableStateOf(ctx.economieActive()) }
    var huaweiFait by remember(gel) { mutableStateOf(Gestionnaire.reglageHuaweiFait) }
    LifecycleResumeEffect(Unit) { economie = ctx.economieActive(); onPauseOrDispose { } }
    if (economie) {
        Spacer(Modifier.height(14.dp))
        Encart("Économie d'énergie activée. Dès que tu ouvres un jeu ou une autre appli, le téléphone coupe le réseau du serveur et tout le monde est déconnecté. Désactive-la pendant que tu joues.", "eclair", Color(0xFF43241F)) {
            Bouton("Ouvrir la batterie", { ctx.ouvrirBatterie() }, couleur = C.pierreClaire)
        }
    }
    if (estHuawei && !huaweiFait) {
        Spacer(Modifier.height(14.dp))
        Encart(
            (if (gel > 0) "Le téléphone a gelé CraftLibre pendant $gel secondes. " else "") +
                "Pour que le serveur survive quand tu ouvres un jeu : dans « Lancement d'application », décoche CraftLibre, puis laisse les trois cases cochées.",
            "horloge", Color(0xFF3B3218),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Bouton("Ouvrir ce réglage", { ctx.ouvrirLancementHuawei() }, Modifier.weight(1f), couleur = C.pierreClaire)
                Bouton("C'est fait", { Gestionnaire.reglageHuaweiFait = true; Gestionnaire.gel.value = 0; huaweiFait = true }, Modifier.weight(1f), couleur = C.pierreClaire)
            }
        }
    } else if (gel > 0) {
        Spacer(Modifier.height(14.dp))
        Encart("Le téléphone a gelé CraftLibre pendant $gel secondes : les joueurs ont pu être déconnectés. Vérifie l'économie d'énergie et le réglage de batterie de CraftLibre.", "horloge", Color(0xFF3B3218)) {
            Bouton("Compris", { Gestionnaire.gel.value = 0 }, couleur = C.pierreClaire)
        }
    }
}

@Composable
private fun CarteAdresse(v: Vue, onPlayit: () -> Unit) {
    val ctx = LocalContext.current
    val portee = rememberCoroutineScope()
    var essai by remember(v.s.id, v.tunnel) { mutableStateOf<Pair<Boolean, String>?>(null) }
    var enTest by remember { mutableStateOf(false) }
    val t = v.tunnel
    Column(Modifier.fillMaxWidth().relief(C.pierre).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icone(if (v.s.acces == Acces.WIFI) "telephone" else "planete", 22.dp)
            Text(when (v.s.acces) { Acces.PLAYIT -> "Adresse permanente"; Acces.BORE -> "Adresse immédiate"; Acces.WIFI -> "Adresse Wi-Fi" }, Modifier.padding(start = 10.dp), color = C.discret, fontSize = 14.sp)
        }
        Spacer(Modifier.height(10.dp))
        when (t) {
            is EtatTunnel.Ouvert -> {
                Text(t.adresse, Modifier.fillMaxWidth().clickable { ctx.copier(t.adresse) }, fontWeight = FontWeight.Bold, fontSize = if (t.adresse.length > 24) 20.sp else 25.sp, color = C.herbeVive, lineHeight = 30.sp)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Bouton("Copier", { ctx.copier(t.adresse) }, Modifier.weight(1f), "copier", C.pierreClaire)
                    Bouton("Envoyer", { ctx.partager("Rejoins-moi sur Minecraft Java ${v.s.version} : ${t.adresse}") }, Modifier.weight(1f), "lettre", C.pierreClaire)
                }
                if (v.etat == Etat.EN_LIGNE && v.s.acces != Acces.WIFI) TextButton({
                    enTest = true; essai = null
                    portee.launch {
                        essai = withContext(Dispatchers.IO) {
                            runCatching { Ping.interroger(t.adresse) }.fold({ true to "Joignable depuis Internet (${it.delaiMs} ms)." }, { false to "Pas encore joignable. Attends une minute et réessaie." })
                        }
                        enTest = false
                    }
                }, enabled = !enTest) { Text(if (enTest) "Test en cours…" else "Vérifier qu'elle marche", color = C.lapis) }
                essai?.let { (ok, texte) -> Aide(texte, couleur = if (ok) C.herbeVive else C.or) }
                if (v.etat == Etat.EN_LIGNE) {
                    // Passer par Internet pour revenir au même téléphone ralentit et casse dès que le tunnel hésite.
                    val ici = if (v.s.port == 25565) "localhost" else "localhost:${v.s.port}"
                    Text("Pour jouer sur ce téléphone (PojavLauncher) : $ici", Modifier.fillMaxWidth().clickable { ctx.copier(ici) }.padding(top = 10.dp), fontSize = 15.sp, lineHeight = 21.sp)
                }
                if (v.etat == Etat.DEMARRAGE) Aide("Le serveur finit de démarrer : attends « En ligne » avant de rejoindre.", Modifier.padding(top = 8.dp))
            }
            is EtatTunnel.Connexion -> { Text("Ouverture de l'adresse…", fontSize = 17.sp); Spacer(Modifier.height(10.dp)); BarreProgres(-1f) }
            is EtatTunnel.Ferme -> {
                if (v.s.adressePublique.isNotEmpty()) Text(v.s.adressePublique, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = C.discret)
                Aide("L'adresse s'ouvre quand le serveur démarre.")
            }
            is EtatTunnel.Erreur -> Text(t.message, color = C.or, fontSize = 15.sp)
            is EtatTunnel.AFaire -> {
                Text(t.message, fontSize = 15.sp, lineHeight = 21.sp)
                Spacer(Modifier.height(12.dp))
                if (t.lien == null) Bouton("Relier à playit.gg", onPlayit, Modifier.fillMaxWidth(), "planete")
                else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Bouton("Ouvrir playit.gg", { ctx.ouvrirLien(t.lien!!) }, Modifier.weight(1f), couleur = C.pierreClaire)
                    Bouton("Réessayer", { Gestionnaire.reessayerTunnel(v.s.id) }, Modifier.weight(1f), couleur = C.pierreClaire)
                }
            }
        }
    }
}

/** Comment entrer depuis une Switch, une console, un mobile ou Minecraft pour Windows. */
@Composable
private fun CarteBedrock(v: Vue) {
    val ctx = LocalContext.current
    val port = Passerelle.ports(v.s.port).jeu
    Column(Modifier.fillMaxWidth().relief(C.pierre).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icone("telephone", 22.dp)
            Text("Switch, consoles et mobiles", Modifier.padding(start = 10.dp), color = C.discret, fontSize = 14.sp)
        }
        Spacer(Modifier.height(10.dp))
        when {
            v.etat != Etat.EN_LIGNE -> Aide("Démarre le serveur : il apparaîtra comme un monde local sur la Switch et les consoles du même Wi-Fi.")
            v.mondeLocal -> Text("Sur le même Wi-Fi, ouvre Minecraft puis Jouer : « ${v.s.nom} » apparaît avec les parties du réseau local.", fontSize = 15.sp, lineHeight = 21.sp)
            else -> Aide("Un autre serveur occupe déjà la place de monde local. Arrête-le puis redémarre celui-ci pour le voir sur la Switch.", couleur = C.or)
        }
        if (v.etat == Etat.EN_LIGNE) {
            Spacer(Modifier.height(10.dp))
            Gestionnaire.ipLocale()?.let { Aide("Mobile ou Windows à la maison : serveur $it, port $port.") }
            when {
                v.s.adresseBedrock.isNotEmpty() && v.s.acces == Acces.PLAYIT -> {
                    Aide("Mobile ou Windows ailleurs :", Modifier.padding(top = 8.dp))
                    Text(v.s.adresseBedrock, Modifier.clickable { ctx.copier(v.s.adresseBedrock) }.padding(vertical = 4.dp), fontWeight = FontWeight.Bold, fontSize = 19.sp, color = C.herbeVive)
                    Aide("Port 19132.")
                }
                v.s.acces == Acces.PLAYIT -> Aide(Gestionnaire.erreurBedrock(v.s.id) ?: "L'adresse Internet pour Bedrock se prépare.", Modifier.padding(top = 8.dp))
                else -> Aide("Pour les joueurs Bedrock venant d'Internet, choisis l'adresse permanente dans les réglages.", Modifier.padding(top = 8.dp))
            }
        }
    }
}

@Composable
private fun FeuilleJoueur(v: Vue, joueur: String, onFermer: () -> Unit) {
    var suite by remember { mutableStateOf<Commande?>(null) }
    val noms = listOf("Créatif", "Survie", "Spectateur", "Soigner", "Donner", "Téléporter", "Effet", "Foudre", "Nommer chef", "Retirer chef", "Expulser", "Bannir")
    val commandes = remember(v.s.version) { Commandes.pour(v.s.version, v.s.loader).filter { it.nom in noms }.sortedBy { noms.indexOf(it.nom) } }
    if (suite == null) Feuille(onFermer) {
        Text(joueur, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(14.dp))
        GrilleCommandes(commandes, true) { c ->
            if (c.champs.size == 1 && !c.delicate) { c.composer(mapOf("joueur" to joueur)).forEach { Gestionnaire.processus(v.s.id)?.commande(it) }; onFermer() } else suite = c
        }
    } else FeuilleCommande(v, suite!!, mapOf("joueur" to joueur), onFermer) { lignes -> lignes.forEach { Gestionnaire.processus(v.s.id)?.commande(it) }; onFermer() }
}

// ---- Commandes ----------------------------------------------------------------------------

@Composable
private fun OngletCommandes(v: Vue) {
    val portee = rememberCoroutineScope()
    val toutes = remember(v.s.version, v.s.loader) { Commandes.pour(v.s.version, v.s.loader) }
    var ouverte by remember { mutableStateOf<Commande?>(null) }
    var retour by remember { mutableStateOf<String?>(null) }
    val actif = v.etat == Etat.EN_LIGNE

    fun envoyer(lignes: List<String>) {
        val p = Gestionnaire.processus(v.s.id) ?: return
        portee.launch {
            val avant = p.console.lastOrNull()?.numero ?: 0
            withContext(Dispatchers.IO) { lignes.forEach { p.commande(it) } }
            var reponse: String? = null
            repeat(10) {
                if (reponse == null) { delay(150); reponse = p.console.firstOrNull { it.numero > avant && it.genre != LigneConsole.Genre.COMMANDE }?.let { Journal.message(it.texte) } }
            }
            val r = reponse ?: "Envoyé."
            retour = r
            delay(6_000)
            if (retour == r) retour = null
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            if (!actif) Encart("Démarre le serveur pour utiliser les commandes.", "demarrer", C.pierre)
            Rayon.entries.forEach { r ->
                Titre(r.nom)
                GrilleCommandes(toutes.filter { it.rayon == r }, actif) { c -> if (c.champs.isEmpty() && !c.delicate) envoyer(c.composer(emptyMap())) else ouverte = c }
            }
            Spacer(Modifier.height(90.dp))
        }
        retour?.let {
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp).relief(C.pierreClaire).clickable { retour = null }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icone("terminal", 24.dp)
                Text(it, Modifier.padding(start = 12.dp), fontSize = 14.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    ouverte?.let { c -> FeuilleCommande(v, c, emptyMap(), { ouverte = null }) { l -> ouverte = null; envoyer(l) } }
}

@Composable
private fun GrilleCommandes(commandes: List<Commande>, actif: Boolean, onChoix: (Commande) -> Unit) {
    commandes.chunked(4).forEach { rang ->
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            rang.forEach { c ->
                Column(
                    Modifier.weight(1f).height(92.dp).relief(C.pierre).clickable(enabled = actif, role = Role.Button) { onChoix(c) }.alpha(if (actif) 1f else .45f).padding(horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Icone(c.icone, 36.dp)
                    Text(c.nom, Modifier.padding(top = 8.dp), fontSize = 12.sp, lineHeight = 14.sp, textAlign = TextAlign.Center, maxLines = 2)
                }
            }
            repeat(4 - rang.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeuilleCommande(v: Vue, c: Commande, connus: Map<String, String>, onFermer: () -> Unit, onEnvoyer: (List<String>) -> Unit) {
    // Les nombres partent avec une valeur : le bouton ne reste pas grisé pour une question hors écran.
    val valeurs = remember { mutableStateMapOf<String, String>().apply { if (c.champs.size > 1) c.champs.filterIsInstance<Champ.Nombre>().forEach { put(it.cle, "${it.valeurs.first()}") }; putAll(connus) } }
    val champs = c.champs.filter { it.cle !in connus }
    // Une seule question à choix : toucher la réponse suffit.
    val direct = champs.size == 1 && !c.delicate
    fun poser(cle: String, valeur: String) { valeurs[cle] = valeur; if (direct) onEnvoyer(c.composer(valeurs)) }
    Feuille(onFermer) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) { Icone(c.icone, 32.dp); Text(c.nom, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.titleLarge) }
            champs.forEach { ch ->
                if (ch !is Champ.Texte) Text(ch.nom, Modifier.padding(top = 18.dp, bottom = 10.dp), color = C.discret, fontSize = 15.sp) else Spacer(Modifier.height(14.dp))
                when (ch) {
                    is Champ.Joueur -> {
                        val options = (if (ch.tous) listOf("@a" to "Tout le monde") else emptyList()) + v.joueurs.filter { it != connus["joueur"] }.map { it to it }
                        Choix(options, valeurs[ch.cle], { poser(ch.cle, it) })
                        if (v.joueurs.isEmpty()) Aide("Aucun joueur connecté : écris un pseudo.", Modifier.padding(vertical = 8.dp))
                        var libre by remember { mutableStateOf("") }
                        Saisie(libre, { libre = it.trim().take(17); if (libre.isEmpty()) valeurs.remove(ch.cle) else valeurs[ch.cle] = libre }, "Ou un pseudo", Modifier.padding(top = 8.dp))
                    }
                    is Champ.Choix -> Choix(ch.options, valeurs[ch.cle], { poser(ch.cle, it) })
                    is Champ.Nombre -> Choix(ch.valeurs.map { it.toString() to "$it" }, valeurs[ch.cle], { poser(ch.cle, it) })
                    is Champ.Texte -> Saisie(valeurs[ch.cle].orEmpty(), { valeurs[ch.cle] = if (ch.pseudo) it.trim().take(17) else it.take(200) }, ch.nom, exemple = ch.exemple, clavier = KeyboardOptions(capitalization = if (ch.pseudo) KeyboardCapitalization.None else KeyboardCapitalization.Sentences, autoCorrectEnabled = !ch.pseudo))
                }
            }
            if (c.delicate) Aide("Cette action ne s'annule pas.", Modifier.padding(top = 16.dp), C.or)
        }
        val pret = champs.all { (it is Champ.Texte && it.facultatif) || !valeurs[it.cle].isNullOrBlank() }
        val aDuTexte = champs.any { it is Champ.Texte || it is Champ.Joueur }
        if (!direct || aDuTexte) {
            Spacer(Modifier.height(16.dp))
            Bouton(c.nom, { onEnvoyer(c.composer(champs.associate { it.cle to "" } + valeurs)) }, Modifier.fillMaxWidth(), couleur = if (c.delicate) C.redstone else C.herbe, actif = pret)
        }
    }
}

// ---- Console ------------------------------------------------------------------------------

@OptIn(kotlinx.coroutines.FlowPreview::class)
@Composable
private fun OngletConsole(v: Vue) {
    val ctx = LocalContext.current
    var lignes by remember { mutableStateOf(Gestionnaire.processus(v.s.id)?.console.orEmpty()) }
    LaunchedEffect(v.s.id, v.etat) {
        lignes = Gestionnaire.processus(v.s.id)?.console.orEmpty()
        Gestionnaire.pouls.sample(200).collect { lignes = Gestionnaire.processus(v.s.id)?.console.orEmpty() }
    }
    // On ouvre sur les dernières lignes : c'est là qu'est la réponse.
    val liste = rememberLazyListState((lignes.size - 1).coerceAtLeast(0))
    val enBas by remember { derivedStateOf { liste.layoutInfo.let { i -> (i.visibleItemsInfo.lastOrNull()?.index ?: 0) >= i.totalItemsCount - 3 } } }
    LaunchedEffect(lignes.lastOrNull()?.numero) { if (enBas && lignes.isNotEmpty()) liste.scrollToItem(lignes.size - 1) }
    var texte by remember { mutableStateOf("") }
    fun envoyer() { if (texte.isNotBlank()) { Gestionnaire.processus(v.s.id)?.commande(texte); texte = "" } }

    Column(Modifier.fillMaxSize()) {
        if (lignes.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth().padding(32.dp), Alignment.Center) { Aide("La console se remplit quand le serveur démarre.") }
        else SelectionContainer(Modifier.weight(1f).fillMaxWidth().background(C.creux)) {
            LazyColumn(state = liste, contentPadding = PaddingValues(10.dp)) {
                items(lignes, key = { it.numero }) { l ->
                    Text(
                        l.texte, Modifier.padding(vertical = 1.dp), fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, lineHeight = 16.sp,
                        color = when (l.genre) {
                            LigneConsole.Genre.NORMAL -> Color(0xFFC9D1D8); LigneConsole.Genre.ALERTE -> C.or; LigneConsole.Genre.ERREUR -> C.redstoneVive
                            LigneConsole.Genre.TCHAT -> Color.White; LigneConsole.Genre.COMMANDE -> C.herbeVive; LigneConsole.Genre.APPLI -> C.lapis
                        },
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Saisie(texte, { texte = it }, "Commande", Modifier.weight(1f), "say Bonjour", KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Send), KeyboardActions(onSend = { envoyer() }))
            BoutonIcone("demarrer", "Envoyer", ::envoyer, taille = 54.dp, couleur = C.herbe, actif = v.tourne)
            BoutonIcone("copier", "Copier la console", { ctx.copier(lignes.takeLast(400).joinToString("\n") { it.texte }, "Console copiée") }, taille = 54.dp)
        }
    }
}
