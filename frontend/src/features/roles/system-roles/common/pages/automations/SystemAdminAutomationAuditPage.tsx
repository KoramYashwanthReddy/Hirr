import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { AutomationEmergencyAuditTable } from '../../../system-admin/components/automations/audit/AutomationEmergencyAuditTable';
import { useAutomationAudit } from '../../../system-admin/hooks/useSystemAdminAutomationsSuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminAutomationAuditPageProps {
  activeRole?: string;
}

export const SystemAdminAutomationAuditPage: React.FC<SystemAdminAutomationAuditPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { auditLogs, loading, search, setSearch, refresh } = useAutomationAudit();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Emergency Audit">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Automation Governance &amp; Emergency Audit
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Immutable audit log of emergency kill switches, safety halts, and administrative governance overrides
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

        <AutomationEmergencyAuditTable
          auditLogs={auditLogs}
          loading={loading}
          search={search}
          onSearchChange={setSearch}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemAutomationAuditPage = SystemAdminAutomationAuditPage;
