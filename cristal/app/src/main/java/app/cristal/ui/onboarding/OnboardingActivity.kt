package app.cristal.ui.onboarding

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cristal.CristalApp
import app.cristal.ui.theme.CristalColors
import app.cristal.ui.theme.CristalTheme
import app.cristal.ui.theme.Inter
import app.cristal.ui.theme.LocalPalette
import app.cristal.util.Launcher
import app.cristal.util.Permissions

/** Une étape du premier lancement : explication + bouton + état (accordé ou non). */
data class Step(
    val title: String,
    val why: String,
    val how: String,
    val button: String,
    val optional: Boolean,
    val check: (() -> Boolean)?,       // null = non vérifiable automatiquement
    val open: () -> Unit,
)

class OnboardingActivity : ComponentActivity() {
    private val resumeTick = mutableIntStateOf(0)

    /** Demande du rôle « écran d'accueil » ; si EMUI refuse ou n'affiche rien, on ouvre « Applications par défaut ». */
    fun requestHome() {
        val i = Permissions.homeRoleIntent(this)
        if (i == null) { Permissions.openHomeSettings(this); return }
        try { startActivityForResult(i, REQ_HOME) } catch (e: Exception) { Permissions.openHomeSettings(this) }
    }

    @Deprecated("API simple suffisante ici")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_HOME && !Permissions.defaultLauncher(this)) Permissions.openHomeSettings(this)
    }

    companion object { const val REQ_HOME = 41 }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { CristalTheme { OnboardingScreen(resumeTick.intValue) { finishOnboarding() } } }
    }

    override fun onResume() { super.onResume(); resumeTick.intValue++ }

    private fun finishOnboarding() {
        CristalApp.instance.prefs.onboardingDone.value = true
        finish()
    }
}

@Composable
fun rememberSteps(): List<Step> {
    val c = LocalContext.current
    val prefs = CristalApp.instance.prefs
    return remember {
        buildList {
            add(Step("Écran d'accueil", "Cristal remplace l'écran d'accueil d'EMUI par une grille façon iOS, avec dock, dossiers, widgets et bibliothèque d'apps.",
                "Touchez « Choisir Cristal ». Si la liste « Appli sur l'écran d'accueil » s'ouvre, cochez Cristal. Sur EMUI : Paramètres → Applications → Applications à utiliser par défaut → Appli sur l'écran d'accueil → Cristal.",
                "Choisir Cristal", false, { Permissions.defaultLauncher(c) }) { (c as? OnboardingActivity)?.requestHome() ?: Permissions.openHomeSettings(c) })
            add(Step("Accès aux notifications", "Pour les pastilles rouges sur les icônes, le centre de notifications, les notifications de l'écran verrouillé et le lecteur de musique.",
                "Dans la liste, activez l'interrupteur de Cristal puis touchez « Autoriser ». Revenez ensuite ici avec le geste retour.",
                "Ouvrir le réglage", false, { Permissions.notificationAccess(c) }) { Launcher.safeStart(c, Permissions.notificationIntent()) })
            add(Step("Affichage par-dessus les autres apps", "Nécessaire pour afficher l'écran de verrouillage, le centre de contrôle et la Dynamic Island au-dessus des autres applications.",
                "Activez « Autoriser l'affichage par-dessus d'autres applis » pour Cristal.",
                "Ouvrir le réglage", false, { Permissions.overlay(c) }) { Launcher.safeStart(c, Permissions.overlayIntent(c)) })
            add(Step("Accessibilité", "Le service d'accessibilité permet de détecter les gestes depuis les bords de l'écran (centre de contrôle, notifications, barre d'accueil) partout dans le téléphone. Cristal ne lit pas le contenu de vos écrans.",
                "Sur EMUI : Accessibilité → « Services installés » ou « Applications téléchargées » → Cristal → activez l'interrupteur → OK.",
                "Ouvrir l'accessibilité", false, { Permissions.accessibility(c) }) { Launcher.safeStart(c, Permissions.accessibilityIntent()) })
            add(Step("Luminosité et rotation", "Facultatif : permet de régler la luminosité et le verrouillage de la rotation depuis le centre de contrôle.",
                "Activez « Autoriser la modification des paramètres système ».",
                "Ouvrir le réglage", true, { Permissions.writeSettings(c) }) { Launcher.safeStart(c, Permissions.writeSettingsIntent(c)) })
            add(Step("Agenda, contacts, photos et position", "Facultatif : événements dans le widget Calendrier et la vue « Aujourd'hui », contacts dans la recherche, souvenirs dans le widget Photos, météo locale. Rien ne quitte le téléphone, sauf une position arrondie envoyée au service météo.",
                "Touchez le bouton puis « Autoriser » pour chaque élément souhaité.",
                "Autoriser", true, { listOf(android.Manifest.permission.READ_CALENDAR, android.Manifest.permission.READ_CONTACTS).all { c.checkSelfPermission(it) == android.content.pm.PackageManager.PERMISSION_GRANTED } }) {
                (c as? android.app.Activity)?.requestPermissions(arrayOf(android.Manifest.permission.READ_CALENDAR, android.Manifest.permission.READ_CONTACTS,
                    android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.ACCESS_COARSE_LOCATION), 42)
            })
            add(Step("Optimisation de la batterie", "EMUI ferme les applications en arrière-plan sans prévenir. Exclure Cristal de l'optimisation évite que le centre de contrôle ou l'écran de verrouillage disparaissent.",
                "Touchez « Autoriser » dans la fenêtre qui s'ouvre.",
                "Exclure Cristal", false, { Permissions.battery(c) }) { Launcher.safeStart(c, Permissions.batteryIntent(c)) })
            if (Permissions.isHuawei()) {
                add(Step("Lancement d'applications (EMUI)", "EMUI a son propre gestionnaire qui peut couper Cristal même hors optimisation de batterie.",
                    "Cherchez Cristal dans la liste, désactivez « Gérer automatiquement », puis activez les trois options : « Lancement automatique », « Lancement secondaire » et « Exécution en arrière-plan ». Validez avec OK.",
                    "Ouvrir le gestionnaire EMUI", false, null) { Permissions.openFirst(c, Permissions.emuiStartupIntents(c)); prefs.emuiChecklist.value = true })
                add(Step("Verrouiller Cristal dans le multitâche", "Dernière protection contre les fermetures automatiques d'EMUI.",
                    "Ouvrez le multitâche (carré ou glisser-maintenir), trouvez une carte Cristal (ouvrez les réglages Cristal si besoin), faites-la glisser vers le bas : un cadenas apparaît.",
                    "J'ai compris", true, null) { })
            }
        }
    }
}

