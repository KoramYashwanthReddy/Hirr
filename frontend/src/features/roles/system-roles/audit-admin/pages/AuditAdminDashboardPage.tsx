import React from 'react';
import { useAuditAdmin } from '../hooks/useAuditAdmin';
import { AuditAdminHeader } from '../components/AuditAdminHeader';
import { Sha256AttestationCard } from '../components/Sha256AttestationCard';
import { AuditJournalTable } from '../components/AuditJournalTable';
import { ForensicExportCard } from '../components/ForensicExportCard';
import { AdminConsoleLayout } from '../../components/AdminConsoleLayout';
import { auditAdminStyles } from '../styles/audit-admin.styles';

export const AuditAdminDashboardPage: React.FC = () => {
  const {
    logs, page, totalPages, setPage, error,
    chainState,
    isLoading,
    isVerifying,
    verificationResult,
    refreshAuditData,
    verifyChain,
  } = useAuditAdmin();

  return (
    <AdminConsoleLayout activeRole="AUDIT_ADMIN" pageTitle="Audit Admin">
      <main className={auditAdminStyles.main}>
        <AuditAdminHeader
          chainState={chainState}
          isLoading={isLoading}
          onRefresh={refreshAuditData}
        />

        <Sha256AttestationCard
          chainState={chainState}
          isVerifying={isVerifying}
          verificationResult={verificationResult}
          onVerify={verifyChain}
        />

        {error && <div role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800">{error}</div>}
        {isLoading ? <p role="status">Loading audit events...</p> : <AuditJournalTable logs={logs} />}
        <div className="flex items-center justify-end gap-3 text-sm">
          <button type="button" disabled={page === 0 || isLoading} onClick={() => setPage(page - 1)}>Previous</button>
          <span>Page {page + 1} of {Math.max(1, totalPages)}</span>
          <button type="button" disabled={page + 1 >= totalPages || isLoading} onClick={() => setPage(page + 1)}>Next</button>
        </div>

        <ForensicExportCard logs={logs} />
      </main>
    </AdminConsoleLayout>
  );
};
