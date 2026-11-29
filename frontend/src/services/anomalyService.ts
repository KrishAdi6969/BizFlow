import { requestJson } from './apiClient';

export type AnomalyType = 'HIGH_QUANTITY' | 'HIGH_SPEND' | 'PRICE_INCREASE' | 'POSSIBLE_DUPLICATE';

export type ReviewOutcome = 'VALID' | 'ERROR';

/** A purchase (stock receipt) that differs significantly from the item's purchasing history. */
export type Anomaly = {
  /** Stock receipt id; used to mark the anomaly as reviewed. */
  transactionId: number;
  itemId: number;
  itemName: string;
  unit: string | null;
  supplier: string | null;
  /** Who recorded the purchase. */
  purchaser: string;
  date: string; // YYYY-MM-DD
  quantity: number;
  unitCost: number;
  /** quantity × unitCost */
  amount: number;
  types: AnomalyType[];
  /** One sentence per entry of `types`, same order. */
  reasons: string[];
};

export type AnomalyReport = { start: string; end: string; anomalies: Anomaly[] };

/** A reviewed anomaly in the audit history: a snapshot of the purchase taken when it was reviewed. */
export type AnomalyReview = {
  id: number;
  transactionId: number;
  itemName: string;
  unit: string | null;
  supplier: string | null;
  purchaser: string;
  purchaseDate: string; // YYYY-MM-DD
  quantity: number;
  unitCost: number;
  amount: number;
  types: AnomalyType[];
  reasons: string[];
  outcome: ReviewOutcome;
  note: string | null;
  reviewedBy: string;
  reviewedAt: string; // ISO instant
};

export const ANOMALY_LABELS: Record<AnomalyType, string> = {
  HIGH_QUANTITY: 'High quantity',
  HIGH_SPEND: 'High spend',
  PRICE_INCREASE: 'Price increase',
  POSSIBLE_DUPLICATE: 'Possible duplicate',
};

const PATH = '/api/v1/analysis/anomalies';
const INVALID = 'Invalid anomaly API response. Please try again.';
const TYPES = Object.keys(ANOMALY_LABELS);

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

function optStr(value: unknown): string | null {
  return value == null ? null : str(value);
}

function types(value: unknown): AnomalyType[] {
  if (!Array.isArray(value) || value.some(t => !TYPES.includes(t as string))) {
    throw new Error(INVALID);
  }
  return value as AnomalyType[];
}

function strings(value: unknown): string[] {
  if (!Array.isArray(value)) {
    throw new Error(INVALID);
  }
  return value.map(str);
}

function anomaly(value: unknown): Anomaly {
  if (!isObject(value)) {
    throw new Error(INVALID);
  }
  return {
    transactionId: num(value.transactionId),
    itemId: num(value.itemId),
    itemName: str(value.itemName),
    unit: optStr(value.unit),
    supplier: optStr(value.supplier),
    purchaser: str(value.purchaser),
    date: str(value.date),
    quantity: num(value.quantity),
    unitCost: num(value.unitCost),
    amount: num(value.amount),
    types: types(value.types),
    reasons: strings(value.reasons),
  };
}

function review(value: unknown): AnomalyReview {
  if (!isObject(value)) {
    throw new Error(INVALID);
  }
  const outcome = str(value.outcome);
  if (outcome !== 'VALID' && outcome !== 'ERROR') {
    throw new Error(INVALID);
  }
  return {
    id: num(value.id),
    transactionId: num(value.transactionId),
    itemName: str(value.itemName),
    unit: optStr(value.unit),
    supplier: optStr(value.supplier),
    purchaser: str(value.purchaser),
    purchaseDate: str(value.purchaseDate),
    quantity: num(value.quantity),
    unitCost: num(value.unitCost),
    amount: num(value.amount),
    types: types(value.types),
    reasons: strings(value.reasons),
    outcome,
    note: optStr(value.note),
    reviewedBy: str(value.reviewedBy),
    reviewedAt: str(value.reviewedAt),
  };
}

export const anomalyService = {
  /** Unreviewed anomalies among purchases dated `start` to `end` (YYYY-MM-DD, inclusive), newest first. */
  async list(start: string, end: string, signal?: AbortSignal): Promise<AnomalyReport> {
    const data = await requestJson(
      `${PATH}?start=${encodeURIComponent(start)}&end=${encodeURIComponent(end)}`,
      { signal },
    );
    if (!isObject(data) || !Array.isArray(data.anomalies)) {
      throw new Error(INVALID);
    }
    return { start: str(data.start), end: str(data.end), anomalies: data.anomalies.map(anomaly) };
  },

  /** Reviewed anomalies (audit history), most recently reviewed first. */
  async reviews(signal?: AbortSignal): Promise<AnomalyReview[]> {
    const data = await requestJson(`${PATH}/reviews`, { signal });
    if (!Array.isArray(data)) {
      throw new Error(INVALID);
    }
    return data.map(review);
  },

  /** Marks the anomaly as reviewed; it then leaves the open list and joins the history. */
  async markReviewed(
    transactionId: number,
    outcome: ReviewOutcome,
    note: string,
  ): Promise<AnomalyReview> {
    return review(
      await requestJson(`${PATH}/${transactionId}/review`, {
        method: 'POST',
        body: JSON.stringify({ outcome, note: note.trim() || null }),
      }),
    );
  },
};
