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

export const analysisService = {
  /** Stock consumption (used, wasted and sold) for the signed-in business. */
  async consumption(
    _query: ConsumptionQuery,
    _signal?: AbortSignal,
  ): Promise<ConsumptionReport> {
    throw new Error('Not implemented');
  },
};
