# Unity + React Native Integration (Android)

This repository contains a React Native host app with Unity integrated as a native Android module (`unityLibrary`).

## Architecture

Flow:

`React Native (JS)` -> `Native Bridge (Kotlin)` -> `Unity`

`Unity` -> `Native Bridge (Kotlin static callback)` -> `React Native (JS events)`

Key files:

- `android/app/src/main/java/com/rnunitytest/UnityBridgeModule.kt`
- `android/app/src/main/java/com/rnunitytest/UnityBridgePackage.kt`
- `android/app/src/main/java/com/rnunitytest/UnityPlayerViewManager.kt`
- `android/app/src/main/java/com/rnunitytest/UnityPlayerHolder.kt`
- `android/app/src/main/java/com/rnunitytest/MainApplication.kt`
- `android/unityLibrary/src/main/AndroidManifest.xml`
- `App.tsx`

## What is implemented

- Unity library is connected as `:unityLibrary`.
- React Native screen separation:
  - Host screen
  - Avatar screen (Unity control screen)
- RN -> Unity commands:
  - `sendCommand(gameObject, methodName, payload)`
- Unity -> RN events:
  - Unity calls static `UnityBridgeModule.onUnityEvent(eventName, payload)`
  - JS listens to `"UnityEvent"` with `NativeEventEmitter`
- Unity activity launch:
  - `launchUnity()`
- Embedded Unity view (inside RN screen):
  - `UnityPlayerView` native component (Android ViewManager)
  - switchable mode in `App.tsx`: `embedded` or `separate activity`
- Command reliability:
  - RN queues commands until Unity sends `UnityReady`
  - queued commands are flushed after `UnityReady`
- Demo command set:
  - `RotateAvatar`
  - `PlayAnimation`
  - `PlayNextAnimation` (Unity chooses next clip)
  - `TriggerInteraction`

## Run

1. Install dependencies:

```sh
npm install
```

2. Start Metro:

```sh
npm start
```

3. In another terminal, build and run Android:

```sh
npm run android
```

Recommended dev run (uses project SDK `adb`, applies `adb reverse`, runs app):

```sh
npm run android:dev
```

Alternative native build:

```sh
cd android
./gradlew assembleDebug
```

## Daily workflow (Windows)

1. Start emulator (Android Studio Device Manager).
2. Start Metro:

```sh
npm start
```

3. In another terminal, run:

```sh
npm run android:dev
```

If `adb devices` is empty, app cannot connect to Metro and you will see `Unable to load script`.

## After each Unity export

Unity export often overwrites Gradle files and may create nested folders.
To sync only runtime content (`src/main`, `libs`) without breaking host Gradle setup:

```sh
npm run unity:sync -- "E:\path\to\Unity\export"
```

This script:
- accepts both export layouts:
  - `...\export\unityLibrary\...`
  - `...\export\...` (where `src/main` is at root)
- copies `src/main` and `libs` into `android/unityLibrary`
- does not overwrite `android/unityLibrary/build.gradle`

## Unity side contract

The JS demo sends commands to game object `UnityBridgeGateway`.

Expected Unity scripts:

- `AvatarUnity.Runtime.Bridge.UnityBridgeGateway` (main transport bridge)
- `ReactNativeEmitter`
- `UnityEventNames`
- `AnimationEventRelay`
- `AvatarUnity.Runtime.Features.Avatar.AvatarController` (avatar domain logic)

Supported methods called from RN:

- `RotateAvatar(string payload)` payload `{"degrees":45}`
- `PlayAnimation(string payload)` payload `{"clip":"Wave"}`
- `PlayNextAnimation(string payload)` payload `{}` (Unity picks next clip)
- `TriggerInteraction(string payload)` payload `{"id":"demo_button"}` or `"demo_button"`

You can use either:
- explicit methods above, or
- generic `Dispatch(string payload)` with envelope:
  - `{"method":"PlayNextAnimation","payload":"{}"}`

Events emitted Unity -> RN:

- `UnityReady`
- `AvatarRotated`
- `AnimationChanged`
- `AnimationFinished`
- `InteractionTriggered`

### Correct `AnimationFinished` setup (Animation Event)

`AnimationFinished` is now designed to come from Unity Animation Events (real clip end), not from a fake next-frame callback.

1. On `Avatar` object (where `Animator` lives), add component `AnimationEventRelay`.
2. In `AnimationEventRelay`, assign reference to `AvatarController` (preferred) or `UnityBridgeGateway`.
3. Open each clip in Unity Animation window.
4. On the last frame, add Animation Event:
   - Function: `OnAnimationFinishedEvent`
   - String parameter: clip name (for example `Wave`, `Idle`, ...)
5. Keep `AvatarController.useNextFrameAnimationFinishedFallback = false` for production behavior.

If `UnityReady` is never sent, RN keeps commands in queue and executes them only after readiness.

## Lifecycle notes

- Unity is opened as `UnityPlayerActivity`.
- `UnityPlayerActivity` is not a launcher activity in merged manifest.
- Foreground/background is handled by Android activity lifecycle.
- RN screen navigation and Unity activity transitions are isolated.

## Performance notes / trade-offs

- Bridge traffic should be command/event based (small JSON payloads), not per-frame streaming.
- Keep long-running visual logic inside Unity.
- Minimize JS <-> native chattiness (batch state changes when possible).
- Build currently targets `arm64-v8a` and `x86_64` for faster iteration.

## Embedded mode notes

- Embedded mode mounts one `UnityPlayer` inside RN layout (`UnityPlayerHolder` singleton).
- `MainActivity` forwards `onResume/onPause/onWindowFocusChanged` to Unity holder.
- `Separate Activity` mode is kept as fallback for debugging.
- For stable demo, use one mode at a time:
  - `embedded` for in-screen rendering
  - `separate` for classic full-screen Unity activity
