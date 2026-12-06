import { createJsonParsers, isObject } from '../utils/jsonValidation';
import { requestJson } from './apiClient';

export type ForecastStatus =
  | 'OUT_OF_STOCK'
  | 'RUNS_OUT_SOON'
  | 'OK'
  | 'NOT_USED'
  | 'INSUFFICIENT_DATA';

/** When one item is expected to run out. */
export type ItemForecast = {
  itemId: number;
  name: string;
  sku: string | null;
  unit: string;
  onHand: number;
  minLevel: number;
  /** Average used per day over `historyDays`; null with insufficient data. */
  dailyUsage: number | null;
  /** onHand / dailyUsage; null when it can't be estimated or the item isn't being used. */
  daysLeft: number | null;
  /** Estimated run-out date (YYYY-MM-DD); null when `daysLeft` is null. */
  depletionDate: string | null;
  status: ForecastStatus;
  /** Out of stock, or expected to run out within the warning period. */
  atRisk: boolean;
  /** For items at risk: enough for the warning period plus the minimum level. */
  suggestedReorder: number | null;
  historyDays: number;
  removals: number;
};

export type InventoryForecast = {
  asOf: string; // YYYY-MM-DD
  horizonDays: number;
  lookbackDays: number;
  atRiskCount: number;
  /** Most urgent first. */
  items: ItemForecast[];
};

const INVALID = 'Invalid forecast API response. Please try again.';
const STATUSES: ForecastStatus[] = [
  'OUT_OF_STOCK',
  'RUNS_OUT_SOON',
  'OK',
  'NOT_USED',
  'INSUFFICIENT_DATA',
];

const { num, optNum, str } = createJsonParsers(INVALID);

function item(value: unknown): ItemForecast {
  if (!isObject(value) || !STATUSES.includes(value.status as ForecastStatus)) {
    throw new Error(INVALID);
  }
  return {
    itemId: num(value.itemId),
    name: str(value.name),
    sku: value.sku == null ? null : str(value.sku),
    unit: value.unit == null ? '' : str(value.unit),
    onHand: num(value.onHand),
    minLevel: num(value.minLevel),
    dailyUsage: optNum(value.dailyUsage),
    daysLeft: optNum(value.daysLeft),
    depletionDate: value.depletionDate == null ? null : str(value.depletionDate),
    status: value.status as ForecastStatus,
    atRisk: value.atRisk === true,
    suggestedReorder: optNum(value.suggestedReorder),
    historyDays: num(value.historyDays),
    removals: num(value.removals),
  };
}

export const forecastService = {
  /** Depletion forecast for every item; items running out within `horizonDays` are at risk. */
  async forecast(horizonDays: number, signal?: AbortSignal): Promise<InventoryForecast> {
    const data = await requestJson(
      `/api/v1/analysis/forecast?horizonDays=${encodeURIComponent(String(horizonDays))}`,
      { signal },
    );
    if (!isObject(data) || !Array.isArray(data.items)) {
      throw new Error(INVALID);
    }
    return {
      asOf: str(data.asOf),
      horizonDays: num(data.horizonDays),
      lookbackDays: num(data.lookbackDays),
      atRiskCount: num(data.atRiskCount),
      items: data.items.map(item),
    };
  },
};
