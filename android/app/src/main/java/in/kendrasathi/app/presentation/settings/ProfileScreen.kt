package `in`.kendrasathi.app.presentation.settings

import android.app.Activity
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.stringResource
import `in`.kendrasathi.app.BuildConfig
import `in`.kendrasathi.app.R
import `in`.kendrasathi.app.core.designsystem.*
import `in`.kendrasathi.app.presentation.*
import `in`.kendrasathi.app.presentation.components.*

@Composable fun ProfileScreen(s:UiState,vm:AppViewModel,activity:Activity) {
    var logout by remember{mutableStateOf(false)};var editing by remember{mutableStateOf(false)};var name by remember(s.me.profile.fullName){mutableStateOf(s.me.profile.fullName)};var phone by remember(s.me.profile.phoneNumber){mutableStateOf(s.me.profile.phoneNumber)}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(18.dp)){
        PageTitle(t(R.string.profile),action={IconButton({editing=true}){Icon(Icons.Outlined.Edit,t(R.string.edit))}})
        PremiumCard{Row(verticalAlignment=Alignment.CenterVertically){PassportPhoto(s.me.profile.fullName,s.me.profile.photoUrl,width=74.dp,height=92.dp);Spacer(Modifier.width(16.dp));Column(Modifier.weight(1f)){Text(s.me.profile.fullName,style=MaterialTheme.typography.titleLarge);Text(s.me.profile.email,style=MaterialTheme.typography.bodySmall,color=Muted)}};Spacer(Modifier.height(18.dp));s.me.membership?.role?.let{Pill(roleName(it))};Spacer(Modifier.height(12.dp));Text(s.me.school?.schoolName?:s.me.cluster?.clusterName?:"",style=MaterialTheme.typography.bodyMedium);s.me.cluster?.let{Text("${it.district} • ${it.taluka}",style=MaterialTheme.typography.bodySmall,color=Muted)}}
        PremiumCard{
            SectionTitle(t(R.string.language));Spacer(Modifier.height(10.dp));Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){FilterChip(s.language=="mr",{vm.language("mr")},label={Text(t(R.string.marathi))});FilterChip(s.language=="en",{vm.language("en")},label={Text(t(R.string.english))})}
        }
        NotificationSettings(activity,s.busy,vm::notificationsEnabled,vm::sendTestNotification)
        PremiumCard{
            Logo(40.dp)
            Spacer(Modifier.height(12.dp))
            Text(t(R.string.about),style=MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text(t(R.string.about_text),style=MaterialTheme.typography.bodyMedium,color=Muted)
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.app_version,BuildConfig.VERSION_NAME),style=MaterialTheme.typography.bodySmall,color=Muted)
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color=Line)
            Spacer(Modifier.height(16.dp))
            Text(t(R.string.app_concept_label),style=MaterialTheme.typography.labelMedium,color=Muted)
            Spacer(Modifier.height(6.dp))
            Text(t(R.string.app_concept_name),style=MaterialTheme.typography.titleSmall)
            Text(t(R.string.app_concept_role),style=MaterialTheme.typography.bodySmall,color=Muted)
        }
        TextButton({logout=true},Modifier.fillMaxWidth()){Icon(Icons.AutoMirrored.Outlined.Logout,null,Modifier.size(18.dp));Spacer(Modifier.width(8.dp));Text(t(R.string.sign_out))}
        Text(t(R.string.developer_credit),Modifier.fillMaxWidth().padding(bottom=20.dp),style=MaterialTheme.typography.bodySmall,color=Muted,textAlign=TextAlign.Center)
    }
    if(logout)Confirmation(t(R.string.sign_out_confirm),{logout=false},{logout=false;vm.signOut(activity)})
    if(editing)AlertDialog(onDismissRequest={editing=false},title={Text(t(R.string.edit))},text={Column(verticalArrangement=Arrangement.spacedBy(12.dp)){Field(t(R.string.full_name),name,{name=it});Field(t(R.string.phone),phone,{phone=it.filter(Char::isDigit).take(10)})}},confirmButton={TextButton({editing=false;vm.action{vm.repo.call("me/profile","PATCH",mapOf("fullName" to name,"phoneNumber" to phone));vm.refreshMe()}}){Text(t(R.string.save))}},dismissButton={TextButton({editing=false}){Text(t(R.string.cancel))}})
}
