package `in`.kendrasathi.app.presentation.clusterhead

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import `in`.kendrasathi.app.R
import `in`.kendrasathi.app.core.designsystem.*
import `in`.kendrasathi.app.presentation.UiState
import `in`.kendrasathi.app.presentation.components.*

@Composable fun DashboardScreen(s:UiState,navigate:(String)->Unit,onForm:(String)->Unit,onBuilder:()->Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=22.dp),verticalArrangement=Arrangement.spacedBy(24.dp)) {
        Row(Modifier.fillMaxWidth().padding(top=14.dp),verticalAlignment=Alignment.CenterVertically){Logo(36.dp);Spacer(Modifier.width(10.dp));Text(t(R.string.app_name),style=MaterialTheme.typography.titleMedium);Spacer(Modifier.weight(1f));Box{IconButton({navigate("notifications")},Modifier.background(Color.White,CircleShape)){Icon(Icons.Outlined.Notifications,t(R.string.notifications))};val count=s.notifications.count{!it.isRead};if(count>0)Badge(Modifier.align(Alignment.TopEnd),containerColor=Orange){Text(count.toString())}}}
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp))) {
            GradientArtwork(Modifier.matchParentSize())
            Column(Modifier.padding(22.dp),verticalArrangement=Arrangement.spacedBy(22.dp)) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)){
                    PassportPhoto(s.me.profile.fullName,s.me.profile.photoUrl,width=92.dp,height=114.dp){navigate("profile")}
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        s.me.membership?.role?.let{role->Surface(shape=CircleShape,color=Color.White.copy(.23f)){Text(roleName(role),Modifier.padding(horizontal=12.dp,vertical=5.dp),style=MaterialTheme.typography.labelSmall,color=Color.White)}}
                        Spacer(Modifier.height(4.dp))
                        Text(t(R.string.greeting),style=MaterialTheme.typography.bodyMedium,color=Color.White.copy(.88f))
                        Text(s.me.profile.fullName,style=MaterialTheme.typography.headlineSmall,color=Color.White)
                        Text(if(s.isHead)s.me.cluster?.clusterName?:""else s.me.school?.schoolName?:"",style=MaterialTheme.typography.bodyMedium,color=Color.White.copy(.92f))
                    }
                }
                if(s.isHead&&(s.me.cluster?.pendingMemberCount?:0)>0)Surface(Modifier.fillMaxWidth().clickable{navigate("members")},shape=CircleShape,color=Color.White.copy(.64f)){
                    Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){Icon(Icons.Outlined.PersonAdd,null,tint=Charcoal);Spacer(Modifier.width(10.dp));Text("${s.me.cluster?.pendingMemberCount} · ${t(R.string.request_banner)}",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall);Icon(Icons.AutoMirrored.Outlined.ArrowForward,null,Modifier.size(16.dp))}
                }
                Surface(shape=RoundedCornerShape(24.dp),color=Color.White.copy(.96f),shadowElevation=5.dp){Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(t(if(s.isHead)R.string.active_forms else R.string.pending_forms),style=MaterialTheme.typography.titleMedium);Text(t(R.string.cluster_space),style=MaterialTheme.typography.bodySmall,color=Muted)};IconTile(Icons.Outlined.Description,Orange,42.dp)}
                    HorizontalDivider(color=Line)
                    Row(verticalAlignment=Alignment.CenterVertically){val count=if(s.isHead)s.me.cluster?.activeFormCount?:0 else s.liveForms.count{it.submittedAt==null&&it.status=="ACTIVE"&&(!it.deadline.isNullOrBlank()).let{has->!has||runCatching{java.time.Instant.parse(it.deadline).isAfter(java.time.Instant.now())}.getOrDefault(false)}};Text(count.toString(),Modifier.weight(1f),style=MaterialTheme.typography.headlineLarge);PrimaryButton(t(if(s.isHead)R.string.create_form else R.string.view_all),if(s.isHead)onBuilder else ({navigate("forms")}),icon=if(s.isHead)Icons.Outlined.Add else null)}
                }}
            }
        }
        Column(verticalArrangement=Arrangement.spacedBy(14.dp)) {
            SectionTitle(t(R.string.overview))
            if(s.isHead){
                val c=s.me.cluster
                Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){StatTile((c?.schoolCount?:0).toString(),t(R.string.total_schools),Icons.Outlined.Apartment,Modifier.weight(1f)){navigate("schools")};StatTile((c?.teacherCount?:0).toString(),t(R.string.total_teachers),Icons.Outlined.PeopleOutline,Modifier.weight(1f)){navigate("members")}}
                Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){StatTile((c?.submittedCount?:0).toString(),t(R.string.received_responses),Icons.Outlined.TaskAlt,Modifier.weight(1f),Success){navigate("forms")};StatTile((c?.pendingResponseCount?:0).toString(),t(R.string.pending_responses),Icons.Outlined.Schedule,Modifier.weight(1f)){navigate("forms")}}
                Row(verticalAlignment=Alignment.CenterVertically){Icon(Icons.Outlined.Badge,null,Modifier.size(15.dp),tint=Muted);Spacer(Modifier.width(6.dp));Text("${c?.principalCount?:0} ${t(R.string.total_principals)}",style=MaterialTheme.typography.bodySmall,color=Muted)}
            }else{
                Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){StatTile(s.liveForms.size.toString(),t(R.string.received_forms),Icons.Outlined.Description,Modifier.weight(1f)){navigate("forms")};StatTile(s.liveForms.count{it.submittedAt!=null}.toString(),t(R.string.submitted_forms),Icons.Outlined.TaskAlt,Modifier.weight(1f),Success){navigate("forms")}}
                Text(t(R.string.window_limited),style=MaterialTheme.typography.labelSmall,color=Muted)
            }
        }
        Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
            SectionTitle(t(R.string.quick_actions))
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                if(s.isHead){ServicePill(t(R.string.create_form),Icons.Outlined.Add,onBuilder);ServicePill(t(R.string.add_school),Icons.Outlined.Apartment){navigate("school_edit")};ServicePill(t(R.string.members),Icons.Outlined.PeopleOutline){navigate("members")}}
                else {ServicePill(t(R.string.forms),Icons.Outlined.Description){navigate("forms")};ServicePill(t(R.string.school_history),Icons.Outlined.History){navigate("forms")}}
                ServicePill(t(R.string.notifications),Icons.Outlined.Notifications){navigate("notifications")}
            }
        }
        Column(verticalArrangement=Arrangement.spacedBy(14.dp)){SectionTitle(t(R.string.recent_forms),t(R.string.view_all)){navigate("forms")};if(s.liveForms.isEmpty())EmptyState(t(R.string.empty_forms),t(R.string.empty_forms_sub));s.liveForms.take(3).forEach{form->FormCard(form,s.isHead,{onForm(form.formId)},{onForm(form.formId)})}}
        Row(Modifier.fillMaxWidth().padding(bottom=22.dp),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){Icon(Icons.Outlined.Lock,null,Modifier.size(13.dp),tint=Muted);Spacer(Modifier.width(6.dp));Text(t(R.string.privacy_note),style=MaterialTheme.typography.labelSmall,color=Muted)}
    }
}
@Composable private fun StatTile(value:String,label:String,icon:ImageVector,modifier:Modifier,color:Color=Orange,onClick:()->Unit) {
    PremiumCard(modifier,onClick){Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Icon(icon,null,Modifier.size(20.dp),tint=color);Spacer(Modifier.weight(1f));Text(value,style=MaterialTheme.typography.headlineMedium)};Spacer(Modifier.height(12.dp));Text(label,style=MaterialTheme.typography.bodySmall,color=Muted)}
}
@Composable private fun ServicePill(label:String,icon:ImageVector,onClick:()->Unit) {Surface(shape=CircleShape,shadowElevation=2.dp,color=Color.White,border=BorderStroke(1.dp,Line)){Row(Modifier.clickable(onClick=onClick).padding(horizontal=16.dp,vertical=13.dp),verticalAlignment=Alignment.CenterVertically){Icon(icon,null,Modifier.size(17.dp),tint=Muted);Spacer(Modifier.width(8.dp));Text(label,style=MaterialTheme.typography.bodySmall)}}}
