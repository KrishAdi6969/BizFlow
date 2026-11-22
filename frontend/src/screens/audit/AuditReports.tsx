import { createContext, useContext, useState, type ReactNode } from 'react';

export type AuditReport = {
  id: string;
  title: string;
  date: string;
} & (
  | { source: 'pdf'; filename: string }
  | { source: 'manual'; auditor: string; findings: string; amount: string }
);

const sampleReports: AuditReport[] = [
  {
    id: 'sample-pdf',
    title: 'Audit 2025 Q4',
    date: '15/01/2026',
    source: 'pdf',
    filename: 'Audit 2025 Q4.pdf',
  },
  {
    id: 'sample-manual',
    title: 'Manual: Sep 2026',
    date: '01/09/2026',
    source: 'manual',
    auditor: 'Sample auditor',
    findings: '',
    amount: '',
  },
];

const AuditReportsContext = createContext<{
  reports: AuditReport[];
  addReport: (report: AuditReport) => void;
  deleteReport: (id: string) => void;
} | null>(null);

export function AuditReportsProvider({ children }: { children: ReactNode }) {
  const [reports, setReports] = useState(sampleReports);

  return (
    <AuditReportsContext.Provider
      value={{
        reports,
        addReport: report => setReports(current => [report, ...current]),
        deleteReport: id =>
          setReports(current => current.filter(report => report.id !== id)),
      }}
    >
      {children}
    </AuditReportsContext.Provider>
  );
}

export function useAuditReports() {
  const context = useContext(AuditReportsContext);
  if (!context) {
    throw new Error('Audit screens require AuditReportsProvider');
  }
  return context;
}
