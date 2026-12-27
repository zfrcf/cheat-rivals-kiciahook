package app.craftlibre.android

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import app.craftlibre.core.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.concurrent.ConcurrentHashMap

/** Tout ce que l'interface a besoin de savoir d'un serveur, à un instant donné. */
data class Vue(
    val s: Serveur,
    val etat: Etat,
    val joueurs: List<String>,
    val tunnel: EtatTunnel,
    val travail: Avancement?,
    val erreur: String?,
    val memoireMo: Int,
    val demarreA: Long,
    val mondeLocal: Boolean = false,
) {
    val bedrock get() = Passerelle.possible(s.loader, s.version)
    val tourne get() = etat != Etat.ARRETE && etat != Etat.PLANTE
}

data class Playit(val lie: Boolean, val code: String? = null, val etape: String? = null, val erreur: String? = null)

/** Chef d'orchestre : serveurs, installations, tunnels. Vit aussi longtemps que l'appli. */
@SuppressLint("StaticFieldLeak")
object Gestionnaire {
    private lateinit var ctx: Context
    private lateinit var prefs: SharedPreferences
    private val portee = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var etagere: Etagere; private set
    lateinit var moteurs: Moteurs; private set
    private lateinit var agent: AgentPlayit

    private val processus = ConcurrentHashMap<String, Processus>()
    private val bores = ConcurrentHashMap<String, ClientBore>()
    private val etatsBore = ConcurrentHashMap<String, EtatTunnel>()
    private val erreurs = ConcurrentHashMap<String, String>()
    private val erreursTunnel = ConcurrentHashMap<String, String>()
    private val erreursBedrock = ConcurrentHashMap<String, String>()
    /** Le serveur à qui on a confié le port de recherche des mondes locaux. */
    private val tientLocal = ConcurrentHashMap<String, Boolean>()
    private val travaux = ConcurrentHashMap<String, Avancement>()
    private val chantiers = ConcurrentHashMap<String, Job>()
    private val verrouTunnel = Mutex()

    private val _vues = MutableStateFlow<List<Vue>>(emptyList())
    val vues: StateFlow<List<Vue>> = _vues
    private val _playit = MutableStateFlow(Playit(false))
    val playit: StateFlow<Playit> = _playit
    /** Durée en secondes du dernier gel de l'appli par le téléphone pendant qu'un serveur tournait. */
    val gel = MutableStateFlow(0)
    /** Le réglage « Lancement d'application » de Huawei ne se lit pas : on retient que l'utilisateur l'a fait. */
    var reglageHuaweiFait: Boolean
        get() = prefs.getBoolean("huaweiFait", false)
        set(v) { prefs.edit().putBoolean("huaweiFait", v).apply() }

    /** Change à chaque nouvelle ligne de console, pour que l'écran se redessine. */
    val pouls = MutableStateFlow(0L)

    val arch: String? = when {
        "arm64-v8a" in Build.SUPPORTED_64_BIT_ABIS -> "arm64"
        "x86_64" in Build.SUPPORTED_64_BIT_ABIS -> "x86_64"
        else -> null
    }
    var ramTotaleMo = 4096; private set

