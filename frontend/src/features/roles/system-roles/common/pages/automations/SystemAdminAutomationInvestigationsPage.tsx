import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { AutomationInvestigationsTable } from '../../../system-admin/components/automations/investigations/AutomationInvestigationsTable';
import { useAutomationInvestigations } from '../../../system-admin/hooks/useSystemAdminAutomationsSuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminAutomationInvestigationsPageProps {
  activeRole?: string;
}

export const SystemAdminAutomationInvestigationsPage: React.FC<SystemAdminAutomationInvestigationsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { investigations, loading, refresh } = useAutomationInvestigations();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Failure Investigations">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Failure Investigations &amp; DLQ Triage
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Cross-module failure investigations, dead-letter triage, and root-cause remediation workflows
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

        <AutomationInvestigationsTable
          investigations={investigations}
          loading={loading}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemAutomationInvestigationsPage = SystemAdminAutomationInvestigationsPage;
