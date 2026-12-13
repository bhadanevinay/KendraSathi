package `in`.kendrasathi.app

import android.content.Intent
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import `in`.kendrasathi.app.core.localization.*
import `in`.kendrasathi.app.presentation.AppViewModel
import `in`.kendrasathi.app.presentation.KendraAppContent
import `in`.kendrasathi.app.domain.model.NotificationLink

@AndroidEntryPoint class MainActivity:ComponentActivity() {
    private val vm:AppViewModel by viewModels()
    private var link by mutableStateOf<NotificationLink?>(null)
    override fun attachBaseContext(newBase:Context){super.attachBaseContext(localizedContext(newBase))}
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);enableEdgeToEdge();readLink(intent);setContent{
        val s by vm.state.collectAsStateWithLifecycle()
        LaunchedEffect(s.language){if(contextLanguage(this@MainActivity)!=s.language)recreate()}
        KendraAppContent(s,vm,this@MainActivity,link){link=null}
    }}
    private fun readLink(intent:Intent?){if(intent?.hasExtra("notificationId")==true)link=NotificationLink(intent.getStringExtra("formId"),intent.getStringExtra("schoolId"),intent.getStringExtra("type"))}
    override fun onNewIntent(intent:Intent){super.onNewIntent(intent);setIntent(intent);readLink(intent)}
}
