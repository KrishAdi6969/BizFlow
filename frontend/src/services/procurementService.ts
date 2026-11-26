import { requestJson } from './apiClient';
import { GroupBy } from '../utils/procurementAnalytics';

export type SpendingBucket = { periodStart: string; total: number };

export type SpendingBreakdown = {
  name: string;
  total: number;
  previousTotal: number;
  /** Fraction of the period total, 0–1. */
  share: number;
  /** Percent change vs. the previous period; null when there was no prior spend. */
  changePercent: number | null;
};

export type ProcurementSpending = {
  start: string;
  end: string;
  previousStart: string;
  previousEnd: string;
  total: number;
  previousTotal: number;
  changePercent: number | null;
  purchaseCount: number;
  series: SpendingBucket[];
  suppliers: SpendingBreakdown[];
  categories: SpendingBreakdown[];
};

const root = '/api/v1/analysis/procurement';

const invalid = () => new Error('Invalid procurement API response. Please try again.');

function record(value: unknown): Record<string, unknown> {
  if (!value || typeof value !== 'object') throw invalid();
  return value as Record<string, unknown>;
}

function num(value: unknown): number {
  const n = Number(value);
  if (value === null || value === '' || !Number.isFinite(n)) throw invalid();
  return n;
}

function nullableNum(value: unknown): number | null {
  return value === null || value === undefined ? null : num(value);
}

function str(value: unknown): string {
  if (typeof value !== 'string') throw invalid();
  return value;
}

function list<T>(value: unknown, map: (v: unknown) => T): T[] {
  if (!Array.isArray(value)) throw invalid();
  return value.map(map);
}

function breakdown(value: unknown): SpendingBreakdown {
  const v = record(value);
  return {
    name: str(v.name),
    total: num(v.total),
    previousTotal: num(v.previousTotal),
    share: num(v.share),
    changePercent: nullableNum(v.changePercent),
  };
}

function spending(value: unknown): ProcurementSpending {
  const v = record(value);
  return {
    start: str(v.start),
    end: str(v.end),
    previousStart: str(v.previousStart),
    previousEnd: str(v.previousEnd),
    total: num(v.total),
    previousTotal: num(v.previousTotal),
    changePercent: nullableNum(v.changePercent),
    purchaseCount: num(v.purchaseCount),
    series: list(v.series, b => {
      const bucket = record(b);
      return { periodStart: str(bucket.periodStart), total: num(bucket.total) };
    }),
    suppliers: list(v.suppliers, breakdown),
    categories: list(v.categories, breakdown),
  };
}

export const procurementService = {
  /** Spending between `start` and `end` (YYYY-MM-DD, inclusive), compared with the previous equal-length period. */
  async spending(
    params: { start: string; end: string; groupBy: GroupBy },
    signal?: AbortSignal,
  ): Promise<ProcurementSpending> {
    const query = `start=${params.start}&end=${params.end}&groupBy=${params.groupBy.toUpperCase()}`;
    return spending(await requestJson(`${root}?${query}`, { signal }));
  },
};
