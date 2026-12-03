import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { AutomationExecutionsTable } from '../../../system-admin/components/automations/executions/AutomationExecutionsTable';
import { useAutomationExecutions } from '../../../system-admin/hooks/useSystemAdminAutomationsSuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminAutomationExecutionsPageProps {
  activeRole?: string;
}

export const SystemAdminAutomationExecutionsPage: React.FC<SystemAdminAutomationExecutionsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { executions, total, loading, status, setStatus, retryingId, refresh, retry } =
    useAutomationExecutions();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Execution Stream">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Automation Execution History &amp; Stream
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Asynchronous event handler execution logs, attempt metrics, and dead-letter recovery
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

        <AutomationExecutionsTable
          executions={executions}
          total={total}
          loading={loading}
          status={status}
          onStatusChange={setStatus}
          retryingId={retryingId}
          onRetry={retry}
          onRefresh={refresh}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemAutomationExecutionsPage = SystemAdminAutomationExecutionsPage;
