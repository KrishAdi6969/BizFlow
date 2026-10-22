/**
 * BizFlow Design Tokens
 *
 * Central source of truth for UI styling derived from Figma specifications.
 * All modules (Auth, Inventory, Expenses, Audit, Analytics) should import from
 * here rather than hardcoding hex codes, margin/padding values, or font sizes.
 *
 * Example usage:
 * ```tsx
 * import { colors, spacing, radius, fontSize } from '../theme';
 *
 * const styles = StyleSheet.create({
 *   card: {
 *     backgroundColor: colors.white,
 *     borderColor: colors.border,
 *     padding: spacing.md,
 *     borderRadius: radius,
 *   },
 * });
 * ```
 */

export const colors = {
  /** Teal brand primary (#0f766e) - used for buttons, active accents, headers */
  primary: '#0f766e',
  /** Teal tint (#ccfbf1) - used for logo backgrounds, success alerts, subtle badges */
  primaryLight: '#ccfbf1',
  /** Main dark text (#1f2937) - used for headings, primary content, values */
  text: '#1f2937',
  /** Slate secondary (#64748b) - used for labels, placeholders, chevrons, subtitles */
  muted: '#64748b',
  /** Neutral outline (#cbd5e1) - used for card borders, input borders, dividers */
  border: '#cbd5e1',
  /** Light gray/slate surface (#f1f5f9) - used for input backgrounds, list options */
  inputBackground: '#f1f5f9',
  /** Crimson alert (#dc2626) - used for validation messages, error banners, delete actions */
  error: '#dc2626',
  /** Crimson tint (#fef2f2) - used for error alert boxes and input error backgrounds */
  errorLight: '#fef2f2',
  /** Pure white (#ffffff) - screen backgrounds, button text */
  white: '#fff',

  warning: '#ea580c',
  warningLight: '#fef3c7',
};

export const spacing = {
  /** 4px: micro spacing, icon-to-label gaps */
  xs: 4,
  /** 8px: compact inner padding, button gaps */
  sm: 8,
  /** 12px: medium layout padding, form row spacing */
  md: 12,
  /** 16px: standard section margins, list card gutters */
  lg: 16,
  /** 24px: screen edge horizontal padding */
  xl: 24,
  /** 40px: prominent top/bottom section separation (e.g., logo offset) */
  xxl: 40,
};

/** Standard 8px corner radius used across all buttons, inputs, and cards */
export const radius = 8;

export const fontSize = {
  /** 12px: input labels, helper text, timestamps, badge labels */
  small: 12,
  /** 14px: standard body copy, input text, form entries */
  body: 14,
  /** 15px: action buttons, list item titles, links */
  button: 15,
  /** 20px: screen headings, modal titles */
  title: 20,
};
