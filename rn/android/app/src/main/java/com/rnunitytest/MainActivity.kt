package com.rnunitytest

import com.facebook.react.ReactActivity
import com.facebook.react.ReactActivityDelegate
import com.facebook.react.defaults.DefaultNewArchitectureEntryPoint.fabricEnabled
import com.facebook.react.defaults.DefaultReactActivityDelegate

class MainActivity : ReactActivity() {

  /**
   * Returns the name of the main component registered from JavaScript. This is used to schedule
   * rendering of the component.
   */
  override fun getMainComponentName(): String = "RnUnityTest"

  /**
   * Returns the instance of the [ReactActivityDelegate]. We use [DefaultReactActivityDelegate]
   * which allows you to enable New Architecture with a single boolean flags [fabricEnabled]
   */
  override fun createReactActivityDelegate(): ReactActivityDelegate =
      DefaultReactActivityDelegate(this, mainComponentName, fabricEnabled)

  override fun onStart() {
    super.onStart()
    UnityPlayerHolder.startIfAttached()
  }

  override fun onResume() {
    super.onResume()
    UnityPlayerHolder.resumeIfAttached()
  }

  override fun onPause() {
    UnityPlayerHolder.pauseIfAttached()
    super.onPause()
  }

  override fun onStop() {
    UnityPlayerHolder.stopIfAttached()
    super.onStop()
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    UnityPlayerHolder.onWindowFocusChanged(hasFocus)
  }

  override fun onDestroy() {
    UnityPlayerHolder.clearCachedPlayer()
    super.onDestroy()
  }
}