    fun ouvrir(c: Context) {
        ctx = c.applicationContext
        prefs = ctx.getSharedPreferences("craftlibre", Context.MODE_PRIVATE)
        etagere = Etagere(File(ctx.filesDir, "serveurs"))
        moteurs = Moteurs(File(ctx.filesDir, "moteurs").apply { mkdirs() }, arch ?: "arm64")
        agent = AgentPlayit(File(ctx.applicationInfo.nativeLibraryDir, "libplayit.so"), ::surAgent)
        val m = ActivityManager.MemoryInfo()
        (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(m)
        ramTotaleMo = (m.totalMem / 1_048_576).toInt()
        _playit.value = Playit(clePlayit != null)
        rafraichir()
        portee.launch {
            while (true) {
                val avant = android.os.SystemClock.elapsedRealtime()
                delay(3_000)
                if (_vues.value.any { it.tourne }) {
                    // Trois secondes qui en durent vingt : le téléphone nous a mis en pause, et le tunnel avec.
                    val trou = (android.os.SystemClock.elapsedRealtime() - avant) / 1000 - 3
                    if (trou > 15) { gel.value = trou.toInt(); reglageHuaweiFait = false }
                    rafraichir()
                }
            }
        }
    }

    // ---- Mémoire conseillée -------------------------------------------------------------

    /** Au-delà de ~60 % de la RAM, Android se met à tuer des applis, dont la nôtre. */
    val ramMaxMo get() = (ramTotaleMo * 0.6 / 256).toInt().coerceAtLeast(4) * 256
    fun ramConseillee(l: Loader): Int {
        val base = when { ramTotaleMo < 3500 -> 1024; ramTotaleMo < 7000 -> 1536; ramTotaleMo < 9500 -> 2048; else -> 3072 }
        val lourd = l == Loader.FORGE || l == Loader.NEOFORGE
        return (if (lourd) base + 512 else base).coerceAtMost(ramMaxMo)
    }

    // ---- Vue ----------------------------------------------------------------------------

    @Synchronized
    fun rafraichir() {
        val l = etagere.lire().map { s ->
            val p = processus[s.id]
            val etat = p?.etat ?: Etat.ARRETE
            Vue(s, etat, p?.joueurs.orEmpty(), etatTunnel(s, etat), travaux[s.id], erreurs[s.id] ?: p?.diagnostic?.takeIf { etat == Etat.PLANTE }, if (p?.vivant == true) p.memoireMo() else 0, p?.demarreA ?: 0, p?.mondeLocal == true)
        }
        _vues.value = l
        ServiceServeurs.ajuster(ctx, l)
    }

    private fun etatTunnel(s: Serveur, etat: Etat): EtatTunnel {
        val actif = etat != Etat.ARRETE && etat != Etat.PLANTE
        return when (s.acces) {
            Acces.WIFI -> ipLocale()?.let { EtatTunnel.Ouvert(if (s.port == 25565) it else "$it:${s.port}", s.port) } ?: EtatTunnel.Erreur("Pas de Wi-Fi.")
            Acces.BORE -> if (actif) etatsBore[s.id] ?: EtatTunnel.Connexion else EtatTunnel.Ferme
            Acces.PLAYIT -> {
                val t = agent.tunnels.firstOrNull { it.portLocal == s.port }
                when {
                    clePlayit == null -> EtatTunnel.AFaire("Relie ton téléphone à playit.gg pour obtenir l'adresse.")
                    agent.message == AgentPlayit.CLE_REFUSEE -> EtatTunnel.AFaire(AgentPlayit.CLE_REFUSEE)
                    erreursTunnel[s.id] != null -> EtatTunnel.AFaire(erreursTunnel[s.id]!!, "https://playit.gg/account/tunnels")
                    !actif -> EtatTunnel.Ferme
                    t != null && !t.actif -> EtatTunnel.AFaire("Le tunnel est désactivé sur playit.gg.", "https://playit.gg/account/tunnels")
                    t != null && t.adresse.isNotEmpty() && agent.connecte -> EtatTunnel.Ouvert(t.adresse)
                    agent.message != null -> EtatTunnel.Erreur(agent.message!!)
                    else -> EtatTunnel.Connexion
                }
            }
        }
    }

    fun ipLocale(): String? = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback && (it.name.startsWith("wlan") || it.name.startsWith("ap") || it.name.startsWith("eth") || it.name.startsWith("swlan")) }
            .flatMap { it.inetAddresses.toList() }.filterIsInstance<Inet4Address>().firstOrNull()?.hostAddress
    }.getOrNull()

    fun processus(id: String) = processus[id]
    fun dossier(id: String) = etagere.dossier(id)
    fun serveur(id: String) = _vues.value.firstOrNull { it.s.id == id }?.s

    fun modifier(id: String, f: (Serveur) -> Serveur) {
        val s = etagere.lire().firstOrNull { it.id == id } ?: return
        etagere.enregistrer(f(s))
        rafraichir()
    }

    // ---- Création et installation -------------------------------------------------------

    fun creer(nom: String, loader: Loader, version: String, ramMo: Int, acces: Acces, depart: Depart): String {
        val s = Serveur(nom = nom.trim().ifEmpty { "Mon serveur" }, loader = loader, version = version, ramMo = ramMo, port = etagere.portLibre(), acces = acces)
        etagere.enregistrer(s)
        // Écrits tout de suite : si l'installation échoue faute de réseau, les choix ne sont pas perdus.
        Installeur(etagere.dossier(s.id), s, CommandeJava("")).preparer(depart)
        installer(s.id)
        return s.id
    }

    /** Installe, reprend ou répare, sans toucher au monde, aux mods ni aux réglages. */
    fun installer(id: String) = chantier(id, "Préparation") { suivi, arret ->
        val s0 = etagere.lire().first { it.id == id }
        if (arch == null) throw ErreurClaire("Ce téléphone est en 32 bits : Java pour Minecraft n'existe pas pour lui.")
        suivi(Avancement("Recherche de la bonne version"))
        val s = s0.copy(java = Catalogue.java(s0.version), versionLoader = s0.versionLoader.ifEmpty { Catalogue.versionLoader(s0.loader, s0.version) })
        etagere.enregistrer(s)
        moteurs.installer(s.java, arret, suivi)
        val i = Installeur(etagere.dossier(id), s, moteurs.commande(s.java))
        i.installer(arret, suivi)
        if (s.toutesVersions && Compatibilite.possible(s.loader)) {
            suivi(Avancement("Ouverture à toutes les versions du jeu"))
            Compatibilite.installer(modrinth(s), s.loader, suivi)
        }
        if (Passerelle.possible(s.loader, s.version)) Passerelle(etagere.dossier(id), s).installer(modrinth(s), arret, suivi)
        reglerPort(s)
        etagere.enregistrer(s.copy(installe = true))
    }

    /** Remplace le loader par sa dernière version, sans toucher au monde ni aux mods. */
    fun mettreAJourLoader(id: String) = chantier(id, "Recherche d'une mise à jour") { suivi, arret ->
        val s = etagere.lire().first { it.id == id }
        val neuve = Catalogue.versionLoader(s.loader, s.version)
        if (neuve == s.versionLoader) return@chantier
        if (s.loader == Loader.FORGE || s.loader == Loader.NEOFORGE) File(etagere.dossier(id), "libraries").deleteRecursively()
        val n = s.copy(versionLoader = neuve)
        Installeur(etagere.dossier(id), n, moteurs.commande(n.java)).installer(arret, suivi)
        etagere.enregistrer(n)
    }

    /** Lance un travail long et exclusif sur un serveur, en montrant son avancement. */
    fun chantier(id: String, titre: String, travail: suspend (Suivi, () -> Boolean) -> Unit) {
        if (chantiers[id]?.isActive == true) return
        erreurs.remove(id)
        travaux[id] = Avancement(titre)
        rafraichir()
        chantiers[id] = portee.launch {
            val job = coroutineContext[Job]!!
            var dernier = 0L
            try {
                travail({ a ->
                    val avant = travaux[id]
                    travaux[id] = a
                    val t = System.currentTimeMillis()
                    // Pas plus de six images par seconde : un téléchargement rapide figerait l'écran.
                    if (avant?.texte != a.texte || t - dernier > 160) { dernier = t; majTravail(id, a) }
                }, { !job.isActive })
            } catch (_: InterruptedException) {
                // Annulé par l'utilisateur.
            } catch (e: Throwable) {
                if (job.isActive) erreurs[id] = lisible(e)
            } finally {
                travaux.remove(id)
                chantiers.remove(id)
                rafraichir()
            }
        }
    }

    private fun majTravail(id: String, a: Avancement) = _vues.update { l -> l.map { if (it.s.id == id) it.copy(travail = a) else it } }
    fun annuler(id: String) { chantiers[id]?.cancel() }
    fun oublierErreur(id: String) { erreurs.remove(id); rafraichir() }

    fun lisible(e: Throwable): String = when (e) {
        is ErreurClaire -> e.message!!
        is java.net.UnknownHostException, is java.net.ConnectException, is java.net.SocketTimeoutException -> "Pas de connexion Internet, ou le site ne répond pas. Réessaie dans un instant."
        is java.io.IOException -> if (e.message.orEmpty().contains("ENOSPC")) "Le téléphone est plein : libère de la place." else e.message ?: "Problème de lecture ou de réseau."
        else -> e.message ?: e.javaClass.simpleName
    }

    // ---- Marche et arrêt ----------------------------------------------------------------

    fun demarrer(id: String) {
        portee.launch {
            val s = etagere.lire().firstOrNull { it.id == id } ?: return@launch
            if (processus[id]?.vivant == true || chantiers[id]?.isActive == true) return@launch
            erreurs.remove(id)
            try {
                val i = Installeur(etagere.dossier(id), s, moteurs.commande(s.java))
                if (!s.installe || !i.complet() || !moteurs.installe(s.java)) { installer(id); return@launch }
                preparerBedrock(s)
                appliquerAttente(id)
                reglerPort(s)
                val p = Processus(etagere.dossier(id), i.ligne(), environnement(s), { surEtat(id) }, Passerelle.PRETE.takeIf { Passerelle(etagere.dossier(id), s).installee() }) { pouls.update { it + 1 } }
                processus[id] = p
                retenirEnMarche(id, true)
                p.demarrer()
                ouvrirTunnel(s)
            } catch (e: Exception) {
                erreurs[id] = lisible(e)
            }
            rafraichir()
        }
    }

    /** Java trouve la bibliothèque WebRTC de Geyser dans le dossier des programmes de l'APK. */
    private fun environnement(s: Serveur): Map<String, String> = moteurs.commande(s.java).env.let {
        it + ("LD_LIBRARY_PATH" to it.getValue("LD_LIBRARY_PATH") + ":" + ctx.applicationInfo.nativeLibraryDir)
    }

    /** Ajoute Geyser aux serveurs créés avant lui, et règle qui répond aux recherches de monde local. */
    private suspend fun preparerBedrock(s: Serveur) {
        if (!Passerelle.possible(s.loader, s.version)) return
        val pas = Passerelle(etagere.dossier(s.id), s)
        if (!pas.installee()) {
            chantier(s.id, "Ajout de Geyser") { suivi, arret -> pas.installer(modrinth(s), arret, suivi) }
            chantiers[s.id]?.join()
        }
        // Un seul serveur à la fois peut tenir le port de recherche : le premier démarré.
        val pris = _vues.value.any { it.s.id != s.id && it.tourne && tientLocal[it.s.id] == true }
        tientLocal[s.id] = !pris
        pas.configurer(local = !pris, jeton = s.jetonBedrock.takeIf { it.isNotEmpty() && s.acces == Acces.PLAYIT })
    }

    fun arreter(id: String) {
        retenirEnMarche(id, false)
        val p = processus[id] ?: return
        if (p.etat == Etat.ARRET) p.forcerArret() else p.arreter()
    }

    fun redemarrer(id: String) {
        val p = processus[id] ?: return demarrer(id)
        portee.launch {
            p.arreter()
            p.attendreFin(120)
            delay(800)
            demarrer(id)
        }
    }

    fun toutArreter() = _vues.value.filter { it.tourne }.forEach { arreter(it.s.id) }

    private fun surEtat(id: String) {
        val p = processus[id] ?: return
        if (p.etat == Etat.ARRETE || p.etat == Etat.PLANTE) {
            fermerTunnel(id)
            val s = etagere.lire().firstOrNull { it.id == id }
            // Relance seulement s'il a tenu deux minutes : sinon il replanterait en boucle.
            if (p.etat == Etat.PLANTE && s?.relanceAuto == true && System.currentTimeMillis() - p.demarreA > 120_000 && id in enMarche()) {
                portee.launch { delay(8_000); if (id in enMarche() && processus[id]?.vivant != true) demarrer(id) }
            } else retenirEnMarche(id, false)
        }
        rafraichir()
    }

    private fun reglerPort(s: Serveur) {
        val p = Proprietes(File(etagere.dossier(s.id), "server.properties"))
        if (p["server-port"] != s.port.toString()) { p["server-port"] = s.port.toString(); p.enregistrer() }
    }

    // Un serveur en marche peut réécrire server.properties : ce qu'on y change pendant ce temps est
    // aussi gardé à part, puis reposé juste avant le prochain démarrage.
    private fun attente(id: String) = Proprietes(File(etagere.dossier(id), "craftlibre-attente.properties"))

    fun reglage(id: String, cle: String): String? = attente(id)[cle] ?: Proprietes(File(etagere.dossier(id), "server.properties"))[cle]

    fun regler(id: String, cle: String, valeur: String) {
        if (processus[id]?.vivant == true) attente(id).apply { this[cle] = valeur; enregistrer() }
        else Proprietes(File(etagere.dossier(id), "server.properties")).apply { this[cle] = valeur; enregistrer() }
    }

    private fun appliquerAttente(id: String) {
        val f = File(etagere.dossier(id), "craftlibre-attente.properties")
        if (!f.exists()) return
        val p = Proprietes(File(etagere.dossier(id), "server.properties"))
        Proprietes(f).toutes().forEach { (k, v) -> p[k] = v }
        p.enregistrer()
        f.delete()
    }

    private fun enMarche(): Set<String> = prefs.getStringSet("enMarche", emptySet()).orEmpty()

    @Synchronized
    private fun retenirEnMarche(id: String, oui: Boolean) {
        prefs.edit().putStringSet("enMarche", if (oui) enMarche() + id else enMarche() - id).apply()
    }

    /** Appelé quand Android relance le service après l'avoir tué : on remet les serveurs en route. */
    fun reprendre(): Boolean {
        val connus = etagere.lire().filter { it.relanceAuto && it.installe }.map { it.id }.toSet()
        val aRelancer = enMarche().filter { it in connus && processus[it]?.vivant != true }
        aRelancer.forEach { demarrer(it) }
        return aRelancer.isNotEmpty()
    }

    fun supprimer(id: String) {
        portee.launch {
            processus[id]?.let { it.forcerArret(); it.attendreFin(10) }
            fermerTunnel(id)
            chantiers[id]?.cancel()
            val s = etagere.lire().firstOrNull { it.id == id }
            val cle = clePlayit
            if (s?.acces == Acces.PLAYIT && cle != null) runCatching {
                ApiPlayit.tunnelsDuCompte(cle).filter { it.nom == nomTunnel(s) || it.nom == nomTunnel(s) + "-bedrock" }.forEach { ApiPlayit.supprimerTunnel(cle, it.id) }
            }
            processus.remove(id)
            etagere.supprimer(id)
            coffre(id).deleteRecursively()
            rafraichir()
        }
    }

    // ---- Adresse publique ---------------------------------------------------------------

    var clePlayit: String?
        get() = prefs.getString("clePlayit", null)
        private set(v) { prefs.edit().putString("clePlayit", v).apply() }

    fun changerAcces(id: String, a: Acces) {
        fermerTunnel(id)
        modifier(id) { it.copy(acces = a, adressePublique = "") }
        serveur(id)?.let { if (processus[id]?.vivant == true) ouvrirTunnel(it) }
        rafraichir()
    }

    private fun ouvrirTunnel(s: Serveur) {
        when (s.acces) {
            Acces.WIFI -> Unit
            Acces.BORE -> {
                bores.remove(s.id)?.arreter()
                bores[s.id] = ClientBore(s.port, portSouhaite = s.portBore) { e ->
                    etatsBore[s.id] = e
                    if (e is EtatTunnel.Ouvert) modifier(s.id) { it.copy(adressePublique = e.adresse, portBore = e.port) } else rafraichir()
                }.also { it.demarrer() }
            }
            Acces.PLAYIT -> {
                val cle = clePlayit ?: return
                agent.demarrer(cle)
                assurerTunnel(s)
            }
        }
    }

    private fun fermerTunnel(id: String) {
        bores.remove(id)?.arreter()
        etatsBore.remove(id)
        val autres = etagere.lire().any { it.id != id && it.acces == Acces.PLAYIT && processus[it.id]?.vivant == true }
        if (!autres) agent.arreter()
    }

    private fun nomTunnel(s: Serveur) = "craftlibre-${s.id}"

    /** Crée le tunnel du serveur sur playit.gg s'il n'existe pas encore. */
    private fun assurerTunnel(s: Serveur) {
        val cle = clePlayit ?: return
        portee.launch {
            // playit.gg n'accepte un tunnel que pour un agent qu'il a déjà vu connecté.
            var tours = 0
            while (!agent.connecte && agent.message != AgentPlayit.CLE_REFUSEE && tours++ < 120) delay(500)
            verrouTunnel.withLock {
                for (essai in 1..3) {
                    if (processus[s.id]?.vivant != true) return@withLock
                    try {
                        val miens = ApiPlayit.tunnelsDuCompte(cle)
                        // Le port a changé dans les réglages : l'ancien tunnel ne mène plus nulle part.
                        miens.filter { it.nom == nomTunnel(s) && it.portLocal != null && it.portLocal != s.port }.forEach { ApiPlayit.supprimerTunnel(cle, it.id) }
                        if (miens.none { it.portLocal == s.port }) ApiPlayit.creerTunnel(cle, ApiPlayit.donnees(cle).agentId, nomTunnel(s), s.port)
                        erreursTunnel.remove(s.id)
                        break
                    } catch (e: Exception) {
                        val passager = e !is ApiPlayit.ErreurApi || e.detail in listOf("InvalidTunnelConfig", "AgentVersionTooOld", "AgentNotFound")
                        if (essai == 3 || !passager) { erreursTunnel[s.id] = ApiPlayit.expliquer(e); break }
                        delay(6_000)
                    }
                }
            }
            rafraichir()
            assurerTunnelBedrock(s, cle)
        }
    }

    /** Second tunnel, pour les joueurs Bedrock d'Internet. Son absence n'empêche jamais le reste de marcher. */
    private suspend fun assurerTunnelBedrock(s0: Serveur, cle: String) {
        if (!Passerelle.possible(s0.loader, s0.version)) return
        val nom = nomTunnel(s0) + "-bedrock"
        try {
            var t = ApiPlayit.tunnelsDuCompte(cle).firstOrNull { it.nom == nom }
            if (t == null) {
                ApiPlayit.creerTunnelBedrock(cle, ApiPlayit.donnees(cle).agentId, nom)
                for (essai in 1..10) { delay(3_000); t = ApiPlayit.tunnelsDuCompte(cle).firstOrNull { it.nom == nom && it.jeton.isNotEmpty() && it.adresse.isNotEmpty() }; if (t != null) break }
            }
            val trouve = t ?: return
            val s = etagere.lire().firstOrNull { it.id == s0.id } ?: return
            erreursBedrock.remove(s.id)
            if (trouve.jeton.isEmpty() || (trouve.jeton == s.jetonBedrock && trouve.adresse == s.adresseBedrock)) return
            val n = s.copy(jetonBedrock = trouve.jeton, adresseBedrock = trouve.adresse)
            etagere.enregistrer(n)
            Passerelle(etagere.dossier(s.id), n).configurer(tientLocal[s.id] == true, n.jetonBedrock)
            // Geyser relit sa configuration sans redémarrer le serveur ; aucun joueur Bedrock n'est encore là.
            val p = processus[s.id] ?: return
            var tours = 0
            while (p.etat == Etat.DEMARRAGE && tours++ < 600) delay(500)
            if (p.etat == Etat.EN_LIGNE && p.joueurs.none { it.startsWith(".") }) p.commande("geyser reload")
        } catch (e: Exception) {
            erreursBedrock[s0.id] = ApiPlayit.expliquer(e)
        } finally { rafraichir() }
    }

    fun erreurBedrock(id: String): String? = erreursBedrock[id]

    private fun surAgent() {
        agent.tunnels.filter { it.adresse.isNotEmpty() }.forEach { t ->
            etagere.lire().firstOrNull { it.acces == Acces.PLAYIT && it.port == t.portLocal && it.adressePublique != t.adresse }
                ?.let { s -> etagere.enregistrer(s.copy(adressePublique = t.adresse)); erreursTunnel.remove(s.id) }
        }
        rafraichir()
    }

    private var liaison: Job? = null

    /** Prépare un lien playit.gg, puis attend que l'utilisateur l'ait accepté dans son navigateur. */
    fun lierPlayit() {
        liaison?.cancel()
        val code = ApiPlayit.nouveauCode()
        _playit.value = Playit(false, code, "Ouvre la page et accepte la liaison.")
        liaison = portee.launch {
            var pannes = 0
            while (true) {
                try {
                    when (ApiPlayit.etatLiaison(code)) {
                        ApiPlayit.Liaison.ATTENTE_VISITE -> _playit.update { it.copy(etape = "Ouvre la page et accepte la liaison.") }
                        ApiPlayit.Liaison.ATTENTE_ACCORD -> _playit.update { it.copy(etape = "Page ouverte. Il reste à accepter.") }
                        ApiPlayit.Liaison.REFUSEE -> { _playit.value = Playit(false, erreur = "Liaison refusée sur playit.gg."); return@launch }
                        ApiPlayit.Liaison.EXPIREE -> { _playit.value = Playit(false, erreur = "Le lien a expiré. Recommence."); return@launch }
                        ApiPlayit.Liaison.ACCEPTEE -> {
                            _playit.update { it.copy(etape = "Accepté. Récupération de la clé…") }
                            val cle = ApiPlayit.echanger(code)
                            if (cle != null) {
                                agent.arreter()
                                clePlayit = cle
                                erreursTunnel.clear()
                                _playit.value = Playit(true)
                                etagere.lire().filter { it.acces == Acces.PLAYIT && processus[it.id]?.vivant == true }.forEach { ouvrirTunnel(it) }
                                rafraichir()
                                return@launch
                            }
                        }
                    }
                    pannes = 0
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    if (++pannes > 5) { _playit.value = Playit(false, erreur = ApiPlayit.expliquer(e)); return@launch }
                }
                delay(1_500)
            }
        }
    }

    fun annulerLiaison() { liaison?.cancel(); _playit.value = Playit(clePlayit != null) }

    fun delierPlayit() {
        agent.arreter()
        clePlayit = null
        _playit.value = Playit(false)
        rafraichir()
    }

    fun reessayerTunnel(id: String) {
        erreursTunnel.remove(id)
        serveur(id)?.let { if (processus[id]?.vivant == true) ouvrirTunnel(it) }
        rafraichir()
    }

    // ---- Mods, mondes, fichiers ---------------------------------------------------------

    fun modrinth(s: Serveur) = Modrinth(etagere.dossier(s.id), s)
    private fun coffre(id: String) = File(ctx.filesDir, "sauvegardes/$id")
    fun sauvegardes(id: String) = Sauvegardes(etagere.dossier(id), coffre(id))

    fun nomDe(uri: Uri): String = ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: uri.lastPathSegment.orEmpty()

    fun copierVers(uri: Uri, cible: File) {
        (ctx.contentResolver.openInputStream(uri) ?: throw ErreurClaire("Fichier illisible.")).use { e -> cible.outputStream().use { e.copyTo(it) } }
    }

    fun exporter(source: File, uri: Uri) {
        (ctx.contentResolver.openOutputStream(uri) ?: throw ErreurClaire("Impossible d'écrire ici.")).use { s -> source.inputStream().use { it.copyTo(s) } }
    }

    fun temporaire(nom: String) = File(ctx.cacheDir, nom)
}
