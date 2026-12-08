import { Platform } from 'react-native';
import {
  GoogleSignin,
  isCancelledResponse,
  isErrorWithCode,
  SignInResponse,
  statusCodes,
} from '@react-native-google-signin/google-signin';
import { GOOGLE_IOS_CLIENT_ID, GOOGLE_WEB_CLIENT_ID } from '@env';

export const GOOGLE_NOT_CONFIGURED_MESSAGE = "Google sign-in isn't configured yet.";
export const GOOGLE_SIGN_IN_FAILED_MESSAGE = 'Google sign-in failed. Please try again.';

/** What the native Google account picker hands back on success. */
export type GoogleCredential = {
  idToken: string;
  email: string;
  fullName: string | null;
};

const webClientId = (GOOGLE_WEB_CLIENT_ID ?? '').trim();
const iosClientId = (GOOGLE_IOS_CLIENT_ID ?? '').trim();

let configured = false;

/**
 * Google client IDs come from .env. The web client ID is always needed; iOS additionally
 * needs its own client ID. The backend's GOOGLE_CLIENT_IDS must contain both, because
 * ID tokens issued on iOS may carry the iOS client ID as their audience.
 */
export function isGoogleSignInConfigured(): boolean {
  return Boolean(webClientId) && (Platform.OS !== 'ios' || Boolean(iosClientId));
}

function configureOnce() {
  if (configured) {
    return;
  }
  GoogleSignin.configure({
    webClientId,
    ...(Platform.OS === 'ios' ? { iosClientId } : {}),
  });
  configured = true;
}

function nativeErrorMessage(error: unknown): string {
  if (isErrorWithCode(error)) {
    switch (error.code) {
      case statusCodes.IN_PROGRESS:
        return 'Google sign-in is already in progress.';
      case statusCodes.PLAY_SERVICES_NOT_AVAILABLE:
        return 'Google Play Services is unavailable or out of date on this device.';
    }
  }
  return GOOGLE_SIGN_IN_FAILED_MESSAGE;
}

function isCancellation(error: unknown): boolean {
  return isErrorWithCode(error) && error.code === statusCodes.SIGN_IN_CANCELLED;
}

/**
 * Opens the native Google account picker and returns the signed-in account's ID token.
 * Resolves to `null` when the user backs out of the picker.
 * Throws an `Error` with a user-facing message for every other failure.
 */
export async function requestGoogleCredential(): Promise<GoogleCredential | null> {
  if (!isGoogleSignInConfigured()) {
    throw new Error(GOOGLE_NOT_CONFIGURED_MESSAGE);
  }

  let response: SignInResponse;
  try {
    configureOnce();
    if (Platform.OS === 'android') {
      await GoogleSignin.hasPlayServices({ showPlayServicesUpdateDialog: true });
    }
    response = await GoogleSignin.signIn();
  } catch (error) {
    if (isCancellation(error)) {
      return null;
    }
    throw new Error(nativeErrorMessage(error));
  }

  if (isCancelledResponse(response)) {
    return null;
  }
  const { idToken, user } = response.data;
  if (!idToken) {
    throw new Error("Google didn't return an ID token. Please try again.");
  }
  return { idToken, email: user.email, fullName: user.name };
}

/**
 * Forgets the Google account on this device so the next sign-in shows the picker again.
 * Best effort: never throws, and does nothing when the Google client IDs are not set.
 */
export async function signOutOfGoogle(): Promise<void> {
  if (!isGoogleSignInConfigured()) {
    return;
  }
  try {
    configureOnce();
    await GoogleSignin.signOut();
  } catch {
    // Local sign-out already completed even if Google sign-out failed.
    return;
  }
}
