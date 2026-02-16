# unity-react-native-integration

Monorepo with:
- `rn/` React Native host app with embedded Unity integration.
- `unity/` Unity project (avatar and bridge logic).

## Короткий опис

Це монорепозиторій з інтеграцією Unity у React Native (Android).
Рішення реалізує двосторонній обмін повідомленнями `RN (JS) <-> Native Bridge (Kotlin) <-> Unity (C#)`,
керування аватаром із RN (обертання/анімації), отримання подій із Unity та обробку lifecycle при переходах між екранами.

## Short Description

This is a monorepo for Unity + React Native integration (Android).
It provides bidirectional messaging `RN (JS) <-> Native Bridge (Kotlin) <-> Unity (C#)`,
avatar control from RN (rotation/animations), Unity-to-RN events, and lifecycle handling across screen transitions.

## Встановлення та запуск (Windows, Android)

### 1. Передумови

1. `Git` + `Git LFS` (обов'язково).
2. `Node.js >= 22.11.0` та `npm`.
3. `JDK 17`.
4. `Android Studio` + Android SDK:
   - Android SDK Platform `34+`
   - Android Build-Tools `35`
   - NDK `27.1.12297006`
   - Android Emulator (мінімум 1 AVD)
5. `Unity Hub` + Unity Editor `2022.3.62f2` з Android Build Support (SDK/NDK/OpenJDK).

### 2. Клонування репозиторію

```bash
git clone <REPO_URL>
cd unity-react-native-integration
git lfs install
git lfs pull
```

### 3. Встановлення залежностей RN

```bash
cd rn
npm install
```

### 4. Перший запуск

1. Запустіть Android-емулятор (через Android Studio Device Manager).
2. У першому терміналі:

```bash
cd rn
npm start
```

3. У другому терміналі:

```bash
cd rn
npm run android:dev
```

`android:dev` автоматично:
- перевіряє підключення `adb`,
- робить `adb reverse tcp:8081 tcp:8081`,
- збирає та запускає застосунок.

### 5. Щоденний запуск

Термінал 1:

```bash
cd rn
npm start
```

Термінал 2:

```bash
cd rn
npm run android:dev
```

### 6. Після змін у Unity

1. Відкрийте проєкт з папки `unity/` у Unity `2022.3.62f2`.
2. Експортуйте Android Unity Library у тимчасову папку.
3. Синхронізуйте export з RN:

```bash
cd rn
npm run unity:sync -- "E:\path\to\unity\export"
```

4. Перезапустіть Android-збірку:

```bash
npm run android:dev
```

### 7. Типові проблеми

1. `Unable to load script`:
   - не запущений Metro,
   - не виконано `adb reverse`,
   - пристрій не відображається в `adb devices`.
2. Великі файли не підтягуються:
   - виконайте `git lfs pull`.
3. Помилки SDK/NDK:
   - перевірте версії з розділу "Передумови".

## Setup and Run (Windows, Android)

### 1. Prerequisites

1. `Git` + `Git LFS` (required).
2. `Node.js >= 22.11.0` and `npm`.
3. `JDK 17`.
4. `Android Studio` + Android SDK:
   - Android SDK Platform `34+`
   - Android Build-Tools `35`
   - NDK `27.1.12297006`
   - Android Emulator (at least 1 AVD)
5. `Unity Hub` + Unity Editor `2022.3.62f2` with Android Build Support (SDK/NDK/OpenJDK).

### 2. Clone the repository

```bash
git clone <REPO_URL>
cd unity-react-native-integration
git lfs install
git lfs pull
```

### 3. Install RN dependencies

```bash
cd rn
npm install
```

### 4. First run

1. Start an Android emulator (Android Studio Device Manager).
2. In terminal #1:

```bash
cd rn
npm start
```

3. In terminal #2:

```bash
cd rn
npm run android:dev
```

`android:dev` automatically:
- checks `adb` device connection,
- runs `adb reverse tcp:8081 tcp:8081`,
- builds and starts the app.

### 5. Daily run

Terminal #1:

```bash
cd rn
npm start
```

Terminal #2:

```bash
cd rn
npm run android:dev
```

### 6. After Unity changes

1. Open the project from `unity/` in Unity `2022.3.62f2`.
2. Export Android Unity Library to a temporary folder.
3. Sync export into RN:

```bash
cd rn
npm run unity:sync -- "E:\path\to\unity\export"
```

4. Rebuild and run Android:

```bash
npm run android:dev
```

### 7. Common issues

1. `Unable to load script`:
   - Metro is not running,
   - `adb reverse` is missing,
   - device is not visible in `adb devices`.
2. Large files are missing:
   - run `git lfs pull`.
3. SDK/NDK build errors:
   - verify versions from "Prerequisites".
