package `in`.kendrasathi.app.presentation.settings

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import `in`.kendrasathi.app.R
import `in`.kendrasathi.app.core.designsystem.*
import `in`.kendrasathi.app.presentation.*
import `in`.kendrasathi.app.presentation.components.*

@Composable fun ProfileScreen(s:UiState,vm:AppViewModel,activity:Activity) {
    var logout by remember{mutableStateOf(false)};var editing by remember{mutableStateOf(false)};var name by remember(s.me.profile.fullName){mutableStateOf(s.me.profile.fullName)};var phone by remember(s.me.profile.phoneNumber){mutableStateOf(s.me.profile.phoneNumber)}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(18.dp)){
        PageTitle(t(R.string.profile),action={IconButton({editing=true}){Icon(Icons.Outlined.Edit,t(R.string.edit))}})
        PremiumCard{Row(verticalAlignment=Alignment.CenterVertically){Avatar(s.me.profile.fullName,s.me.profile.photoUrl,64.dp);Spacer(Modifier.width(16.dp));Column(Modifier.weight(1f)){Text(s.me.profile.fullName,style=MaterialTheme.typography.titleLarge);Text(s.me.profile.email,style=MaterialTheme.typography.bodySmall,color=Muted)}};Spacer(Modifier.height(18.dp));s.me.membership?.role?.let{Pill(roleName(it))};Spacer(Modifier.height(12.dp));Text(s.me.school?.schoolName?:s.me.cluster?.clusterName?:"",style=MaterialTheme.typography.bodyMedium);s.me.cluster?.let{Text("${it.district} • ${it.taluka}",style=MaterialTheme.typography.bodySmall,color=Muted)}}
        PremiumCard{
            SectionTitle(t(R.string.language));Spacer(Modifier.height(10.dp));Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){FilterChip(s.language=="mr",{vm.language("mr")},label={Text(t(R.string.marathi))});FilterChip(s.language=="en",{vm.language("en")},label={Text(t(R.string.english))})}
        }
        SoftButton(t(R.string.notification_permission),{if(Build.VERSION.SDK_INT>=33)permission.launch(Manifest.permission.POST_NOTIFICATIONS)else if(Build.VERSION.SDK_INT>=26)activity.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,activity.packageName))else activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:${activity.packageName}")))},Modifier.fillMaxWidth(),Icons.Outlined.Notifications)
        PremiumCard{Logo(40.dp);Spacer(Modifier.height(12.dp));Text(t(R.string.about),style=MaterialTheme.typography.titleMedium);Spacer(Modifier.height(8.dp));Text(t(R.string.about_text),style=MaterialTheme.typography.bodySmall,color=Muted);Spacer(Modifier.height(8.dp));Text(t(R.string.tagline),style=MaterialTheme.typography.bodySmall,color=Muted)}
        TextButton({logout=true},Modifier.fillMaxWidth()){Icon(Icons.AutoMirrored.Outlined.Logout,null,Modifier.size(18.dp));Spacer(Modifier.width(8.dp));Text(t(R.string.sign_out))}
    }
    if(logout)Confirmation(t(R.string.sign_out_confirm),{logout=false},{logout=false;vm.signOut(activity)})
    if(editing)AlertDialog(onDismissRequest={editing=false},title={Text(t(R.string.edit))},text={Column(verticalArrangement=Arrangement.spacedBy(12.dp)){Field(t(R.string.full_name),name,{name=it});Field(t(R.string.phone),phone,{phone=it.filter(Char::isDigit).take(10)})}},confirmButton={TextButton({editing=false;vm.action{vm.repo.call("me/profile","PATCH",mapOf("fullName" to name,"phoneNumber" to phone));vm.refreshMe()}}){Text(t(R.string.save))}},dismissButton={TextButton({editing=false}){Text(t(R.string.cancel))}})
}
