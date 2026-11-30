/**
 * The fields of an audit report, in form order. The manual entry screen asks for them and the
 * details screen shows them, for PDFs as extracted from the file.
 */
export const auditReportFields = [
  { name: 'title', label: 'Report title' },
  { name: 'date', label: 'Audit date', placeholder: 'DD/MM/YYYY' },
  { name: 'auditor', label: 'Auditor' },
  { name: 'findings', label: 'Findings (provisional)' },
  { name: 'amount', label: 'Amount (provisional)' },
] as const;

export type AuditFieldName = (typeof auditReportFields)[number]['name'];
