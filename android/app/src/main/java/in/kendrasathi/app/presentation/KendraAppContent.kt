package `in`.kendrasathi.app.presentation

import android.app.Activity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.rememberNavController
import `in`.kendrasathi.app.R
import `in`.kendrasathi.app.core.designsystem.*
import `in`.kendrasathi.app.core.navigation.DashboardNavigation
import `in`.kendrasathi.app.presentation.auth.*
import `in`.kendrasathi.app.presentation.components.*
import `in`.kendrasathi.app.presentation.onboarding.OnboardingScreen
import `in`.kendrasathi.app.domain.model.NotificationLink
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** Retain the Activity context and owners supplied by setContent across language recreation. */
@Composable fun KendraAppContent(s:UiState,vm:AppViewModel,activity:Activity,link:NotificationLink?,consumeLink:()->Unit) {
    KendraTheme { key(s.me.profile.uid) {
        val nav=rememberNavController()
        LaunchedEffect(nav){vm.navigation.collect{route->
            if(route.startsWith("open:")) {
                val parts=route.split(":")
                vm.openForm(parts[1],parts.getOrNull(2)?.takeIf{it.isNotBlank()})
            } else {
                // Scaffold attaches its NavHost during layout, after parent effects can start.
                nav.currentBackStackEntryFlow.first()
                if(route=="back")nav.popBackStack()else nav.navigate(route){launchSingleTop=true;if(route=="forms")popUpTo("home")}
            }
        }}
        LaunchedEffect(s.stage,link){
            if(s.stage=="dashboard"&&link!=null) {
                nav.currentBackStackEntryFlow.first()
                if(!link.formId.isNullOrBlank())vm.openForm(link.formId,link.schoolId?.takeIf{it.isNotBlank()})
                else nav.navigate(if(link.type=="MEMBERSHIP_REQUEST"&&s.isHead)"members" else "notifications")
                consumeLink()
            }
        }
        Surface(Modifier.fillMaxSize(),color=Cream) { Box(Modifier.fillMaxSize()) {
            when(s.stage) {
                "splash"->SplashScreen()
                "login"->Box(Modifier.systemBarsPadding()){LoginScreen(s,vm,activity)}
                "onboarding"->Box(Modifier.systemBarsPadding().imePadding()){OnboardingScreen(s,vm)}
                "pending","suspended"->Box(Modifier.systemBarsPadding()){MembershipStatusScreen(s,vm,activity)}
                "dashboard"->DashboardNavigation(s,vm,activity,nav)
                else->Column(Modifier.align(Alignment.Center).padding(28.dp)){EmptyState(t(R.string.network_error));PrimaryButton(t(R.string.retry),{vm.reconnect()})}
            }
            if(s.busy)Surface(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(12.dp),shape=RoundedCornerShape(20.dp),shadowElevation=6.dp,color=Color.White){
                Row(Modifier.padding(horizontal=18.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically){CircularProgressIndicator(Modifier.size(22.dp),strokeWidth=2.dp,color=Orange);if(s.slow){Spacer(Modifier.width(12.dp));Text(t(R.string.cold_start),style=MaterialTheme.typography.bodySmall)}}
            }
            s.message?.let{message->
                val id=when(message){"local_draft"->R.string.local_draft;"form_saved"->R.string.form_saved;"export_saved"->R.string.export_saved;"notification_test_queued"->R.string.notification_test_queued;else->R.string.submitted_success}
                LaunchedEffect(message){delay(3200);vm.clearMessage()}
                Snackbar(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(20.dp)){Text(t(id))}
            }
            s.error?.let{error->AlertDialog(onDismissRequest=vm::clearError,title={Text(t(R.string.app_name))},text={Text(t(errorText(error)))},confirmButton={TextButton(vm::clearError){Text(t(R.string.close))}})}
        }}
    }}
}
private fun errorText(code:String)=when(code){
    "NETWORK_ERROR"->R.string.network_error
    "SCHOOL_ALREADY_SUBMITTED"->R.string.already_submitted
    "DUPLICATE_CLUSTER"->R.string.duplicate_cluster
    "DUPLICATE_SCHOOL"->R.string.duplicate_school
    "FORBIDDEN","PERMISSION_DENIED","FORM_NOT_ASSIGNED","MEMBERSHIP_REQUIRED","SCHOOL_INACTIVE","NOT_FOUND"->R.string.permission_error
    "DEADLINE_PASSED"->R.string.expired
    "FORM_CLOSED"->R.string.closed
    "INVALID_REQUEST","INVALID_ANSWERS","INVALID_ANSWER","REQUIRED_ANSWER","INVALID_SCHOOL","INVALID_DEADLINE","PUBLISHED_SCHEMA_IMMUTABLE"->R.string.validation_error
    "OFFLINE_SUBMIT"->R.string.offline_submit
    "DEVICE_NOT_REGISTERED"->R.string.notification_registration_error
    "CONFIGURATION_REQUIRED"->R.string.setup_details
    "ASSIGNMENT_LIMIT","ACTIVE_FORM_LIMIT"->R.string.form_limit
    else->R.string.service_error
}
