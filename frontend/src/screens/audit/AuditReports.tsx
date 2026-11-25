import { createContext, useContext, useState, type ReactNode } from 'react';
import type { SavedAuditReport } from '../../services/auditReportService';

type ManualAuditReport = {
  id: string;
  title: string;
  date: string;
  source: 'manual';
  auditor: string;
  findings: string;
  amount: string;
};

export type AuditReport = SavedAuditReport | ManualAuditReport;

const AuditReportsContext = createContext<{
  reports: AuditReport[];
  setSavedReports: (reports: SavedAuditReport[]) => void;
  addReport: (report: ManualAuditReport) => void;
  deleteReport: (id: string) => void;
} | null>(null);

export function AuditReportsProvider({ children }: { children: ReactNode }) {
  const [savedReports, setSavedReports] = useState<SavedAuditReport[]>([]);
  const [manualReports, setManualReports] = useState<ManualAuditReport[]>([]);

  return (
    <AuditReportsContext.Provider
      value={{
        reports: [...manualReports, ...savedReports],
        setSavedReports,
        addReport: report => setManualReports(current => [report, ...current]),
        deleteReport: id =>
          setManualReports(current =>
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
