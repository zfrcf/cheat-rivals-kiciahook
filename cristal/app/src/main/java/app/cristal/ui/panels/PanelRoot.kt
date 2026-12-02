package app.cristal.ui.panels

import android.content.Intent
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cristal.CristalApp
import app.cristal.services.CristalAccessibilityService
import app.cristal.ui.home.rememberNow
import app.cristal.ui.theme.Inter
import app.cristal.ui.theme.InterDisplay
import app.cristal.ui.theme.WallpaperBackground
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

/** Racine des panneaux superposés : suit la progression du geste, se ferme par balayage vers le haut. */
@Composable
fun PanelRoot(service: CristalAccessibilityService) {
    val kind = Panels.kind ?: return
    val progress = Panels.progress.value
    val scope = rememberCoroutineScope()
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .pointerInput(kind) { detectTapGestures { service.closePanel() } }
            .pointerInput(kind) {
                detectVerticalDragGestures(
                    onDragEnd = { if (Panels.progress.value < 0.75f) service.closePanel() else service.settleOpen() },
                ) { change, dy ->
                    if (dy < 0 || Panels.progress.value < 1f) {
                        change.consume()
                        scope.launch { Panels.progress.snapTo((Panels.progress.value + dy / (size.height * 0.5f)).coerceIn(0f, 1f)) }
                    }
                }
            }
    ) {
        val h = constraints.maxHeight.toFloat()
        when (kind) {
            Panels.Kind.CONTROLE -> {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = progress }.background(Color(0xB3000000)))
                Column(
                    Modifier.fillMaxSize().padding(top = 70.dp).graphicsLayer {
                        alpha = progress; val s = 0.9f + 0.1f * progress; scaleX = s; scaleY = s
                        translationY = -(1f - progress) * 120f
                    }
                ) {
                    ControlCenter(service)
                }
            }
            Panels.Kind.NOTIFICATIONS -> {
                Box(Modifier.fillMaxSize().graphicsLayer { translationY = -(1f - progress) * h }) {
                    WallpaperBackground(dim = 0.2f)
                    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                        NotificationStack(
                            Modifier.weight(1f).fillMaxWidth(),
                            onOpened = { service.closePanel() },
                            header = { BigClock(Modifier.padding(top = 56.dp, bottom = 18.dp)) },
                        )
                        BottomShortcuts(service)
                    }
                }
            }
        }
    }
}

@Composable
fun BigClock(modifier: Modifier = Modifier) {
    val now = rememberNow(1000)
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(SimpleDateFormat("EEEE d MMMM", Locale.FRANCE).format(now.time).replaceFirstChar { it.uppercase() },
            color = Color.White, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
        Text(SimpleDateFormat("HH:mm", Locale.FRANCE).format(now.time), color = Color.White, fontFamily = InterDisplay, fontWeight = FontWeight.SemiBold, fontSize = 92.sp)
    }
}

@Composable
fun BottomShortcuts(service: CristalAccessibilityService) {
    val toggles = CristalApp.instance.toggles
    val s by toggles.state.collectAsState()
    Row(Modifier.fillMaxWidth().padding(horizontal = 36.dp, vertical = 20.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        CircleShortcut(Icons.Filled.FlashlightOn, s.torch) { toggles.toggleTorch() }
        Box(Modifier.size(134.dp, 5.dp).clip(RoundedCornerShape(50)).background(Color.White))
        CircleShortcut(Icons.Filled.PhotoCamera, false) { service.launchAndClose(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) }
    }
}

@Composable
fun CircleShortcut(icon: androidx.compose.ui.graphics.vector.ImageVector, on: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(50.dp).clip(CircleShape).background(if (on) Color.White else Color(0x66000000)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (on) Color.Black else Color.White, modifier = Modifier.size(24.dp))
    }
}
