/**
 * Shared data shape for every BizFlow chart.
 *
 * Screens map their own data into `ChartDatum[]` once, and can then swap
 * between chart types (bar today; line, pie, etc. later) without reshaping.
 */
export type ChartDatum = {
  /** Stable React key; falls back to `label` when omitted. */
  key?: string;
  /** Axis / legend label, e.g. "Nov 24" or "Produce". */
  label: string;
  value: number;
};

/** Props every chart component accepts. Add chart-specific props on top. */
export type ChartProps = {
  data: ChartDatum[];
  /** Plot area height in px (excludes axis labels). */
  height?: number;
  /** Formats values for accessibility labels and tooltips, e.g. currency. */
  formatValue?: (value: number) => string;
  /** Shown instead of the chart when `data` is empty. */
  emptyText?: string;
};
