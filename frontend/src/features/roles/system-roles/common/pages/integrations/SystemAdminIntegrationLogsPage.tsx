import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { IntegrationActivityExplorerTable } from '../../../system-admin/components/integrations/IntegrationActivityExplorerTable';
import { useSystemAdminIntegrationLogs } from '../../../system-admin/hooks/useSystemAdminIntegrationLogs';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminIntegrationLogsPageProps {
  activeRole?: string;
}

export const SystemAdminIntegrationLogsPage: React.FC<SystemAdminIntegrationLogsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { activities, legacyLogs, searchQuery, setSearchQuery, loading, refresh } =
    useSystemAdminIntegrationLogs();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Activity Explorer & Traceability">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Activity Explorer
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Unified trace logs, correlation IDs, and execution audit graphs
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

        <IntegrationActivityExplorerTable
          activities={activities}
          legacyLogs={legacyLogs}
          searchQuery={searchQuery}
          onSearchChange={setSearchQuery}
          loading={loading}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemIntegrationLogsPage = SystemAdminIntegrationLogsPage;
