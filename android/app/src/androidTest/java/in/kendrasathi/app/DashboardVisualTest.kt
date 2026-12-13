package `in`.kendrasathi.app

import androidx.compose.runtime.*
import androidx.compose.ui.test.junit4.createComposeRule
import `in`.kendrasathi.app.core.designsystem.KendraTheme
import `in`.kendrasathi.app.domain.model.*
import `in`.kendrasathi.app.presentation.UiState
import `in`.kendrasathi.app.presentation.clusterhead.DashboardScreen
import org.junit.Rule
import org.junit.Test
import androidx.compose.ui.test.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

/** Test fixtures only. No sample data is shipped to production dashboards. */
class DashboardVisualTest {
    @get:Rule val compose=createComposeRule()
    @Test fun clusterHeadDashboardUsesDatabaseState(){
        val state=UiState(stage="dashboard",me=Me(profile=Profile(fullName="अनिल देशमुख"),membership=Membership(role=Role.CLUSTER_HEAD,status="APPROVED"),cluster=Cluster(clusterName="पिंपरी शैक्षणिक केंद्र",schoolCount=12,teacherCount=68,principalCount=12,activeFormCount=3,pendingMemberCount=2,submittedCount=24,pendingResponseCount=12)))
        compose.setContent{KendraTheme{DashboardScreen(state,{}, {}, {})}}
        compose.onNodeWithText("अनिल देशमुख").assertExists()
        compose.onNodeWithText("पिंपरी शैक्षणिक केंद्र").assertExists()
        compose.onNodeWithText("68",useUnmergedTree=true).assertExists()
        val target=File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null),"dashboard-test-fixture.png")
        target.outputStream().use{compose.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
        val output=InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
        if(output!=null)File(output).apply{mkdirs()}.resolve("dashboard-test-fixture.png").outputStream().use{compose.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
    }
}
