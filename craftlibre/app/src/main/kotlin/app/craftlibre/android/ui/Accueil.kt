package app.craftlibre.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.craftlibre.android.*
import app.craftlibre.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun EcranAccueil(vues: List<Vue>, onCreer: () -> Unit, onOuvrir: (String) -> Unit, onAide: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        BarreHaut("CraftLibre") { BoutonIcone("engrenage", "Aide et réglages", onAide) }
        if (vues.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                Icone("telephone", 120.dp)
                Spacer(Modifier.height(28.dp))
                Text("Ton téléphone devient le serveur", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Text("Choisis une version, ajoute des mods, donne l'adresse à tes amis.", color = C.discret, fontSize = 16.sp, lineHeight = 23.sp, textAlign = TextAlign.Center)
            }
        } else LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            items(vues, key = { it.s.id }) { v -> CarteServeur(v) { onOuvrir(v.s.id) } }
        }
        Bouton("Nouveau serveur", onCreer, Modifier.fillMaxWidth().padding(16.dp), icone = "pioche")
    }
}

@Composable
private fun CarteServeur(v: Vue, onOuvrir: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().relief(C.pierre).clickable(onClick = onOuvrir)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp).background(C.creux), contentAlignment = Alignment.Center) { Icone(v.s.loader.icone(), 48.dp) }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(v.s.nom, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${v.s.loader.nom} ${v.s.version}", color = C.discret, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                if (v.travail == null) Row(verticalAlignment = Alignment.CenterVertically) {
                    Voyant(v.etat)
                    if (v.joueurs.isNotEmpty()) Text("   ${v.joueurs.size} joueur" + if (v.joueurs.size > 1) "s" else "", fontSize = 14.sp)
                }
            }
            if (v.travail == null) {
                if (v.tourne) BoutonIcone("arreter", "Arrêter", { Gestionnaire.arreter(v.s.id) }, taille = 56.dp)
                else BoutonIcone("demarrer", "Démarrer", { Gestionnaire.demarrer(v.s.id) }, taille = 56.dp)
            }
        }
        v.travail?.let { Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) { Aide(it.texte); Spacer(Modifier.height(8.dp)); BarreProgres(it.fraction) } }
        val adresse = (v.tunnel as? EtatTunnel.Ouvert)?.adresse
        if (v.tourne && adresse != null) Row(
            Modifier.fillMaxWidth().background(C.creux).clickable(onClickLabel = "Copier l'adresse") { ctx.copier(adresse) }.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icone(if (v.s.acces == Acces.WIFI) "telephone" else "planete", 20.dp)
            Text(adresse, Modifier.weight(1f).padding(horizontal = 10.dp), fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = C.herbeVive, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icone("copier", 20.dp)
        }
        if (v.erreur != null) Text(v.erreur, Modifier.fillMaxWidth().background(Color(0xFF43241F)).padding(14.dp), fontSize = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

// ---- Création -----------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EcranCreation(onRetour: () -> Unit, onCree: (String) -> Unit) {
    val ctx = LocalContext.current
    var nom by rememberSaveable { mutableStateOf("") }
    var loaderId by rememberSaveable { mutableStateOf(Loader.PAPER.id) }
    val loader = Loader.parId(loaderId)
    var versions by remember { mutableStateOf<List<String>?>(null) }
    var panne by remember { mutableStateOf<String?>(null) }
    var version by rememberSaveable { mutableStateOf<String?>(null) }
    var essai by remember { mutableIntStateOf(0) }
    var choixVersion by remember { mutableStateOf(false) }
    var ram by rememberSaveable { mutableIntStateOf(0) }
    var acces by rememberSaveable { mutableStateOf(Acces.PLAYIT.id) }
    var mode by rememberSaveable { mutableStateOf("survival") }
    var difficulte by rememberSaveable { mutableStateOf("normal") }
    var officiels by rememberSaveable { mutableStateOf(true) }
    var blanche by rememberSaveable { mutableStateOf(false) }
    var plat by rememberSaveable { mutableStateOf(false) }
    var graine by rememberSaveable { mutableStateOf("") }
    var eula by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(loaderId, essai) {
        versions = null; panne = null
        ram = Gestionnaire.ramConseillee(loader)
        try {
            val l = withContext(Dispatchers.IO) { Catalogue.versions(loader) }
            versions = l
            if (version !in l) version = l.firstOrNull()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            panne = Gestionnaire.lisible(e)
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        BarreHaut("Nouveau serveur", onRetour)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Saisie(nom, { nom = it.take(32) }, "Nom du serveur", exemple = "Le village", clavier = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))

            Titre("Loader")
            Loader.entries.chunked(2).forEach { paire ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    paire.forEach { l ->
                        val choisi = l == loader
                        Row(Modifier.weight(1f).fillMaxHeight().relief(if (choisi) C.herbe else C.pierre, choisi).clickable { loaderId = l.id }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icone(l.icone(), 36.dp)
                            Column(Modifier.padding(start = 10.dp)) {
                                Text(l.nom, fontFamily = Pixel, fontSize = 18.sp)
                                Text(l.resume, fontSize = 12.sp, lineHeight = 16.sp, color = if (choisi) Color.White else C.discret)
                            }
                        }
                    }
                    if (paire.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            Titre("Version de Minecraft")
            if (panne != null) Encart(panne!!, "nuage") { Bouton("Réessayer", { essai++ }, couleur = C.pierreClaire) }
            else Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).relief(C.pierre).clickable(enabled = versions != null) { choixVersion = true }.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (versions == null) "Recherche des versions…" else version ?: "Aucune version", Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
                Text("Changer", color = C.herbeVive, fontSize = 15.sp)
            }

            version?.let { v ->
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    val depuis = Compatibilite.depuis(loader)
                    Icone(if (depuis != null) "tetes" else "cadenas", 26.dp)
                    Aide(
                        when (depuis) {
                            null -> "Seuls les joueurs en Java $v pourront entrer. Pour ouvrir à toutes les versions, choisis Paper ou Purpur."
                            "1.8" -> "Toutes les versions de Minecraft Java pourront entrer, de la 1.8 à la plus récente."
                            else -> "Les jeux Java à partir de la $depuis pourront entrer. Pour ouvrir aussi aux plus anciens, choisis Paper ou Purpur."
                        },
                        Modifier.padding(start = 12.dp), if (depuis == "1.8") C.herbeVive else C.or,
                    )
                }
            }

            version?.takeIf { Passerelle.possible(loader, it) }?.let {
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icone("telephone", 26.dp)
                    Aide("Switch, consoles et mobiles aussi : le serveur leur apparaît comme un monde local sur le même Wi-Fi.", Modifier.padding(start = 12.dp), C.herbeVive)
                }
            }

            Titre("Adresse du serveur")
            ChoixAcces(Acces.parId(acces)) { acces = it.id }

            Titre("Partie")
            Choix(listOf("survival" to "Survie", "creative" to "Créatif", "adventure" to "Aventure"), mode, { mode = it })
            Spacer(Modifier.height(8.dp))
            Choix(listOf("peaceful" to "Paisible", "easy" to "Facile", "normal" to "Normal", "hard" to "Difficile"), difficulte, { difficulte = it })
            Spacer(Modifier.height(6.dp))
            Interrupteur("Monde plat", null, plat, { plat = it })
            Saisie(graine, { graine = it.take(60) }, "Graine du monde (facultatif)")

            Titre("Qui peut entrer")
            Interrupteur("Comptes officiels seulement", "Vérifie chaque pseudo auprès de Microsoft. Sans ça, n'importe qui peut prendre ton pseudo.", officiels, { officiels = it })
            Interrupteur("Liste d'invités", "Seuls les pseudos que tu ajoutes pourront entrer.", blanche, { blanche = it })

            Titre("Mémoire", valeur = go(ram))
            ReglageRam(ram) { ram = it }

            Spacer(Modifier.height(18.dp))
            Interrupteur("J'accepte le contrat de Minecraft", "Mojang l'exige pour tout serveur.", eula, { eula = it })
            TextButton({ ctx.ouvrirLien("https://aka.ms/MinecraftEULA") }) { Text("Lire le contrat", color = C.lapis) }
            Spacer(Modifier.height(12.dp))
        }
        Bouton(
            if (eula) "Construire le serveur" else "Accepte le contrat pour continuer",
            {
                onCree(Gestionnaire.creer(nom, loader, version!!, ram, Acces.parId(acces), Depart(mode, difficulte, officiels, graine.trim(), plat, 10, blanche)))
            },
            Modifier.fillMaxWidth().padding(16.dp), icone = if (eula) "enclume" else null, actif = eula && version != null && versions != null,
        )
    }

    if (choixVersion) Feuille({ choixVersion = false }) {
        Text("Version de Minecraft", style = MaterialTheme.typography.titleLarge)
        Aide(if (Compatibilite.possible(loader)) "Tes amis pourront venir avec une autre version. Celle-ci fixe les blocs et objets du monde." else "Tes amis doivent avoir la même version que le serveur.", Modifier.padding(vertical = 8.dp))
        LazyColumn(Modifier.heightIn(max = 480.dp)) {
            items(versions.orEmpty().groupBy { famille(it) }.toList(), key = { it.first }) { (f, l) ->
                Text(f, Modifier.padding(top = 14.dp, bottom = 8.dp), color = C.discret, fontSize = 15.sp)
                Choix(l.map { it to it }, version, { version = it; choixVersion = false })
            }
        }
    }
}

