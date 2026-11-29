import { useState } from 'react';

/**
 * Hook for managing asynchronous action states (loading spinners and error messages).
 *
 * Intended for use when calling backend API endpoints or async services:
 * - Automatically guards against concurrent double-submissions while already running.
 * - Clears prior errors when a new submission starts.
 * - Extracts human-readable error messages from thrown errors (e.g. `Error('Invalid credentials')`
 *   or API response error objects) and stores them in `error`.
 * - Toggles `submitting` boolean for UI indicators (e.g. `<Button loading={submitting} />`).
 *
 * Example usage:
 * ```tsx
 * const { error, submitting, run } = useSubmit();
 *
 * const handleDelete = () => {
 *   run(async () => {
 *     await auditReportService.remove(reportId);
 *     navigation.goBack();
 *   });
 * };
 *
 * return (
 *   <View>
 *     {error && <Banner message={error} variant="error" />}
 *     <Button title="Delete Report" onPress={handleDelete} loading={submitting} />
 *   </View>
 * );
 * ```
 */
export function useSubmit() {
  const [error, setError] = useState<string>();
  const [submitting, setSubmitting] = useState(false);

  const run = async (action: () => Promise<void>) => {
    if (submitting) {
      return;
    }
    setError(undefined);
    setSubmitting(true);
    try {
      await action();
    } catch (e) {
      setError(
        e instanceof Error ? e.message : 'Something went wrong. Please try again.',
      );
    } finally {
      setSubmitting(false);
    }
  };

  return { error, submitting, run };
}
