package `in`.kendrasathi.app.presentation.settings

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import `in`.kendrasathi.app.R
import `in`.kendrasathi.app.core.designsystem.*
import `in`.kendrasathi.app.data.firebase.NotificationChannels
import `in`.kendrasathi.app.presentation.components.*

@Composable fun NotificationSettings(activity:Activity,busy:Boolean,onEnabled:()->Unit,onTest:()->Unit) {
    var enabled by remember{mutableStateOf(NotificationChannels.enabled(activity))}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
        enabled=NotificationChannels.enabled(activity)
        if(granted)onEnabled()
    }
    val owner=LocalLifecycleOwner.current
    DisposableEffect(owner,activity){
        NotificationChannels.ensure(activity)
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_RESUME)enabled=NotificationChannels.enabled(activity)}
        owner.lifecycle.addObserver(observer)
        onDispose{owner.lifecycle.removeObserver(observer)}
    }
    PremiumCard(Modifier.testTag("profile-notifications")) {
        SectionTitle(t(R.string.notifications))
        Spacer(Modifier.height(8.dp))
        Pill(t(if(enabled)R.string.notifications_enabled else R.string.notifications_disabled),if(enabled)Success else Orange)
        Spacer(Modifier.height(12.dp))
        SoftButton(t(if(enabled)R.string.notification_settings else R.string.notification_permission),{
            if(Build.VERSION.SDK_INT>=33&&ContextCompat.checkSelfPermission(activity,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else if(Build.VERSION.SDK_INT>=26)activity.startActivity(Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,activity.packageName).putExtra(Settings.EXTRA_CHANNEL_ID,NotificationChannels.UPDATES))
            else activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:${activity.packageName}")))
        },Modifier.fillMaxWidth(),Icons.Outlined.Notifications)
        Spacer(Modifier.height(10.dp))
        SoftButton(t(R.string.test_notification),onTest,Modifier.fillMaxWidth().testTag("send-test-notification"),Icons.AutoMirrored.Outlined.Send,enabled=enabled&&!busy)
    }
}
