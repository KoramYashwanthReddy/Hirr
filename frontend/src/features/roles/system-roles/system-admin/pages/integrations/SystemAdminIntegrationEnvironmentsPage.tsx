import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { IntegrationEnvironmentsPanel } from '../../components/integrations/IntegrationEnvironmentsPanel';
import { useSystemAdminIntegrationOps } from '../../hooks/useSystemAdminIntegrationOps';
import { RefreshCw } from 'lucide-react';

export const SystemAdminIntegrationEnvironmentsPage: React.FC = () => {
  const { environments, loading, refresh } = useSystemAdminIntegrationOps();

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Environments & Configuration Topology">
      <div className="space-y-6">
        <div className="flex items-center justify-between">
          <div>
            <h2 className="text-xl font-bold font-space-grotesk tracking-tight text-foreground">
              Environments &amp; Configuration
            </h2>
            <p className="text-xs text-muted-foreground mt-0.5">
              Multi-environment progression, staging drift control, and configuration promotion
            </p>
          </div>
          <button
            onClick={refresh}
            className="px-3 py-1.5 text-xs font-medium rounded-lg border border-border/40 bg-card hover:bg-muted text-foreground transition inline-flex items-center gap-1.5"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            Sync
          </button>
        </div>

        <IntegrationEnvironmentsPanel environments={environments} loading={loading} />
      </div>
    </AdminConsoleLayout>
  );
};