private fun famille(v: String) = v.split('.').take(2).joinToString(".")

@Composable
fun ReglageRam(ram: Int, onRam: (Int) -> Unit) {
    val max = Gestionnaire.ramMaxMo.coerceAtLeast(1024)
    Slider(
        ram.toFloat(), { onRam((it / 256).roundToInt() * 256) }, valueRange = 768f..max.toFloat(), steps = ((max - 768) / 256 - 1).coerceAtLeast(0),
        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = C.herbe, inactiveTrackColor = C.creux, activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
    )
    Aide("Le téléphone a ${go((Gestionnaire.ramTotaleMo + 511) / 512 * 512)}. Trop donner au serveur pousse Android à le couper.")
}

@Composable
fun ChoixAcces(valeur: Acces, onChoix: (Acces) -> Unit) {
    listOf(
        Triple(Acces.PLAYIT, "Adresse à toi, pour toujours", "Du genre village.joinmc.link. Gratuit, il faut lier un compte playit.gg une fois."),
        Triple(Acces.BORE, "Adresse immédiate", "Du genre bore.pub:41234. Sans compte, mais le numéro peut changer."),
        Triple(Acces.WIFI, "Wi-Fi seulement", "Pour jouer à la maison, sans passer par Internet."),
    ).forEach { (a, titre, detail) ->
        val choisi = a == valeur
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).relief(if (choisi) C.herbe else C.pierre, choisi).clickable { onChoix(a) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icone(when (a) { Acces.PLAYIT -> "planete"; Acces.BORE -> "eclair"; Acces.WIFI -> "telephone" }, 36.dp)
            Column(Modifier.padding(start = 12.dp)) {
                Text(titre, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(detail, fontSize = 13.sp, lineHeight = 18.sp, color = if (choisi) Color.White else C.discret)
            }
        }
    }
}
