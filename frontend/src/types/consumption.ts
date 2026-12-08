export type ConsumptionGrouping = 'DAY' | 'WEEK' | 'MONTH';

export type ConsumptionPoint = {
  start: string; // YYYY-MM-DD
  end: string; // YYYY-MM-DD
  quantity: number;
};
