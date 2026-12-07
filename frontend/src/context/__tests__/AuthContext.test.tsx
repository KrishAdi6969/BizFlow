import React from 'react';
import AsyncStorage from '@react-native-async-storage/async-storage';
import ReactTestRenderer from 'react-test-renderer';
import { AuthProvider, type AuthUser, useAuth } from '../AuthContext';
import { authService } from '../../services/auth/authService';
import { isTokenExpired } from '../../utils/jwt';

jest.mock('../../services/auth/authService', () => ({
  authService: { signOutOfGoogle: jest.fn() },
}));
jest.mock('../../utils/jwt', () => ({ isTokenExpired: jest.fn() }));

const user: AuthUser = {
  id: '2', email: 'sam@example.com', fullName: 'Sam', role: 'MANAGER', businessId: '7',
};
let auth: ReturnType<typeof useAuth>;
let renderer: ReactTestRenderer.ReactTestRenderer | undefined;

function Probe() {
  auth = useAuth();
  return null;
}

async function open() {
  await ReactTestRenderer.act(async () => {
    renderer = ReactTestRenderer.create(<AuthProvider><Probe /></AuthProvider>);
  });
}

async function store(token: string, profile: string) {
  await AsyncStorage.setItem('@bizflow_token', token);
  await AsyncStorage.setItem('@bizflow_business_id', '7');
  await AsyncStorage.setItem('@bizflow_user', profile);
}

beforeEach(async () => {
  jest.clearAllMocks();
  jest.mocked(isTokenExpired).mockReturnValue(false);
  await AsyncStorage.clear();
});

afterEach(async () => {
  await ReactTestRenderer.act(async () => renderer?.unmount());
  renderer = undefined;
});

test('restores a valid session and its stored user on startup', async () => {
  await store('valid', JSON.stringify(user));
  await open();
  expect(auth).toMatchObject({ isSignedIn: true, token: 'valid', businessId: '7', user });
});

test('clears expired credentials and opens signed out', async () => {
  await store('expired', JSON.stringify(user));
  jest.mocked(isTokenExpired).mockReturnValue(true);
  await open();
  expect(auth).toMatchObject({ isSignedIn: false, token: null, businessId: null, user: null });
  expect(await AsyncStorage.getAllKeys()).toEqual([]);
});

test('restores the business session even if the saved profile cannot be parsed', async () => {
  await store('valid', '{');
  await open();
  expect(auth).toMatchObject({
    isSignedIn: true, businessId: '7', user: { businessId: '7', companyName: 'Business #7' },
  });
});

test('persists sign-in and profile changes, then clears credentials on sign-out', async () => {
  await open();
  await ReactTestRenderer.act(async () => auth.signIn(user, 'new-token'));
  expect(auth).toMatchObject({
    isSignedIn: true, token: 'new-token', businessId: '7', user: { companyName: 'Business #7' },
  });
  expect(await AsyncStorage.getItem('@bizflow_token')).toBe('new-token');
  await ReactTestRenderer.act(async () => auth.updateUser({ fullName: 'Sam Lee' }));
  expect(auth.user?.fullName).toBe('Sam Lee');
  expect(JSON.parse((await AsyncStorage.getItem('@bizflow_user'))!)).toMatchObject({ fullName: 'Sam Lee' });
  await ReactTestRenderer.act(async () => auth.signOut());
  expect(auth).toMatchObject({ isSignedIn: false, token: null, businessId: null, user: null });
  expect(await AsyncStorage.getAllKeys()).toEqual([]);
  expect(authService.signOutOfGoogle).toHaveBeenCalledTimes(1);
});
