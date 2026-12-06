package com.polo6r.launcher

import android.app.Notification
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

data class NavNotificationSnapshot(
    val packageName: String,
    val title: String,
    val text: String,
    val subText: String,
    val updatedAtMs: Long
)

/**
 * Passive NotificationListenerService required by Android's MediaSessionManager
 * and live turn-by-turn extraction from installed Map apps (Google Maps / Waze / Sygic / etc.).
 */
class MediaNotificationListener : NotificationListenerService() {

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        if (isNavPackage(pkg)) {
            val extras = sbn.notification?.extras ?: return
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
            val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
            if (title.isNotEmpty() || text.isNotEmpty()) {
                activeNavNotification = NavNotificationSnapshot(
                    packageName = pkg,
                    title = title,
                    text = text,
                    subText = subText,
                    updatedAtMs = System.currentTimeMillis()
                )
                mainHandler.post { onNavNotificationChanged?.invoke() }
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        if (activeNavNotification?.packageName == pkg) {
            activeNavNotification = null
            mainHandler.post { onNavNotificationChanged?.invoke() }
        }
    }

    companion object {
        val knownNavPackages = setOf(
            "com.google.android.apps.maps",
            "com.waze",
            "com.sygic.aura",
            "net.osmand",
            "net.osmand.plus",
            "com.navitel",
            "ru.yandex.yandexmaps",
            "com.nng.igoprimoisr.javaclient",
            "com.here.app.maps",
            "com.mapfactor.navigator",
            "com.tomtom.gplay.navapp"
        )

        @Volatile
        var dynamicNavPackages: Set<String> = emptySet()

        @Volatile
        var activeNavNotification: NavNotificationSnapshot? = null

        @Volatile
        var onNavNotificationChanged: (() -> Unit)? = null

        fun isNavPackage(pkg: String?): Boolean {
            if (pkg.isNullOrBlank()) return false
            return knownNavPackages.contains(pkg) || dynamicNavPackages.contains(pkg)
        }
    }
}
