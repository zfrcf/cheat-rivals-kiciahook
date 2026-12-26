package app.craftlibre.android.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import app.craftlibre.android.R
import app.craftlibre.core.Etat
import app.craftlibre.core.Loader

/** Couleurs tirées des minerais : chacune a toujours le même sens dans l'appli. */
object C {
    val fond = Color(0xFF15181C)
    val pierre = Color(0xFF22272D)
    val pierreClaire = Color(0xFF2E353D)
    val creux = Color(0xFF0F1215)
    val texte = Color(0xFFF1F3F0)
    val discret = Color(0xFFA9B2BA)
    val herbe = Color(0xFF4E9A2F)
    val herbeVive = Color(0xFF8ED765)
    val redstone = Color(0xFFC03E32)
    val redstoneVive = Color(0xFFFF8E7F)
    val or = Color(0xFFFFCB45)
    val lapis = Color(0xFF7DB8FF)
}

val Pixel = FontFamily(Font(R.font.pixelify, FontWeight.Medium), Font(R.font.pixelify, FontWeight.Normal))

@Composable
fun ThemeCraftLibre(contenu: @Composable () -> Unit) {
    val couleurs = darkColorScheme(
        primary = C.herbeVive, onPrimary = Color.Black, secondary = C.or, onSecondary = Color.Black,
        background = C.fond, onBackground = C.texte, surface = C.pierre, onSurface = C.texte,
        surfaceVariant = C.pierreClaire, onSurfaceVariant = C.discret, error = C.redstoneVive, outline = Color(0xFF6B747E),
        surfaceContainerLow = C.pierre, surfaceContainer = C.pierre, surfaceContainerHigh = C.pierre, surfaceContainerHighest = C.pierreClaire,
    )
    val base = Typography()
    MaterialTheme(
        colorScheme = couleurs,
        typography = base.copy(
            headlineMedium = TextStyle(fontFamily = Pixel, fontSize = 28.sp, lineHeight = 32.sp),
            titleLarge = TextStyle(fontFamily = Pixel, fontSize = 22.sp, lineHeight = 26.sp),
            titleMedium = TextStyle(fontFamily = Pixel, fontSize = 18.sp, lineHeight = 22.sp),
        ),
    ) { CompositionLocalProvider(LocalContentColor provides C.texte, content = contenu) }
}

/** Rectangle aux coins mordus d'un pixel, comme découpé dans une texture. */
class CoinsPixel(private val pas: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val p = with(density) { pas.toPx() }.coerceAtMost(minOf(size.width, size.height) / 4)
        val (w, h) = size
        return Outline.Generic(Path().apply {
            moveTo(p, 0f); lineTo(w - p, 0f); lineTo(w - p, p); lineTo(w, p); lineTo(w, h - p); lineTo(w - p, h - p); lineTo(w - p, h)
            lineTo(p, h); lineTo(p, h - p); lineTo(0f, h - p); lineTo(0f, p); lineTo(p, p); close()
        })
    }
}

/** Fond en relief : arête claire en haut, ombre en bas. Enfoncé, le relief s'inverse. */
fun Modifier.relief(couleur: Color, enfonce: Boolean = false): Modifier = clip(CoinsPixel(3.dp)).drawWithContent {
    val e = 3.dp.toPx()
    drawRect(couleur)
    val haut = if (enfonce) Color.Black.copy(alpha = .28f) else Color.White.copy(alpha = .20f)
    val bas = if (enfonce) Color.White.copy(alpha = .10f) else Color.Black.copy(alpha = .30f)
    drawRect(haut, Offset.Zero, Size(size.width, e))
    drawRect(bas, Offset(0f, size.height - e), Size(size.width, e))
    drawContent()
}

fun Modifier.panneau(couleur: Color = C.pierre): Modifier = clip(CoinsPixel(3.dp)).background(couleur)

// ---- Icônes en pixels ---------------------------------------------------------------------

private val palette = mapOf(
    'y' to 0xFFD99A1C, 'Y' to 0xFFFFD84A, 'b' to 0xFF7C8CC9, 'B' to 0xFFD7DFFF, 'w' to 0xFFB9C2CC, 'W' to 0xFFF4F7FA, 'u' to 0xFF2F6FC2, 'U' to 0xFF5CA8F2,
    'g' to 0xFF6B747E, 'G' to 0xFFA3ADB8, 'k' to 0xFF11151A, 'r' to 0xFFA82C26, 'R' to 0xFFEC5A4A, 'n' to 0xFF6E4A2B, 'N' to 0xFFB07C48, 'e' to 0xFF3F8F35, 'E' to 0xFF7BCB55,
    'c' to 0xFF1F9C93, 'C' to 0xFF7DEBDD, 't' to 0xFF12655C, 'T' to 0xFF2FB39F, 'p' to 0xFF7B3FB0, 'P' to 0xFFC489F0, 'o' to 0xFFC2601B, 'O' to 0xFFF59A45,
).mapValues { Color(it.value) }

