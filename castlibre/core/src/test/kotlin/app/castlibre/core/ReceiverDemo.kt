package app.castlibre.core

import org.json.JSONObject
import java.io.File

/**
 * Banc d'essai de la page récepteur : serveur CastLibre sur 18767 + télécommande HTTP sur 18768
 * (/cmd?c=image|video|pause|play|seek&v=…|volume&v=…|mirror|youtube|web|idle, /status).
 *   ./gradlew :core:runReceiverDemo --args="<dossier contenant photo.jpg test.mp4 frame.jpg>"
 */
fun main(args: Array<String>) {
    val dir = File(args.firstOrNull() ?: ".")
    val server = CastServer().apply { hostAddress = "127.0.0.1"; start(18767) }
    val photo = server.publish(FileSource(File(dir, "photo.jpg"), "image/jpeg"), "Photo test")
    val video = server.publish(FileSource(File(dir, "test.mp4"), "video/mp4"), "Vidéo test")
    val webm = server.publish(FileSource(File(dir, "test.webm"), "video/webm"), "Vidéo WebM")
    val frame = File(dir, "frame.jpg").readBytes()
    val web = WebReceiverRenderer(server)
    var mirrorThread: Thread? = null

    val control = MiniHttpServer { req, resp ->
        when (req.path) {
            "/cmd" -> {
                when (req.query["c"]) {
                    "image" -> web.load(photo)
                    "video" -> web.load(video)
                    "webm" -> web.load(webm)
                    "pause" -> web.pause()
                    "play" -> web.play()
                    "seek" -> web.seek(req.query["v"]!!.toDouble())
                    "volume" -> web.setVolume(req.query["v"]!!.toFloat())
                    "youtube" -> web.showYouTube("dQw4w9WgXcQ", null)
                    "web" -> web.showWeb(req.query["v"] ?: "http://127.0.0.1:18767/ping", false)
                    "idle" -> web.showIdle()
                    "mirror" -> {
                        server.frames.active = true
                        mirrorThread = Thread {
                            while (server.frames.active) { server.frames.publish(frame); Thread.sleep(100) }
                        }.apply { isDaemon = true; start() }
                        web.showMirror()
                    }
                }
                resp.text(200, "ok")
            }
            "/status" -> {
                val c = server.receiver.activeClient()
                val st = web.status()
                resp.json(200, JSONObject().put("client", c?.label ?: JSONObject.NULL).put("raw", c?.status ?: JSONObject.NULL)
                    .put("state", st.state.name).put("pos", st.positionSec).put("dur", st.durationSec)
                    .put("viewers", server.frames.viewers.get()).toString())
            }
            else -> resp.text(404, "")
        }
    }
    control.start(18768)
    println("PRET receiver=http://127.0.0.1:${server.port}/ control=http://127.0.0.1:${control.port}/")
    Thread.sleep(Long.MAX_VALUE)
}
