package bo.nuvora.app

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import bo.nuvora.app.data.backups.EncryptedBackupManager
import bo.nuvora.app.data.database.NuvoraDatabase
import bo.nuvora.app.data.preferences.UserPreferencesRepository
import bo.nuvora.app.data.repositories.NuvoraRepository
import bo.nuvora.app.presentation.MainViewModel
import bo.nuvora.app.presentation.navigation.NuvoraApp
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class NuvoraUiFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: NuvoraDatabase
    private lateinit var viewModel: MainViewModel

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, NuvoraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = NuvoraRepository(db)
        val isolatedDataStore = PreferenceDataStoreFactory.create(
            produceFile = { File(context.filesDir, "ui_flow_test_${UUID.randomUUID()}.preferences_pb") }
        )
        val prefs = UserPreferencesRepository(context, isolatedDataStore)
        val backup = EncryptedBackupManager(db)
        viewModel = MainViewModel(repo, prefs, backup)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `flujo bienvenida hacia dashboard y pestanas principales`() {
        composeRule.setContent {
            NuvoraApp(viewModel = viewModel)
        }

        // Wait until initialization finishes and Welcome screen is shown
        composeRule.waitUntil(timeoutMillis = 10_000) {
            runCatching {
                composeRule.onNodeWithTag("welcome_start_button").assertExists()
                true
            }.getOrDefault(false)
        }

        composeRule.onNodeWithText("NUVORA").assertIsDisplayed()
        composeRule.onNodeWithText("Números claros. Gestión segura.").assertIsDisplayed()
        composeRule.onNodeWithTag("welcome_start_button").performClick()
        composeRule.waitForIdle()

        composeRule.waitUntil(timeoutMillis = 10_000) {
            runCatching {
                composeRule.onNodeWithTag("nav_tab_inicio").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }

        composeRule.onNodeWithTag("nav_tab_personal").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_worker_fab").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_reportes").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("export_pdf_button").assertIsDisplayed()
        composeRule.onNodeWithTag("export_xlsx_button").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_planillas").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_payroll_entry_fab").assertIsDisplayed()

        composeRule.onNodeWithTag("top_settings_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Configuración y normativa").assertIsDisplayed()
    }
}
