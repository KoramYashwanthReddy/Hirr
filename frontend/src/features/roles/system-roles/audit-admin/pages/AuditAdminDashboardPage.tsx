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
    logs,
    chainState,
    isLoading,
    isVerifying,
    verificationResult,
    refreshAuditData,
    verifyChain,
  } = useAuditAdmin();

  return (
    <AdminConsoleLayout activeRole="AUDIT_ADMIN" pageTitle="Audit Admin">
      <div className={auditAdminStyles.main}>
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

        <AuditJournalTable logs={logs} />

        <ForensicExportCard />
      </div>
    </AdminConsoleLayout>
  );
};
