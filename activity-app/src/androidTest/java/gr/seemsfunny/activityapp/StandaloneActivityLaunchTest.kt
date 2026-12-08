package gr.seemsfunny.activityapp

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.core.app.ActivityScenario
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StandaloneActivityLaunchTest {
    @Test
    fun standaloneActivityLaunchesWithoutApplications() {
        ActivityScenario.launch(ActivityMainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertNotNull(activity.window)
            }
        }
    }
}
