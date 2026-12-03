import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { IntegrationGovernanceCompliancePanel } from '../../../system-admin/components/integrations/IntegrationGovernanceCompliancePanel';
import { useSystemAdminIntegrationGovernance } from '../../../system-admin/hooks/useSystemAdminIntegrationGovernance';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminIntegrationGovernancePageProps {
  activeRole?: string;
}

export const SystemAdminIntegrationGovernancePage: React.FC<SystemAdminIntegrationGovernancePageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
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
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Governance, Compliance & Legal Holds">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Audit &amp; Compliance Governance
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Cryptographic integrity verification, statutory legal holds, and immutable audit trails
            </p>
          </div>
          <button
            type="button"
            onClick={refresh}
            className="px-3.5 py-2 text-xs font-semibold rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 inline-flex items-center gap-1.5 transition-colors shadow-xs cursor-pointer"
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

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemIntegrationGovernancePage = SystemAdminIntegrationGovernancePage;
