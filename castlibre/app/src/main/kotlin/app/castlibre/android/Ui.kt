@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.castlibre.android

import android.annotation.SuppressLint
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Web
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.castlibre.core.MediaKind
import app.castlibre.core.MediaRegistry
import app.castlibre.core.PlayState
import app.castlibre.core.TvDevice
import coil.compose.AsyncImage
import kotlinx.coroutines.flow.receiveAsFlow

enum class Screen { HOME, INTERNET, MIRROR, SLIDES }

class UiState {
    var screen by mutableStateOf(Screen.HOME)
    var showPicker by mutableStateOf(false)
    var showYouTube by mutableStateOf(false)
    var internetUrl by mutableStateOf<String?>(null)
    /** « Batterie : sans restriction » accordé (sinon MagicOS/EMUI coupent la diffusion écran éteint). */
    var batteryOk by mutableStateOf(true)
    var launchTipDone by mutableStateOf(true)
    fun openInternet(url: String?) { internetUrl = url; screen = Screen.INTERNET }
}

private val Accent = Color(0xFF4C8DFF)
private val Bg = Color(0xFF0B0F1A)
private val CardBg = Color(0xFF151B2B)
private val Muted = Color(0xFF93A0BA)
private val Ok = Color(0xFF3DDC97)

@Composable
fun CastLibreTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent, onPrimary = Color.White, background = Bg, surface = Bg, onSurface = Color(0xFFF1F4FA),
            surfaceVariant = CardBg, secondaryContainer = Color(0xFF223154), onSecondaryContainer = Color.White,
            surfaceContainerLow = CardBg, surfaceContainer = CardBg, surfaceContainerHigh = Color(0xFF1C2336),
        ),
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppUi(engine: CastEngine, activity: MainActivity) {
    val ui = activity.ui
    val snack = remember { SnackbarHostState() }
    val busy by engine.busy.collectAsState()
    val slideshow by engine.slideshow.collectAsState()

    LaunchedEffect(Unit) { engine.messages.receiveAsFlow().collect { snack.currentSnackbarData?.dismiss(); snack.showSnackbar(it) } }
    val pickerRequested by engine.pickerRequested.collectAsState()
    LaunchedEffect(pickerRequested) { if (pickerRequested) { ui.showPicker = true; engine.pickerRequested.value = false } }
    LaunchedEffect(slideshow) {
        if (slideshow != null) ui.screen = Screen.SLIDES
        else if (ui.screen == Screen.SLIDES) ui.screen = Screen.HOME
    }
    BackHandler(enabled = ui.screen != Screen.HOME && ui.screen != Screen.INTERNET) {
        if (ui.screen == Screen.SLIDES) engine.stopSlideshow()
        ui.screen = Screen.HOME
    }

    Scaffold(
        containerColor = Bg,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(when (ui.screen) {
                            Screen.HOME -> "CastLibre"
                            Screen.INTERNET -> "Internet"
                            Screen.MIRROR -> "Recopie d'écran"
                            Screen.SLIDES -> slideshow?.title ?: "Photos"
                        }, fontWeight = FontWeight.Bold)
                    },
                    navigationIcon = {
                        if (ui.screen != Screen.HOME) IconButton(onClick = {
                            if (ui.screen == Screen.SLIDES) engine.stopSlideshow()
                            ui.screen = Screen.HOME
                        }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") }
                    },
                    actions = { TargetChip(engine) { ui.showPicker = true } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Bg),
                )
                if (busy != null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(busy ?: "", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
                }
            }
        },
        bottomBar = { NowPlayingBar(engine, ui) },
        snackbarHost = { SnackbarHost(snack) },
    ) { pad ->
        Box(Modifier.padding(pad).consumeWindowInsets(pad).fillMaxSize()) {
            when (ui.screen) {
                Screen.HOME -> HomeScreen(engine, activity, ui)
                Screen.INTERNET -> InternetScreen(engine, activity, ui)
                Screen.MIRROR -> MirrorScreen(engine, activity)
                Screen.SLIDES -> slideshow?.let { SlidesScreen(engine, it) }
            }
        }
    }

    if (ui.showPicker) DevicePicker(engine) { ui.showPicker = false }
    if (ui.showYouTube) YouTubeDialog(engine, activity) { ui.showYouTube = false }
}

