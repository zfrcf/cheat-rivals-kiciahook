package app.castlibre.core

import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

object YouTubeLinks {
    private val ID = Regex("^[A-Za-z0-9_-]{11}$")

    /** Extrait l'identifiant d'une vidéo depuis un lien (watch, youtu.be, shorts, live, embed, music…). */
    fun videoId(text: String?): String? {
        if (text.isNullOrBlank()) return null
        val t = text.trim()
        if (ID.matches(t)) return t
        val patterns = listOf(
            Regex("(?:youtube(?:-nocookie)?\\.com|youtu\\.be)/(?:watch\\?(?:.*&)?v=|embed/|shorts/|live/|v/|e/)([A-Za-z0-9_-]{11})"),
            Regex("youtu\\.be/([A-Za-z0-9_-]{11})"),
            Regex("[?&]v=([A-Za-z0-9_-]{11})"),
        )
        for (p in patterns) p.find(t)?.let { return it.groupValues[1] }
        return null
    }

    fun playlistId(text: String?): String? = text?.let { Regex("[?&]list=([A-Za-z0-9_-]+)").find(it)?.groupValues?.get(1) }

    fun looksLikeYouTube(text: String?): Boolean = text != null && (text.contains("youtube.com", true) || text.contains("youtu.be", true))
}

/**
 * API « Lounge » de YouTube : c'est ce qu'utilise l'appli YouTube du téléphone pour piloter
 * l'appli YouTube d'une TV (smart TV, Chromecast, Fire TV, Android TV…). Utilisation « au mieux » :
 * Google peut la modifier sans prévenir.
 */
object YouTubeLounge {
    private const val BASE = "https://www.youtube.com/"
    private const val BIND = BASE + "api/lounge/bc/bind"

    fun loungeToken(screenId: String): String {
        val r = Net.postForm(BASE + "api/lounge/pairing/get_lounge_token_batch", mapOf("screen_ids" to screenId), mapOf("Origin" to BASE))
        if (!r.ok) throw CastException("YouTube refuse l'appairage (${r.code})")
        val screens = JSONObject(r.text).optJSONArray("screens") ?: throw CastException("Réponse YouTube inattendue")
        return screens.optJSONObject(0)?.optString("loungeToken")?.takeIf { it.isNotBlank() }
            ?: throw CastException("Jeton YouTube introuvable")
    }

    fun playVideo(screenId: String, videoId: String, listId: String? = null) {
        val token = loungeToken(screenId)
        val headers = mapOf("Origin" to BASE, "X-YouTube-LoungeId-Token" to token)
        val bindData = mapOf(
            "device" to "REMOTE_CONTROL",
            "id" to UUID.randomUUID().toString().replace("-", "").take(26),
            "name" to "CastLibre",
            "mdx-version" to "3",
            "pairing_type" to "cast",
            "app" to "android-phone-13.14.55",
        )
        val bind = Net.postForm("$BIND?RID=0&VER=8&CVER=1", bindData, headers)
        if (!bind.ok) throw CastException("YouTube refuse la connexion à la TV (${bind.code})")
        val sid = Regex("\"c\",\"(.*?)\",\"").find(bind.text)?.groupValues?.get(1)
        val gsession = Regex("\"S\",\"(.*?)\"]").find(bind.text)?.groupValues?.get(1)
        if (sid == null || gsession == null) throw CastException("Session YouTube introuvable")
        val form = mapOf(
            "count" to "1",
            "ofs" to "0",
            "req0__sc" to "setPlaylist",
            "req0_videoId" to videoId,
            "req0_videoIds" to videoId,
            "req0_listId" to (listId ?: ""),
            "req0_currentTime" to "0",
            "req0_currentIndex" to "-1",
            "req0_audioOnly" to "false",
            "req0_prioritizeMobileSenderPlaybackStateOnConnection" to "true",
        )
        val url = "$BIND?SID=${Net.enc(sid)}&gsessionid=${Net.enc(gsession)}&RID=1&VER=8&CVER=1&loungeIdToken=${Net.enc(token)}"
        val r = Net.postForm(url, form, headers)
        if (!r.ok) throw CastException("YouTube n'a pas accepté la vidéo (${r.code})")
    }
}

/** Lancement d'applications par DIAL (la plupart des smart TV, Fire TV, Roku, Android TV). */
object Dial {
    fun appUrl(base: String, app: String) = base.trimEnd('/') + "/" + app

    fun launch(base: String, app: String, launchData: String = ""): Boolean {
        val r = runCatching {
            Net.request(appUrl(base, app), "POST", launchData.toByteArray(Charsets.UTF_8),
                mapOf("Content-Type" to "text/plain; charset=\"utf-8\"", "Origin" to "package:app.castlibre"), 10000)
        }.getOrNull() ?: return false
        return r.code in 200..299
    }

    fun appState(base: String, app: String): String? = runCatching {
        val r = Net.get(appUrl(base, app), timeoutMs = 3000)
        if (r.ok) r.text else null
    }.getOrNull()

    /** Lance YouTube sur la TV et y joue la vidéo. */
    fun playYouTube(base: String, videoId: String, listId: String?) {
        if (!launch(base, "YouTube", "v=$videoId&t=0")) {
            throw CastException("La TV ne permet pas de lancer YouTube à distance")
        }
        // L'appli YouTube de la TV publie son identifiant d'écran une fois démarrée.
        var screenId: String? = null
        val deadline = System.currentTimeMillis() + 20000
        while (screenId == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(1000)
            val xml = appState(base, "YouTube") ?: continue
            screenId = Xml.first(xml, "screenId")?.takeIf { it.isNotBlank() }
        }
        if (screenId != null) {
            YouTubeLounge.playVideo(screenId, videoId, listId)
        } else {
            CoreLog.d("dial", "pas d'identifiant d'écran : on compte sur le paramètre v=")
        }
    }
}

object CastYouTube {
    /** Lance l'appli YouTube sur un Chromecast/Google TV puis la vidéo via l'API Lounge. */
    fun play(host: String, port: Int, videoId: String, listId: String?) {
        CastV2Client(host, port).use { c ->
            c.connect()
            val app = c.ensureApp(CastV2Client.APP_YOUTUBE)
            val q = LinkedBlockingQueue<String>()
            c.listeners += { msg, json ->
                if (msg.namespace == CastV2Client.NS_YOUTUBE && json?.optString("type") == "mdxSessionStatus") {
                    json.optJSONObject("data")?.optString("screenId")?.takeIf { it.isNotBlank() }?.let { q.offer(it) }
                }
            }
            var screenId: String? = null
            for (attempt in 0 until 4) {
                c.send(CastV2Client.NS_YOUTUBE, app.transportId, JSONObject().put("type", "getMdxSessionStatus"))
                screenId = q.poll(3, TimeUnit.SECONDS)
                if (screenId != null) break
            }
            YouTubeLounge.playVideo(screenId ?: throw CastException("L'appli YouTube du Chromecast ne répond pas"), videoId, listId)
        }
    }
}
