// ImportNotices.kt

package com.saerling.moody.importer

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.saerling.moody.R

/** how a finished import or re-sync tells the user, wherever they are in the app by then */
internal object ImportNotices {

    fun importFinished(context: Context, matched: Int, total: Int) {
        val channelId = "music_import"
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            notificationManager.createNotificationChannel(
                NotificationChannel(channelId, "Music import", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED &&
            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
        ) {
            return
        }
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.moody_notification)
            .setContentTitle(com.saerling.moody.i18n.dicho("Importación lista", "Import finished"))
            .setContentText(com.saerling.moody.i18n.dicho("Se encontraron $matched de $total canciones", "Matched $matched of $total songs"))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        runCatching { notificationManager.notify(4242, notification) }
    }

    /** what a finished re-sync changed, said the way a person would */
    fun resyncFinished(context: Context, done: ImportProgress) {
        val resync = done.resync ?: return
        toast(context, if (resync.playlists == 1) oneResynced(done, resync) else manyResynced(done, resync))
    }

    private fun oneResynced(done: ImportProgress, resync: ResyncSummary): String {
        if (resync.failed.isNotEmpty()) return com.saerling.moody.i18n.dicho("No se pudo volver a sincronizar «${resync.playlistName}». ${done.error.orEmpty()}", "Couldn't re-sync \"${resync.playlistName}\". ${done.error.orEmpty()}").trim()
        val missing = done.unmatched.size
        val result = when {
            resync.added > 0 && missing > 0 ->
                com.saerling.moody.i18n.dicho("${newSongs(resync.added)} en «${resync.playlistName}». Otras $missing no están en YouTube Music", "Added ${newSongs(resync.added)} to \"${resync.playlistName}\". $missing more couldn't be found on YouTube Music")
            resync.added > 0 -> com.saerling.moody.i18n.dicho("${newSongs(resync.added)} en «${resync.playlistName}»", "Added ${newSongs(resync.added)} to \"${resync.playlistName}\"")
            missing > 0 -> com.saerling.moody.i18n.dicho("No se encontró en YouTube Music: ${newSongs(missing)}", "Couldn't find the ${newSongs(missing)} on YouTube Music")
            else -> com.saerling.moody.i18n.dicho("«${resync.playlistName}» está al día", "\"${resync.playlistName}\" is up to date")
        }
        return listOfNotNull(result, resync.note).joinToString(". ")
    }

    private fun manyResynced(done: ImportProgress, resync: ResyncSummary): String {
        val read = resync.playlists - resync.failed.size
        val result = when {
            resync.added > 0 -> com.saerling.moody.i18n.dicho("${newSongs(resync.added)} en ${playlists(resync.playlistsChanged)}", "Added ${newSongs(resync.added)} to ${playlists(resync.playlistsChanged)}")
            done.unmatched.isNotEmpty() -> com.saerling.moody.i18n.dicho("No se encontró en YouTube Music: ${newSongs(done.unmatched.size)}", "Couldn't find the ${newSongs(done.unmatched.size)} on YouTube Music")
            read > 0 -> if (read == 1) com.saerling.moody.i18n.dicho("Tu lista importada está al día", "Your imported playlist is up to date") else com.saerling.moody.i18n.dicho("Tus $read listas importadas están al día", "Your $read imported playlists are up to date")
            else -> null
        }
        val failed = resync.failed.takeIf { it.isNotEmpty() }?.let { com.saerling.moody.i18n.dicho("No se sincronizó: ${it.joinToString(", ")}", "Couldn't re-sync ${it.joinToString(", ")}") }
        return listOfNotNull(result, failed).joinToString(". ")
    }

    /** shown over whatever the user is on now: re-sync carries on after its menu has closed */
    fun toast(context: Context, text: String) {
        Handler(Looper.getMainLooper()).post { Toast.makeText(context, text, Toast.LENGTH_LONG).show() }
    }

    private fun newSongs(count: Int) = if (count == 1) com.saerling.moody.i18n.dicho("1 canción nueva", "1 new song") else com.saerling.moody.i18n.dicho("$count canciones nuevas", "$count new songs")

    private fun playlists(count: Int) = if (count == 1) com.saerling.moody.i18n.dicho("1 lista", "1 playlist") else com.saerling.moody.i18n.dicho("$count listas", "$count playlists")
}
