declare module '@env' {
  export const BIZ_URL: string | undefined;
  /**
   * OAuth client ID of type "Web application" from Google Cloud Console.
   * Passed to Google Sign-In as `webClientId`. Required on both platforms, and must be
   * listed in the backend's GOOGLE_CLIENT_IDS.
   */
  export const GOOGLE_WEB_CLIENT_ID: string | undefined;
  /**
   * OAuth client ID of type "iOS" from Google Cloud Console. Required on iOS only.
   * Must also be listed in the backend's GOOGLE_CLIENT_IDS (iOS ID tokens may carry it
   * as their audience), and its reversed form must replace the placeholder URL scheme
   * in ios/frontend/Info.plist or the app crashes when Google sign-in starts on iOS.
   */
  export const GOOGLE_IOS_CLIENT_ID: string | undefined;
}
