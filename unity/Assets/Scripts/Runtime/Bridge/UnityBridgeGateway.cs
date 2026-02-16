using System;
using System.Reflection;
using Runtime.Contracts;
using Runtime.Features.Avatar;
using UnityEngine;
using UnityEngine.Scripting;

namespace Runtime.Bridge
{
    [Preserve]
    public class UnityBridgeGateway : MonoBehaviour
    {
        [Preserve]
        [Serializable]
        private class CommandEnvelope
        {
            public string method = "";
            public string payload = "";
        }

        [Header("Command Routing")]
        [SerializeField] private MonoBehaviour commandReceiver;
        [SerializeField] private bool logUnknownCommands = true;

        [Header("Avatar (Optional Feature)")]
        [SerializeField] private AvatarController avatarController;
        [SerializeField] private AvatarController avatarControllerPrefab;
        [SerializeField] private Transform avatarInstanceParent;
        [SerializeField] private bool instantiateAvatarIfMissing;

        private MethodInfo cachedMethod;
        private MonoBehaviour cachedReceiver;
        private string cachedMethodName = "";
        private bool isAvatarEventsBound;
        private AvatarController boundAvatarController;

        private void Awake()
        {
            EnsureAvatarController();
            EnsureCommandReceiver();
        }

        private void OnEnable()
        {
            BindAvatarEvents();
        }

        private void OnDisable()
        {
            UnbindAvatarEvents();
        }

        private void Start()
        {
            Debug.Log("[Gateway] Start called");
            SendEventToReact("UnityReady", "{}");
        }
        
        [Preserve]
        public void Dispatch(string payload)
        {
            var envelope = Parse(payload, new CommandEnvelope());
            ExecuteCommand(envelope.method, envelope.payload);
        }
        
        [Preserve]
        public void RotateAvatar(string payload) => ExecuteCommand(nameof(RotateAvatar), payload);
        [Preserve]
        public void PlayAnimation(string payload) => ExecuteCommand(nameof(PlayAnimation), payload);
        [Preserve]
        public void PlayNextAnimation(string payload) => ExecuteCommand(nameof(PlayNextAnimation), payload);
        [Preserve]
        public void TriggerInteraction(string payload) => ExecuteCommand(nameof(TriggerInteraction), payload);
        
        [Preserve]
        public void OnAnimationFinishedEvent(string clip)
        {
            if (avatarController != null)
            {
                avatarController.OnAnimationFinishedEvent(clip);
                return;
            }

            ReactNativeEmitter.EmitJson(UnityEventNames.AnimationFinished, new AnimationClipPayload { clip = clip ?? "" });
        }
  
        private void SendEventToReact(string eventName, string payload)
        {
#if UNITY_ANDROID && !UNITY_EDITOR
        try
        {
            using var bridge = new AndroidJavaClass("com.rnunitytest.UnityBridgeModule");
            bridge.CallStatic("onUnityEvent", eventName, payload);
        }
        catch (Exception e)
        {
            Debug.LogError("SendEventToReact error: " + e.Message);
        }
#endif
        }

        private void ExecuteCommand(string methodName, string payload)
        {
            if (string.IsNullOrWhiteSpace(methodName))
            {
                return;
            }

            EnsureAvatarController();
            EnsureCommandReceiver();

            if (TryInvoke(commandReceiver, methodName, payload))
            {
                return;
            }

            if (avatarController != null && avatarController != commandReceiver && TryInvoke(avatarController, methodName, payload))
            {
                return;
            }

            if (logUnknownCommands)
            {
                Debug.LogWarning($"[UnityBridgeGateway] Unknown command '{methodName}' for receiver '{commandReceiver?.GetType().Name ?? "null"}'.");
            }
        }

        private bool TryInvoke(MonoBehaviour receiver, string methodName, string payload)
        {
            if (receiver == null)
            {
                return false;
            }

            MethodInfo method = ResolveMethod(receiver, methodName);
            if (method == null)
            {
                return false;
            }

            try
            {
                method.Invoke(receiver, new object[] { payload ?? "" });
            }
            catch (Exception e)
            {
                Debug.LogError($"[UnityBridgeGateway] Command '{methodName}' failed: {e.Message}");
            }

            return true;
        }

        private MethodInfo ResolveMethod(MonoBehaviour receiver, string methodName)
        {
            if (cachedReceiver == receiver && cachedMethodName == methodName)
            {
                return cachedMethod;
            }

            cachedReceiver = receiver;
            cachedMethodName = methodName;
            cachedMethod = receiver.GetType().GetMethod(
                methodName,
                BindingFlags.Instance | BindingFlags.Public | BindingFlags.NonPublic,
                binder: null,
                types: new[] { typeof(string) },
                modifiers: null
            );

            return cachedMethod;
        }

        private void EnsureAvatarController()
        {
            if (avatarController != null)
            {
                return;
            }

            if (!instantiateAvatarIfMissing || avatarControllerPrefab == null)
            {
                return;
            }

            avatarController = avatarInstanceParent != null
                ? Instantiate(avatarControllerPrefab, avatarInstanceParent)
                : Instantiate(avatarControllerPrefab);

            BindAvatarEvents();
        }

        private void EnsureCommandReceiver()
        {
            if (commandReceiver == this)
            {
                commandReceiver = null;
            }

            if (commandReceiver != null)
            {
                return;
            }

            if (avatarController != null)
            {
                commandReceiver = avatarController;
            }
        }

        private void BindAvatarEvents()
        {
            if (avatarController == null)
            {
                return;
            }

            if (isAvatarEventsBound && boundAvatarController == avatarController)
            {
                return;
            }

            UnbindAvatarEvents();

            avatarController.AvatarRotated += OnAvatarRotated;
            avatarController.AnimationChanged += OnAnimationChanged;
            avatarController.AnimationFinished += OnAnimationFinished;
            avatarController.InteractionTriggered += OnInteractionTriggered;
            boundAvatarController = avatarController;
            isAvatarEventsBound = true;
        }

        private void UnbindAvatarEvents()
        {
            if (!isAvatarEventsBound || boundAvatarController == null)
            {
                return;
            }

            boundAvatarController.AvatarRotated -= OnAvatarRotated;
            boundAvatarController.AnimationChanged -= OnAnimationChanged;
            boundAvatarController.AnimationFinished -= OnAnimationFinished;
            boundAvatarController.InteractionTriggered -= OnInteractionTriggered;
            isAvatarEventsBound = false;
            boundAvatarController = null;
        }

        private static void OnAvatarRotated(RotatePayload data)
        {
            ReactNativeEmitter.EmitJson(UnityEventNames.AvatarRotated, data);
        }

        private static void OnAnimationChanged(AnimationClipPayload data)
        {
            ReactNativeEmitter.EmitJson(UnityEventNames.AnimationChanged, data);
        }

        private static void OnAnimationFinished(AnimationClipPayload data)
        {
            ReactNativeEmitter.EmitJson(UnityEventNames.AnimationFinished, data);
        }

        private static void OnInteractionTriggered(InteractionPayload data)
        {
            ReactNativeEmitter.EmitJson(UnityEventNames.InteractionTriggered, data);
        }

        private static T Parse<T>(string json, T fallback)
        {
            if (string.IsNullOrWhiteSpace(json)) return fallback;

            try
            {
                var parsed = JsonUtility.FromJson<T>(json);
                return parsed == null ? fallback : parsed;
            }
            catch
            {
                return fallback;
            }
        }
    }
}
