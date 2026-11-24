/**
 * Procurement spending analytics helpers.
 *
 * Pure functions that turn a flat list of purchase records into the totals,
 * time buckets, and supplier / category breakdowns shown on the
 * Procurement Spending screen. Kept free of React so they can be unit tested
 * and reused once the backend reporting endpoint is wired.
 */

export type Purchase = {
  id: number;
  /** Local calendar date, `YYYY-MM-DD`. */
  date: string;
  supplier: string;
  category: string;
  amount: number;
};

export type DateRange = { start: Date; end: Date };

export type GroupBy = 'day' | 'week' | 'month';

export type Bucket = { key: string; label: string; total: number };

export type Breakdown = {
  name: string;
  total: number;
  /** Share of the current period total, 0–1. */
  share: number;
  /** Percent change vs. the previous period, or null when there was no prior spend. */
  change: number | null;
};

const DAY_MS = 24 * 60 * 60 * 1000;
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

/** Number of calendar days in the range, inclusive of both ends. */
export function rangeLengthInDays(range: DateRange): number {
  return Math.round((startOfDay(range.end).getTime() - startOfDay(range.start).getTime()) / DAY_MS) + 1;
}

/**
 * The equivalent period immediately before `range`, with the same number of days.
 * e.g. Nov 1–30 → Oct 2–31.
 */
export function previousPeriod(range: DateRange): DateRange {
  const length = rangeLengthInDays(range);
  const end = addDays(range.start, -1);
  return { start: addDays(end, -(length - 1)), end };
}

/** Validates user-entered start / end dates. Returns an error message, or null when valid. */
export function validateRange(start: string, end: string, today: Date): string | null {
  const s = parseIsoDate(start);
  const e = parseIsoDate(end);
  if (!s || !e) return 'Enter dates as YYYY-MM-DD.';
  if (s > e) return 'Start date must be on or before the end date.';
  if (e > startOfDay(today)) return 'End date cannot be in the future.';
  return null;
}

export function inRange(purchases: Purchase[], range: DateRange): Purchase[] {
  const start = toIsoDate(range.start);
  const end = toIsoDate(range.end);
  return purchases.filter(p => p.date >= start && p.date <= end);
}

export function sumAmounts(purchases: Purchase[]): number {
  return round2(purchases.reduce((sum, p) => sum + p.amount, 0));
}

/** Percent change from `previous` to `current`; null when `previous` is 0. */
export function percentChange(current: number, previous: number): number | null {
  if (previous === 0) return null;
  return ((current - previous) / previous) * 100;
}

/** Monday of the week containing `date`. */
function startOfWeek(date: Date): Date {
  const d = startOfDay(date);
  const offset = (d.getDay() + 6) % 7; // Mon = 0 … Sun = 6
  return addDays(d, -offset);
}

function bucketStart(date: Date, groupBy: GroupBy): Date {
  if (groupBy === 'week') return startOfWeek(date);
  if (groupBy === 'month') return new Date(date.getFullYear(), date.getMonth(), 1);
  return startOfDay(date);
}

function nextBucket(date: Date, groupBy: GroupBy): Date {
  if (groupBy === 'week') return addDays(date, 7);
  if (groupBy === 'month') return new Date(date.getFullYear(), date.getMonth() + 1, 1);
  return addDays(date, 1);
}

function bucketLabel(date: Date, groupBy: GroupBy): string {
  if (groupBy === 'month') return `${MONTHS[date.getMonth()]} ${String(date.getFullYear()).slice(2)}`;
  return `${MONTHS[date.getMonth()]} ${date.getDate()}`;
}

/**
 * Totals per day / week / month across the whole range. Every bucket in the
 * range is returned (zero-filled) so the chart has no gaps.
 */
export function groupSpending(purchases: Purchase[], range: DateRange, groupBy: GroupBy): Bucket[] {
  const buckets: Bucket[] = [];
  const index = new Map<string, Bucket>();

  for (
    let cursor = bucketStart(range.start, groupBy);
    cursor <= range.end;
    cursor = nextBucket(cursor, groupBy)
  ) {
    const bucket = { key: toIsoDate(cursor), label: bucketLabel(cursor, groupBy), total: 0 };
    buckets.push(bucket);
    index.set(bucket.key, bucket);
  }

  for (const p of inRange(purchases, range)) {
    const date = parseIsoDate(p.date);
    if (!date) continue;
    const bucket = index.get(toIsoDate(bucketStart(date, groupBy)));
    if (bucket) bucket.total += p.amount;
  }

  buckets.forEach(b => (b.total = round2(b.total)));
  return buckets;
}

/**
 * Spend per supplier or category in the current period, sorted highest first,
 * with each entry's share and change vs. the previous period.
 */
export function breakdownBy(
  field: 'supplier' | 'category',
  current: Purchase[],
  previous: Purchase[],
): Breakdown[] {
  const totals = totalsBy(field, current);
  const prior = totalsBy(field, previous);
  const grand = sumAmounts(current);

  return [...totals.entries()]
    .map(([name, total]) => ({
      name,
      total: round2(total),
      share: grand === 0 ? 0 : total / grand,
      change: percentChange(total, prior.get(name) ?? 0),
    }))
    .sort((a, b) => b.total - a.total);
}

function totalsBy(field: 'supplier' | 'category', purchases: Purchase[]): Map<string, number> {
  const map = new Map<string, number>();
  for (const p of purchases) map.set(p[field], (map.get(p[field]) ?? 0) + p.amount);
  return map;
}

function round2(value: number): number {
  return Math.round(value * 100) / 100;
}
