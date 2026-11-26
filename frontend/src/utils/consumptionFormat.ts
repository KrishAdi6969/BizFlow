import type { ConsumptionGrouping, ConsumptionPoint, ItemConsumption } from '../services/analysisService';
import type { DateRange } from './procurementAnalytics';

export type ConsumptionPeriod = '7d' | '30d' | '3m' | '6m' | '12m' | 'custom';

/** The backend accepts at most this many days. */
export const MAX_RANGE_DAYS = 366;

/** "24 kg/wk" */
export function formatRate(_perWeek: number, _unit: string): string {
  return '';
}

/** "28.5 kg" */
export function formatQuantity(_quantity: number, _unit: string): string {
  return '';
}

/** Short x-axis label for a series bucket: "Nov 3" for days and weeks, "Nov" for months. */
export function bucketLabel(_point: ConsumptionPoint, _groupBy: ConsumptionGrouping): string {
  return '';
}

/** Preset period ending today, or null for "custom". */
export function presetRange(_period: ConsumptionPeriod, _today: Date): DateRange | null {
  return null;
}

/** Sensible default grouping for a range length. */
export function defaultGrouping(_range: DateRange): ConsumptionGrouping {
  return 'DAY';
}

/** Validates typed dates like the Spending screen, plus the backend's maximum range. */
export function validateConsumptionRange(_start: string, _end: string, _today: Date): string | null {
  return null;
}

/** Items with a known consumption value, highest first, for the "All items" chart. */
export function topByValue(_items: ItemConsumption[], _limit = 5): ItemConsumption[] {
  return [];
}
