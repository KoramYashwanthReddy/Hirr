import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { IntegrationCircuitBreakersTable } from '../../../system-admin/components/integrations/IntegrationCircuitBreakersTable';
import { useSystemAdminIntegrationHealth } from '../../../system-admin/hooks/useSystemAdminIntegrationHealth';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminIntegrationHealthPageProps {
  activeRole?: string;
}

export const SystemAdminIntegrationHealthPage: React.FC<SystemAdminIntegrationHealthPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { circuits, healthSummary, loading, error, actingKey, refresh, tripCircuit, resetCircuit } =
    useSystemAdminIntegrationHealth();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Health & Circuit Resilience">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Resilience &amp; Health Diagnostics
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Fault isolation circuits, live telemetry status, and administrative override switches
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

        {error && <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-xs text-rose-800">{error}</div>}
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
          <div className="p-3.5 rounded-xl border border-slate-200 bg-white">
            <div className="text-[11px] text-slate-500">Overall Status</div>
            <div className="text-lg font-bold text-slate-900 mt-0.5">{String(healthSummary.overallStatus || healthSummary.status || '—')}</div>
          </div>
          <div className="p-3.5 rounded-xl border border-slate-200 bg-white">
            <div className="text-[11px] text-slate-500">Healthy Instances</div>
            <div className="text-lg font-bold text-emerald-600 mt-0.5">{String(healthSummary.healthyCount ?? healthSummary.operationalCount ?? 0)}</div>
          </div>
          <div className="p-3.5 rounded-xl border border-slate-200 bg-white">
            <div className="text-[11px] text-slate-500">Degraded / Open</div>
            <div className="text-lg font-bold text-amber-600 mt-0.5">{String(healthSummary.degradedCount ?? circuits.filter(c => c.state !== 'CLOSED').length)}</div>
          </div>
          <div className="p-3.5 rounded-xl border border-slate-200 bg-white">
            <div className="text-[11px] text-slate-500">Tracked Circuits</div>
            <div className="text-lg font-bold text-slate-900 mt-0.5">{circuits.length}</div>
          </div>
        </div>
        <IntegrationCircuitBreakersTable
          circuits={circuits}
          onTrip={tripCircuit}
          onReset={resetCircuit}
          actingKey={actingKey}
          loading={loading}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemIntegrationHealthPage = SystemAdminIntegrationHealthPage;
