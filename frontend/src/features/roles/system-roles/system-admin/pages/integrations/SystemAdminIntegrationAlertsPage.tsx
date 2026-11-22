import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { IntegrationAlertIncidentsTable } from '../../components/integrations/IntegrationAlertIncidentsTable';
import { useSystemAdminIntegrationOps } from '../../hooks/useSystemAdminIntegrationOps';
import { RefreshCw } from 'lucide-react';

export const SystemAdminIntegrationAlertsPage: React.FC = () => {
  const {
    alertMetrics,
    incidents,
    rules,
    loading,
    refresh,
    acknowledgeAlert,
    resolveAlert,
    toggleRule,
  } = useSystemAdminIntegrationOps();

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Alerts & Anomaly Incidents">
      <div className="space-y-6">
        <div className="flex items-center justify-between">
          <div>
            <h2 className="text-xl font-bold font-space-grotesk tracking-tight text-foreground">
              Alerts &amp; Incident Queue
            </h2>
            <p className="text-xs text-muted-foreground mt-0.5">
              Real-time anomaly detection, incident response, and triage management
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

        <IntegrationAlertIncidentsTable
          metrics={alertMetrics}
          incidents={incidents}
          rules={rules}
          onAcknowledge={acknowledgeAlert}
          onResolve={resolveAlert}
          onToggleRule={toggleRule}
          loading={loading}
        />
      </div>
    </AdminConsoleLayout>
  );
};