@Composable
private fun TargetChip(engine: CastEngine, onClick: () -> Unit) {
    val target by engine.target.collectAsState()
    val t = target
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (t != null) Color(0xFF1E3366) else CardBg,
        border = BorderStroke(1.dp, if (t != null) Accent else Color(0xFF2A3350)),
        modifier = Modifier.padding(end = 8.dp),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (t != null) Icons.Filled.CastConnected else Icons.Filled.Cast, null, tint = if (t != null) Accent else Muted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(t?.label ?: "Choisir la TV", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, modifier = Modifier.widthIn(max = 140.dp))
        }
    }
}


// ------------------------------------------------------------------------------------------ Accueil

@Composable
private fun HomeScreen(engine: CastEngine, activity: MainActivity, ui: UiState) {
    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(200)) { uris ->
        if (uris.isNotEmpty()) engine.showPhotos(uris)
    }
    val video = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { engine.castUri(it, "video/*") }
    }
    val music = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { activity.keepUriPermission(it); engine.castUri(it, "audio/*") }
    }
    val files = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { activity.keepUriPermission(it); engine.castUri(it) }
    }
    val target by engine.target.collectAsState()
    val address by engine.address.collectAsState()
    val client by engine.receiverClient.collectAsState()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        TargetCard(engine, target) { ui.showPicker = true }
        Spacer(Modifier.height(16.dp))
        if (!ui.batteryOk || (Phone.isHonor || Phone.isHuawei) && !ui.launchTipDone) {
            BackgroundCard(activity, ui)
            Spacer(Modifier.height(16.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile(Icons.Filled.Photo, "Photos", "Une ou un diaporama", Color(0xFF3D7BFF), Modifier.weight(1f)) {
                engine.withTarget { photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            }
            Tile(Icons.Filled.Movie, "Vidéos", "De la galerie", Color(0xFFE0566B), Modifier.weight(1f)) {
                engine.withTarget { video.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile(Icons.Filled.MusicNote, "Musique", "MP3, M4A, FLAC…", Color(0xFF9B5CF6), Modifier.weight(1f)) {
                engine.withTarget { music.launch(arrayOf("audio/*")) }
            }
            Tile(Icons.Filled.Description, "Fichiers", "PDF, photos, vidéos", Color(0xFFF59E0B), Modifier.weight(1f)) {
                engine.withTarget { files.launch(arrayOf("*/*")) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile(Icons.Filled.SlowMotionVideo, "YouTube", "Coller ou partager un lien", Color(0xFFFF3B30), Modifier.weight(1f)) {
                ui.showYouTube = true
            }
            Tile(Icons.Filled.Language, "Internet", "Sites, vidéos en ligne", Color(0xFF14B8A6), Modifier.weight(1f)) {
                ui.openInternet(null)
            }
        }
        Spacer(Modifier.height(12.dp))
        Tile(Icons.Filled.ScreenShare, "Recopie d'écran", "Tout l'écran du téléphone sur la TV", Color(0xFF64748B), Modifier.fillMaxWidth()) {
            ui.screen = Screen.MIRROR
        }
        Spacer(Modifier.height(16.dp))
        BrowserHintCard(address, client?.label)
        Spacer(Modifier.height(12.dp))
        Text("Astuce : dans YouTube, la Galerie, Chrome ou Fichiers, touche « Partager » puis « Caster sur la TV ». " +
            "Les touches volume du téléphone règlent le son de la TV.",
            color = Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 24.dp))
    }
}

/** MagicOS (Honor), EMUI… coupent les applis en arrière-plan : la vidéo s'arrêterait écran éteint. */
@Composable
private fun BackgroundCard(activity: MainActivity, ui: UiState) {
    val honor = Phone.isHonor || Phone.isHuawei
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF2A2140)), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.BatteryAlert, null, tint = Color(0xFFFFB547))
                Spacer(Modifier.width(8.dp))
                Text("Pour que la diffusion continue écran éteint", fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (honor) "${if (Phone.isHonor) "MagicOS" else "EMUI"} ferme les applis en arrière-plan. Autorise CastLibre une fois pour toutes :"
                else "Android peut mettre CastLibre en veille pendant une diffusion. Autorise-le une fois :",
                color = Color(0xFFC9C2DD), fontSize = 13.sp,
            )
            Spacer(Modifier.height(10.dp))
            if (!ui.batteryOk) Button(onClick = { activity.requestBatteryUnrestricted() }, modifier = Modifier.fillMaxWidth()) {
                Text("1. Batterie : sans restriction")
            }
            if (honor && !ui.launchTipDone) {
                OutlinedButton(onClick = { activity.openAppLaunchSettings() }, modifier = Modifier.fillMaxWidth()) {
                    Text("${if (ui.batteryOk) "" else "2. "}Lancement des applis : manuel")
                }
                Text("Dans la liste : CastLibre › désactive « Gérer automatiquement » › laisse « Lancement auto », « Lancement secondaire » et « Exécution en arrière-plan » activés.",
                    color = Color(0xFFC9C2DD), fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp))
                TextButton(onClick = { activity.dismissLaunchTip() }) { Text("C'est fait / plus tard") }
            }
        }
    }
}

