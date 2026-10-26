This is a new [**React Native**](https://reactnative.dev) project, bootstrapped using [`@react-native-community/cli`](https://github.com/react-native-community/cli).

# Getting Started

> **Note**: Make sure you have completed the [Set Up Your Environment](https://reactnative.dev/docs/set-up-your-environment) guide before proceeding.

## Step 1: Start Metro

First, you will need to run **Metro**, the JavaScript build tool for React Native.

To start the Metro dev server, run the following command from the root of your React Native project:

```sh
# Using npm
npm start

# OR using Yarn
yarn start
```

## Step 2: Build and run your app

With Metro running, open a new terminal window/pane from the root of your React Native project, and use one of the following commands to build and run your Android or iOS app:

### Android

```sh
# Using npm
npm run android

# OR using Yarn
yarn android
```

### iOS

For iOS, remember to install CocoaPods dependencies (this only needs to be run on first clone or after updating native deps).

The first time you create a new project, run the Ruby bundler to install CocoaPods itself:

```sh
bundle install
```

Then, and every time you update your native dependencies, run:

```sh
bundle exec pod install
```

For more information, please visit [CocoaPods Getting Started guide](https://guides.cocoapods.org/using/getting-started.html).

```sh
# Using npm
npm run ios

# OR using Yarn
yarn ios
```

If everything is set up correctly, you should see your new app running in the Android Emulator, iOS Simulator, or your connected device.

This is one way to run your app — you can also build it directly from Android Studio or Xcode.

## Step 3: Modify your app

Now that you have successfully run the app, let's make changes!

Open `App.tsx` in your text editor of choice and make some changes. When you save, your app will automatically update and reflect these changes — this is powered by [Fast Refresh](https://reactnative.dev/docs/fast-refresh).

When you want to forcefully reload, for example to reset the state of your app, you can perform a full reload:

- **Android**: Press the <kbd>R</kbd> key twice or select **"Reload"** from the **Dev Menu**, accessed via <kbd>Ctrl</kbd> + <kbd>M</kbd> (Windows/Linux) or <kbd>Cmd ⌘</kbd> + <kbd>M</kbd> (macOS).
- **iOS**: Press <kbd>R</kbd> in iOS Simulator.

## Congratulations! :tada:

You've successfully run and modified your React Native App. :partying_face:

### Now what?

- If you want to add this new React Native code to an existing application, check out the [Integration guide](https://reactnative.dev/docs/integration-with-existing-apps).
- If you're curious to learn more about React Native, check out the [docs](https://reactnative.dev/docs/getting-started).

# Troubleshooting

If you're having issues getting the above steps to work, see the [Troubleshooting](https://reactnative.dev/docs/troubleshooting) page.

# Learn More

To learn more about React Native, take a look at the following resources:

- [React Native Website](https://reactnative.dev) - learn more about React Native.
- [Getting Started](https://reactnative.dev/docs/environment-setup) - an **overview** of React Native and how setup your environment.
- [Learn the Basics](https://reactnative.dev/docs/getting-started) - a **guided tour** of the React Native **basics**.
- [Blog](https://reactnative.dev/blog) - read the latest official React Native **Blog** posts.
- [`@facebook/react-native`](https://github.com/facebook/react-native) - the Open Source; GitHub **repository** for React Native.

## Expenses API integration

Inventory and Maintenance now load real business-scoped data using the existing
`authService.authenticatedFetch` (JWT and BUSINESS_ID headers). Configure the
backend host with the existing `BIZ_URL` environment value; the default port is
9090 and Android emulator localhost is mapped to 10.0.2.2 by the auth service.

- Inventory: `GET /api/v1/expenses?category=INVENTORY&month=YYYY-MM`.
- Maintenance: `GET /api/v1/expenses?category=MAINTENANCE` (all repair dates).
- Item dropdown: `GET /api/v1/expenses/options/inventory` (ID, name, quantity).
- Equipment dropdown: `GET /api/v1/expenses/options/equipment` (ID, name).
- Save inventory: `POST /api/v1/expenses/inventory` with inventoryItemId,
  unitCost, and purchaseDate.
- Save maintenance: `POST /api/v1/expenses/maintenance` with equipmentId,
  repairDate, amount, and description.

Forms display DD/MM/YYYY but send ISO YYYY-MM-DD dates. Inventory quantity is
read-only; the backend reads current quantity again and calculates the stored
total. The on-screen calculation is a preview. Successful inventory saves select
the returned purchase month. Both forms return only after the server confirms
saving; the list reloads when it regains focus. Failed saves preserve inputs.
Dropdowns and lists include loading, retry, empty, and error states. List and
dropdown requests are aborted when leaving screens; API requests time out after
15 seconds.

Local verification:

1. Start the backend and database, then sign in with an existing business account.
2. Open Home > Expenses. Compare Inventory's selected month and Maintenance's
   all-date list against the API responses.
3. Add inventory expense: verify the dropdown quantity is read-only, save a
   positive cost and valid purchase date, and confirm the returned total.
4. Add maintenance expense: select equipment, enter date, amount, and description,
   save, and verify the new record and read-only repair date in the list.
5. Leave and reopen Expenses to verify persistence. Test an empty inventory or
   equipment list, network errors and Retry, invalid dates, and zero amounts.

The existing Others API, History, and owner/manager access checks from development
are preserved. Backend tests and files are not modified by this frontend change.

## Equipment API integration

Open Home > Equipment after logging in with a business account. The screen uses
`GET /api/v1/equipment` on entry and after a successful save, and
`POST /api/v1/equipment` with name, company, and cost. Both use the same existing
JWT and BUSINESS_ID authentication helper as expenses.

Name and Company are required and limited to 50 and 255 characters. Cost must
be positive with at most 13 integer digits and two decimal places. Failed saves
preserve entered values and display the server error; successful saves clear the
form and refresh the saved list. Equipment remains in the backend database after
leaving the screen or restarting the app. Empty/loading/error/retry states are
provided, with the same 15-second timeout as expenses.

To verify locally, save equipment, leave and reopen the screen, and confirm it
remains. Then open Expenses > Maintenance > Add maintenance expense and confirm
the equipment appears in the API-loaded dropdown. Test zero costs and overlong
names, then stop the backend to verify errors and Retry.