@Composable
fun OnboardingScreen(resumeTick: Int, onDone: () -> Unit) {
    val p = LocalPalette.current
    val steps = rememberSteps()
    var index by remember { mutableIntStateOf(-1) }
    var doneManual by remember { mutableStateOf(setOf<Int>()) }

    Column(Modifier.fillMaxSize().background(if (p.dark) Color.Black else Color(0xFFF2F2F7)).statusBarsPadding().navigationBarsPadding().padding(24.dp)) {
        AnimatedContent(index, transitionSpec = { slideInHorizontally { it } togetherWith slideOutHorizontally { -it } }, label = "step", modifier = Modifier.weight(1f)) { i ->
            if (i < 0) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Bienvenue dans Cristal", color = p.label, fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 32.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    Text("Cristal donne à votre téléphone l'apparence et les gestes d'un iPhone, tout en gardant Android et vos applications.\n\nQuelques autorisations sont nécessaires. Chaque étape explique pourquoi et comment faire ; vous pouvez revenir ici à tout moment depuis les réglages Cristal.",
                        color = p.secondaryLabel, fontFamily = Inter, fontSize = 17.sp, textAlign = TextAlign.Center)
                }
            } else if (i < steps.size) {
                val s = steps[i]
                val granted = resumeTick.let { s.check?.invoke() } ?: (i in doneManual)
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
                    Text("Étape ${i + 1} sur ${steps.size}${if (s.optional) " · facultatif" else ""}", color = p.secondaryLabel, fontFamily = Inter, fontSize = 15.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(s.title, color = p.label, fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 30.sp)
                    Spacer(Modifier.height(18.dp))
                    Card { Text("Pourquoi ?", color = p.label, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text(s.why, color = p.label, fontFamily = Inter, fontSize = 16.sp) }
                    Spacer(Modifier.height(12.dp))
                    Card { Text("Comment ?", color = p.label, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text(s.how, color = p.label, fontFamily = Inter, fontSize = 16.sp) }
                    Spacer(Modifier.height(18.dp))
                    if (granted) Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CheckCircle, null, tint = CristalColors.Green, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.size(8.dp))
                        Text(if (s.check != null) "Autorisation accordée" else "Fait", color = CristalColors.Green, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    } else BigButton(s.button, CristalColors.Blue) { s.open(); if (s.check == null) doneManual = doneManual + i }
                }
            } else {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Tout est prêt", color = p.label, fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 32.sp)
                    Spacer(Modifier.height(14.dp))
                    Text("Astuces : glissez vers le bas au milieu de l'écran pour rechercher, maintenez une icône pour la déplacer, glissez au-delà de la dernière page pour la bibliothèque d'apps.\n\nLe bouton « Revenir à EMUI » se trouve dans les réglages Cristal.",
                        color = p.secondaryLabel, fontFamily = Inter, fontSize = 16.sp, textAlign = TextAlign.Center)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (index >= 0) Text("Retour", color = CristalColors.Blue, fontFamily = Inter, fontSize = 17.sp, modifier = Modifier.clickable { index-- }.padding(12.dp))
            Spacer(Modifier.weight(1f))
            val last = index >= steps.size
            BigButton(if (last) "Terminer" else if (index < 0) "Commencer" else "Suivant", if (last) CristalColors.Green else Color(0xFF636366), compact = true) {
                if (last) onDone() else index++
            }
        }
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.cell).padding(16.dp)) { content() }
}

@Composable
fun BigButton(text: String, color: Color, compact: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.then(if (compact) Modifier else Modifier.fillMaxWidth()).clip(RoundedCornerShape(14.dp)).background(color)
            .clickable(onClick = onClick).padding(horizontal = 22.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Color.White, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 17.sp) }
}
