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
  - [Authentication, Profile & Settings](#authentication-profile--settings)
  - [Home Alerts & Notification History](#home-alerts--notification-history)
  - [Inventory & Stock](#inventory--stock)
  - [Equipment & Repair Dates](#equipment--repair-dates)
  - [Expenses & Expense History](#expenses--expense-history)
  - [Audit Reports](#audit-reports)
  - [Analytics & Report Export](#analytics--report-export)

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

These tables list requests the mobile app sends. Paths are relative to `BIZ_URL`. Protected requests use `Authorization: Bearer <accessToken>` and `BUSINESS_ID` from the signed-in session. Dates sent to the API use `YYYY-MM-DD` unless noted. See the [shared HTTP client](src/services/apiClient.ts) and [backend setup](../backend/README.md).

### Authentication, Profile & Settings

| Screen or workflow | API request | Inputs and result |
| --- | --- | --- |
| Sign Up | `POST /api/v1/auth/signup` | First name, last name, email, password, and confirmation create an account. |
| Login | `POST /api/v1/auth/login` | Email and password exchange for a BizFlow session. |
| Login with Google | `POST /api/v1/auth/google` | Exchanges the Google `idToken` for a BizFlow session. |
| Reset Password | `POST /api/v1/auth/password/forgot` | Submits the email for a reset code. |
| New Password | `POST /api/v1/auth/password/reset` | Submits the email, six-digit `otp`, new `password`, and `confirmPassword`. |

Profile edits are stored locally in the auth context and AsyncStorage. Settings signs out by clearing the local session. [Authentication service](src/services/auth/authService.ts) and [auth context](src/context/AuthContext.tsx).

### Home Alerts & Notification History

| Screen or workflow | API request | Inputs and result |
| --- | --- | --- |
| Home notification badge | `GET /api/v1/alerts/unread-count` | Loads the signed-in user's unread count. |
| Home alerts and Notification History | `GET /api/v1/alerts` | Supports `page`, `size`, `since` (ISO timestamp), `from`, `to`, `category`, and `inventoryCategoryId`. |
| Mark one alert as read | `PATCH /api/v1/alerts/{alertId}/read` | Records read status for the current user. |
| Mark all alerts as read | `PATCH /api/v1/alerts/read-all` | Marks the current user's alerts as read. |

Notification History uses the inventory categories endpoint for its product-category filter. [Alert service](src/services/alertService.ts) and [notification history hook](src/hooks/useNotificationHistory.ts).

### Inventory & Stock

| Screen or workflow | API request | Inputs and result |
| --- | --- | --- |
| Inventory List | `GET /api/inventory/items` | Filters by `q`, `lowOnly`, and `categoryId`. |
| Categories and item forms | `GET /api/inventory/categories` | Loads the available category IDs and names. |
| Create a category | `POST /api/inventory/categories` | Sends `name` and returns the new option. |
| Item Detail and Edit Item | `GET /api/inventory/items/{id}` | Loads the item and current stock. |
| Add Item | `POST /api/inventory/items` | Sends name, numeric pack size (`sku`), category, unit, opening quantity, minimum level, and optional description. |
| Edit Item | `PUT /api/inventory/items/{id}` | Updates item details. Stock quantity is managed through stock movements. |
| Receive Stock | `POST /api/inventory/items/{itemId}/receive` | Sends `quantity`, `unitCost`, `transactionDate`, and optional `supplier`. |
| Remove Stock | `POST /api/inventory/items/{itemId}/remove` | Sends `quantity`, `reason` (`USED`, `WASTED`, or `SOLD`), and optional `note`. |
| Adjust Stock | `POST /api/inventory/items/{itemId}/adjust` | Sends the new `countedQuantity`, an adjustment `reason`, and optional `note`. |
| Inventory History | `GET /api/inventory/transactions` | Supports `itemId`, `type`, `page`, and `size`. Returns movements with their before and after quantities. |

The stock forms use item details to show current quantities. The receive, remove, and adjust endpoints return the recorded movement. [Inventory service](src/services/inventoryService.ts).

### Equipment & Repair Dates

| Screen or workflow | API request | Inputs and result |
| --- | --- | --- |
| Equipment and Analysis Equipment Reference | `GET /api/v1/equipment` | Lists equipment for the signed-in business, including the latest repair date when recorded. |
| Add Equipment | `POST /api/v1/equipment` | Sends `name` (up to 50 characters), `company` (up to 255), and positive `cost` (up to 13 integer digits and two decimal places). |
| Record Repair Date | `PUT /api/v1/equipment/{id}/repair-date` | Sends `repairDate` and returns the updated equipment. |

Successful creation clears the form and refreshes the list. Failed saves preserve entered values. [Equipment service](src/services/equipmentService.ts).

### Expenses & Expense History

| Screen or workflow | API request | Inputs and result |
| --- | --- | --- |
| Inventory and Maintenance tabs | `GET /api/v1/expenses` | Uses `category=INVENTORY` or `category=MAINTENANCE`, with optional `month=YYYY-MM`. |
| Expense month picker | `GET /api/v1/expenses/months` | Lists months with expenses, newest first. |
| Inventory dropdown | `GET /api/v1/expenses/options/inventory` | Loads the item ID, name, and quantity. |
| Equipment dropdown | `GET /api/v1/expenses/options/equipment` | Loads equipment and its latest repair date if available. |
| Add Inventory Expense | `POST /api/v1/expenses/inventory` | Sends `inventoryItemId`, `unitCost`, and `purchaseDate`. The backend uses the stored quantity to calculate the total. |
| Add Maintenance Expense | `POST /api/v1/expenses/maintenance` | Sends `equipmentId`, `amount`, and `description`. The backend uses the equipment's latest repair date. |
| Other Expenses tab | `GET /api/v1/expenses/others` | Loads other expenses with optional `month=YYYY-MM`. |
| Add Other Expense | `POST /api/v1/expenses/others` | Sends `name`, `description`, `amount`, and `expenseDate`. |
| Edit Expense | `PUT /api/v1/expenses/{category}/{id}` | Sends `expenseDate` and category-specific fields. Inventory sends `unitCost`, maintenance sends `amount` and `description`, and other expenses send `amount`. |
| Expense History | `GET /api/v1/expense/history/category` | Uses `startDate=YYYY-MM-01` to load category totals for the month. |

Expense forms display dates as `DD/MM/YYYY` and convert them to ISO dates for submission. [Expense service](src/services/expenseService.ts).

### Audit Reports

| Screen or workflow | API request | Inputs and result |
| --- | --- | --- |
| Saved Audit Reports | `GET /api/v1/audit/reports` | Loads report summaries for the signed-in business. |
| Upload PDF | `POST /api/v1/audit/reports/pdf` | Uploads the selected PDF as the multipart `file` field and returns a saved report summary with extracted fields when available. |
| Manual Entry | `POST /api/v1/audit/reports/manual` | Sends `title`, `auditDate`, `auditor`, and optional `findings` and `amount`. |
| Delete from Report Details | `DELETE /api/v1/audit/reports/{id}` | Removes the saved report. The details screen reads the selected summary from the reports context. |

The PDF upload uses a two-minute timeout. [Audit report service](src/services/auditReportService.ts).

### Analytics & Report Export

| Screen or workflow | API request | Inputs and result |
| --- | --- | --- |
| Procurement Spending | `GET /api/v1/analysis/procurement` | Sends `start`, `end`, and `groupBy`. Returns spending totals, comparison periods, and supplier and category breakdowns. |
| Stock Consumption | `GET /api/v1/analysis/consumption` | Sends `from` and `to`, plus optional `itemId` and `groupBy`. Returns usage statistics and a time series when an item is selected. |
| Consumption and Supplier item pickers | `GET /api/v1/analysis/consumption/items` | Uses `q`, `page`, and `size` to search and paginate item options. |
| Supplier Comparison | `GET /api/v1/analysis/suppliers` | Sends `itemId`, `start`, and `end`. Returns supplier receipts and daily and monthly price trends. |
| Inventory Forecast | `GET /api/v1/analysis/forecast` | Sends `horizonDays` to retrieve stock depletion and reorder estimates. |
| Procurement Anomalies | `GET /api/v1/analysis/anomalies` | Uses `start` and `end` to list unreviewed anomalies. |
| Review History | `GET /api/v1/analysis/anomalies/reviews` | Loads reviewed anomalies. |
| Review Anomaly | `POST /api/v1/analysis/anomalies/{transactionId}/review` | Sends `outcome` (`VALID` or `ERROR`) and optional `note`. |
| Export Report | `GET /api/v1/analysis/export` | Sends `report`, `period=YYYY-MM`, and `format=PDF` or `CSV`. The app downloads the response and opens the native Save As picker. |

The Analysis landing screen routes to individual tools. Equipment Reference uses the equipment endpoints above. Export supports the combined report or individual spending, consumption, supplier, forecast, and anomaly reports. [Analysis service](src/services/analysisService.ts), [procurement service](src/services/procurementService.ts), [forecast service](src/services/forecastService.ts), [anomaly service](src/services/anomalyService.ts), and [export service](src/services/analysisExportService.ts).
