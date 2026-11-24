declare module '@env' {
  export const BIZ_URL: string | undefined;
  /**
   * OAuth client ID of type "Web application" from Google Cloud Console.
   * Passed to Google Sign-In as `webClientId` so the ID token's audience matches
   * one of the backend's GOOGLE_CLIENT_IDS. Required on both platforms.
   */
  export const GOOGLE_WEB_CLIENT_ID: string | undefined;
  /**
   * OAuth client ID of type "iOS" from Google Cloud Console. Required on iOS only;
   * its reversed form must also be registered as a URL scheme in ios/frontend/Info.plist.
   */
  export const GOOGLE_IOS_CLIENT_ID: string | undefined;
}
