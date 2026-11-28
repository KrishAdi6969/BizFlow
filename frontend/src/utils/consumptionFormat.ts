import type { ConsumptionGrouping, ConsumptionPoint } from '../services/analysisService';
import {
  addDays,
  DateRange,
  parseIsoDate,
  startOfDay,
  validateRange,
} from './procurementAnalytics';

const DAY_MS = 24 * 60 * 60 * 1000;

/** Number of calendar days in the range, inclusive of both ends. */
export function rangeLengthInDays(range: DateRange): number {
  return Math.round((startOfDay(range.end).getTime() - startOfDay(range.start).getTime()) / DAY_MS) + 1;
}

export type ConsumptionPeriod = '7d' | '30d' | '3m' | '6m' | '12m' | 'custom';

/** The backend accepts at most this many days. */
export const MAX_RANGE_DAYS = 366;

const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

const PRESET_DAYS: Record<Exclude<ConsumptionPeriod, 'custom'>, number> = {
  '7d': 7,
  '30d': 30,
  '3m': 91,
  '6m': 182,
  '12m': 365,
};

/** Up to two decimals, no trailing zeros, thousands grouped: 1250 → "1,250", 14.25 → "14.25". */
function formatNumber(value: number): string {
  const [whole, decimals] = String(Math.round(value * 100) / 100).split('.');
  const grouped = whole.replace(/\B(?=(\d{3})+(?!\d))/g, ',');
  return decimals ? `${grouped}.${decimals}` : grouped;
}

/** "24 kg/wk" */
export function formatRate(perWeek: number, unit: string): string {
  return `${formatNumber(perWeek)} ${unit}/wk`;
}

/** "28.5 kg" */
export function formatQuantity(quantity: number, unit: string): string {
  return `${formatNumber(quantity)} ${unit}`;
}

/** Short x-axis label for a series bucket: "Nov 3" for days and weeks, "Nov" for months. */
export function bucketLabel(point: ConsumptionPoint, groupBy: ConsumptionGrouping): string {
  const start = parseIsoDate(point.start);
  if (!start) return point.start;
  const month = MONTHS[start.getMonth()];
  return groupBy === 'MONTH' ? month : `${month} ${start.getDate()}`;
}

/** Preset period ending today, or null for "custom". */
export function presetRange(period: ConsumptionPeriod, today: Date): DateRange | null {
  if (period === 'custom') return null;
  const end = startOfDay(today);
  return { start: addDays(end, -(PRESET_DAYS[period] - 1)), end };
}

/** Sensible default grouping for a range length. */
export function defaultGrouping(range: DateRange): ConsumptionGrouping {
  const days = rangeLengthInDays(range);
  if (days <= 31) return 'DAY';
  if (days <= 92) return 'WEEK';
  return 'MONTH';
}

/** Validates typed dates like the Spending screen, plus the backend's maximum range. */
export function validateConsumptionRange(start: string, end: string, today: Date): string | null {
  const error = validateRange(start, end, today);
  if (error) return error;
  const days = rangeLengthInDays({ start: parseIsoDate(start)!, end: parseIsoDate(end)! });
  return days > MAX_RANGE_DAYS ? `Choose a range of ${MAX_RANGE_DAYS} days or less.` : null;
}

/** "2.4×" — how many times the average stock was used up; "—" when there was no stock on hand. */
export function formatTurnover(turnover: number | null): string {
  return turnover === null ? '—' : `${turnover.toFixed(1)}×`;
}