private var dessins: Map<String, List<String>>? = null

@Composable
private fun dessin(nom: String): List<String> {
    val c = LocalContext.current
    val tous = dessins ?: c.assets.open("icones.txt").use { it.readBytes().decodeToString() }.trim().split("\n\n")
        .associate { b -> b.lines().let { it[0] to it.drop(1) } }.also { dessins = it }
    return tous[nom] ?: tous.getValue("bloc")
}

@Composable
fun Icone(nom: String, taille: Dp, modifier: Modifier = Modifier, teinte: Color? = null) {
    val d = dessin(nom)
    Canvas(modifier.size(taille)) {
        val p = size.width / 12f
        d.forEachIndexed { y, ligne ->
            ligne.forEachIndexed { x, c ->
                // Un demi-pixel de recouvrement évite les fentes entre carrés.
                if (c != '.') drawRect(teinte ?: palette.getValue(c), Offset(x * p, y * p), Size(p + .6f, p + .6f))
            }
        }
    }
}

fun Loader.icone() = when (this) {
    Loader.PAPER -> "papier"; Loader.PURPUR -> "amethyste"; Loader.FABRIC -> "toile"; Loader.QUILT -> "patchwork"
    Loader.NEOFORGE -> "renard"; Loader.FORGE -> "enclume"; Loader.VANILLA -> "bloc"
}

// ---- Briques d'interface ------------------------------------------------------------------

@Composable
fun Bouton(texte: String, onClick: () -> Unit, modifier: Modifier = Modifier, icone: String? = null, couleur: Color = C.herbe, actif: Boolean = true) {
    val source = remember { MutableInteractionSource() }
    val appuye by source.collectIsPressedAsState()
    Row(
        modifier.heightIn(min = 52.dp).relief(if (actif) couleur else C.pierreClaire, appuye)
            .clickable(source, null, enabled = actif, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icone != null) { Icone(icone, 24.dp); Spacer(Modifier.width(10.dp)) }
        Text(texte, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = if (actif) Color.White else C.discret, textAlign = TextAlign.Center)
    }
}

@Composable
fun BoutonIcone(icone: String, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, couleur: Color = C.pierreClaire, taille: Dp = 48.dp, actif: Boolean = true) {
    val source = remember { MutableInteractionSource() }
    val appuye by source.collectIsPressedAsState()
    Box(
        modifier.size(taille).relief(couleur, appuye).semantics { contentDescription = description }
            .clickable(source, null, enabled = actif, role = Role.Button, onClick = onClick).alpha(if (actif) 1f else .45f),
        contentAlignment = Alignment.Center,
    ) { Icone(icone, taille / 2) }
}

