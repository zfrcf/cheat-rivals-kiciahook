package app.craftlibre.android.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.craftlibre.android.*
import app.craftlibre.core.*
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun OngletMods(v: Vue) {
    val mot = v.s.loader.motExtension
    var ajout by rememberSaveable { mutableStateOf(false) }
    var installes by remember { mutableStateOf<List<Extension>>(emptyList()) }
    var version by remember { mutableIntStateOf(0) }
    // Relit le dossier après chaque travail terminé ou chaque action.
    LaunchedEffect(v.travail == null, version) { installes = withContext(Dispatchers.IO) { Gestionnaire.modrinth(v.s).liste() } }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Carreau("Installés (${installes.size})", !ajout, { ajout = false }, Modifier.weight(1f))
            Carreau("Ajouter", ajout, { ajout = true }, Modifier.weight(1f), "piece")
        }
        v.travail?.let { Column(Modifier.padding(16.dp)) { Aide(it.texte); Spacer(Modifier.height(8.dp)); BarreProgres(it.fraction) } }
        if (v.erreur != null && !v.tourne) Encart(v.erreur, modifier = Modifier.padding(16.dp)) { Bouton("Compris", { Gestionnaire.oublierErreur(v.s.id) }, couleur = C.pierreClaire) }
        if (ajout) Recherche(v, installes) else Installes(v, installes, mot, { ajout = true }) { version++ }
    }
}

@Composable
private fun Vignette(url: String?, taille: Dp) {
    if (url == null) Box(Modifier.size(taille).background(C.creux), Alignment.Center) { Icone("piece", taille * .65f) }
    else AsyncImage(url, null, Modifier.size(taille).clip(CoinsPixel(3.dp)).background(C.creux), contentScale = ContentScale.Crop)
}

@Composable
private fun ColumnScope.Installes(v: Vue, liste: List<Extension>, mot: String, onAjouter: () -> Unit, onChange: () -> Unit) {
    var aSupprimer by remember { mutableStateOf<Extension?>(null) }
    val libre = v.travail == null
    val fichier = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) Gestionnaire.chantier(v.s.id, "Copie des fichiers") { _, _ ->
            uris.forEach { u -> Gestionnaire.modrinth(v.s).importer(Gestionnaire.nomDe(u)) { Gestionnaire.copierVers(u, it) } }
        }
    }
    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (v.tourne && liste.isNotEmpty()) item { Encart("Les changements s'appliquent au prochain redémarrage.", "horloge", C.pierre) }
        if (liste.isEmpty()) item {
            Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icone("piece", 72.dp)
                Spacer(Modifier.height(18.dp))
                Text("Aucun $mot pour l'instant", style = MaterialTheme.typography.titleLarge)
                Aide("Les bibliothèques nécessaires s'ajoutent toutes seules.", Modifier.padding(top = 8.dp, bottom = 18.dp))
                Bouton("Chercher un $mot", onAjouter)
            }
        }
        items(liste, key = { it.fichier }) { e ->
            Row(Modifier.fillMaxWidth().relief(C.pierre).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.alpha(if (e.active) 1f else .4f)) { Vignette(e.icone, 44.dp) }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(e.titre, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (e.active) C.texte else C.discret)
                    Text(listOfNotNull(e.version.ifEmpty { null }, if (!e.active) "désactivé" else null, e.requisPar?.let { "pour $it" } ?: octets(e.taille)).joinToString(" · "), fontSize = 13.sp, color = C.discret, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(
                    Modifier.heightIn(min = 48.dp).semantics { contentDescription = if (e.active) "Désactiver ${e.titre}" else "Activer ${e.titre}" }
                        .clickable(enabled = libre, role = Role.Switch) { Gestionnaire.modrinth(v.s).activer(e, !e.active); onChange() },
                    Alignment.Center,
                ) { Levier(e.active) }
                Spacer(Modifier.width(10.dp))
                BoutonIcone("poubelle", "Supprimer", { aSupprimer = e }, taille = 44.dp, actif = libre)
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Bouton("Fichier .jar", { fichier.launch(arrayOf("application/java-archive", "application/octet-stream", "application/zip", "*/*")) }, Modifier.weight(1f), couleur = C.pierreClaire, actif = libre)
        if (liste.any { it.projetId != null }) Bouton("Mettre à jour", {
            Gestionnaire.chantier(v.s.id, "Recherche de mises à jour") { suivi, _ -> Gestionnaire.modrinth(v.s).toutMettreAJour(suivi) }
        }, Modifier.weight(1f), couleur = C.pierreClaire, actif = libre)
    }
    aSupprimer?.let { e ->
        val besoin = liste.filter { it.requisPar == e.titre }
        Confirmer("Supprimer ${e.titre} ?", if (besoin.isEmpty()) "Tu pourras le réinstaller plus tard." else "Ses bibliothèques restent installées : ${besoin.joinToString { it.titre }}.", "Supprimer", { Gestionnaire.modrinth(v.s).supprimer(e); aSupprimer = null; onChange() }) { aSupprimer = null }
    }
}

