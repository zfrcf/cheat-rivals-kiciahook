package app.cristal.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

data class Hour(val time: String, val temp: Int, val code: Int)
data class Day(val name: String, val min: Int, val max: Int, val code: Int)
data class WeatherData(val place: String, val temp: Int, val code: Int, val isDay: Boolean, val min: Int, val max: Int, val hours: List<Hour>, val days: List<Day>, val at: Long)

/** Météo via Open-Meteo (service public sans clé). Position approximative si autorisée, sinon la ville des réglages. */
class Weather(private val context: Context, private val prefs: Prefs) {
    private val _data = MutableStateFlow<WeatherData?>(null)
    val data: StateFlow<WeatherData?> get() = _data
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> get() = _error
    private val mutex = Mutex()

    suspend fun refresh(force: Boolean = false) = mutex.withLock {
        val cur = _data.value
        if (!force && cur != null && System.currentTimeMillis() - cur.at < 30 * 60_000) return@withLock
        withContext(Dispatchers.IO) {
            runCatching {
                val (lat, lon, place) = locate() ?: run { _error.value = "Choisissez une ville dans Réglages Cristal → Météo"; return@runCatching }
                val url = "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f".format(Locale.US, lat, lon) +
                    "&current=temperature_2m,weather_code,is_day&hourly=temperature_2m,weather_code" +
                    "&daily=temperature_2m_max,temperature_2m_min,weather_code&forecast_days=7&timezone=auto"
                val o = JSONObject(get(url))
                val c = o.getJSONObject("current")
                val h = o.getJSONObject("hourly"); val ht = h.getJSONArray("time"); val htemp = h.getJSONArray("temperature_2m"); val hcode = h.getJSONArray("weather_code")
                val nowIso = c.getString("time").take(13)
                var start = 0
                for (i in 0 until ht.length()) if (ht.getString(i).take(13) >= nowIso) { start = i; break }
                val hours = (start until (start + 6).coerceAtMost(ht.length())).map { i ->
                    Hour(if (i == start) "Maint." else ht.getString(i).substring(11, 13) + " h", Math.round(htemp.getDouble(i)).toInt(), hcode.getInt(i))
                }
                val d = o.getJSONObject("daily"); val dt = d.getJSONArray("time")
                val names = listOf("Dim.", "Lun.", "Mar.", "Mer.", "Jeu.", "Ven.", "Sam.")
                val days = (0 until dt.length()).map { i ->
                    val cal = java.util.Calendar.getInstance().apply { time = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dt.getString(i))!! }
                    Day(if (i == 0) "Auj." else names[cal.get(java.util.Calendar.DAY_OF_WEEK) - 1],
                        Math.round(d.getJSONArray("temperature_2m_min").getDouble(i)).toInt(),
                        Math.round(d.getJSONArray("temperature_2m_max").getDouble(i)).toInt(),
                        d.getJSONArray("weather_code").getInt(i))
                }
                _data.value = WeatherData(place, Math.round(c.getDouble("temperature_2m")).toInt(), c.getInt("weather_code"), c.optInt("is_day", 1) == 1,
                    days.firstOrNull()?.min ?: 0, days.firstOrNull()?.max ?: 0, hours, days, System.currentTimeMillis())
                _error.value = null
            }.onFailure { _error.value = "Météo indisponible (réseau)" }
        }
    }

    private fun locate(): Triple<Double, Double, String>? {
        val city = prefs.weatherCity.value.trim()
        if (city.isNotEmpty()) {
            val o = JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?count=1&language=fr&name=" + URLEncoder.encode(city, "UTF-8")))
            val r = o.optJSONArray("results")?.optJSONObject(0) ?: return null
            return Triple(r.getDouble("latitude"), r.getDouble("longitude"), r.getString("name"))
        }
        if (context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            val lm = context.getSystemService(LocationManager::class.java)
            @Suppress("MissingPermission")
            val loc = lm.getProviders(true).mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
            if (loc != null) return Triple(loc.latitude, loc.longitude, "Ma position")
        }
        return null
    }

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 8000
        c.setRequestProperty("User-Agent", "Cristal-launcher")
        return c.inputStream.bufferedReader().use { it.readText() }.also { c.disconnect() }
    }

    companion object {
        fun label(code: Int) = when (code) {
            0 -> "Ensoleillé"; 1 -> "Plutôt dégagé"; 2 -> "Partiellement nuageux"; 3 -> "Couvert"
            45, 48 -> "Brouillard"; in 51..57 -> "Bruine"; in 61..67 -> "Pluie"; in 71..77 -> "Neige"
            in 80..82 -> "Averses"; 85, 86 -> "Averses de neige"; in 95..99 -> "Orage"; else -> "—"
        }
        fun emoji(code: Int, day: Boolean = true) = when (code) {
            0 -> if (day) "☀️" else "🌙"; 1, 2 -> if (day) "⛅" else "☁️"; 3 -> "☁️"; 45, 48 -> "🌫️"
            in 51..67, in 80..82 -> "🌧️"; in 71..77, 85, 86 -> "❄️"; in 95..99 -> "⛈️"; else -> "🌡️"
        }
    }
}
