import { useCallback, useEffect, useRef } from 'react';

const DEFAULT_DELAY_MS = 1500;

/**
 * Hook for executing deferred actions with automatic unmount safety.
 *
 * Commonly used when displaying a success confirmation banner (e.g. "Password updated.",
 * "Stock received successfully.") that the user needs time to read before being redirected
 * to another screen.
 *
 * Prevents memory leaks and React state warnings by clearing pending timers if the user
 * navigates away before the timeout completes.
 *
 * Example usage:
 * ```tsx
 * const delay = useAfterDelay(1500); // 1.5 second delay
 *
 * const handleSuccess = () => {
 *   setShowSuccessBanner(true);
 *   delay(() => {
 *     navigation.navigate('Home');
 *   });
 * };
 * ```
 */
export function useAfterDelay(delayMs = DEFAULT_DELAY_MS) {
  const timer = useRef<ReturnType<typeof setTimeout>>(undefined);

  useEffect(() => () => clearTimeout(timer.current), []);

  return useCallback(
    (action: () => void) => {
      clearTimeout(timer.current);
      timer.current = setTimeout(action, delayMs);
    },
    [delayMs],
  );
}
