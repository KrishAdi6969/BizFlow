import { GoogleSignin, statusCodes, type SignInResponse } from '@react-native-google-signin/google-signin';

jest.mock('@react-native-google-signin/google-signin', () => ({
  GoogleSignin: {
    configure: jest.fn(), hasPlayServices: jest.fn(), signIn: jest.fn(), signOut: jest.fn(),
  },
  statusCodes: { IN_PROGRESS: 'busy', PLAY_SERVICES_NOT_AVAILABLE: 'services', SIGN_IN_CANCELLED: 'canceled' },
  isCancelledResponse: (result: SignInResponse) => result.type === 'cancelled',
  isErrorWithCode: (cause: unknown) => cause instanceof Error && 'code' in cause,
}));

const native = jest.mocked(GoogleSignin);
let platform: 'android' | 'ios';
const success: SignInResponse = {
  type: 'success',
  data: {
    idToken: 'google-token', serverAuthCode: null, scopes: [],
    user: { id: '1', name: 'Sam', email: 'sam@example.com', photo: null, givenName: null, familyName: null },
  },
};

function adapter(webClientId: string | undefined = ' web-id ', iosClientId?: string) {
  const sdk = jest.requireMock('@react-native-google-signin/google-signin');
  jest.resetModules();
  jest.doMock('@env', () => ({ GOOGLE_WEB_CLIENT_ID: webClientId, GOOGLE_IOS_CLIENT_ID: iosClientId }), { virtual: true });
  jest.doMock('react-native', () => ({ Platform: { OS: platform } }));
  jest.doMock('@react-native-google-signin/google-signin', () => sdk);
  return require('../auth/googleSignIn') as typeof import('../auth/googleSignIn');
}

beforeEach(() => {
  jest.resetAllMocks();
  platform = 'android';
  native.signIn.mockResolvedValue(success);
});

test('checks Android Play Services and configures the native picker once', async () => {
  const google = adapter();
  await expect(google.requestGoogleCredential()).resolves.toEqual({
    idToken: 'google-token', email: 'sam@example.com', fullName: 'Sam',
  });
  await google.requestGoogleCredential();
  expect(native.configure).toHaveBeenCalledTimes(1);
  expect(native.configure).toHaveBeenCalledWith({ webClientId: 'web-id' });
  expect(native.hasPlayServices).toHaveBeenCalledWith({ showPlayServicesUpdateDialog: true });
});

test('requires an iOS client ID and configures it when provided', async () => {
  platform = 'ios';
  const missing = adapter();
  await expect(missing.requestGoogleCredential()).rejects.toThrow(missing.GOOGLE_NOT_CONFIGURED_MESSAGE);
  await missing.signOutOfGoogle();
  expect(native.signOut).not.toHaveBeenCalled();
  const configured = adapter(' web-id ', ' ios-id ');
  await configured.requestGoogleCredential();
  expect(native.configure).toHaveBeenCalledWith({ webClientId: 'web-id', iosClientId: 'ios-id' });
  expect(native.hasPlayServices).not.toHaveBeenCalled();
});

test('does not open the native picker without a web client ID', async () => {
  const google = adapter('');
  expect(google.isGoogleSignInConfigured()).toBe(false);
  await expect(google.requestGoogleCredential()).rejects.toThrow(google.GOOGLE_NOT_CONFIGURED_MESSAGE);
  expect(native.signIn).not.toHaveBeenCalled();
});

test('returns null for both native cancellation forms', async () => {
  const google = adapter();
  native.signIn.mockResolvedValueOnce({ type: 'cancelled', data: null });
  await expect(google.requestGoogleCredential()).resolves.toBeNull();
  native.signIn.mockRejectedValueOnce(Object.assign(new Error(), { code: statusCodes.SIGN_IN_CANCELLED }));
  await expect(google.requestGoogleCredential()).resolves.toBeNull();
});

test.each([
  [statusCodes.IN_PROGRESS, 'already in progress'],
  [statusCodes.PLAY_SERVICES_NOT_AVAILABLE, 'Play Services is unavailable'],
  ['other', 'Google sign-in failed'],
  [undefined, 'Google sign-in failed'],
])('maps native error %s to a user-facing message', async (code, message) => {
  native.signIn.mockRejectedValueOnce(code === undefined ? new Error('native error') : Object.assign(new Error(), { code }));
  await expect(adapter().requestGoogleCredential()).rejects.toThrow(message);
});

test('rejects a missing ID token and treats native sign-out as best effort', async () => {
  const google = adapter();
  if (success.type !== 'success') throw new Error('Expected a success fixture');
  native.signIn.mockResolvedValueOnce({ ...success, data: { ...success.data, idToken: null } });
  await expect(google.requestGoogleCredential()).rejects.toThrow("didn't return an ID token");
  native.signOut.mockRejectedValueOnce(new Error('native failure'));
  await expect(google.signOutOfGoogle()).resolves.toBeUndefined();
  expect(native.signOut).toHaveBeenCalledTimes(1);
});
