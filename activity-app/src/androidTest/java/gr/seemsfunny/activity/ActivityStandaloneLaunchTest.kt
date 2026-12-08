package gr.seemsfunny.activity

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class ActivityStandaloneLaunchTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ActivityStandaloneActivity>()

    @Test
    fun standaloneActivityOpensWithoutApplicationsLauncher() {
        assertFalse(composeRule.activity.isFinishing)
    }
}
