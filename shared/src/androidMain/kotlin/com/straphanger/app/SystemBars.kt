package com.straphanger.app

import android.content.res.Configuration
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge

/**
 * Draws edge to edge with transparent system bars whose icons follow the phone's light or dark
 * setting, as the app theme does: dark icons in light mode, light icons in dark mode.
 *
 * With [followChanges] the bars are set again whenever the configuration changes while the
 * activity is open. That is for an activity that handles uiMode itself (MainActivity lists it in
 * configChanges) and so is not recreated when the setting changes; an activity that is recreated
 * sets them again from onCreate and passes false.
 */
fun ComponentActivity.followSystemBars(followChanges: Boolean = true) {
  showSystemBarsFor(resources.configuration)
  if (!followChanges) return
  addOnConfigurationChangedListener { config ->
    // Posted to the decor view rather than applied in the callback: on an Android 14 emulator the
    // appearance set from inside onConfigurationChanged is overwritten while the window finishes
    // handling the same change, and the old icons stay. Run after that pass, it sticks.
    window.decorView.post { showSystemBarsFor(config) }
  }
}

private fun ComponentActivity.showSystemBarsFor(configuration: Configuration) {
  val night =
    configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
  enableEdgeToEdge(
    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { night },
    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { night },
  )
}
