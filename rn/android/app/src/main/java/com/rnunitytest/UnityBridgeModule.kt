package com.rnunitytest

object UnityBridgeModule {
  @JvmStatic
  fun onUnityEvent(eventName: String, payload: String?) {
    UnityBridgeNativeModule.onUnityEvent(eventName, payload)
  }

  @JvmStatic
  fun onUnityHostResumed() {
    UnityBridgeNativeModule.onUnityHostResumed()
  }

  @JvmStatic
  fun onUnityHostPaused() {
    UnityBridgeNativeModule.onUnityHostPaused()
  }
}
