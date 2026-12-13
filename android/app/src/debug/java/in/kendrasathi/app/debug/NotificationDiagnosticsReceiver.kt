package `in`.kendrasathi.app.debug

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import `in`.kendrasathi.app.data.firebase.NotificationChannels
import org.json.JSONObject

/** Shell-only, read-only diagnostics for the app's own notifications. Excluded from release. */
class NotificationDiagnosticsReceiver:BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent) {
        if(intent.action!="in.kendrasathi.app.DEBUG_NOTIFICATION_STATUS")return
        val active=context.getSystemService(NotificationManager::class.java).activeNotifications
        val expected=intent.getStringExtra("notificationId")
        resultData=JSONObject().put("enabled",NotificationChannels.enabled(context))
            .put("activeAppNotifications",active.size)
            .put("received",expected!=null&&active.any{it.tag==expected}).toString()
    }
}
