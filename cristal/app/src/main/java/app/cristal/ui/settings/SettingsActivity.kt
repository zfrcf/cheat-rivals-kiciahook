package app.cristal.ui.settings

import android.app.WallpaperManager
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cristal.BuildConfig
import app.cristal.CristalApp
import app.cristal.util.Permissions
import app.cristal.data.Prefs
import app.cristal.ui.home.IosAlert
import app.cristal.ui.onboarding.OnboardingActivity
import app.cristal.ui.theme.CristalColors
import app.cristal.ui.theme.CristalTheme
import app.cristal.ui.theme.Inter
import app.cristal.ui.theme.LocalPalette
import app.cristal.ui.theme.PresetCanvas
import app.cristal.ui.theme.Wallpapers
import app.cristal.util.Features
import app.cristal.util.Launcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsActivity : ComponentActivity() {
    private val tick = mutableIntStateOf(0)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { CristalTheme { SettingsScreen(tick.intValue) } }
    }
    override fun onResume() { super.onResume(); tick.intValue++ }
}

@Composable
fun SettingsScreen(tick: Int) {
    val context = LocalContext.current
    val app = CristalApp.instance
    val prefs = app.prefs
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    var confirmRevert by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    val homeEnabled = remember(tick) { Launcher.isHomeEnabled(context) }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { Wallpapers.importImage(context, uri) }
            if (ok) { prefs.wallpaper.value = "x"; prefs.wallpaper.value = "image" }
            else Toast.makeText(context, "Image illisible", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        Modifier.fillMaxSize().background(if (p.dark) Color.Black else Color(0xFFF2F2F7))
            .verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp)
    ) {
        Text("Réglages Cristal", color = p.label, fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 32.sp, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp, start = 4.dp))

        if (!homeEnabled) {
            Group("Cristal est désactivé") {
                NavRow("Réactiver Cristal", CristalColors.Blue) {
                    Launcher.setHomeEnabled(context, true)
                    Features.restoreModules(prefs)
                    Permissions.openHomeSettings(context)
                }
            }
        }

        Group("Écran d'accueil") {
            val cols by prefs.gridCols.flow.collectAsState()
            val rows by prefs.gridRows.flow.collectAsState()
            Choice("Grille", listOf("4 × 6", "4 × 5", "5 × 6", "5 × 7"), "$cols × $rows") { s ->
                val (c, r) = s.split(" × ").map { it.toInt() }; prefs.gridCols.value = c; prefs.gridRows.value = r
            }
            Sep()
            Toggle("Afficher le nom des apps", prefs.showLabels)
            Sep()
            Toggle("Pastilles de notifications", prefs.badges)
            Sep()
            NavRow("Réinitialiser la disposition", CristalColors.Red) { confirmReset = true }
        }

        Group("Icônes") {
            val pack by prefs.iconPack.flow.collectAsState()
            val packs = remember { listOf("cristal" to "Cristal (arrondies)", "systeme" to "Formes d'origine") + app.apps.iconPacks.installed().map { it.packageName to it.label } }
            packs.forEachIndexed { i, (id, label) ->
                CheckRow(label, pack == id) { prefs.iconPack.value = id }
                if (i < packs.lastIndex) Sep()
            }
        }
        Hint("Les packs d'icônes compatibles Nova/ADW installés depuis un magasin d'apps apparaissent ici.")

        Group("Style des icônes") {
            val style by prefs.iconStyle.flow.collectAsState()
            listOf("auto" to "Automatique (suit l'apparence)", "clair" to "Clair", "sombre" to "Sombre", "teinte" to "Teinté").forEachIndexed { i, (id, label) ->
                CheckRow(label, style == id) { prefs.iconStyle.value = id }
                if (i < 3) Sep()
            }
            if (style == "teinte") {
                Sep()
                val tint by prefs.tintColor.flow.collectAsState()
                Row(Modifier.padding(14.dp)) {
                    listOf(0xFFFFB340, 0xFF5AC8FA, 0xFFFF6482, 0xFF34C759, 0xFFAF52DE, 0xFFE5E5EA).forEach { c ->
                        Box(Modifier.padding(end = 12.dp).size(32.dp).clip(CircleShape).background(Color(c))
                            .border(if (tint == c.toInt()) 3.dp else 0.dp, p.label, CircleShape)
                            .clickable { prefs.tintColor.value = c.toInt() })
                    }
                }
            }
        }

        Group("Apparence") {
            val mode by prefs.themeMode.flow.collectAsState()
            listOf("systeme" to "Comme Android", "auto" to "Automatique (sombre de 19 h à 7 h)", "clair" to "Clair", "sombre" to "Sombre").forEachIndexed { i, (id, label) ->
                CheckRow(label, mode == id) { prefs.themeMode.value = id }
                if (i < 3) Sep()
            }
        }

        Group("Fond d'écran") {
            val wp by prefs.wallpaper.flow.collectAsState()
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(12.dp)) {
                Wallpapers.presets.forEach { pr ->
                    Column(Modifier.padding(end = 10.dp).clickable { prefs.wallpaper.value = pr.id }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(64.dp, 130.dp).clip(RoundedCornerShape(12.dp))
                            .border(if (wp == pr.id) 3.dp else 0.dp, CristalColors.Blue, RoundedCornerShape(12.dp))) {
                            PresetCanvas(pr, p.dark)
                        }
                        Text(pr.name, color = p.label, fontFamily = Inter, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            Sep()
            NavRow(if (wp == "image") "Photo personnelle ✓ — en choisir une autre" else "Choisir une photo…", CristalColors.Blue) { pickImage.launch("image/*") }
            Sep()
            NavRow("Appliquer aussi au fond d'écran Android", CristalColors.Blue) {
                scope.launch {
                    val ok = withContext(Dispatchers.Default) {
                        runCatching {
                            val dm = context.resources.displayMetrics
                            val bmp = if (wp == "image") android.graphics.BitmapFactory.decodeFile(Wallpapers.imageFile(context).absolutePath)
                            else Wallpapers.renderBitmap(Wallpapers.preset(wp), p.dark, dm.widthPixels, dm.heightPixels)
                            WallpaperManager.getInstance(context).setBitmap(bmp); true
                        }.getOrDefault(false)
                    }
                    Toast.makeText(context, if (ok) "Fond d'écran Android mis à jour" else "Échec", Toast.LENGTH_SHORT).show()
                }
            }
        }

        Group("Modules") {
            Features.modules(prefs).forEachIndexed { i, m ->
                Toggle(m.label, m.pref, enabled = m.available, subtitle = if (m.available) m.subtitle else "Arrive à l'étape ${m.step}")
                if (i < Features.modules(prefs).lastIndex) Sep()
            }
        }

        Group("Météo") {
            val city by prefs.weatherCity.flow.collectAsState()
            var draft by remember(city) { mutableStateOf(city) }
            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Ville", color = p.label, fontFamily = Inter, fontSize = 17.sp, modifier = Modifier.width(70.dp))
                Box(Modifier.weight(1f)) {
                    if (draft.isEmpty()) Text("Ma position (si autorisée)", color = p.secondaryLabel, fontFamily = Inter, fontSize = 17.sp)
                    androidx.compose.foundation.text.BasicTextField(draft, { draft = it }, singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(fontFamily = Inter, fontSize = 17.sp, color = p.label),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { prefs.weatherCity.value = draft.trim(); scope.launch { app.weather.refresh(true) } }),
                        modifier = Modifier.fillMaxWidth())
                }
                if (draft != city) Text("OK", color = CristalColors.Blue, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 17.sp,
                    modifier = Modifier.clickable { prefs.weatherCity.value = draft.trim(); scope.launch { app.weather.refresh(true) } })
            }
        }
        Hint("Les données météo viennent d'Open-Meteo (service public gratuit). Seule la ville ou une position arrondie est envoyée.")

        Group("Autorisations") {
            NavRow("Revoir les autorisations pas à pas", CristalColors.Blue) { context.startActivity(Intent(context, OnboardingActivity::class.java)) }
            Sep()
            val perms = arrayOf(android.Manifest.permission.READ_CALENDAR, android.Manifest.permission.READ_CONTACTS,
                android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.ACCESS_COARSE_LOCATION)
            val granted = remember(tick) { perms.count { context.checkSelfPermission(it) == android.content.pm.PackageManager.PERMISSION_GRANTED } }
            val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { scope.launch { app.weather.refresh(true) } }
            NavRow("Agenda, contacts, photos, position ($granted/4)", CristalColors.Blue) { ask.launch(perms) }
        }

        val crash = remember(tick) { runCatching { app.crashFile().takeIf { it.exists() }?.readText()?.takeLast(1500) }.getOrNull() }
        if (crash != null) {
            Group("Dernier plantage (diagnostic)") {
                Text(crash, color = p.secondaryLabel, fontFamily = Inter, fontSize = 11.sp, modifier = Modifier.padding(12.dp))
                Sep()
                NavRow("Effacer le journal", CristalColors.Blue) { app.crashFile().delete(); confirmReset = false }
            }
        }

        Group(null) {
            NavRow("Revenir à EMUI", CristalColors.Red) { confirmRevert = true }
        }
        Hint("Désactive tous les modules Cristal et rend l'écran d'accueil à EMUI. L'icône « Réglages Cristal » reste disponible pour réactiver.")
        Text("Cristal ${BuildConfig.VERSION_NAME}", color = p.secondaryLabel, fontFamily = Inter, fontSize = 13.sp, modifier = Modifier.padding(16.dp).fillMaxWidth())
        Spacer(Modifier.height(30.dp))
    }

    if (confirmRevert) IosAlert(
        title = "Revenir à EMUI ?",
        message = "L'écran d'accueil, l'écran de verrouillage, le centre de contrôle, les notifications et la Dynamic Island de Cristal seront tous désactivés.",
        buttons = listOf(
            Triple("Revenir à EMUI", true) { confirmRevert = false; Features.revertToEmui(context) },
            Triple("Annuler", false) { confirmRevert = false },
        ),
        onDismiss = { confirmRevert = false },
    )
    if (confirmReset) IosAlert(
        title = "Réinitialiser la disposition ?",
        message = "Les pages, dossiers et widgets reprendront leur organisation par défaut.",
        buttons = listOf(
            Triple("Réinitialiser", true) { confirmReset = false; app.layout.resetToDefault() },
            Triple("Annuler", false) { confirmReset = false },
        ),
        onDismiss = { confirmReset = false },
    )
}

