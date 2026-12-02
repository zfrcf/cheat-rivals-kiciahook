package app.cristal.ui.panels

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** État partagé des panneaux tirés depuis le haut de l'écran. */
object Panels {
    enum class Kind { CONTROLE, NOTIFICATIONS }
    var kind by mutableStateOf<Kind?>(null)
    val progress = Animatable(0f)
    var close: () -> Unit = {}
}
