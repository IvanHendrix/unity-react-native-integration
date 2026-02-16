package com.rnunitytest

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewGroup
import com.unity3d.player.UnityPlayer

class UnityHostActivity : Activity() {
  private lateinit var unityPlayer: UnityPlayer

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    unityPlayer = sharedUnityPlayer ?: UnityPlayer(this).also { sharedUnityPlayer = it }
    (unityPlayer.parent as? ViewGroup)?.removeView(unityPlayer)
    setContentView(unityPlayer)
    unityPlayer.requestFocus()
  }

  override fun onStart() {
    super.onStart()
    unityPlayer.onStart()
  }

  override fun onResume() {
    super.onResume()
    unityPlayer.onResume()
    UnityBridgeModule.onUnityHostResumed()
  }

  override fun onPause() {
    UnityBridgeModule.onUnityHostPaused()
    super.onPause()
    unityPlayer.onPause()
  }

  override fun onStop() {
    super.onStop()
    unityPlayer.onStop()
  }

  override fun onDestroy() {
    (unityPlayer.parent as? ViewGroup)?.removeView(unityPlayer)
    super.onDestroy()
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    unityPlayer.newIntent(intent)
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    unityPlayer.configurationChanged(newConfig)
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    unityPlayer.windowFocusChanged(hasFocus)
  }

  @Deprecated("Deprecated in Java")
  override fun onBackPressed() {
    navigateToMain()
  }

  override fun dispatchKeyEvent(event: KeyEvent): Boolean {
    if (event.keyCode == KeyEvent.KEYCODE_BACK) {
      if (event.action == KeyEvent.ACTION_UP) {
        navigateToMain()
      }
      return true
    }

    if (event.action == KeyEvent.ACTION_MULTIPLE) {
      return unityPlayer.injectEvent(event)
    }
    return super.dispatchKeyEvent(event)
  }

  override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
    if (keyCode == KeyEvent.KEYCODE_BACK) {
      return true
    }
    return unityPlayer.onKeyDown(keyCode, event)
  }

  override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
    if (keyCode == KeyEvent.KEYCODE_BACK) {
      navigateToMain()
      return true
    }
    return unityPlayer.onKeyUp(keyCode, event)
  }

  override fun onTouchEvent(event: MotionEvent): Boolean {
    return unityPlayer.onTouchEvent(event)
  }

  override fun onGenericMotionEvent(event: MotionEvent): Boolean {
    return unityPlayer.onGenericMotionEvent(event)
  }

  private fun navigateToMain() {
    val intent = Intent(this, MainActivity::class.java).apply {
      addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
    startActivity(intent)
  }

  companion object {
    private var sharedUnityPlayer: UnityPlayer? = null
  }
}
