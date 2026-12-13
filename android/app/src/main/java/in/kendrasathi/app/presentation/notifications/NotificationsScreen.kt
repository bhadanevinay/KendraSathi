package `in`.kendrasathi.app.presentation.notifications

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import `in`.kendrasathi.app.R
import `in`.kendrasathi.app.core.designsystem.*
import `in`.kendrasathi.app.presentation.*
import `in`.kendrasathi.app.presentation.components.*

@Composable fun NotificationsScreen(s:UiState,vm:AppViewModel) {
    LaunchedEffect(Unit){vm.loadNotifications()}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
        PageTitle(t(R.string.notifications),action={IconButton({vm.markAllRead()}){Icon(Icons.Outlined.DoneAll,t(R.string.mark_all_read))}})
        if(s.notifications.isEmpty())EmptyState(t(R.string.empty_notifications),icon=Icons.Outlined.NotificationsNone)
        s.notifications.forEach{n->PremiumCard(onClick={vm.markRead(n)}){
            Row(verticalAlignment=Alignment.Top){IconTile(when(n.type){"FORM_PUBLISHED"->Icons.Outlined.Description;"SCHOOL_SUBMITTED"->Icons.Outlined.TaskAlt;else->Icons.Outlined.PeopleOutline},if(n.isRead)Muted else Orange);Spacer(Modifier.width(14.dp));Column(Modifier.weight(1f)){
                Text(t(when(n.type){"FORM_PUBLISHED"->R.string.new_form_notification;"SCHOOL_SUBMITTED"->R.string.response_notification;"MEMBERSHIP_REQUEST"->R.string.request_notification;"NOTIFICATION_TEST"->R.string.test_notification_title;else->R.string.approval_notification}),style=MaterialTheme.typography.titleMedium)
                val detail=listOfNotNull(n.messageArguments["title"]?.takeIf{it.isNotBlank()},n.messageArguments["schoolName"]?.takeIf{it.isNotBlank()},n.messageArguments["name"]?.takeIf{it.isNotBlank()}).joinToString(" • ")
                if(detail.isNotBlank()){Spacer(Modifier.height(6.dp));Text(detail,style=MaterialTheme.typography.bodyMedium,color=Muted)}
                Spacer(Modifier.height(10.dp));Text(prettyDate(n.createdAt),style=MaterialTheme.typography.labelSmall,color=Muted)
            };if(!n.isRead)Badge(containerColor=Orange)}
        }}
        if(s.cursors["notifications"]!=null)SoftButton(t(R.string.load_more),{vm.loadNotifications(true)},Modifier.fillMaxWidth())
    }
}
