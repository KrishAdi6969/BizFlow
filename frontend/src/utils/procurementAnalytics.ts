/**
 * Date and display helpers for the Procurement Spending screen.
 * The spending totals themselves are calculated by the backend
 * (`GET /api/v1/analysis/procurement`).
 */

export type DateRange = { start: Date; end: Date };

export type GroupBy = 'day' | 'week' | 'month';

const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

/** Midnight (local time) of the given date. */
export function startOfDay(date: Date): Date {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate());
}

export function addDays(date: Date, days: number): Date {
  const d = startOfDay(date);
  d.setDate(d.getDate() + days);
  return d;
}

/** `YYYY-MM-DD` in local time. */
export function toIsoDate(date: Date): string {
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${date.getFullYear()}-${m}-${d}`;
}

/** Parses a strict `YYYY-MM-DD` string; returns null for malformed or impossible dates. */
export function parseIsoDate(value: string): Date | null {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value.trim());
  if (!match) return null;
  const [y, m, d] = [Number(match[1]), Number(match[2]), Number(match[3])];
  const date = new Date(y, m - 1, d);
  if (date.getFullYear() !== y || date.getMonth() !== m - 1 || date.getDate() !== d) {
    return null;
  }
  return date;
}

/** "Nov 22, 2026" */
export function formatDate(date: Date): string {
  return `${MONTHS[date.getMonth()]} ${date.getDate()}, ${date.getFullYear()}`;
}

/** "Nov 22, 2026" from `YYYY-MM-DD`; falls back to the raw string. */
export function formatIsoDate(value: string): string {
  const date = parseIsoDate(value);
  return date ? formatDate(date) : value;
}

/** Chart axis label for a bucket starting on `periodStart`: "Nov 24" for days / weeks, "Nov 26" for months. */
export function bucketLabel(periodStart: string, groupBy: GroupBy): string {
  const date = parseIsoDate(periodStart);
  if (!date) return periodStart;
  if (groupBy === 'month') return `${MONTHS[date.getMonth()]} ${String(date.getFullYear()).slice(2)}`;
  return `${MONTHS[date.getMonth()]} ${date.getDate()}`;
}

/** "$1,234.56" */
export function formatCurrency(amount: number): string {
  const fixed = Math.abs(amount).toFixed(2);
  const [whole, cents] = fixed.split('.');
  const grouped = whole.replace(/\B(?=(\d{3})+(?!\d))/g, ',');
  return `${amount < 0 ? '-' : ''}$${grouped}.${cents}`;
}

/** "+12.5%", "-3.0%", or "—" when there is nothing to compare against. */
export function formatChange(change: number | null): string {
  if (change === null) return '—';
  const sign = change > 0 ? '+' : '';
  return `${sign}${change.toFixed(1)}%`;
}

/** Must match `MAX_RANGE_DAYS` in the backend's ProcurementAnalysisServiceImpl. */
export const MAX_RANGE_DAYS = 731;

/** Validates user-entered start / end dates. Returns an error message, or null when valid. */
export function validateRange(start: string, end: string, today: Date): string | null {
  const s = parseIsoDate(start);
  const e = parseIsoDate(end);
  if (!s || !e) return 'Enter dates as YYYY-MM-DD.';
  if (s > e) return 'Start date must be on or before the end date.';
  if (e > startOfDay(today)) return 'End date cannot be in the future.';
  const days = Math.round((e.getTime() - s.getTime()) / 86400000) + 1;
  if (days > MAX_RANGE_DAYS) return `Date range cannot be longer than ${MAX_RANGE_DAYS} days.`;
  return null;
}
