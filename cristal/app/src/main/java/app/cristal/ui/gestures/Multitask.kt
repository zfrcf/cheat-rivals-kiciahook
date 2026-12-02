package app.cristal.ui.gestures

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cristal.CristalApp
import app.cristal.ui.home.IconImage
import app.cristal.ui.panels.appLabel
import app.cristal.ui.theme.Inter
import app.cristal.ui.theme.WallpaperBackground
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Multitâche en cartes. Android ne donne pas les miniatures des apps sans droits système :
 * chaque carte montre l'icône et le nom de l'app. Glisser une carte vers le haut la ferme.
 */
@Composable
fun MultitaskScreen(recents: List<String>, onOpen: (String) -> Unit, onClose: (String) -> Unit, onDismiss: () -> Unit) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f) }
    val state = rememberLazyListState()
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = appear.value }.pointerInput(Unit) { detectTapGestures { onDismiss() } }) {
        WallpaperBackground(dim = 0.45f)
        if (recents.isEmpty()) {
            Text("Aucune app récente", color = Color.White, fontFamily = Inter, fontSize = 18.sp, modifier = Modifier.align(Alignment.Center))
        }
        LazyRow(
            Modifier.fillMaxWidth().align(Alignment.Center).height(520.dp),
            state = state,
            contentPadding = PaddingValues(horizontal = 56.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            reverseLayout = true,
        ) {
            items(recents, key = { it }) { pkg -> Card(pkg, onOpen, onClose) }
        }
    }
}

@Composable
private fun Card(pkg: String, onOpen: (String) -> Unit, onClose: (String) -> Unit) {
    val app = CristalApp.instance.apps.byPackage(pkg)
    val off = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Column(
        Modifier.width(250.dp).offset { IntOffset(0, off.value.roundToInt()) }
            .graphicsLayer { alpha = 1f + (off.value / 900f).coerceIn(-1f, 0f) }
            .pointerInput(pkg) {
                detectVerticalDragGestures(onDragEnd = {
                    scope.launch {
                        if (off.value < -220f) { off.animateTo(-1600f); onClose(pkg) } else off.animateTo(0f)
                    }
                }) { c, dy -> c.consume(); scope.launch { off.snapTo((off.value + dy).coerceAtMost(40f)) } }
            }
            .pointerInput(pkg) { detectTapGestures { onOpen(pkg) } },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)) {
            IconImage(app, 30.dp, null)
            Spacer(Modifier.width(8.dp))
            Text(appLabel(pkg), color = Color.White, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1)
        }
        Box(
            Modifier.fillMaxWidth().height(460.dp).clip(RoundedCornerShape(34.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFF7F7FA), Color(0xFFDADAE2)))),
            contentAlignment = Alignment.Center,
        ) { IconImage(app, 96.dp, null) }
    }
}
