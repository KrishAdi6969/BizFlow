const MINUTE_MS = 60 * 1000;
const HOUR_MS = 60 * MINUTE_MS;
const DAY_MS = 24 * HOUR_MS;

const SHORT_MONTHS = [
  'Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun',
  'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec',
];

/**
 * Formats an ISO-8601 alert timestamp into a compact, human-readable label.
 * Accepts an optional `now` date so callers and unit tests stay deterministic.
 */
export function formatAlertTimestamp(
  isoTimestamp: string,
  now: Date = new Date(),
): string {
  if (!isoTimestamp) {
    return '';
  }

  const parsed = new Date(isoTimestamp);
  if (Number.isNaN(parsed.getTime())) {
    return '';
  }

  const diffMs = now.getTime() - parsed.getTime();
  if (diffMs >= 0 && diffMs < MINUTE_MS) {
    return 'Just now';
  }
  if (diffMs >= MINUTE_MS && diffMs < HOUR_MS) {
    return `${Math.floor(diffMs / MINUTE_MS)}m ago`;
  }
  if (diffMs >= HOUR_MS && diffMs < DAY_MS) {
    return `${Math.floor(diffMs / HOUR_MS)}h ago`;
  }

  // Format older timestamps explicitly instead of relying on Intl locales,
  // which can vary across Hermes/Android builds.
  const month = SHORT_MONTHS[parsed.getMonth()];
  const day = parsed.getDate();
  const hours24 = parsed.getHours();
  const period = hours24 >= 12 ? 'PM' : 'AM';
  const hours12 = hours24 % 12 || 12;
  const minutes = String(parsed.getMinutes()).padStart(2, '0');
  return `${month} ${day}, ${hours12}:${minutes} ${period}`;
}