@Composable
private fun TargetCard(engine: CastEngine, target: Target?, onPick: () -> Unit) {
    val scanning by engine.scanning.collectAsState()
    val count = engine.devices.collectAsState().value.size
    Card(
        onClick = onPick,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(Modifier.background(Brush.horizontalGradient(listOf(Color(0xFF1F3B7A), Color(0xFF16213D)))).padding(18.dp).fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).clip(CircleShape).background(Color(0x33FFFFFF)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Tv, null, tint = Color.White, modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(target?.label ?: "Aucune TV choisie", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val sub = when (target) {
                        is Target.Tv -> target.device.protocols.joinToString(" · ")
                        Target.Browser -> "Toute TV avec un navigateur"
                        null -> if (scanning) "Recherche des TV sur le Wi-Fi…" else "$count appareil(s) trouvé(s) — touche pour choisir"
                    }
                    Text(sub, color = Color(0xFFC7D2EA), fontSize = 13.sp)
                }
                if (scanning) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = Color.White)
                else Text("Changer", color = Color.White, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun Tile(icon: ImageVector, title: String, subtitle: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier, colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp)) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = color, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            Text(subtitle, color = Muted, fontSize = 12.sp, maxLines = 2)
        }
    }
}

@Composable
private fun BrowserHintCard(address: String, connectedLabel: String?) {
    Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Web, null, tint = Accent)
                Spacer(Modifier.width(8.dp))
                Text("Ta TV n'apparaît pas ? Mode universel", fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(6.dp))
            Text("Ouvre le navigateur Internet de la TV (ou de la box, console, Fire TV…) et tape :", color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Text(address.ifBlank { "connexion au Wi-Fi…" }, fontFamily = FontFamily.Monospace, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(Modifier.height(6.dp))
            if (connectedLabel != null) Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, null, tint = Ok, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("$connectedLabel connectée", color = Ok, fontSize = 13.sp)
            } else Text("Puis choisis « Navigateur de la TV » en haut.", color = Muted, fontSize = 13.sp)
        }
    }
}

