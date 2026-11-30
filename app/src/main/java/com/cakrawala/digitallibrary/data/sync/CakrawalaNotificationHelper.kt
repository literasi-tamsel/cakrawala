package com.cakrawala.digitallibrary.data.sync

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.cakrawala.digitallibrary.CakrawalaApplication
import com.cakrawala.digitallibrary.MainActivity
import com.cakrawala.digitallibrary.R

object CakrawalaNotificationHelper {

    fun showNewBookNotification(context: Context, bookTitle: String, author: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permission = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            )
            if (permission != PackageManager.PERMISSION_GRANTED) return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CakrawalaApplication.CHANNEL_NEW_CONTENT)
            .setSmallIcon(R.drawable.logo1)
            .setContentTitle("Buku Baru Tersedia di Cakrawala")
            .setContentText("\"$bookTitle\" oleh $author kini dapat dibaca!")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        with(NotificationManagerCompat.from(context)) {
            try {
                notify(bookTitle.hashCode(), builder.build())
            } catch (e: SecurityException) {
                // Permission not granted
            }
        }
    }

    fun showNewArticleNotification(context: Context, articleTitle: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permission = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            )
            if (permission != PackageManager.PERMISSION_GRANTED) return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            1002,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CakrawalaApplication.CHANNEL_NEW_CONTENT)
            .setSmallIcon(R.drawable.logo1)
            .setContentTitle("Kabar Literasi Terbaru")
            .setContentText(articleTitle)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        with(NotificationManagerCompat.from(context)) {
            try {
                notify(articleTitle.hashCode(), builder.build())
            } catch (e: SecurityException) {
                // Permission not granted
            }
        }
    }
}
