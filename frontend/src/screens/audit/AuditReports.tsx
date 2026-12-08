import { createContext, useContext, useState, type ReactNode } from 'react';
import type { SavedAuditReport } from '../../services/auditReportService';

/** A saved report: uploaded as a PDF or entered manually; both come from the backend. */
export type AuditReport = SavedAuditReport;

/**
 * Audit reports shared by the audit screens. The Audit screen fills it from the backend
 * (`setSavedReports`); the manual entry and details screens add and remove reports.
 */
const AuditReportsContext = createContext<{
  reports: AuditReport[];
  setSavedReports: (reports: AuditReport[]) => void;
  addReport: (report: AuditReport) => void;
  deleteReport: (id: string) => void;
} | null>(null);

export function AuditReportsProvider({ children }: { children: ReactNode }) {
  const [reports, setSavedReports] = useState<AuditReport[]>([]);

  return (
    <AuditReportsContext.Provider
      value={{
        reports,
        setSavedReports,
        addReport: report => setSavedReports(current => [report, ...current]),
        deleteReport: id =>
          setSavedReports(current =>
            current.filter(report => report.id !== id),
          ),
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