// ------------------------------------------------------------------------------------------ Choix de la TV

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DevicePicker(engine: CastEngine, onDismiss: () -> Unit) {
    val devices by engine.devices.collectAsState()
    val scanning by engine.scanning.collectAsState()
    val target by engine.target.collectAsState()
    val address by engine.address.collectAsState()
    val client by engine.receiverClient.collectAsState()
    var showHelp by remember { mutableStateOf(false) }
    var manualIp by remember { mutableStateOf("") }
    var waitingIp by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { engine.scan() }
    // TV ajoutée par IP et choisie : on referme la liste.
    LaunchedEffect(target) { if (waitingIp != null && (target as? Target.Tv)?.device?.host == waitingIp) onDismiss() }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color(0xFF111726)) {
        LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 16.dp), contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Choisir la TV", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (scanning) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    else IconButton(onClick = { engine.scan() }) { Icon(Icons.Filled.Refresh, "Rechercher à nouveau") }
                }
                Spacer(Modifier.height(8.dp))
            }
            items(devices, key = { it.host }) { d ->
                DeviceRow(d, selected = (target as? Target.Tv)?.device?.host == d.host) { engine.select(Target.Tv(d)); onDismiss() }
            }
            if (devices.isEmpty()) item {
                Text(if (scanning) "Recherche sur le Wi-Fi…" else "Aucune TV trouvée sur ce Wi-Fi.", color = Muted, modifier = Modifier.padding(vertical = 12.dp))
            }
            item {
                Spacer(Modifier.height(8.dp))
                Card(
                    onClick = { engine.select(Target.Browser); onDismiss() },
                    colors = CardDefaults.cardColors(containerColor = if (target == Target.Browser) Color(0xFF1E3366) else CardBg),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Web, null, tint = Accent, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Navigateur de la TV", fontWeight = FontWeight.SemiBold)
                            Text("Marche avec toute TV/box qui a un navigateur. Sur la TV, ouvre : $address", color = Muted, fontSize = 12.sp)
                            Text(if (client != null) "✓ ${client!!.label} connectée" else "En attente de la TV…",
                                color = if (client != null) Ok else Muted, fontSize = 12.sp)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Ajouter une TV par son adresse IP", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("Adresse visible dans les réglages réseau de la TV (ex. 192.168.1.25).", color = Muted, fontSize = 12.sp)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    OutlinedTextField(
                        value = manualIp, onValueChange = { manualIp = it.filter { c -> c.isDigit() || c == '.' }.take(15) },
                        singleLine = true, modifier = Modifier.weight(1f), placeholder = { Text("192.168.1.…") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { waitingIp = manualIp.trim(); engine.addManualDevice(manualIp) }),
                    )
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton(onClick = { waitingIp = manualIp.trim(); engine.addManualDevice(manualIp) }, enabled = manualIp.count { it == '.' } == 3) {
                        Icon(Icons.Filled.Add, null); Text("Ajouter")
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { showHelp = !showHelp }) { Text(if (showHelp) "Masquer l'aide" else "Ma TV n'est pas dans la liste") }
                if (showHelp) Text(
                    "• Le téléphone et la TV doivent être sur le même Wi-Fi (pas en 4G, pas sur un Wi-Fi invité).\n" +
                        (if (Phone.isHonor || Phone.isHuawei) "• ${if (Phone.isHonor) "Honor" else "Huawei"} : désactive « Wi-Fi+ » (Paramètres › Wi-Fi › Wi-Fi+), qui bascule en données mobiles, et le mode « Économie d'énergie ».\n" else "") +
                        "• Coupe le VPN ou le « relais privé » le temps de caster.\n" +
                        "• Allume la TV (pas en veille) puis touche ⟳.\n" +
                        "• Samsung : Paramètres › Général › Gestionnaire de périphériques externes › Accès appareils : autoriser.\n" +
                        "• LG : Paramètres › Connexion › Partage d'écran / LG Connect Apps : activé.\n" +
                        "• Sony, Philips, Panasonic, Hisense, TCL : activer « DLNA », « Partage de contenu » ou « Renderer ».\n" +
                        "• Chromecast / Google TV / TV Android : détectés automatiquement.\n" +
                        "• Sinon : choisis « Navigateur de la TV » ci-dessus, ou la recopie d'écran.\n" +
                        "• Vieille TV sans Wi-Fi : il faut un boîtier (Chromecast, Fire TV…) ou un câble HDMI.",
                    color = Muted, fontSize = 13.sp, lineHeight = 19.sp,
                )
            }
        }
    }
}

@Composable
private fun DeviceRow(d: TvDevice, selected: Boolean, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = if (selected) Color(0xFF1E3366) else CardBg),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (d.hasCast) Icons.Filled.Cast else Icons.Filled.Tv, null, tint = if (d.canMedia) Accent else Muted, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(d.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val model = listOfNotNull(d.manufacturer?.takeIf { it != "Google Cast" }, d.model).joinToString(" ").ifBlank { d.host }
                Text(model, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    d.protocols.forEach { p ->
                        Text(p, fontSize = 11.sp, color = Color.White, modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFF26324F)).padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }
            if (selected) Icon(Icons.Filled.CheckCircle, null, tint = Ok)
        }
    }
}

// ------------------------------------------------------------------------------------------ YouTube

