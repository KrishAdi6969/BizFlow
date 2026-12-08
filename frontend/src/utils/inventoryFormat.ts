/**
 * The SKU is the pack size in the item's unit (e.g. SKU "1" + unit "kg" = a 1 kg pack),
 * and quantity / min. level count how many of those packs there are.
 */

/** "1 kg", or null when the item has no SKU. */
export function skuLabel(sku: string | null, unit: string): string | null {
  return sku ? `${sku} ${unit}` : null;
}

/** "Carrot - 1 kg", or "Carrot (kg)" without a SKU. */
export function packLabel(name: string, sku: string | null, unit: string): string {
  const pack = skuLabel(sku, unit);
  return pack ? `${name} - ${pack}` : `${name} (${unit})`;
}

/** "1 item", "10 items"; signed changes too, e.g. "-1 item". */
export function itemCount(quantity: number): string {
  return `${quantity} ${Math.abs(Number(quantity)) === 1 ? 'item' : 'items'}`;
}
