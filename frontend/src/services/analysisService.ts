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
  /** Time-weighted average quantity on hand over the period, in `unit`. */
  averageOnHand: number;
  /**
   * total / averageOnHand: how many times the average stock was used up in the period. Unit-free,
   * so items in kg and L rank together. Null when there was no stock on hand.
   */
  turnover: number | null;
  /** One of the three highest-turnover items. */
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
  /** Highest turnover first, capped (the backend returns at most 50). */
  items: ItemConsumption[];
  /** How many items there were before the cap. */
  itemCount: number;
  /** Only filled when a single item was requested. */
  series: ConsumptionPoint[];
};

/** An inventory item as a picker option. `sku` is the pack size, e.g. "25" for a 25 kg bag. */
export type ItemOption = { itemId: number; name: string; sku: string | null; unit: string };

export type ItemOptionPage = { items: ItemOption[]; hasMore: boolean };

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
    averageOnHand: num(value.averageOnHand),
    turnover: value.turnover == null ? null : num(value.turnover),
    top: value.top === true,
  };
}

function point(value: unknown): ConsumptionPoint {
  if (!isObject(value)) {
    throw new Error(INVALID);
  }
  return { start: str(value.start), end: str(value.end), quantity: num(value.quantity) };
}

function option(value: unknown): ItemOption {
  if (!isObject(value)) {
    throw new Error(INVALID);
  }
  return {
    itemId: num(value.itemId),
    name: str(value.name),
    sku: value.sku == null ? null : str(value.sku),
    unit: str(value.unit),
  };
}

function query(params: Record<string, string | number | undefined>): string {
  return Object.entries(params)
    .filter(([, v]) => v !== undefined && v !== null && v !== '')
    .map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(String(v))}`)
    .join('&');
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
    itemCount: num(value.itemCount),
    series: value.series.map(point),
  };
}

export const analysisService = {
  /** Stock consumption (used, wasted and sold) for the signed-in business. */
  async consumption(
    consumptionQuery: ConsumptionQuery,
    signal?: AbortSignal,
  ): Promise<ConsumptionReport> {
    return report(await requestJson(`/api/v1/analysis/consumption?${query(consumptionQuery)}`, { signal }));
  },

  /** Items whose name contains `q`, alphabetical, one page at a time (server-side, so it scales). */
  async searchItems(
    q: string,
    page: number,
    size = 20,
    signal?: AbortSignal,
  ): Promise<ItemOptionPage> {
    const data = await requestJson(
      `/api/v1/analysis/consumption/items?${query({ q: q.trim(), page, size })}`,
      { signal },
    );
    if (!isObject(data) || !Array.isArray(data.items)) {
      throw new Error(INVALID);
    }
    return { items: data.items.map(option), hasMore: data.hasMore === true };
  },
};