@Composable
private fun YouTubeDialog(engine: CastEngine, activity: MainActivity, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var text by remember {
        val clip = (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
            ?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
        mutableStateOf(clip?.takeIf { app.castlibre.core.YouTubeLinks.videoId(it) != null } ?: "")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("YouTube sur la TV") },
        text = {
            Column {
                Text("Colle le lien d'une vidéo, ou dans l'appli YouTube touche « Partager » › « Caster sur la TV ».", color = Muted, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = text, onValueChange = { text = it }, singleLine = true,
                    label = { Text("Lien YouTube") },
                    trailingIcon = {
                        IconButton(onClick = {
                            (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
                                ?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()?.let { text = it }
                        }) { Icon(Icons.Filled.ContentPaste, "Coller") }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { engine.castYouTube(text); onDismiss() }),
                )
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { activity.openYouTubeApp(); onDismiss() }) { Text("Chercher une vidéo dans YouTube") }
            }
        },
        confirmButton = { Button(onClick = { engine.castYouTube(text); onDismiss() }, enabled = text.isNotBlank()) { Text("Caster") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

// ------------------------------------------------------------------------------------------ Internet

private fun normalizeUrl(input: String): String {
    val t = input.trim()
    return when {
        t.startsWith("http://") || t.startsWith("https://") -> t
        !t.contains(' ') && t.contains('.') -> "https://$t"
        else -> "https://www.google.com/search?q=" + java.net.URLEncoder.encode(t, "UTF-8")
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun InternetScreen(engine: CastEngine, activity: MainActivity, ui: UiState) {
    var current by remember { mutableStateOf(ui.internetUrl ?: "https://www.google.com") }
    var field by remember { mutableStateOf(ui.internetUrl ?: "") }
    var progress by remember { mutableFloatStateOf(0f) }
    var web by remember { mutableStateOf<WebView?>(null) }
    var menu by remember { mutableStateOf(false) }
    val found = remember { mutableStateListOf<String>() }
    val main = remember { Handler(Looper.getMainLooper()) }

    fun addFound(u: String) {
        if (u.startsWith("blob:") || u.startsWith("data:")) return
        val clean = u.substringBefore('#')
        val mime = MediaRegistry.mimeFromName(clean) ?: return
        val k = MediaKind.fromMime(mime) ?: return
        if (k == MediaKind.IMAGE) return
        main.post { if (clean !in found) found.add(clean) }
    }
    fun scanPage() {
        web?.evaluateJavascript(
            "(function(){var r=[];var e=document.querySelectorAll('video,audio,source,a[href]');for(var i=0;i<e.length;i++){var s=e[i].currentSrc||e[i].src||e[i].href;if(s)r.push(s);}return JSON.stringify(r);})()"
        ) { json ->
            val str = runCatching { org.json.JSONTokener(json).nextValue() as? String }.getOrNull() ?: return@evaluateJavascript
            val a = runCatching { org.json.JSONArray(str) }.getOrNull() ?: return@evaluateJavascript
            for (i in 0 until a.length()) addFound(a.optString(i))
        }
    }

    BackHandler {
        val w = web
        if (w != null && w.canGoBack()) w.goBack() else ui.screen = Screen.HOME
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = field, onValueChange = { field = it }, singleLine = true, modifier = Modifier.weight(1f),
                placeholder = { Text("Adresse ou recherche") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { web?.loadUrl(normalizeUrl(field)) }),
            )
            IconButton(onClick = { web?.loadUrl(normalizeUrl(field)) }) { Icon(Icons.AutoMirrored.Filled.ArrowForward, "Aller") }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = { engine.showWebPage(current, false) }, label = { Text("Afficher sur la TV") }, leadingIcon = { Icon(Icons.Filled.Tv, null) })
            AssistChip(onClick = { engine.showWebPage(current, true) }, label = { Text("Plein écran TV") }, leadingIcon = { Icon(Icons.Filled.OpenInFull, null) })
            Box {
                AssistChip(onClick = { scanPage(); menu = true }, label = { Text("Vidéos de la page (${found.size})") }, leadingIcon = { Icon(Icons.Filled.VideoLibrary, null) })
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    if (found.isEmpty()) DropdownMenuItem(text = { Text("Aucune vidéo détectée. Lance la vidéo sur la page puis réessaie, ou utilise la recopie.") }, onClick = { menu = false })
                    found.forEach { u ->
                        DropdownMenuItem(text = { Text(u.substringAfterLast('/').take(60), maxLines = 1) }, onClick = {
                            menu = false
                            engine.castLink(u, web?.title ?: "", referer = current)
                        })
                    }
                }
            }
            AssistChip(onClick = { activity.requestMirror() }, label = { Text("Recopier l'écran") }, leadingIcon = { Icon(Icons.Filled.ScreenShare, null) })
        }
        if (progress in 0.01f..0.99f) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = true
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                            current = url; field = url
                            main.post { found.clear() }
                        }
                        override fun onPageFinished(view: WebView, url: String) { current = url; scanPage() }
                        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                            addFound(request.url.toString())
                            return null
                        }
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            val u = request.url.toString()
                            if (u.startsWith("http")) return false
                            return true // intent://, market://… ignorés
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView, newProgress: Int) { progress = newProgress / 100f }
                    }
                    loadUrl(normalizeUrl(current))
                    web = this
                }
            },
        )
    }
}

