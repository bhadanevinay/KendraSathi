package `in`.kendrasathi.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class LoginFlowTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    @Test fun defaultMarathiAndSetupActionAreVisible(){
        compose.waitUntil(10000){compose.onAllNodesWithText("Google ने लॉगिन करा").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("आपले स्वागत आहे!").assertExists()
        compose.onNodeWithText("Google ने लॉगिन करा").performScrollTo().performClick()
        compose.waitUntil(5000){compose.onAllNodesWithText("अॅप जोडणी आवश्यक").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("अॅप जोडणी आवश्यक").assertExists()
    }
    @Test fun languageSwitchUpdatesScreenAndDialogsAfterRecreation(){
        compose.waitUntil(10000){compose.onAllNodesWithText("English").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("English").performClick()
        compose.waitUntil(10000){compose.onAllNodesWithText("Sign in with Google").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Sign in with Google").performScrollTo().performClick()
        compose.onNodeWithText("App connection required").assertExists()
        compose.onNodeWithText("Close").performClick()
        compose.onNodeWithText("मराठी").performScrollTo().performClick()
        compose.waitUntil(10000){compose.onAllNodesWithText("Google ने लॉगिन करा").fetchSemanticsNodes().isNotEmpty()}
    }
}
