package com.rnunitytest

import android.util.Log
import android.content.Intent
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReactContextBaseJavaModule
import com.facebook.react.bridge.ReactMethod
import com.facebook.react.bridge.UiThreadUtil
import com.facebook.react.modules.core.DeviceEventManagerModule
import java.lang.ref.WeakReference
import java.lang.reflect.Method
import java.util.ArrayDeque

class UnityBridgeNativeModule(
  private val reactContext: ReactApplicationContext
) : ReactContextBaseJavaModule(reactContext) {

  init {
    reactContextRef = WeakReference(reactContext)
    Log.i(MODULE_NAME, "UnityBridgeNativeModule init: reactContext captured.")
    flushPendingEventsIfPossible()
  }

  override fun getName(): String = MODULE_NAME

  @ReactMethod
  fun sendCommand(gameObject: String, methodName: String, payload: String, promise: Promise) {
    UiThreadUtil.runOnUiThread {
      try {
        if (!canSendCommandsNow()) {
          val pendingCount = enqueuePendingCommand(gameObject, methodName, payload)
          Log.d(
            MODULE_NAME,
            "queue command -> $gameObject.$methodName payload=$payload " +
              "(hostResumed=$isUnityHostResumed, unityReady=$isUnityReady)",
          )
          promise.resolve(createCommandResult(status = "queued", pendingCount = pendingCount))
          return@runOnUiThread
        }

        sendCommandToUnity(gameObject, methodName, payload)
        promise.resolve(createCommandResult(status = "sent", pendingCount = getPendingCommandCount()))
      } catch (e: Exception) {
        promise.reject(ERROR_SEND, e)
      }
    }
  }

  @ReactMethod
  fun getBridgeState(promise: Promise) {
    try {
      promise.resolve(createBridgeState())
    } catch (error: Exception) {
      promise.reject("UNITY_BRIDGE_STATE_ERROR", error)
    }
  }

  @ReactMethod
  fun openUnityActivity(promise: Promise) {
    UiThreadUtil.runOnUiThread {
      try {
        val activity = reactApplicationContext.currentActivity
        if (activity == null) {
          promise.reject("UNITY_ACTIVITY_ERROR", "currentActivity is null")
          return@runOnUiThread
        }

        val intent = Intent(activity, UnityHostActivity::class.java).apply {
          addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        activity.startActivity(intent)
        promise.resolve(null)
      } catch (e: Exception) {
        promise.reject("UNITY_ACTIVITY_ERROR", e)
      }
    }
  }

  // Required by NativeEventEmitter contract.
  @ReactMethod
  fun addListener(eventName: String) {
    if (eventName == EVENT_NAME) {
      hasActiveJsUnityListener = true
      Log.i(MODULE_NAME, "addListener($eventName): listener active.")
      flushPendingEventsIfPossible()
    } else {
      Log.d(MODULE_NAME, "addListener($eventName): ignored.")
    }
  }

  // Required by NativeEventEmitter contract.
  @ReactMethod
  fun removeListeners(count: Double) {
    if (count > 0) {
      hasActiveJsUnityListener = false
      Log.i(MODULE_NAME, "removeListeners($count): listener inactive.")
    }
  }

  companion object {
    private const val MODULE_NAME = "UnityBridge"
    private const val EVENT_NAME = "UnityEvent"
    private const val ERROR_SEND = "UNITY_SEND_ERROR"
    private const val MAX_PENDING_EVENTS = 128
    private const val MAX_PENDING_COMMANDS = 128

    private var reactContextRef: WeakReference<ReactApplicationContext>? = null
    private var unitySendMessageMethod: Method? = null
    private val pendingEvents = ArrayDeque<Pair<String, String>>()
    private val pendingEventsLock = Any()
    private val pendingCommands = ArrayDeque<Triple<String, String, String>>()
    private val pendingCommandsLock = Any()
    @Volatile
    private var hasActiveJsUnityListener = false
    @Volatile
    private var isUnityHostLifecycleKnown = false
    @Volatile
    private var isUnityHostResumed = false
    @Volatile
    private var isUnityReady = false

    private fun resolveUnitySendMessageMethod(): Method {
      unitySendMessageMethod?.let { return it }

      val unityPlayerClass = Class.forName("com.unity3d.player.UnityPlayer")
      val method = unityPlayerClass.getMethod(
        "UnitySendMessage",
        String::class.java,
        String::class.java,
        String::class.java
      )
      unitySendMessageMethod = method
      return method
    }

    private fun sendCommandToUnity(gameObject: String, methodName: String, payload: String) {
      Log.d(MODULE_NAME, "sendCommand -> $gameObject.$methodName payload=$payload")
      resolveUnitySendMessageMethod().invoke(null, gameObject, methodName, payload)
    }

    private fun canSendCommandsNow(): Boolean {
      if (!isUnityReady) return false
      return !isUnityHostLifecycleKnown || isUnityHostResumed
    }

    private fun enqueuePendingCommand(gameObject: String, methodName: String, payload: String): Int {
      synchronized(pendingCommandsLock) {
        if (pendingCommands.size >= MAX_PENDING_COMMANDS) {
          pendingCommands.removeFirst()
        }
        pendingCommands.addLast(Triple(gameObject, methodName, payload))
        return pendingCommands.size
      }
    }

    private fun flushPendingCommandsIfPossible() {
      UiThreadUtil.runOnUiThread {
        if (!canSendCommandsNow()) return@runOnUiThread

        val toFlush = mutableListOf<Triple<String, String, String>>()
        synchronized(pendingCommandsLock) {
          while (pendingCommands.isNotEmpty()) {
            toFlush.add(pendingCommands.removeFirst())
          }
        }

        if (toFlush.isNotEmpty()) {
          Log.i(MODULE_NAME, "Flushing ${toFlush.size} queued Unity commands.")
        }

        toFlush.forEach { (gameObject, methodName, payload) ->
          try {
            sendCommandToUnity(gameObject, methodName, payload)
          } catch (error: Exception) {
            Log.e(
              MODULE_NAME,
              "Failed to flush queued command $gameObject.$methodName: ${error.message}",
            )
          }
        }
      }
    }

    private fun emitToJs(context: ReactApplicationContext, eventName: String, payload: String) {
      val params = Arguments.createMap().apply {
        putString("eventName", eventName)
        putString("payload", payload)
      }
      context
        .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter::class.java)
        .emit(EVENT_NAME, params)
    }

    private fun enqueuePendingEvent(eventName: String, payload: String) {
      synchronized(pendingEventsLock) {
        if (pendingEvents.size >= MAX_PENDING_EVENTS) {
          pendingEvents.removeFirst()
        }
        pendingEvents.addLast(eventName to payload)
      }
    }

    private fun getPendingCommandCount(): Int {
      synchronized(pendingCommandsLock) {
        return pendingCommands.size
      }
    }

    private fun getPendingEventCount(): Int {
      synchronized(pendingEventsLock) {
        return pendingEvents.size
      }
    }

    private fun createCommandResult(status: String, pendingCount: Int) = Arguments.createMap().apply {
      putString("status", status)
      putInt("pendingCount", pendingCount)
    }

    private fun createBridgeState() = Arguments.createMap().apply {
      putBoolean("unityReady", isUnityReady)
      putBoolean("unityHostLifecycleKnown", isUnityHostLifecycleKnown)
      putBoolean("unityHostResumed", isUnityHostResumed)
      putInt("pendingCommandCount", getPendingCommandCount())
      putInt("pendingEventCount", getPendingEventCount())
    }

    private fun flushPendingEventsIfPossible() {
      val context = reactContextRef?.get() ?: return
      if (!hasActiveJsUnityListener) return

      val toFlush = mutableListOf<Pair<String, String>>()
      synchronized(pendingEventsLock) {
        while (pendingEvents.isNotEmpty()) {
          toFlush.add(pendingEvents.removeFirst())
        }
      }

      if (toFlush.isNotEmpty()) {
        Log.i(MODULE_NAME, "Flushing ${toFlush.size} queued Unity events.")
      }

      toFlush.forEach { (eventName, payload) ->
        emitToJs(context, eventName, payload)
      }
    }

    @JvmStatic
    fun onUnityHostResumed() {
      isUnityHostLifecycleKnown = true
      isUnityHostResumed = true
      Log.d(MODULE_NAME, "onUnityHostResumed()")
      flushPendingCommandsIfPossible()
    }

    @JvmStatic
    fun onUnityHostPaused() {
      isUnityHostLifecycleKnown = true
      isUnityHostResumed = false
      Log.d(MODULE_NAME, "onUnityHostPaused()")
    }

    /**
     * Entry point used by Unity-side Android bridge proxy.
     */
    @JvmStatic
    fun onUnityEvent(eventName: String, payload: String?) {
      val safePayload = payload ?: ""
      val context = reactContextRef?.get()

      if (eventName == "UnityReady") {
        isUnityReady = true
        flushPendingCommandsIfPossible()
      }

      if (context == null || !hasActiveJsUnityListener) {
        enqueuePendingEvent(eventName, safePayload)
        Log.d(
          MODULE_NAME,
          "queue Unity event: $eventName (contextReady=${context != null}, listenerReady=$hasActiveJsUnityListener)",
        )
        return
      }

      Log.d(MODULE_NAME, "onUnityEvent: $eventName payload=$safePayload")
      emitToJs(context, eventName, safePayload)
    }
  }
}
