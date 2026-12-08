import { useCallback, useReducer } from 'react';

const ISO_DATE_RE = /^\d{4}-\d{2}-\d{2}$/;
const DAY_MS = 24 * 60 * 60 * 1000;

export type DatePreset = 'ALL' | '7D' | '30D' | 'CUSTOM';

type State = {
  /** Which preset chip is highlighted ('CUSTOM' when the user typed a range). */
  preset: DatePreset;
  /** Raw text in the From / To inputs (may be unapplied or invalid). */
  fromInput: string;
  toInput: string;
  /** The validated range actually sent to the backend. */
  appliedFrom?: string;
  appliedTo?: string;
  /** Validation message for the custom range, if any. */
  error: string | null;
};

type Action =
  | { type: 'setFrom'; value: string }
  | { type: 'setTo'; value: string }
  | { type: 'applyRange'; preset: DatePreset; from: string; to: string }
  | { type: 'applyCustom'; from: string; to: string }
  | { type: 'invalid'; error: string };

const initialState: State = {
  preset: 'ALL',
  fromInput: '',
  toInput: '',
  appliedFrom: undefined,
  appliedTo: undefined,
  error: null,
};

function reducer(state: State, action: Action): State {
  switch (action.type) {
    case 'setFrom':
      return { ...state, fromInput: action.value };
    case 'setTo':
      return { ...state, toInput: action.value };
    case 'invalid':
      return { ...state, error: action.error };
    case 'applyRange':
      return {
        preset: action.preset,
        fromInput: action.from,
        toInput: action.to,
        appliedFrom: action.from || undefined,
        appliedTo: action.to || undefined,
        error: null,
      };
    case 'applyCustom':
      // The inputs keep exactly what the user typed; only the applied range is trimmed.
      return {
        ...state,
        preset: action.from || action.to ? 'CUSTOM' : 'ALL',
        appliedFrom: action.from || undefined,
        appliedTo: action.to || undefined,
        error: null,
      };
  }
}

/** Formats a Date as YYYY-MM-DD in UTC for backend LocalDate query params. */
function toIsoDate(date: Date): string {
  return date.toISOString().slice(0, 10);
}

/** Returns a validation message for a custom From / To range, or null when valid. */
function validateRange(from: string, to: string): string | null {
  if (from && !ISO_DATE_RE.test(from)) {
    return 'From date must be YYYY-MM-DD.';
  }
  if (to && !ISO_DATE_RE.test(to)) {
    return 'To date must be YYYY-MM-DD.';
  }
  if (from && to && from > to) {
    return 'From date cannot be after To date.';
  }
  return null;
}

/**
 * Date-range filter state for list screens: quick presets (all / last 7 days /
 * last 30 days) plus a free-text YYYY-MM-DD From / To range that is only applied
 * once it validates. `appliedFrom` / `appliedTo` are the values to query with.
 */
export function useDateRangeFilter() {
  const [state, dispatch] = useReducer(reducer, initialState);

  const setFromInput = useCallback(
    (value: string) => dispatch({ type: 'setFrom', value }),
    [],
  );
  const setToInput = useCallback(
    (value: string) => dispatch({ type: 'setTo', value }),
    [],
  );

  const applyPreset = useCallback((preset: Exclude<DatePreset, 'CUSTOM'>) => {
    if (preset === 'ALL') {
      dispatch({ type: 'applyRange', preset, from: '', to: '' });
      return;
    }
    const today = new Date();
    const days = preset === '7D' ? 7 : 30;
    const start = new Date(today.getTime() - days * DAY_MS);
    dispatch({
      type: 'applyRange',
      preset,
      from: toIsoDate(start),
      to: toIsoDate(today),
    });
  }, []);

  const applyCustomDateRange = useCallback(() => {
    const from = state.fromInput.trim();
    const to = state.toInput.trim();
    const error = validateRange(from, to);
    if (error) {
      dispatch({ type: 'invalid', error });
      return;
    }
    dispatch({ type: 'applyCustom', from, to });
  }, [state.fromInput, state.toInput]);

  return {
    datePreset: state.preset,
    fromInput: state.fromInput,
    toInput: state.toInput,
    appliedFrom: state.appliedFrom,
    appliedTo: state.appliedTo,
    dateError: state.error,
    setFromInput,
    setToInput,
    applyPreset,
    applyCustomDateRange,
  };
}