// ------------------------------------------------------------------------------------------ Recopie

@Composable
private fun MirrorScreen(engine: CastEngine, activity: MainActivity) {
    val mirroring by engine.mirroring.collectAsState()
    val address by engine.address.collectAsState()
    val client by engine.receiverClient.collectAsState()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Affiche tout l'écran du téléphone sur la TV : sites, applis, documents, jeux calmes…", fontSize = 15.sp)
        Text("Image seule (sans le son), avec un léger décalage. Pour les vidéos, préfère « Vidéos », « YouTube » ou « Internet ».", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))
        Card(colors = CardDefaults.cardColors(containerColor = CardBg), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("1. Sur la TV, ouvre le navigateur et tape :", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(address, fontFamily = FontFamily.Monospace, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(if (client != null) "✓ ${client!!.label} connectée" else "En attente de la TV…", color = if (client != null) Ok else Muted)
                Spacer(Modifier.height(14.dp))
                Text("2. Lance la recopie :", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                if (!mirroring) Button(onClick = { activity.requestMirror() }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.ScreenShare, null); Spacer(Modifier.width(8.dp)); Text("Démarrer la recopie")
                } else Button(onClick = { engine.stopMirror() }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE0566B))) {
                    Icon(Icons.Filled.Stop, null); Spacer(Modifier.width(8.dp)); Text("Arrêter la recopie")
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        HorizontalDivider(color = Color(0xFF263049))
        Spacer(Modifier.height(16.dp))
        Text("Recopie intégrée d'Android (avec le son)", fontWeight = FontWeight.SemiBold)
        Text("Si ta TV accepte Miracast / Smart View / Screen Mirroring (Samsung, LG, Sony, Philips, Hisense…) ou Chromecast, la projection intégrée d'Android donne une image fluide avec le son.",
            color = Muted, fontSize = 13.sp)
        if (Phone.isHonor || Phone.isHuawei) Text(
            "Sur ${if (Phone.isHonor) "Honor (MagicOS)" else "Huawei"} : glisse depuis le haut à droite pour ouvrir le Centre de contrôle, puis touche « Projection » et choisis la TV.",
            color = Color(0xFFFFD27A), fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = { activity.openNativeCast() }, modifier = Modifier.fillMaxWidth()) { Text("Ouvrir la projection d'Android") }
    }
}

// ------------------------------------------------------------------------------------------ Diaporama

@Composable
private fun SlidesScreen(engine: CastEngine, s: Slideshow) {
    val index by s.index.collectAsState()
    val auto by s.auto.collectAsState()
    val interval by s.intervalSec.collectAsState()
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(16.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
            val thumb = s.thumbnail(index)
            if (thumb != null) AsyncImage(model = thumb, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Description, null, tint = Muted, modifier = Modifier.size(64.dp))
                Text("Page ${index + 1}", fontSize = 22.sp)
            }
            Text("${index + 1} / ${s.count}", color = Color.White, modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
                .clip(RoundedCornerShape(8.dp)).background(Color(0x99000000)).padding(horizontal = 8.dp, vertical = 4.dp))
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            BigButton(Icons.Filled.SkipPrevious, "Précédente") { engine.prevSlide() }
            BigButton(if (auto) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (auto) "Pause diaporama" else "Diaporama", primary = true) { engine.setAuto(!auto) }
            BigButton(Icons.Filled.SkipNext, "Suivante") { engine.nextSlide() }
        }
        if (s.count > 1) Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("Défilement :", color = Muted, fontSize = 13.sp)
            listOf(3, 6, 10, 20).forEach { sec ->
                FilterChip(selected = interval == sec, onClick = { s.intervalSec.value = sec }, label = { Text("$sec s") }, modifier = Modifier.padding(start = 6.dp))
            }
        }
        if (s.count > 1 && s.thumbnail(0) != null) LazyRow(Modifier.padding(top = 8.dp).height(72.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed((0 until s.count).toList()) { _, i ->
                AsyncImage(
                    model = s.thumbnail(i), contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(8.dp))
                        .then(if (i == index) Modifier.background(Accent).padding(3.dp) else Modifier)
                        .clickable { engine.showSlide(i) },
                )
            }
        }
    }
}

