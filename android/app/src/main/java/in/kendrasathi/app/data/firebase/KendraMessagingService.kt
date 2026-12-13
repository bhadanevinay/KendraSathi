package `in`.kendrasathi.app.data.firebase

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import `in`.kendrasathi.app.MainActivity
import `in`.kendrasathi.app.R
import `in`.kendrasathi.app.data.local.Preferences
import `in`.kendrasathi.app.data.repository.AppRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import javax.inject.Inject

@AndroidEntryPoint class KendraMessagingService:FirebaseMessagingService() {
    @Inject lateinit var repo:AppRepository
    @Inject lateinit var preferences:Preferences
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    override fun onNewToken(token:String) {
        if(repo.auth.uid==null)return
        scope.launch{runCatching{val id=getSharedPreferences("device",0).getString("id",null)?:return@runCatching;repo.call("devices/register","POST",mapOf("deviceId" to id,"fcmToken" to token,"language" to preferences.language.first()))}}
    }
    override fun onMessageReceived(message:RemoteMessage) {
        val data=message.data
        val uid=repo.auth.uid?:return
        if(data["recipientUid"]!=uid)return
        val id=data["notificationId"]?:return
        val prefs=getSharedPreferences("push_dedupe",0)
        val seen=prefs.getStringSet(uid,emptySet())?:emptySet()
        if(id in seen)return
        if(Build.VERSION.SDK_INT>=33&&ContextCompat.checkSelfPermission(this,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return
        val manager=getSystemService(NotificationManager::class.java)
        if(Build.VERSION.SDK_INT>=26)manager.createNotificationChannel(NotificationChannel("kendrasathi_updates",getString(R.string.notifications),NotificationManager.IMPORTANCE_DEFAULT))
        val intent=Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        data.forEach{(key,value)->intent.putExtra(key,value)}
        val pending=PendingIntent.getActivity(this,id.hashCode(),intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification=NotificationCompat.Builder(this,"kendrasathi_updates").setSmallIcon(R.drawable.ic_notification).setContentTitle(data["title"]?:getString(R.string.app_name)).setContentText(data["body"]?:"").setStyle(NotificationCompat.BigTextStyle().bigText(data["body"])).setContentIntent(pending).setAutoCancel(true).build()
        runCatching{NotificationManagerCompat.from(this).notify(id,0,notification)}.onSuccess{prefs.edit().putStringSet(uid,(seen.toList().takeLast(63)+id).toSet()).apply()}
    }
    override fun onDestroy(){scope.cancel();super.onDestroy()}
}
