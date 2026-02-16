package com.rnunitytest

import android.util.Log
import android.widget.FrameLayout
import com.facebook.react.bridge.UiThreadUtil
import com.facebook.react.uimanager.SimpleViewManager
import com.facebook.react.uimanager.ThemedReactContext
import com.facebook.react.uimanager.annotations.ReactProp

class UnityPlayerViewManager : SimpleViewManager<FrameLayout>() {
  override fun getName(): String = REACT_CLASS

  override fun createViewInstance(reactContext: ThemedReactContext): FrameLayout {
    val container = FrameLayout(reactContext)
    scheduleAttach(container, reactContext, attempt = 0)
    return container
  }

  @ReactProp(name = "isPaused", defaultBoolean = false)
  fun setIsPaused(view: FrameLayout, isPaused: Boolean) {
    UiThreadUtil.runOnUiThread {
      if (isPaused) {
        UnityPlayerHolder.pauseIfAttached()
      } else {
        UnityPlayerHolder.resumeIfAttached()
      }
    }
  }

  override fun onDropViewInstance(view: FrameLayout) {
    super.onDropViewInstance(view)
    UiThreadUtil.runOnUiThread {
      UnityPlayerHolder.detach(view)
    }
  }

  private fun scheduleAttach(
    container: FrameLayout,
    reactContext: ThemedReactContext,
    attempt: Int,
  ) {
    container.post {
      UiThreadUtil.runOnUiThread {
        val activity = reactContext.currentActivity
        if (activity == null) {
          if (attempt < MAX_ATTACH_RETRIES) {
            Log.w(
              TAG,
              "currentActivity is null (attempt=$attempt). Retrying attach in ${ATTACH_RETRY_DELAY_MS}ms.",
            )
            container.postDelayed(
              { scheduleAttach(container, reactContext, attempt + 1) },
              ATTACH_RETRY_DELAY_MS,
            )
          } else {
            Log.e(TAG, "Failed to attach UnityPlayer: currentActivity is still null after retries.")
          }
          return@runOnUiThread
        }

        UnityPlayerHolder.attach(container, activity)
      }
    }
  }

  companion object {
    private const val TAG = "UnityPlayerViewManager"
    private const val MAX_ATTACH_RETRIES = 40
    private const val ATTACH_RETRY_DELAY_MS = 100L
    const val REACT_CLASS = "UnityPlayerView"
  }
}
