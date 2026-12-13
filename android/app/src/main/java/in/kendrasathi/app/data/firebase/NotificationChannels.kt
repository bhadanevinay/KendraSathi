package `in`.kendrasathi.app.data.firebase

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import `in`.kendrasathi.app.R

object NotificationChannels {
    const val UPDATES="kendrasathi_updates"
    fun ensure(context:Context) {
        if(Build.VERSION.SDK_INT>=26)context.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(UPDATES,context.getString(R.string.notifications),NotificationManager.IMPORTANCE_HIGH))
    }
    fun enabled(context:Context):Boolean {
        if(!NotificationManagerCompat.from(context).areNotificationsEnabled())return false
        return Build.VERSION.SDK_INT<26 || context.getSystemService(NotificationManager::class.java)
            .getNotificationChannel(UPDATES)?.importance!=NotificationManager.IMPORTANCE_NONE
    }
}
