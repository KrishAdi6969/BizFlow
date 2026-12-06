export type Json = Record<string, unknown>;

/** Type guard verifying a parsed JSON value is a non-null plain object. */
export function isObject(value: unknown): value is Json {
  return !!value && typeof value === 'object' && !Array.isArray(value);
}

/**
 * Builds runtime JSON field parsers that throw a service-specific error
 * message when backend payloads do not match the expected primitive type.
 */
export function createJsonParsers(invalidMessage: string) {
  /** BigDecimal can arrive as a number or a numeric string; anything else is invalid. */
  function num(value: unknown): number {
    const n = typeof value === 'string' && value.trim() !== '' ? Number(value) : value;
    if (typeof n !== 'number' || !Number.isFinite(n)) {
      throw new Error(invalidMessage);
    }
    return n;
  }

  function optNum(value: unknown): number | null {
    return value == null ? null : num(value);
  }

  function str(value: unknown): string {
    if (typeof value !== 'string') {
      throw new Error(invalidMessage);
    }
    return value;
  }

  return { num, optNum, str };
}
