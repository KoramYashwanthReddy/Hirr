import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { SecurityAuditChainPanel } from '../../../system-admin/components/security';
import { useSecurityAudit } from '../../../system-admin/hooks/useSystemAdminSecuritySuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminSecurityAuditPageProps {
  activeRole?: string;
}

export const SystemAdminSecurityAuditPage: React.FC<SystemAdminSecurityAuditPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { summary, events, verifying, verifyResult, loading, error, refresh, verifyIntegrity } = useSecurityAudit();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Audit & Integrity">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Cryptographic Audit &amp; Chain Integrity
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Tamper-evident SHA-256 hash chains, legal preservation holds, and immutable security event logs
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

        {error && <p role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800">{error}</p>}
        <SecurityAuditChainPanel
          summary={summary}
          events={events}
          verifying={verifying}
          verifyResult={verifyResult}
          loading={loading}
          onVerifyIntegrity={verifyIntegrity}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemSecurityAuditPage = SystemAdminSecurityAuditPage;
