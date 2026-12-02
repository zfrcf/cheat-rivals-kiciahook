package app.cristal.ui.panels

import android.content.Intent
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenLockRotation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cristal.CristalApp
import app.cristal.services.CristalAccessibilityService
import app.cristal.ui.home.IconImage
import app.cristal.ui.theme.CristalColors
import app.cristal.ui.theme.Inter
import app.cristal.util.Permissions

private val Tile = Color(0x47FFFFFF)
private val TileOff = Color(0x33000000)

/** Centre de contrôle : modules en grille, inspiré d'iOS 18. */
@Composable
fun ControlCenter(service: CristalAccessibilityService) {
    val app = CristalApp.instance
    val toggles = app.toggles
    val s by toggles.state.collectAsState()
    val ctx = service

    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 26.dp)) {
        val gap = 14.dp
        val unit = (maxWidth - gap * 3) / 4
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                // Connectivité
                Box(Modifier.size(unit * 2 + gap).clip(RoundedCornerShape(28.dp)).background(Tile).padding(12.dp)) {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            RoundToggle(Icons.Filled.AirplanemodeActive, s.airplane, CristalColors.Orange) { toggles.openAirplane(); service.closePanel() }
                            RoundToggle(Icons.Filled.SignalCellularAlt, s.data, CristalColors.Green) { toggles.openData(); service.closePanel() }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            RoundToggle(Icons.Filled.Wifi, s.wifi, CristalColors.Blue) { if (!toggles.toggleWifi()) service.closePanel() }
                            RoundToggle(Icons.Filled.Bluetooth, s.bluetooth, CristalColors.Blue) { if (!toggles.toggleBluetooth()) service.closePanel() }
                        }
                    }
                }
                MediaTile(service, Modifier.size(unit * 2 + gap))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        SquareToggle(Icons.Filled.ScreenLockRotation, s.rotationLocked, CristalColors.Red, unit) { if (!toggles.toggleRotationLock()) service.closePanel() }
                        SquareToggle(Icons.Filled.Bedtime, s.dnd, CristalColors.Purple, unit) { if (!toggles.toggleDnd()) service.closePanel() }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        val mode by app.prefs.themeMode.flow.collectAsState()
                        SquareToggle(Icons.Filled.Contrast, mode == "sombre", Color.White, unit, onColor = Color.Black) {
                            app.prefs.themeMode.value = if (mode == "sombre") "clair" else "sombre"
                        }
                        SquareToggle(Icons.Filled.Settings, false, Color.White, unit) { service.launchAndClose(Intent(Settings.ACTION_SETTINGS)) }
                    }
                }
                VerticalSlider(Icons.Filled.LightMode, s.brightness, unit, unit * 2 + gap) { f ->
                    if (!toggles.setBrightness(f)) { service.launchAndClose(Permissions.writeSettingsIntent(ctx)); false } else true
                }
                VerticalSlider(Icons.Filled.VolumeUp, s.volume, unit, unit * 2 + gap) { f -> toggles.setVolume(f); true }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                RoundAction(Icons.Filled.FlashlightOn, s.torch, unit) { toggles.toggleTorch() }
                RoundAction(Icons.Filled.Timer, false, unit) { service.launchAndClose(Intent(android.provider.AlarmClock.ACTION_SET_TIMER)) }
                RoundAction(Icons.Filled.Calculate, false, unit) {
                    service.launchAndClose(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR))
                }
                RoundAction(Icons.Filled.PhotoCamera, false, unit) { service.launchAndClose(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) }
            }
        }
    }
}

@Composable
private fun RoundToggle(icon: ImageVector, on: Boolean, color: Color, onClick: () -> Unit) {
    Box(Modifier.size(56.dp).clip(CircleShape).background(if (on) color else Color(0x40FFFFFF)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun SquareToggle(icon: ImageVector, on: Boolean, color: Color, size: Dp, onColor: Color = Color.White, onClick: () -> Unit) {
    Box(Modifier.size(size).clip(RoundedCornerShape(20.dp)).background(if (on) color else Tile).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (on) (if (color == Color.White) onColor else Color.White) else Color.White, modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun RoundAction(icon: ImageVector, on: Boolean, size: Dp, onClick: () -> Unit) {
    Box(Modifier.size(size).clip(CircleShape).background(if (on) Color.White else Tile).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (on) CristalColors.Blue else Color.White, modifier = Modifier.size(28.dp))
    }
}

/** Curseur vertical (luminosité, volume) : glisser vers le haut ou le bas. */
@Composable
private fun VerticalSlider(icon: ImageVector, value: Float, width: Dp, height: Dp, onChange: (Float) -> Boolean) {
    val v = remember { mutableFloatStateOf(value) }
    Box(
        Modifier.size(width, height).clip(RoundedCornerShape(24.dp)).background(Tile)
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, dy ->
                    change.consume()
                    val nv = (v.floatValue - dy / size.height).coerceIn(0f, 1f)
                    if (onChange(nv)) v.floatValue = nv
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { o -> val nv = (1f - o.y / size.height).coerceIn(0f, 1f); if (onChange(nv)) v.floatValue = nv }
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(v.floatValue).background(Color.White))
        Icon(icon, null, tint = if (v.floatValue > 0.12f) Color(0xFF8E8E93) else Color.White, modifier = Modifier.padding(bottom = 16.dp).size(28.dp))
    }
}

@Composable
private fun MediaTile(service: CristalAccessibilityService, modifier: Modifier) {
    val app = CristalApp.instance
    val media by app.media.media.collectAsState()
    Column(modifier.clip(RoundedCornerShape(28.dp)).background(Tile).padding(14.dp)) {
        val m = media
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(Color(0x40FFFFFF)).clickable { app.media.openApp(); service.closePanel() }, contentAlignment = Alignment.Center) {
                if (m?.art != null) Image(m.art.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else if (m != null) IconImage(app.apps.byPackage(m.packageName), 44.dp, null)
                else Icon(Icons.Filled.MusicNote, null, tint = Color.White)
            }
        }
        Spacer(Modifier.weight(1f))
        Text(m?.title?.ifBlank { null } ?: "Pas de lecture", color = Color.White, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(m?.artist ?: "", color = Color(0xB3FFFFFF), fontFamily = Inter, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(30.dp).clickable { app.media.previous() })
            Icon(if (m?.playing == true) Icons.Filled.Pause else Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(36.dp).clickable { app.media.playPause() })
            Icon(Icons.Filled.SkipNext, null, tint = Color.White, modifier = Modifier.size(30.dp).clickable { app.media.next() })
        }
    }
}
