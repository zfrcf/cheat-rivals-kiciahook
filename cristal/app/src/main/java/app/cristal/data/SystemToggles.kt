package app.cristal.data

import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import app.cristal.services.CristalNotificationListener
import app.cristal.util.Launcher
import app.cristal.util.Permissions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Lecture et commande des réglages rapides (centre de contrôle). */
class SystemToggles(private val context: Context) {
    data class State(
        val wifi: Boolean = false,
        val bluetooth: Boolean = false,
        val data: Boolean = false,
        val airplane: Boolean = false,
        val torch: Boolean = false,
        val rotationLocked: Boolean = false,
        val dnd: Boolean = false,
        val brightness: Float = 0.5f,
        val volume: Float = 0.5f,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> get() = _state
    private val cam = context.getSystemService(CameraManager::class.java)
    private val audio = context.getSystemService(AudioManager::class.java)
    private var torchId: String? = null
    private var torchOn = false

    init {
        torchId = runCatching {
            cam.cameraIdList.firstOrNull { cam.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        }.getOrNull()
        runCatching {
            cam.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId == torchId) { torchOn = enabled; refresh() }
                }
            }, Handler(Looper.getMainLooper()))
        }
    }

    fun refresh() {
        val cr = context.contentResolver
        val wifi = runCatching { context.applicationContext.getSystemService(WifiManager::class.java).isWifiEnabled }.getOrDefault(false)
        @Suppress("DEPRECATION")
        val bt = runCatching { BluetoothAdapter.getDefaultAdapter()?.isEnabled == true }.getOrDefault(false)
        val nm = context.getSystemService(NotificationManager::class.java)
        val maxB = brightnessMax()
        _state.value = State(
            wifi = wifi,
            bluetooth = bt,
            data = Settings.Global.getInt(cr, "mobile_data", 1) == 1,
            airplane = Settings.Global.getInt(cr, Settings.Global.AIRPLANE_MODE_ON, 0) == 1,
            torch = torchOn,
            rotationLocked = Settings.System.getInt(cr, Settings.System.ACCELEROMETER_ROTATION, 1) == 0,
            dnd = nm.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL,
            brightness = (Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, maxB / 2).toFloat() / maxB).coerceIn(0f, 1f),
            volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC),
        )
    }

    private fun brightnessMax(): Int {
        val id = context.resources.getIdentifier("config_screenBrightnessSettingMaximum", "integer", "android")
        return if (id != 0) runCatching { context.resources.getInteger(id) }.getOrDefault(255).coerceAtLeast(1) else 255
    }

    @Suppress("DEPRECATION")
    fun toggleWifi(): Boolean {
        val wm = context.applicationContext.getSystemService(WifiManager::class.java)
        val ok = runCatching { wm.setWifiEnabled(!wm.isWifiEnabled) }.getOrDefault(false)
        if (!ok) Launcher.safeStart(context, Intent(Settings.ACTION_WIFI_SETTINGS))
        _state.value = _state.value.copy(wifi = !_state.value.wifi)
        return ok
    }

    @Suppress("DEPRECATION", "MissingPermission")
    fun toggleBluetooth(): Boolean {
        val a = BluetoothAdapter.getDefaultAdapter() ?: return false
        val ok = runCatching { if (a.isEnabled) a.disable() else a.enable() }.getOrDefault(false)
        if (!ok) Launcher.safeStart(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        _state.value = _state.value.copy(bluetooth = !_state.value.bluetooth)
        return ok
    }

    fun toggleTorch() {
        val id = torchId ?: return
        runCatching { cam.setTorchMode(id, !torchOn) }
    }

    fun setTorch(on: Boolean) { torchId?.let { runCatching { cam.setTorchMode(it, on) } } }

    /** true si la modification a été appliquée, false si une autorisation manque (réglage ouvert). */
    fun toggleRotationLock(): Boolean {
        if (!Permissions.writeSettings(context)) { Launcher.safeStart(context, Permissions.writeSettingsIntent(context)); return false }
        val locked = _state.value.rotationLocked
        Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (locked) 1 else 0)
        refresh(); return true
    }

    fun setBrightness(f: Float): Boolean {
        if (!Permissions.writeSettings(context)) return false
        val cr = context.contentResolver
        Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, (f.coerceIn(0.02f, 1f) * brightnessMax()).toInt())
        _state.value = _state.value.copy(brightness = f)
        return true
    }

    fun setVolume(f: Float) {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, (f.coerceIn(0f, 1f) * max).toInt(), 0)
        _state.value = _state.value.copy(volume = f)
    }

    fun toggleDnd(): Boolean {
        val on = !_state.value.dnd
        val filter = if (on) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL
        val nm = context.getSystemService(NotificationManager::class.java)
        val ok = when {
            nm.isNotificationPolicyAccessGranted -> { nm.setInterruptionFilter(filter); true }
            CristalNotificationListener.instance != null -> { CristalNotificationListener.instance?.requestInterruptionFilter(filter); true }
            else -> { Launcher.safeStart(context, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)); false }
        }
        if (ok) _state.value = _state.value.copy(dnd = on)
        return ok
    }

    fun openData() = Launcher.safeStart(context, Intent(Settings.ACTION_DATA_ROAMING_SETTINGS)) ||
        Launcher.safeStart(context, Intent(Settings.ACTION_WIRELESS_SETTINGS))
    fun openAirplane() = Launcher.safeStart(context, Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
}
