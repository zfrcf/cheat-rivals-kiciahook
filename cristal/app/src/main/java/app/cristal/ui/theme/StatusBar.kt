package app.cristal.ui.theme

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.telephony.TelephonyManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cristal.ui.home.rememberBattery
import app.cristal.ui.home.rememberNow
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Locale

/** Barre d'état façon iOS (dessin original) : heure à gauche, réseau et batterie à droite. */
@Composable
fun CristalStatusBar(color: Color = Color.White, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val now = rememberNow(1000)
    val (level, charging) = rememberBattery()
    val net by produceState(Pair(false, 0)) {
        while (true) {
            val cm = ctx.getSystemService(ConnectivityManager::class.java)
            val caps = runCatching { cm.getNetworkCapabilities(cm.activeNetwork) }.getOrNull()
            val wifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            val sig = runCatching { ctx.getSystemService(TelephonyManager::class.java).signalStrength?.level }.getOrNull() ?: 0
            value = wifi to sig
            delay(5000)
        }
    }
    Row(modifier.fillMaxWidth().height(30.dp).padding(horizontal = 28.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(SimpleDateFormat("HH:mm", Locale.FRANCE).format(now.time), color = color, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Spacer(Modifier.weight(1f))
        Canvas(Modifier.size(18.dp, 11.dp)) {
            val bw = size.width / 5.5f
            for (i in 0 until 4) {
                val bh = size.height * (i + 1) / 4f
                drawRoundRect(if (i < net.second) color else color.copy(alpha = 0.3f), Offset(i * bw * 1.45f, size.height - bh), Size(bw, bh), CornerRadius(bw / 3))
            }
        }
        if (net.first) { Spacer(Modifier.width(5.dp)); Icon(Icons.Filled.Wifi, null, tint = color, modifier = Modifier.size(16.dp)) }
        Spacer(Modifier.width(6.dp))
        Box(contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(26.dp, 12.dp)) {
                val body = Size(size.width - 3.dp.toPx(), size.height)
                drawRoundRect(color.copy(alpha = 0.4f), Offset.Zero, body, CornerRadius(3.5.dp.toPx()), style = Stroke(1.dp.toPx()))
                val fill = (level.coerceIn(0, 100) / 100f) * (body.width - 4.dp.toPx())
                val fc = when { charging -> Color(0xFF34C759); level in 0..20 -> Color(0xFFFF3B30); else -> color }
                drawRoundRect(fc, Offset(2.dp.toPx(), 2.dp.toPx()), Size(fill, body.height - 4.dp.toPx()), CornerRadius(2.dp.toPx()))
                drawRoundRect(color.copy(alpha = 0.4f), Offset(body.width + 1.dp.toPx(), size.height * 0.33f), Size(1.5.dp.toPx(), size.height * 0.34f), CornerRadius(1f))
            }
        }
    }
}
