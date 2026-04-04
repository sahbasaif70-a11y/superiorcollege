package com.a143.superiorcollege

import android.content.Intent
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class MyMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        val channelId = "college_alerts"

        // 1. Create an Intent to open your Portal Activity (e.g., StudentDashboardActivity)
        val intent = Intent(this, StudentDashboardActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            // KEY MATCH: This must match what you check in StudentDashboardActivity's onCreate
            putExtra("target_screen", "Notices")
        }


        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // 1. Create Channel (Required for Android 8+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "College Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Channel for College Notifications"
                enableLights(true)
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        // 2. Extract Data (Priority: Data payload > Notification payload)
        val title = remoteMessage.notification?.title ?: remoteMessage.data["title"] ?: "College Alert"
        val body = remoteMessage.notification?.body ?: remoteMessage.data["message"] ?: "Open the app for details"

        // 3. Build the Notification
        val notification = NotificationCompat.Builder(this, channelId)
            // MAKE SURE R.drawable.superior EXISTS in your res/drawable folder
            .setSmallIcon(R.drawable.superior)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent) // <--- THIS OPENS THE ACTIVITY
            .setAutoCancel(true)// Removes notification after clicking
            .build()

        // 4. Show the notification
        notificationManager.notify(System.currentTimeMillis().toInt(), notification)
    }

    // This ensures you get a token for debugging
    override fun onNewToken(token: String) {
        android.util.Log.d("FCM_TOKEN", "New Token: $token")
    }
}