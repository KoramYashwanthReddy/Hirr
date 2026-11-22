import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { IntegrationActivityExplorerTable } from '../../components/integrations/IntegrationActivityExplorerTable';
import { useSystemAdminIntegrationLogs } from '../../hooks/useSystemAdminIntegrationLogs';
import { RefreshCw } from 'lucide-react';

export const SystemAdminIntegrationLogsPage: React.FC = () => {
  const { activities, legacyLogs, searchQuery, setSearchQuery, loading, refresh } =
    useSystemAdminIntegrationLogs();

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Activity Explorer & Traceability">
      <div className="space-y-6">
        <div className="flex items-center justify-between">
          <div>
            <h2 className="text-xl font-bold font-space-grotesk tracking-tight text-foreground">
              Activity Explorer (Module 25)
            </h2>
            <p className="text-xs text-muted-foreground mt-0.5">
              Unified trace logs, correlation IDs, and execution audit graphs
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

        <IntegrationActivityExplorerTable
          activities={activities}
          legacyLogs={legacyLogs}
          searchQuery={searchQuery}
          onSearchChange={setSearchQuery}
          loading={loading}
        />
      </div>
    </AdminConsoleLayout>
  );
};
