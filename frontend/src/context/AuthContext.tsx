import {
  createContext,
  ReactNode,
  useContext,
  useEffect,
  useMemo,
  useState,
} from 'react';
import AsyncStorage from '@react-native-async-storage/async-storage';
import { authService } from '../services/auth/authService';
import { isTokenExpired } from '../utils/jwt';

export type UserRole =
  | 'BUSINESS_OWNER'
  | 'MANAGER'
  | 'INVENTORY_MANAGER'
  | 'EMPLOYEE';

export type AuthUser = {
  id: string;
  email: string;
  fullName: string;
  role: UserRole;
  businessId?: string;
  /** Organizational affiliation. Managed at the business tenant level. */
  companyName?: string;
  avatarUrl?: string;
};

type AuthContextValue = {
  /** True when a valid user session or token is active. */
  isSignedIn: boolean;
  /** Active JWT authentication token, if signed in. */
  token: string | null;
  /** Business identifier associated with the logged-in user. */
  businessId: string | null;
  /** Current authenticated user details, or null if logged out. */
  user: AuthUser | null;
  /** Updates state to authenticated (swaps navigation tree to Home dashboard). */
  signIn: (
    authenticatedUser?: AuthUser,
    token?: string,
    businessId?: string,
  ) => Promise<void> | void;
  /** Clears session state (and any Google sign-in) and returns user to the Login screen. */
  signOut: () => Promise<void> | void;
  /** Updates current user account information. */
  updateUser: (updates: Partial<AuthUser>) => Promise<void> | void;
};

const STORAGE_KEYS = {
  TOKEN: '@bizflow_token',
  BUSINESS_ID: '@bizflow_business_id',
  USER: '@bizflow_user',
};

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

/**
 * Root Authentication Provider.
 *
 * Manages global authentication status and current user metadata across BizFlow.
 * Persists JWT credentials into AsyncStorage so sessions survive app restarts.
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const [token, setToken] = useState<string | null>(null);
  const [businessId, setBusinessId] = useState<string | null>(null);
  const [user, setUser] = useState<AuthUser | null>(null);
  const [initialized, setInitialized] = useState(false);

  // Restore session from AsyncStorage on app launch
  useEffect(() => {
    let isMounted = true;

    async function restoreSession() {
      try {
        const [storedToken, storedBusinessId, storedUserStr] = await Promise.all([
          AsyncStorage.getItem(STORAGE_KEYS.TOKEN),
          AsyncStorage.getItem(STORAGE_KEYS.BUSINESS_ID),
          AsyncStorage.getItem(STORAGE_KEYS.USER),
        ]);

        if (storedToken && !isTokenExpired(storedToken)) {
          if (isMounted) {
            setToken(storedToken);
            setBusinessId(storedBusinessId);
            if (storedUserStr) {
              try {
                setUser(JSON.parse(storedUserStr));
              } catch {
                setUser({
                  id: 'restored-user',
                  email: 'user@example.com',
                  fullName: 'BizFlow User',
                  role: 'BUSINESS_OWNER',
                  companyName: storedBusinessId
                    ? `Business #${storedBusinessId}`
                    : 'Assigned Business',
                  businessId: storedBusinessId ?? undefined,
                });
              }
            }
          }
        } else if (storedToken) {
          // Token expired, clear storage
          await Promise.all([
            AsyncStorage.removeItem(STORAGE_KEYS.TOKEN),
            AsyncStorage.removeItem(STORAGE_KEYS.BUSINESS_ID),
            AsyncStorage.removeItem(STORAGE_KEYS.USER),
          ]);
        }
      } catch (e) {
        console.warn('Failed to restore authentication session:', e);
      } finally {
        if (isMounted) {
          setInitialized(true);
        }
      }
    }

    restoreSession();
    return () => {
      isMounted = false;
    };
  }, []);

  const value = useMemo(
    () => ({
      isSignedIn: Boolean(token),
      token,
      businessId,
      user,
      signIn: async (
        authenticatedUser?: AuthUser,
        sessionToken?: string,
        sessionBusinessId?: string,
      ) => {
        const effectiveBusinessId =
          sessionBusinessId ?? authenticatedUser?.businessId ?? '1';
        const effectiveUser: AuthUser = authenticatedUser
          ? {
              ...authenticatedUser,
              companyName:
                authenticatedUser.companyName ??
                (effectiveBusinessId
                  ? `Business #${effectiveBusinessId}`
                  : 'Assigned Business'),
            }
          : {
              id: 'mock-user-1',
              email: 'user@example.com',
              fullName: 'Jane Doe',
              role: 'BUSINESS_OWNER',
              companyName: `Business #${effectiveBusinessId}`,
            };
        const effectiveToken = sessionToken ?? 'mock-token';

        setUser(effectiveUser);
        setToken(effectiveToken);
        setBusinessId(effectiveBusinessId);

        try {
          await Promise.all([
            AsyncStorage.setItem(STORAGE_KEYS.TOKEN, effectiveToken),
            AsyncStorage.setItem(STORAGE_KEYS.BUSINESS_ID, effectiveBusinessId),
            AsyncStorage.setItem(STORAGE_KEYS.USER, JSON.stringify(effectiveUser)),
          ]);
        } catch (e) {
          console.warn('Failed to save session to storage:', e);
        }
      },
      signOut: async () => {
        setUser(null);
        setToken(null);
        setBusinessId(null);
        // Safety net (signInWithGoogle already signs out after the token exchange).
        // Best effort, never throws: the next Google sign-in shows the account picker.
        authService.signOutOfGoogle();

        try {
          await Promise.all([
            AsyncStorage.removeItem(STORAGE_KEYS.TOKEN),
            AsyncStorage.removeItem(STORAGE_KEYS.BUSINESS_ID),
            AsyncStorage.removeItem(STORAGE_KEYS.USER),
          ]);
        } catch (e) {
          console.warn('Failed to clear session from storage:', e);
        }
      },
      updateUser: async (updates: Partial<AuthUser>) => {
        setUser(current => {
          if (!current) {
            return null;
          }
          const updated = { ...current, ...updates };
          AsyncStorage.setItem(STORAGE_KEYS.USER, JSON.stringify(updated)).catch(
            err => console.warn('Failed to update stored user:', err),
          );
          return updated;
        });
      },
    }),
    [token, businessId, user],
  );

  if (!initialized) {
    return null;
  }

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

/**
 * Hook to access authentication state and actions.
 * Must be called within a child component of `<AuthProvider>`.
 */
export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used inside an AuthProvider');
  }
  return context;
}