@Composable
private fun Group(title: String?, content: @Composable () -> Unit) {
    val p = LocalPalette.current
    if (title != null) Text(title.uppercase(), color = p.secondaryLabel, fontFamily = Inter, fontSize = 13.sp, modifier = Modifier.padding(start = 16.dp, top = 22.dp, bottom = 6.dp))
    else Spacer(Modifier.height(22.dp))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.cell)) { content() }
}

@Composable
private fun Hint(t: String) {
    Text(t, color = LocalPalette.current.secondaryLabel, fontFamily = Inter, fontSize = 13.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp))
}

@Composable
private fun Sep() { Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(0.5.dp).background(LocalPalette.current.separator)) }

@Composable
private fun Toggle(label: String, pref: Prefs.BoolPref, enabled: Boolean = true, subtitle: String? = null) {
    val p = LocalPalette.current
    val v by pref.flow.collectAsState()
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = if (enabled) p.label else p.secondaryLabel, fontFamily = Inter, fontSize = 17.sp)
            if (subtitle != null) Text(subtitle, color = p.secondaryLabel, fontFamily = Inter, fontSize = 13.sp)
        }
        Switch(v && enabled, { pref.value = it }, enabled = enabled,
            colors = SwitchDefaults.colors(checkedTrackColor = CristalColors.Green, checkedThumbColor = Color.White, uncheckedThumbColor = Color.White, uncheckedTrackColor = p.fill, uncheckedBorderColor = Color.Transparent))
    }
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = p.label, fontFamily = Inter, fontSize = 17.sp, modifier = Modifier.weight(1f))
        if (checked) Icon(Icons.Filled.Check, null, tint = CristalColors.Blue, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun NavRow(label: String, color: Color, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = color, fontFamily = Inter, fontSize = 17.sp, modifier = Modifier.weight(1f))
        Icon(Icons.Filled.ChevronRight, null, tint = p.secondaryLabel, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun Choice(label: String, options: List<String>, current: String, onPick: (String) -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(label, color = p.label, fontFamily = Inter, fontSize = 17.sp)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(p.fill).padding(2.dp)) {
            options.forEach { o ->
                Box(Modifier.weight(1f).clip(RoundedCornerShape(7.dp)).background(if (o == current) (if (p.dark) Color(0xFF636366) else Color.White) else Color.Transparent)
                    .clickable { onPick(o) }.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                    Text(o, color = p.label, fontFamily = Inter, fontWeight = if (o == current) FontWeight.SemiBold else FontWeight.Normal, fontSize = 14.sp)
                }
            }
        }
    }
}
