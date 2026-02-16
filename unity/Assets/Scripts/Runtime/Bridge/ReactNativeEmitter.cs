using System;
using UnityEngine;
using UnityEngine.Scripting;

namespace Runtime.Bridge
{
    [Preserve]
    public static class ReactNativeEmitter
    {
        private const string BridgeClassName = "com.rnunitytest.UnityBridgeModule";
        private const string BridgeMethodName = "onUnityEvent";

        public static void Emit(string eventName, string payload)
        {
#if UNITY_ANDROID && !UNITY_EDITOR
    try
    {
        using var log = new AndroidJavaClass("android.util.Log");
        log.CallStatic<int>("i", "RNEmitter", $"try {eventName} payload={payload}");

        using var javaBridge = new AndroidJavaClass(BridgeClassName);
        javaBridge.CallStatic(BridgeMethodName, eventName, payload ?? "");

        log.CallStatic<int>("i", "RNEmitter", $"success {eventName}");
    }
    catch (Exception e)
    {
        using var log = new AndroidJavaClass("android.util.Log");
        log.CallStatic<int>("e", "RNEmitter", $"fail {eventName}: {e}");
    }
#else
            Debug.Log($"[ReactNativeEmitter] {eventName}: {payload}");
#endif
        }


        public static void EmitJson<T>(string eventName, T payload)
        {
            Emit(eventName, JsonUtility.ToJson(payload));
        }
    }
}
