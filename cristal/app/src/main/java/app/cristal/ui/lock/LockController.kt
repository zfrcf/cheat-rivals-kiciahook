package app.cristal.ui.lock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.telephony.PhoneStateListener
import android.telephony.TelephonyManager
import app.cristal.CristalApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Affiche l'écran de verrouillage Cristal à l'extinction de l'écran (prêt au réveil),
 * et le retire pendant les appels. Le verrouillage sécurisé reste celui d'EMUI.
 */
object LockController {
    private val _callState = MutableStateFlow(TelephonyManager.CALL_STATE_IDLE)
    val callState: StateFlow<Int> get() = _callState
    private var registered = false

    fun register(context: Context) {
        if (registered) return
        registered = true
        val app = context.applicationContext
        app.registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                when (i.action) {
                    Intent.ACTION_SCREEN_OFF -> if (shouldShow()) show(app)
                    Intent.ACTION_USER_PRESENT -> LockScreenActivity.current?.onUnlocked()
                }
            }
        }, IntentFilter().apply { addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_USER_PRESENT) })
        runCatching {
            @Suppress("DEPRECATION")
            app.getSystemService(TelephonyManager::class.java).listen(object : PhoneStateListener() {
                @Deprecated("API 31")
                override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                    _callState.value = state
                    if (state != TelephonyManager.CALL_STATE_IDLE) LockScreenActivity.current?.finishQuietly()
                }
            }, PhoneStateListener.LISTEN_CALL_STATE)
        }
    }

    private fun shouldShow() = CristalApp.instance.prefs.modLockscreen.value &&
        app.cristal.util.Features.CURRENT_STEP >= 3 &&
        _callState.value == TelephonyManager.CALL_STATE_IDLE

    fun show(context: Context) {
        runCatching {
            context.startActivity(Intent(context, LockScreenActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS))
        }
    }
}
