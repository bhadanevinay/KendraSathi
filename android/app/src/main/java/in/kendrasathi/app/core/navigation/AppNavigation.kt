package `in`.kendrasathi.app.core.navigation

import android.app.Activity
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.*
import `in`.kendrasathi.app.R
import `in`.kendrasathi.app.core.designsystem.*
import `in`.kendrasathi.app.presentation.*
import `in`.kendrasathi.app.presentation.clusterhead.DashboardScreen
import `in`.kendrasathi.app.presentation.schools.*
import `in`.kendrasathi.app.presentation.members.MembersScreen
import `in`.kendrasathi.app.presentation.forms.*
import `in`.kendrasathi.app.presentation.formbuilder.FormBuilderScreen
import `in`.kendrasathi.app.presentation.notifications.NotificationsScreen
import `in`.kendrasathi.app.presentation.settings.ProfileScreen
import `in`.kendrasathi.app.presentation.components.*

@Composable fun DashboardNavigation(s:UiState,vm:AppViewModel,activity:Activity,nav:NavHostController) {
    val entry by nav.currentBackStackEntryAsState();val route=entry?.destination?.route?:"home"
    val roots=listOf("home","forms","schools","notifications","profile")
    val navigate:(String)->Unit={destination->
        if(destination=="school_edit")vm.selectSchool(`in`.kendrasathi.app.domain.model.School())
        nav.navigate(destination){launchSingleTop=true;if(destination in roots){popUpTo("home"){saveState=true};restoreState=true}}
    }
    val back:()->Unit={nav.popBackStack()}
    Scaffold(containerColor=Cream,bottomBar={if(route in roots)BottomBar(route,s.isHead,navigate)}) {padding->
        NavHost(nav,startDestination="home",modifier=Modifier.padding(padding).imePadding()) {
            composable("home"){DashboardScreen(s,navigate,{id->val form=s.liveForms.find{it.formId==id};if(s.isHead&&form?.status=="DRAFT")vm.startBuilder(form)else vm.openForm(id)},{vm.startBuilder()})}
            composable("forms"){FormsScreen(s,vm)}
            composable("schools"){if(s.isHead)SchoolsScreen(s,vm,navigate)}
            composable("school_edit"){if(s.isHead)SchoolEditorScreen(s,vm,back)}
            composable("school_detail"){if(s.isHead)SchoolDetailScreen(s,vm,{nav.navigate(it)},back)}
            composable("members"){if(s.isHead)MembersScreen(s,vm,back)}
            composable("builder"){if(s.isHead)FormBuilderScreen(s,vm,back)}
            composable("preview"){FillFormScreen(s,vm,back,true)}
            composable("fill"){FillFormScreen(s,vm,back)}
            composable("responses"){if(s.isHead)ResponsesScreen(s,vm,back)}
            composable("notifications"){NotificationsScreen(s,vm)}
            composable("profile"){ProfileScreen(s,vm,activity)}
            composable("cluster_success"){
                Column(Modifier.fillMaxSize().padding(28.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){IconTile(Icons.Outlined.TaskAlt,Success,84.dp);Spacer(Modifier.height(22.dp));Text(t(R.string.cluster_created),style=MaterialTheme.typography.headlineMedium);Spacer(Modifier.height(24.dp));PrimaryButton(t(R.string.add_school),{vm.selectSchool(`in`.kendrasathi.app.domain.model.School());nav.navigate("school_edit")},Modifier.fillMaxWidth());Spacer(Modifier.height(12.dp));SoftButton(t(R.string.go_home),{navigate("home")},Modifier.fillMaxWidth())}
            }
        }
    }
}
@Composable private fun BottomBar(current:String,head:Boolean,navigate:(String)->Unit) {
    val entries=mutableListOf(Triple("home",R.string.home,Icons.Outlined.Home),Triple("forms",R.string.forms,Icons.Outlined.Description))
    if(head)entries.add(Triple("schools",R.string.schools,Icons.Outlined.Apartment))
    entries.add(Triple("notifications",R.string.notifications,Icons.Outlined.NotificationsNone));entries.add(Triple("profile",R.string.profile,Icons.Outlined.PersonOutline))
    Surface(color=Color.White,shape=RoundedCornerShape(topStart=28.dp,topEnd=28.dp),shadowElevation=10.dp) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal=10.dp,vertical=8.dp)){
            entries.forEach{(route,label,icon)->val selected=current==route;Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable{navigate(route)}.padding(vertical=8.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)){
                Box(Modifier.size(34.dp).background(if(selected)Charcoal else Color.Transparent,CircleShape),contentAlignment=Alignment.Center){Icon(icon,t(label),Modifier.size(21.dp),tint=if(selected)Color.White else Color(0xFFB5AFAB))};Text(t(label),style=MaterialTheme.typography.labelSmall,color=if(selected)Charcoal else Muted)
            }}
        }
    }
}
