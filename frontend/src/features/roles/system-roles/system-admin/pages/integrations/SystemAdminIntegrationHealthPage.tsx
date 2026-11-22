import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { IntegrationCircuitBreakersTable } from '../../components/integrations/IntegrationCircuitBreakersTable';
import { useSystemAdminIntegrationHealth } from '../../hooks/useSystemAdminIntegrationHealth';
import { RefreshCw } from 'lucide-react';

export const SystemAdminIntegrationHealthPage: React.FC = () => {
  const { circuits, loading, actingKey, refresh, tripCircuit, resetCircuit } =
    useSystemAdminIntegrationHealth();

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Health & Circuit Resilience">
      <div className="space-y-6">
        <div className="flex items-center justify-between">
          <div>
            <h2 className="text-xl font-bold font-space-grotesk tracking-tight text-foreground">
              Resilience &amp; Health Diagnostics
            </h2>
            <p className="text-xs text-muted-foreground mt-0.5">
              Fault isolation circuits, live telemetry status, and administrative override switches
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

        <IntegrationCircuitBreakersTable
          circuits={circuits}
          onTrip={tripCircuit}
          onReset={resetCircuit}
          actingKey={actingKey}
          loading={loading}
        />
      </div>
    </AdminConsoleLayout>
  );
};
