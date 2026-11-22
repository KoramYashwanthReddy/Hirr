import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { IntegrationGovernanceCompliancePanel } from '../../components/integrations/IntegrationGovernanceCompliancePanel';
import { useSystemAdminIntegrationGovernance } from '../../hooks/useSystemAdminIntegrationGovernance';
import { RefreshCw } from 'lucide-react';

export const SystemAdminIntegrationGovernancePage: React.FC = () => {
  const {
    summary,
    auditLogs,
    loading,
    verifying,
    refresh,
    applyLegalHold,
    verifyIntegrity,
  } = useSystemAdminIntegrationGovernance();

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Governance, Compliance & Legal Holds">
      <div className="space-y-6">
        <div className="flex items-center justify-between">
          <div>
            <h2 className="text-xl font-bold font-space-grotesk tracking-tight text-foreground">
              Audit &amp; Compliance Governance
            </h2>
            <p className="text-xs text-muted-foreground mt-0.5">
              Cryptographic integrity verification, statutory legal holds, and immutable audit trails
            </p>
          </div>
          <button
            onClick={refresh}
            className="px-3 py-1.5 text-xs font-medium rounded-lg border border-border/40 bg-card hover:bg-muted text-foreground transition inline-flex items-center gap-1.5"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            Refresh
          </button>
        </div>

        <IntegrationGovernanceCompliancePanel
          summary={summary}
          auditLogs={auditLogs}
          onApplyLegalHold={applyLegalHold}
          onVerifyIntegrity={verifyIntegrity}
          verifying={verifying}
          loading={loading}
        />
      </div>
    </AdminConsoleLayout>
  );
};