@Composable
fun Titre(texte: String, modifier: Modifier = Modifier, valeur: String? = null) = Row(modifier.fillMaxWidth().padding(top = 20.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(texte, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
    // Les chiffres de la police en pixels se confondent (2, 6, 8) : toute valeur est en police normale.
    if (valeur != null) Text(valeur, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = C.herbeVive)
}

@Composable
fun Aide(texte: String, modifier: Modifier = Modifier, couleur: Color = C.discret) = Text(texte, modifier, color = couleur, fontSize = 14.sp, lineHeight = 20.sp)

@Composable
fun BarreHaut(titre: String, retour: (() -> Unit)? = null, droite: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(end = 16.dp, start = if (retour == null) 16.dp else 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (retour != null) {
            Box(Modifier.size(48.dp).semantics { contentDescription = "Retour" }.clickable(role = Role.Button, onClick = retour), contentAlignment = Alignment.Center) { Text("‹", fontSize = 34.sp, color = C.texte) }
        }
        Text(titre, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        droite()
    }
}

/** Une option à cocher parmi plusieurs, en gros carreau. */
@Composable
fun Carreau(texte: String, choisi: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icone: String? = null) {
    Row(
        modifier.heightIn(min = 48.dp).relief(if (choisi) C.herbe else C.pierreClaire, choisi)
            .clickable(role = Role.RadioButton, onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icone != null) { Icone(icone, 22.dp); Spacer(Modifier.width(8.dp)) }
        Text(texte, fontSize = 15.sp, fontWeight = if (choisi) FontWeight.SemiBold else FontWeight.Normal, textAlign = TextAlign.Center, color = C.texte)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Choix(options: List<Pair<T, String>>, valeur: T?, onChoix: (T) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (v, nom) -> Carreau(nom, v == valeur, { onChoix(v) }) }
    }
}

@Composable
fun Interrupteur(titre: String, detail: String?, valeur: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().clickable(role = Role.Switch) { onChange(!valeur) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(titre, fontSize = 16.sp)
            if (detail != null) Aide(detail)
        }
        Levier(valeur)
    }
}

/** Un levier plutôt qu'une pastille ronde : même vocabulaire que le reste. */
@Composable
fun Levier(valeur: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.size(56.dp, 30.dp).clip(CoinsPixel(3.dp)).background(if (valeur) C.herbe else C.creux).padding(4.dp), contentAlignment = if (valeur) Alignment.CenterEnd else Alignment.CenterStart) {
        Box(Modifier.size(24.dp, 22.dp).relief(if (valeur) Color.White else Color(0xFF6B747E)))
    }
}

@Composable
fun Saisie(valeur: String, onChange: (String) -> Unit, etiquette: String, modifier: Modifier = Modifier, exemple: String = "", clavier: KeyboardOptions = KeyboardOptions.Default, actions: KeyboardActions = KeyboardActions.Default, lignes: Int = 1) {
    OutlinedTextField(
        valeur, onChange, modifier.fillMaxWidth(), label = { Text(etiquette) }, placeholder = { Text(exemple, color = C.discret) },
        singleLine = lignes == 1, minLines = lignes, keyboardOptions = clavier, keyboardActions = actions, shape = CoinsPixel(3.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = C.creux, unfocusedContainerColor = C.creux, unfocusedBorderColor = C.pierreClaire, focusedBorderColor = C.herbeVive, focusedLabelColor = C.herbeVive),
    )
}

@Composable
fun BarreProgres(fraction: Float, modifier: Modifier = Modifier) {
    if (fraction < 0) LinearProgressIndicator(modifier.fillMaxWidth().height(8.dp), color = C.herbeVive, trackColor = C.creux, strokeCap = StrokeCap.Butt)
    else Box(modifier.fillMaxWidth().height(8.dp).background(C.creux)) { Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).background(C.herbeVive)) }
}

@Composable
fun Encart(texte: String, icone: String = "bombe", couleur: Color = Color(0xFF43241F), modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().panneau(couleur).padding(14.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Icone(icone, 26.dp); Spacer(Modifier.width(12.dp))
            Text(texte, Modifier.weight(1f), fontSize = 15.sp, lineHeight = 21.sp)
        }
        if (action != null) { Spacer(Modifier.height(12.dp)); action() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Feuille(onFermer: () -> Unit, contenu: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onFermer, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = CoinsPixel(4.dp), containerColor = C.pierre, contentColor = C.texte,
        dragHandle = { Box(Modifier.padding(vertical = 10.dp).size(40.dp, 4.dp).background(C.discret.copy(alpha = .5f))) },
    ) { Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp).navigationBarsPadding().imePadding(), content = contenu) }
}

@Composable
fun Confirmer(titre: String, texte: String, oui: String, onOui: () -> Unit, onNon: () -> Unit) = AlertDialog(
    onDismissRequest = onNon, containerColor = C.pierre, shape = CoinsPixel(4.dp),
    title = { Text(titre, style = MaterialTheme.typography.titleLarge) }, text = { Text(texte, fontSize = 15.sp, lineHeight = 21.sp, color = C.texte) },
    confirmButton = { Bouton(oui, onOui, couleur = C.redstone) },
    dismissButton = { TextButton(onNon, Modifier.height(52.dp)) { Text("Annuler", color = C.texte, fontSize = 16.sp) } },
)

fun Etat.mot() = when (this) {
    Etat.ARRETE -> "Éteint"; Etat.DEMARRAGE -> "Démarre…"; Etat.EN_LIGNE -> "En ligne"; Etat.ARRET -> "S'arrête…"; Etat.PLANTE -> "Planté"
}
fun Etat.couleur() = when (this) {
    Etat.ARRETE -> C.discret; Etat.DEMARRAGE, Etat.ARRET -> C.or; Etat.EN_LIGNE -> C.herbeVive; Etat.PLANTE -> C.redstoneVive
}

@Composable
fun Voyant(etat: Etat) = Row(verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(10.dp).background(etat.couleur()))
    Spacer(Modifier.width(7.dp))
    Text(etat.mot(), color = etat.couleur(), fontSize = 14.sp, fontWeight = FontWeight.Medium)
}

fun go(mo: Int): String = if (mo % 1024 == 0) "${mo / 1024} Go" else "%.1f Go".format(java.util.Locale.FRANCE, mo / 1024f)
fun octets(o: Long): String = when {
    o >= 1_000_000_000 -> "%.1f Go".format(java.util.Locale.FRANCE, o / 1e9)
    o >= 1_000_000 -> "${o / 1_000_000} Mo"
    else -> "${o / 1000} Ko"
}
