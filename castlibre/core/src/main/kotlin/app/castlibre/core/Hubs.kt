package app.castlibre.core

import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Canal entre le téléphone et la page « récepteur » ouverte dans le navigateur de la TV.
 * La page interroge /api/poll (long-polling, compatible avec les vieux navigateurs de TV)
 * et renvoie son état de lecture sur /api/status.
 */
class ReceiverHub {
    class Client(val id: String, val userAgent: String, val address: String) {
        @Volatile var lastSeen: Long = System.currentTimeMillis()
        @Volatile var status: JSONObject? = null
        @Volatile var statusAt: Long = 0
        val label: String get() = guessTvBrand(userAgent)
    }

    private val lock = Object()
    private var seq = 0L
    private val events = ArrayDeque<Pair<Long, JSONObject>>()
    /** Dernier contenu affiché, renvoyé à une page qui (re)démarre. */
    private var scene: JSONObject = JSONObject().put("type", "idle")
    private var sceneSeq = 0L
    private val clients = ConcurrentHashMap<String, Client>()

    /** Change ce qui est affiché sur la TV (image, vidéo, YouTube, page web, recopie, accueil). */
    fun show(scene: JSONObject) = synchronized(lock) {
        seq++
        this.scene = scene
        sceneSeq = seq
        push(seq, scene)
    }

    /** Commande ponctuelle (lecture, pause, position, volume). */
    fun control(cmd: JSONObject) = synchronized(lock) {
        seq++
        push(seq, cmd)
    }

    private fun push(s: Long, obj: JSONObject) {
        events.addLast(s to obj)
        while (events.size > 60) events.removeFirst()
        lock.notifyAll()
    }

    /** Bloque jusqu'à un nouvel évènement (ou le délai) puis renvoie {"seq":…, "events":[…]}. */
    fun poll(since: Long, timeoutMs: Long): JSONObject {
        val deadline = System.currentTimeMillis() + timeoutMs
        synchronized(lock) {
            // Page neuve ou trop en retard : on lui renvoie la scène courante.
            val oldest = events.firstOrNull()?.first ?: (seq + 1)
            if (since < 0 || since > seq || since < oldest - 1) {
                return JSONObject().put("seq", seq).put("events", JSONArray().put(JSONObject(scene.toString()).put("_scene", true)))
            }
            while (seq <= since) {
                val left = deadline - System.currentTimeMillis()
                if (left <= 0) break
                lock.wait(left)
            }
            val arr = JSONArray()
            for ((s, e) in events) if (s > since) arr.put(e)
            return JSONObject().put("seq", seq).put("events", arr)
        }
    }

    fun touch(cid: String, userAgent: String, address: String): Client {
        val c = clients.getOrPut(cid) { Client(cid, userAgent, address) }
        c.lastSeen = System.currentTimeMillis()
        return c
    }

    fun onStatus(cid: String, status: JSONObject, userAgent: String, address: String) {
        val c = touch(cid, userAgent, address)
        c.status = status
        c.statusAt = System.currentTimeMillis()
    }

    /** Page récepteur active (vue il y a moins de 25 s). */
    fun activeClient(): Client? {
        val now = System.currentTimeMillis()
        return clients.values.filter { now - it.lastSeen < 25_000 }.maxByOrNull { it.lastSeen }
    }

    fun currentScene(): JSONObject = synchronized(lock) { JSONObject(scene.toString()) }

    companion object {
        fun guessTvBrand(ua: String): String {
            val u = ua.lowercase()
            return when {
                "tizen" in u || "smart-tv; linux; tizen" in u || "samsung" in u -> "TV Samsung"
                "web0s" in u || "webos" in u || "netcast" in u -> "TV LG"
                "bravia" in u || "sony" in u -> "TV Sony"
                "philips" in u || "nettv" in u -> "TV Philips"
                "hisense" in u || "vidaa" in u -> "TV Hisense"
                "silk" in u || "aft" in u -> "Fire TV"
                "roku" in u -> "Roku"
                "crkey" in u -> "Chromecast"
                "android tv" in u || "googletv" in u || "; bravia" in u -> "Android TV"
                "xbox" in u -> "Xbox"
                "playstation" in u -> "PlayStation"
                "android" in u -> "Appareil Android"
                "iphone" in u || "ipad" in u -> "iPhone/iPad"
                "macintosh" in u || "windows" in u || "x11" in u -> "Ordinateur"
                else -> "Navigateur de la TV"
            }
        }
    }
}

/** Dernière image de la recopie d'écran, diffusée en MJPEG. */
class FrameHub {
    private val lock = Object()
    @Volatile var frame: ByteArray? = null
        private set
    private var frameSeq = 0L
    val viewers = AtomicInteger(0)
    @Volatile var active = false

    fun publish(jpeg: ByteArray) = synchronized(lock) {
        frame = jpeg
        frameSeq++
        lock.notifyAll()
    }

    fun awaitNext(lastSeq: Long, timeoutMs: Long): Pair<Long, ByteArray>? = synchronized(lock) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (frameSeq <= lastSeq) {
            val left = deadline - System.currentTimeMillis()
            if (left <= 0) return null
            lock.wait(left)
        }
        val f = frame ?: return null
        frameSeq to f
    }

    fun clear() = synchronized(lock) { frame = null; active = false; lock.notifyAll() }
}
