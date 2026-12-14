package com.modelcheck.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.modelcheck.app.MainActivity
import com.modelcheck.app.R
import com.modelcheck.app.model.NotificationAlert
import com.modelcheck.app.model.NotificationAlertType

object ModelCheckNotifier {

    const val CHANNEL_PROVIDER_ALERTS = "modelcheck_provider_alerts"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_PROVIDER_ALERTS,
                "Avvisi Provider & Benchmark",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifiche personalizzate su nuovi modelli, tagli di prezzo, velocità e cambi in classifica dai provider selezionati."
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun showAlert(context: Context, alert: NotificationAlert): Boolean {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return false

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            alert.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val categoryLabel = when (alert.type) {
            NotificationAlertType.NEW_MODEL -> "Nuovo rilascio"
            NotificationAlertType.PRICE_DROP -> "Ribasso API"
            NotificationAlertType.RANK_CHANGE -> "Classifica ModelCheck"
            NotificationAlertType.SPEED_BOOST -> "Velocità API"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_PROVIDER_ALERTS)
            .setSmallIcon(R.drawable.ic_notification_modelcheck)
            .setContentTitle(alert.title)
            .setContentText(alert.message)
            .setSubText("${alert.providerName} · $categoryLabel")
            .setStyle(NotificationCompat.BigTextStyle().bigText(alert.message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(alert.id.hashCode(), notification)
            true
        }.getOrDefault(false)
    }
}
