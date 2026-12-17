package com.straphanger.app

import android.content.res.Configuration
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.core.view.WindowInsetsControllerCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlin.test.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** The system bar icons follow the phone's light or dark setting, also when it changes live. */
@RunWith(AndroidJUnit4::class)
class SystemBarsTest {
  private fun ComponentActivity.lightIcons(): Pair<Boolean, Boolean> {
    val controller = WindowInsetsControllerCompat(window, window.decorView)
    return controller.isAppearanceLightStatusBars to controller.isAppearanceLightNavigationBars
  }

  /** What an activity that handles uiMode itself receives when the setting changes. */
  private fun ComponentActivity.changeNightMode(night: Boolean) {
    val config = Configuration(resources.configuration)
    val mode = if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
    config.uiMode = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or mode
    onConfigurationChanged(config)
    shadowOf(Looper.getMainLooper()).idle()
  }

  @Test
  fun barIconsAreDarkInLightModeAndLightInDarkModeBothWays() {
    ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
      scenario.onActivity { activity ->
        activity.followSystemBars()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(true to true, activity.lightIcons(), "light mode: dark icons")

        activity.changeNightMode(night = true)
        assertEquals(false to false, activity.lightIcons(), "dark mode: light icons")

        activity.changeNightMode(night = false)
        assertEquals(true to true, activity.lightIcons(), "back to light mode: dark icons")
      }
    }
  }

  @Test
  fun withoutFollowingChangesTheBarsKeepTheirFirstLook() {
    ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
      scenario.onActivity { activity ->
        activity.followSystemBars(followChanges = false)
        activity.changeNightMode(night = true)
        assertEquals(true to true, activity.lightIcons())
      }
    }
  }
}
