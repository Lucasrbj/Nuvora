package bo.nuvora.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class MainActivityLaunchTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `main activity launches navigates tabs and survives recreation`() {
        composeRule.waitUntil(timeoutMillis = 15_000) {
            runCatching {
                composeRule.onNodeWithTag("welcome_start_button").assertExists()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("welcome_start_button").assertIsDisplayed()
        composeRule.onNodeWithTag("welcome_start_button").performClick()
        composeRule.waitForIdle()

        composeRule.waitUntil(timeoutMillis = 15_000) {
            runCatching {
                composeRule.onNodeWithTag("nav_tab_inicio").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }

        composeRule.onNodeWithTag("nav_tab_personal").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_worker_fab").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_planillas").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_payroll_entry_fab").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_reportes").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("export_pdf_button").assertIsDisplayed()

        composeRule.onNodeWithTag("top_settings_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Configuración y normativa").assertIsDisplayed()

        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()

        composeRule.waitUntil(timeoutMillis = 15_000) {
            runCatching {
                composeRule.onNodeWithTag("nav_tab_inicio").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
    }
}