@Composable
private fun ColumnScope.Recherche(v: Vue, installes: List<Extension>) {
    var texte by rememberSaveable { mutableStateOf("") }
    var resultats by remember { mutableStateOf<List<Projet>?>(null) }
    var panne by remember { mutableStateOf<String?>(null) }
    var fini by remember { mutableStateOf(false) }
    var essai by remember { mutableIntStateOf(0) }
    LaunchedEffect(texte, essai) {
        if (texte.isNotEmpty()) delay(400)
        panne = null; resultats = null
        try {
            resultats = withContext(Dispatchers.IO) { Gestionnaire.modrinth(v.s).chercher(texte) }
            fini = resultats!!.size < 30
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            panne = Gestionnaire.lisible(e)
        }
    }
    val pris = remember(installes) { installes.mapNotNull { it.projetId }.toSet() }
    Saisie(texte, { texte = it }, "Chercher sur Modrinth", Modifier.padding(horizontal = 16.dp).padding(top = 8.dp), clavier = KeyboardOptions(imeAction = ImeAction.Search), actions = KeyboardActions(onSearch = { essai++ }))
    if (panne != null) Encart(panne!!, "nuage", modifier = Modifier.padding(16.dp)) { Bouton("Réessayer", { essai++ }, couleur = C.pierreClaire) }
    else if (resultats == null) Column(Modifier.padding(16.dp)) { BarreProgres(-1f) }
    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val l = resultats.orEmpty()
        if (resultats != null && l.isEmpty()) item { Aide("Rien pour ${v.s.loader.nom} ${v.s.version}. Essaie un autre mot.") }
        items(l, key = { it.id }) { p ->
            Row(Modifier.fillMaxWidth().relief(C.pierre).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Vignette(p.icone, 52.dp)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(p.titre, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(p.resume, fontSize = 13.sp, lineHeight = 17.sp, color = C.discret, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("${compte(p.telechargements)} téléchargements", fontSize = 12.sp, color = C.discret)
                }
                if (p.id in pris) Text("Installé", color = C.herbeVive, fontSize = 14.sp)
                else BoutonIcone("piece", "Ajouter ${p.titre}", {
                    Gestionnaire.chantier(v.s.id, "Ajout de ${p.titre}") { suivi, _ -> Gestionnaire.modrinth(v.s).installer(p.id, suivi) }
                }, couleur = C.pierreClaire, taille = 52.dp, actif = v.travail == null)
            }
        }
        if (l.isNotEmpty() && !fini) item {
            LaunchedEffect(l.size) {
                val suite = runCatching { withContext(Dispatchers.IO) { Gestionnaire.modrinth(v.s).chercher(texte, l.size) } }.getOrDefault(emptyList())
                fini = suite.size < 30
                resultats = (l + suite).distinctBy { it.id }
            }
        }
    }
}

private fun compte(n: Long) = when { n >= 1_000_000 -> "%.1f M".format(java.util.Locale.FRANCE, n / 1e6); n >= 1000 -> "${n / 1000} k"; else -> "$n" }
