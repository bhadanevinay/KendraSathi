package `in`.kendrasathi.app

import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.lifecycle.ViewModelProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import `in`.kendrasathi.app.core.designsystem.KendraTheme
import `in`.kendrasathi.app.domain.model.*
import `in`.kendrasathi.app.presentation.*
import `in`.kendrasathi.app.presentation.settings.ProfileScreen
import org.junit.Rule
import org.junit.Test
import androidx.compose.runtime.*

class ProfileRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    @Test fun profileSettingsAndDocumentPickerHaveAnActivityResultOwner() {
        // Fixtures stay inside androidTest; the real screen and Activity own the launchers.
        val state=UiState(stage="dashboard",me=Me(profile=Profile(fullName="Test Teacher",email="test@example.test"),membership=Membership(role=Role.TEACHER,status="APPROVED")))
        compose.activityRule.scenario.onActivity{activity->
            val vm=ViewModelProvider(activity)[AppViewModel::class.java]
            activity.setContent{KendraTheme{
                rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){}
                ProfileScreen(state,vm,activity)
            }}
        }
        compose.onNodeWithText("Test Teacher").assertExists()
        compose.onNodeWithTag("profile-notifications").assertExists()
        compose.onNodeWithTag("send-test-notification").assertExists()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.edit)).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.full_name)).assertExists()
        compose.onNodeWithText(compose.activity.getString(R.string.cancel)).performClick()
    }
    @Test fun authenticatedProfileSurvivesNavigationHostRecreation() {
        val generation=mutableIntStateOf(0)
        val state=UiState(stage="dashboard",me=Me(profile=Profile(uid="test-account",fullName="Test Teacher"),membership=Membership(role=Role.TEACHER,status="APPROVED")))
        compose.activityRule.scenario.onActivity{activity->
            val vm=ViewModelProvider(activity)[AppViewModel::class.java]
            activity.setContent{key(generation.intValue){KendraAppContent(state,vm,activity,null,{})}}
        }
        repeat(2){
            compose.onNode(hasText(compose.activity.getString(R.string.profile)) and hasClickAction()).performClick()
            compose.onNodeWithTag("profile-notifications").assertExists()
            if(it==0)compose.runOnIdle{generation.intValue++}
        }
    }
    @Test fun notificationLinkWaitsForTheNavigationHostBeforeConsumption() {
        val pending=mutableStateOf<NotificationLink?>(NotificationLink(null,null,"NOTIFICATION_TEST"))
        val state=UiState(stage="dashboard",me=Me(profile=Profile(uid="test-account"),membership=Membership(role=Role.TEACHER,status="APPROVED")))
        compose.activityRule.scenario.onActivity{activity->
            val vm=ViewModelProvider(activity)[AppViewModel::class.java]
            activity.setContent{KendraAppContent(state,vm,activity,pending.value){pending.value=null}}
        }
        compose.onNodeWithText(compose.activity.getString(R.string.empty_notifications)).assertExists()
        compose.runOnIdle{check(pending.value==null)}
    }
}
