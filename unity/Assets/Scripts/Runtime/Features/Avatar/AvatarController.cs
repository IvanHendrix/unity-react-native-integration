using System;
using Runtime.Contracts;
using UnityEngine;
using UnityEngine.Scripting;

namespace Runtime.Features.Avatar
{
    [Preserve]
    public class AvatarController : MonoBehaviour
    {
        public event Action<RotatePayload> AvatarRotated;
        public event Action<AnimationClipPayload> AnimationChanged;
        public event Action<AnimationClipPayload> AnimationFinished;
        public event Action<InteractionPayload> InteractionTriggered;
        
        [SerializeField] private Transform avatarRoot;
        [SerializeField] private Animator animator;
        [SerializeField] private string[] animationOrder = {};
        [SerializeField] private string defaultInteractionId = "unknown";
        [SerializeField] private bool useNextFrameAnimationFinishedFallback;

        private int currentAnimationIndex = -1;
        private string lastPlayedClip = "";

        private void Start()
        {
            if (animationOrder == null || animationOrder.Length == 0)
            {
                return;
            }

            // If current state name is present in configured order, align index with it.
            if (animator != null)
            {
                AnimatorStateInfo stateInfo = animator.GetCurrentAnimatorStateInfo(0);
                for (int i = 0; i < animationOrder.Length; i++)
                {
                    string clip = animationOrder[i];
                    if (string.IsNullOrWhiteSpace(clip))
                    {
                        continue;
                    }

                    int hash = Animator.StringToHash(clip);
                    if (stateInfo.shortNameHash == hash || stateInfo.IsName(clip))
                    {
                        currentAnimationIndex = i;
                        lastPlayedClip = clip;
                        return;
                    }
                }
            }

            // Fallback assumption: first configured clip is the starting state.
            currentAnimationIndex = 0;
            lastPlayedClip = animationOrder[0] ?? "";
        }

        [Preserve]
        public void RotateAvatar(string payload)
        {
            RotatePayload data = Parse(payload, new RotatePayload());
            Transform target = avatarRoot != null ? avatarRoot : transform;
            target.Rotate(0f, data.degrees, 0f, Space.World);

            AvatarRotated?.Invoke(data);
        }

        [Preserve]
        public void PlayAnimation(string payload)
        {
            AnimPayload data = Parse(payload, new AnimPayload());
            PlayClip(data.clip, emitAnimationChanged: true);
        }

        [Preserve]
        public void PlayNextAnimation(string payload)
        {
            if (animationOrder == null || animationOrder.Length == 0)
            {
                return;
            }

            int safety = animationOrder.Length;
            string clip = "";
            do
            {
                currentAnimationIndex = (currentAnimationIndex + 1) % animationOrder.Length;
                clip = animationOrder[currentAnimationIndex];
                safety--;
            } while (
                safety > 0 &&
                animationOrder.Length > 1 &&
                string.Equals(clip, lastPlayedClip, StringComparison.Ordinal)
            );

            PlayClip(clip, emitAnimationChanged: true);
        }

        [Preserve]
        public void TriggerInteraction(string payload)
        {
            string id = ParseInteractionId(payload);
            InteractionTriggered?.Invoke(new InteractionPayload { id = id });
        }
        
        [Preserve]
        public void OnAnimationFinishedEvent(string clip)
        {
            EmitAnimationFinished(clip);
        }

        public void EmitAnimationFinished(string clip)
        {
            string clipName = string.IsNullOrWhiteSpace(clip) ? lastPlayedClip : clip;
            AnimationFinished?.Invoke(new AnimationClipPayload { clip = clipName });
        }

        private void PlayClip(string clip, bool emitAnimationChanged)
        {
            if (string.IsNullOrWhiteSpace(clip))
            {
                return;
            }

            if (animator != null)
            {
                int stateHash = Animator.StringToHash(clip);
                if (!animator.HasState(0, stateHash))
                {
                    Debug.LogWarning($"[AvatarController] Animator has no state '{clip}'.");
                    return;
                }

                animator.Play(stateHash, 0, 0f);
            }

            lastPlayedClip = clip;

            if (emitAnimationChanged)
            {
                AnimationChanged?.Invoke(new AnimationClipPayload { clip = clip });
            }

            if (useNextFrameAnimationFinishedFallback)
            {
                EmitAnimationFinished(clip);
            }
        }

        private string ParseInteractionId(string payload)
        {
            if (string.IsNullOrWhiteSpace(payload))
            {
                return defaultInteractionId;
            }

            if (payload.TrimStart().StartsWith("{"))
            {
                InteractionPayload data = Parse(payload, new InteractionPayload { id = defaultInteractionId });
                return string.IsNullOrWhiteSpace(data.id) ? defaultInteractionId : data.id;
            }

            return payload;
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
