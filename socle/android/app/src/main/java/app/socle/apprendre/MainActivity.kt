package app.socle.apprendre

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewClientCompat
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Coquille Android : une WebView qui affiche l'appli web embarquée (assets/www),
 * servie sous https://appassets.androidplatform.net pour que Pyodide (WebAssembly)
 * puisse charger ses fichiers. Le pont « Natif » envoie les requêtes de compilation
 * Java/Rust depuis Android, sans les restrictions CORS du navigateur.
 */
class MainActivity : ComponentActivity() {

    private lateinit var web: WebView
    private val reseau = Executors.newFixedThreadPool(3)

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        web.setBackgroundColor(0xFF12141A.toInt())
        setContentView(web)

        val chargeur = WebViewAssetLoader.Builder()
            .addPathHandler("/www/", Ressources(this))
            .build()

        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            textZoom = 100
        }
        web.webChromeClient = WebChromeClient() // active alert() / confirm()
        web.webViewClient = object : WebViewClientCompat() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                chargeur.shouldInterceptRequest(request.url)

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url
                if (url.host == HOTE) return false
                // Liens vers la documentation : ouverts dans le navigateur du téléphone.
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, url))
                } catch (e: ActivityNotFoundException) {
                    Toast.makeText(this@MainActivity, "Aucun navigateur pour ouvrir ce lien", Toast.LENGTH_SHORT).show()
                }
                return true
            }
        }
        web.addJavascriptInterface(Natif(), "Natif")

        onBackPressedDispatcher.addCallback(this) {
            if (web.canGoBack()) web.goBack() else finish()
        }

        if (savedInstanceState != null) web.restoreState(savedInstanceState)
        else web.loadUrl("https://$HOTE/www/index.html")
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }

    override fun onDestroy() {
        reseau.shutdownNow()
        web.destroy()
        super.onDestroy()
    }

    inner class Natif {
        @JavascriptInterface
        fun requete(methode: String, url: String, corps: String, id: Int) {
            reseau.execute {
                val (statut, texte) = try {
                    envoyer(methode, url, corps)
                } catch (e: Exception) {
                    -1 to "Pas de connexion au serveur (${e.javaClass.simpleName}${e.message?.let { " : $it" } ?: ""})"
                }
                val js = "window.__natifReponse($id,$statut,${JSONObject.quote(texte)})"
                runOnUiThread { if (!isDestroyed) web.evaluateJavascript(js, null) }
            }
        }
    }

    private fun envoyer(methode: String, adresse: String, corps: String): Pair<Int, String> {
        val url = URL(adresse)
        // Seuls les deux services de compilation sont joignables par ce pont.
        if (url.protocol != "https" || url.host !in HOTES_AUTORISES) return 0 to "Adresse refusée : ${url.host}"
        val cx = url.openConnection() as HttpURLConnection
        try {
            cx.requestMethod = methode
            cx.connectTimeout = 20_000
            cx.readTimeout = 70_000
            cx.setRequestProperty("User-Agent", "Socle/1.0 (Android)")
            cx.setRequestProperty("Accept", "application/json")
            if (corps.isNotEmpty()) {
                cx.doOutput = true
                cx.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                cx.outputStream.use { it.write(corps.toByteArray(Charsets.UTF_8)) }
            }
            val code = cx.responseCode
            val flux = if (code >= 400) cx.errorStream else cx.inputStream
            val texte = flux?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
            return code to texte
        } finally {
            cx.disconnect()
        }
    }

    /** Sert assets/www/ avec les bons types MIME (WebAssembly compris). */
    private class Ressources(private val contexte: Context) : WebViewAssetLoader.PathHandler {
        override fun handle(chemin: String): WebResourceResponse {
            val c = chemin.ifEmpty { "index.html" }
            return try {
                val flux = contexte.assets.open("www/$c")
                val mime = mime(c)
                WebResourceResponse(mime, if (mime.startsWith("text/") || mime.endsWith("json") || mime.endsWith("javascript")) "utf-8" else null, flux)
            } catch (e: IOException) {
                WebResourceResponse("text/plain", "utf-8", 404, "Introuvable", emptyMap(), ByteArrayInputStream(ByteArray(0)))
            }
        }

        private fun mime(c: String) = when (c.substringAfterLast('.').lowercase()) {
            "html" -> "text/html"
            "js", "mjs" -> "text/javascript"
            "css" -> "text/css"
            "json" -> "application/json"
            "wasm" -> "application/wasm"
            "zip" -> "application/zip"
            "svg" -> "image/svg+xml"
            "png" -> "image/png"
            else -> "application/octet-stream"
        }
    }

    companion object {
        private const val HOTE = "appassets.androidplatform.net"
        private val HOTES_AUTORISES = setOf("wandbox.org", "play.rust-lang.org")
    }
}
