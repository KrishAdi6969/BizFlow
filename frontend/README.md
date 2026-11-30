# BizFlow Frontend (React Native / TypeScript)

*[← Back to Project Root README](../README.md)*

React Native 0.87 (TypeScript) mobile client for BizFlow, supporting Android phones and responsive tablet split-pane layouts.

## Table of Contents

- [Running the application](#running-the-application)
  - [1. Prerequisites & Installation](#1-prerequisites--installation)
  - [2. Environment Configuration](#2-environment-configuration)
  - [3. Install Dependencies & Start Metro](#3-install-dependencies--start-metro)
  - [4. Build & Run on Android](#4-build--run-on-android)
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
| **Android Studio & SDK** | Android SDK 34+, JDK 17/21 | `brew install --cask android-studio` and configure `ANDROID_HOME` | Install [Android Studio](https://developer.android.com/studio) and set `ANDROID_HOME` | `adb version` |

For full React Native Android environment setup details, see the official [React Native Environment Setup guide](https://reactnative.dev/docs/set-up-your-environment).

### 2. Environment Configuration

Create `frontend/.env` from `frontend/.env.example`:

```bash
cd frontend
cp .env.example .env
```

Configure the variables in `.env`:

```env
BIZ_URL=http://localhost:9090
GOOGLE_WEB_CLIENT_ID=
```

- `BIZ_URL` defaults to port `9090`. Android emulators automatically map `localhost` to `10.0.2.2` inside `authService`.
- Leave `GOOGLE_WEB_CLIENT_ID` empty until a Google OAuth Web client ID is configured; the app then displays `"Google sign-in isn't configured yet."` gracefully. For Android Google Sign-In, also register an Android OAuth client in Google Cloud Console with the app package name and debug/release keystore SHA-1.
- Separate `.env.dev` and `.env.prod` files can be used with `npm run start:dev` and `npm run start:prod`.

### 3. Install Dependencies & Start Metro

From the `frontend/` directory:

```bash
npm install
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

To force a full reload on Android, press `R` twice or open the Dev Menu (`Ctrl + M` on Windows/Linux, `Cmd + M` on macOS) and select **Reload**.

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
- **Save maintenance:** `POST /api/v1/expenses/maintenance` (`equipmentId`, `repairDate`, `amount`, `description`)
- **Edit expense:** `PUT /api/v1/expenses/{id}`

Forms display `DD/MM/YYYY` and submit ISO `YYYY-MM-DD` dates. Inventory quantity is read-only (the backend recalculates and stores the total; the UI shows a preview). Lists and dropdowns include loading, retry, empty, and error states, abort in-flight requests on screen exit, and time out after 15 seconds. Failed saves preserve user inputs.

### Equipment API Integration

Open **Home → Equipment** after logging in. The screen calls `GET /api/v1/equipment` on entry and after each save, and `POST /api/v1/equipment` with `name`, `company`, and `cost` using the same JWT/`BUSINESS_ID` auth helper and 15-second timeout:

- `name` (max 50 chars) and `company` (max 255 chars) are required.
- `cost` must be positive with at most 13 integer digits and 2 decimal places.
- Successful saves clear the form and refresh the list; failed saves preserve entered values and show the server error.
