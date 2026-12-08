import { formatAlertTimestamp } from '../alertFormat';

describe('formatAlertTimestamp', () => {
  const now = new Date('2026-11-22T18:00:00Z');

  // Checks that timestamps less than a minute old show "Just now".
  it('returns "Just now" for alerts under a minute old', () => {
    expect(formatAlertTimestamp('2026-11-22T17:59:30Z', now)).toBe('Just now');
  });

  // Checks that timestamps under an hour old show minutes elapsed.
  it('returns relative minutes for alerts under an hour old', () => {
    expect(formatAlertTimestamp('2026-11-22T17:45:00Z', now)).toBe('15m ago');
  });

  // Checks that timestamps under a day old show hours elapsed.
  it('returns relative hours for alerts under 24 hours old', () => {
    expect(formatAlertTimestamp('2026-11-22T15:00:00Z', now)).toBe('3h ago');
  });

  // Checks that older alerts fall back to a readable date instead of huge hour counts.
  it('returns a formatted date for alerts older than 24 hours', () => {
    const formatted = formatAlertTimestamp('2026-11-20T14:30:00Z', now);
    expect(formatted).toMatch(/Nov/);
    expect(formatted).toMatch(/20/);
  });

  // Ensures bad or missing timestamps never crash the alert drawer.
  it('returns an empty string for invalid or blank timestamps', () => {
    expect(formatAlertTimestamp('', now)).toBe('');
    expect(formatAlertTimestamp('not-a-date', now)).toBe('');
  });
});
