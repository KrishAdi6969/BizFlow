import { addDays, Purchase, toIsoDate } from '../../utils/procurementAnalytics';

/**
 * Static placeholder purchase records for the Procurement Spending screen.
 *
 * TODO: replace with a call to the procurement reporting endpoint once the
 * backend exposes it. The screen only depends on the `Purchase[]` shape.
 */

const SUPPLIERS = [
  'FreshFarm Produce',
  'Atlantic Seafood Co.',
  'Maritime Dairy',
  'Harbour Dry Goods',
  'EcoPack Supplies',
];

/** Each supplier mostly sells into one category. */
const SUPPLIER_CATEGORY: Record<string, string> = {
  'FreshFarm Produce': 'Produce',
  'Atlantic Seafood Co.': 'Meat & Seafood',
  'Maritime Dairy': 'Dairy',
  'Harbour Dry Goods': 'Dry Goods',
  'EcoPack Supplies': 'Packaging',
};

/** Small seeded PRNG so the mock data is the same on every render / test run. */
function seeded(seed: number) {
  // Park–Miller linear congruential generator.
  let state = seed % 2147483647;
  return () => {
    state = (state * 16807) % 2147483647;
    return (state - 1) / 2147483646;
  };
}

/** About 14 months of purchases ending on `today`. */
export function buildMockPurchases(today: Date = new Date(), days = 430): Purchase[] {
  const random = seeded(5308);
  const purchases: Purchase[] = [];
  let id = 1;

  for (let offset = days - 1; offset >= 0; offset--) {
    const date = addDays(today, -offset);
    // Spending ramps up gently over time so trends are visible.
    const growth = 1 + (days - offset) / days / 2;
    const count = Math.floor(random() * 3); // 0–2 purchases a day

    for (let i = 0; i < count; i++) {
      const supplier = SUPPLIERS[Math.floor(random() * SUPPLIERS.length)];
      purchases.push({
        id: id++,
        date: toIsoDate(date),
        supplier,
        category: SUPPLIER_CATEGORY[supplier],
        amount: Math.round((40 + random() * 360) * growth * 100) / 100,
      });
    }
  }

  return purchases;
}
