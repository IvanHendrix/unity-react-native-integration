package com.rnunitytest

import android.app.Activity
import android.util.Log
import android.view.ViewGroup
import android.widget.FrameLayout
import com.unity3d.player.UnityPlayer

@Suppress("DEPRECATION")
object UnityPlayerHolder {
  private const val TAG = "UnityPlayerHolder"

  private var unityPlayer: UnityPlayer? = null
  private var attachedContainer: FrameLayout? = null

  @Synchronized
  fun attach(container: FrameLayout, activity: Activity?) {
    if (activity == null) {
      Log.e(TAG, "Cannot attach UnityPlayer: currentActivity is null.")
      return
    }

    val player = unityPlayer ?: createUnityPlayer(activity).also { unityPlayer = it }
    val oldParent = player.parent as? ViewGroup
    Log.i(
      TAG,
      "attach() activity=${activity::class.java.simpleName}, " +
        "sameContainer=${oldParent === container}, hadParent=${oldParent != null}",
    )

    if (oldParent !== container) {
      oldParent?.removeView(player)
      container.removeAllViews()
      container.addView(
        player,
        FrameLayout.LayoutParams(
          FrameLayout.LayoutParams.MATCH_PARENT,
          FrameLayout.LayoutParams.MATCH_PARENT,
        ),
      )
    }

    attachedContainer = container
    resumeAndFocus(player, container, "attach()")
  }

  @Synchronized
  fun detach(container: FrameLayout) {
    val player = unityPlayer ?: return
    val isCurrentContainer = attachedContainer === container
    Log.i(
      TAG,
      "detach() called, sameContainer=${player.parent === container}, isCurrentContainer=$isCurrentContainer",
    )

    if (player.parent === container) {
      container.removeView(player)
    }

    if (!isCurrentContainer) return

    attachedContainer = null
    player.windowFocusChanged(false)
    player.onPause()
    Log.i(TAG, "detach() -> onPause")
  }

  @Synchronized
  fun clearCachedPlayer() {
    val player = unityPlayer ?: return
    Log.i(TAG, "clearCachedPlayer() -> destroy cached UnityPlayer")
    (player.parent as? ViewGroup)?.removeView(player)
    runCatching {
      player.windowFocusChanged(false)
      player.onPause()
      player.onStop()
      player.destroy()
    }.onFailure { error ->
      Log.w(TAG, "clearCachedPlayer() cleanup failed: ${error.message}")
    }
    unityPlayer = null
    attachedContainer = null
  }

  @Synchronized
  fun pauseIfAttached() {
    if (attachedContainer != null) {
      Log.i(TAG, "pauseIfAttached() -> onPause")
      unityPlayer?.onPause()
    }
  }

  @Synchronized
  fun startIfAttached() {
    if (attachedContainer != null) {
      Log.i(TAG, "startIfAttached() -> onStart")
      unityPlayer?.onStart()
    }
  }

  @Synchronized
  fun resumeIfAttached() {
    val container = attachedContainer ?: return
    val player = unityPlayer ?: return
    resumeAndFocus(player, container, "resumeIfAttached()")
  }

  @Synchronized
  fun stopIfAttached() {
    if (attachedContainer != null) {
      Log.i(TAG, "stopIfAttached() -> onStop")
      unityPlayer?.onStop()
    }
  }

  @Synchronized
  fun onWindowFocusChanged(hasFocus: Boolean) {
    if (attachedContainer != null) {
      Log.i(TAG, "onWindowFocusChanged($hasFocus)")
      unityPlayer?.windowFocusChanged(hasFocus)
    }
  }

  private fun createUnityPlayer(activity: Activity): UnityPlayer {
    Log.i(TAG, "Creating UnityPlayer for embedded mode.")
    return UnityPlayer(activity)
  }

  private fun resumeAndFocus(player: UnityPlayer, container: FrameLayout, source: String) {
    player.onStart()
    player.onResume()
    container.post {
      player.requestFocus()
      player.windowFocusChanged(true)
      Log.i(
        TAG,
        "$source -> onStart + onResume + focus true (container=${container.width}x${container.height})",
      )
    }
  }

}
