import { requestJson } from './apiClient';

export type ConsumptionGrouping = 'DAY' | 'WEEK' | 'MONTH';

export type ItemConsumption = {
  itemId: number;
  name: string;
  unit: string;
  /** Quantity consumed in the period, in `unit`. */
  total: number;
  /** Average consumed per 7 days over the period. */
  perWeek: number;
  previousTotal: number;
  /** Change vs the previous period of the same length; null when nothing was consumed then. */
  changePercent: number | null;
  /** Total at the latest receipt unit cost; null when the item has no recorded cost. */
  value: number | null;
  /** One of the three highest-consumption items. */
  top: boolean;
};

export type ConsumptionPoint = {
  start: string; // YYYY-MM-DD
  end: string; // YYYY-MM-DD
  quantity: number;
};

export type ConsumptionReport = {
  from: string;
  to: string;
  previousFrom: string;
  previousTo: string;
  groupBy: ConsumptionGrouping;
  /** Highest consumption first. */
  items: ItemConsumption[];
  /** Only filled when a single item was requested. */
  series: ConsumptionPoint[];
};

export type ConsumptionQuery = {
  from: string; // YYYY-MM-DD
  to: string; // YYYY-MM-DD
  itemId?: number;
  groupBy?: ConsumptionGrouping;
};

const INVALID = 'Invalid consumption API response. Please try again.';

type Json = Record<string, unknown>;

function isObject(value: unknown): value is Json {
  return !!value && typeof value === 'object' && !Array.isArray(value);
}

/** BigDecimal can arrive as a number or a string; anything else is a bad response. */
function num(value: unknown): number {
  const n = typeof value === 'string' && value.trim() !== '' ? Number(value) : value;
  if (typeof n !== 'number' || !Number.isFinite(n)) {
    throw new Error(INVALID);
  }
  return n;
}

function str(value: unknown): string {
  if (typeof value !== 'string') {
    throw new Error(INVALID);
  }
  return value;
}

function item(value: unknown): ItemConsumption {
  if (!isObject(value)) {
    throw new Error(INVALID);
  }
  return {
    itemId: num(value.itemId),
    name: str(value.name),
    unit: str(value.unit),
    total: num(value.total),
    perWeek: num(value.perWeek),
    previousTotal: num(value.previousTotal),
    changePercent: value.changePercent == null ? null : num(value.changePercent),
    value: value.value == null ? null : num(value.value),
    top: value.top === true,
  };
}

function point(value: unknown): ConsumptionPoint {
  if (!isObject(value)) {
    throw new Error(INVALID);
  }
  return { start: str(value.start), end: str(value.end), quantity: num(value.quantity) };
}

function report(value: unknown): ConsumptionReport {
  if (!isObject(value) || !Array.isArray(value.items) || !Array.isArray(value.series)) {
    throw new Error(INVALID);
  }
  return {
    from: str(value.from),
    to: str(value.to),
    previousFrom: str(value.previousFrom),
    previousTo: str(value.previousTo),
    groupBy: str(value.groupBy) as ConsumptionGrouping,
    items: value.items.map(item),
    series: value.series.map(point),
  };
}

export const analysisService = {
  /** Stock consumption (used, wasted and sold) for the signed-in business. */
  async consumption(
    query: ConsumptionQuery,
    signal?: AbortSignal,
  ): Promise<ConsumptionReport> {
    const params = Object.entries(query)
      .filter(([, v]) => v !== undefined && v !== null && v !== '')
      .map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(String(v))}`)
      .join('&');
    return report(await requestJson(`/api/v1/analysis/consumption?${params}`, { signal }));
  },
};
