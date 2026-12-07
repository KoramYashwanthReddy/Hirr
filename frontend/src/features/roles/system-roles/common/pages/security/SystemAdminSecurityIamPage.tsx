import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { SecurityIamPanel } from '../../../system-admin/components/security';
import { useSecurityIam } from '../../../system-admin/hooks/useSystemAdminSecuritySuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminSecurityIamPageProps {
  activeRole?: string;
}

export const SystemAdminSecurityIamPage: React.FC<SystemAdminSecurityIamPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { summary, policies, loading, refresh, requestElevation, approveElevation, assignApprovedRole } = useSecurityIam();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Identity & IAM">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Identity &amp; Privileged Access Management (PAM)
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Role escalation workflows, dual-control elevation approvals, and step-up MFA challenge governance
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

        <SecurityIamPanel
          summary={summary}
          policies={policies}
          loading={loading}
          onRequestElevation={requestElevation}
          onApproveElevation={approveElevation}
          onAssignApprovedRole={assignApprovedRole}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemSecurityIamPage = SystemAdminSecurityIamPage;
