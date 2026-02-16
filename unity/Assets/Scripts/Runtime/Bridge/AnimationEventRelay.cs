using Runtime.Features.Avatar;
using UnityEngine;
using UnityEngine.Scripting;

namespace Runtime.Bridge
{
    [Preserve]
    public class AnimationEventRelay : MonoBehaviour
    {
        [SerializeField] private AvatarController avatarController;
        [SerializeField] private UnityBridgeGateway bridgeGateway;
        
        [Preserve]
        public void OnAnimationFinishedEvent(string clip)
        {
            if (avatarController != null)
            {
                avatarController.OnAnimationFinishedEvent(clip);
                return;
            }

            if (bridgeGateway != null)
            {
                bridgeGateway.OnAnimationFinishedEvent(clip);
                return;
            }

            Debug.LogWarning("[AnimationEventRelay] Neither avatarController nor bridgeGateway is assigned.");
        }

        private void Reset()
        {
            if (avatarController == null)
            {
                avatarController = GetComponentInParent<AvatarController>();
            }

            if (bridgeGateway == null)
            {
                bridgeGateway = FindAnyObjectByType<UnityBridgeGateway>();
            }
        }

        private void OnValidate()
        {
            if (avatarController == null)
            {
                avatarController = GetComponentInParent<AvatarController>();
            }

            if (bridgeGateway == null)
            {
                bridgeGateway = FindAnyObjectByType<UnityBridgeGateway>();
            }
        }
    }
}
