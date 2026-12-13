package `in`.kendrasathi.app.presentation.members

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import `in`.kendrasathi.app.R
import `in`.kendrasathi.app.core.designsystem.*
import `in`.kendrasathi.app.domain.model.*
import `in`.kendrasathi.app.presentation.*
import `in`.kendrasathi.app.presentation.components.*

@Composable fun MembersScreen(s:UiState,vm:AppViewModel,back:()->Unit) {
    var tab by rememberSaveable{mutableIntStateOf(2)};var search by rememberSaveable{mutableStateOf("")};var confirmation by remember{mutableStateOf<Pair<Membership,String>?>(null)}
    LaunchedEffect(Unit){vm.loadMembers()}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
        PageTitle(t(R.string.members),s.me.cluster?.clusterName,back);SearchField(search,{search=it})
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf(t(R.string.teacher),t(R.string.principal),t(R.string.pending_requests)).forEachIndexed{i,label->FilterChip(tab==i,{tab=i},label={Text(label)})}}
        val members=(if(tab==2)s.requests else s.members.filter{it.role==(if(tab==0)Role.TEACHER else Role.PRINCIPAL)&&it.status!="PENDING"}).filter{(it.fullName+it.schoolName+it.email).contains(search,true)}
        if(members.isEmpty()&&!s.busy)EmptyState(t(R.string.empty_members),icon=Icons.Outlined.PeopleOutline)
        members.forEach{m->PremiumCard{Row(verticalAlignment=Alignment.CenterVertically){Avatar(m.fullName,m.photoUrl);Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text(m.fullName,style=MaterialTheme.typography.titleMedium);Text(roleName(m.role),style=MaterialTheme.typography.bodySmall,color=Muted)}};Spacer(Modifier.height(12.dp));Text(m.schoolName,style=MaterialTheme.typography.bodyMedium);Text(m.email,style=MaterialTheme.typography.bodySmall,color=Muted);Spacer(Modifier.height(8.dp));Pill(t(when(m.status){"APPROVED"->R.string.approved;"PENDING"->R.string.pending;"SUSPENDED"->R.string.suspend;else->R.string.rejected}));Spacer(Modifier.height(12.dp));Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){if(m.status=="PENDING"){PrimaryButton(t(R.string.approve),{vm.memberAction(m,"approve")},enabled=!s.busy);SoftButton(t(R.string.reject),{confirmation=m to "reject"},enabled=!s.busy)}else if(m.status=="APPROVED")SoftButton(t(R.string.suspend),{confirmation=m to "suspend"},enabled=!s.busy)else if(m.status=="SUSPENDED")SoftButton(t(R.string.reactivate),{vm.memberAction(m,"reactivate")},enabled=!s.busy)}}}
        if(s.cursors[if(tab==2)"requests"else"members"]!=null)SoftButton(t(R.string.load_more),{vm.loadMembers(true)},Modifier.fillMaxWidth())
    }
    confirmation?.let{(m,a)->Confirmation("${m.fullName}: ${t(if(a=="reject")R.string.reject else R.string.suspend)}?",{confirmation=null},{confirmation=null;vm.memberAction(m,a)})}
}
