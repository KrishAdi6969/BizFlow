import { createContext, ReactNode, useContext, useMemo, useState } from 'react';

type UserRole =
  | 'BUSINESS_MANAGER'
  | 'INVENTORY_MANAGER'
  | 'PLATFORM_ADMIN';

type AuthUser = {
  id: string;
  email: string;
  fullName: string;
  role: UserRole;
};

type AuthContextValue = {
  /** True when a valid user session or token is active. */
  isSignedIn: boolean;
  /** Current authenticated user details, or null if logged out. */
  user: AuthUser | null;
  /** Updates state to authenticated (swaps navigation tree to Home dashboard). */
  signIn: (user?: AuthUser) => void;
  /** Clears session state and returns user to the Login screen. */
  signOut: () => void;
};

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

/**
 * Root Authentication Provider.
 *
 * Manages global authentication status and current user metadata across BizFlow.
 * Drives conditional screen rendering in `RootNavigator`:
 * - Signed out: user can only see Auth stack (Login, SignUp, ForgotPassword, etc.)
 * - Signed in: user is transitioned to the main BizFlow application stack (Home, Inventory, Expenses, etc.)
 *
 * EXTENSION GUIDE:
 * - When Spring Boot token storage is ready, add persistence here (e.g. AsyncStorage or Keychain)
 *   so sessions persist across app restarts.
 * - Teammates implementing role-based access (e.g., Story #30 Restrict Expense Page access)
 *   can inspect `user.role` from `useAuth()`.
 *
 * Example usage:
 * ```tsx
 * const { isSignedIn, user, signOut } = useAuth();
 *
 * if (user?.role !== 'BUSINESS_OWNER') {
 *   return <Text>Access Denied</Text>;
 * }
 * ```
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const [isSignedIn, setIsSignedIn] = useState(false);
  const [user, setUser] = useState<AuthUser | null>(null);

  const value = useMemo(
    () => ({
      isSignedIn,
      user,
      signIn: (authenticatedUser?: AuthUser) => {
        setUser(
          authenticatedUser ?? {
            id: 'mock-user-1',
            email: 'user@example.com',
            fullName: 'Jane Doe',
            role: 'BUSINESS_MANAGER',
          },
        );
        setIsSignedIn(true);
      },
      signOut: () => {
        setUser(null);
        setIsSignedIn(false);
      },
    }),
    [isSignedIn, user],
  );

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
