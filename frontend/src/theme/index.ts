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
  /** Soft cool-slate page canvas (#f8fafc) so pure-white cards stand out with subtle depth */
  background: '#f8fafc',
  /** Subtle border (#e2e8f0) for card outlines and section dividers */
  borderLight: '#e2e8f0',

  warning: '#ea580c',
  warningLight: '#fef3c7',

  /** Dark slate (#4b5563) - secondary body copy such as alert messages */
  textSecondary: '#4b5563',
  /** Light gray (#9ca3af) - de-emphasized text on read / historical items */
  textDisabled: '#9ca3af',
  /** Near-white gray (#f9fafb) - neutral surface for read / historical cards */
  surfaceMuted: '#f9fafb',
  /** Dark red (#b91c1c) - inline error message text */
  errorText: '#b91c1c',
  /** Red tint (#fee2e2) - critical alert card background */
  criticalSurface: '#fee2e2',
  /** Deep red (#991b1b) - critical alert title text */
  criticalText: '#991b1b',
  /** Amber (#d97706) - warning alert accent bar */
  warningAccent: '#d97706',
  /** Dark amber (#b45309) - warning alert title text */
  warningText: '#b45309',
  /** Brown (#92400e) - text on warning-tinted notice boxes */
  warningNoticeText: '#92400e',
  /** Teal mist (#e6f4f1) - informational alert card background */
  infoSurface: '#e6f4f1',
  /** Pure black (#000) - native shadow color */
  black: '#000',
  /** Ink (#111827) - modal backdrop base color */
  backdrop: '#111827',
  /** Ink at 40% (rgba(17, 24, 39, 0.4)) - dimmed overlay behind side drawers */
  overlay: 'rgba(17, 24, 39, 0.4)',
  /** Ink at 20% alpha (#11182733) - soft dialog drop shadow */
  shadow: '#11182733',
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

/** Standard 10px corner radius used across buttons, inputs, and compact controls */
export const radius = 10;

/** Larger 14px corner radius for cards, list rows, panels, and elevated containers */
export const cardRadius = 14;

/** Reusable cross-platform shadow tokens so components do not repeat shadow props */
export const shadows = {
  card: {
    shadowColor: '#0f172a',
    shadowOffset: { width: 0, height: 2 },
    shadowOpacity: 0.06,
    shadowRadius: 8,
    elevation: 2,
  },
  elevated: {
    shadowColor: '#0f172a',
    shadowOffset: { width: 0, height: 4 },
    shadowOpacity: 0.1,
    shadowRadius: 12,
    elevation: 4,
  },
} as const;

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