@Composable
private fun BigButton(icon: ImageVector, label: String, primary: Boolean = false, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(onClick = onClick, shape = CircleShape, color = if (primary) Accent else CardBg, modifier = Modifier.size(if (primary) 68.dp else 56.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, label, tint = Color.White, modifier = Modifier.size(30.dp)) }
        }
        Text(label, fontSize = 11.sp, color = Muted, modifier = Modifier.padding(top = 4.dp))
    }
}

// ------------------------------------------------------------------------------------------ Lecture en cours

@Composable
private fun NowPlayingBar(engine: CastEngine, ui: UiState) {
    val now by engine.nowPlaying.collectAsState()
    val st by engine.status.collectAsState()
    val slides by engine.slideshow.collectAsState()
    val n = now ?: return
    var dragging by remember { mutableStateOf<Float?>(null) }
    Surface(color = Color(0xFF121A2E), tonalElevation = 6.dp) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(when (n.kind) {
                    NowKind.PHOTO -> Icons.Filled.Photo; NowKind.VIDEO -> Icons.Filled.Movie; NowKind.AUDIO -> Icons.Filled.MusicNote
                    NowKind.YOUTUBE -> Icons.Filled.SlowMotionVideo; NowKind.WEB -> Icons.Filled.Language; NowKind.MIRROR -> Icons.Filled.ScreenShare
                }, null, tint = Accent)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(n.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    val state = when (st?.state) {
                        PlayState.LOADING -> "chargement…"; PlayState.PLAYING -> "lecture"; PlayState.PAUSED -> "pause"
                        PlayState.STOPPED -> "terminé"; PlayState.ERROR -> "erreur"; else -> "envoyé"
                    }
                    Text("${n.target} · ${n.protocol} · $state", color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (n.kind == NowKind.PHOTO && ui.screen != Screen.SLIDES && slides != null) {
                    IconButton(onClick = { ui.screen = Screen.SLIDES }) { Icon(Icons.Filled.Photo, "Diaporama") }
                }
                IconButton(onClick = { engine.stopAll() }) { Icon(Icons.Filled.Close, "Arrêter") }
            }
            if (n.kind == NowKind.VIDEO || n.kind == NowKind.AUDIO) {
                val dur = st?.durationSec ?: 0.0
                val pos = st?.positionSec ?: 0.0
                if (dur > 0) {
                    Slider(
                        value = dragging ?: (pos / dur).toFloat().coerceIn(0f, 1f),
                        onValueChange = { dragging = it },
                        onValueChangeFinished = { dragging?.let { engine.seekTo(it * dur) }; dragging = null },
                    )
                    Row { Text(fmt(dragging?.let { it * dur } ?: pos), color = Muted, fontSize = 11.sp); Spacer(Modifier.weight(1f)); Text(fmt(dur), color = Muted, fontSize = 11.sp) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { engine.volumeStep(false) }) { Icon(Icons.Filled.VolumeDown, "Volume -") }
                    IconButton(onClick = { engine.seekBy(-10.0) }) { Icon(Icons.Filled.Replay10, "Reculer de 10 s") }
                    Surface(onClick = { engine.togglePlay() }, shape = CircleShape, color = Accent, modifier = Modifier.size(52.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(if (st?.state == PlayState.PLAYING) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Lecture/Pause", tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }
                    IconButton(onClick = { engine.seekBy(10.0) }) { Icon(Icons.Filled.Forward10, "Avancer de 10 s") }
                    IconButton(onClick = { engine.volumeStep(true) }) { Icon(Icons.Filled.VolumeUp, "Volume +") }
                }
            }
        }
    }
}

private fun fmt(sec: Double): String {
    val s = sec.toLong().coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}
