# BizFlow Frontend (React Native / TypeScript)

*[← Back to Project Root README](../README.md)*

React Native 0.87 (TypeScript) mobile client for BizFlow, supporting Android phones and responsive tablet split-pane layouts.

## Table of Contents

- [Running the application](#running-the-application)
  - [1. Prerequisites & Installation](#1-prerequisites--installation)
  - [2. Environment Configuration](#2-environment-configuration)
  - [3. Install Dependencies & Start Metro](#3-install-dependencies--start-metro)
  - [4. Build & Run on Android](#4-build--run-on-android)
  - [5. Build and install a standalone Android APK](#5-build-and-install-a-standalone-android-apk)
- [Testing, Linting & Type Checking](#testing-linting--type-checking)
- [Module API Integration Notes](#module-api-integration-notes)
  - [Expenses API Integration](#expenses-api-integration)
  - [Equipment API Integration](#equipment-api-integration)

---

## Running the application

### 1. Prerequisites & Installation

| Tool | Required Version | Install Command (macOS) | Install (Windows / Linux) | Verify Command |
| :--- | :--- | :--- | :--- | :--- |
| **Node.js & npm** | **Node `>= 22.13`** *(required by React Native 0.87)* | `brew install node@22` or `nvm install 22` | `nvm install 22` ([nvm-windows](https://github.com/coreybutler/nvm-windows) / [nvm](https://github.com/nvm-sh/nvm)) | `node -v && npm -v` |
| **Watchman** *(macOS)* | Latest | `brew install watchman` | N/A | `watchman -v` |
| **Android Studio & SDK** | Android SDK Platform 37, Build Tools 37.0.0, NDK 27.1.12297006, JDK 21 | `brew install --cask android-studio` and configure `ANDROID_HOME` | Install [Android Studio](https://developer.android.com/studio) and set `ANDROID_HOME` | `adb version` |

In Android Studio, open **Tools → SDK Manager**. Install **Android SDK Command-line Tools (latest)** and **Android SDK Platform-Tools**, then install the platform, build tools and NDK versions from the table. Install **Android Emulator** and a **Google Play** system image if you plan to test Google sign-in on an emulator. [Android SDK Manager](https://developer.android.com/studio/intro/update)

Set `JAVA_HOME` to your JDK 21 installation. Set `ANDROID_HOME` to the SDK location shown in Android Studio. Examples for Linux and Windows PowerShell follow. On macOS, the default SDK path is `$HOME/Library/Android/sdk`.

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --install \
  "platform-tools" "platforms;android-37.0" "build-tools;37.0.0" "ndk;27.1.12297006"
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --licenses
```

```powershell
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:Path = "$env:ANDROID_HOME\platform-tools;$env:ANDROID_HOME\emulator;$env:Path"
& "$env:ANDROID_HOME\cmdline-tools\latest\bin\sdkmanager.bat" --install "platform-tools" "platforms;android-37.0" "build-tools;37.0.0" "ndk;27.1.12297006"
& "$env:ANDROID_HOME\cmdline-tools\latest\bin\sdkmanager.bat" --licenses
```

Run `java -version` and `adb version` to verify the toolchain. Create and boot a virtual device in Android Studio's **Device Manager**, or connect a device with USB debugging enabled and approve the computer when prompted. Run `adb devices` from the terminal and check that the target shows as `device`. [React Native environment setup](https://reactnative.dev/docs/set-up-your-environment)

### 2. Environment Configuration

Create `frontend/.env` from `frontend/.env.example`:

```bash
cd frontend
cp .env.example .env
```

In PowerShell, run `Copy-Item .env.example .env` from `frontend/`.

Configure the variables in `.env`:

```env
BIZ_URL=http://localhost:9090
GOOGLE_WEB_CLIENT_ID=
```

- `BIZ_URL` defaults to port `9090`. Android emulators automatically map `localhost` to `10.0.2.2` inside `authService`.
- On a physical device, use the backend computer's LAN address and port, or the reachable VM API URL. The device must be able to reach that network.
- Leave `GOOGLE_WEB_CLIENT_ID` empty to use email/password sign-in. To enable Google sign-in, enter the Web OAuth client ID, register an Android OAuth client for `ca.dal.bizflow.app`, and use the SHA-1 for the signing certificate of the APK you install. From `frontend/android/`, run `./gradlew signingReport` or `.\gradlew.bat signingReport` in PowerShell. Configure the backend with the accepted token audience IDs. [Backend Google sign-in setup](../backend/README.md#google-sign-in)
- Separate `.env.dev` and `.env.prod` files can be used with `npm run start:dev` and `npm run start:prod`.

### 3. Install Dependencies & Start Metro

From the `frontend/` directory:

```bash
npm ci
```

Start the **Metro** bundler for the desired environment:

```bash
npm start            # Uses .env (local backend)
# npm run start:dev  # Uses .env.dev
# npm run start:prod # Uses .env.prod
```

### 4. Build & Run on Android

With Metro running and an Android emulator booted (or a USB-debugging device connected), open a new terminal in `frontend/` and run:

```bash
npm run android
```

Wait for the sign-in screen. If the app cannot connect, verify the API URL from the emulator or device and restart Metro with `npm start -- --reset-cache` after environment changes. To reload the app, press `R` twice or select **Reload** in the Android Dev Menu.

### 5. Build and install a standalone Android APK

Set `BIZ_URL` in `frontend/.env` to an HTTPS API address the device can reach. Android's release build disables cleartext HTTP. Use the debug run instructions for a local or VM API served over HTTP. The release bundle embeds these values at build time. Run from `frontend/` after `npm ci`.

```bash
cd android
./gradlew :app:assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

```powershell
Set-Location android
.\gradlew.bat :app:assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

On the device, open **BizFlow** and sign in. This APK bundles the JavaScript and runs without Metro. The checked-in Gradle configuration signs the release variant with the project debug signing configuration, which is suitable for course testing. For store distribution, configure a production signing key. [Android app build configuration](android/app/build.gradle)

---

## Testing, Linting & Type Checking

From the `frontend/` directory:

```bash
# ESLint check
npm run lint

# TypeScript strict type check
npx tsc --noEmit

# Run Jest test suites
npm test -- --ci --watchAll=false
```

---

## Module API Integration Notes

### Expenses API Integration

Inventory and Maintenance expenses load business-scoped data via `authService.authenticatedFetch` (JWT and `BUSINESS_ID` headers):

- **Inventory list:** `GET /api/v1/expenses?category=INVENTORY&month=YYYY-MM`
- **Maintenance list:** `GET /api/v1/expenses?category=MAINTENANCE` (all repair dates)
- **Item dropdown:** `GET /api/v1/expenses/options/inventory` (ID, name, quantity)
- **Equipment dropdown:** `GET /api/v1/expenses/options/equipment` (ID, name)
- **Save inventory:** `POST /api/v1/expenses/inventory` (`inventoryItemId`, `unitCost`, `purchaseDate`)
- **Save maintenance:** `POST /api/v1/expenses/maintenance` (`equipmentId`, `amount`, `description`; uses the equipment's latest repair date)
- **Other expenses:** `GET /api/v1/expenses/others` and `POST /api/v1/expenses/others`
- **Edit expense:** `PUT /api/v1/expenses/{category}/{id}`
- **Expense history:** `GET /api/v1/expense/history/category?startDate=YYYY-MM-01`

Forms display `DD/MM/YYYY` and submit ISO `YYYY-MM-DD` dates. Inventory quantity is read-only (the backend recalculates and stores the total; the UI shows a preview). Lists and dropdowns include loading, retry, empty, and error states, abort in-flight requests on screen exit, and time out after 15 seconds. Failed saves preserve user inputs.

### Equipment API Integration

Open **Home → Equipment** after logging in. The screen calls `GET /api/v1/equipment` on entry and after each save, and `POST /api/v1/equipment` with `name`, `company`, and `cost` using the same JWT/`BUSINESS_ID` auth helper and 15-second timeout:

- `name` (max 50 chars) and `company` (max 255 chars) are required.
- `cost` must be positive with at most 13 integer digits and 2 decimal places.
- Successful saves clear the form and refresh the list; failed saves preserve entered values and show the server error.
