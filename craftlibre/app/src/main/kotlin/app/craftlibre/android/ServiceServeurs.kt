package app.craftlibre.android

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.IBinder
import android.os.PowerManager
import androidx.core.content.ContextCompat
import app.craftlibre.core.Etat
import app.craftlibre.core.EtatTunnel

/** Garde les serveurs en vie quand l'écran est éteint, avec une notification toujours visible. */
class ServiceServeurs : Service() {
    private var reveil: PowerManager.WakeLock? = null
    private var wifi: WifiManager.WifiLock? = null
    private var ecoute: WifiManager.MulticastLock? = null

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CANAL, "Serveurs en marche", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) },
        )
        startForeground(1, notification(Gestionnaire.vues.value))
        reveil = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "CraftLibre:serveurs").apply { acquire() }
        @Suppress("DEPRECATION")
        wifi = (applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager)
            .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "CraftLibre:serveurs").apply { acquire() }
        // Sans ce verrou, Android jette les messages diffusés à tout le réseau, dont ceux de la Switch.
        ecoute = (applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).createMulticastLock("CraftLibre:recherche").apply { acquire() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when {
            intent == null -> if (!Gestionnaire.reprendre() && !occupe(Gestionnaire.vues.value)) stopSelf()
            intent.action == TOUT_ARRETER -> Gestionnaire.toutArreter()
        }
        // Android a pu nous relancer pour rien (plus rien ne tourne) : on vérifie juste après.
        if (!occupe(Gestionnaire.vues.value) && intent != null && intent.action == null) stopSelf()
        return START_STICKY
    }

    override fun onDestroy() {
        instance = null
        reveil?.takeIf { it.isHeld }?.release()
        wifi?.takeIf { it.isHeld }?.release()
        ecoute?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    private fun notification(vues: List<Vue>): Notification {
        val actifs = vues.filter { it.tourne }
        val chantier = vues.firstOrNull { it.travail != null }
        val v = actifs.firstOrNull()
        val titre = when {
            actifs.size > 1 -> "${actifs.size} serveurs en marche"
            v != null -> when (v.etat) {
                Etat.EN_LIGNE -> "${v.s.nom} : " + when (v.joueurs.size) { 0 -> "en ligne"; 1 -> "1 joueur"; else -> "${v.joueurs.size} joueurs" }
                Etat.ARRET -> "${v.s.nom} s'arrête"
                else -> "${v.s.nom} démarre"
            }
            chantier != null -> chantier.s.nom
            else -> "CraftLibre"
        }
        val texte = (v?.tunnel as? EtatTunnel.Ouvert)?.adresse ?: chantier?.travail?.texte ?: "Touche pour ouvrir"
        val ouvrir = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val b = Notification.Builder(this, CANAL).setSmallIcon(R.drawable.ic_notif).setColor(getColor(R.color.herbe))
            .setContentTitle(titre).setContentText(texte).setContentIntent(ouvrir).setOngoing(true).setOnlyAlertOnce(true)
        if (actifs.isNotEmpty()) {
            val arret = PendingIntent.getService(this, 1, Intent(this, ServiceServeurs::class.java).setAction(TOUT_ARRETER), PendingIntent.FLAG_IMMUTABLE)
            b.addAction(Notification.Action.Builder(null, if (actifs.size > 1) "Tout arrêter" else "Arrêter", arret).build())
        }
        return b.build()
    }

    private var derniere = ""
    private fun montrer(vues: List<Vue>) {
        val n = notification(vues)
        val cle = "" + n.extras.getCharSequence(Notification.EXTRA_TITLE) + n.extras.getCharSequence(Notification.EXTRA_TEXT)
        if (cle == derniere) return
        derniere = cle
        getSystemService(NotificationManager::class.java).notify(1, n)
    }

    companion object {
        private const val CANAL = "serveurs"
        private const val TOUT_ARRETER = "tout_arreter"
        @Volatile private var instance: ServiceServeurs? = null

        private fun occupe(vues: List<Vue>) = vues.any { it.tourne || it.travail != null }

        /** Démarre, met à jour ou arrête le service selon ce qui tourne. */
        fun ajuster(ctx: Context, vues: List<Vue>) {
            val s = instance
            if (occupe(vues)) {
                if (s != null) s.montrer(vues)
                else runCatching { ContextCompat.startForegroundService(ctx, Intent(ctx, ServiceServeurs::class.java)) }
            } else s?.stopSelf()
        }
    }
}
