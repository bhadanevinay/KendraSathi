package `in`.kendrasathi.app

import android.content.Intent
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.AndroidEntryPoint
import `in`.kendrasathi.app.core.designsystem.*
import `in`.kendrasathi.app.core.localization.*
import `in`.kendrasathi.app.core.navigation.DashboardNavigation
import `in`.kendrasathi.app.presentation.AppViewModel
import `in`.kendrasathi.app.presentation.auth.*
import `in`.kendrasathi.app.presentation.onboarding.OnboardingScreen
import `in`.kendrasathi.app.presentation.components.*
import kotlinx.coroutines.delay
import java.util.Locale

@AndroidEntryPoint class MainActivity:ComponentActivity() {
    private val vm:AppViewModel by viewModels()
    private var link by mutableStateOf<Pair<String?,String?>?>(null)
    override fun attachBaseContext(newBase:Context){super.attachBaseContext(localizedContext(newBase))}
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);enableEdgeToEdge();readLink(intent);setContent{
        val s by vm.state.collectAsStateWithLifecycle()
        LaunchedEffect(s.language){if(contextLanguage(this@MainActivity)!=s.language)recreate()}
        val config=Configuration(LocalConfiguration.current).apply{setLocale(Locale.forLanguageTag(s.language))}
        val localized=remember(s.language){createConfigurationContext(config)}
        CompositionLocalProvider(LocalContext provides localized,LocalConfiguration provides config){KendraTheme{
            val nav=rememberNavController()
            LaunchedEffect(s.stage,s.me.profile.uid){if(s.stage=="dashboard")nav.navigate("home"){popUpTo(nav.graph.id){inclusive=true};launchSingleTop=true}}
            LaunchedEffect(Unit){vm.navigation.collect{route->
                if(route.startsWith("open:")){val parts=route.split(":");vm.openForm(parts[1],parts.getOrNull(2)?.takeIf{it.isNotBlank()})}
                else {delay(60);if(route=="back")nav.popBackStack()else nav.navigate(route){launchSingleTop=true;if(route=="forms")popUpTo("home")}}
            }}
            LaunchedEffect(s.stage,link){if(s.stage=="dashboard"&&link!=null){val (form,school)=link!!;link=null;if(!form.isNullOrBlank())vm.openForm(form,school?.takeIf{it.isNotBlank()})else if(s.isHead)nav.navigate("members")}}
            Surface(Modifier.fillMaxSize(),color=Cream){Box(Modifier.fillMaxSize()){
                when(s.stage){
                    "splash"->SplashScreen()
                    "login"->Box(Modifier.systemBarsPadding()){LoginScreen(s,vm,this@MainActivity)}
                    "onboarding"->Box(Modifier.systemBarsPadding().imePadding()){OnboardingScreen(s,vm)}
                    "pending","suspended"->Box(Modifier.systemBarsPadding()){MembershipStatusScreen(s,vm,this@MainActivity)}
                    "dashboard"->DashboardNavigation(s,vm,this@MainActivity,nav)
                    else->Column(Modifier.align(Alignment.Center).padding(28.dp)){EmptyState(t(R.string.network_error));PrimaryButton(t(R.string.retry),{vm.reconnect()})}
                }
                if(s.busy)Surface(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(12.dp),shape=androidx.compose.foundation.shape.RoundedCornerShape(20.dp),shadowElevation=6.dp,color=Color.White){Row(Modifier.padding(horizontal=18.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically){CircularProgressIndicator(Modifier.size(22.dp),strokeWidth=2.dp,color=Orange);if(s.slow){Spacer(Modifier.width(12.dp));Text(t(R.string.cold_start),style=MaterialTheme.typography.bodySmall)}}}
                s.message?.let{message->val id=when(message){"local_draft"->R.string.local_draft;"form_saved"->R.string.form_saved;"export_saved"->R.string.export_saved;else->R.string.submitted_success};LaunchedEffect(message){delay(3200);vm.clearMessage()};Snackbar(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(20.dp)){Text(t(id))}}
                s.error?.let{error->AlertDialog(onDismissRequest=vm::clearError,title={Text(t(R.string.app_name))},text={Text(t(errorText(error)))},confirmButton={TextButton(vm::clearError){Text(t(R.string.close))}})}
            }}
        }}
    }}
    private fun readLink(intent:Intent?){if(intent?.hasExtra("notificationId")==true)link=intent.getStringExtra("formId") to intent.getStringExtra("schoolId")}
    override fun onNewIntent(intent:Intent){super.onNewIntent(intent);setIntent(intent);readLink(intent)}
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
    "CONFIGURATION_REQUIRED"->R.string.setup_details
    "ASSIGNMENT_LIMIT","ACTIVE_FORM_LIMIT"->R.string.form_limit
    else->R.string.service_error
}
