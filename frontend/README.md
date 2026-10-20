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

## Expenses screen

After signing in, tap **Expenses** on Home. The screen reuses the shared `Screen`,
`ScreenHeader`, `Button`, `TextField`, `ListOption`, `useForm`, and theme tokens.
`SelectField` is a reusable modal selector exported from `src/components`.

The Inventory tab shows the October 2026 sample (Flour and Olive oil, total
146.00), month filtering, and calculated totals. **+ Add expense** opens the
inventory form with item selection, read-only quantity, cost, and purchase date.

The Maintenance tab shows repair descriptions, amounts, and read-only repair
dates across all months. **+ Add maintenance expense** opens a separate form
for equipment, repair date, amount, and description. The equipment list is
provisional pending client confirmation. Saving returns to Maintenance.

The Others tab shows sample Internet bill and Cleaning supplies entries, followed
by an inline category, amount, and date form. Category options are provisional.
**Add** appends an expense and clears the form. New entries use the selected
category as their title. Dates must be valid DD/MM/YYYY calendar dates; amounts
must be positive with no more than two decimal places.

To check the new flows locally, open Home > Expenses > Maintenance, add an entry,
and verify its amount and read-only repair date. Switch to Others and add a
category expense. Try zero/negative amounts and 31/02/2026 to check errors.
Inventory month filtering and totals continue to work independently.

This is a frontend preview: the sample is not connected to inventory, and newly
added entries are held in shared session state and reset on sign-out or app restart.
Backend storage and inventory synchronization remain to be connected when those
APIs are available. No additional dependencies are required.

## Equipment screen

After signing in, open **Home > Equipment**. Enter Name, Company, and Cost,
then tap **Save equipment**. Name and Company are required; Cost must be
positive with at most two decimal places. Saved entries appear below the form,
and the form clears for the next entry.

This screen uses local state: entries reset when leaving the screen or restarting
the app. Backend storage and integration with the maintenance equipment selector
are not yet connected.
