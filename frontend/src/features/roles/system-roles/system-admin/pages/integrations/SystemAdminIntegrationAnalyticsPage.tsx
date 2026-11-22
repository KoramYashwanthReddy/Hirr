import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { IntegrationAnalyticsCharts } from '../../components/integrations/IntegrationAnalyticsCharts';
import { useSystemAdminIntegrationInsights } from '../../hooks/useSystemAdminIntegrationInsights';
import { RefreshCw } from 'lucide-react';

export const SystemAdminIntegrationAnalyticsPage: React.FC = () => {
  const { analytics, loading, refresh } = useSystemAdminIntegrationInsights();

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Analytics & Performance Reporting">
      <div className="space-y-6">
        <div className="flex items-center justify-between">
          <div>
            <h2 className="text-xl font-bold font-space-grotesk tracking-tight text-foreground">
              Integration Analytics (Module 24)
            </h2>
            <p className="text-xs text-muted-foreground mt-0.5">
              Throughput distributions, inter-service latencies, and traffic telemetry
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

        <IntegrationAnalyticsCharts analytics={analytics} loading={loading} />
      </div>
    </AdminConsoleLayout>
  );
};
