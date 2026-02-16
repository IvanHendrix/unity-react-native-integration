using UnityEngine;
using UnityEngine.Scripting;

namespace Runtime.Features.Avatar
{
    [Preserve]
    public class AvatarTapInteraction : MonoBehaviour
    {
        [SerializeField] private AvatarController avatarController;
        [SerializeField] private string interactionId = "avatar_tap";

        private void Reset()
        {
            if (avatarController == null)
            {
                avatarController = GetComponent<AvatarController>();
                if (avatarController == null)
                {
                    avatarController = GetComponentInParent<AvatarController>();
                }
            }
        }

        [Preserve]
        private void OnMouseDown()
        {
            if (avatarController == null)
            {
                return;
            }

            avatarController.TriggerInteraction(interactionId);
        }
    }
}
